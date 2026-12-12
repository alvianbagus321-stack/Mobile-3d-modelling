package com.example.mcp

import com.example.mods.ModMcpToolSchema
import com.example.scripting.ScriptingApiDocs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

data class McpHttpResponse(
    val statusCode: Int,
    val body: JsonObject? = null
)

/**
 * Abstraction over tool & resource execution so McpProtocolHandler can be tested
 * cleanly on the JVM without requiring a live Android WebView.
 */
interface McpExecutionPort {
    fun getActiveModTools(): List<ModMcpToolSchema>
    suspend fun executeTool(
        toolName: String,
        args: JsonObject,
        requestContext: McpRequestContext? = null
    ): McpToolExecutionResult
    suspend fun readCurrentSceneJson(): Result<String>
    suspend fun readInstalledModsJson(): Result<String>
    suspend fun readScriptingApiDocsMarkdown(): Result<String> = Result.success(ScriptingApiDocs.MARKDOWN)
    fun listExportedResources(): List<ExportEntry> = emptyList()
    suspend fun readExportedResource(
        uri: String,
        requestContext: McpRequestContext? = null
    ): Result<Pair<ExportEntry, String>> = Result.failure(
        NoSuchElementException("Export resource not found: '$uri'")
    )
}

/**
 * Stateless MCP Streamable HTTP (JSON-RPC 2.0) protocol handler.
 * Supports: initialize, notifications/initialized, ping, tools/list (core + active mod tools),
 * tools/call (core + mod tools), resources/list, and resources/read
 * (scene://current/json, mods://installed/json, export://{export_id}/{filename}).
 */
