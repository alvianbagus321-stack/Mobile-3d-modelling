package com.example.mcp

import android.content.Context
import com.example.data.CommandProtocol
import com.example.engine.SceneCommandBus
import com.example.engine.StudioRuntimeRegistry
import com.example.mods.ModMcpToolSchema
import com.example.mods.ModRepository
import com.example.service.ProjectFileService
import com.example.service.VideoResolution
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * Executes all 33 core MCP tools (modeling, cut/slice/boolean, vision/camera, animation, rigging, VFX, self-service export/download),
 * `list_and_toggle_mods`, dynamic active Mod tools, and MCP resource reads
 * (`scene://current/json`, `mods://installed/json`, `export://{export_id}/{filename}`) through SceneCommandBus
 * so the 3D Viewport, Outliner, Timeline, Mods runtime, and Undo/Redo stack remain 100% live-synchronized.
 */
class McpToolExecutor(
    private val appContext: Context,
    private val commandBus: SceneCommandBus,
    private val projectFileService: ProjectFileService,
    private val modRepository: ModRepository,
    private val exportFileManager: ExportFileManager = StudioRuntimeRegistry.getExportFileManager(appContext)
) : McpExecutionPort {
    override fun getActiveModTools(): List<ModMcpToolSchema> = modRepository.getActiveMcpTools()

    override fun listExportedResources(): List<ExportEntry> = exportFileManager.listExports()

    override suspend fun readExportedResource(
        uri: String,
        requestContext: McpRequestContext?
    ): Result<Pair<ExportEntry, String>> = withContext(Dispatchers.IO) {
        val ctx = effectiveRequestContext(requestContext)
        exportFileManager.readBinaryResource(uri) { entry ->
            McpNetworkUtils.buildDownloadUrl(
                baseUrl = ctx.baseUrl,
                exportId = entry.exportId,
                filename = entry.filename,
                requireAuth = ctx.requireAuth,
                bearerToken = ctx.bearerToken
            )
        }
    }

    override suspend fun readInstalledModsJson(): Result<String> {
        val mods = modRepository.ensureInitialized(appContext)
        val root = JSONObject().apply {
            put("modCount", mods.size)
            put("enabledCount", mods.count { it.enabled })
            val arr = JSONArray()
            for (mod in mods) {
                arr.put(JSONObject().apply {
                    put("id", mod.id)
                    put("name", mod.manifest.name)
                    put("version", mod.manifest.version)
                    put("author", mod.manifest.author)
                    put("description", mod.manifest.description)
                    put("source", mod.source.name.lowercase())
                    put("enabled", mod.enabled)
                    put("runtimeLoaded", mod.runtimeLoaded)
                    put("permissions", JSONArray(mod.manifest.permissions))
                    put("mcpTools", JSONArray(mod.manifest.mcpTools.map { it.name }))
                    if (mod.lastError != null) put("lastError", mod.lastError)
                })
            }
            put("mods", arr)
        }
        return Result.success(root.toString(2))
    }

    override suspend fun readCurrentSceneJson(): Result<String> {
        if (!commandBus.isEngineReady.value) {
            return Result.failure(IllegalStateException("3D Viewport engine is not ready yet. Open MeshForge viewport on screen."))
        }
        val res = commandBus.dispatch(CommandProtocol.SCENE_GET_STATE, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return Result.failure(IllegalStateException(res.error ?: "Failed to read scene state"))
        }
        val state = res.result.optJSONObject("state") ?: JSONObject()
        val camera = res.result.optJSONObject("camera")
        val output = JSONObject(state.toString()).apply {
            if (camera != null) put("camera", camera)
        }
        return Result.success(output.toString(2))
    }

    override suspend fun executeTool(
        toolName: String,
        args: JsonObject,
        requestContext: McpRequestContext?
    ): McpToolExecutionResult {
        // Offline-capable tools that do not require WebGL viewport initialization
        when (toolName) {
            "list_and_toggle_mods" -> return runOfflineTool("Mod toggle error") { execListAndToggleMods(args) }
            "list_exported_files" -> return runOfflineTool("List exports error") { execListExportedFiles(requestContext) }
            "download_exported_file" -> return runOfflineTool("Download chunk error") { execDownloadExportedFile(args) }
            "delete_exported_file" -> return runOfflineTool("Delete export error") { execDeleteExportedFile(args) }
        }

        if (!commandBus.isEngineReady.value) {
            return McpToolExecutionResult(
                isError = true,
                textPayload = errorJson("3D Viewport engine is not initialized yet. Keep MeshForge open so WebGL viewport is active."),
                summary = "Engine not ready"
            )
        }

        return try {
            when (toolName) {
                "get_scene_hierarchy" -> execGetSceneHierarchy()
                "add_primitive" -> execAddPrimitive(args)
                "transform_object" -> execTransformObject(args)
                "manage_object" -> execManageObject(args)
                "edit_mesh" -> execEditMesh(args)
                "set_material" -> execSetMaterial(args)
                "batch_build_commands" -> execBatchBuildCommands(args)
                "set_camera" -> execSetCamera(args)
                "get_camera_state" -> execGetCameraState()
                "capture_viewport_screenshot" -> execCaptureScreenshot(args)
                "capture_multiview_sheet" -> execCaptureMultiviewSheet(args)
                "set_viewport_display" -> execSetViewportDisplay(args)
                "manage_camera_bookmarks" -> execManageCameraBookmarks(args)
                "analyze_spatial_layout" -> execAnalyzeSpatialLayout(args)
                "export_scene" -> execExportScene(args, requestContext)
                "configure_timeline" -> execConfigureTimeline(args)
                "set_keyframes" -> execSetKeyframes(args)
                "apply_motion_preset" -> execApplyMotionPreset(args)
                "setup_rig_pivot" -> execSetupRigPivot(args)
                "create_vfx_emitter" -> execCreateVfxEmitter(args)
                "create_vfx_beam_or_trail" -> execCreateVfxBeamOrTrail(args)
                "trigger_camera_and_screen_fx" -> execTriggerCameraAndScreenFx(args)
                "spawn_vfx_preset" -> execSpawnVfxPreset(args)
                "capture_animation_storyboard" -> execCaptureAnimationStoryboard(args)
                "export_animation" -> execExportAnimation(args, requestContext)
                "merge_and_boolean_objects" -> execMergeAndBooleanObjects(args)
                "cut_and_slice_mesh" -> execCutAndSliceMesh(args)
                "separate_mesh" -> execSeparateMesh(args)
                "export_asset" -> execExportAsset(args, requestContext)
                else -> execDynamicModTool(toolName, args)
            }
        } catch (err: IllegalArgumentException) {
            McpToolExecutionResult(
                isError = true,
                textPayload = errorJson(err.message ?: "Invalid tool arguments"),
                summary = err.message ?: "Invalid arguments"
            )
        } catch (err: Exception) {
            McpToolExecutionResult(
                isError = true,
                textPayload = errorJson(err.message ?: "Tool execution failed"),
                summary = err.message ?: "Execution failed"
            )
        }
    }

    private suspend fun execGetSceneHierarchy(): McpToolExecutionResult {
        val res = commandBus.dispatch(CommandProtocol.SCENE_GET_STATE, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Failed to inspect scene"), summary = res.error ?: "Error")
        }
        val state = res.result.optJSONObject("state") ?: JSONObject()
        val objectsArr = state.optJSONArray("objects") ?: JSONArray()
        val summaryObj = JSONObject().apply {
            put("objectCount", objectsArr.length())
            put("triangleCount", state.optInt("triangleCount", 0))
            put("shadingMode", state.optString("shadingMode", "solid"))
            put("activeObjectId", if (state.isNull("activeObjectId")) JSONObject.NULL else state.optString("activeObjectId"))
            put("selectedIds", state.optJSONArray("selectedIds") ?: JSONArray())
            put("studioLightEnabled", state.optBoolean("studioLightEnabled", true))
            put("studioLightIntensity", state.optDouble("studioLightIntensity", 1.0))
            res.result.optJSONObject("camera")?.let { put("camera", it) }
            put("editState", state.optJSONObject("editState") ?: JSONObject())
            put("objects", objectsArr)
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = summaryObj.toString(),
            summary = "${objectsArr.length()} object(s)"
        )
    }

    private suspend fun execAddPrimitive(args: JsonObject): McpToolExecutionResult {
        val compiled = compileAddPrimitive(args)
        val res = commandBus.dispatch(compiled.first, compiled.second, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Failed to add primitive"), summary = res.error ?: "Error")
        }
        val objectId = res.result.optString("objectId")
        val name = res.result.optString("name")
        val payload = JSONObject().apply {
            put("ok", true)
            put("object_id", objectId)
            put("name", name)
            put("type", compiled.second.optString("type"))
        }
        return McpToolExecutionResult(false, payload.toString(), summary = "Added $name ($objectId)")
    }

    private suspend fun execTransformObject(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileTransformObject(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Transform failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("object_id", res.result.optString("objectId", payload.optString("id")))
            put("mode", payload.optString("mode", "absolute"))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Transformed ${out.optString("object_id")}")
    }

    private suspend fun execManageObject(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileManageObject(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Manage object failed"), summary = res.error ?: "Error")
        }
        val action = args.str("action") ?: ""
        val out = JSONObject().apply {
            put("ok", true)
            put("action", action)
            res.result.optJSONArray("ids")?.let { put("new_object_ids", it) }
            if (res.result.has("objectId") && !res.result.isNull("objectId")) {
                put("object_id", res.result.optString("objectId"))
            }
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Action: $action")
    }

    private suspend fun execEditMesh(args: JsonObject): McpToolExecutionResult {
        val steps = compileEditMeshSteps(args)
        if (steps.size == 1) {
            val (cmd, payload) = steps[0]
            val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
            if (!res.ok) {
                return McpToolExecutionResult(true, errorJson(res.error ?: "Edit mesh failed"), summary = res.error ?: "Error")
            }
            val editState = res.result.optJSONObject("state")?.optJSONObject("editState")
            val out = JSONObject().apply {
                put("ok", true)
                put("operation", args.str("operation"))
                res.result.optJSONArray("selectedIndices")?.let { put("selected_indices", it) }
                if (editState != null) put("edit_state", editState)
            }
            return McpToolExecutionResult(false, out.toString(), summary = "Edit: ${args.str("operation")}")
        }

        val batchPayload = JSONObject().put("commands", stepsToJsonArray(steps))
        val res = commandBus.dispatch(CommandProtocol.SCENE_BATCH_EXECUTE, batchPayload, timeoutMs = BATCH_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Edit mesh failed"), summary = res.error ?: "Error")
        }
        val editState = res.result.optJSONObject("state")?.optJSONObject("editState")
        val out = JSONObject().apply {
            put("ok", true)
            put("operation", args.str("operation"))
            if (editState != null) put("edit_state", editState)
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Edit: ${args.str("operation")}")
    }

    private suspend fun execSetMaterial(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSetMaterial(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Material update failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("object_id", res.result.optString("objectId", payload.optString("id")))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Updated PBR material")
    }

    private suspend fun execBatchBuildCommands(args: JsonObject): McpToolExecutionResult {
        val rawCommands = args["commands"] as? JsonArray
            ?: throw IllegalArgumentException("'commands' array is required")
        require(rawCommands.isNotEmpty()) { "'commands' array must not be empty" }
        require(rawCommands.size <= 150) { "'commands' array exceeds max 150 items" }

        val compiledSteps = mutableListOf<Pair<String, JSONObject>>()
        rawCommands.forEachIndexed { idx, elem ->
            val stepObj = elem as? JsonObject
                ?: throw IllegalArgumentException("Command at index $idx must be a JSON object")
            val toolName = stepObj.str("tool")
            val lowCmd = stepObj.str("command")

            when {
                !toolName.isNullOrBlank() -> {
                    val toolArgs = (stepObj["arguments"] as? JsonObject) ?: JsonObject(emptyMap())
                    compiledSteps += compileToolToBusSteps(toolName, toolArgs, idx)
                }

                !lowCmd.isNullOrBlank() -> {
                    val lowPayload = (stepObj["payload"] as? JsonObject)?.toOrgJsonObject() ?: JSONObject()
                    compiledSteps += lowCmd to lowPayload
                }

                else -> throw IllegalArgumentException("Batch step $idx must include 'tool' or 'command'")
            }
        }

        val batchPayload = JSONObject().put("commands", stepsToJsonArray(compiledSteps))
        val res = commandBus.dispatch(CommandProtocol.SCENE_BATCH_EXECUTE, batchPayload, timeoutMs = BATCH_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Batch build failed"), summary = res.error ?: "Batch error")
        }

        val out = JSONObject().apply {
            put("ok", true)
            put("executed_count", res.result.optInt("executedCount", compiledSteps.size))
            put("last_object_id", res.result.optString("lastObjectId"))
            put("steps", res.result.optJSONArray("steps") ?: JSONArray())
            put("undo_entries_added", 1)
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "Batch ${compiledSteps.size} cmds (1 Undo)"
        )
    }

    private suspend fun execSetCamera(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSetCamera(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Set camera failed"), summary = res.error ?: "Error")
        }
        val cam = res.result.optJSONObject("camera") ?: JSONObject()
        val out = JSONObject().apply {
            put("ok", true)
            put("camera", cam)
            cam.optJSONObject("position")?.let { put("position", it) }
            cam.optJSONObject("look_at")?.let { put("look_at", it) }
            if (cam.has("projection")) put("projection", cam.optString("projection"))
            if (cam.has("fov")) put("fov", cam.optDouble("fov"))
        }
        val label = cam.optString("label").ifBlank { args.str("preset") ?: "custom" }
        return McpToolExecutionResult(false, out.toString(), summary = "Camera: $label")
    }

    private suspend fun execGetCameraState(): McpToolExecutionResult {
        val res = commandBus.dispatch(CommandProtocol.CAMERA_GET_STATE, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Failed to read camera state"), summary = res.error ?: "Error")
        }
        val out = JSONObject(res.result.toString()).apply {
            put("ok", true)
        }
        val visibleCount = out.optJSONArray("visible_object_ids")?.length() ?: 0
        val proj = out.optString("projection", "perspective")
        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "Camera ($proj, $visibleCount visible)"
        )
    }

    private suspend fun execCaptureScreenshot(args: JsonObject): McpToolExecutionResult {
        val payload = JSONObject().apply {
            args.int("width")?.let { put("width", it.coerceIn(64, 1920)) }
            args.int("height")?.let { put("height", it.coerceIn(64, 1920)) }
            args.int("max_width")?.let { put("maxWidth", it.coerceIn(128, 1920)) }
            args.str("format")?.let { put("format", it.lowercase()) }
            args.double("quality")?.let { put("quality", it.coerceIn(0.1, 1.0)) }
            args.bool("clean_render")?.let { put("clean_render", it) }
            args.bool("hide_gizmo")?.let { put("hide_gizmo", it) }
            args.bool("transparent_bg")?.let { put("transparent_bg", it) }
            args.str("overlay")?.let { put("overlay", it.lowercase()) }
            args.str("target_object_id")?.let { put("target_object_id", it) }
        }
        val res = commandBus.dispatch(CommandProtocol.VIEWPORT_CAPTURE_SCREENSHOT, payload, timeoutMs = SCREENSHOT_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Screenshot capture failed"), summary = res.error ?: "Error")
        }
        val b64 = res.result.optString("base64")
        if (b64.isBlank()) {
            return McpToolExecutionResult(true, errorJson("Empty screenshot buffer from WebGL canvas"), summary = "Empty frame")
        }
        val width = res.result.optInt("width", 0)
        val height = res.result.optInt("height", 0)
        val mime = res.result.optString("mimeType", "image/jpeg")
        val overlay = res.result.optString("overlay", "none")
        val meta = JSONObject().apply {
            put("ok", true)
            put("mimeType", mime)
            put("width", width)
            put("height", height)
            put("overlay", overlay)
            put("clean_render", res.result.optBoolean("clean_render", false))
            put("transparent_bg", res.result.optBoolean("transparent_bg", false))
            res.result.optJSONObject("camera_state")?.let { put("camera_state", it) }
        }
        val fmtTag = if (mime.contains("png", ignoreCase = true)) "PNG" else "JPEG"
        val overlaySuffix = if (overlay != "none") " [$overlay]" else ""
        return McpToolExecutionResult(
            isError = false,
            textPayload = meta.toString(),
            imageBase64 = b64,
            imageMimeType = mime,
            summary = "$fmtTag ${width}x${height}$overlaySuffix"
        )
    }

    private suspend fun execCaptureMultiviewSheet(args: JsonObject): McpToolExecutionResult {
        val payload = JSONObject().apply {
            (args["views"] as? JsonArray)?.let { arr ->
                put("views", JSONArray(arr.mapNotNull { (it as? JsonPrimitive)?.content }))
            }
            (args["target_object_ids"] as? JsonArray)?.let { arr ->
                put("target_object_ids", JSONArray(arr.mapNotNull { (it as? JsonPrimitive)?.content }))
            }
            args.str("layout")?.let { put("layout", it.lowercase()) }
            args.int("tile_size")?.let { put("tile_size", it.coerceIn(128, 1024)) }
            args.bool("orthographic_for_ortho_views")?.let { put("orthographic_for_ortho_views", it) }
            args.bool("clean_render")?.let { put("clean_render", it) }
            args.str("format")?.let { put("format", it.lowercase()) }
            args.double("quality")?.let { put("quality", it.coerceIn(0.1, 1.0)) }
        }
        val res = commandBus.dispatch(
            CommandProtocol.VIEWPORT_CAPTURE_MULTIVIEW,
            payload,
            timeoutMs = MULTIVIEW_TIMEOUT_MS
        )
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Multiview sheet capture failed"), summary = res.error ?: "Error")
        }
        val b64 = res.result.optString("base64")
        if (b64.isBlank()) {
            return McpToolExecutionResult(true, errorJson("Empty multiview sheet image buffer"), summary = "Empty sheet")
        }
        val width = res.result.optInt("width", 0)
        val height = res.result.optInt("height", 0)
        val mime = res.result.optString("mimeType", "image/jpeg")
        val layout = res.result.optString("layout", "grid_2x2")
        val views = res.result.optJSONArray("views") ?: JSONArray()
        val meta = JSONObject().apply {
            put("ok", true)
            put("mimeType", mime)
            put("width", width)
            put("height", height)
            put("layout", layout)
            put("tile_size", res.result.optInt("tile_size", 512))
            put("views", views)
            put("clean_render", res.result.optBoolean("clean_render", true))
            put("orthographic_for_ortho_views", res.result.optBoolean("orthographic_for_ortho_views", true))
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = meta.toString(),
            imageBase64 = b64,
            imageMimeType = mime,
            summary = "Multiview $layout (${views.length()} views, ${width}x${height})"
        )
    }

    private suspend fun execSetViewportDisplay(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSetViewportDisplay(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Viewport display update failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject(res.result.toString()).apply {
            put("ok", true)
        }
        val mode = out.optString("shading_mode", "solid")
        val isoCount = out.optJSONArray("isolated_object_ids")?.length() ?: 0
        val isoNote = if (isoCount > 0) " • Solo($isoCount)" else ""
        return McpToolExecutionResult(false, out.toString(), summary = "Display: $mode$isoNote")
    }

    private suspend fun execManageCameraBookmarks(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileManageCameraBookmarks(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Camera bookmark action failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject(res.result.toString()).apply {
            put("ok", true)
        }
        val action = payload.optString("action", "list")
        val name = payload.optString("name", "")
        val summary = if (name.isNotBlank()) "Bookmark $action '$name'" else "Bookmarks ($action)"
        return McpToolExecutionResult(false, out.toString(), summary = summary)
    }

    private suspend fun execAnalyzeSpatialLayout(args: JsonObject): McpToolExecutionResult {
        val payload = JSONObject().apply {
            (args["object_ids"] as? JsonArray)?.let { arr ->
                put("object_ids", JSONArray(arr.mapNotNull { (it as? JsonPrimitive)?.content }))
            }
            args.double("ground_y")?.let { put("ground_y", it) }
            args.double("tolerance")?.let { put("tolerance", it.coerceIn(0.0, 5.0)) }
            (args["measure_pair"] as? JsonArray)?.let { arr ->
                put("measure_pair", JSONArray(arr.mapNotNull { (it as? JsonPrimitive)?.content }))
            }
        }
        val res = commandBus.dispatch(CommandProtocol.SCENE_ANALYZE_SPATIAL, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Spatial layout analysis failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject(res.result.toString()).apply {
            put("ok", true)
        }
        val floating = out.optJSONArray("floating_objects")?.length() ?: 0
        val overlaps = out.optJSONArray("overlaps")?.length() ?: 0
        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "Spatial: $floating floating, $overlaps overlaps"
        )
    }

    private suspend fun execExportScene(
        args: JsonObject,
        requestContext: McpRequestContext?
    ): McpToolExecutionResult {
        val format = args.str("format")?.lowercase()
            ?: throw IllegalArgumentException("'format' is required (glb, obj, or pblend)")
        val filename = args.str("filename") ?: "mcp_scene_${System.currentTimeMillis()}"
        val entry = projectFileService.exportManagedAsset(
            context = appContext,
            exportFileManager = exportFileManager,
            format = format,
            filename = filename
        ).getOrElse { err ->
            val msg = err.message ?: "Export scene failed"
            return McpToolExecutionResult(true, errorJson(msg), summary = msg)
        }
        val filePath = withContext(Dispatchers.IO) {
            exportFileManager.getExportFile(entry.exportId)?.absolutePath ?: ""
        }
        val ctx = effectiveRequestContext(requestContext)
        val downloadUrl = McpNetworkUtils.buildDownloadUrl(
            baseUrl = ctx.baseUrl,
            exportId = entry.exportId,
            filename = entry.filename,
            requireAuth = ctx.requireAuth,
            bearerToken = ctx.bearerToken
        )
        val message = "Exported ${entry.filename} (${ExportFileManager.formatByteSize(entry.sizeBytes)})"
        val out = entry.toJson(downloadUrl).apply {
            put("ok", true)
            put("file_path", filePath)
            put("byte_length", entry.sizeBytes)
            put("message", message)
            put(
                "download_hint",
                "GET $downloadUrl (or call download_exported_file with export_id='${entry.exportId}', or resources/read '${entry.mcpResourceUri}')"
            )
        }
        return McpToolExecutionResult(false, out.toString(), summary = message)
    }

    private suspend fun execConfigureTimeline(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileConfigureTimeline(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Timeline update failed"), summary = res.error ?: "Error")
        }
        val timeline = res.result.optJSONObject("timeline") ?: JSONObject()
        val out = JSONObject().apply {
            put("ok", true)
            put("timeline", timeline)
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "Timeline F${timeline.optInt("currentFrame", 0)}/${timeline.optInt("endFrame", 120)} @ ${timeline.optInt("fps", 30)}fps"
        )
    }

    private suspend fun execSetKeyframes(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSetKeyframes(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Set keyframes failed"), summary = res.error ?: "Error")
        }
        val count = res.result.optInt("updatedCount", 0)
        val out = JSONObject().apply {
            put("ok", true)
            put("updated_count", count)
            put("track_count", res.result.optInt("trackCount", 0))
            res.result.optJSONObject("state")?.optJSONObject("animation")?.let { put("timeline", it) }
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Keyframed $count key(s)")
    }

    private suspend fun execApplyMotionPreset(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileApplyMotionPreset(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Motion preset failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("preset", res.result.optString("preset"))
            put("target_id", res.result.optString("targetId"))
            put("keyframes_baked", res.result.optInt("keyframesBaked", 0))
            put("start_frame", res.result.optInt("startFrame", 0))
            put("end_frame", res.result.optInt("endFrame", 120))
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "Preset ${out.optString("preset")} (${out.optInt("keyframes_baked")} keys)"
        )
    }

    private suspend fun execSetupRigPivot(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSetupRigPivot(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Rig/pivot setup failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject(res.result.toString()).apply {
            remove("state")
            remove("undoEntry")
            put("ok", true)
        }
        val mode = payload.optString("mode", "set_pivot")
        return McpToolExecutionResult(false, out.toString(), summary = "Rig: $mode")
    }

    private suspend fun execCreateVfxEmitter(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileCreateVfxEmitter(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Create VFX emitter failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("id", res.result.optString("id"))
            put("name", res.result.optString("name"))
            put("particle_count", res.result.optInt("particleCount", 0))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "VFX Emitter: ${out.optString("name")}")
    }

    private suspend fun execCreateVfxBeamOrTrail(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileCreateVfxBeamOrTrail(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Create beam/trail failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("id", res.result.optString("id"))
            put("kind", res.result.optString("type"))
            put("name", res.result.optString("name"))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "VFX ${out.optString("kind")}: ${out.optString("name")}")
    }

    private suspend fun execTriggerCameraAndScreenFx(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileTriggerCameraAndScreenFx(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Screen/camera FX failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("created", res.result.optJSONArray("created") ?: JSONArray())
            res.result.optJSONObject("postProcess")?.let { put("post_process", it) }
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Updated Camera/Screen FX")
    }

    private suspend fun execSpawnVfxPreset(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSpawnVfxPreset(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Spawn VFX preset failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("preset", res.result.optString("preset"))
            put("group_id", res.result.optString("groupId"))
            put("spawned_ids", res.result.optJSONArray("spawnedIds") ?: JSONArray())
            put("trigger_frame", res.result.optInt("triggerFrame", 0))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "VFX Preset: ${out.optString("preset")}")
    }

    private suspend fun execCaptureAnimationStoryboard(args: JsonObject): McpToolExecutionResult {
        val payload = JSONObject().apply {
            args.int("frame_count")?.let { put("frame_count", it.coerceIn(2, 12)) }
            args.int("start_frame")?.let { put("start_frame", it.coerceAtLeast(0)) }
            args.int("end_frame")?.let { put("end_frame", it.coerceAtLeast(1)) }
            args.str("layout")?.let { put("layout", it.lowercase()) }
            args.int("tile_size")?.let { put("tile_size", it.coerceIn(160, 768)) }
            args.bool("clean_render")?.let { put("clean_render", it) }
            args.str("format")?.let { put("format", it.lowercase()) }
            args.double("quality")?.let { put("quality", it.coerceIn(0.1, 1.0)) }
        }
        val res = commandBus.dispatch(
            CommandProtocol.VIEWPORT_CAPTURE_STORYBOARD,
            payload,
            timeoutMs = STORYBOARD_TIMEOUT_MS
        )
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Storyboard capture failed"), summary = res.error ?: "Error")
        }
        val b64 = res.result.optString("base64")
        if (b64.isBlank()) {
            return McpToolExecutionResult(true, errorJson("Empty storyboard image buffer"), summary = "Empty storyboard")
        }
        val width = res.result.optInt("width", 0)
        val height = res.result.optInt("height", 0)
        val mime = res.result.optString("mimeType", "image/jpeg")
        val frames = res.result.optJSONArray("frames") ?: JSONArray()
        val meta = JSONObject().apply {
            put("ok", true)
            put("mimeType", mime)
            put("width", width)
            put("height", height)
            put("layout", res.result.optString("layout", "3x2"))
            put("tile_size", res.result.optInt("tile_size", 440))
            put("frame_count", res.result.optInt("frame_count", frames.length()))
            put("frames", frames)
            put("fps", res.result.optInt("fps", 30))
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = meta.toString(),
            imageBase64 = b64,
            imageMimeType = mime,
            summary = "Storyboard ${meta.optString("layout")} (${frames.length()} frames)"
        )
    }

    private suspend fun execExportAnimation(
        args: JsonObject,
        requestContext: McpRequestContext?
    ): McpToolExecutionResult {
        val format = args.str("format")?.lowercase()
            ?: throw IllegalArgumentException("'format' is required ('glb' or 'mp4')")
        require(format == "glb" || format == "mp4") {
            "export_animation supports 'glb' or 'mp4' (got '$format')"
        }
        val filename = args.str("filename") ?: "meshforge_anim_${System.currentTimeMillis()}"
        val resolution = VideoResolution.fromWire(args.str("resolution"))
        val fps = args.int("fps")

        val entry = projectFileService.exportManagedAsset(
            context = appContext,
            exportFileManager = exportFileManager,
            format = format,
            filename = filename,
            resolution = resolution,
            fps = fps
        ).getOrElse { err ->
            val msg = err.message ?: "Export animation failed"
            return McpToolExecutionResult(true, errorJson(msg), summary = msg)
        }
        val filePath = withContext(Dispatchers.IO) {
            exportFileManager.getExportFile(entry.exportId)?.absolutePath ?: ""
        }
        val ctx = effectiveRequestContext(requestContext)
        val downloadUrl = McpNetworkUtils.buildDownloadUrl(
            baseUrl = ctx.baseUrl,
            exportId = entry.exportId,
            filename = entry.filename,
            requireAuth = ctx.requireAuth,
            bearerToken = ctx.bearerToken
        )
        val message = "Exported ${entry.filename} (${ExportFileManager.formatByteSize(entry.sizeBytes)})"
        val out = entry.toJson(downloadUrl).apply {
            put("ok", true)
            if (format == "mp4") put("resolution", resolution.wireName)
            put("file_path", filePath)
            put("byte_length", entry.sizeBytes)
            put("message", message)
            put(
                "download_hint",
                "GET $downloadUrl (or call download_exported_file with export_id='${entry.exportId}', or resources/read '${entry.mcpResourceUri}')"
            )
        }
        return McpToolExecutionResult(false, out.toString(), summary = message)
    }

    private suspend fun execExportAsset(
        args: JsonObject,
        requestContext: McpRequestContext?
    ): McpToolExecutionResult {
        val format = args.str("format")?.lowercase()
            ?: throw IllegalArgumentException("'format' is required (glb, gltf, obj, stl, pblend, png_render, or mp4_animation)")
        val filename = args.str("filename")
        val objectIds = (args["object_ids"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?.filter { it.isNotBlank() }
        val width = args.int("width")
        val height = args.int("height")
        val fps = args.int("fps")
        val cleanRender = args.bool("clean_render") ?: true
        val inlineThresholdKb = (args.int("include_base64_if_under_kb") ?: 0).coerceIn(0, 2048)

        val entry = projectFileService.exportManagedAsset(
            context = appContext,
            exportFileManager = exportFileManager,
            format = format,
            filename = filename,
            objectIds = objectIds,
            fps = fps,
            width = width,
            height = height,
            cleanRender = cleanRender
        ).getOrElse { err ->
            val msg = err.message ?: "Export failed"
            return McpToolExecutionResult(true, errorJson(msg), summary = msg)
        }

        val ctx = effectiveRequestContext(requestContext)
        val downloadUrl = McpNetworkUtils.buildDownloadUrl(
            baseUrl = ctx.baseUrl,
            exportId = entry.exportId,
            filename = entry.filename,
            requireAuth = ctx.requireAuth,
            bearerToken = ctx.bearerToken
        )

        val out = entry.toJson(downloadUrl).apply {
            put("ok", true)
            put(
                "download_hint",
                "GET $downloadUrl | Chunked MCP: download_exported_file(export_id='${entry.exportId}') | Resource: ${entry.mcpResourceUri}"
            )
        }

        if (inlineThresholdKb > 0 && entry.sizeBytes <= inlineThresholdKb.toLong() * 1024L) {
            val inlineChunk = withContext(Dispatchers.IO) {
                exportFileManager.readChunk(entry.exportId, 0L, ExportFileManager.MAX_CHUNK_BYTES * 2)
            }
            inlineChunk.getOrNull()?.let { chunk ->
                if (chunk.eof) {
                    out.put("base64_data", chunk.chunkBase64)
                }
            }
        }

        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "Exported ${entry.filename} (${ExportFileManager.formatByteSize(entry.sizeBytes)})"
        )
    }

    private suspend fun execListExportedFiles(
        requestContext: McpRequestContext?
    ): McpToolExecutionResult {
        val ctx = effectiveRequestContext(requestContext)
        val exports = withContext(Dispatchers.IO) { exportFileManager.listExports() }
        val arr = JSONArray()
        for (entry in exports) {
            val url = McpNetworkUtils.buildDownloadUrl(
                baseUrl = ctx.baseUrl,
                exportId = entry.exportId,
                filename = entry.filename,
                requireAuth = ctx.requireAuth,
                bearerToken = ctx.bearerToken
            )
            arr.put(entry.toJson(url))
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("count", exports.size)
            put("base_url", ctx.baseUrl)
            put("exports", arr)
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = out.toString(),
            summary = "${exports.size} exported file(s)"
        )
    }

    private suspend fun execDownloadExportedFile(args: JsonObject): McpToolExecutionResult {
        val exportId = args.str("export_id")?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("'export_id' is required")
        val offsetBytes = (args.long("offset_bytes") ?: 0L).coerceAtLeast(0L)
        val chunkBytes = (args.int("chunk_bytes") ?: ExportFileManager.DEFAULT_CHUNK_BYTES)
            .coerceIn(1, ExportFileManager.MAX_CHUNK_BYTES)

        val res = withContext(Dispatchers.IO) {
            exportFileManager.readChunk(exportId, offsetBytes, chunkBytes)
        }
        return res.fold(
            onSuccess = { chunk ->
                McpToolExecutionResult(
                    isError = false,
                    textPayload = chunk.toJson().toString(),
                    summary = "Chunk ${chunk.bytesRead}B @ ${chunk.offsetBytes}/${chunk.totalBytes}"
                )
            },
            onFailure = { err ->
                McpToolExecutionResult(
                    isError = true,
                    textPayload = errorJson(err.message ?: "Failed to read export chunk"),
                    summary = "Download error"
                )
            }
        )
    }

    private suspend fun execDeleteExportedFile(args: JsonObject): McpToolExecutionResult {
        val deleteAll = args.bool("delete_all") ?: false
        val exportId = args.str("export_id")?.trim()
        if (!deleteAll && exportId.isNullOrBlank()) {
            throw IllegalArgumentException("Provide 'export_id' or set 'delete_all': true")
        }

        val res = withContext(Dispatchers.IO) {
            if (deleteAll) exportFileManager.deleteAll() else exportFileManager.deleteExport(exportId!!)
        }
        val out = JSONObject().apply {
            put("ok", true)
            put("deleted_count", res.deletedCount)
            put("deleted_ids", JSONArray(res.deletedIds))
            put("freed_bytes", res.freedBytes)
        }
        val msg = if (deleteAll) "Cleared ${res.deletedCount} export(s)" else "Deleted ${res.deletedCount} export(s)"
        return McpToolExecutionResult(false, out.toString(), summary = msg)
    }

    private suspend fun runOfflineTool(
        defaultErrSummary: String,
        block: suspend () -> McpToolExecutionResult
    ): McpToolExecutionResult = try {
        block()
    } catch (err: IllegalArgumentException) {
        McpToolExecutionResult(true, errorJson(err.message ?: defaultErrSummary), summary = err.message ?: defaultErrSummary)
    } catch (err: Exception) {
        McpToolExecutionResult(true, errorJson(err.message ?: defaultErrSummary), summary = defaultErrSummary)
    }

    private fun effectiveRequestContext(requestContext: McpRequestContext?): McpRequestContext {
        if (requestContext != null) return requestContext
        val state = McpRuntimeCoordinator.serverState.value
        val host = if (state.bindMode == McpBindMode.LAN) {
            state.localWifiIp ?: "127.0.0.1"
        } else {
            "127.0.0.1"
        }
        return McpRequestContext(
            baseUrl = "http://$host:${state.port}",
            requireAuth = state.requireAuth,
            bearerToken = state.bearerToken
        )
    }

    private suspend fun execMergeAndBooleanObjects(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileMergeAndBooleanObjects(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = CSG_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Merge/Boolean operation failed"), summary = res.error ?: "Error")
        }
        val op = args.str("operation")?.lowercase() ?: "join"
        val out = JSONObject().apply {
            put("ok", true)
            put("operation", op)
            put("object_id", res.result.optString("objectId", payload.optString("targetId")))
            res.result.optJSONArray("deletedIds")?.let { put("deleted_ids", it) }
            if (res.result.has("vertexCount")) put("vertex_count", res.result.optInt("vertexCount"))
            if (res.result.has("faceCount")) put("face_count", res.result.optInt("faceCount"))
            if (res.result.has("triangleCount")) put("triangle_count", res.result.optInt("triangleCount"))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Mesh $op -> ${out.optString("object_id")}")
    }

    private suspend fun execCutAndSliceMesh(args: JsonObject): McpToolExecutionResult {
        val steps = compileCutAndSliceSteps(args)
        val mode = args.str("mode")?.lowercase() ?: "bisect"
        val res = if (steps.size == 1) {
            commandBus.dispatch(steps[0].first, steps[0].second, timeoutMs = CSG_TIMEOUT_MS)
        } else {
            val batchPayload = JSONObject().put("commands", stepsToJsonArray(steps))
            commandBus.dispatch(CommandProtocol.SCENE_BATCH_EXECUTE, batchPayload, timeoutMs = BATCH_TIMEOUT_MS)
        }
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Cut/Slice failed"), summary = res.error ?: "Error")
        }
        val out = JSONObject(res.result.toString()).apply {
            remove("state")
            remove("undoEntry")
            put("ok", true)
            put("mode", mode)
            if (res.result.has("splitObjectId") && !res.result.isNull("splitObjectId")) {
                put("split_object_id", res.result.optString("splitObjectId"))
            }
            if (res.result.has("objectId")) {
                put("object_id", res.result.optString("objectId"))
            }
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Cut/Slice ($mode)")
    }

    private suspend fun execSeparateMesh(args: JsonObject): McpToolExecutionResult {
        val (cmd, payload) = compileSeparateMesh(args)
        val res = commandBus.dispatch(cmd, payload, timeoutMs = TOOL_TIMEOUT_MS)
        if (!res.ok) {
            return McpToolExecutionResult(true, errorJson(res.error ?: "Separate mesh failed"), summary = res.error ?: "Error")
        }
        val mode = payload.optString("mode", "by_selection")
        val out = JSONObject().apply {
            put("ok", true)
            put("mode", mode)
            put("source_id", res.result.optString("sourceId", payload.optString("objectId")))
            res.result.optJSONArray("separatedIds")?.let { put("separated_ids", it) }
            if (res.result.has("separatedId") && !res.result.isNull("separatedId")) {
                put("separated_id", res.result.optString("separatedId"))
            }
            if (res.result.has("partCount")) put("part_count", res.result.optInt("partCount"))
        }
        return McpToolExecutionResult(false, out.toString(), summary = "Separate ($mode)")
    }

    private suspend fun execListAndToggleMods(args: JsonObject): McpToolExecutionResult {
        modRepository.ensureInitialized(appContext)
        val targetModId = args.str("mod_id")?.trim()
        val requestedEnabled = args.bool("enabled")

        if (!targetModId.isNullOrBlank()) {
            val targetEnabled = requestedEnabled
                ?: throw IllegalArgumentException("'enabled' boolean is required when 'mod_id' is specified")
            val updated = modRepository.setModEnabled(appContext, targetModId, targetEnabled)
                ?: return McpToolExecutionResult(
                    isError = true,
                    textPayload = errorJson(
                        "Mod '$targetModId' not found. Available mods: ${modRepository.installedMods.value.joinToString { it.id }}"
                    ),
                    summary = "Unknown mod"
                )

            if (commandBus.isEngineReady.value) {
                if (targetEnabled) {
                    val loadRes = commandBus.dispatch(
                        CommandProtocol.MOD_LOAD,
                        JSONObject().put("id", updated.id).put("entryUrl", updated.entryUrl),
                        timeoutMs = TOOL_TIMEOUT_MS
                    )
                    if (!loadRes.ok) {
                        modRepository.markRuntimeState(updated.id, false, loadRes.error)
                        return McpToolExecutionResult(
                            isError = true,
                            textPayload = errorJson(loadRes.error ?: "Failed to load mod '${updated.id}'"),
                            summary = "Mod load failed"
                        )
                    }
                    modRepository.markRuntimeState(updated.id, true, null)
                } else {
                    commandBus.dispatch(
                        CommandProtocol.MOD_UNLOAD,
                        JSONObject().put("id", updated.id),
                        timeoutMs = TOOL_TIMEOUT_MS
                    )
                    modRepository.markRuntimeState(updated.id, false, null)
                }
            }
        }

        val jsonText = readInstalledModsJson().getOrThrow()
        val summary = if (!targetModId.isNullOrBlank()) {
            "$targetModId -> ${if (requestedEnabled == true) "ON" else "OFF"}"
        } else {
            "${modRepository.installedMods.value.size} mods (${modRepository.installedMods.value.count { it.enabled }} active)"
        }
        return McpToolExecutionResult(false, jsonText, summary = summary)
    }

    private suspend fun execDynamicModTool(toolName: String, args: JsonObject): McpToolExecutionResult {
        modRepository.ensureInitialized(appContext)
        val owner = modRepository.findToolOwnerMod(toolName)
        if (owner == null) {
            val disabledOwner = modRepository.installedMods.value.firstOrNull { mod ->
                !mod.enabled && mod.manifest.mcpTools.any { it.name == toolName }
            }
            if (disabledOwner != null) {
                return McpToolExecutionResult(
                    isError = true,
                    textPayload = errorJson(
                        "Tool '$toolName' belongs to disabled mod '${disabledOwner.id}'. Call list_and_toggle_mods(mod_id='${disabledOwner.id}', enabled=true) first."
                    ),
                    summary = "Mod disabled"
                )
            }
            val activeTools = modRepository.getActiveMcpTools().map { it.name }
            return McpToolExecutionResult(
                isError = true,
                textPayload = errorJson(
                    "Unknown tool '$toolName'. Call tools/list to inspect core tools and active mod tools (${activeTools.joinToString()})."
                ),
                summary = "Unknown tool"
            )
        }

        // Ensure mod is loaded in JS runtime if enabled
        if (!owner.runtimeLoaded) {
            val loadRes = commandBus.dispatch(
                CommandProtocol.MOD_LOAD,
                JSONObject().put("id", owner.id).put("entryUrl", owner.entryUrl),
                timeoutMs = TOOL_TIMEOUT_MS
            )
            if (loadRes.ok) {
                modRepository.markRuntimeState(owner.id, true, null)
            } else {
                modRepository.markRuntimeState(owner.id, false, loadRes.error)
                return McpToolExecutionResult(
                    isError = true,
                    textPayload = errorJson(loadRes.error ?: "Failed to load mod '${owner.id}' before executing '$toolName'"),
                    summary = "Mod load error"
                )
            }
        }

        val payload = JSONObject()
            .put("toolName", toolName)
            .put("arguments", args.toOrgJsonObject())

        val res = commandBus.dispatch(
            CommandProtocol.MOD_INVOKE_MCP_TOOL,
            payload,
            timeoutMs = TOOL_TIMEOUT_MS
        )
        if (!res.ok) {
            return McpToolExecutionResult(
                isError = true,
                textPayload = errorJson(res.error ?: "Mod tool '$toolName' failed"),
                summary = res.error ?: "Mod tool error"
            )
        }

        val toolResultObj = res.result.opt("toolResult")
        val textOutput = when (toolResultObj) {
            is JSONObject -> toolResultObj.toString()
            is JSONArray -> JSONObject().put("ok", true).put("result", toolResultObj).toString()
            else -> JSONObject().put("ok", true).put("result", toolResultObj ?: JSONObject.NULL).toString()
        }
        return McpToolExecutionResult(
            isError = false,
            textPayload = textOutput,
            summary = "Mod[${owner.id}]: $toolName"
        )
    }

    // ==================== TOOL -> BUS STEP COMPILERS ====================

    private fun compileToolToBusSteps(
        toolName: String,
        args: JsonObject,
        stepIdx: Int
    ): List<Pair<String, JSONObject>> = when (toolName) {
        "add_primitive" -> listOf(compileAddPrimitive(args))
        "transform_object" -> listOf(compileTransformObject(args))
        "manage_object" -> listOf(compileManageObject(args))
        "edit_mesh" -> compileEditMeshSteps(args)
        "set_material" -> listOf(compileSetMaterial(args))
        "set_camera" -> listOf(compileSetCamera(args))
        "set_viewport_display" -> listOf(compileSetViewportDisplay(args))
        "manage_camera_bookmarks" -> listOf(compileManageCameraBookmarks(args))
        "configure_timeline" -> listOf(compileConfigureTimeline(args))
        "set_keyframes" -> listOf(compileSetKeyframes(args))
        "apply_motion_preset" -> listOf(compileApplyMotionPreset(args))
        "setup_rig_pivot" -> listOf(compileSetupRigPivot(args))
        "create_vfx_emitter" -> listOf(compileCreateVfxEmitter(args))
        "create_vfx_beam_or_trail" -> listOf(compileCreateVfxBeamOrTrail(args))
        "trigger_camera_and_screen_fx" -> listOf(compileTriggerCameraAndScreenFx(args))
        "spawn_vfx_preset" -> listOf(compileSpawnVfxPreset(args))
        "merge_and_boolean_objects" -> listOf(compileMergeAndBooleanObjects(args))
        "cut_and_slice_mesh" -> compileCutAndSliceSteps(args)
        "separate_mesh" -> listOf(compileSeparateMesh(args))
        else -> throw IllegalArgumentException("Unsupported tool '$toolName' inside batch_build_commands (step $stepIdx)")
    }

    private fun compileAddPrimitive(args: JsonObject): Pair<String, JSONObject> {
        val rawType = args.str("type")?.lowercase()
            ?: throw IllegalArgumentException("'type' is required for add_primitive")
        if (rawType == "directional_light" || rawType == "point_light") {
            val payload = JSONObject().apply {
                put("type", rawType)
                args.str("name")?.let { put("name", it) }
                args.vec3Json("position")?.let { put("position", it) }
                args.str("color_hex")?.let { put("color", it) }
            }
            return CommandProtocol.SCENE_ADD_LIGHT to payload
        }

        val normalizedType = when (rawType) {
            "sphere", "uv_sphere", "uvsphere" -> "uv_sphere"
            "cube", "box" -> "cube"
            "cylinder", "cone", "plane", "torus", "icosphere" -> rawType
            else -> throw IllegalArgumentException("Unsupported primitive type: '$rawType'")
        }

        val payload = JSONObject().apply {
            put("type", normalizedType)
            args.str("name")?.let { put("name", it) }
            args.vec3Json("position")?.let { put("position", it) }
            args.vec3Json("rotation")?.let { put("rotationDeg", it) }
            args.vec3Json("scale")?.let { put("scale", it) }
            args.str("color_hex")?.let { put("color", it) }

            val segElem = args["segments"]
            if (segElem is JsonArray && segElem.isNotEmpty()) {
                (segElem.getOrNull(0) as? JsonPrimitive)?.intOrNull?.let { put("segmentsA", it) }
                (segElem.getOrNull(1) as? JsonPrimitive)?.intOrNull?.let { put("segmentsB", it) }
            } else {
                args.int("segments")?.let { put("segmentsA", it) }
                args.int("segmentsA")?.let { put("segmentsA", it) }
                args.int("segments_b")?.let { put("segmentsB", it) }
                args.int("segmentsB")?.let { put("segmentsB", it) }
            }
        }
        return CommandProtocol.SCENE_ADD_PRIMITIVE to payload
    }

    private fun compileTransformObject(args: JsonObject): Pair<String, JSONObject> {
        val mode = args.str("mode")?.lowercase() ?: "absolute"
        require(mode == "absolute" || mode == "relative") { "mode must be 'absolute' or 'relative'" }
        val payload = JSONObject().apply {
            args.str("object_id")?.let { put("id", it) }
            put("mode", mode)
            args.vec3Json("position")?.let { put("position", it) }
            args.vec3Json("rotation")?.let { put("rotationDeg", it) }
            args.vec3Json("scale")?.let { put("scale", it) }
        }
        return CommandProtocol.OBJECT_SET_TRANSFORM to payload
    }

    private fun compileManageObject(args: JsonObject): Pair<String, JSONObject> {
        val action = args.str("action")?.lowercase()
            ?: throw IllegalArgumentException("'action' is required for manage_object")
        val singleId = args.str("object_id")
        val idList = (args["object_ids"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?.filter { it.isNotBlank() }
            ?: listOfNotNull(singleId)

        return when (action) {
            "duplicate" -> {
                require(idList.isNotEmpty()) { "'object_id' or 'object_ids' required for duplicate" }
                CommandProtocol.OBJECT_DUPLICATE to JSONObject().put("ids", JSONArray(idList))
            }

            "delete" -> {
                require(idList.isNotEmpty()) { "'object_id' or 'object_ids' required for delete" }
                CommandProtocol.OBJECT_DELETE to JSONObject().put("ids", JSONArray(idList))
            }

            "rename" -> {
                val id = singleId ?: throw IllegalArgumentException("'object_id' required for rename")
                val name = args.str("name")?.takeIf { it.isNotBlank() }
                    ?: throw IllegalArgumentException("'name' required for rename")
                CommandProtocol.OBJECT_RENAME to JSONObject().put("id", id).put("name", name)
            }

            "set_visibility" -> {
                val id = singleId ?: throw IllegalArgumentException("'object_id' required for set_visibility")
                val visible = args.bool("visible")
                    ?: throw IllegalArgumentException("'visible' boolean required for set_visibility")
                CommandProtocol.OBJECT_SET_VISIBILITY to JSONObject().put("id", id).put("visible", visible)
            }

            "set_parent" -> {
                val id = singleId ?: throw IllegalArgumentException("'object_id' required for set_parent")
                val parentId = args.str("parent_id")?.ifBlank { null }
                val payload = JSONObject().put("id", id)
                if (parentId != null) payload.put("parentId", parentId) else payload.put("parentId", JSONObject.NULL)
                CommandProtocol.OBJECT_SET_PARENT to payload
            }

            else -> throw IllegalArgumentException("Unsupported manage_object action: '$action'")
        }
    }

    private fun compileEditMeshSteps(args: JsonObject): List<Pair<String, JSONObject>> {
        val operation = args.str("operation")?.lowercase()
            ?: throw IllegalArgumentException("'operation' is required for edit_mesh")
        val objectId = args.str("object_id")
        val selMode = args.str("selection_mode")?.lowercase()
        val steps = mutableListOf<Pair<String, JSONObject>>()

        // Object-level shade_smooth shortcut if no edit mode is strictly needed
        if (operation == "shade_smooth" && !objectId.isNullOrBlank()) {
            val smooth = args.bool("smooth") ?: true
            steps += CommandProtocol.OBJECT_SET_SHADE_SMOOTH to JSONObject()
                .put("id", objectId)
                .put("smooth", smooth)
            return steps
        }

        if (!objectId.isNullOrBlank()) {
            val enterPayload = JSONObject().put("mode", "edit").put("objectId", objectId)
            if (selMode != null) enterPayload.put("selectionMode", selMode)
            steps += CommandProtocol.WORKSPACE_SET_MODE to enterPayload
        } else if (selMode != null) {
            steps += CommandProtocol.EDIT_SET_SELECTION_MODE to JSONObject().put("mode", selMode)
        }

        when (operation) {
            "select_faces_by_normal" -> {
                val normal = args.vec3Json("normal")
                    ?: throw IllegalArgumentException("'normal' vector is required for select_faces_by_normal")
                val payload = JSONObject().apply {
                    put("normal", normal)
                    args.double("angle_threshold_deg")?.let { put("angleThresholdDeg", it) }
                    args.bool("additive")?.let { put("additive", it) }
                }
                steps += CommandProtocol.EDIT_SELECT_FACES_BY_NORMAL to payload
            }

            "select_indices" -> {
                val indicesArr = (args["indices"] as? JsonArray)
                    ?: throw IllegalArgumentException("'indices' array is required for select_indices")
                val idxJson = JSONArray()
                indicesArr.forEach { el ->
                    (el as? JsonPrimitive)?.intOrNull?.let { idxJson.put(it) }
                }
                val payload = JSONObject().apply {
                    put("indices", idxJson)
                    if (selMode != null) put("mode", selMode)
                    args.bool("additive")?.let { put("additive", it) }
                }
                steps += CommandProtocol.EDIT_SELECT_INDICES to payload
            }

            "extrude" -> {
                val distance = args.double("distance") ?: 0.5
                steps += CommandProtocol.EDIT_EXTRUDE to JSONObject().put("distance", distance)
            }

            "inset" -> {
                val thickness = args.double("thickness") ?: 0.25
                val depth = args.double("depth") ?: 0.0
                steps += CommandProtocol.EDIT_INSET to JSONObject()
                    .put("thickness", thickness)
                    .put("depth", depth)
            }

            "subdivide" -> {
                steps += CommandProtocol.EDIT_SUBDIVIDE to JSONObject()
            }

            "transform_selection" -> {
                val payload = JSONObject().apply {
                    args.vec3Json("delta_position")?.let { put("deltaPosition", it) }
                    args.vec3Json("delta_rotation")?.let { put("deltaRotationDeg", it) }
                    args.vec3Json("scale")?.let { put("scale", it) }
                }
                steps += CommandProtocol.EDIT_TRANSFORM_SELECTION to payload
            }

            "shade_smooth" -> {
                val smooth = args.bool("smooth") ?: true
                steps += CommandProtocol.EDIT_SET_SHADE_SMOOTH to JSONObject().put("smooth", smooth)
            }

            "delete" -> {
                steps += CommandProtocol.EDIT_DELETE to JSONObject()
            }

            "merge_vertices" -> {
                steps += CommandProtocol.EDIT_MERGE_VERTICES to JSONObject()
            }

            else -> throw IllegalArgumentException("Unsupported edit_mesh operation: '$operation'")
        }

        if (args.bool("exit_edit_mode") == true) {
            steps += CommandProtocol.WORKSPACE_SET_MODE to JSONObject().put("mode", "object")
        }

        return steps
    }

    private fun compileSetMaterial(args: JsonObject): Pair<String, JSONObject> {
        val payload = JSONObject().apply {
            args.str("object_id")?.let { put("id", it) }
            args.str("color_hex")?.let { put("baseColor", it) }
            args.double("roughness")?.let { put("roughness", it.coerceIn(0.0, 1.0)) }
            args.double("metallic")?.let { put("metallic", it.coerceIn(0.0, 1.0)) }
            val emissiveHex = args.str("emissive")
            if (emissiveHex != null) {
                put("emissiveColor", emissiveHex)
                val intensity = args.double("emissive_intensity")
                    ?: if (emissiveHex.equals("#000000", ignoreCase = true)) 0.0 else 1.2
                put("emissiveIntensity", intensity.coerceIn(0.0, 5.0))
            } else {
                args.double("emissive_intensity")?.let { put("emissiveIntensity", it.coerceIn(0.0, 5.0)) }
            }
            val opacity = args.double("opacity")
            if (opacity != null) {
                val clamped = opacity.coerceIn(0.05, 1.0)
                put("opacity", clamped)
                put("transparent", args.bool("transparent") ?: (clamped < 0.99))
            } else {
                args.bool("transparent")?.let { put("transparent", it) }
            }
        }
        return CommandProtocol.MATERIAL_UPDATE to payload
    }

    private fun compileSetCamera(args: JsonObject): Pair<String, JSONObject> {
        val payload = JSONObject().apply {
            put("immediate", true)
            args.str("preset")?.let { put("preset", it.lowercase()) }
            args.str("angle_preset")?.let { put("angle_preset", it.lowercase()) }
            args.str("projection")?.let { put("projection", it.lowercase()) }
            args.double("fov")?.let { put("fov", it.coerceIn(15.0, 110.0)) }
            args.double("padding")?.let { put("padding", it.coerceIn(1.0, 4.0)) }
            (args["focus_object_ids"] as? JsonArray)?.let { arr ->
                put("focus_object_ids", JSONArray(arr.mapNotNull { (it as? JsonPrimitive)?.content }))
            }
            args.vec3Json("position")?.let { put("position", it) }
            args.vec3Json("look_at")?.let { put("look_at", it) }
            (args["orbit_relative"] as? JsonObject)?.let { orbit ->
                put("orbit_relative", orbit.toOrgJsonObject())
            }
            (args["pan_relative"] as? JsonObject)?.let { pan ->
                put("pan_relative", pan.toOrgJsonObject())
            }
        }
        return CommandProtocol.CAMERA_SET_CUSTOM to payload
    }

    private fun compileSetViewportDisplay(args: JsonObject): Pair<String, JSONObject> {
        val payload = JSONObject().apply {
            args.str("shading_mode")?.let { put("shading_mode", it.lowercase()) }
            args.bool("show_grid")?.let { put("show_grid", it) }
            args.bool("show_axes")?.let { put("show_axes", it) }
            args.bool("show_gizmo")?.let { put("show_gizmo", it) }
            args.bool("show_wireframe_overlay")?.let { put("show_wireframe_overlay", it) }
            args.bool("unisolate")?.let { put("unisolate", it) }
            (args["isolate_object_ids"] as? JsonArray)?.let { arr ->
                put("isolate_object_ids", JSONArray(arr.mapNotNull { (it as? JsonPrimitive)?.content }))
            }
        }
        return CommandProtocol.VIEWPORT_SET_DISPLAY to payload
    }

    private fun compileManageCameraBookmarks(args: JsonObject): Pair<String, JSONObject> {
        val action = args.str("action")?.lowercase()
            ?: throw IllegalArgumentException("'action' is required (save, load, list, delete)")
        val payload = JSONObject().apply {
            put("action", action)
            args.str("name")?.let { put("name", it.trim()) }
        }
        return CommandProtocol.CAMERA_BOOKMARKS to payload
    }

    private fun compileConfigureTimeline(args: JsonObject): Pair<String, JSONObject> {
        val payload = args.toOrgJsonObject()
        return CommandProtocol.ANIMATION_CONFIGURE_TIMELINE to payload
    }

    private fun compileSetKeyframes(args: JsonObject): Pair<String, JSONObject> {
        val kfs = args["keyframes"] as? JsonArray
            ?: throw IllegalArgumentException("'keyframes' array is required")
        require(kfs.isNotEmpty()) { "'keyframes' array must not be empty" }
        return CommandProtocol.ANIMATION_SET_KEYFRAMES to args.toOrgJsonObject()
    }

    private fun compileApplyMotionPreset(args: JsonObject): Pair<String, JSONObject> {
        val preset = args.str("preset")?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("'preset' is required")
        val payload = args.toOrgJsonObject().apply {
            put("preset", preset.lowercase())
        }
        return CommandProtocol.ANIMATION_APPLY_PRESET to payload
    }

    private fun compileSetupRigPivot(args: JsonObject): Pair<String, JSONObject> {
        val mode = args.str("mode")?.lowercase()
            ?: throw IllegalArgumentException("'mode' is required ('set_pivot' or 'create_joint')")
        require(mode == "set_pivot" || mode == "create_joint") {
            "mode must be 'set_pivot' or 'create_joint'"
        }
        return CommandProtocol.RIG_SETUP_PIVOT to args.toOrgJsonObject().apply { put("mode", mode) }
    }

    private fun compileCreateVfxEmitter(args: JsonObject): Pair<String, JSONObject> =
        CommandProtocol.VFX_CREATE_EMITTER to args.toOrgJsonObject()

    private fun compileCreateVfxBeamOrTrail(args: JsonObject): Pair<String, JSONObject> {
        val kind = args.str("kind")?.lowercase()
            ?: throw IllegalArgumentException("'kind' is required ('beam', 'trail', or 'slash_arc')")
        return CommandProtocol.VFX_CREATE_BEAM_OR_TRAIL to args.toOrgJsonObject().apply { put("kind", kind) }
    }

    private fun compileTriggerCameraAndScreenFx(args: JsonObject): Pair<String, JSONObject> =
        CommandProtocol.VFX_TRIGGER_SCREEN_FX to args.toOrgJsonObject()

    private fun compileSpawnVfxPreset(args: JsonObject): Pair<String, JSONObject> {
        val preset = args.str("preset")?.lowercase()
            ?: throw IllegalArgumentException("'preset' is required")
        return CommandProtocol.VFX_SPAWN_PRESET to args.toOrgJsonObject().apply { put("preset", preset) }
    }

    private fun compileMergeAndBooleanObjects(args: JsonObject): Pair<String, JSONObject> {
        val operation = args.str("operation")?.lowercase()
            ?: throw IllegalArgumentException("'operation' is required ('join', 'union', 'subtract', 'intersect')")
        val targetId = args.str("target_id")?.takeIf { it.isNotBlank() }
            ?: throw IllegalArgumentException("'target_id' is required")
        val operands = (args["operand_ids"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        require(operands.isNotEmpty()) { "'operand_ids' array must contain at least 1 object ID" }

        val payload = JSONObject().apply {
            put("operation", operation)
            put("targetId", targetId)
            put("operandIds", JSONArray(operands))
            put("deleteOperands", args.bool("delete_operands") ?: true)
            args.double("merge_distance_threshold")?.let { put("mergeDistanceThreshold", it.coerceAtLeast(0.0)) }
        }
        return if (operation == "join") {
            CommandProtocol.MESH_JOIN to payload
        } else {
            require(operation == "union" || operation == "subtract" || operation == "intersect") {
                "Unsupported operation '$operation' (expected join, union, subtract, or intersect)"
            }
            CommandProtocol.MESH_BOOLEAN to payload
        }
    }

    private fun compileCutAndSliceSteps(args: JsonObject): List<Pair<String, JSONObject>> {
        val mode = args.str("mode")?.lowercase()
            ?: throw IllegalArgumentException("'mode' is required ('bisect', 'loop_cut', or 'knife_split')")
        val objectId = args.str("object_id")?.takeIf { it.isNotBlank() }

        if (mode == "bisect") {
            val origin = args.vec3Json("plane_origin") ?: JSONObject().put("x", 0.0).put("y", 0.0).put("z", 0.0)
            val normal = args.vec3Json("plane_normal") ?: JSONObject().put("x", 0.0).put("y", 1.0).put("z", 0.0)
            val payload = JSONObject().apply {
                if (objectId != null) put("objectId", objectId)
                put("planeOrigin", origin)
                put("planeNormal", normal)
                put("fillCap", args.bool("fill_cap") ?: true)
                put("splitIntoTwo", args.bool("split_into_two") ?: false)
                put("clearSide", args.str("clear_side")?.lowercase() ?: "none")
            }
            return listOf(CommandProtocol.MESH_BISECT to payload)
        }

        val steps = mutableListOf<Pair<String, JSONObject>>()
        if (objectId != null) {
            steps += CommandProtocol.WORKSPACE_SET_MODE to JSONObject()
                .put("mode", "edit")
                .put("objectId", objectId)
                .put("selectionMode", if (mode == "loop_cut") "edge" else "face")
        }

        when (mode) {
            "loop_cut" -> {
                val payload = JSONObject().apply {
                    args.int("edge_index")?.let { put("edgeIndex", it) }
                    args.str("axis")?.let { put("axis", it.lowercase()) }
                    put("cuts", (args.int("cuts") ?: 1).coerceIn(1, 10))
                    put("slide", (args.double("slide") ?: 0.0).coerceIn(-0.9, 0.9))
                }
                steps += CommandProtocol.EDIT_LOOP_CUT to payload
            }

            "knife_split" -> {
                val payload = JSONObject().apply {
                    args.int("face_index")?.let { put("faceIndex", it) }
                    args.vec3Json("point_a")?.let { put("pointA", it) }
                    args.vec3Json("point_b")?.let { put("pointB", it) }
                    args.str("space")?.let { put("space", it.lowercase()) }
                }
                steps += CommandProtocol.EDIT_KNIFE_SPLIT to payload
            }

            else -> throw IllegalArgumentException("Unsupported cut_and_slice_mesh mode '$mode'")
        }

        if (args.bool("exit_edit_mode") == true) {
            steps += CommandProtocol.WORKSPACE_SET_MODE to JSONObject().put("mode", "object")
        }
        return steps
    }

    private fun compileSeparateMesh(args: JsonObject): Pair<String, JSONObject> {
        val mode = args.str("mode")?.lowercase()
            ?: throw IllegalArgumentException("'mode' is required ('by_selection' or 'by_loose_parts')")
        require(mode == "by_selection" || mode == "by_loose_parts") {
            "mode must be 'by_selection' or 'by_loose_parts'"
        }
        val payload = JSONObject().apply {
            args.str("object_id")?.takeIf { it.isNotBlank() }?.let { put("objectId", it) }
            put("mode", mode)
            (args["face_indices"] as? JsonArray)?.let { arr ->
                val idxJson = JSONArray()
                arr.forEach { el -> (el as? JsonPrimitive)?.intOrNull?.let { idxJson.put(it) } }
                put("faceIndices", idxJson)
            }
        }
        return CommandProtocol.MESH_SEPARATE to payload
    }

    private fun stepsToJsonArray(steps: List<Pair<String, JSONObject>>): JSONArray =
        JSONArray().apply {
            steps.forEach { (cmd, payload) ->
                put(JSONObject().put("command", cmd).put("payload", payload))
            }
        }

    // ==================== JSON PARSING HELPERS ====================

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return (el as? JsonPrimitive)?.content
    }

    private fun JsonObject.double(key: String): Double? =
        (this[key] as? JsonPrimitive)?.doubleOrNull

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.longOrNull

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.vec3Json(key: String): JSONObject? {
        val el = this[key] ?: return null
        return when (el) {
            is JsonArray -> {
                if (el.size < 3) return null
                val x = (el[0] as? JsonPrimitive)?.doubleOrNull ?: return null
                val y = (el[1] as? JsonPrimitive)?.doubleOrNull ?: return null
                val z = (el[2] as? JsonPrimitive)?.doubleOrNull ?: return null
                JSONObject().put("x", x).put("y", y).put("z", z)
            }

            is JsonObject -> {
                val x = el.double("x") ?: 0.0
                val y = el.double("y") ?: 0.0
                val z = el.double("z") ?: 0.0
                JSONObject().put("x", x).put("y", y).put("z", z)
            }

            else -> null
        }
    }

    private fun JsonObject.toOrgJsonObject(): JSONObject {
        val obj = JSONObject()
        for ((k, v) in this) {
            obj.put(k, v.toOrgJsonValue())
        }
        return obj
    }

    private fun JsonElement.toOrgJsonValue(): Any = when (this) {
        is JsonNull -> JSONObject.NULL
        is JsonObject -> this.toOrgJsonObject()
        is JsonArray -> JSONArray().apply { forEach { put(it.toOrgJsonValue()) } }
        is JsonPrimitive -> {
            if (isString) content
            else booleanOrNull ?: intOrNull ?: doubleOrNull ?: content
        }
    }

    private fun errorJson(message: String): String =
        JSONObject().put("ok", false).put("error", message).toString()

    companion object {
        private const val TOOL_TIMEOUT_MS = 12_000L
        private const val CSG_TIMEOUT_MS = 25_000L
        private const val BATCH_TIMEOUT_MS = 30_000L
        private const val SCREENSHOT_TIMEOUT_MS = 15_000L
        private const val MULTIVIEW_TIMEOUT_MS = 25_000L
        private const val STORYBOARD_TIMEOUT_MS = 30_000L
    }
}
