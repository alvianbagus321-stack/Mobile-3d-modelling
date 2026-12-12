package com.example.mcp

import android.content.Context
import android.util.Base64
import com.example.importer.ImportOptions
import com.example.importer.NamedAssetBytes
import com.example.importer.UniversalModelImporter
import com.example.importer.UpAxisOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL

data class ParsedImportModelArgs(
    val sourceType: String,
    val source: String,
    val filename: String?,
    val options: ImportOptions
)

/**
 * Security-hardened loader for MCP `import_model` tool:
 * - Confines `local_path` strictly to app-owned files/cache/exports directories (anti path traversal)
 * - Blocks non-HTTP(S) schemes, loopback/private/link-local/metadata IPs, and unsafe redirects (anti-SSRF)
 * - Enforces download/decode byte caps and timeouts to prevent OOM
 */
object McpModelImportHelper {
    private const val MAX_IMPORT_BYTES = 50L * 1024L * 1024L // 50 MB
    private const val MAX_REDIRECTS = 3
    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 20_000

    fun parseArgs(args: JsonObject): ParsedImportModelArgs {
        val sourceType = (args["source_type"] as? JsonPrimitive)?.content?.trim()?.lowercase()
            ?: throw IllegalArgumentException("'source_type' is required ('local_path', 'url', or 'base64')")
        require(sourceType in setOf("local_path", "url", "base64")) {
            "Unsupported source_type '$sourceType' (expected 'local_path', 'url', or 'base64')"
        }
        val source = (args["source"] as? JsonPrimitive)?.content?.trim()
            ?: throw IllegalArgumentException("'source' is required for import_model")
        require(source.isNotBlank()) { "'source' must not be blank" }

        val filename = (args["filename"] as? JsonPrimitive)?.content?.trim()?.takeIf { it.isNotBlank() }
        val autoScale = (args["auto_scale"] as? JsonPrimitive)?.booleanOrNull ?: true
        val groundToFloor = (args["ground_to_floor"] as? JsonPrimitive)?.booleanOrNull ?: true
        val upAxis = UpAxisOption.fromWire((args["up_axis"] as? JsonPrimitive)?.content)
        val mergeIntoSingle = (args["merge_into_single"] as? JsonPrimitive)?.booleanOrNull ?: false
        val namePrefix = (args["name_prefix"] as? JsonPrimitive)?.content?.trim() ?: ""

        val posOffset = parsePositionArray(args["position"])
        val options = ImportOptions(
            autoScale = autoScale,
            groundToFloor = groundToFloor,
            upAxis = upAxis,
            mergeIntoSingleObject = mergeIntoSingle,
            autoFocusCamera = true,
            positionOffset = posOffset,
            namePrefix = namePrefix
        )
        return ParsedImportModelArgs(sourceType, source, filename, options)
    }

    suspend fun loadAndParseModel(
        appContext: Context,
        parsed: ParsedImportModelArgs
    ): com.example.importer.ImportedScenePackage {
        val cacheBase = File(appContext.cacheDir, "model_importer_tmp")
        return when (parsed.sourceType) {
            "local_path" -> {
                val allowedRoots = buildAllowedLocalRoots(appContext)
                val targetFile = resolveLocalPathSafely(parsed.source, allowedRoots)
                UniversalModelImporter.importFromLocalFile(
                    file = targetFile,
                    options = parsed.options,
                    cacheBaseDir = cacheBase
                )
            }
            "url" -> {
                val (inferredName, bytes) = withContext(Dispatchers.IO) {
                    downloadUrlSafely(parsed.source)
                }
                val finalName = parsed.filename ?: inferredName
                UniversalModelImporter.importFromNamedBytes(
                    files = listOf(NamedAssetBytes(finalName, bytes)),
                    options = parsed.options,
                    cacheBaseDir = cacheBase
                )
            }
            "base64" -> {
                val bytes = withContext(Dispatchers.IO) {
                    decodeBase64Safely(parsed.source)
                }
                val finalName = parsed.filename ?: "mcp_imported_model.glb"
                UniversalModelImporter.importFromNamedBytes(
                    files = listOf(NamedAssetBytes(finalName, bytes)),
                    options = parsed.options,
                    cacheBaseDir = cacheBase
                )
            }
            else -> throw IllegalArgumentException("Unsupported source_type: ${parsed.sourceType}")
        }
    }

    fun buildAllowedLocalRoots(context: Context): List<File> = buildList {
        add(File(context.filesDir, "mcp_exports"))
        add(context.filesDir)
        add(context.cacheDir)
        context.getExternalFilesDir(null)?.let { add(it) }
    }.map { it.canonicalFile }

    fun resolveLocalPathSafely(rawPath: String, allowedRoots: List<File>): File {
        require(!rawPath.contains('\u0000')) { "Invalid null byte in local_path" }
        val candidates = if (rawPath.startsWith("/")) {
            listOf(File(rawPath))
        } else {
            allowedRoots.map { root -> File(root, rawPath) }
        }

        for (candidate in candidates) {
            val canonical = candidate.canonicalFile
            val insideAllowed = allowedRoots.any { root ->
                val prefix = root.path.trimEnd(File.separatorChar) + File.separatorChar
                canonical.path == root.path || canonical.path.startsWith(prefix)
            }
            if (!insideAllowed) {
                if (rawPath.startsWith("/")) {
                    throw SecurityException("Access denied: local_path must reside inside MeshForge app storage.")
                }
                continue
            }
            if (canonical.exists() && canonical.isFile) {
                if (canonical.length() > MAX_IMPORT_BYTES) {
                    throw IllegalArgumentException("Local model file exceeds ${MAX_IMPORT_BYTES / (1024 * 1024)} MB limit.")
                }
                return canonical
            }
        }

        // Check if relative path attempted traversal outside every allowed root
        if (rawPath.contains("..")) {
            throw SecurityException("Access denied: path traversal ('..') outside app storage is blocked.")
        }
        throw IllegalArgumentException("Local file not found in app storage: $rawPath")
    }