class McpProtocolHandler(
    private val toolExecutor: McpExecutionPort
) {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = false }

    suspend fun handleRequestBody(
        rawBody: String,
        requestContext: McpRequestContext? = null
    ): McpHttpResponse {
        val startMs = System.currentTimeMillis()
        val parsed = runCatching { jsonParser.parseToJsonElement(rawBody) }.getOrNull() as? JsonObject
            ?: return McpHttpResponse(
                statusCode = 400,
                body = jsonRpcError(JsonNull, -32700, "Parse error: expected valid JSON-RPC 2.0 object")
            )

        val jsonrpcVersion = (parsed["jsonrpc"] as? JsonPrimitive)?.content
        if (jsonrpcVersion != null && jsonrpcVersion != "2.0") {
            return McpHttpResponse(
                statusCode = 400,
                body = jsonRpcError(parsed["id"] ?: JsonNull, -32600, "Invalid Request: 'jsonrpc' must be '2.0'")
            )
        }

        val idElement: JsonElement? = parsed["id"]
        val method = (parsed["method"] as? JsonPrimitive)?.content
            ?: return McpHttpResponse(
                statusCode = 400,
                body = jsonRpcError(idElement ?: JsonNull, -32600, "Invalid Request: missing 'method'")
            )
        val params = (parsed["params"] as? JsonObject) ?: JsonObject(emptyMap())

        // MCP Notifications (no response body required; Streamable HTTP returns 202 Accepted)
        if (method == "notifications/initialized" || method.startsWith("notifications/")) {
            val elapsed = System.currentTimeMillis() - startMs
            McpRuntimeCoordinator.appendLog(
                method = method,
                toolName = null,
                success = true,
                durationMs = elapsed,
                summary = "Notification acknowledged"
            )
            return McpHttpResponse(statusCode = 202, body = null)
        }

        val responseId = idElement ?: JsonNull

        return when (method) {
            "initialize" -> {
                val result = buildJsonObject {
                    put("protocolVersion", McpToolSchemas.PROTOCOL_VERSION)
                    putJsonObject("capabilities") {
                        putJsonObject("tools") { put("listChanged", true) }
                        putJsonObject("resources") {
                            put("subscribe", false)
                            put("listChanged", true)
                        }
                    }
                    putJsonObject("serverInfo") {
                        put("name", McpToolSchemas.SERVER_NAME)
                        put("version", McpToolSchemas.SERVER_VERSION)
                    }
                }
                val elapsed = System.currentTimeMillis() - startMs
                McpRuntimeCoordinator.appendLog(
                    method = "initialize",
                    toolName = null,
                    success = true,
                    durationMs = elapsed,
                    summary = "Handshake ${McpToolSchemas.PROTOCOL_VERSION}"
                )
                McpHttpResponse(200, jsonRpcSuccess(responseId, result))
            }

            "ping" -> {
                McpHttpResponse(200, jsonRpcSuccess(responseId, buildJsonObject {}))
            }

            "tools/list" -> {
                val dynamicModTools = toolExecutor.getActiveModTools()
                val toolsArray = McpToolSchemas.buildToolsList(dynamicModTools)
                val result = buildJsonObject {
                    put("tools", toolsArray)
                }
                val elapsed = System.currentTimeMillis() - startMs
                McpRuntimeCoordinator.appendLog(
                    method = "tools/list",
                    toolName = null,
                    success = true,
                    durationMs = elapsed,
                    summary = "Listed ${toolsArray.size} tools (${dynamicModTools.size} mod)"
                )
                McpHttpResponse(200, jsonRpcSuccess(responseId, result))
            }

            "tools/call" -> {
                val toolName = (params["name"] as? JsonPrimitive)?.content
                if (toolName.isNullOrBlank()) {
                    return McpHttpResponse(
                        statusCode = 200,
                        body = jsonRpcError(responseId, -32602, "Invalid params: missing tool 'name'")
                    )
                }
                val rawArgs = params["arguments"]
                if (rawArgs != null && rawArgs !is JsonObject) {
                    return McpHttpResponse(
                        statusCode = 200,
                        body = jsonRpcError(responseId, -32602, "Invalid params: 'arguments' must be a JSON object")
                    )
                }
                val arguments = (rawArgs as? JsonObject) ?: JsonObject(emptyMap())
                val execResult = toolExecutor.executeTool(toolName, arguments, requestContext)
                val elapsed = System.currentTimeMillis() - startMs

                McpRuntimeCoordinator.appendLog(
                    method = "tools/call",
                    toolName = toolName,
                    success = !execResult.isError,
                    durationMs = elapsed,
                    summary = execResult.summary.ifBlank { if (execResult.isError) "Error" else "OK" }
                )

                val resultObj = buildJsonObject {
                    putJsonArray("content") {
                        if (!execResult.imageBase64.isNullOrBlank()) {
                            addJsonObject {
                                put("type", "image")
                                put("mimeType", execResult.imageMimeType ?: "image/png")
                                put("data", execResult.imageBase64)
                            }
                        }
                        addJsonObject {
                            put("type", "text")
                            put("text", execResult.textPayload)
                        }
                    }
                    put("isError", execResult.isError)
                }
                McpHttpResponse(200, jsonRpcSuccess(responseId, resultObj))
            }

            "resources/list" -> {
                val exported = toolExecutor.listExportedResources()
                val resourcesArray = McpToolSchemas.buildResourcesList(exported)
                val result = buildJsonObject {
                    put("resources", resourcesArray)
                }
                val elapsed = System.currentTimeMillis() - startMs
                McpRuntimeCoordinator.appendLog(
                    method = "resources/list",
                    toolName = null,
                    success = true,
                    durationMs = elapsed,
                    summary = "${resourcesArray.size} resources (${exported.size} export)"
                )
                McpHttpResponse(200, jsonRpcSuccess(responseId, result))
            }

            "resources/read" -> {
                val uri = (params["uri"] as? JsonPrimitive)?.content
                if (uri != null && uri.startsWith("export://")) {
                    val elapsed = System.currentTimeMillis() - startMs
                    return toolExecutor.readExportedResource(uri, requestContext).fold(
                        onSuccess = { (entry, blob) ->
                            McpRuntimeCoordinator.appendLog(
                                method = "resources/read",
                                toolName = uri,
                                success = true,
                                durationMs = elapsed,
                                summary = "Blob ${entry.filename} (${entry.sizeBytes}B)"
                            )
                            val result = buildJsonObject {
                                putJsonArray("contents") {
                                    addJsonObject {
                                        put("uri", uri)
                                        put("mimeType", entry.mimeType)
                                        put("blob", blob)
                                    }
                                }
                            }
                            McpHttpResponse(200, jsonRpcSuccess(responseId, result))
                        },
                        onFailure = { err ->
                            val msg = err.message ?: "Failed to read export resource"
                            val code = when (err) {
                                is NoSuchElementException, is IllegalArgumentException -> -32602
                                else -> -32000
                            }
                            McpRuntimeCoordinator.appendLog(
                                method = "resources/read",
                                toolName = uri,
                                success = false,
                                durationMs = elapsed,
                                summary = msg
                            )
                            McpHttpResponse(200, jsonRpcError(responseId, code, msg))
                        }
                    )
                }

                val (readResult, mimeType) = when (uri) {
                    McpToolSchemas.SCENE_RESOURCE_URI -> toolExecutor.readCurrentSceneJson() to "application/json"
                    McpToolSchemas.MODS_RESOURCE_URI -> toolExecutor.readInstalledModsJson() to "application/json"
                    McpToolSchemas.SCRIPTING_DOCS_RESOURCE_URI -> toolExecutor.readScriptingApiDocsMarkdown() to "text/markdown"
                    else -> {
                        val elapsed = System.currentTimeMillis() - startMs
                        McpRuntimeCoordinator.appendLog(
                            method = "resources/read",
                            toolName = uri,
                            success = false,
                            durationMs = elapsed,
                            summary = "Unknown resource URI"
                        )
                        return McpHttpResponse(
                            statusCode = 200,
                            body = jsonRpcError(
                                responseId,
                                -32602,
                                "Resource not found: '$uri'. Available: '${McpToolSchemas.SCENE_RESOURCE_URI}', '${McpToolSchemas.MODS_RESOURCE_URI}', '${McpToolSchemas.SCRIPTING_DOCS_RESOURCE_URI}', or 'export://{export_id}/{filename}'."
                            )
                        )
                    }
                }

                val elapsed = System.currentTimeMillis() - startMs
                readResult.fold(
                    onSuccess = { textContent ->
                        McpRuntimeCoordinator.appendLog(
                            method = "resources/read",
                            toolName = uri,
                            success = true,
                            durationMs = elapsed,
                            summary = "${textContent.length} chars"
                        )
                        val result = buildJsonObject {
                            putJsonArray("contents") {
                                addJsonObject {
                                    put("uri", uri)
                                    put("mimeType", mimeType)
                                    put("text", textContent)
                                }
                            }
                        }
                        McpHttpResponse(200, jsonRpcSuccess(responseId, result))
                    },
                    onFailure = { err ->
                        val msg = err.message ?: "Failed to read resource"
                        McpRuntimeCoordinator.appendLog(
                            method = "resources/read",
                            toolName = uri,
                            success = false,
                            durationMs = elapsed,
                            summary = msg
                        )
                        McpHttpResponse(200, jsonRpcError(responseId, -32000, msg))
                    }
                )
            }

            else -> {
                val elapsed = System.currentTimeMillis() - startMs
                McpRuntimeCoordinator.appendLog(
                    method = method,
                    toolName = null,
                    success = false,
                    durationMs = elapsed,
                    summary = "Method not found"
                )
                McpHttpResponse(200, jsonRpcError(responseId, -32601, "Method not found: $method"))
            }
        }
    }

    companion object {
        fun jsonRpcSuccess(id: JsonElement, result: JsonElement): JsonObject = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id)
            put("result", result)
        }

        fun jsonRpcError(id: JsonElement, code: Int, message: String): JsonObject = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id)
            putJsonObject("error") {
                put("code", code)
                put("message", message)
            }
        }
    }
}
