package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AxisConstraint
import com.example.data.CameraPreset
import com.example.data.CameraProjection
import com.example.data.CommandAuditEntry
import com.example.data.CommandProtocol
import com.example.data.EngineEvent
import com.example.data.LightParams
import com.example.data.MaterialPbr
import com.example.data.PrimitiveParams
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.data.SceneRepository
import com.example.data.SceneSnapshot
import com.example.data.SelectionMode
import com.example.data.ShadingMode
import com.example.data.TransformTool
import com.example.data.Vec3
import com.example.data.WorkspaceMode
import com.example.engine.SceneCommandBus
import com.example.engine.StudioRuntimeRegistry
import com.example.engine.ViewportBridge
import com.example.engine.ViewportWebViewController
import com.example.mcp.ExportEntry
import com.example.mcp.ExportFileManager
import com.example.mcp.McpBindMode
import com.example.mcp.McpConfigStore
import com.example.mcp.McpLogEntry
import com.example.mcp.McpNetworkUtils
import com.example.mcp.McpRuntimeCoordinator
import com.example.mcp.McpServerState
import com.example.mcp.McpToolCatalog
import com.example.mcp.McpToolDescriptor
import com.example.mods.InstalledMod
import com.example.mods.ModLogEntry
import com.example.mods.ModMaterialPreset
import com.example.mods.ModRepository
import com.example.mods.PerformanceMetrics
import com.example.mods.SimulationState
import com.example.data.ActiveScriptStatus
import com.example.data.ParticleEmitterConfig
import com.example.data.ScriptLogEntry
import com.example.scripting.SavedScriptEntry
import com.example.scripting.ScriptRepository
import com.example.scripting.ScriptingApiDocs
import com.example.importer.ImportOptions
import com.example.importer.ImportReport
import com.example.service.FileOperationResult
import com.example.service.McpServerService
import com.example.service.ProjectFileService
import com.example.service.VideoExportProgress
import com.example.service.VideoResolution
import com.example.service.ViewportSessionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class InspectorTab {
    OUTLINER,
    PROPERTIES,
    MATERIAL,
    PARTICLE,
    PHYSICS,
    VFX_ANIM,
    MOD_TOOLS,
    MODS
}

enum class StudioMainTab {
    SCENE,
    INSPECT,
    FX,
    SCRIPT,
    MCP
}

enum class InspectSubTab {
    TRANSFORM,
    MATERIAL,
    MODIFIER,
    PHYSICS,
    PARTICLE
}

enum class FxSubTab {
    VFX,
    PARTICLES,
    LIQUID,
    MODS
}

data class ScriptEditorUiState(
    val isOpen: Boolean = false,
    val isFullscreen: Boolean = false,
    val scriptId: String = "campfire_sparks",
    val scriptName: String = "Campfire & Sparks",
    val code: String = ScriptingApiDocs.BUILTIN_TEMPLATES.first().code,
    val replacePrevious: Boolean = true,
    val autoRunOnLoad: Boolean = false,
    val isExecuting: Boolean = false,
    val lastExecutionMs: Double? = null,
    val lastError: String? = null,
    val activeScripts: List<ActiveScriptStatus> = emptyList(),
    val consoleLogs: List<ScriptLogEntry> = emptyList(),
    val savedScripts: List<SavedScriptEntry> = emptyList()
) {
    val hasRunningLoop: Boolean get() = activeScripts.any { it.running }
}

enum class EditOpBarMode {
    NONE,
    EXTRUDE,
    INSET,
    LOOP_CUT,
    KNIFE_SPLIT,
    MERGE_BY_DISTANCE
}

data class ModelImportProgress(
    val active: Boolean = false,
    val progress: Float = 0f,
    val stage: String = ""
)

data class StudioUiState(
    val scene: SceneSnapshot = SceneSnapshot(),
    val isEngineReady: Boolean = false,
    val isFileBusy: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoCount: Int = 0,
    val redoCount: Int = 0,
    val isDrawerExpanded: Boolean = false,
    val isTimelineExpanded: Boolean = false,
    val activeMainTab: StudioMainTab? = null,
    val inspectSubTab: InspectSubTab = InspectSubTab.TRANSFORM,
    val fxSubTab: FxSubTab = FxSubTab.VFX,
    val isZenMode: Boolean = false,
    val portraitSheetFraction: Float = 0.44f,
    val activeInspectorTab: InspectorTab = InspectorTab.OUTLINER,
    val activeEditOpBar: EditOpBarMode = EditOpBarMode.NONE,
    val showSliceBar: Boolean = false,
    val showAddPrimitiveSheet: Boolean = false,
    val showCustomParticleDialog: Boolean = false,
    val showFileSheet: Boolean = false,
    val showMcpDialog: Boolean = false,
    val renameTarget: SceneObject? = null,
    val parentTarget: SceneObject? = null,
    val mcpServerState: McpServerState = McpServerState(),
    val mcpLogs: List<McpLogEntry> = emptyList(),
    val registeredMcpTools: List<McpToolDescriptor> = McpToolCatalog.officialTools,
    val exportedFiles: List<ExportEntry> = emptyList(),
    val installedMods: List<InstalledMod> = emptyList(),
    val modLogs: List<ModLogEntry> = emptyList(),
    val modMaterialPresets: List<ModMaterialPreset> = emptyList(),
    val modControlValues: Map<String, Any> = emptyMap(),
    val simulationState: SimulationState = SimulationState(),
    val performanceMetrics: PerformanceMetrics = PerformanceMetrics(),
    val videoExportProgress: VideoExportProgress = VideoExportProgress(),
    val showPerfHud: Boolean = false,
    val recentCommands: List<CommandAuditEntry> = emptyList(),
    val statusNotice: String? = null,
    val scriptEditor: ScriptEditorUiState = ScriptEditorUiState(),
    val isPhysicsBaking: Boolean = false,
    val physicsDiagnosticsReport: String? = null,
    val pendingImportUris: List<Uri> = emptyList(),
    val pendingImportFileNames: List<String> = emptyList(),
    val importOptions: ImportOptions = ImportOptions(),
    val modelImportProgress: ModelImportProgress = ModelImportProgress(),
    val lastImportReport: ImportReport? = null
) {
    val workspaceMode: WorkspaceMode get() = scene.editState.workspaceMode
    val isEditMode: Boolean get() = scene.editState.isEditMode
}

class StudioViewModel : ViewModel() {
    val commandBus: SceneCommandBus = StudioRuntimeRegistry.commandBus
    private val repository = SceneRepository()
    private val viewportBridge = ViewportBridge(commandBus)
    val webViewController = ViewportWebViewController(viewportBridge)
    private val sessionService = ViewportSessionService(commandBus)
    val projectFileService: ProjectFileService = StudioRuntimeRegistry.projectFileService
    val modRepository: ModRepository = StudioRuntimeRegistry.modRepository
    val scriptRepository: ScriptRepository = StudioRuntimeRegistry.scriptRepository

    // Retained full .pblend JSON snapshot inside ViewModel so even if WebView is ever recreated
    // across extreme configuration changes, the active 3D scene restores without data loss.
    @Volatile
    private var retainedProjectJson: String? = null
    private var backupJob: Job? = null
    private var hasInitializedOnce = false
    private var mcpConfigInitialized = false
    private var modsInitialized = false
    private var exportsInitialized = false
    private var exportFileManager: ExportFileManager? = null

