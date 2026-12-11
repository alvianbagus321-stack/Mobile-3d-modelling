package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.engine.StudioRuntimeRegistry
import com.example.mcp.McpAuthSource
import com.example.mcp.McpBindMode
import com.example.mcp.McpConfigStore
import com.example.mcp.McpNetworkUtils
import com.example.mcp.McpProtocolHandler
import com.example.mcp.McpRuntimeCoordinator
import com.example.mcp.McpServerState
import com.example.mcp.McpToolExecutor
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.header
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Android Foreground Service hosting the Embedded Ktor CIO MCP Server.
 * Keeps the server alive with a persistent notification (and quick Stop action)
 * while the user switches to an AI Agent app on the phone or connects from a PC over Wi-Fi.
 */
class McpServerService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()

    private lateinit var configStore: McpConfigStore
    private lateinit var protocolHandler: McpProtocolHandler

    @Volatile
    private var activeBearerToken: String = ""

    @Volatile
    private var activeRequireAuth: Boolean = false

    private var ktorServer: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null

    override fun onCreate() {
        super.onCreate()
        configStore = McpConfigStore(applicationContext)
        val executor = McpToolExecutor(
            appContext = applicationContext,
            commandBus = StudioRuntimeRegistry.commandBus,
            projectFileService = StudioRuntimeRegistry.projectFileService,
            modRepository = StudioRuntimeRegistry.modRepository
        )
        protocolHandler = McpProtocolHandler(executor)
        serviceScope.launch {
            StudioRuntimeRegistry.modRepository.ensureInitialized(applicationContext)
        }
        ensureNotificationChannel()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    stopKtorServerInternal()
                    stopForegroundCompat()
                    stopSelf()
                }
                return START_NOT_STICKY
            }

            ACTION_RELOAD_TOKEN, ACTION_RELOAD_CONFIG -> {
                serviceScope.launch {
                    val cfg = configStore.getOrCreateConfig()
                    activeBearerToken = cfg.bearerToken
                    activeRequireAuth = cfg.requireAuth
                    McpRuntimeCoordinator.updateState {
                        it.copy(
                            bearerToken = cfg.bearerToken,
                            requireAuth = cfg.requireAuth
                        )
                    }
                    McpRuntimeCoordinator.appendLog(
                        method = "server.auth",
                        toolName = null,
                        success = true,
                        durationMs = 0L,
                        summary = if (intent.action == ACTION_RELOAD_TOKEN) {
                            "Bearer token rotated"
                        } else {
                            "Auth requirement: ${if (cfg.requireAuth) "ON (Token required)" else "OFF (Open access)"}"
                        }
                    )
                }
                return START_STICKY
            }

            else -> {
                val requestedMode = intent?.getStringExtra(EXTRA_BIND_MODE)?.let { McpBindMode.fromName(it) }
                val port = intent?.getIntExtra(EXTRA_PORT, McpServerState.DEFAULT_PORT)
                    ?: McpServerState.DEFAULT_PORT

                val initialHost = requestedMode?.host ?: McpBindMode.LOCAL.host
                startForegroundCompat(buildNotification("Starting MCP server on $initialHost:$port…"))

                serviceScope.launch {
                    startKtorServerInternal(requestedMode, port)
                }
                return START_STICKY
            }
        }
    }

    private suspend fun handleMcpPost(call: ApplicationCall, pathToken: String?) {
        val authHeader = call.request.header(HttpHeaders.Authorization)
        val queryToken = call.request.queryParameters["token"]
        val authResult = McpConfigStore.authenticateRequest(
            requireAuth = activeRequireAuth,
            expectedToken = activeBearerToken,
            authorizationHeader = authHeader,
            queryToken = queryToken,
            pathToken = pathToken
        )

        if (authResult == McpAuthSource.REJECTED) {
            McpRuntimeCoordinator.appendLog(
                method = "auth",
                toolName = null,
                success = false,
                durationMs = 0L,
                summary = "401 Unauthorized (invalid or missing token)"
            )
            val errBody = McpProtocolHandler.jsonRpcError(
                id = JsonNull,
                code = -32001,
                message = "Unauthorized: supply token via 'Authorization: Bearer <TOKEN>', '?token=<TOKEN>', or '/mcp/<TOKEN>'"
            )
            call.respondText(
                text = errBody.toString(),
                contentType = ContentType.Application.Json,
                status = HttpStatusCode.Unauthorized
            )
            return
        }

        val rawBody = runCatching { call.receiveText() }.getOrElse {
            val errBody = McpProtocolHandler.jsonRpcError(
                id = JsonNull,
                code = -32700,
                message = "Failed to read request body"
            )
            call.respondText(
                text = errBody.toString(),
                contentType = ContentType.Application.Json,
                status = HttpStatusCode.BadRequest
            )
            return
        }

        if (rawBody.length > MAX_BODY_CHARS) {
            val errBody = McpProtocolHandler.jsonRpcError(
                id = JsonNull,
                code = -32600,
                message = "Payload too large (max 2MB)"
            )
            call.respondText(
                text = errBody.toString(),
                contentType = ContentType.Application.Json,
                status = HttpStatusCode.PayloadTooLarge
            )
            return
        }

        val response = protocolHandler.handleRequestBody(rawBody)
        if (response.body == null) {
            call.respond(HttpStatusCode.fromValue(response.statusCode))
        } else {
            call.respondText(
                text = response.body.toString(),
                contentType = ContentType.Application.Json,
                status = HttpStatusCode.fromValue(response.statusCode)
            )
        }
    }

    private suspend fun handleMcpGet(call: ApplicationCall, pathToken: String?) {
        val authHeader = call.request.header(HttpHeaders.Authorization)
        val queryToken = call.request.queryParameters["token"]
        val authResult = McpConfigStore.authenticateRequest(
            requireAuth = activeRequireAuth,
            expectedToken = activeBearerToken,
            authorizationHeader = authHeader,
            queryToken = queryToken,
            pathToken = pathToken
        )
        if (authResult == McpAuthSource.REJECTED) {
            call.respond(HttpStatusCode.Unauthorized)
            return
        }
        call.response.header(HttpHeaders.Allow, "POST")
        val info = buildJsonObject {
            put("status", "ready")
            put("protocol", "MCP Streamable HTTP (JSON-RPC 2.0)")
            put("authRequired", activeRequireAuth)
            put("hint", "Send POST /mcp with JSON-RPC 2.0 body")
        }
        call.respondText(
            text = info.toString(),
            contentType = ContentType.Application.Json,
            status = HttpStatusCode.MethodNotAllowed
        )
    }

    private suspend fun startKtorServerInternal(
        requestedMode: McpBindMode?,
        port: Int
    ) = lifecycleMutex.withLock {
        stopKtorServerUnsafe()

        val persisted = configStore.getOrCreateConfig()
        val bindMode = requestedMode ?: persisted.bindMode
        activeBearerToken = persisted.bearerToken
        activeRequireAuth = persisted.requireAuth
        val wifiIp = McpNetworkUtils.getLocalWifiIpAddress()

        McpRuntimeCoordinator.updateState {
            it.copy(
                isStarting = true,
                isRunning = false,
                bindMode = bindMode,
                port = port,
                localWifiIp = wifiIp,
                bearerToken = persisted.bearerToken,
                requireAuth = persisted.requireAuth,
                lastError = null
            )
        }

        try {
            val server = embeddedServer(CIO, port = port, host = bindMode.host) {
                install(ContentNegotiation) {
                    json(
                        Json {
                            ignoreUnknownKeys = true
                            encodeDefaults = true
                            prettyPrint = false
                        }
                    )
                }

                routing {
                    post("/mcp") {
                        handleMcpPost(call, pathToken = null)
                    }

                    post("/mcp/{token}") {
                        handleMcpPost(call, pathToken = call.parameters["token"])
                    }

                    get("/mcp") {
                        handleMcpGet(call, pathToken = null)
                    }

                    get("/mcp/{token}") {
                        handleMcpGet(call, pathToken = call.parameters["token"])
                    }
                }
            }

            server.start(wait = false)
            ktorServer = server

            val endpointText = if (bindMode == McpBindMode.LAN) {
                "http://${wifiIp ?: "0.0.0.0"}:$port/mcp (LAN)"
            } else {
                "http://127.0.0.1:$port/mcp (Local)"
            }
            startForegroundCompat(buildNotification("Listening on $endpointText"))

            McpRuntimeCoordinator.updateState {
                it.copy(
                    isStarting = false,
                    isRunning = true,
                    bindMode = bindMode,
                    port = port,
                    localWifiIp = wifiIp,
                    bearerToken = persisted.bearerToken,
                    requireAuth = persisted.requireAuth,
                    lastError = null
                )
            }
            McpRuntimeCoordinator.appendLog(
                method = "server.start",
                toolName = null,
                success = true,
                durationMs = 0L,
                summary = "Listening on ${bindMode.host}:$port (Auth ${if (persisted.requireAuth) "ON" else "OFF"})"
            )
        } catch (err: Exception) {
            val msg = err.message ?: "Failed to bind ${bindMode.host}:$port"
            McpRuntimeCoordinator.updateState {
                it.copy(
                    isStarting = false,
                    isRunning = false,
                    lastError = msg
                )
            }
            McpRuntimeCoordinator.appendLog(
                method = "server.error",
                toolName = null,
                success = false,
                durationMs = 0L,
                summary = msg
            )
            stopForegroundCompat()
            stopSelf()
        }
    }

    private suspend fun stopKtorServerInternal() = lifecycleMutex.withLock {
        stopKtorServerUnsafe()
    }

    private fun stopKtorServerUnsafe() {
        val current = ktorServer
        ktorServer = null
        if (current != null) {
            runCatching { current.stop(gracePeriodMillis = 250L, timeoutMillis = 900L) }
            McpRuntimeCoordinator.appendLog(
                method = "server.stop",
                toolName = null,
                success = true,
                durationMs = 0L,
                summary = "MCP server stopped"
            )
        }
        McpRuntimeCoordinator.updateState {
            it.copy(isStarting = false, isRunning = false)
        }
    }

    override fun onDestroy() {
        stopKtorServerUnsafe()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(NOTIFICATION_CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                getString(R.string.mcp_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.mcp_notif_channel_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(statusLine: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            100,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, McpServerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.mcp_notif_title))
            .setContentText(statusLine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.mcp_notif_action_stop),
                stopPending
            )
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    }

    companion object {
        const val ACTION_START = "com.example.mcp.ACTION_START"
        const val ACTION_STOP = "com.example.mcp.ACTION_STOP"
        const val ACTION_RELOAD_TOKEN = "com.example.mcp.ACTION_RELOAD_TOKEN"
        const val ACTION_RELOAD_CONFIG = "com.example.mcp.ACTION_RELOAD_CONFIG"
        const val EXTRA_BIND_MODE = "extra_bind_mode"
        const val EXTRA_PORT = "extra_port"

        private const val NOTIFICATION_CHANNEL_ID = "meshforge_mcp_server_channel"
        private const val NOTIFICATION_ID = 4087
        private const val MAX_BODY_CHARS = 2 * 1024 * 1024

        fun startServer(context: Context, bindMode: McpBindMode, port: Int = McpServerState.DEFAULT_PORT) {
            val intent = Intent(context.applicationContext, McpServerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_BIND_MODE, bindMode.name)
                putExtra(EXTRA_PORT, port)
            }
            context.applicationContext.startForegroundService(intent)
        }

        fun stopServer(context: Context) {
            val intent = Intent(context.applicationContext, McpServerService::class.java).apply {
                action = ACTION_STOP
            }
            context.applicationContext.startService(intent)
        }

        fun notifyTokenRotated(context: Context) {
            val intent = Intent(context.applicationContext, McpServerService::class.java).apply {
                action = ACTION_RELOAD_TOKEN
            }
            context.applicationContext.startService(intent)
        }

        fun notifyConfigChanged(context: Context) {
            val intent = Intent(context.applicationContext, McpServerService::class.java).apply {
                action = ACTION_RELOAD_CONFIG
            }
            context.applicationContext.startService(intent)
        }
    }
}
