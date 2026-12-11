package com.example.mcp

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

enum class ManagedExportFormat(
    val wireFormat: String,
    val extension: String,
    val mimeType: String
) {
    GLB("glb", "glb", "model/gltf-binary"),
    GLTF("gltf", "gltf", "model/gltf+json"),
    OBJ("obj", "obj", "text/plain"),
    STL("stl", "stl", "model/stl"),
    PBLEND("pblend", "pblend", "application/json"),
    PNG("png", "png", "image/png"),
    MP4("mp4", "mp4", "video/mp4");

    companion object {
        fun fromToolInput(raw: String?): ManagedExportFormat? {
            return when (raw?.trim()?.lowercase()?.removePrefix(".")) {
                "glb" -> GLB
                "gltf" -> GLTF
                "obj" -> OBJ
                "stl" -> STL
                "pblend", "json" -> PBLEND
                "png", "png_render" -> PNG
                "mp4", "mp4_animation", "video" -> MP4
                else -> null
            }
        }

        fun fromStoredFormat(raw: String?): ManagedExportFormat? =
            entries.firstOrNull { it.wireFormat.equals(raw, ignoreCase = true) }
    }
}

data class ExportEntry(
    val exportId: String,
    val filename: String,
    val format: String,
    val mimeType: String,
    val sizeBytes: Long,
    val sha256: String,
    val createdAtIso: String,
    val createdAtMs: Long,
    val relativePath: String
) {
    val mcpResourceUri: String
        get() = "export://$exportId/$filename"

    val relativeDownloadPath: String
        get() = "/exports/$exportId/$filename"

    fun toJson(downloadUrl: String): JSONObject = JSONObject().apply {
        put("export_id", exportId)
        put("filename", filename)
        put("format", format)
        put("mime_type", mimeType)
        put("size_bytes", sizeBytes)
        put("sha256", sha256)
        put("created_at_iso", createdAtIso)
        put("download_url", downloadUrl)
        put("relative_download_path", relativeDownloadPath)
        put("mcp_resource_uri", mcpResourceUri)
    }
}

data class ExportChunkResult(
    val exportId: String,
    val filename: String,
    val mimeType: String,
    val offsetBytes: Long,
    val bytesRead: Int,
    val totalBytes: Long,
    val nextOffset: Long,
    val eof: Boolean,
    val sha256: String,
    val chunkBase64: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("ok", true)
        put("export_id", exportId)
        put("filename", filename)
        put("mime_type", mimeType)
        put("offset_bytes", offsetBytes)
        put("bytes_read", bytesRead)
        put("total_bytes", totalBytes)
        put("next_offset", nextOffset)
        put("eof", eof)
        put("sha256", sha256)
        put("chunk_base64", chunkBase64)
    }
}

data class ExportDeleteResult(
    val deletedCount: Int,
    val deletedIds: List<String>,
    val freedBytes: Long
)

/**
 * Manages AI-initiated exports inside `context.filesDir/mcp_exports/` with:
 * - Short 12-char alphanumeric IDs
 * - Path-traversal-proof filename sanitization & canonical boundary checks
 * - Persistent JSON registry (`index.json`) with SHA-256 verification
 * - Auto-pruning (max 25 newest exports, max 48h age)
 * - Chunked Base64 reader & 8MB binary MCP resource reader
 */