    private val _uiState = MutableStateFlow(
        StudioUiState(
            mcpServerState = McpRuntimeCoordinator.serverState.value,
            mcpLogs = McpRuntimeCoordinator.logs.value,
            registeredMcpTools = McpToolCatalog.buildCombinedTools(modRepository.getActiveMcpTools()),
            installedMods = modRepository.installedMods.value,
            modLogs = modRepository.modLogs.value,
            modMaterialPresets = modRepository.materialPresets.value
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    init {
        observeCommandBus()
        observeRepositoryState()
        observeMcpRuntime()
        observeModRepository()
        observeScriptRepository()
    }

    private fun observeCommandBus() {
        viewModelScope.launch {
            commandBus.isEngineReady.collect { ready ->
                _uiState.update { it.copy(isEngineReady = ready) }
            }
        }
        viewModelScope.launch {
            commandBus.canUndo.collect { canUndo ->
                _uiState.update { it.copy(canUndo = canUndo) }
            }
        }
        viewModelScope.launch {
            commandBus.canRedo.collect { canRedo ->
                _uiState.update { it.copy(canRedo = canRedo) }
            }
        }
        viewModelScope.launch {
            commandBus.undoCount.collect { count ->
                _uiState.update { it.copy(undoCount = count) }
            }
        }
        viewModelScope.launch {
            commandBus.redoCount.collect { count ->
                _uiState.update { it.copy(redoCount = count) }
            }
        }
        viewModelScope.launch {
            commandBus.auditLog.collect { log ->
                _uiState.update { it.copy(recentCommands = log) }
            }
        }
        viewModelScope.launch {
            commandBus.events.collect { event ->
                when (event) {
                    is EngineEvent.Ready -> {
                        _uiState.update { it.copy(isEngineReady = true) }
                        val saved = retainedProjectJson
                        viewModelScope.launch {
                            if (hasInitializedOnce && !saved.isNullOrBlank()) {
                                projectFileService.restoreProjectSnapshotJson(saved)
                            }
                            hasInitializedOnce = true
                            loadEnabledModsIntoEngine()
                        }
                    }

                    is EngineEvent.SceneStateSynced -> {
                        repository.applyEngineState(event.stateJson)
                        scheduleScenePersistenceBackup()
                    }

                    is EngineEvent.CameraUpdated -> {
                        repository.updateCameraMeta(event.projection, event.label)
                    }

                    is EngineEvent.EngineError -> {
                        showNotice(event.message)
                    }

                    is EngineEvent.ModLog -> {
                        modRepository.appendLog(event.modId, event.level, event.message)
                    }

                    is EngineEvent.ModToast -> {
                        showNotice(event.message)
                    }

                    is EngineEvent.ModRuntimeStatus -> {
                        modRepository.markRuntimeState(event.modId, event.loaded, event.error)
                    }

                    is EngineEvent.ModPresetsChanged -> {
                        val parsed = parseModPresetsJson(event.presetsJson)
                        modRepository.updateMaterialPresets(parsed)
                    }

                    is EngineEvent.ModUiSync -> {
                        val key = "${event.modId}:${event.controlId}"
                        _uiState.update { state ->
                            val next = state.modControlValues.toMutableMap()
                            if (event.value == null) next.remove(key) else next[key] = event.value
                            state.copy(modControlValues = next)
                        }
                    }

                    is EngineEvent.SimulationStateChanged -> {
                        val s = event.stateJson
                        _uiState.update { state ->
                            state.copy(
                                simulationState = SimulationState(
                                    running = s.optBoolean("running", state.simulationState.running),
                                    elapsedSec = s.optDouble("elapsedSec", state.simulationState.elapsedSec.toDouble()).toFloat(),
                                    speed = s.optDouble("speed", state.simulationState.speed.toDouble()).toFloat(),
                                    activeSimulations = s.optInt("activeSimulations", state.simulationState.activeSimulations)
                                )
                            )
                        }
                    }

                    is EngineEvent.PerfMetricsUpdated -> {
                        val m = event.metricsJson
                        _uiState.update { state ->
                            state.copy(
                                performanceMetrics = PerformanceMetrics(
                                    fps = m.optInt("fps", state.performanceMetrics.fps),
                                    vertices = m.optInt("vertices", state.performanceMetrics.vertices),
                                    edges = m.optInt("edges", state.performanceMetrics.edges),
                                    faces = m.optInt("faces", state.performanceMetrics.faces),
                                    drawCalls = m.optInt("drawCalls", state.performanceMetrics.drawCalls),
                                    activeMods = m.optInt("activeMods", state.performanceMetrics.activeMods),
                                    geometries = m.optInt("geometries", state.performanceMetrics.geometries),
                                    textures = m.optInt("textures", state.performanceMetrics.textures)
                                )
                            )
                        }
                    }

                    is EngineEvent.AnimationTick -> {
                        repository.updateAnimationTimeline(event.timelineJson)
                    }

                    is EngineEvent.ScriptLog -> {
                        val entry = ScriptLogEntry(
                            scriptId = event.scriptId,
                            level = event.level,
                            message = event.message,
                            timestampMs = event.timestampMs
                        )
                        _uiState.update { state ->
                            val updatedLogs = (state.scriptEditor.consoleLogs + entry).takeLast(120)
                            state.copy(
                                scriptEditor = state.scriptEditor.copy(
                                    consoleLogs = updatedLogs,
                                    lastError = if (event.level == "error") event.message else state.scriptEditor.lastError
                                )
                            )
                        }
                    }

                    is EngineEvent.ScriptStateChanged -> {
                        val arr = event.payloadJson.optJSONArray("activeScripts")
                        val activeList = buildList {
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val o = arr.optJSONObject(i) ?: continue
                                    add(
                                        ActiveScriptStatus(
                                            scriptId = o.optString("scriptId"),
                                            name = o.optString("name", o.optString("scriptId")),
                                            running = o.optBoolean("running", false),
                                            createdObjectCount = o.optInt("createdObjectCount", 0),
                                            createdEmitterCount = o.optInt("createdEmitterCount", 0),
                                            lastError = if (o.isNull("lastError")) null else o.optString("lastError").ifBlank { null }
                                        )
                                    )
                                }
                            }
                        }
                        _uiState.update { state ->
                            state.copy(
                                scriptEditor = state.scriptEditor.copy(activeScripts = activeList)
                            )
                        }
                    }
                }
            }
        }
    }

    private fun observeRepositoryState() {
        viewModelScope.launch {
            repository.snapshot.collect { snapshot ->
                _uiState.update { current ->
                    val closeOpBar = !snapshot.editState.isEditMode
                    val selectedMeshes = snapshot.objects.count { it.id in snapshot.selectedIds && it.primitiveType.isMesh }
                    val closeSliceBar = snapshot.editState.isEditMode || selectedMeshes != 1
                    current.copy(
                        scene = snapshot,
                        activeEditOpBar = if (closeOpBar) EditOpBarMode.NONE else current.activeEditOpBar,
                        showSliceBar = if (closeSliceBar) false else current.showSliceBar
                    )
                }
            }
        }
    }

    private fun scheduleScenePersistenceBackup() {
        if (!commandBus.isEngineReady.value) return
        backupJob?.cancel()
        backupJob = viewModelScope.launch {
            delay(850)
            val snap = projectFileService.captureProjectSnapshotJson()
            if (!snap.isNullOrBlank()) {
                retainedProjectJson = snap
            }
        }
    }

    private fun observeMcpRuntime() {
        viewModelScope.launch {
            McpRuntimeCoordinator.serverState.collect { serverState ->
                _uiState.update { it.copy(mcpServerState = serverState) }
            }
        }
        viewModelScope.launch {
            McpRuntimeCoordinator.logs.collect { logs ->
                _uiState.update { it.copy(mcpLogs = logs) }
            }
        }
    }

    private fun observeModRepository() {
        viewModelScope.launch {
            modRepository.installedMods.collect { mods ->
                _uiState.update { state ->
                    state.copy(
                        installedMods = mods,
                        registeredMcpTools = McpToolCatalog.buildCombinedTools(modRepository.getActiveMcpTools())
                    )
                }
            }
        }
        viewModelScope.launch {
            modRepository.modLogs.collect { logs ->
                _uiState.update { it.copy(modLogs = logs) }
            }
        }
        viewModelScope.launch {
            modRepository.materialPresets.collect { presets ->
                _uiState.update { it.copy(modMaterialPresets = presets) }
            }
        }
    }

    private fun observeScriptRepository() {
        viewModelScope.launch {
            scriptRepository.savedScripts.collect { saved ->
                _uiState.update { state ->
                    state.copy(scriptEditor = state.scriptEditor.copy(savedScripts = saved))
                }
            }
        }
    }

    // ==================== DYNAMIC MOD SYSTEM & SIMULATION ====================

