package com.example.mcp

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

enum class McpBindMode(
    val host: String,
    val label: String,
    val subtitle: String
) {
    LOCAL(
        host = "127.0.0.1",
        label = "Local (HP)",
        subtitle = "127.0.0.1 — AI Agent on this device only"
    ),
    LAN(
        host = "0.0.0.0",
        label = "LAN Wi-Fi",
        subtitle = "0.0.0.0 — AI Agent from PC on same Wi-Fi"
    );

    companion object {
        fun fromName(raw: String?): McpBindMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LOCAL
    }
}

data class McpServerState(
    val isRunning: Boolean = false,
    val isStarting: Boolean = false,
    val bindMode: McpBindMode = McpBindMode.LOCAL,
    val port: Int = DEFAULT_PORT,
    val localWifiIp: String? = null,
    val bearerToken: String = "",
    val requireAuth: Boolean = false,
    val lastError: String? = null
) {
    val displayHost: String
        get() = when (bindMode) {
            McpBindMode.LOCAL -> "127.0.0.1"
            McpBindMode.LAN -> localWifiIp ?: "0.0.0.0"
        }

    val endpointUrl: String
        get() = "http://$displayHost:$port/mcp"

    val endpointUrlWithToken: String
        get() = if (bearerToken.isNotBlank()) "$endpointUrl?token=$bearerToken" else endpointUrl

    val bindLabel: String
        get() = "${bindMode.host}:$port"

    companion object {
        const val DEFAULT_PORT = 8765
    }
}

data class McpLogEntry(
    val id: Long,
    val timestampMs: Long,
    val method: String,
    val toolName: String?,
    val success: Boolean,
    val durationMs: Long,
    val summary: String
)

data class McpRequestContext(
    val baseUrl: String,
    val requireAuth: Boolean = false,
    val bearerToken: String = ""
)

data class McpToolExecutionResult(
    val isError: Boolean,
    val textPayload: String,
    val imageBase64: String? = null,
    val imageMimeType: String? = null,
    val summary: String = ""
)

/**
 * Thread-safe process-wide state holder bridging McpServerService (Ktor CIO) and StudioViewModel (Compose UI).
 */
object McpRuntimeCoordinator {
    private const val MAX_LOG_ENTRIES = 120
    private val logIdSeq = AtomicLong(1L)

    private val _serverState = MutableStateFlow(McpServerState())
    val serverState: StateFlow<McpServerState> = _serverState.asStateFlow()

    private val _logs = MutableStateFlow<List<McpLogEntry>>(emptyList())
    val logs: StateFlow<List<McpLogEntry>> = _logs.asStateFlow()

    fun updateState(transform: (McpServerState) -> McpServerState) {
        _serverState.update(transform)
    }

    fun appendLog(
        method: String,
        toolName: String?,
        success: Boolean,
        durationMs: Long,
        summary: String
    ) {
        val entry = McpLogEntry(
            id = logIdSeq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            method = method,
            toolName = toolName,
            success = success,
            durationMs = durationMs,
            summary = summary
        )
        _logs.update { current ->
            val next = listOf(entry) + current
            if (next.size > MAX_LOG_ENTRIES) next.take(MAX_LOG_ENTRIES) else next
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }
}
