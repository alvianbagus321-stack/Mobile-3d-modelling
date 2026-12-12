package com.example.engine

import com.example.data.CameraProjection
import com.example.data.CommandAuditEntry
import com.example.data.CommandEnvelope
import com.example.data.CommandHistoryEntry
import com.example.data.CommandProtocol
import com.example.data.CommandResult
import com.example.data.EngineEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Single Source of Truth bidirectional JSON Command Bus (Kotlin <-> Three.js WebView)
 * with built-in 50-step Command Pattern Undo/Redo history covering Object Mode and Edit Mode.
 */
class SceneCommandBus {
    private val pendingRequests = ConcurrentHashMap<String, CompletableDeferred<CommandResult>>()
    private val preReadyQueue = ConcurrentLinkedQueue<CommandEnvelope>()
    private val history = CommandHistoryStack(maxSteps = CommandHistoryStack.DEFAULT_MAX_STEPS)
    private val dispatchMutex = Mutex()

    @Volatile
    private var transportSender: ((CommandEnvelope) -> Unit)? = null

    private val _isEngineReady = MutableStateFlow(false)
    val isEngineReady: StateFlow<Boolean> = _isEngineReady.asStateFlow()

    val canUndo: StateFlow<Boolean> = history.canUndo
    val canRedo: StateFlow<Boolean> = history.canRedo
    val undoCount: StateFlow<Int> = history.undoCount
    val redoCount: StateFlow<Int> = history.redoCount

    private val _events = MutableSharedFlow<EngineEvent>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val events: SharedFlow<EngineEvent> = _events.asSharedFlow()

    private val _auditLog = MutableStateFlow<List<CommandAuditEntry>>(emptyList())
    val auditLog: StateFlow<List<CommandAuditEntry>> = _auditLog.asStateFlow()

    fun attachTransport(sender: (CommandEnvelope) -> Unit) {
        transportSender = sender
        if (_isEngineReady.value) {
            flushQueuedCommands()
        }
    }

    fun detachTransport() {
        transportSender = null
        _isEngineReady.value = false
    }

    suspend fun dispatch(
        command: String,
        payload: JSONObject = JSONObject(),
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): CommandResult = dispatchMutex.withLock {
        val requestId = UUID.randomUUID().toString()
        val envelope = CommandEnvelope(
            requestId = requestId,
            command = command,
            payload = payload
        )
        val deferred = CompletableDeferred<CommandResult>()
        pendingRequests[requestId] = deferred

        val sender = transportSender
        if (sender != null && _isEngineReady.value) {
            sender.invoke(envelope)
        } else {
            preReadyQueue.add(envelope)
        }

        val resolved = withTimeoutOrNull(timeoutMs) { deferred.await() }
            ?: run {
                pendingRequests.remove(requestId)
                CommandResult(
                    requestId = requestId,
                    command = command,
                    ok = false,
                    error = "Command '$command' timed out after ${timeoutMs}ms"
                )
            }

        recordAudit(resolved)
        resolved
    }

    suspend fun undo(): CommandResult {
        val entry = history.popForUndo()
            ?: return CommandResult(
                requestId = "",
                command = CommandProtocol.SCENE_RESTORE_SNAPSHOT,
                ok = false,
                error = "Nothing to undo"
            )
        return dispatch(CommandProtocol.SCENE_RESTORE_SNAPSHOT, entry.beforeSnapshot)
    }

    suspend fun redo(): CommandResult {
        val entry = history.popForRedo()
            ?: return CommandResult(
                requestId = "",
                command = CommandProtocol.SCENE_RESTORE_SNAPSHOT,
                ok = false,
                error = "Nothing to redo"
            )
        return dispatch(CommandProtocol.SCENE_RESTORE_SNAPSHOT, entry.afterSnapshot)
    }

    fun onJsCommandResult(rawJson: String) {
        val parsed = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val requestId = parsed.optString("requestId")
        val command = parsed.optString("command")
        val ok = parsed.optBoolean("ok", false)
        val resultObj = parsed.optJSONObject("result") ?: JSONObject()
        val error = if (parsed.isNull("error")) null else parsed.optString("error").ifBlank { null }

        // Automatically commit Undo/Redo entry emitted by mutating commands
        if (ok && command != CommandProtocol.SCENE_RESTORE_SNAPSHOT) {
            resultObj.optJSONObject("undoEntry")?.let { undoJson ->
                commitHistoryEntryFromJson(undoJson, fallbackCommand = command)
            }
        }

        val response = CommandResult(
            requestId = requestId,
            command = command,
            ok = ok,
            result = resultObj,
            error = error
        )

        pendingRequests.remove(requestId)?.complete(response)

        val embeddedState = resultObj.optJSONObject("state")
        if (embeddedState != null) {
            _events.tryEmit(EngineEvent.SceneStateSynced(embeddedState))
        }
    }