class ExportFileManager(
    private val rootDir: File,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val lock = Any()
    private val indexFile = File(rootDir, INDEX_FILE_NAME)
    private val _exportsFlow = MutableStateFlow<List<ExportEntry>>(emptyList())
    val exportsFlow: StateFlow<List<ExportEntry>> = _exportsFlow.asStateFlow()

    init {
        synchronized(lock) {
            if (!rootDir.exists()) rootDir.mkdirs()
            val entries = loadAndPruneLocked()
            _exportsFlow.value = entries
        }
    }

    fun registerBytes(
        bytes: ByteArray,
        requestedFilename: String?,
        format: ManagedExportFormat
    ): ExportEntry = synchronized(lock) {
        if (!rootDir.exists()) rootDir.mkdirs()
        val entries = loadAndPruneLocked().toMutableList()
        val exportId = generateShortExportId(entries.map { it.exportId }.toSet())
        val safeFilename = sanitizeFilename(
            rawFilename = requestedFilename,
            extension = format.extension,
            defaultBaseName = "meshforge_${format.wireFormat}"
        )
        val entryDir = resolveEntryDirLocked(exportId)
        if (!entryDir.exists()) entryDir.mkdirs()
        val targetFile = resolveTargetFileLocked(entryDir, safeFilename)
        targetFile.writeBytes(bytes)

        val nowMs = clockMs()
        val entry = ExportEntry(
            exportId = exportId,
            filename = safeFilename,
            format = format.wireFormat,
            mimeType = format.mimeType,
            sizeBytes = bytes.size.toLong(),
            sha256 = computeSha256Hex(bytes),
            createdAtIso = formatIsoUtc(nowMs),
            createdAtMs = nowMs,
            relativePath = "$exportId/$safeFilename"
        )
        entries.add(0, entry)
        val trimmed = pruneAndSaveLocked(entries, forceSave = true)
        _exportsFlow.value = trimmed
        entry
    }

    fun registerExistingFile(
        sourceFile: File,
        requestedFilename: String?,
        format: ManagedExportFormat,
        move: Boolean = true
    ): ExportEntry = synchronized(lock) {
        require(sourceFile.exists() && sourceFile.isFile) {
            "Source export file does not exist: ${sourceFile.name}"
        }
        if (!rootDir.exists()) rootDir.mkdirs()
        val entries = loadAndPruneLocked().toMutableList()
        val exportId = generateShortExportId(entries.map { it.exportId }.toSet())
        val safeFilename = sanitizeFilename(
            rawFilename = requestedFilename ?: sourceFile.name,
            extension = format.extension,
            defaultBaseName = "meshforge_${format.wireFormat}"
        )
        val entryDir = resolveEntryDirLocked(exportId)
        if (!entryDir.exists()) entryDir.mkdirs()
        val targetFile = resolveTargetFileLocked(entryDir, safeFilename)

        if (move) {
            if (!sourceFile.renameTo(targetFile)) {
                sourceFile.copyTo(targetFile, overwrite = true)
                sourceFile.delete()
            }
        } else {
            sourceFile.copyTo(targetFile, overwrite = true)
        }

        val nowMs = clockMs()
        val entry = ExportEntry(
            exportId = exportId,
            filename = safeFilename,
            format = format.wireFormat,
            mimeType = format.mimeType,
            sizeBytes = targetFile.length(),
            sha256 = computeSha256Hex(targetFile),
            createdAtIso = formatIsoUtc(nowMs),
            createdAtMs = nowMs,
            relativePath = "$exportId/$safeFilename"
        )
        entries.add(0, entry)
        val trimmed = pruneAndSaveLocked(entries, forceSave = true)
        _exportsFlow.value = trimmed
        entry
    }

    fun listExports(): List<ExportEntry> = synchronized(lock) {
        val cleaned = loadAndPruneLocked()
        _exportsFlow.value = cleaned
        cleaned
    }

    fun getExport(exportId: String): ExportEntry? = synchronized(lock) {
        val norm = normalizeExportId(exportId) ?: return@synchronized null
        val cleaned = loadAndPruneLocked()
        _exportsFlow.value = cleaned
        cleaned.firstOrNull { it.exportId == norm }
    }

    fun getExportFile(exportId: String): File? = synchronized(lock) {
        val norm = normalizeExportId(exportId) ?: return@synchronized null
        val cleaned = loadAndPruneLocked()
        _exportsFlow.value = cleaned
        val entry = cleaned.firstOrNull { it.exportId == norm } ?: return@synchronized null
        val file = resolveRelativeFileLocked(entry.relativePath)
        if (file != null && file.isFile) file else null
    }

    fun readChunk(
        exportId: String,
        offsetBytes: Long = 0L,
        chunkBytes: Int = DEFAULT_CHUNK_BYTES
    ): Result<ExportChunkResult> = synchronized(lock) {
        val norm = normalizeExportId(exportId)
            ?: return@synchronized Result.failure(IllegalArgumentException("Invalid export_id '$exportId'"))
        val cleaned = loadAndPruneLocked()
        _exportsFlow.value = cleaned
        val entry = cleaned.firstOrNull { it.exportId == norm }
            ?: return@synchronized Result.failure(NoSuchElementException("Export '$norm' not found"))
        val file = resolveRelativeFileLocked(entry.relativePath)
            ?: return@synchronized Result.failure(IllegalStateException("Export file path invalid"))
        if (!file.isFile) {
            return@synchronized Result.failure(NoSuchElementException("Export file missing on disk"))
        }

        val totalBytes = file.length()
        if (offsetBytes < 0L) {
            return@synchronized Result.failure(IllegalArgumentException("offset_bytes must be >= 0"))
        }
        val safeChunk = chunkBytes.coerceIn(1, MAX_CHUNK_BYTES)
        if (offsetBytes >= totalBytes) {
            return@synchronized Result.success(
                ExportChunkResult(
                    exportId = entry.exportId,
                    filename = entry.filename,
                    mimeType = entry.mimeType,
                    offsetBytes = offsetBytes,
                    bytesRead = 0,
                    totalBytes = totalBytes,
                    nextOffset = totalBytes,
                    eof = true,
                    sha256 = entry.sha256,
                    chunkBase64 = ""
                )
            )
        }

        val toRead = minOf(safeChunk.toLong(), totalBytes - offsetBytes).toInt()
        val buffer = ByteArray(toRead)
        var actuallyRead = 0
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(offsetBytes)
            while (actuallyRead < toRead) {
                val n = raf.read(buffer, actuallyRead, toRead - actuallyRead)
                if (n <= 0) break
                actuallyRead += n
            }
        }
        val slice = if (actuallyRead == buffer.size) buffer else buffer.copyOf(actuallyRead)
        val b64 = Base64.getEncoder().encodeToString(slice)
        val nextOffset = offsetBytes + actuallyRead
        Result.success(
            ExportChunkResult(
                exportId = entry.exportId,
                filename = entry.filename,
                mimeType = entry.mimeType,
                offsetBytes = offsetBytes,
                bytesRead = actuallyRead,
                totalBytes = totalBytes,
                nextOffset = nextOffset,
                eof = nextOffset >= totalBytes,
                sha256 = entry.sha256,
                chunkBase64 = b64
            )
        )
    }

    fun readBinaryResource(
        uri: String,
        downloadUrlResolver: (ExportEntry) -> String
    ): Result<Pair<ExportEntry, String>> = synchronized(lock) {
        val exportId = parseExportIdFromResourceUri(uri)
            ?: return@synchronized Result.failure(IllegalArgumentException("Malformed export resource URI '$uri'"))
        val cleaned = loadAndPruneLocked()
        _exportsFlow.value = cleaned
        val entry = cleaned.firstOrNull { it.exportId == exportId }
            ?: return@synchronized Result.failure(NoSuchElementException("Export resource not found: '$uri'"))

        if (entry.sizeBytes > MAX_MCP_RESOURCE_BYTES) {
            val url = downloadUrlResolver(entry)
            return@synchronized Result.failure(
                IllegalStateException(
                    "File '${entry.filename}' (${entry.sizeBytes} bytes) exceeds 8 MB inline MCP resource limit. " +
                        "Download directly from $url or call download_exported_file(export_id='${entry.exportId}')."
                )
            )
        }

        val file = resolveRelativeFileLocked(entry.relativePath)
            ?: return@synchronized Result.failure(IllegalStateException("Export file path invalid"))
        if (!file.isFile) {
            return@synchronized Result.failure(NoSuchElementException("Export file missing for '$uri'"))
        }
        val bytes = file.readBytes()
        val blob = Base64.getEncoder().encodeToString(bytes)
        Result.success(entry to blob)
    }

    fun deleteExport(exportId: String): ExportDeleteResult = synchronized(lock) {
        val norm = normalizeExportId(exportId)
            ?: return@synchronized ExportDeleteResult(0, emptyList(), 0L)
        val current = loadAndPruneLocked().toMutableList()
        val idx = current.indexOfFirst { it.exportId == norm }
        if (idx < 0) {
            _exportsFlow.value = current
            return@synchronized ExportDeleteResult(0, emptyList(), 0L)
        }
        val removed = current.removeAt(idx)
        val freed = deleteEntryStorageLocked(removed)
        saveIndexLocked(current)
        _exportsFlow.value = current
        ExportDeleteResult(1, listOf(removed.exportId), freed)
    }

    fun deleteAll(): ExportDeleteResult = synchronized(lock) {
        val current = loadAndPruneLocked()
        var freed = 0L
        val deletedIds = mutableListOf<String>()
        for (entry in current) {
            freed += deleteEntryStorageLocked(entry)
            deletedIds += entry.exportId
        }
        // Clean any leftover directories inside rootDir except index.json
        rootDir.listFiles()?.forEach { child ->
            if (child.name != INDEX_FILE_NAME) {
                freed += computeDirSize(child)
                child.deleteRecursively()
            }
        }
        saveIndexLocked(emptyList())
        _exportsFlow.value = emptyList()
        ExportDeleteResult(deletedIds.size, deletedIds, freed)
    }

    private fun loadAndPruneLocked(): List<ExportEntry> {
        val loaded = readIndexLocked()
        return pruneAndSaveLocked(loaded)
    }

    private fun pruneAndSaveLocked(
        entries: List<ExportEntry>,
        forceSave: Boolean = false
    ): List<ExportEntry> {
        val now = clockMs()
        val seenIds = mutableSetOf<String>()
        val valid = mutableListOf<ExportEntry>()
        val toRemove = mutableListOf<ExportEntry>()

        val sorted = entries.sortedByDescending { it.createdAtMs }
        for (entry in sorted) {
            val file = resolveRelativeFileLocked(entry.relativePath)
            val isTooOld = (now - entry.createdAtMs) > MAX_AGE_MS
            val exists = file != null && file.isFile
            if (!exists || isTooOld || !seenIds.add(entry.exportId) || valid.size >= MAX_EXPORTS) {
                toRemove += entry
            } else {
                valid += entry
            }
        }

        if (forceSave || toRemove.isNotEmpty() || valid.size != entries.size) {
            for (rem in toRemove) {
                deleteEntryStorageLocked(rem)
            }
            saveIndexLocked(valid)
        }
        return valid
    }

    private fun readIndexLocked(): List<ExportEntry> {
        if (!indexFile.isFile) return emptyList()
        return runCatching {
            val raw = indexFile.readText(Charsets.UTF_8)
            val arr = indexJson.parseToJsonElement(raw).jsonArray
            buildList {
                for (element in arr) {
                    val obj = element.jsonObject
                    val id = normalizeExportId(obj["export_id"]?.jsonPrimitive?.contentOrNull) ?: continue
                    val filename = obj["filename"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
                    val format = obj["format"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
                    val mime = obj["mime_type"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
                    val size = obj["size_bytes"]?.jsonPrimitive?.longOrNull?.takeIf { it >= 0L } ?: continue
                    val sha = obj["sha256"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
                    val createdIso = obj["created_at_iso"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: continue
                    val createdMs = obj["created_at_ms"]?.jsonPrimitive?.longOrNull ?: 0L
                    val relPath = obj["relative_path"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "$id/$filename"
                    add(
                        ExportEntry(
                            exportId = id,
                            filename = filename,
                            format = format,
                            mimeType = mime,
                            sizeBytes = size,
                            sha256 = sha,
                            createdAtIso = createdIso,
                            createdAtMs = createdMs,
                            relativePath = relPath
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveIndexLocked(entries: List<ExportEntry>) {
        if (!rootDir.exists()) rootDir.mkdirs()
        val arr: JsonArray = buildJsonArray {
            for (entry in entries) {
                add(buildJsonObject {
                    put("export_id", entry.exportId)
                    put("filename", entry.filename)
                    put("format", entry.format)
                    put("mime_type", entry.mimeType)
                    put("size_bytes", entry.sizeBytes)
                    put("sha256", entry.sha256)
                    put("created_at_iso", entry.createdAtIso)
                    put("created_at_ms", entry.createdAtMs)
                    put("relative_path", entry.relativePath)
                })
            }
        }
        val encoded = indexJson.encodeToString(JsonArray.serializer(), arr)
        val tmp = File(rootDir, "$INDEX_FILE_NAME.tmp")
        tmp.writeText(encoded, Charsets.UTF_8)
        if (!tmp.renameTo(indexFile)) {
            indexFile.writeText(encoded, Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun deleteEntryStorageLocked(entry: ExportEntry): Long {
        val file = resolveRelativeFileLocked(entry.relativePath) ?: return 0L
        val bytes = if (file.isFile) file.length() else 0L
        val entryDir = resolveEntryDirLocked(entry.exportId)
        if (entryDir.exists()) {
            entryDir.deleteRecursively()
        } else if (file.exists()) {
            file.delete()
        }
        return bytes
    }

    private fun computeDirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { computeDirSize(it) } ?: 0L
    }

    private fun resolveEntryDirLocked(exportId: String): File {
        val canonicalRoot = rootDir.canonicalFile
        val dir = File(canonicalRoot, exportId).canonicalFile
        require(dir.path.startsWith(canonicalRoot.path + File.separator)) {
            "Invalid export directory traversal for '$exportId'"
        }
        return dir
    }

    private fun resolveTargetFileLocked(entryDir: File, safeFilename: String): File {
        val canonicalDir = entryDir.canonicalFile
        val target = File(canonicalDir, safeFilename).canonicalFile
        require(target.path.startsWith(canonicalDir.path + File.separator)) {
            "Refusing to write outside export directory"
        }
        return target
    }

    private fun resolveRelativeFileLocked(relativePath: String): File? {
        if (relativePath.isBlank() || relativePath.contains("..")) return null
        val canonicalRoot = rootDir.canonicalFile
        val candidate = File(canonicalRoot, relativePath).canonicalFile
        if (!candidate.path.startsWith(canonicalRoot.path + File.separator)) {
            return null
        }
        return candidate
    }

    private fun generateShortExportId(existing: Set<String>): String {
        repeat(16) {
            val candidate = UUID.randomUUID().toString().replace("-", "").take(12).lowercase()
            if (candidate !in existing) return candidate
        }
        return UUID.randomUUID().toString().replace("-", "").take(12).lowercase()
    }

    companion object {
        const val MAX_EXPORTS = 25
        const val MAX_AGE_MS = 48L * 60L * 60L * 1000L
        const val DEFAULT_CHUNK_BYTES = 262_144
        const val MAX_CHUNK_BYTES = 1_048_576
        const val MAX_MCP_RESOURCE_BYTES = 8L * 1024L * 1024L
        private const val INDEX_FILE_NAME = "index.json"
        private val ID_REGEX = Regex("^[a-z0-9]{8,24}$")
        private val indexJson = Json { prettyPrint = true; ignoreUnknownKeys = true }

        fun defaultDir(context: Context): File =
            File(context.applicationContext.filesDir, "mcp_exports")

        fun normalizeExportId(raw: String?): String? {
            val cleaned = raw?.trim()?.lowercase() ?: return null
            return cleaned.takeIf { ID_REGEX.matches(it) }
        }

        fun parseExportIdFromResourceUri(uri: String?): String? {
            if (uri.isNullOrBlank() || !uri.startsWith("export://")) return null
            val remainder = uri.removePrefix("export://").trimStart('/')
            val idPart = remainder.substringBefore('/').trim()
            return normalizeExportId(idPart)
        }

        /**
         * Path-traversal-proof filename sanitization:
         * - Strips directory prefixes (`/` and `\`) and `..` segments
         * - Replaces unsafe characters with `_`
         * - Enforces expected format extension
         */
        fun sanitizeFilename(
            rawFilename: String?,
            extension: String,
            defaultBaseName: String = "meshforge_export"
        ): String {
            val cleanExt = extension.trim().lowercase().removePrefix(".")
                .replace(Regex("[^a-z0-9]"), "")
                .ifBlank { "bin" }

            val raw = (rawFilename ?: "").trim()
            val leaf = raw
                .replace('\\', '/')
                .substringAfterLast('/')
                .replace("..", "_")

            var cleaned = leaf
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('.', '_', '-', ' ')

            if (cleaned.isBlank() || cleaned == cleanExt) {
                cleaned = defaultBaseName
            }

            // Strip mismatched or repeated trailing extension if needed, and ensure exact .<ext>
            val lower = cleaned.lowercase()
            val withExt = if (lower.endsWith(".$cleanExt")) {
                val base = cleaned.dropLast(cleanExt.length + 1).trimEnd('.', '_')
                if (base.isBlank()) "$defaultBaseName.$cleanExt" else "$base.$cleanExt"
            } else {
                "$cleaned.$cleanExt"
            }

            return if (withExt.length > 96) {
                val baseLimit = (96 - cleanExt.length - 1).coerceAtLeast(8)
                "${withExt.substring(0, baseLimit).trimEnd('.', '_')}.$cleanExt"
            } else {
                withExt
            }
        }

        fun computeSha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(it) }
        }

        fun computeSha256Hex(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(16 * 1024)
            FileInputStream(file).use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        fun formatIsoUtc(timestampMs: Long): String {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            return sdf.format(Date(timestampMs))
        }

        fun formatByteSize(bytes: Long): String = when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