    fun validateRemoteUrlForSsrf(rawUrl: String): URI {
        val uri = try {
            URI(rawUrl.trim())
        } catch (e: Exception) {
            throw IllegalArgumentException("Invalid URL syntax: ${e.message}")
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            throw SecurityException("Blocked URL scheme '$scheme': only http:// and https:// are permitted.")
        }
        val host = uri.host?.trim()?.lowercase()
        if (host.isNullOrBlank()) {
            throw IllegalArgumentException("URL is missing a valid host.")
        }
        if (host == "localhost" || host == "0.0.0.0" || host.endsWith(".local") || host.endsWith(".internal")) {
            throw SecurityException("Blocked private/local host '$host'.")
        }

        val addresses = try {
            InetAddress.getAllByName(host)
        } catch (e: Exception) {
            throw IllegalArgumentException("Cannot resolve host '$host': ${e.message}")
        }
        if (addresses.isEmpty()) {
            throw IllegalArgumentException("Host '$host' resolved to no IP addresses.")
        }
        for (addr in addresses) {
            if (isForbiddenAddress(addr)) {
                throw SecurityException("Blocked non-public IP address for host '$host'.")
            }
        }
        return uri
    }

    internal fun isForbiddenAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress ||
            addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress ||
            addr.isMulticastAddress
        ) {
            return true
        }
        val bytes = addr.address
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // 100.64.0.0/10 (Carrier-Grade NAT) & 0.0.0.0/8 & 169.254.0.0/16 & 192.0.0.0/24
            if (b0 == 0 || (b0 == 100 && b1 in 64..127) || (b0 == 169 && b1 == 254)) return true
        } else if (bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            // IPv6 Unique Local fc00::/7 (fc00..fdff)
            if ((b0 and 0xFE) == 0xFC) return true
        }
        return false
    }

    private fun downloadUrlSafely(rawUrl: String): Pair<String, ByteArray> {
        var currentUri = validateRemoteUrlForSsrf(rawUrl)
        var redirects = 0

        while (true) {
            val conn = (URL(currentUri.toString()).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("User-Agent", "MeshForge3D-Importer/1.0")
            }
            try {
                val status = conn.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IllegalArgumentException("HTTP $status redirect missing Location header")
                    if (++redirects > MAX_REDIRECTS) {
                        throw IllegalArgumentException("Too many HTTP redirects (> $MAX_REDIRECTS)")
                    }
                    val resolved = currentUri.resolve(loc).toString()
                    currentUri = validateRemoteUrlForSsrf(resolved)
                    continue
                }
                if (status !in 200..299) {
                    throw IllegalArgumentException("HTTP download failed with status $status")
                }
                val contentLength = conn.contentLengthLong
                if (contentLength > MAX_IMPORT_BYTES) {
                    throw IllegalArgumentException("Remote file exceeds ${MAX_IMPORT_BYTES / (1024 * 1024)} MB limit")
                }

                val out = ByteArrayOutputStream()
                conn.inputStream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > MAX_IMPORT_BYTES) {
                            throw IllegalArgumentException("Remote file exceeded ${MAX_IMPORT_BYTES / (1024 * 1024)} MB limit")
                        }
                        out.write(buf, 0, n)
                    }
                }
                val fileName = currentUri.path
                    ?.substringAfterLast('/')
                    ?.substringBefore('?')
                    ?.takeIf { it.isNotBlank() }
                    ?: "remote_model.glb"
                return fileName to out.toByteArray()
            } finally {
                conn.disconnect()
            }
        }
    }

    fun decodeBase64Safely(raw: String): ByteArray {
        val stripped = if (raw.startsWith("data:", ignoreCase = true)) {
            raw.substringAfter(',', "")
        } else {
            raw
        }.trim()
        require(stripped.isNotEmpty()) { "Base64 payload is empty" }
        // Rough upper bound check before allocating decoded byte array
        val estimatedBytes = (stripped.length.toLong() * 3L) / 4L
        require(estimatedBytes <= MAX_IMPORT_BYTES) {
            "Base64 payload exceeds ${MAX_IMPORT_BYTES / (1024 * 1024)} MB limit"
        }
        return try {
            Base64.decode(stripped, Base64.DEFAULT)
        } catch (_: Throwable) {
            java.util.Base64.getDecoder().decode(stripped.replace("\\s+".toRegex(), ""))
        }
    }

    private fun parsePositionArray(el: kotlinx.serialization.json.JsonElement?): FloatArray {
        if (el == null) return floatArrayOf(0f, 0f, 0f)
        return when (el) {
            is JsonArray -> floatArrayOf(
                (el.getOrNull(0) as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f,
                (el.getOrNull(1) as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f,
                (el.getOrNull(2) as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f
            )
            is JsonObject -> floatArrayOf(
                (el["x"] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f,
                (el["y"] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f,
                (el["z"] as? JsonPrimitive)?.doubleOrNull?.toFloat() ?: 0f
            )
            else -> floatArrayOf(0f, 0f, 0f)
        }
    }
}