    fun initializeMods(context: Context) {
        if (modsInitialized) return
        modsInitialized = true
        val appContext = context.applicationContext
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                scriptRepository.refresh(appContext)
            }
            modRepository.refreshInstalledMods(appContext)
            if (commandBus.isEngineReady.value) {
                loadEnabledModsIntoEngine()
            }
        }
    }

    private suspend fun loadEnabledModsIntoEngine() {
        if (!commandBus.isEngineReady.value) return
        val enabledMods = modRepository.installedMods.value.filter { it.enabled && !it.runtimeLoaded }
        for (mod in enabledMods) {
            dispatchModLoad(mod)
        }
    }

    private suspend fun dispatchModLoad(mod: InstalledMod) {
        val payload = JSONObject().apply {
            put("id", mod.id)
            put("name", mod.manifest.name)
            put("entryUrl", mod.entryUrl)
            put("permissions", JSONArray(mod.manifest.permissions))
        }
        val res = commandBus.dispatch(CommandProtocol.MOD_LOAD, payload, timeoutMs = 15_000L)
        if (!res.ok && res.error != null) {
            modRepository.markRuntimeState(mod.id, loaded = false, error = res.error)
            modRepository.appendLog(mod.id, "ERROR", res.error)
        }
    }

    fun toggleMod(context: Context, modId: String, enabled: Boolean) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val updated = modRepository.setModEnabled(appContext, modId, enabled) ?: return@launch
            if (!commandBus.isEngineReady.value) return@launch
            if (enabled) {
                dispatchModLoad(updated)
                showNotice("Enabled mod '${updated.manifest.name}'")
            } else {
                val res = commandBus.dispatch(
                    CommandProtocol.MOD_UNLOAD,
                    JSONObject().put("id", modId)
                )
                if (res.ok) {
                    showNotice("Disabled mod '${updated.manifest.name}'")
                } else if (res.error != null) {
                    showNotice(res.error)
                }
            }
        }
    }

    fun importModPackage(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _uiState.update { it.copy(isFileBusy = true) }
            val result = modRepository.importModFromUri(appContext, uri)
            _uiState.update { it.copy(isFileBusy = false) }
            result.onSuccess { installed ->
                if (commandBus.isEngineReady.value && installed.enabled) {
                    dispatchModLoad(installed)
                }
                showNotice("Imported & activated '${installed.manifest.name}' v${installed.manifest.version}")
            }.onFailure { err ->
                showNotice("Mod import blocked: ${err.message ?: "Invalid archive"}")
            }
        }
    }

    fun deleteExternalMod(context: Context, modId: String) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            if (commandBus.isEngineReady.value) {
                commandBus.dispatch(CommandProtocol.MOD_UNLOAD, JSONObject().put("id", modId))
            }
            val result = modRepository.deleteExternalMod(appContext, modId)
            result.onSuccess {
                showNotice("Removed mod '$modId'")
            }.onFailure { err ->
                showNotice(err.message ?: "Failed to remove mod")
            }
        }
    }

    fun clearModLogs() {
        modRepository.clearLogs()
    }

    fun dispatchModAction(modId: String, actionId: String, value: Any?) {
        // Optimistically update declarative UI control value for smooth slider/toggle feedback
        val mod = modRepository.installedMods.value.firstOrNull { it.id == modId }
        val control = mod?.manifest?.uiPanel?.firstOrNull { it.action == actionId || it.id == actionId }
        if (control != null && value != null) {
            val stateKey = "$modId:${control.id}"
            _uiState.update { state ->
                state.copy(modControlValues = state.modControlValues + (stateKey to value))
            }
        }
        viewModelScope.launch {
            val paramsObj = JSONObject().apply {
                if (value != null) {
                    put("value", value)
                }
            }
            val payload = JSONObject().apply {
                put("modId", modId)
                put("actionId", actionId)
                put("params", paramsObj)
            }
            val res = commandBus.dispatch(CommandProtocol.MOD_ACTION, payload)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyModMaterialPreset(presetId: String, objectId: String?) {
        viewModelScope.launch {
            val payload = JSONObject().apply {
                put("presetId", presetId)
                if (!objectId.isNullOrBlank()) put("objectId", objectId)
            }
            val res = commandBus.dispatch(CommandProtocol.MOD_APPLY_MATERIAL_PRESET, payload)
            if (res.ok) {
                val presetName = modRepository.materialPresets.value.firstOrNull { it.id == presetId }?.name ?: presetId
                showNotice("Applied '$presetName'")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun toggleSimulationRunning() {
        val nextAction = if (_uiState.value.simulationState.running) "pause" else "play"
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.SIMULATION_CONTROL,
                JSONObject().put("action", nextAction)
            )
        }
    }

    fun resetSimulation() {
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.SIMULATION_CONTROL,
                JSONObject().put("action", "reset")
            )
            showNotice("Simulation clock reset")
        }
    }

    fun togglePerfHud() {
        _uiState.update { it.copy(showPerfHud = !it.showPerfHud) }
    }

    private fun parseModPresetsJson(array: JSONArray): List<ModMaterialPreset> {
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isEmpty()) continue
                add(
                    ModMaterialPreset(
                        id = id,
                        modId = obj.optString("modId", ""),
                        name = obj.optString("name", id),
                        category = obj.optString("category", "Mod"),
                        previewHex = obj.optString("previewHex", "#8FA3B8"),
                        animated = obj.optBoolean("animated", false)
                    )
                )
            }
        }
    }

    // ==================== EMBEDDED MCP SERVER CONTROLS ====================

    fun initializeMcpConfig(context: Context) {
        val appContext = context.applicationContext
        initializeExportManager(appContext)
        if (mcpConfigInitialized) {
            refreshLocalWifiIp()
            return
        }
        mcpConfigInitialized = true
        viewModelScope.launch {
            val store = McpConfigStore(appContext)
            val cfg = withContext(Dispatchers.IO) { store.getOrCreateConfig() }
            val ip = withContext(Dispatchers.IO) { McpNetworkUtils.getLocalWifiIpAddress() }
            McpRuntimeCoordinator.updateState { current ->
                current.copy(
                    bearerToken = cfg.bearerToken,
                    bindMode = if (current.isRunning) current.bindMode else cfg.bindMode,
                    requireAuth = cfg.requireAuth,
                    localWifiIp = ip
                )
            }
        }
    }

    private fun initializeExportManager(appContext: Context) {
        val manager = StudioRuntimeRegistry.getExportFileManager(appContext)
        exportFileManager = manager
        if (!exportsInitialized) {
            exportsInitialized = true
            viewModelScope.launch {
                manager.exportsFlow.collect { list ->
                    _uiState.update { it.copy(exportedFiles = list) }
                }
            }
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                manager.listExports()
            }
        }
    }

    fun buildExportDownloadUrl(entry: ExportEntry): String {
        val state = _uiState.value.mcpServerState
        val baseUrl = "http://${state.displayHost}:${state.port}"
        return McpNetworkUtils.buildDownloadUrl(
            baseUrl = baseUrl,
            exportId = entry.exportId,
            filename = entry.filename,
            requireAuth = state.requireAuth,
            bearerToken = state.bearerToken
        )
    }

    fun saveExportedFileToUri(context: Context, exportId: String, targetUri: Uri) {
        val appContext = context.applicationContext
        val manager = exportFileManager ?: StudioRuntimeRegistry.getExportFileManager(appContext).also {
            exportFileManager = it
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val file = manager.getExportFile(exportId)
                        ?: throw IllegalStateException("Export file is no longer available")
                    val out = appContext.contentResolver.openOutputStream(targetUri)
                        ?: throw IllegalStateException("Could not open destination URI for writing")
                    out.use { output ->
                        file.inputStream().use { input ->
                            input.copyTo(output, bufferSize = 16 * 1024)
                        }
                        output.flush()
                    }
                    file.name
                }
            }
            res.onSuccess { name ->
                showNotice("Saved '$name' to phone storage")
            }.onFailure { err ->
                showNotice("Save failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    fun shareExportedFile(context: Context, entry: ExportEntry) {
        val manager = exportFileManager ?: StudioRuntimeRegistry.getExportFileManager(context.applicationContext).also {
            exportFileManager = it
        }
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { manager.getExportFile(entry.exportId) }
            if (file == null || !file.isFile) {
                showNotice("Export file '${entry.filename}' not found on disk")
                return@launch
            }
            runCatching {
                val authority = "${context.packageName}.fileprovider"
                val contentUri = FileProvider.getUriForFile(context, authority, file)
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = entry.mimeType
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_SUBJECT, entry.filename)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(sendIntent, "Share ${entry.filename}")
                if (context !is android.app.Activity) {
                    chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }.onFailure { err ->
                showNotice("Share failed: ${err.message ?: "No share handler"}")
            }
        }
    }

    fun deleteExportedFile(context: Context, exportId: String) {
        val manager = exportFileManager ?: StudioRuntimeRegistry.getExportFileManager(context.applicationContext).also {
            exportFileManager = it
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { manager.deleteExport(exportId) }
            if (res.deletedCount > 0) {
                showNotice("Deleted exported file")
            }
        }
    }

    fun clearAllExports(context: Context) {
        val manager = exportFileManager ?: StudioRuntimeRegistry.getExportFileManager(context.applicationContext).also {
            exportFileManager = it
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) { manager.deleteAll() }
            showNotice("Cleared ${res.deletedCount} exported file(s)")
        }
    }

    fun toggleMcpServer(context: Context, enable: Boolean) {
        val appContext = context.applicationContext
        if (enable) {
            viewModelScope.launch {
                val store = McpConfigStore(appContext)
                val cfg = withContext(Dispatchers.IO) { store.getOrCreateConfig() }
                val ip = withContext(Dispatchers.IO) { McpNetworkUtils.getLocalWifiIpAddress() }
                val targetMode = McpRuntimeCoordinator.serverState.value.bindMode
                McpRuntimeCoordinator.updateState {
                    it.copy(
                        bearerToken = cfg.bearerToken,
                        requireAuth = cfg.requireAuth,
                        localWifiIp = ip,
                        isStarting = true,
                        lastError = null
                    )
                }
                McpServerService.startServer(appContext, targetMode)
            }
        } else {
            McpServerService.stopServer(appContext)
        }
    }

    fun setMcpRequireAuth(context: Context, required: Boolean) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val store = McpConfigStore(appContext)
            withContext(Dispatchers.IO) { store.setRequireAuth(required) }
            McpRuntimeCoordinator.updateState { it.copy(requireAuth = required) }
            if (McpRuntimeCoordinator.serverState.value.isRunning) {
                McpServerService.notifyConfigChanged(appContext)
            }
            showNotice(
                if (required) "Auth ON: Token required (Header, ?token=, or /mcp/{token})"
                else "Auth OFF: Open access on /mcp"
            )
        }
    }

    fun setMcpBindMode(context: Context, mode: McpBindMode) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val store = McpConfigStore(appContext)
            withContext(Dispatchers.IO) { store.setBindMode(mode) }
            val ip = withContext(Dispatchers.IO) { McpNetworkUtils.getLocalWifiIpAddress() }
            val wasRunning = McpRuntimeCoordinator.serverState.value.isRunning
            McpRuntimeCoordinator.updateState {
                it.copy(bindMode = mode, localWifiIp = ip)
            }
            if (wasRunning) {
                McpServerService.startServer(appContext, mode)
                showNotice("Restarted MCP Server on ${mode.host}:${McpServerState.DEFAULT_PORT}")
            }
        }
    }

    fun regenerateMcpToken(context: Context) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val store = McpConfigStore(appContext)
            val newToken = withContext(Dispatchers.IO) { store.regenerateToken() }
            McpRuntimeCoordinator.updateState { it.copy(bearerToken = newToken) }
            if (McpRuntimeCoordinator.serverState.value.isRunning) {
                McpServerService.notifyTokenRotated(appContext)
            }
            showNotice("Generated new secure Bearer token")
        }
    }

    fun refreshLocalWifiIp() {
        viewModelScope.launch {
            val ip = withContext(Dispatchers.IO) { McpNetworkUtils.getLocalWifiIpAddress() }
            McpRuntimeCoordinator.updateState { it.copy(localWifiIp = ip) }
        }
    }

    fun clearMcpLogs() {
        McpRuntimeCoordinator.clearLogs()
    }

    // ==================== MATERIAL PBR & LIGHTING ====================

    fun updateMaterial(objectId: String, material: MaterialPbr) {
        viewModelScope.launch {
            val scene = _uiState.value.scene
            val selectedMeshIds = scene.selectedIds.filter { id ->
                scene.objects.firstOrNull { it.id == id }?.primitiveType?.isMesh == true
            }
            val targetIds = if (selectedMeshIds.size > 1 && selectedMeshIds.contains(objectId)) {
                selectedMeshIds
            } else null
            val res = sessionService.updateMaterial(objectId, material, targetIds)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyBuiltInMaterialPreset(presetId: String) {
        viewModelScope.launch {
            val scene = _uiState.value.scene
            val meshIds = scene.selectedIds.filter { id ->
                scene.objects.firstOrNull { it.id == id }?.primitiveType?.isMesh == true
            }.ifEmpty {
                listOfNotNull(scene.activeObject?.takeIf { it.primitiveType.isMesh }?.id)
            }
            if (meshIds.isEmpty()) {
                showNotice("Select a 3D mesh first to apply material preset")
                return@launch
            }
            val res = sessionService.applyBuiltInMaterialPreset(presetId, meshIds)
            if (res.ok) {
                val presetName = com.example.data.MaterialPresetCatalog.findById(presetId)?.name ?: presetId
                val suffix = if (meshIds.size > 1) " (${meshIds.size} meshes)" else ""
                showNotice("Applied $presetName$suffix")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun configureEnvironment(preset: String?, intensity: Float?) {
        viewModelScope.launch {
            val res = sessionService.configureEnvironment(preset, intensity)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applySolidifyModifier(
        objectId: String,
        thickness: Float = 0.08f,
        offset: Float = -1.0f,
        fillRim: Boolean = true
    ) {
        viewModelScope.launch {
            val res = sessionService.applyMeshModifier(
                objectId = objectId,
                modifier = "solidify",
                thickness = thickness,
                offset = offset,
                fillRim = fillRim
            )
            if (res.ok) {
                showNotice("Solidify applied (${String.format(java.util.Locale.US, "%.2f", thickness)}m)")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun addLight(type: PrimitiveType) {
        _uiState.update { it.copy(showAddPrimitiveSheet = false) }
        viewModelScope.launch {
            val res = sessionService.addLight(type)
            if (res.ok) {
                showNotice("Added ${type.displayName}")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun updateLight(objectId: String, light: LightParams) {
        viewModelScope.launch {
            val res = sessionService.updateLight(objectId, light)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun setStudioLight(enabled: Boolean, intensity: Float) {
        viewModelScope.launch {
            sessionService.setStudioLight(enabled, intensity)
        }
    }

    fun notifySideInspectorOpen(open: Boolean) {
        viewModelScope.launch {
            sessionService.setSideInspectorOpen(open)
        }
    }

    fun notifyViewportLayout(
        sideInspectorOpen: Boolean,
        rightInsetDp: Int,
        topInsetDp: Int,
        zenMode: Boolean
    ) {
        viewModelScope.launch {
            sessionService.setViewportLayout(
                sideInspectorOpen = sideInspectorOpen,
                rightInsetDp = rightInsetDp,
                topInsetDp = topInsetDp,
                zenMode = zenMode
            )
        }
    }

    // ==================== FILE I/O (SAF + MCP LOCAL EXPORT) ====================

    fun savePblendProject(context: Context, uri: Uri) {
        runFileOperation {
            projectFileService.savePblendToUri(context, uri)
        }
    }

    fun loadPblendProject(context: Context, uri: Uri) {
        runFileOperation {
            projectFileService.loadPblendFromUri(context, uri)
        }
    }

    fun exportGlb(context: Context, uri: Uri) {
        runFileOperation {
            projectFileService.exportGlbToUri(context, uri)
        }
    }

    fun exportMp4Video(
        context: Context,
        uri: Uri,
        resolution: VideoResolution = VideoResolution.HD_720P
    ) {
        _uiState.update {
            it.copy(
                showFileSheet = false,
                isFileBusy = true,
                videoExportProgress = VideoExportProgress(
                    active = true,
                    currentFrame = 0,
                    totalFrames = (_uiState.value.scene.animation.endFrame - _uiState.value.scene.animation.startFrame + 1).coerceAtLeast(1),
                    label = "Preparing MP4 (${resolution.wireName})..."
                )
            )
        }
        viewModelScope.launch {
            val res = projectFileService.exportMp4ToUri(
                context = context,
                uri = uri,
                resolution = resolution
            ) { current, total ->
                _uiState.update { state ->
                    state.copy(
                        videoExportProgress = VideoExportProgress(
                            active = true,
                            currentFrame = current,
                            totalFrames = total,
                            label = "Rendering Frame $current / $total"
                        )
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isFileBusy = false,
                    videoExportProgress = VideoExportProgress(active = false)
                )
            }
            showNotice(res.message)
        }
    }

    fun exportObj(context: Context, uri: Uri) {
        runFileOperation {
            projectFileService.exportObjToUri(context, uri)
        }
    }

    fun import3DModel(context: Context, uri: Uri) {
        onImportFilesSelected(context, listOf(uri))
    }

    fun onImportFilesSelected(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val names = projectFileService.resolveDisplayNames(context, uris)
        _uiState.update {
            it.copy(
                showFileSheet = false,
                pendingImportUris = uris,
                pendingImportFileNames = names
            )
        }
    }

    fun updateImportOptions(options: ImportOptions) {
        _uiState.update { it.copy(importOptions = options) }
    }

    fun dismissImportOptions() {
        _uiState.update { it.copy(pendingImportUris = emptyList(), pendingImportFileNames = emptyList()) }
    }

    fun dismissImportReport() {
        _uiState.update { it.copy(lastImportReport = null) }
    }

    fun confirmAndRunModelImport(context: Context) {
        val uris = _uiState.value.pendingImportUris
        val options = _uiState.value.importOptions
        if (uris.isEmpty()) return

        _uiState.update {
            it.copy(
                pendingImportUris = emptyList(),
                pendingImportFileNames = emptyList(),
                isFileBusy = true,
                modelImportProgress = ModelImportProgress(
                    active = true,
                    progress = 0.02f,
                    stage = "Memulai impor model 3D..."
                )
            )
        }

        viewModelScope.launch {
            val outcome = projectFileService.importModelFromUris(
                context = context,
                uris = uris,
                options = options
            ) { progress, stage ->
                _uiState.update { state ->
                    state.copy(
                        modelImportProgress = ModelImportProgress(
                            active = true,
                            progress = progress,
                            stage = stage
                        )
                    )
                }
            }
            _uiState.update {
                it.copy(
                    isFileBusy = false,
                    modelImportProgress = ModelImportProgress(active = false),
                    lastImportReport = outcome.report
                )
            }
            showNotice(outcome.message)
        }
    }

    suspend fun exportToLocalFile(
        context: Context,
        format: String,
        filename: String
    ): FileOperationResult = projectFileService.exportToLocalFile(context, format, filename)

    private fun runFileOperation(block: suspend () -> FileOperationResult) {
        _uiState.update { it.copy(showFileSheet = false, isFileBusy = true) }
        viewModelScope.launch {
            val result = block()
            _uiState.update { it.copy(isFileBusy = false) }
            showNotice(result.message)
        }
    }

    // ==================== TIMELINE, ANIMATION & VFX STUDIO ====================

    fun toggleTimelineExpanded() {
        _uiState.update { it.copy(isTimelineExpanded = !it.isTimelineExpanded) }
    }

    fun toggleTimelinePlayPause() {
        val action = if (_uiState.value.scene.animation.playing) "pause" else "play"
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("action", action)
            )
        }
    }

    fun stopAndRewindTimeline() {
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("action", "stop")
            )
        }
    }

    fun toggleTimelineLoop() {
        val next = !_uiState.value.scene.animation.loop
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("loop", next)
            )
        }
    }

    fun seekTimelineFrame(frame: Int) {
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("currentFrame", frame.coerceAtLeast(0))
            )
        }
    }

    fun setTimelineFps(fps: Int) {
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("fps", fps)
            )
        }
    }

    fun setTimelineEndFrame(endFrame: Int) {
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.ANIMATION_CONFIGURE_TIMELINE,
                JSONObject().put("endFrame", endFrame.coerceAtLeast(10))
            )
        }
    }

    fun toggleKeyframeAtCurrentFrame() {
        val activeObj = _uiState.value.scene.activeObject
        if (activeObj == null) {
            showNotice("Select an object first to keyframe")
            return
        }
        val anim = _uiState.value.scene.animation
        val hasKeyHere = anim.currentFrame in anim.activeObjectKeyframeFrames
        viewModelScope.launch {
            if (hasKeyHere) {
                val res = commandBus.dispatch(
                    CommandProtocol.ANIMATION_REMOVE_KEYFRAMES_AT_FRAME,
                    JSONObject().apply {
                        put("targetId", activeObj.id)
                        put("frame", anim.currentFrame)
                    }
                )
                if (res.ok) showNotice("Removed keyframe at Frame ${anim.currentFrame}")
            } else {
                val res = commandBus.dispatch(
                    CommandProtocol.ANIMATION_CAPTURE_CURRENT_KEYFRAMES,
                    JSONObject().put("targetId", activeObj.id)
                )
                if (res.ok) {
                    showNotice("Keyframed '${activeObj.name}' at Frame ${anim.currentFrame}")
                } else if (res.error != null) {
                    showNotice(res.error)
                }
            }
        }
    }

    fun applyQuickMotionPreset(presetId: String) {
        val activeObj = _uiState.value.scene.activeObject
        if (presetId != "camera_dolly_zoom" && activeObj == null) {
            showNotice("Select an object first for '$presetId'")
            return
        }
        val anim = _uiState.value.scene.animation
        viewModelScope.launch {
            val payload = JSONObject().apply {
                put("preset", presetId)
                if (activeObj != null) put("target_id", activeObj.id)
                put("start_frame", anim.startFrame)
                put("end_frame", anim.endFrame)
            }
            val res = commandBus.dispatch(CommandProtocol.ANIMATION_APPLY_PRESET, payload)
            if (res.ok) {
                showNotice("Applied motion preset '$presetId'")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun spawnVfxPreset(presetId: String) {
        val anim = _uiState.value.scene.animation
        val activeId = _uiState.value.scene.activeObjectId
        viewModelScope.launch {
            val payload = JSONObject().apply {
                put("preset", presetId)
                put("trigger_frame", anim.currentFrame)
                if (activeId != null) put("target_object_id", activeId)
            }
            val res = commandBus.dispatch(CommandProtocol.VFX_SPAWN_PRESET, payload)
            if (res.ok) {
                showNotice("Spawned VFX '$presetId' at F${anim.currentFrame}")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun updateVfxLayerTriggerFrame(layerId: String, triggerFrame: Int) {
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.VFX_UPDATE_LAYER,
                JSONObject().apply {
                    put("id", layerId)
                    put("triggerFrame", triggerFrame.coerceAtLeast(0))
                }
            )
        }
    }

    fun removeVfxLayer(layerId: String) {
        viewModelScope.launch {
            val res = commandBus.dispatch(
                CommandProtocol.VFX_REMOVE_LAYER,
                JSONObject().put("id", layerId)
            )
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun updatePostProcessing(
        bloomEnabled: Boolean? = null,
        bloomStrength: Float? = null,
        bloomThreshold: Float? = null,
        vignette: Float? = null,
        chromaticAberration: Float? = null
    ) {
        val pp = JSONObject().apply {
            if (bloomEnabled != null) put("bloom_enabled", bloomEnabled)
            if (bloomStrength != null) put("bloom_strength", bloomStrength.toDouble())
            if (bloomThreshold != null) put("bloom_threshold", bloomThreshold.toDouble())
            if (vignette != null) put("vignette", vignette.toDouble())
            if (chromaticAberration != null) put("chromatic_aberration", chromaticAberration.toDouble())
        }
        viewModelScope.launch {
            commandBus.dispatch(
                CommandProtocol.VFX_TRIGGER_SCREEN_FX,
                JSONObject().put("post_process", pp)
            )
        }
    }

    // ==================== WORKSPACE & EDIT MODE ====================

    fun selectWorkspaceMode(mode: WorkspaceMode) {
        if (mode == _uiState.value.workspaceMode) return
        if (mode == WorkspaceMode.EDIT) {
            val active = _uiState.value.scene.activeObject
            if (active == null || !active.primitiveType.isMesh) {
                showNotice("Select a mesh object to enter Edit Mode")
                return
            }
            if (active.locked) {
                showNotice("Unlock '${active.name}' before entering Edit Mode")
                return
            }
            _uiState.update { it.copy(showSliceBar = false) }
            viewModelScope.launch {
                val res = sessionService.setWorkspaceMode(
                    mode = WorkspaceMode.EDIT,
                    objectId = active.id,
                    selectionMode = _uiState.value.scene.editState.selectionMode
                )
                if (!res.ok && res.error != null) {
                    showNotice(res.error)
                }
            }
        } else {
            _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
            viewModelScope.launch {
                sessionService.setWorkspaceMode(WorkspaceMode.OBJECT)
            }
        }
    }

    fun setSelectionMode(mode: SelectionMode) {
        viewModelScope.launch {
            sessionService.setSelectionMode(mode)
        }
    }

    fun selectAllEditElements() {
        viewModelScope.launch {
            sessionService.selectAllOrNone()
        }
    }

    fun selectFacesByNormal(normal: Vec3, label: String) {
        viewModelScope.launch {
            val res = sessionService.selectFacesByNormal(normal)
            if (res.ok) {
                val count = res.result.optJSONArray("selectedIndices")?.length() ?: 0
                showNotice("Selected $count $label face(s)")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun toggleEditOpBar(mode: EditOpBarMode) {
        val current = _uiState.value
        if (!current.isEditMode) return
        val requiresSelection = mode == EditOpBarMode.EXTRUDE || mode == EditOpBarMode.INSET
        if (requiresSelection && current.scene.editState.selectedIndices.isEmpty()) {
            val targetLabel = current.scene.editState.selectionMode.label.lowercase()
            showNotice("Select at least one $targetLabel first")
            return
        }
        if (mode == EditOpBarMode.INSET && current.scene.editState.selectionMode != SelectionMode.FACE) {
            showNotice("Switch to Face selection mode to use Inset")
            return
        }
        val nextMode = if (current.activeEditOpBar == mode) EditOpBarMode.NONE else mode
        _uiState.update { it.copy(activeEditOpBar = nextMode) }
        viewModelScope.launch {
            when (nextMode) {
                EditOpBarMode.LOOP_CUT -> sessionService.setEditInteractiveTool("loop_cut", axis = "y", cuts = 1, slide = 0f)
                EditOpBarMode.KNIFE_SPLIT -> sessionService.setEditInteractiveTool("knife")
                else -> sessionService.setEditInteractiveTool(null)
            }
        }
    }

    fun dismissEditOpBar() {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        if (_uiState.value.isEditMode) {
            viewModelScope.launch {
                sessionService.setEditInteractiveTool(null)
            }
        }
    }

    fun applyExtrude(distance: Float) {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch {
            val res = sessionService.extrudeSelection(distance)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyInset(thickness: Float, depth: Float) {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch {
            val res = sessionService.insetSelection(thickness, depth)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun previewLoopCut(axis: String, cuts: Int, slide: Float) {
        if (!_uiState.value.isEditMode) return
        viewModelScope.launch {
            sessionService.previewLoopCut(axis = axis, cuts = cuts, slide = slide)
        }
    }

    fun applyLoopCut(cuts: Int, slide: Float, axis: String) {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch {
            val res = sessionService.applyLoopCut(cuts = cuts, slide = slide, axis = axis)
            if (res.ok) {
                showNotice("Loop Cut applied ($cuts cut${if (cuts > 1) "s" else ""})")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyKnifeSplit() {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch {
            val res = sessionService.applyKnifeSplit()
            if (res.ok) {
                showNotice("Split face cleanly")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyMergeByDistance(threshold: Float) {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch {
            val res = sessionService.applyMergeByDistance(threshold)
            if (res.ok) {
                val removed = res.result.optInt("removedVertices", 0)
                showNotice(
                    if (removed > 0) "Welded $removed vertex/vertices"
                    else "No vertices within threshold"
                )
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun separateEditSelection(mode: String = "by_selection") {
        val state = _uiState.value
        val objId = state.scene.editState.editObjectId ?: state.scene.activeObjectId
        if (objId.isNullOrBlank()) {
            showNotice("No active mesh object to separate")
            return
        }
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch {
            val res = sessionService.separateObject(objId, mode)
            if (res.ok) {
                showNotice(
                    if (mode == "by_loose_parts") "Separated into loose objects"
                    else "Separated selection to new object"
                )
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun toggleSliceBar() {
        val state = _uiState.value
        if (state.isEditMode) return
        val selectedMeshes = state.scene.objects.filter { it.id in state.scene.selectedIds && it.primitiveType.isMesh }
        if (selectedMeshes.size != 1) {
            showNotice("Select exactly 1 mesh object to Slice / Bisect")
            return
        }
        _uiState.update { it.copy(showSliceBar = !it.showSliceBar) }
    }

    fun dismissSliceBar() {
        _uiState.update { it.copy(showSliceBar = false) }
    }

    fun joinSelectedObjects() {
        val state = _uiState.value
        val selectedMeshes = state.scene.objects.filter { it.id in state.scene.selectedIds && it.primitiveType.isMesh }
        if (selectedMeshes.size < 2) {
            showNotice("Select at least 2 mesh objects to Join")
            return
        }
        val target = selectedMeshes.firstOrNull { it.id == state.scene.activeObjectId } ?: selectedMeshes.first()
        val operands = selectedMeshes.filter { it.id != target.id }.map { it.id }
        viewModelScope.launch {
            val res = sessionService.joinObjects(target.id, operands)
            if (res.ok) {
                showNotice("Joined ${operands.size + 1} meshes into '${target.name}'")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun booleanSelectedObjects(operation: String) {
        val state = _uiState.value
        val selectedMeshes = state.scene.objects.filter { it.id in state.scene.selectedIds && it.primitiveType.isMesh }
        if (selectedMeshes.size < 2) {
            showNotice("Select at least 2 mesh objects for Boolean $operation")
            return
        }
        val target = selectedMeshes.firstOrNull { it.id == state.scene.activeObjectId } ?: selectedMeshes.first()
        val operands = selectedMeshes.filter { it.id != target.id }.map { it.id }
        viewModelScope.launch {
            val res = sessionService.booleanObjects(operation, target.id, operands)
            if (res.ok) {
                showNotice("Boolean ${operation.replaceFirstChar { it.uppercase() }} applied on '${target.name}'")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyBisectObject(
        axis: String,
        offset: Float,
        fillCap: Boolean,
        splitIntoTwo: Boolean,
        clearSide: String
    ) {
        val state = _uiState.value
        val target = state.scene.objects.firstOrNull { it.id in state.scene.selectedIds && it.primitiveType.isMesh }
            ?: state.scene.activeObject?.takeIf { it.primitiveType.isMesh }
        if (target == null) {
            showNotice("Select a mesh object to Slice")
            return
        }
        val normal = when (axis.lowercase()) {
            "x" -> Vec3(1f, 0f, 0f)
            "z" -> Vec3(0f, 0f, 1f)
            else -> Vec3(0f, 1f, 0f)
        }
        val origin = Vec3(
            x = target.position.x + normal.x * offset,
            y = target.position.y + normal.y * offset,
            z = target.position.z + normal.z * offset
        )
        _uiState.update { it.copy(showSliceBar = false) }
        viewModelScope.launch {
            val res = sessionService.bisectObject(
                objectId = target.id,
                planeOrigin = origin,
                planeNormal = normal,
                fillCap = fillCap,
                splitIntoTwo = splitIntoTwo,
                clearSide = if (splitIntoTwo) "none" else clearSide
            )
            if (res.ok) {
                showNotice(
                    if (splitIntoTwo) "Sliced '${target.name}' into 2 objects"
                    else "Sliced '${target.name}'"
                )
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applySubdivide() {
        viewModelScope.launch {
            val res = sessionService.subdivideSelection()
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyDeleteEditSelection() {
        viewModelScope.launch {
            val res = sessionService.deleteEditSelection()
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyMergeVertices() {
        viewModelScope.launch {
            val res = sessionService.mergeSelectedVertices()
            if (res.ok) {
                showNotice("Merged vertices to center")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun toggleShadeSmooth() {
        val state = _uiState.value
        if (state.isEditMode) {
            val next = !state.scene.editState.shadeSmooth
            viewModelScope.launch {
                val res = sessionService.setEditShadeSmooth(next)
                if (res.ok) {
                    showNotice(if (next) "Shade Smooth enabled" else "Shade Flat enabled")
                }
            }
        } else {
            val active = state.scene.activeObject ?: return
            if (!active.primitiveType.isMesh) return
            val next = !active.shadeSmooth
            viewModelScope.launch {
                val res = sessionService.setObjectShadeSmooth(active.id, next)
                if (res.ok) {
                    showNotice(if (next) "Shade Smooth enabled" else "Shade Flat enabled")
                }
            }
        }
    }

    fun transformEditSelection(
        deltaPosition: Vec3 = Vec3.ZERO,
        deltaRotationDeg: Vec3 = Vec3.ZERO,
        scale: Vec3 = Vec3.ONE
    ) {
        viewModelScope.launch {
            val res = sessionService.transformEditSelection(deltaPosition, deltaRotationDeg, scale)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    // ==================== OBJECT MODE & VIEWPORT ====================

    fun setShadingMode(mode: ShadingMode) {
        viewModelScope.launch { sessionService.setShadingMode(mode) }
    }

    fun cycleShadingMode() {
        val next = when (_uiState.value.scene.shadingMode) {
            ShadingMode.WIREFRAME -> ShadingMode.SOLID
            ShadingMode.SOLID -> ShadingMode.MATERIAL_PREVIEW
            ShadingMode.MATERIAL_PREVIEW -> ShadingMode.WIREFRAME
        }
        setShadingMode(next)
        showNotice("Shading: ${next.label}")
    }

    fun alignSelectedObjects() {
        val scene = _uiState.value.scene
        val selected = scene.objects.filter { it.id in scene.selectedIds && !it.locked }
        if (selected.size < 2) {
            showNotice("Select 2+ unlocked objects to align")
            return
        }
        val anchor = scene.activeObject?.takeIf { it.id in scene.selectedIds } ?: selected.first()
        viewModelScope.launch {
            selected.forEach { obj ->
                if (obj.id != anchor.id) {
                    sessionService.setTransform(
                        objectId = obj.id,
                        position = Vec3(anchor.position.x, obj.position.y, anchor.position.z),
                        rotationDeg = obj.rotationDeg,
                        scale = obj.scale
                    )
                }
            }
            showNotice("Aligned ${selected.size} objects to '${anchor.name}' XZ")
        }
    }

    fun setTransformTool(tool: TransformTool) {
        _uiState.update { it.copy(activeEditOpBar = EditOpBarMode.NONE) }
        viewModelScope.launch { sessionService.setTransformTool(tool) }
    }

    fun setAxisConstraint(axis: AxisConstraint) {
        viewModelScope.launch { sessionService.setAxisConstraint(axis) }
    }

    fun toggleSnap() {
        val current = _uiState.value.scene
        viewModelScope.launch { sessionService.setSnap(!current.snapEnabled, current.snapStep) }
    }

    fun setSnapStep(step: Float) {
        viewModelScope.launch { sessionService.setSnap(true, step) }
    }

    fun toggleMultiSelect() {
        val next = !_uiState.value.scene.multiSelectEnabled
        viewModelScope.launch { sessionService.setMultiSelect(next) }
    }

    fun setCameraPreset(preset: CameraPreset) {
        viewModelScope.launch { sessionService.setCameraPreset(preset) }
    }

    fun toggleCameraProjection() {
        val next = if (_uiState.value.scene.cameraProjection == CameraProjection.PERSPECTIVE) {
            CameraProjection.ORTHOGRAPHIC
        } else {
            CameraProjection.PERSPECTIVE
        }
        viewModelScope.launch { sessionService.setCameraProjection(next) }
    }

    fun frameSelected() {
        viewModelScope.launch { sessionService.frameSelected() }
    }

    fun resetCamera() {
        viewModelScope.launch { sessionService.resetCamera() }
    }

    fun addPrimitive(params: PrimitiveParams) {
        _uiState.update { it.copy(showAddPrimitiveSheet = false) }
        viewModelScope.launch {
            val result = sessionService.addPrimitive(params)
            if (!result.ok && result.error != null) {
                showNotice(result.error)
            }
        }
    }

    fun selectObjectFromOutliner(objectId: String) {
        val multi = _uiState.value.scene.multiSelectEnabled
        viewModelScope.launch {
            sessionService.selectObjects(listOf(objectId), toggle = multi)
        }
    }

    fun updateObjectTransform(
        objectId: String,
        position: Vec3,
        rotationDeg: Vec3,
        scale: Vec3
    ) {
        viewModelScope.launch {
            sessionService.setTransform(objectId, position, rotationDeg, scale)
        }
    }

    fun resetActiveTransform(objectId: String) {
        viewModelScope.launch { sessionService.resetTransform(objectId) }
    }

    fun setObjectVisibility(objectId: String, visible: Boolean) {
        viewModelScope.launch { sessionService.setVisibility(objectId, visible) }
    }

    fun setObjectLocked(objectId: String, locked: Boolean) {
        viewModelScope.launch { sessionService.setLocked(objectId, locked) }
    }

    fun setObjectColor(objectId: String, colorHex: String) {
        viewModelScope.launch { sessionService.setColor(objectId, colorHex) }
    }

    fun renameObject(objectId: String, newName: String) {
        _uiState.update { it.copy(renameTarget = null) }
        viewModelScope.launch {
            val res = sessionService.renameObject(objectId, newName)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun duplicateObjects(ids: List<String>) {
        viewModelScope.launch {
            val res = sessionService.duplicateObjects(ids)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun deleteObjects(ids: List<String>) {
        viewModelScope.launch {
            val res = sessionService.deleteObjects(ids)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun setParent(objectId: String, parentId: String?) {
        _uiState.update { it.copy(parentTarget = null) }
        viewModelScope.launch {
            val res = sessionService.setParent(objectId, parentId)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun groupSelectedObjects() {
        viewModelScope.launch {
            val res = sessionService.groupSelection()
            if (res.ok) {
                showNotice("Grouped selected objects")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun undo() {
        viewModelScope.launch {
            val res = sessionService.undo()
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun redo() {
        viewModelScope.launch {
            val res = sessionService.redo()
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun toggleMainTab(tab: StudioMainTab) {
        _uiState.update { current ->
            val closing = current.activeMainTab == tab
            val nextTab = if (closing) null else tab
            val smartInspectSub = if (nextTab == StudioMainTab.INSPECT) {
                resolveDefaultInspectSubTab(current.scene.activeObject, current.inspectSubTab)
            } else {
                current.inspectSubTab
            }
            current.copy(
                activeMainTab = nextTab,
                inspectSubTab = smartInspectSub,
                isDrawerExpanded = nextTab != null,
                isZenMode = false,
                scriptEditor = current.scriptEditor.copy(
                    isOpen = nextTab == StudioMainTab.SCRIPT,
                    isFullscreen = if (nextTab == StudioMainTab.SCRIPT) current.scriptEditor.isFullscreen else false
                )
            )
        }
    }

    fun openMainTab(tab: StudioMainTab) {
        _uiState.update { current ->
            val smartInspectSub = if (tab == StudioMainTab.INSPECT) {
                resolveDefaultInspectSubTab(current.scene.activeObject, current.inspectSubTab)
            } else {
                current.inspectSubTab
            }
            current.copy(
                activeMainTab = tab,
                inspectSubTab = smartInspectSub,
                isDrawerExpanded = true,
                isZenMode = false,
                scriptEditor = current.scriptEditor.copy(
                    isOpen = tab == StudioMainTab.SCRIPT,
                    isFullscreen = if (tab == StudioMainTab.SCRIPT) current.scriptEditor.isFullscreen else false
                )
            )
        }
    }

    fun closeActivePanel() {
        _uiState.update { current ->
            current.copy(
                activeMainTab = null,
                isDrawerExpanded = false,
                scriptEditor = current.scriptEditor.copy(isOpen = false, isFullscreen = false)
            )
        }
    }

    fun selectInspectSubTab(subTab: InspectSubTab) {
        _uiState.update { it.copy(inspectSubTab = subTab) }
    }

    fun selectFxSubTab(subTab: FxSubTab) {
        _uiState.update { it.copy(fxSubTab = subTab) }
    }

    fun setPortraitSheetFraction(fraction: Float) {
        _uiState.update { it.copy(portraitSheetFraction = fraction.coerceIn(0.36f, 0.86f)) }
    }

    fun toggleZenMode() {
        _uiState.update { current ->
            val nextZen = !current.isZenMode
            current.copy(
                isZenMode = nextZen,
                activeMainTab = if (nextZen) null else current.activeMainTab,
                isDrawerExpanded = if (nextZen) false else current.isDrawerExpanded,
                isTimelineExpanded = if (nextZen) false else current.isTimelineExpanded,
                scriptEditor = if (nextZen) current.scriptEditor.copy(isOpen = false, isFullscreen = false) else current.scriptEditor
            )
        }
    }

    fun exitZenMode() {
        _uiState.update { it.copy(isZenMode = false) }
    }

    private fun resolveDefaultInspectSubTab(active: SceneObject?, current: InspectSubTab): InspectSubTab {
        return when {
            active == null -> if (current == InspectSubTab.PARTICLE) InspectSubTab.TRANSFORM else current
            active.primitiveType.isParticleEmitter -> InspectSubTab.PARTICLE
            active.primitiveType.isPhysicsFluidHelper -> InspectSubTab.PHYSICS
            active.primitiveType.isLight -> InspectSubTab.TRANSFORM
            current == InspectSubTab.PARTICLE -> InspectSubTab.TRANSFORM
            else -> current
        }
    }

    fun toggleDrawerExpanded() {
        _uiState.update { current ->
            val nextOpen = current.activeMainTab == null
            current.copy(
                isDrawerExpanded = nextOpen,
                activeMainTab = if (nextOpen) StudioMainTab.INSPECT else null
            )
        }
    }

    fun setDrawerExpanded(expanded: Boolean) {
        _uiState.update { current ->
            current.copy(
                isDrawerExpanded = expanded,
                activeMainTab = if (expanded) (current.activeMainTab ?: StudioMainTab.INSPECT) else null
            )
        }
    }

    fun selectInspectorTab(tab: InspectorTab, expandIfCollapsed: Boolean = true) {
        val mappedMain = when (tab) {
            InspectorTab.OUTLINER -> StudioMainTab.SCENE
            InspectorTab.PROPERTIES, InspectorTab.MATERIAL, InspectorTab.PARTICLE, InspectorTab.PHYSICS -> StudioMainTab.INSPECT
            InspectorTab.VFX_ANIM, InspectorTab.MOD_TOOLS, InspectorTab.MODS -> StudioMainTab.FX
        }
        val mappedInspect = when (tab) {
            InspectorTab.PROPERTIES -> InspectSubTab.TRANSFORM
            InspectorTab.MATERIAL -> InspectSubTab.MATERIAL
            InspectorTab.PARTICLE -> InspectSubTab.PARTICLE
            InspectorTab.PHYSICS -> InspectSubTab.PHYSICS
            else -> _uiState.value.inspectSubTab
        }
        val mappedFx = when (tab) {
            InspectorTab.VFX_ANIM -> FxSubTab.VFX
            InspectorTab.MOD_TOOLS, InspectorTab.MODS -> FxSubTab.MODS
            else -> _uiState.value.fxSubTab
        }
        _uiState.update { current ->
            current.copy(
                activeInspectorTab = tab,
                activeMainTab = if (expandIfCollapsed) mappedMain else current.activeMainTab,
                inspectSubTab = mappedInspect,
                fxSubTab = mappedFx,
                isDrawerExpanded = if (expandIfCollapsed) true else current.isDrawerExpanded
            )
        }
    }

    fun openAddPrimitiveSheet() {
        _uiState.update { it.copy(showAddPrimitiveSheet = true) }
    }

    fun dismissAddPrimitiveSheet() {
        _uiState.update { it.copy(showAddPrimitiveSheet = false) }
    }

    fun openFileSheet() {
        _uiState.update { it.copy(showFileSheet = true) }
    }

    fun dismissFileSheet() {
        _uiState.update { it.copy(showFileSheet = false) }
    }

    fun openMcpDialog() {
        openMainTab(StudioMainTab.MCP)
    }

    fun dismissMcpDialog() {
        _uiState.update {
            it.copy(
                showMcpDialog = false,
                activeMainTab = if (it.activeMainTab == StudioMainTab.MCP) null else it.activeMainTab
            )
        }
    }

    fun requestRename(obj: SceneObject) {
        _uiState.update { it.copy(renameTarget = obj) }
    }

    fun dismissRenameDialog() {
        _uiState.update { it.copy(renameTarget = null) }
    }

    fun requestParentPicker(obj: SceneObject) {
        _uiState.update { it.copy(parentTarget = obj) }
    }

    fun dismissParentDialog() {
        _uiState.update { it.copy(parentTarget = null) }
    }

    // ==================== PARTICLE EMITTER ACTIONS ====================

    fun openCustomParticleBuilder() {
        _uiState.update { it.copy(showAddPrimitiveSheet = false, showCustomParticleDialog = true) }
    }

    fun dismissCustomParticleBuilder() {
        _uiState.update { it.copy(showCustomParticleDialog = false) }
    }

    fun addCustomParticleEmitter(displayName: String, config: ParticleEmitterConfig) {
        _uiState.update {
            it.copy(
                showCustomParticleDialog = false,
                showAddPrimitiveSheet = false
            )
        }
        viewModelScope.launch {
            val res = sessionService.createParticleEmitter(
                preset = "custom",
                name = displayName.trim().ifBlank { null },
                config = config.copy(preset = "custom").toJson()
            )
            if (res.ok) {
                _uiState.update {
                    it.copy(
                        activeInspectorTab = InspectorTab.PARTICLE,
                        activeMainTab = StudioMainTab.INSPECT,
                        inspectSubTab = InspectSubTab.PARTICLE,
                        isDrawerExpanded = true
                    )
                }
                val label = displayName.trim().ifBlank { "Custom Particle" }
                showNotice("Created '$label'")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun addParticleEmitter(preset: String = "fire", displayName: String? = null) {
        if (preset == "custom") {
            openCustomParticleBuilder()
            return
        }
        _uiState.update { it.copy(showAddPrimitiveSheet = false) }
        viewModelScope.launch {
            val res = sessionService.createParticleEmitter(
                preset = preset,
                name = displayName
            )
            if (res.ok) {
                _uiState.update {
                    it.copy(
                        activeInspectorTab = InspectorTab.PARTICLE,
                        activeMainTab = StudioMainTab.INSPECT,
                        inspectSubTab = InspectSubTab.PARTICLE,
                        isDrawerExpanded = true
                    )
                }
                val label = ParticleEmitterConfig.PRESETS.firstOrNull { it.first == preset }?.second ?: "Custom"
                showNotice("Added $label Particle Emitter")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun updateParticleEmitterConfig(emitterId: String, config: ParticleEmitterConfig) {
        viewModelScope.launch {
            val res = sessionService.updateParticleEmitter(emitterId, config.toJson())
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun applyParticlePreset(emitterId: String, preset: String) {
        viewModelScope.launch {
            val res = sessionService.updateParticleEmitter(
                emitterId,
                JSONObject().put("preset", preset)
            )
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun triggerParticleBurst(emitterId: String, count: Int? = null) {
        viewModelScope.launch {
            val res = sessionService.triggerParticleBurst(emitterId, count)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun resetParticleEmitter(emitterId: String) {
        viewModelScope.launch {
            val res = sessionService.resetParticleEmitter(emitterId)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    // ==================== IN-APP SCRIPTING ACTIONS ====================

    fun openScriptEditor() {
        openMainTab(StudioMainTab.SCRIPT)
    }

    fun closeScriptEditor() {
        _uiState.update {
            it.copy(
                activeMainTab = if (it.activeMainTab == StudioMainTab.SCRIPT) null else it.activeMainTab,
                isDrawerExpanded = if (it.activeMainTab == StudioMainTab.SCRIPT) false else it.isDrawerExpanded,
                scriptEditor = it.scriptEditor.copy(isOpen = false, isFullscreen = false)
            )
        }
    }

    fun toggleScriptEditorFullscreen() {
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(isFullscreen = !it.scriptEditor.isFullscreen))
        }
    }

    fun updateScriptCode(newCode: String) {
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(code = newCode))
        }
    }

    fun updateScriptName(newName: String) {
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(scriptName = newName))
        }
    }

    fun setScriptReplacePrevious(replace: Boolean) {
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(replacePrevious = replace))
        }
    }

    fun setScriptAutoRunOnLoad(autoRun: Boolean) {
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(autoRunOnLoad = autoRun))
        }
    }

    fun loadScriptTemplate(templateId: String) {
        val tpl = ScriptingApiDocs.BUILTIN_TEMPLATES.firstOrNull { it.id == templateId } ?: return
        _uiState.update {
            it.copy(
                scriptEditor = it.scriptEditor.copy(
                    scriptId = tpl.id,
                    scriptName = tpl.name,
                    code = tpl.code,
                    lastError = null
                )
            )
        }
        showNotice("Loaded template: ${tpl.name}")
    }

    fun loadSavedScript(entry: SavedScriptEntry) {
        _uiState.update {
            it.copy(
                scriptEditor = it.scriptEditor.copy(
                    scriptId = entry.id,
                    scriptName = entry.name,
                    code = entry.code,
                    autoRunOnLoad = entry.autoRunOnLoad,
                    lastError = null
                )
            )
        }
        showNotice("Loaded script: ${entry.name}")
    }

    fun runCurrentScript() {
        val editor = _uiState.value.scriptEditor
        if (editor.code.isBlank()) {
            showNotice("Script is empty")
            return
        }
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(isExecuting = true, lastError = null))
        }
        viewModelScope.launch {
            val res = sessionService.runScript(
                code = editor.code,
                scriptId = editor.scriptId.ifBlank { "default_script" },
                name = editor.scriptName.ifBlank { editor.scriptId },
                replacePrevious = editor.replacePrevious,
                saveToProject = true,
                autoRunOnLoad = editor.autoRunOnLoad
            )
            val execMs = res.result.optDouble("executionTimeMs", 0.0)
            val errMsg = if (!res.ok) res.error
            else if (res.result.has("error") && !res.result.isNull("error")) res.result.optString("error").ifBlank { null }
            else null

            _uiState.update { state ->
                state.copy(
                    scriptEditor = state.scriptEditor.copy(
                        isExecuting = false,
                        lastExecutionMs = execMs,
                        lastError = errMsg
                    )
                )
            }
            if (errMsg != null) {
                showNotice("Script error: $errMsg")
            } else {
                val objCount = res.result.optJSONArray("createdObjectIds")?.length() ?: 0
                showNotice("Script ran in ${String.format(java.util.Locale.US, "%.1f", execMs)}ms ($objCount obj)")
            }
        }
    }

    fun stopCurrentScript(removeObjects: Boolean = true) {
        val id = _uiState.value.scriptEditor.scriptId.ifBlank { "default_script" }
        viewModelScope.launch {
            val res = sessionService.stopScript(id, removeObjects)
            if (res.ok) {
                showNotice("Stopped script '$id'")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun stopAllScripts(removeObjects: Boolean = true) {
        viewModelScope.launch {
            val res = sessionService.stopAllScripts(removeObjects)
            if (res.ok) {
                showNotice("Stopped all active scripts")
            } else if (res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun saveCurrentScript(context: Context) {
        val editor = _uiState.value.scriptEditor
        val appContext = context.applicationContext
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    scriptRepository.saveScript(
                        context = appContext,
                        rawId = editor.scriptId.ifBlank { editor.scriptName },
                        name = editor.scriptName.ifBlank { "Untitled Script" },
                        code = editor.code,
                        autoRunOnLoad = editor.autoRunOnLoad
                    )
                }
            }
            saved.fold(
                onSuccess = { entry ->
                    _uiState.update {
                        it.copy(
                            scriptEditor = it.scriptEditor.copy(
                                scriptId = entry.id,
                                scriptName = entry.name
                            )
                        )
                    }
                    sessionService.saveProjectScript(
                        scriptId = entry.id,
                        name = entry.name,
                        code = entry.code,
                        autoRunOnLoad = entry.autoRunOnLoad
                    )
                    showNotice("Saved '${entry.name}' (${entry.id}.js)")
                },
                onFailure = { err ->
                    showNotice("Save failed: ${err.message ?: "Error"}")
                }
            )
        }
    }

    fun deleteSavedScript(context: Context, scriptId: String) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            val deleted = withContext(Dispatchers.IO) {
                scriptRepository.deleteScript(appContext, scriptId)
            }
            if (deleted) {
                showNotice("Deleted saved script '$scriptId'")
            }
        }
    }

    fun clearScriptLogs() {
        _uiState.update {
            it.copy(scriptEditor = it.scriptEditor.copy(consoleLogs = emptyList(), lastError = null))
        }
    }

    // ==================== UNIFIED PHYSICS & 3D FLUID ====================

    fun togglePhysicsPlayPause() {
        val nextAction = if (_uiState.value.scene.physics.playing) "pause" else "play"
        viewModelScope.launch {
            val res = sessionService.configurePhysicsWorld(JSONObject().put("action", nextAction))
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun stepPhysicsFrame() {
        viewModelScope.launch {
            val res = sessionService.configurePhysicsWorld(JSONObject().put("action", "step"))
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun resetPhysicsWorld() {
        viewModelScope.launch {
            val res = sessionService.configurePhysicsWorld(JSONObject().put("action", "reset"))
            if (res.ok) showNotice("Physics & fluid reset to initial state")
            else if (res.error != null) showNotice(res.error)
        }
    }

    fun togglePhysicsDebugColliders() {
        val next = !_uiState.value.scene.physics.showDebugColliders
        viewModelScope.launch {
            val res = sessionService.configurePhysicsWorld(
                JSONObject()
                    .put("action", "configure")
                    .put("showDebugColliders", next)
            )
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun setPhysicsGravityPreset(preset: String) {
        viewModelScope.launch {
            val res = sessionService.configurePhysicsWorld(
                JSONObject()
                    .put("action", "configure")
                    .put("gravityPreset", preset)
            )
            if (res.ok) showNotice("Gravity preset: $preset")
            else if (res.error != null) showNotice(res.error)
        }
    }

    fun setPhysicsGroundPlane(enabled: Boolean) {
        viewModelScope.launch {
            val res = sessionService.configurePhysicsWorld(
                JSONObject()
                    .put("action", "configure")
                    .put("groundPlane", enabled)
            )
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun runPhysicsDiagnostics() {
        viewModelScope.launch {
            val res = sessionService.queryPhysics("diagnose")
            if (!res.ok) {
                showNotice(res.error ?: "Physics diagnostics failed")
                return@launch
            }
            val diag = res.result
            val issues = diag.optJSONArray("issues")
            val warnings = diag.optJSONArray("warnings")
            val summary = buildString {
                appendLine("Health: ${if (diag.optBoolean("healthy", true)) "OK (No Critical Issues)" else "Attention Needed"}")
                appendLine("Rigid Bodies: ${diag.optInt("rigidBodyCount", 0)} • Constraints: ${diag.optInt("constraintCount", 0)}")
                appendLine("Fluid Domains: ${diag.optInt("fluidDomainCount", 0)} • Active Particles: ${diag.optInt("fluidParticleCount", 0)}")
                if (issues != null && issues.length() > 0) {
                    appendLine()
                    appendLine("Issues (${issues.length()}):")
                    for (i in 0 until issues.length()) {
                        val item = issues.optJSONObject(i)
                        if (item != null) {
                            appendLine("• [${item.optString("severity", "warn")}] ${item.optString("message")}")
                        } else {
                            appendLine("• ${issues.optString(i)}")
                        }
                    }
                }
                if (warnings != null && warnings.length() > 0) {
                    appendLine()
                    appendLine("Warnings (${warnings.length()}):")
                    for (i in 0 until warnings.length()) {
                        appendLine("• ${warnings.optString(i)}")
                    }
                }
                if ((issues == null || issues.length() == 0) && (warnings == null || warnings.length() == 0)) {
                    appendLine()
                    appendLine("All colliders, scales, constraints, and fluid domains passed stability checks.")
                }
            }.trim()
            _uiState.update { it.copy(physicsDiagnosticsReport = summary) }
        }
    }

    fun dismissPhysicsDiagnostics() {
        _uiState.update { it.copy(physicsDiagnosticsReport = null) }
    }

    fun bakePhysicsAndFluidToTimeline(startFrame: Int = 0, endFrame: Int? = null) {
        if (_uiState.value.isPhysicsBaking) return
        val anim = _uiState.value.scene.animation
        val targetEnd = (endFrame ?: anim.endFrame.coerceIn(30, 180)).coerceAtLeast(startFrame + 10)
        _uiState.update { it.copy(isPhysicsBaking = true) }
        viewModelScope.launch {
            val payload = JSONObject()
                .put("startFrame", startFrame)
                .put("endFrame", targetEnd)
                .put("fps", anim.fps.coerceIn(15, 60))
                .put("bakeRigidBodies", true)
                .put("bakeFluid", true)
            val res = sessionService.bakePhysicsAndFluid(payload)
            _uiState.update { it.copy(isPhysicsBaking = false) }
            if (res.ok) {
                val rb = res.result.optInt("bakedRigidBodies", 0)
                val ff = res.result.optInt("bakedFluidFrames", 0)
                showNotice("Baked $rb rigid bodies & $ff fluid frames (0..$targetEnd)")
            } else {
                showNotice(res.error ?: "Bake failed")
            }
        }
    }

    fun updateRigidBody(objectId: String, patch: JSONObject) {
        viewModelScope.launch {
            val res = sessionService.setRigidBody(objectId, patch)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            } else {
                val warn = res.result.optString("warning").ifBlank { null }
                if (warn != null) showNotice(warn)
            }
        }
    }

    fun addPhysicsConstraint(type: String, bodyAId: String, bodyBId: String, breakForce: Float = 0f) {
        viewModelScope.launch {
            val payload = JSONObject()
                .put("type", type)
                .put("bodyAId", bodyAId)
                .put("bodyBId", bodyBId)
                .put("collideConnected", false)
            if (breakForce > 0f) payload.put("breakForce", breakForce.toDouble())
            val res = sessionService.addPhysicsConstraint(payload)
            if (res.ok) showNotice("Added $type constraint")
            else showNotice(res.error ?: "Failed to add constraint")
        }
    }

    fun removePhysicsConstraint(constraintId: String) {
        viewModelScope.launch {
            val res = sessionService.removePhysicsConstraint(constraintId)
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun updateCloth(objectId: String, patch: JSONObject) {
        viewModelScope.launch {
            val res = sessionService.setupCloth(objectId, patch)
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun setObjectFluidRole(objectId: String, role: String, patch: JSONObject = JSONObject()) {
        viewModelScope.launch {
            val res = sessionService.setFluidRole(objectId, role, patch)
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun updateFluidDomain(domainId: String, patch: JSONObject) {
        viewModelScope.launch {
            val payload = JSONObject(patch.toString())
                .put("action", "update_domain")
                .put("domainId", domainId)
            val res = sessionService.setupFluid(payload)
            if (!res.ok && res.error != null) showNotice(res.error)
        }
    }

    fun freezeFluidToMesh(domainId: String) {
        viewModelScope.launch {
            val payload = JSONObject()
                .put("action", "freeze_to_mesh")
                .put("domainId", domainId)
            val res = sessionService.setupFluid(payload)
            if (res.ok) {
                val meshName = res.result.optString("name", "FrozenLiquid")
                showNotice("Frozen liquid saved as editable mesh '$meshName'")
            } else {
                showNotice(res.error ?: "Freeze failed (run simulation first)")
            }
        }
    }

    fun toggleObjectAsLiquid(objectId: String, enabled: Boolean) {
        viewModelScope.launch {
            if (enabled) {
                val res = sessionService.setupFluid(
                    JSONObject()
                        .put("action", "make_liquid")
                        .put("objectId", objectId)
                )
                if (res.ok) {
                    showNotice("Object converted to 3D Liquid (adjustable viscosity & buoyancy)")
                } else if (res.error != null) {
                    showNotice(res.error)
                }
            } else {
                val res = sessionService.setFluidRole(objectId, "none", JSONObject())
                if (res.ok) {
                    showNotice("Restored solid object")
                } else if (res.error != null) {
                    showNotice(res.error)
                }
            }
        }
    }

    fun updateObjectLiquidProperty(objectId: String, patch: JSONObject) {
        viewModelScope.launch {
            val payload = JSONObject(patch.toString())
                .put("action", "update_liquid")
                .put("objectId", objectId)
            val res = sessionService.setupFluid(payload)
            if (!res.ok && res.error != null) {
                showNotice(res.error)
            }
        }
    }

    fun fillObjectWithLiquid(objectId: String) {
        viewModelScope.launch {
            val payload = JSONObject()
                .put("action", "add_geometry_volume")
                .put("objectId", objectId)
            val res = sessionService.setupFluid(payload)
            if (res.ok) showNotice("Filled mesh volume with 3D fluid particles")
            else showNotice(res.error ?: "Failed to fill volume")
        }
    }

    fun quickLiquidSetup(preset: String = "water") {
        dismissAddPrimitiveSheet()
        viewModelScope.launch {
            val payload = JSONObject()
                .put("action", "quick_setup")
                .put("preset", preset)
            val res = sessionService.setupFluid(payload)
            if (res.ok) {
                selectInspectorTab(InspectorTab.PHYSICS, expandIfCollapsed = true)
                showNotice("Quick 3D Liquid Setup created (Domain + Inflow + Hollow Glass)")
            } else {
                showNotice(res.error ?: "Quick Liquid Setup failed")
            }
        }
    }

    fun addFluidHelperObject(action: String) {
        dismissAddPrimitiveSheet()
        viewModelScope.launch {
            val res = sessionService.setupFluid(JSONObject().put("action", action))
            if (res.ok) {
                selectInspectorTab(InspectorTab.PHYSICS, expandIfCollapsed = true)
                val label = when (action) {
                    "create_domain" -> "Fluid Domain"
                    "add_inflow" -> "Fluid Inflow"
                    "add_outflow" -> "Fluid Outflow"
                    else -> "Fluid Object"
                }
                showNotice("Added $label")
            } else {
                showNotice(res.error ?: "Failed to add fluid object")
            }
        }
    }

    fun addForceFieldObject(fieldType: String) {
        dismissAddPrimitiveSheet()
        viewModelScope.launch {
            val payload = JSONObject()
                .put("mode", "create_force_field")
                .put("fieldType", fieldType)
                .put("strength", if (fieldType == "wind") 12.0 else 15.0)
                .put("radius", 8.0)
            val res = sessionService.applyPhysicsForce(payload)
            if (res.ok) {
                selectInspectorTab(InspectorTab.PHYSICS, expandIfCollapsed = true)
                showNotice("Added ${fieldType.replaceFirstChar { it.uppercase() }} Force Field")
            } else {
                showNotice(res.error ?: "Failed to add force field")
            }
        }
    }

    fun triggerExplosionAtSelected() {
        val pos = _uiState.value.scene.activeObject?.position ?: Vec3(0f, 1f, 0f)
        viewModelScope.launch {
            val payload = JSONObject()
                .put("mode", "explosion_blast")
                .put("position", JSONArray().put(pos.x.toDouble()).put(pos.y.toDouble()).put(pos.z.toDouble()))
                .put("radius", 6.0)
                .put("strength", 28.0)
                .put("upwardLift", 6.0)
            val res = sessionService.applyPhysicsForce(payload)
            if (res.ok) showNotice("Explosion blast triggered!")
            else if (res.error != null) showNotice(res.error)
        }
    }

    fun showNotice(message: String) {
        _uiState.update { it.copy(statusNotice = message) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(statusNotice = null) }
    }
}
