package com.example.importer

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream

data class NamedAssetBytes(
    val path: String,
    val bytes: ByteArray
)

class VirtualAssetBundle(
    val primaryEntryPath: String,
    val primaryFormat: ModelFormat,
    private val entries: Map<String, ByteArray>,
    val tempDirectory: File? = null
) {
    private val normalizedMap: Map<String, Pair<String, ByteArray>>
    private val lowerPathMap: Map<String, Pair<String, ByteArray>>
    private val lowerBaseNameMap: Map<String, Pair<String, ByteArray>>

    init {
        val norm = LinkedHashMap<String, Pair<String, ByteArray>>()
        val lower = LinkedHashMap<String, Pair<String, ByteArray>>()
        val base = LinkedHashMap<String, Pair<String, ByteArray>>()
        for ((rawPath, data) in entries) {
            val clean = ImportSourceResolver.normalizePath(rawPath)
            norm[clean] = clean to data
            lower[clean.lowercase(Locale.US)] = clean to data
            val fileName = clean.substringAfterLast('/')
            if (fileName.isNotEmpty() && !base.containsKey(fileName.lowercase(Locale.US))) {
                base[fileName.lowercase(Locale.US)] = clean to data
            }
        }
        normalizedMap = norm
        lowerPathMap = lower
        lowerBaseNameMap = base
    }

    val primaryBytes: ByteArray
        get() = normalizedMap[ImportSourceResolver.normalizePath(primaryEntryPath)]?.second
            ?: entries.values.firstOrNull()
            ?: ByteArray(0)

    val allPaths: Set<String> get() = normalizedMap.keys

    fun findAsset(rawRef: String, relativeTo: String? = primaryEntryPath): NamedAssetBytes? {
        if (rawRef.isBlank()) return null
        val decoded = runCatching {
            URLDecoder.decode(rawRef.trim(), StandardCharsets.UTF_8.name())
        }.getOrDefault(rawRef.trim())

        val stripped = ImportSourceResolver.stripWindowsAndSchemePrefixes(decoded)
        val normalizedRef = ImportSourceResolver.normalizePath(stripped)

        // 1. Direct normalized path
        normalizedMap[normalizedRef]?.let { return NamedAssetBytes(it.first, it.second) }

        // 2. Relative to parent directory of referencing file
        if (!relativeTo.isNullOrBlank()) {
            val relParent = ImportSourceResolver.normalizePath(relativeTo).substringBeforeLast('/', "")
            if (relParent.isNotEmpty()) {
                val joined = ImportSourceResolver.resolveRelativePath(relParent, normalizedRef)
                normalizedMap[joined]?.let { return NamedAssetBytes(it.first, it.second) }
                lowerPathMap[joined.lowercase(Locale.US)]?.let { return NamedAssetBytes(it.first, it.second) }
            }
        }

        // 3. Case-insensitive path match
        lowerPathMap[normalizedRef.lowercase(Locale.US)]?.let { return NamedAssetBytes(it.first, it.second) }

        // 4. Suffix path match (useful when ZIP has a top-level wrapper folder)
        val lowerRef = normalizedRef.lowercase(Locale.US)
        for ((key, value) in lowerPathMap) {
            if (key.endsWith("/$lowerRef")) {
                return NamedAssetBytes(value.first, value.second)
            }
        }

        // 5. Basename fallback (strips Windows/Blender absolute paths like C:\Users\...\tex.png)
        val baseName = normalizedRef.substringAfterLast('/').lowercase(Locale.US)
        if (baseName.isNotEmpty()) {
            lowerBaseNameMap[baseName]?.let { return NamedAssetBytes(it.first, it.second) }
        }

        return null
    }

    fun cleanup() {
        tempDirectory?.let { dir ->
            runCatching { dir.deleteRecursively() }
        }
    }
}

object ImportSourceResolver {
    private const val MAX_SINGLE_FILE_BYTES = 128L * 1024L * 1024L // 128 MB
    private const val MAX_ZIP_ENTRIES = 512
    private const val MAX_ZIP_TOTAL_BYTES = 160L * 1024L * 1024L // 160 MB

    private val PRIMARY_FORMAT_PRIORITY = listOf(
        ModelFormat.GLB,
        ModelFormat.GLTF,
        ModelFormat.FBX_BINARY,
        ModelFormat.FBX_ASCII,
        ModelFormat.OBJ,
        ModelFormat.STL_BINARY,
        ModelFormat.STL_ASCII,
        ModelFormat.PLY,
        ModelFormat.DAE
    )