    fun onJsEngineEvent(rawJson: String) {
        val parsed = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        val type = parsed.optString("event")
        val payload = parsed.optJSONObject("payload") ?: JSONObject()

        when (type) {
            "engine.ready" -> {
                _isEngineReady.value = true
                _events.tryEmit(EngineEvent.Ready)
                payload.optJSONObject("state")?.let { state ->
                    _events.tryEmit(EngineEvent.SceneStateSynced(state))
                }
                flushQueuedCommands()
            }

            "scene.stateChanged" -> {
                val stateObj = payload.optJSONObject("state") ?: payload
                _events.tryEmit(EngineEvent.SceneStateSynced(stateObj))
            }

            "history.commitEntry" -> {
                commitHistoryEntryFromJson(payload, fallbackCommand = "gizmo.transform")
            }

            "camera.changed" -> {
                val proj = CameraProjection.fromWire(payload.optString("projection"))
                val label = payload.optString("label", "User Persp")
                _events.tryEmit(EngineEvent.CameraUpdated(proj, label))
            }

            "engine.error" -> {
                val msg = payload.optString("message", "Unknown 3D engine error")
                _events.tryEmit(EngineEvent.EngineError(msg))
            }

            "mod.log" -> {
                val modId = payload.optString("modId", "mod")
                val level = payload.optString("level", "INFO")
                val msg = payload.optString("message", "")
                _events.tryEmit(EngineEvent.ModLog(modId, level, msg))
            }

            "mod.toast" -> {
                val modId = payload.optString("modId", "mod")
                val msg = payload.optString("message", "")
                if (msg.isNotBlank()) {
                    _events.tryEmit(EngineEvent.ModToast(modId, msg))
                }
            }

            "mod.runtimeStatus" -> {
                val modId = payload.optString("modId")
                val loaded = payload.optBoolean("loaded", false)
                val err = if (payload.isNull("error")) null else payload.optString("error").ifBlank { null }
                if (modId.isNotBlank()) {
                    _events.tryEmit(EngineEvent.ModRuntimeStatus(modId, loaded, err))
                }
            }

            "mods.presetsChanged" -> {
                val arr = payload.optJSONArray("presets") ?: org.json.JSONArray()
                _events.tryEmit(EngineEvent.ModPresetsChanged(arr))
            }

            "mod.uiSync" -> {
                val modId = payload.optString("modId")
                val controlId = payload.optString("controlId")
                val value = if (payload.isNull("value")) null else payload.opt("value")
                if (modId.isNotBlank() && controlId.isNotBlank()) {
                    _events.tryEmit(EngineEvent.ModUiSync(modId, controlId, value))
                }
            }

            "simulation.stateChanged" -> {
                _events.tryEmit(EngineEvent.SimulationStateChanged(payload))
            }

            "perf.metrics" -> {
                _events.tryEmit(EngineEvent.PerfMetricsUpdated(payload))
            }

            "animation.tick" -> {
                _events.tryEmit(EngineEvent.AnimationTick(payload))
            }

            "script.log" -> {
                val scriptId = payload.optString("scriptId", "default_script")
                val level = payload.optString("level", "log")
                val message = payload.optString("message", "")
                val ts = payload.optLong("timestamp", System.currentTimeMillis())
                _events.tryEmit(EngineEvent.ScriptLog(scriptId, level, message, ts))
            }

            "script.stateChanged" -> {
                _events.tryEmit(EngineEvent.ScriptStateChanged(payload))
            }
        }
    }

    private fun commitHistoryEntryFromJson(json: JSONObject, fallbackCommand: String) {
        val before = json.optJSONObject("beforeSnapshot") ?: return
        val after = json.optJSONObject("afterSnapshot") ?: return
        val cmdName = json.optString("command", fallbackCommand)
        history.record(
            CommandHistoryEntry(
                commandName = cmdName,
                beforeSnapshot = before,
                afterSnapshot = after
            )
        )
    }

    private fun flushQueuedCommands() {
        val sender = transportSender ?: return
        while (true) {
            val next = preReadyQueue.poll() ?: break
            sender.invoke(next)
        }
    }

    private fun recordAudit(result: CommandResult) {
        _auditLog.update { list ->
            val updated = list + CommandAuditEntry(
                requestId = result.requestId,
                command = result.command,
                ok = result.ok,
                timestampMs = System.currentTimeMillis(),
                error = result.error
            )
            if (updated.size > MAX_AUDIT_ENTRIES) updated.takeLast(MAX_AUDIT_ENTRIES) else updated
        }
    }

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 8_000L
        private const val MAX_AUDIT_ENTRIES = 60
    }
}
