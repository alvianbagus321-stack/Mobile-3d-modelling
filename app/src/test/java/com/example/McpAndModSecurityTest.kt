package com.example

import com.example.mcp.McpAuthSource
import com.example.mcp.McpBindMode
import com.example.mcp.McpConfigStore
import com.example.mcp.McpExecutionPort
import com.example.mcp.McpProtocolHandler
import com.example.mcp.McpServerState
import com.example.mcp.McpToolCatalog
import com.example.mcp.McpToolExecutionResult
import com.example.mcp.McpToolSchemas
import com.example.mods.ModMcpToolSchema
import com.example.mods.ModZipValidator
import com.example.service.VideoResolution
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class McpAndModSecurityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeMcpExecutionPort(
        private val activeModTools: List<ModMcpToolSchema> = emptyList()
    ) : McpExecutionPort {
        val invokedTools = mutableListOf<Pair<String, JsonObject>>()

        override fun getActiveModTools(): List<ModMcpToolSchema> = activeModTools

        override suspend fun executeTool(toolName: String, args: JsonObject): McpToolExecutionResult {
            invokedTools += toolName to args
            return McpToolExecutionResult(
                textPayload = """{"ok":true,"tool":"$toolName"}""",
                isError = false,
                summary = "OK"
            )
        }

        override suspend fun readCurrentSceneJson(): Result<String> =
            Result.success("""{"objects":[{"id":"obj_1","name":"Cube"}]}""")

        override suspend fun readInstalledModsJson(): Result<String> =
            Result.success("""{"mods":[{"id":"smoke-simulation","enabled":true}]}""")
    }

    // ==================== 1. JSON-RPC 2.0 MCP PARSER TESTS ====================

    @Test
    fun mcp_initialize_and_notification_followJsonRpc2Spec() = runBlocking {
        val handler = McpProtocolHandler(FakeMcpExecutionPort())

        val initResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"clientInfo":{"name":"test"}}}"""
        )
        assertEquals(200, initResp.statusCode)
        val body = initResp.body!!
        assertEquals("2.0", body["jsonrpc"]?.jsonPrimitive?.content)
        assertEquals(1, body["id"]?.jsonPrimitive?.int)
        val result = body["result"]!!.jsonObject
        assertEquals(McpToolSchemas.PROTOCOL_VERSION, result["protocolVersion"]?.jsonPrimitive?.content)
        assertEquals(
            McpToolSchemas.SERVER_NAME,
            result["serverInfo"]?.jsonObject?.get("name")?.jsonPrimitive?.content
        )

        val notifResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","method":"notifications/initialized"}"""
        )
        assertEquals(202, notifResp.statusCode)
        assertNull(notifResp.body)
    }

    @Test
    fun mcp_toolsList_mergesCoreAndDynamicModTools() = runBlocking {
        val dynamicTool = ModMcpToolSchema(
            modId = "smoke-simulation",
            name = "mod_smoke_add_emitter",
            description = "Spawn smoke emitter",
            inputSchema = buildJsonObject {
                put("type", "object")
            }
        )
        val handler = McpProtocolHandler(FakeMcpExecutionPort(listOf(dynamicTool)))

        val resp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":"t1","method":"tools/list"}"""
        )
        assertEquals(200, resp.statusCode)
        val tools: JsonArray = resp.body!!["result"]!!.jsonObject["tools"]!!.jsonArray
        val names = tools.map { it.jsonObject["name"]!!.jsonPrimitive.content }.toSet()

        val expectedCore = setOf(
            "get_scene_hierarchy", "add_primitive", "transform_object", "manage_object",
            "edit_mesh", "set_material", "batch_build_commands", "set_camera",
            "get_camera_state", "capture_viewport_screenshot", "capture_multiview_sheet",
            "set_viewport_display", "manage_camera_bookmarks", "analyze_spatial_layout",
            "export_scene", "list_and_toggle_mods",
            "configure_timeline", "set_keyframes", "apply_motion_preset", "setup_rig_pivot",
            "create_vfx_emitter", "create_vfx_beam_or_trail", "trigger_camera_and_screen_fx",
            "spawn_vfx_preset", "capture_animation_storyboard", "export_animation"
        )
        assertEquals(26, expectedCore.size)
        for (coreTool in expectedCore) {
            assertTrue("Expected core tool '$coreTool'", coreTool in names)
        }
        assertEquals(expectedCore, McpToolCatalog.officialTools.map { it.toolName }.toSet())
        assertTrue("Expected dynamic mod tool", "mod_smoke_add_emitter" in names)
    }

    @Test
    fun phase6_videoResolution_parsesCleanly() {
        assertEquals(VideoResolution.HD_720P, VideoResolution.fromWire("720p"))
        assertEquals(VideoResolution.FHD_1080P, VideoResolution.fromWire("1080P"))
        assertEquals(VideoResolution.HD_720P, VideoResolution.fromWire(null))
    }

    @Test
    fun mcp_toolsCall_routesArgumentsAndRejectsInvalidParams() = runBlocking {
        val fakePort = FakeMcpExecutionPort()
        val handler = McpProtocolHandler(fakePort)

        val okResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":7,"method":"tools/call","params":{"name":"mod_smoke_add_emitter","arguments":{"density":0.8}}}"""
        )
        assertEquals(200, okResp.statusCode)
        assertEquals(1, fakePort.invokedTools.size)
        assertEquals("mod_smoke_add_emitter", fakePort.invokedTools.first().first)
        assertEquals(false, okResp.body!!["result"]!!.jsonObject["isError"]?.jsonPrimitive?.content?.toBoolean())

        val badArgsResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":8,"method":"tools/call","params":{"name":"get_scene_info","arguments":"not_an_object"}}"""
        )
        assertEquals(-32602, badArgsResp.body!!["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)

        val missingNameResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":9,"method":"tools/call","params":{}}"""
        )
        assertEquals(-32602, missingNameResp.body!!["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
    }

    @Test
    fun mcp_resources_listAndReadSceneAndMods() = runBlocking {
        val handler = McpProtocolHandler(FakeMcpExecutionPort())

        val listResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":2,"method":"resources/list"}"""
        )
        val uris = listResp.body!!["result"]!!.jsonObject["resources"]!!.jsonArray
            .map { it.jsonObject["uri"]!!.jsonPrimitive.content }
            .toSet()
        assertTrue(McpToolSchemas.SCENE_RESOURCE_URI in uris)
        assertTrue(McpToolSchemas.MODS_RESOURCE_URI in uris)

        val readModsResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":3,"method":"resources/read","params":{"uri":"mods://installed/json"}}"""
        )
        val contents = readModsResp.body!!["result"]!!.jsonObject["contents"]!!.jsonArray
        assertEquals("mods://installed/json", contents[0].jsonObject["uri"]!!.jsonPrimitive.content)
        assertTrue(contents[0].jsonObject["text"]!!.jsonPrimitive.content.contains("smoke-simulation"))

        val unknownUriResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":4,"method":"resources/read","params":{"uri":"unknown://x"}}"""
        )
        assertEquals(-32602, unknownUriResp.body!!["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
    }

    @Test
    fun mcp_malformedJsonAndUnknownMethod_returnProperJsonRpcErrors() = runBlocking {
        val handler = McpProtocolHandler(FakeMcpExecutionPort())

        val parseErr = handler.handleRequestBody("{broken-json")
        assertEquals(400, parseErr.statusCode)
        assertEquals(-32700, parseErr.body!!["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)

        val badVer = handler.handleRequestBody(
            """{"jsonrpc":"1.0","id":1,"method":"ping"}"""
        )
        assertEquals(400, badVer.statusCode)
        assertEquals(-32600, badVer.body!!["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)

        val unknownMethod = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":5,"method":"nonexistent/method"}"""
        )
        assertEquals(200, unknownMethod.statusCode)
        assertEquals(-32601, unknownMethod.body!!["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
    }

    // ==================== 2. OPTIONAL AUTH & MULTI-SOURCE TOKEN TESTS ====================

    @Test
    fun bearerAuth_constantTimeVerification_enforcesExactToken() {
        val token = "mf_testToken_1234567890_ABCDEFGH"

        assertTrue(McpConfigStore.verifyBearerHeader(token, "Bearer $token"))
        assertFalse(McpConfigStore.verifyBearerHeader(token, null))
        assertFalse(McpConfigStore.verifyBearerHeader(token, ""))
        assertFalse(McpConfigStore.verifyBearerHeader(token, "Bearer "))
        assertFalse(McpConfigStore.verifyBearerHeader(token, "bearer $token"))
        assertFalse(McpConfigStore.verifyBearerHeader(token, "Basic $token"))
        assertFalse(McpConfigStore.verifyBearerHeader(token, "Bearer wrong_token_value"))
        assertFalse(McpConfigStore.verifyBearerHeader("", "Bearer $token"))
    }

    @Test
    fun authOffMode_allowsRequestsWithoutAnyToken() {
        val token = "mf_secret_token_9876543210_XYZ"

        assertEquals(
            McpAuthSource.AUTH_DISABLED,
            McpConfigStore.authenticateRequest(
                requireAuth = false,
                expectedToken = token,
                authorizationHeader = null,
                queryToken = null,
                pathToken = null
            )
        )
        assertEquals(
            McpAuthSource.AUTH_DISABLED,
            McpConfigStore.authenticateRequest(
                requireAuth = false,
                expectedToken = token,
                authorizationHeader = "Bearer totally_wrong",
                queryToken = "wrong",
                pathToken = "wrong"
            )
        )
    }

    @Test
    fun authOnMode_rejectsMissingTokenAndAcceptsBearerQueryOrPathToken() {
        val token = "mf_secret_token_9876543210_XYZ"

        // Missing or wrong token -> REJECTED
        assertEquals(
            McpAuthSource.REJECTED,
            McpConfigStore.authenticateRequest(true, token, null, null, null)
        )
        assertEquals(
            McpAuthSource.REJECTED,
            McpConfigStore.authenticateRequest(true, token, "Bearer wrong", "wrong", "wrong")
        )

        // 1. Authorization: Bearer {TOKEN}
        assertEquals(
            McpAuthSource.BEARER_HEADER,
            McpConfigStore.authenticateRequest(true, token, "Bearer $token", null, null)
        )

        // 2. Query parameter ?token={TOKEN}
        assertEquals(
            McpAuthSource.QUERY_PARAM,
            McpConfigStore.authenticateRequest(true, token, null, token, null)
        )

        // 3. Path parameter /mcp/{TOKEN}
        assertEquals(
            McpAuthSource.PATH_PARAM,
            McpConfigStore.authenticateRequest(true, token, null, null, token)
        )

        // Precedence: Bearer header beats query param, query param beats path param
        assertEquals(
            McpAuthSource.BEARER_HEADER,
            McpConfigStore.authenticateRequest(true, token, "Bearer $token", token, token)
        )
        assertEquals(
            McpAuthSource.QUERY_PARAM,
            McpConfigStore.authenticateRequest(true, token, null, token, token)
        )
    }

    @Test
    fun mcpServerState_defaultsToAuthOffAndBuildsReadyTokenUrl() {
        val defaultState = McpServerState(
            bindMode = McpBindMode.LAN,
            localWifiIp = "192.168.1.42",
            bearerToken = "mf_abc123"
        )
        assertFalse("Auth must default to OFF for plug-and-play", defaultState.requireAuth)
        assertEquals("http://192.168.1.42:8765/mcp", defaultState.endpointUrl)
        assertEquals("http://192.168.1.42:8765/mcp?token=mf_abc123", defaultState.endpointUrlWithToken)
    }

    // ==================== 3. ZIP-SLIP & MOD IMPORTER SECURITY TESTS ====================

    @Test
    fun modZipValidator_blocksZipSlipTraversal() {
        val staging = tempFolder.newFolder("stage_slip")
        val modsRoot = tempFolder.newFolder("mods_slip")
        val maliciousZip = buildZipBytes(
            mapOf(
                "manifest.json" to validManifestJson("safe-mod"),
                "main.js" to "export function onLoad() {}",
                "../../escaped_evil.txt" to "pwned"
            )
        )

        val result = ModZipValidator.extractAndValidate(
            zipInputStream = ByteArrayInputStream(maliciousZip),
            stagingParentDir = staging,
            modsRootDir = modsRoot
        )
        assertTrue("Expected Zip-Slip archive to fail", result.isFailure)
        assertFalse(File(tempFolder.root, "escaped_evil.txt").exists())
    }

    @Test
    fun modZipValidator_blocksAbsolutePathAndBackslashAndNativeBinaries() {
        val staging = tempFolder.newFolder("stage_sec")
        val modsRoot = tempFolder.newFolder("mods_sec")

        val absZip = buildZipBytes(
            mapOf(
                "/etc/passwd" to "root:x:0:0",
                "manifest.json" to validManifestJson("abs-mod"),
                "main.js" to "export function onLoad() {}"
            )
        )
        assertTrue(
            ModZipValidator.extractAndValidate(ByteArrayInputStream(absZip), staging, modsRoot).isFailure
        )

        val winTraversalZip = buildZipBytes(
            mapOf(
                "..\\evil.js" to "alert(1)",
                "manifest.json" to validManifestJson("win-mod"),
                "main.js" to "export function onLoad() {}"
            )
        )
        assertTrue(
            ModZipValidator.extractAndValidate(ByteArrayInputStream(winTraversalZip), staging, modsRoot).isFailure
        )

        val dexZip = buildZipBytes(
            mapOf(
                "manifest.json" to validManifestJson("dex-mod"),
                "main.js" to "export function onLoad() {}",
                "payload.dex" to "binary"
            )
        )
        assertTrue(
            ModZipValidator.extractAndValidate(ByteArrayInputStream(dexZip), staging, modsRoot).isFailure
        )
    }

    @Test
    fun modZipValidator_blocksBuiltinIdOverrideAndInstallsValidModCleanly() {
        val staging = tempFolder.newFolder("stage_valid")
        val modsRoot = tempFolder.newFolder("mods_valid")

        val conflictZip = buildZipBytes(
            mapOf(
                "manifest.json" to validManifestJson("smoke-simulation"),
                "main.js" to "export function onLoad() {}"
            )
        )
        val conflictResult = ModZipValidator.extractAndValidate(
            zipInputStream = ByteArrayInputStream(conflictZip),
            stagingParentDir = staging,
            modsRootDir = modsRoot,
            reservedBuiltinIds = setOf("smoke-simulation", "liquid-simulation", "more-materials")
        )
        assertTrue("Built-in mod id override must fail", conflictResult.isFailure)

        val validZip = buildZipBytes(
            mapOf(
                "manifest.json" to validManifestJson("custom-orbital"),
                "main.js" to "export function onLoad(api) { api.ui.log('hello'); }"
            )
        )
        val okResult = ModZipValidator.extractAndValidate(
            zipInputStream = ByteArrayInputStream(validZip),
            stagingParentDir = staging,
            modsRootDir = modsRoot,
            reservedBuiltinIds = setOf("smoke-simulation", "liquid-simulation", "more-materials")
        )
        assertTrue("Valid .pblendmod must succeed: ${okResult.exceptionOrNull()}", okResult.isSuccess)
        val imported = okResult.getOrThrow()
        assertEquals("custom-orbital", imported.manifest.id)
        assertNotNull(imported.installedDir)
        assertTrue(File(imported.installedDir, "manifest.json").isFile)
        assertTrue(File(imported.installedDir, "main.js").isFile)
    }

    private fun validManifestJson(id: String): String = """
        {
          "id": "$id",
          "name": "Test Mod $id",
          "version": "1.0.0",
          "author": "UnitTest",
          "description": "Valid test mod archive",
          "entry": "main.js",
          "permissions": ["scene", "ui"],
          "uiPanel": [
            { "id": "btn_run", "type": "button", "label": "Run", "action": "run" }
          ]
        }
    """.trimIndent()

    private fun buildZipBytes(entries: Map<String, String>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }
}