    fun detectFormat(bytes: ByteArray, fileName: String? = null): ModelFormat {
        if (bytes.isEmpty()) return ModelFormat.UNKNOWN

        // 1. ZIP signature: PK\x03\x04 (or empty/spanned PK\x05\x06)
        if (bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            ((bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()) ||
                (bytes[2] == 0x05.toByte() && bytes[3] == 0x06.toByte()))
        ) {
            return ModelFormat.ZIP
        }

        // 2. GLB magic: 0x46546C67 ('g','l','T','F') in little-endian
        if (bytes.size >= 12) {
            val magic = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (magic == 0x46546C67) {
                return ModelFormat.GLB
            }
        }

        // 3. FBX Binary magic: "Kaydara FBX Binary  \u0000"
        if (bytes.size >= 21) {
            val headerAscii = String(bytes, 0, 18, StandardCharsets.US_ASCII)
            if (headerAscii == "Kaydara FBX Binary") {
                return ModelFormat.FBX_BINARY
            }
        }

        // 4. PLY magic: "ply\n" or "ply\r\n"
        if (bytes.size >= 4) {
            val start4 = String(bytes, 0, minOf(bytes.size, 8), StandardCharsets.US_ASCII)
            if (start4.startsWith("ply\n") || start4.startsWith("ply\r\n") || start4.startsWith("ply\r")) {
                return ModelFormat.PLY
            }
        }

        // 5. Binary STL anti-trap check BEFORE trusting "solid " text header!
        if (isBinaryStl(bytes)) {
            return ModelFormat.STL_BINARY
        }

        // 6. Inspect leading UTF-8 snippet (skip optional UTF-8 BOM)
        val bomOffset = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() &&
            bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte()
        ) 3 else 0
        val headLen = minOf(bytes.size - bomOffset, 4096)
        val snippet = String(bytes, bomOffset, headLen, StandardCharsets.UTF_8)
        val trimmed = snippet.trimStart()

        // glTF JSON
        if (trimmed.startsWith("{")) {
            if (trimmed.contains("\"asset\"") ||
                trimmed.contains("\"meshes\"") ||
                trimmed.contains("\"scenes\"") ||
                trimmed.contains("\"buffers\"") ||
                fileName?.lowercase(Locale.US)?.endsWith(".gltf") == true
            ) {
                return ModelFormat.GLTF
            }
        }

        // COLLADA (.dae)
        if (trimmed.startsWith("<") && (trimmed.contains("<COLLADA", ignoreCase = true) ||
                fileName?.lowercase(Locale.US)?.endsWith(".dae") == true)
        ) {
            return ModelFormat.DAE
        }

        // ASCII FBX
        if (trimmed.contains("; FBX ") || trimmed.contains("FBXHeaderExtension:")) {
            return ModelFormat.FBX_ASCII
        }

        // ASCII STL
        if (trimmed.startsWith("solid", ignoreCase = true) &&
            (trimmed.contains("facet", ignoreCase = true) ||
                trimmed.contains("endsolid", ignoreCase = true) ||
                fileName?.lowercase(Locale.US)?.endsWith(".stl") == true)
        ) {
            return ModelFormat.STL_ASCII
        }

        // OBJ heuristic (works even when extension is missing or renamed)
        val lines = snippet.lineSequence().take(80).map { it.trim() }.toList()
        val hasObjDirective = lines.any { line ->
            line.startsWith("v ") || line.startsWith("v\t") ||
                line.startsWith("vn ") || line.startsWith("vt ") ||
                line.startsWith("f ") || line.startsWith("mtllib ") ||
                line.startsWith("usemtl ") || line.startsWith("o ")
        }
        if (hasObjDirective) {
            return ModelFormat.OBJ
        }

