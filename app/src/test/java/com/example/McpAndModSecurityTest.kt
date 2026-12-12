package com.example

import com.example.data.CommandProtocol
import com.example.data.MaterialPresetCatalog
import com.example.data.ParticleEmitterConfig
import com.example.mcp.ExportEntry
import com.example.mcp.ExportFileManager
import com.example.mcp.HttpByteRange
import com.example.mcp.HttpByteRangeResult
import com.example.mcp.ManagedExportFormat
import com.example.mcp.McpAuthSource
import com.example.mcp.McpBindMode
import com.example.mcp.McpConfigStore
import com.example.mcp.McpExecutionPort
import com.example.mcp.McpNetworkUtils
import com.example.mcp.McpProtocolHandler
import com.example.mcp.McpRequestContext
import com.example.mcp.McpServerState
import com.example.mcp.McpToolCatalog
import com.example.mcp.McpToolExecutionResult
import com.example.mcp.McpToolExecutor
import com.example.mcp.McpToolSchemas
import com.example.mods.ModMcpToolSchema
import com.example.mods.ModZipValidator
import com.example.scripting.ScriptRepository
import com.example.scripting.ScriptingApiDocs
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
        private val activeModTools: List<ModMcpToolSchema> = emptyList(),
        private val exportFileManager: ExportFileManager? = null
    ) : McpExecutionPort {
        val invokedTools = mutableListOf<Triple<String, JsonObject, McpRequestContext?>>()

        override fun getActiveModTools(): List<ModMcpToolSchema> = activeModTools

        override suspend fun executeTool(
            toolName: String,
            args: JsonObject,
            requestContext: McpRequestContext?
        ): McpToolExecutionResult {
            invokedTools += Triple(toolName, args, requestContext)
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

        override fun listExportedResources(): List<ExportEntry> =
            exportFileManager?.listExports().orEmpty()

        override suspend fun readExportedResource(
            uri: String,
            requestContext: McpRequestContext?
        ): Result<Pair<ExportEntry, String>> {
            val mgr = exportFileManager
                ?: return Result.failure(NoSuchElementException("Export resource not found: '$uri'"))
            val ctx = requestContext ?: McpRequestContext("http://127.0.0.1:8765")
            return mgr.readBinaryResource(uri) { entry ->
                McpNetworkUtils.buildDownloadUrl(
                    baseUrl = ctx.baseUrl,
                    exportId = entry.exportId,
                    filename = entry.filename,
                    requireAuth = ctx.requireAuth,
                    bearerToken = ctx.bearerToken
                )
            }
        }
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
            "spawn_vfx_preset", "capture_animation_storyboard", "export_animation",
            "merge_and_boolean_objects", "cut_and_slice_mesh", "separate_mesh",
            "export_asset", "list_exported_files", "download_exported_file", "delete_exported_file",
            "create_or_update_particle_emitter", "run_script", "manage_scripts", "get_scripting_api_docs",
            "configure_physics_world", "set_rigid_body", "add_physics_constraint", "apply_physics_force",
            "setup_cloth_simulation", "setup_liquid_simulation", "bake_physics_and_fluid", "physics_query",
            "list_material_presets", "configure_environment", "apply_modifier", "import_model"
        )
        assertEquals(49, expectedCore.size)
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
        assertTrue(McpToolSchemas.SCRIPTING_DOCS_RESOURCE_URI in uris)

        val readModsResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":3,"method":"resources/read","params":{"uri":"mods://installed/json"}}"""
        )
        val contents = readModsResp.body!!["result"]!!.jsonObject["contents"]!!.jsonArray
        assertEquals("mods://installed/json", contents[0].jsonObject["uri"]!!.jsonPrimitive.content)
        assertTrue(contents[0].jsonObject["text"]!!.jsonPrimitive.content.contains("smoke-simulation"))

        val readDocsResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":31,"method":"resources/read","params":{"uri":"docs://scripting-api/md"}}"""
        )
        val docContents = readDocsResp.body!!["result"]!!.jsonObject["contents"]!!.jsonArray
        assertEquals("docs://scripting-api/md", docContents[0].jsonObject["uri"]!!.jsonPrimitive.content)
        assertEquals("text/markdown", docContents[0].jsonObject["mimeType"]!!.jsonPrimitive.content)
        val md = docContents[0].jsonObject["text"]!!.jsonPrimitive.content
        assertTrue(md.contains("studio.particle"))
        assertTrue(md.contains("studio.onUpdate"))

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

    // ==================== 4. SELF-SERVICE EXPORT & REMOTE DOWNLOAD TESTS ====================

    @Test
    fun exportFileManager_sanitizesFilenamesAndBlocksTraversal() {
        assertEquals("passwd.glb", ExportFileManager.sanitizeFilename("../../etc/passwd", "glb"))
        assertEquals("evil.obj", ExportFileManager.sanitizeFilename("C:\\Users\\foo\\evil", "obj"))
        assertEquals("meshforge_stl.stl", ExportFileManager.sanitizeFilename(".../..", "stl", "meshforge_stl"))
        assertEquals("robot_v2.glb", ExportFileManager.sanitizeFilename("robot v2?.glb", "glb"))
    }

    @Test
    fun exportFileManager_chunkedReadReassemblesByteIdenticalSha256AndHandlesDelete() {
        val dir = tempFolder.newFolder("mcp_exports_chunk")
        val manager = ExportFileManager(dir)
        val originalBytes = ByteArray(150_000) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val expectedSha = ExportFileManager.computeSha256Hex(originalBytes)

        val entry = manager.registerBytes(originalBytes, "hero_robot.glb", ManagedExportFormat.GLB)
        assertEquals("hero_robot.glb", entry.filename)
        assertEquals("glb", entry.format)
        assertEquals("model/gltf-binary", entry.mimeType)
        assertEquals(originalBytes.size.toLong(), entry.sizeBytes)
        assertEquals(expectedSha, entry.sha256)

        // Chunked reassembly with 40KB chunks
        val out = ByteArrayOutputStream()
        var offset = 0L
        var chunks = 0
        while (true) {
            val chunk = manager.readChunk(entry.exportId, offset, 40_000).getOrThrow()
            if (chunk.chunkBase64.isNotEmpty()) {
                out.write(java.util.Base64.getDecoder().decode(chunk.chunkBase64))
            }
            chunks++
            if (chunk.eof) break
            offset = chunk.nextOffset
        }
        assertTrue(chunks >= 4)
        val reconstructed = out.toByteArray()
        assertEquals(originalBytes.size, reconstructed.size)
        assertEquals(expectedSha, ExportFileManager.computeSha256Hex(reconstructed))

        // Delete & verify clean removal
        val del = manager.deleteExport(entry.exportId)
        assertEquals(1, del.deletedCount)
        assertTrue(manager.listExports().isEmpty())
    }

    @Test
    fun mcpResources_listsAndReadsExportBlobAndRejectsOversizedResourceCleanly() = runBlocking {
        val dir = tempFolder.newFolder("mcp_exports_res")
        val manager = ExportFileManager(dir)
        val sampleBytes = "solid test\nendsolid test\n".toByteArray(StandardCharsets.UTF_8)
        val entry = manager.registerBytes(sampleBytes, "bracket.stl", ManagedExportFormat.STL)

        val handler = McpProtocolHandler(FakeMcpExecutionPort(exportFileManager = manager))
        val ctx = McpRequestContext(
            baseUrl = "https://abc.trycloudflare.com",
            requireAuth = false,
            bearerToken = ""
        )

        val listResp = handler.handleRequestBody("""{"jsonrpc":"2.0","id":10,"method":"resources/list"}""", ctx)
        val uris = listResp.body!!["result"]!!.jsonObject["resources"]!!.jsonArray
            .map { it.jsonObject["uri"]!!.jsonPrimitive.content }
        assertTrue(entry.mcpResourceUri in uris)

        val readResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":11,"method":"resources/read","params":{"uri":"${entry.mcpResourceUri}"}}""",
            ctx
        )
        val contents = readResp.body!!["result"]!!.jsonObject["contents"]!!.jsonArray
        assertEquals("model/stl", contents[0].jsonObject["mimeType"]!!.jsonPrimitive.content)
        val decoded = java.util.Base64.getDecoder().decode(contents[0].jsonObject["blob"]!!.jsonPrimitive.content)
        assertEquals(sampleBytes.toList(), decoded.toList())

        // Simulate > 8MB binary file rejection with helpful HTTP download URL message
        val bigFile = File(dir, "huge.glb")
        java.io.RandomAccessFile(bigFile, "rw").use { it.setLength(9L * 1024L * 1024L) }
        val bigEntry = manager.registerExistingFile(bigFile, "huge.glb", ManagedExportFormat.GLB, move = true)
        val bigReadResp = handler.handleRequestBody(
            """{"jsonrpc":"2.0","id":12,"method":"resources/read","params":{"uri":"${bigEntry.mcpResourceUri}"}}""",
            ctx
        )
        val errMsg = bigReadResp.body!!["error"]!!.jsonObject["message"]!!.jsonPrimitive.content
        assertTrue(errMsg.contains("8 MB"))
        assertTrue(errMsg.contains("https://abc.trycloudflare.com/exports/${bigEntry.exportId}/huge.glb"))
    }

    @Test
    fun mcpNetworkUtils_resolvesTunnelAndLanUrlsAndParsesByteRanges() {
        // Tunnel proxy headers take precedence over Host
        assertEquals(
            "https://my-tunnel.trycloudflare.com",
            McpNetworkUtils.resolveBaseUrl(
                forwardedProto = "https",
                forwardedHost = "my-tunnel.trycloudflare.com",
                hostHeader = "127.0.0.1:8765"
            )
        )
        // Host header used for LAN / direct requests
        assertEquals(
            "http://192.168.1.55:8765",
            McpNetworkUtils.resolveBaseUrl(
                forwardedProto = null,
                forwardedHost = null,
                hostHeader = "192.168.1.55:8765"
            )
        )
        // Download URL automatically appends ?token= only when Auth ON
        assertEquals(
            "http://192.168.1.55:8765/exports/abc12345/model.glb",
            McpNetworkUtils.buildDownloadUrl("http://192.168.1.55:8765", "abc12345", "model.glb", false, "tok")
        )
        assertEquals(
            "http://192.168.1.55:8765/exports/abc12345/model.glb?token=tok",
            McpNetworkUtils.buildDownloadUrl("http://192.168.1.55:8765", "abc12345", "model.glb", true, "tok")
        )

        // HTTP Range parsing
        assertEquals(
            HttpByteRangeResult.Satisfiable(HttpByteRange(0L, 99L)),
            McpNetworkUtils.parseHttpByteRange("bytes=0-99", 1000L)
        )
        assertEquals(
            HttpByteRangeResult.Satisfiable(HttpByteRange(900L, 999L)),
            McpNetworkUtils.parseHttpByteRange("bytes=-100", 1000L)
        )
        assertEquals(
            HttpByteRangeResult.Unsatisfiable,
            McpNetworkUtils.parseHttpByteRange("bytes=2000-2500", 1000L)
        )
    }

    // ==================== 5. PARTICLE EMITTER & IN-APP SCRIPTING DOCS TESTS ====================

    @Test
    fun scriptingApiDocs_andParticlePresets_coverAllRequiredEntries() {
        assertEquals(7, ParticleEmitterConfig.PRESETS.size)
        assertEquals(7, ParticleEmitterConfig.SPRITES.size)
        assertEquals(6, ParticleEmitterConfig.SHAPES.size)
        assertEquals(8, ScriptingApiDocs.BUILTIN_TEMPLATES.size)
        val templateIds = ScriptingApiDocs.BUILTIN_TEMPLATES.map { it.id }.toSet()
        assertTrue("campfire_sparks" in templateIds)
        assertTrue("orbital_magic_vortex" in templateIds)
        assertTrue("procedural_spiral_staircase" in templateIds)
        assertTrue("floating_wave_grid" in templateIds)
        assertTrue("fireworks_launcher" in templateIds)
        assertTrue("pouring_water_into_glass" in templateIds)
        assertTrue("water_splash_floating_cubes" in templateIds)
        assertTrue("destructible_tower_explosion" in templateIds)
        assertTrue(ScriptingApiDocs.MARKDOWN.contains("studio.particle"))
        assertTrue(ScriptingApiDocs.MARKDOWN.contains("studio.physics"))
        assertTrue(ScriptingApiDocs.MARKDOWN.contains("studio.fluid"))
        assertTrue(ScriptingApiDocs.MARKDOWN.contains("studio.onUpdate"))
    }

    @Test
    fun materialPresetCatalog_coversAll34PresetsCategoriesAndEnvironments() {
        assertEquals(34, MaterialPresetCatalog.PRESETS.size)
        assertEquals(4, MaterialPresetCatalog.ENVIRONMENT_PRESETS.size)
        val categories = MaterialPresetCatalog.PRESETS.map { it.category }.toSet()
        assertEquals(setOf("glass", "metal", "wood", "stone", "fabric", "scifi"), categories)
        assertEquals(34, MaterialPresetCatalog.PRESETS.map { it.id }.toSet().size)

        val diamondMatches = MaterialPresetCatalog.filter(category = "glass", query = "diamond")
        assertEquals(1, diamondMatches.size)
        assertEquals("crystal_diamond", diamondMatches.first().id)

        val clearGlass = MaterialPresetCatalog.findById("clear_glass")
        assertNotNull(clearGlass)
        assertEquals("glass", clearGlass!!.category)
        assertEquals("physical", clearGlass.type)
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
