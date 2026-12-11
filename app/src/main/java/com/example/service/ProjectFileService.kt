package com.example.service

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.CommandProtocol
import com.example.engine.SceneCommandBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.nio.charset.StandardCharsets

enum class ExportFormat(val extension: String, val mimeType: String) {
    GLB("glb", "model/gltf-binary"),
    OBJ("obj", "text/plain"),
    PBLEND("pblend", "application/json"),
    MP4("mp4", "video/mp4");

    companion object {
        fun fromString(raw: String): ExportFormat? = when (raw.trim().lowercase().removePrefix(".")) {
            "glb", "gltf" -> GLB
            "obj" -> OBJ
            "pblend", "json" -> PBLEND
            "mp4", "video" -> MP4
            else -> null
        }
    }
}

data class FileOperationResult(
    val ok: Boolean,
    val message: String,
    val filePath: String? = null,
    val byteLength: Int = 0
)

/**
 * Handles 100% offline local project Save/Load (.pblend), SAF 3D Export (.glb / .obj),
 * SAF 3D Import (.glb / .gltf / .obj), and MCP-ready local file export — all routed
 * strictly through SceneCommandBus.
 */
class ProjectFileService(
    private val commandBus: SceneCommandBus
) {
    private val mp4Encoder = Mp4VideoEncoder(commandBus)
    suspend fun savePblendToUri(context: Context, uri: Uri): FileOperationResult {
        val cmdRes = commandBus.dispatch(
            command = CommandProtocol.PROJECT_EXPORT_PBLEND,
            timeoutMs = IO_TIMEOUT_MS
        )
        if (!cmdRes.ok) {
            return FileOperationResult(false, cmdRes.error ?: "Failed to serialize .pblend project")
        }
        val json = cmdRes.result.optString("json")
        if (json.isBlank()) {
            return FileOperationResult(false, "Empty project payload")
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes = json.toByteArray(StandardCharsets.UTF_8)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("Cannot open output stream for selected destination")
                val name = resolveDisplayName(context, uri) ?: "project.pblend"
                FileOperationResult(
                    ok = true,
                    message = "Saved $name (${formatSize(bytes.size)})",
                    byteLength = bytes.size
                )
            }.getOrElse { err ->
                FileOperationResult(false, "Save failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    suspend fun loadPblendFromUri(context: Context, uri: Uri): FileOperationResult {
        val rawJson = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    input.readBytes().toString(StandardCharsets.UTF_8)
                } ?: error("Cannot open selected .pblend file")
            }
        }.getOrElse { err ->
            return FileOperationResult(false, "Read failed: ${err.message ?: "I/O error"}")
        }

        val payload = JSONObject().put("projectJson", rawJson)
        val cmdRes = commandBus.dispatch(
            command = CommandProtocol.PROJECT_LOAD_PBLEND,
            payload = payload,
            timeoutMs = IO_TIMEOUT_MS
        )
        return if (cmdRes.ok) {
            val count = cmdRes.result.optInt("objectCount", 0)
            val name = resolveDisplayName(context, uri) ?: "project.pblend"
            FileOperationResult(true, "Loaded $name ($count objects)")
        } else {
            FileOperationResult(false, cmdRes.error ?: "Invalid .pblend file")
        }
    }

    suspend fun exportGlbToUri(context: Context, uri: Uri): FileOperationResult {
        val cmdRes = commandBus.dispatch(
            command = CommandProtocol.IO_EXPORT_GLB,
            timeoutMs = IO_TIMEOUT_MS
        )
        if (!cmdRes.ok) {
            return FileOperationResult(false, cmdRes.error ?: "GLB export failed")
        }
        val b64 = cmdRes.result.optString("base64")
        if (b64.isBlank()) {
            return FileOperationResult(false, "Empty GLB output")
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("Cannot write to selected GLB destination")
                val name = resolveDisplayName(context, uri) ?: "model.glb"
                FileOperationResult(
                    ok = true,
                    message = "Exported $name (${formatSize(bytes.size)})",
                    byteLength = bytes.size
                )
            }.getOrElse { err ->
                FileOperationResult(false, "GLB write failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    suspend fun exportMp4ToUri(
        context: Context,
        uri: Uri,
        resolution: VideoResolution = VideoResolution.HD_720P,
        fps: Int? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): FileOperationResult {
        val tempFile = File(context.cacheDir, "meshforge_render_${System.currentTimeMillis()}.mp4")
        return try {
            val encodeRes = mp4Encoder.encodeAnimationToMp4(
                outputFile = tempFile,
                resolution = resolution,
                fpsOverride = fps,
                onProgress = onProgress
            )
            encodeRes.fold(
                onSuccess = { mp4File ->
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val sizeBytes = mp4File.length().toInt()
                            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                                mp4File.inputStream().use { input ->
                                    input.copyTo(out)
                                }
                                out.flush()
                            } ?: error("Cannot write MP4 to selected destination")
                            val name = resolveDisplayName(context, uri) ?: "animation.mp4"
                            FileOperationResult(
                                ok = true,
                                message = "Exported $name (${formatSize(sizeBytes)})",
                                byteLength = sizeBytes
                            )
                        }.getOrElse { err ->
                            FileOperationResult(false, "MP4 save failed: ${err.message ?: "I/O error"}")
                        }
                    }
                },
                onFailure = { err ->
                    FileOperationResult(false, "MP4 render failed: ${err.message ?: "Encoder error"}")
                }
            )
        } finally {
            runCatching { if (tempFile.exists()) tempFile.delete() }
        }
    }

    suspend fun exportObjToUri(context: Context, uri: Uri): FileOperationResult {
        val cmdRes = commandBus.dispatch(
            command = CommandProtocol.IO_EXPORT_OBJ,
            timeoutMs = IO_TIMEOUT_MS
        )
        if (!cmdRes.ok) {
            return FileOperationResult(false, cmdRes.error ?: "OBJ export failed")
        }
        val objText = cmdRes.result.optString("objText")
        if (objText.isBlank()) {
            return FileOperationResult(false, "Empty OBJ output")
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                val bytes = objText.toByteArray(StandardCharsets.UTF_8)
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: error("Cannot write to selected OBJ destination")
                val name = resolveDisplayName(context, uri) ?: "model.obj"
                FileOperationResult(
                    ok = true,
                    message = "Exported $name (${formatSize(bytes.size)})",
                    byteLength = bytes.size
                )
            }.getOrElse { err ->
                FileOperationResult(false, "OBJ write failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    suspend fun importModelFromUri(context: Context, uri: Uri): FileOperationResult {
        val displayName = resolveDisplayName(context, uri) ?: "ImportedModel"
        val lowerName = displayName.lowercase()

        val bytes = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Cannot read selected 3D file")
            }
        }.getOrElse { err ->
            return FileOperationResult(false, "Import read failed: ${err.message ?: "I/O error"}")
        }

        if (bytes.isEmpty()) {
            return FileOperationResult(false, "Selected 3D file is empty")
        }

        val isGlbMagic = bytes.size >= 4 &&
            bytes[0] == 'g'.code.toByte() &&
            bytes[1] == 'l'.code.toByte() &&
            bytes[2] == 'T'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

        val cmdRes = when {
            lowerName.endsWith(".obj") -> {
                val objText = bytes.toString(StandardCharsets.UTF_8)
                val payload = JSONObject()
                    .put("text", objText)
                    .put("filename", displayName)
                commandBus.dispatch(CommandProtocol.IO_IMPORT_OBJ, payload, timeoutMs = IO_TIMEOUT_MS)
            }

            lowerName.endsWith(".gltf") && !isGlbMagic -> {
                val gltfText = bytes.toString(StandardCharsets.UTF_8)
                val payload = JSONObject()
                    .put("text", gltfText)
                    .put("filename", displayName)
                commandBus.dispatch(CommandProtocol.IO_IMPORT_GLTF, payload, timeoutMs = IO_TIMEOUT_MS)
            }

            lowerName.endsWith(".glb") || isGlbMagic -> {
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val payload = JSONObject()
                    .put("base64", b64)
                    .put("filename", displayName)
                commandBus.dispatch(CommandProtocol.IO_IMPORT_GLTF, payload, timeoutMs = IO_TIMEOUT_MS)
            }

            else -> {
                val textHead = bytes.take(256).toByteArray().toString(StandardCharsets.UTF_8).trimStart()
                if (textHead.startsWith("{")) {
                    val payload = JSONObject()
                        .put("text", bytes.toString(StandardCharsets.UTF_8))
                        .put("filename", displayName)
                    commandBus.dispatch(CommandProtocol.IO_IMPORT_GLTF, payload, timeoutMs = IO_TIMEOUT_MS)
                } else {
                    val payload = JSONObject()
                        .put("text", bytes.toString(StandardCharsets.UTF_8))
                        .put("filename", displayName)
                    commandBus.dispatch(CommandProtocol.IO_IMPORT_OBJ, payload, timeoutMs = IO_TIMEOUT_MS)
                }
            }
        }

        return if (cmdRes.ok) {
            val meshCount = cmdRes.result.optInt("meshCount", 1)
            FileOperationResult(true, "Imported $displayName ($meshCount mesh)")
        } else {
            FileOperationResult(false, cmdRes.error ?: "Unsupported or malformed 3D model file")
        }
    }

    /**
     * Self-service AI export entry point writing directly into ExportFileManager (`mcp_exports/`)
     * for all supported formats: glb, gltf, obj, stl, pblend, png_render, mp4_animation.
     */
    suspend fun exportManagedAsset(
        context: Context,
        exportFileManager: com.example.mcp.ExportFileManager,
        format: String,
        filename: String? = null,
        objectIds: List<String>? = null,
        resolution: VideoResolution = VideoResolution.HD_720P,
        fps: Int? = null,
        width: Int? = null,
        height: Int? = null,
        cleanRender: Boolean = true,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): Result<com.example.mcp.ExportEntry> {
        val managedFormat = com.example.mcp.ManagedExportFormat.fromToolInput(format)
            ?: return Result.failure(
                IllegalArgumentException(
                    "Unsupported export format '$format' (use glb, gltf, obj, stl, pblend, png_render, or mp4_animation)"
                )
            )

        val objectIdsArray = objectIds?.takeIf { it.isNotEmpty() }?.let { org.json.JSONArray(it) }

        if (managedFormat == com.example.mcp.ManagedExportFormat.MP4) {
            val effectiveRes = if ((width ?: 0) >= 1900 || (height ?: 0) >= 1080) {
                VideoResolution.FHD_1080P
            } else {
                resolution
            }
            val tempFile = File(context.cacheDir, "mcp_anim_${System.currentTimeMillis()}.mp4")
            return try {
                val res = mp4Encoder.encodeAnimationToMp4(
                    outputFile = tempFile,
                    resolution = effectiveRes,
                    fpsOverride = fps,
                    onProgress = onProgress
                )
                res.mapCatching { mp4File ->
                    withContext(Dispatchers.IO) {
                        exportFileManager.registerExistingFile(
                            sourceFile = mp4File,
                            requestedFilename = filename,
                            format = com.example.mcp.ManagedExportFormat.MP4,
                            move = true
                        )
                    }
                }
            } finally {
                runCatching { if (tempFile.exists()) tempFile.delete() }
            }
        }

        val bytes: ByteArray = when (managedFormat) {
            com.example.mcp.ManagedExportFormat.GLB -> {
                val payload = JSONObject().apply {
                    if (objectIdsArray != null) put("objectIds", objectIdsArray)
                }
                val res = commandBus.dispatch(CommandProtocol.IO_EXPORT_GLB, payload, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return Result.failure(IllegalStateException(res.error ?: "GLB export failed"))
                Base64.decode(res.result.optString("base64"), Base64.DEFAULT)
            }

            com.example.mcp.ManagedExportFormat.GLTF -> {
                val payload = JSONObject().apply {
                    if (objectIdsArray != null) put("objectIds", objectIdsArray)
                }
                val res = commandBus.dispatch(CommandProtocol.IO_EXPORT_GLTF, payload, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return Result.failure(IllegalStateException(res.error ?: "glTF export failed"))
                val gltfText = res.result.optString("gltfText")
                if (gltfText.isNotBlank()) {
                    gltfText.toByteArray(StandardCharsets.UTF_8)
                } else {
                    Base64.decode(res.result.optString("base64"), Base64.DEFAULT)
                }
            }

            com.example.mcp.ManagedExportFormat.OBJ -> {
                val payload = JSONObject().apply {
                    if (objectIdsArray != null) put("objectIds", objectIdsArray)
                }
                val res = commandBus.dispatch(CommandProtocol.IO_EXPORT_OBJ, payload, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return Result.failure(IllegalStateException(res.error ?: "OBJ export failed"))
                res.result.optString("objText").toByteArray(StandardCharsets.UTF_8)
            }

            com.example.mcp.ManagedExportFormat.STL -> {
                val payload = JSONObject().apply {
                    if (objectIdsArray != null) put("objectIds", objectIdsArray)
                    put("binary", true)
                }
                val res = commandBus.dispatch(CommandProtocol.IO_EXPORT_STL, payload, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return Result.failure(IllegalStateException(res.error ?: "STL export failed"))
                val b64 = res.result.optString("base64")
                if (b64.isNotBlank()) {
                    Base64.decode(b64, Base64.DEFAULT)
                } else {
                    res.result.optString("stlText").toByteArray(StandardCharsets.UTF_8)
                }
            }

            com.example.mcp.ManagedExportFormat.PBLEND -> {
                val res = commandBus.dispatch(CommandProtocol.PROJECT_EXPORT_PBLEND, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return Result.failure(IllegalStateException(res.error ?: "Project export failed"))
                res.result.optString("json").toByteArray(StandardCharsets.UTF_8)
            }

            com.example.mcp.ManagedExportFormat.PNG -> {
                val payload = JSONObject().apply {
                    put("width", (width ?: 1024).coerceIn(64, 1920))
                    put("height", (height ?: 1024).coerceIn(64, 1920))
                    put("format", "png")
                    put("clean_render", cleanRender)
                    put("hide_gizmo", true)
                }
                val res = commandBus.dispatch(
                    CommandProtocol.VIEWPORT_CAPTURE_SCREENSHOT,
                    payload,
                    timeoutMs = IO_TIMEOUT_MS
                )
                if (!res.ok) return Result.failure(IllegalStateException(res.error ?: "PNG render failed"))
                val b64 = res.result.optString("base64")
                if (b64.isBlank()) return Result.failure(IllegalStateException("Empty PNG render output"))
                Base64.decode(b64, Base64.DEFAULT)
            }

            com.example.mcp.ManagedExportFormat.MP4 -> ByteArray(0)
        }

        if (bytes.isEmpty()) {
            return Result.failure(IllegalStateException("Exported ${managedFormat.wireFormat} output was empty"))
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                exportFileManager.registerBytes(
                    bytes = bytes,
                    requestedFilename = filename,
                    format = managedFormat
                )
            }
        }
    }

    /**
     * Internal local export entry point prepared for Phase 4 Embedded MCP Server tool calls.
     * Writes sanitized output into app-scoped external exports directory via SceneCommandBus.
     */
    suspend fun exportToLocalFile(
        context: Context,
        format: String,
        filename: String,
        resolution: VideoResolution = VideoResolution.HD_720P,
        fps: Int? = null,
        onProgress: (current: Int, total: Int) -> Unit = { _, _ -> }
    ): FileOperationResult {
        val parsedFormat = ExportFormat.fromString(format)
            ?: return FileOperationResult(false, "Unsupported export format '$format' (use glb, obj, pblend, or mp4)")

        val safeBase = sanitizeFilename(filename, defaultName = "meshforge_export")
        val finalName = if (safeBase.lowercase().endsWith(".${parsedFormat.extension}")) {
            safeBase
        } else {
            "$safeBase.${parsedFormat.extension}"
        }

        val exportDir = context.getExternalFilesDir("exports") ?: File(context.filesDir, "exports")

        if (parsedFormat == ExportFormat.MP4) {
            val outFile = withContext(Dispatchers.IO) {
                if (!exportDir.exists()) exportDir.mkdirs()
                val canonicalDir = exportDir.canonicalFile
                val target = File(canonicalDir, finalName).canonicalFile
                require(target.path.startsWith(canonicalDir.path + File.separator)) {
                    "Refusing to write outside app export directory"
                }
                target
            }
            val res = mp4Encoder.encodeAnimationToMp4(
                outputFile = outFile,
                resolution = resolution,
                fpsOverride = fps,
                onProgress = onProgress
            )
            return res.fold(
                onSuccess = { f ->
                    val sz = f.length().toInt()
                    FileOperationResult(
                        ok = true,
                        message = "Exported ${f.name} (${formatSize(sz)})",
                        filePath = f.absolutePath,
                        byteLength = sz
                    )
                },
                onFailure = { err ->
                    FileOperationResult(false, "MP4 encode failed: ${err.message ?: "Encoder error"}")
                }
            )
        }

        val bytes: ByteArray = when (parsedFormat) {
            ExportFormat.GLB -> {
                val res = commandBus.dispatch(CommandProtocol.IO_EXPORT_GLB, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return FileOperationResult(false, res.error ?: "GLB export failed")
                Base64.decode(res.result.optString("base64"), Base64.DEFAULT)
            }

            ExportFormat.OBJ -> {
                val res = commandBus.dispatch(CommandProtocol.IO_EXPORT_OBJ, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return FileOperationResult(false, res.error ?: "OBJ export failed")
                res.result.optString("objText").toByteArray(StandardCharsets.UTF_8)
            }

            ExportFormat.PBLEND -> {
                val res = commandBus.dispatch(CommandProtocol.PROJECT_EXPORT_PBLEND, timeoutMs = IO_TIMEOUT_MS)
                if (!res.ok) return FileOperationResult(false, res.error ?: "Project export failed")
                res.result.optString("json").toByteArray(StandardCharsets.UTF_8)
            }

            ExportFormat.MP4 -> ByteArray(0)
        }

        return withContext(Dispatchers.IO) {
            runCatching {
                if (!exportDir.exists()) exportDir.mkdirs()
                val canonicalDir = exportDir.canonicalFile
                val outFile = File(canonicalDir, finalName).canonicalFile
                require(outFile.path.startsWith(canonicalDir.path + File.separator)) {
                    "Refusing to write outside app export directory"
                }
                outFile.writeBytes(bytes)
                FileOperationResult(
                    ok = true,
                    message = "Exported ${outFile.name} (${formatSize(bytes.size)})",
                    filePath = outFile.absolutePath,
                    byteLength = bytes.size
                )
            }.getOrElse { err ->
                FileOperationResult(false, "Local export failed: ${err.message ?: "I/O error"}")
            }
        }
    }

    suspend fun captureProjectSnapshotJson(): String? {
        val res = commandBus.dispatch(CommandProtocol.PROJECT_EXPORT_PBLEND, timeoutMs = IO_TIMEOUT_MS)
        return if (res.ok) res.result.optString("json").ifBlank { null } else null
    }

    suspend fun restoreProjectSnapshotJson(json: String): Boolean {
        if (json.isBlank()) return false
        val payload = JSONObject().put("projectJson", json)
        val res = commandBus.dispatch(CommandProtocol.PROJECT_LOAD_PBLEND, payload, timeoutMs = IO_TIMEOUT_MS)
        return res.ok
    }

    private fun sanitizeFilename(raw: String, defaultName: String): String {
        val leaf = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = leaf.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_', '.')
        return cleaned.ifBlank { defaultName }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun formatSize(bytes: Int): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024f)
        else -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024f * 1024f))
    }

    companion object {
        private const val IO_TIMEOUT_MS = 30_000L
    }
}