        // Extension fallback
        return when (fileName?.substringAfterLast('.', "")?.lowercase(Locale.US)) {
            "glb" -> ModelFormat.GLB
            "gltf" -> ModelFormat.GLTF
            "obj" -> ModelFormat.OBJ
            "stl" -> if (bytes.size >= 84) ModelFormat.STL_BINARY else ModelFormat.STL_ASCII
            "fbx" -> ModelFormat.FBX_ASCII
            "ply" -> ModelFormat.PLY
            "dae" -> ModelFormat.DAE
            "zip" -> ModelFormat.ZIP
            else -> ModelFormat.UNKNOWN
        }
    }

    fun isBinaryStl(bytes: ByteArray): Boolean {
        if (bytes.size < 84) return false
        val triCountUnsigned = ByteBuffer.wrap(bytes, 80, 4)
            .order(ByteOrder.LITTLE_ENDIAN)
            .int.toLong() and 0xFFFFFFFFL
        if (triCountUnsigned <= 0L || triCountUnsigned > 25_000_000L) return false
        val expectedSize = 84L + triCountUnsigned * 50L
        return expectedSize == bytes.size.toLong()
    }

    fun resolveFromUris(
        context: Context,
        uris: List<Uri>,
        issues: MutableList<ImportIssue>
    ): VirtualAssetBundle {
        require(uris.isNotEmpty()) { "Tidak ada file yang dipilih untuk diimpor." }
        val namedFiles = mutableListOf<NamedAssetBytes>()
        for (uri in uris) {
            val displayName = queryDisplayName(context, uri) ?: "imported_model"
            val bytes = readUriBytesBounded(context, uri, MAX_SINGLE_FILE_BYTES)
            namedFiles.add(NamedAssetBytes(displayName, bytes))
        }
        val cacheRoot = File(context.cacheDir, "model_importer_tmp")
        return resolveFromNamedBytes(namedFiles, cacheRoot, issues)
    }

    fun resolveFromNamedBytes(
        files: List<NamedAssetBytes>,
        cacheBaseDir: File? = null,
        issues: MutableList<ImportIssue>
    ): VirtualAssetBundle {
        require(files.isNotEmpty()) { "Input file kosong." }

        // If a single ZIP archive (or one of the files is a ZIP), extract safely
        val zipFile = files.firstOrNull { detectFormat(it.bytes, it.path) == ModelFormat.ZIP }
        if (zipFile != null && (files.size == 1 || files.none { isPrimary3DFormat(detectFormat(it.bytes, it.path)) })) {
            val tempDir = cacheBaseDir?.let { base ->
                File(base, "zip_${UUID.randomUUID()}").apply { mkdirs() }
            }
            return extractZipSafely(zipFile.bytes, tempDir, issues)
        }

        val entryMap = LinkedHashMap<String, ByteArray>()
        var bestPath: String? = null
        var bestFormat: ModelFormat = ModelFormat.UNKNOWN
        var bestPriority = Int.MAX_VALUE

        for (file in files) {
            val cleanPath = normalizePath(file.path)
            entryMap[cleanPath] = file.bytes
            val fmt = detectFormat(file.bytes, cleanPath)
            val prio = PRIMARY_FORMAT_PRIORITY.indexOf(fmt)
            if (prio in 0 until bestPriority) {
                bestPriority = prio
                bestPath = cleanPath
                bestFormat = fmt
            }
        }

        if (bestPath == null || bestFormat == ModelFormat.UNKNOWN) {
            val first = files.first()
            throw IllegalArgumentException(
                "Format file 3D tidak dikenali untuk '${first.path}'. Format yang didukung: GLB, glTF, OBJ, STL, FBX, PLY, DAE, ZIP."
            )
        }

        return VirtualAssetBundle(
            primaryEntryPath = bestPath,
            primaryFormat = bestFormat,
            entries = entryMap,
            tempDirectory = null
        )
    }

    fun extractZipSafely(
        zipBytes: ByteArray,
        extractDir: File?,
        issues: MutableList<ImportIssue>
    ): VirtualAssetBundle {
        val canonicalRoot = extractDir?.canonicalFile?.apply { mkdirs() }
        val entries = LinkedHashMap<String, ByteArray>()
        var entryCount = 0
        var totalUncompressed = 0L

        try {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val rawName = entry.name ?: continue
                    val normalizedName = normalizeZipEntryName(rawName)

                    // Strict Anti-Zip-Slip check (both path-segment check AND canonical file check)
                    if (isTraversalPath(rawName) || isTraversalPath(normalizedName)) {
                        throw SecurityException("Zip-Slip terdeteksi dan diblokir pada entry: $rawName")
                    }
                    if (canonicalRoot != null) {
                        val candidate = File(canonicalRoot, normalizedName).canonicalFile
                        val rootPrefix = canonicalRoot.path.trimEnd(File.separatorChar) + File.separatorChar
                        if (!candidate.path.startsWith(rootPrefix) && candidate.path != canonicalRoot.path) {
                            throw SecurityException("Zip-Slip canonical path diblokir: $rawName")
                        }
                    }

                    // Skip directories and macOS resource fork metadata
                    if (entry.isDirectory ||
                        normalizedName.isEmpty() ||
                        normalizedName.startsWith("__MACOSX/") ||
                        normalizedName.substringAfterLast('/').startsWith("._")
                    ) {
                        zis.closeEntry()
                        continue
                    }

                    entryCount++
                    if (entryCount > MAX_ZIP_ENTRIES) {
                        issues.add(
                            ImportIssue(
                                ImportSeverity.WARNING,
                                "ZIP_ENTRY_LIMIT",
                                "Arsip ZIP melebihi batas $MAX_ZIP_ENTRIES file; file selebihnya dilewati demi mencegah OOM."
                            )
                        )
                        break
                    }

                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = zis.read(buf)
                        if (read <= 0) break
                        totalUncompressed += read
                        if (totalUncompressed > MAX_ZIP_TOTAL_BYTES) {
                            throw SecurityException(
                                "Ukuran dekompresi ZIP melebihi batas aman (${MAX_ZIP_TOTAL_BYTES / (1024 * 1024)} MB)."
                            )
                        }
                        out.write(buf, 0, read)
                    }
                    val data = out.toByteArray()
                    entries[normalizedName] = data

                    if (canonicalRoot != null) {
                        val outFile = File(canonicalRoot, normalizedName)
                        outFile.parentFile?.mkdirs()
                        FileOutputStream(outFile).use { fos -> fos.write(data) }
                    }
                    zis.closeEntry()
                }
            }
        } catch (t: Throwable) {
            canonicalRoot?.deleteRecursively()
            throw t
        }

        if (entries.isEmpty()) {
            canonicalRoot?.deleteRecursively()
            throw IllegalArgumentException("Arsip ZIP tidak berisi file model 3D yang valid.")
        }

        var bestPath: String? = null
        var bestFormat = ModelFormat.UNKNOWN
        var bestPriority = Int.MAX_VALUE

        for ((path, data) in entries) {
            val fmt = detectFormat(data, path)
            val prio = PRIMARY_FORMAT_PRIORITY.indexOf(fmt)
            if (prio in 0 until bestPriority) {
                bestPriority = prio
                bestPath = path
                bestFormat = fmt
            }
        }

        if (bestPath == null || bestFormat == ModelFormat.UNKNOWN) {
            canonicalRoot?.deleteRecursively()
            throw IllegalArgumentException(
                "Tidak ditemukan file model 3D (.glb, .gltf, .obj, .stl, .fbx, .ply, .dae) di dalam ZIP."
            )
        }

        issues.add(
            ImportIssue(
                ImportSeverity.INFO,
                "ZIP_EXTRACTED",
                "ZIP diekstrak (${entries.size} file). Model utama: $bestPath (${bestFormat.label})."
            )
        )

        return VirtualAssetBundle(
            primaryEntryPath = bestPath,
            primaryFormat = bestFormat,
            entries = entries,
            tempDirectory = canonicalRoot
        )
    }

    fun isPrimary3DFormat(format: ModelFormat): Boolean = PRIMARY_FORMAT_PRIORITY.contains(format)

    internal fun isTraversalPath(rawPath: String): Boolean {
        val unified = rawPath.replace('\\', '/')
        if (unified.startsWith("/") || unified.contains('\u0000')) return true
        if (unified.length >= 2 && unified[1] == ':') return true
        val segments = unified.split('/')
        return segments.any { it == ".." }
    }

    internal fun normalizeZipEntryName(rawName: String): String {
        return rawName.replace('\\', '/').trimStart('/')
    }

    internal fun stripWindowsAndSchemePrefixes(raw: String): String {
        var s = raw.trim().trim('"', '\'')
        if (s.startsWith("file://", ignoreCase = true)) {
            s = s.substring(7)
        }
        s = s.replace('\\', '/')
        // Strip Windows drive prefix e.g. C:/Users/...
        if (s.length >= 3 && s[0].isLetter() && s[1] == ':' && s[2] == '/') {
            s = s.substring(3)
        }
        return s
    }

    internal fun normalizePath(raw: String): String {
        val unified = raw.replace('\\', '/').trim()
        val parts = ArrayDeque<String>()
        for (segment in unified.split('/')) {
            when {
                segment.isEmpty() || segment == "." -> Unit
                segment == ".." -> if (parts.isNotEmpty()) parts.removeLast()
                else -> parts.addLast(segment)
            }
        }
        return parts.joinToString("/")
    }

    internal fun resolveRelativePath(baseDir: String, relativeRef: String): String {
        val combined = if (baseDir.isEmpty()) relativeRef else "$baseDir/$relativeRef"
        return normalizePath(combined)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun readUriBytesBounded(context: Context, uri: Uri, maxBytes: Long): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Tidak dapat membuka file URI: $uri")
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = stream.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException(
                        "Ukuran file melebihi batas aman (${maxBytes / (1024 * 1024)} MB)."
                    )
                }
                out.write(buf, 0, read)
            }
            out.toByteArray()
        }
    }
}
