package com.example.mods

import java.io.File
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.ZipInputStream

data class ModArchiveImportResult(
    val manifest: ModManifest,
    val installedDir: File
)

/**
 * Security-hardened archive validator and extractor for `.pblendmod` / `.zip` mod packages.
 * Enforces:
 * - Anti Zip-Slip canonical path confinement (`target.canonicalPath.startsWith(base.canonicalPath + File.separator)`)
 * - Anti Zip-Bomb limits (max 200 entries, max 15 MB total uncompressed size)
 * - Disallows native executable binaries (`.dex`, `.jar`, `.so`, `.apk`)
 * - Validates `manifest.json` and verifies `entry` JS file exists before committing to target directory
 */
object ModZipValidator {
    const val MAX_ENTRIES = 200
    const val MAX_TOTAL_BYTES = 15L * 1024L * 1024L // 15 MB
    const val MAX_SINGLE_FILE_BYTES = 5L * 1024L * 1024L // 5 MB

    private val BLOCKED_EXTENSIONS = setOf(
        ".dex", ".jar", ".so", ".apk", ".class", ".exe", ".dll", ".sh", ".bat"
    )

    fun extractAndValidate(
        zipInputStream: InputStream,
        stagingParentDir: File,
        modsRootDir: File,
        reservedBuiltinIds: Set<String> = emptySet()
    ): Result<ModArchiveImportResult> = runCatching {
        if (!stagingParentDir.exists()) stagingParentDir.mkdirs()
        if (!modsRootDir.exists()) modsRootDir.mkdirs()

        val stagingDir = File(stagingParentDir, "mod_stage_${UUID.randomUUID()}")
        require(stagingDir.mkdirs()) { "Unable to create staging directory for mod extraction" }

        try {
            val canonicalStaging = stagingDir.canonicalFile
            var entryCount = 0
            var totalBytes = 0L
            val buffer = ByteArray(8192)

            ZipInputStream(zipInputStream).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) {
                        "Archive exceeds maximum allowed entry count ($MAX_ENTRIES)"
                    }

                    val rawName = entry.name ?: ""
                    validateZipEntryName(rawName)

                    val outFile = File(canonicalStaging, rawName)
                    val canonicalOut = outFile.canonicalFile
                    require(
                        canonicalOut.path == canonicalStaging.path ||
                            canonicalOut.path.startsWith(canonicalStaging.path + File.separator)
                    ) {
                        "Blocked Zip-Slip path traversal entry: '$rawName'"
                    }

                    if (entry.isDirectory) {
                        if (!canonicalOut.exists()) canonicalOut.mkdirs()
                    } else {
                        val lower = rawName.lowercase()
                        require(BLOCKED_EXTENSIONS.none { lower.endsWith(it) }) {
                            "Archive contains disallowed executable file: '$rawName'"
                        }
                        canonicalOut.parentFile?.let { parent ->
                            if (!parent.exists()) parent.mkdirs()
                        }
                        var singleFileBytes = 0L
                        canonicalOut.outputStream().use { fos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                singleFileBytes += read
                                totalBytes += read
                                require(singleFileBytes <= MAX_SINGLE_FILE_BYTES) {
                                    "File '$rawName' exceeds max single-file size limit"
                                }
                                require(totalBytes <= MAX_TOTAL_BYTES) {
                                    "Archive exceeds max uncompressed size limit (15 MB)"
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }

            require(entryCount > 0) { "Archive is empty or not a valid ZIP/.pblendmod file" }

            // Support both flat archive (manifest.json at root) and single-folder wrapper (<folder>/manifest.json)
            val contentRoot = resolveModRootDir(canonicalStaging)
                ?: error("Archive does not contain a valid manifest.json")

            val manifestFile = File(contentRoot, "manifest.json")
            val manifestText = manifestFile.readText(StandardCharsets.UTF_8)
            val manifest = ModManifestParser.parse(manifestText).getOrThrow()

            require(manifest.id !in reservedBuiltinIds) {
                "Mod id '${manifest.id}' conflicts with a built-in mod. Choose a unique id."
            }

            val entryFile = File(contentRoot, manifest.entry).canonicalFile
            val canonicalContentRoot = contentRoot.canonicalFile
            require(entryFile.path.startsWith(canonicalContentRoot.path + File.separator)) {
                "Manifest entry escapes mod directory: '${manifest.entry}'"
            }
            require(entryFile.exists() && entryFile.isFile) {
                "Manifest entry file '${manifest.entry}' is missing from archive"
            }

            val canonicalModsRoot = modsRootDir.canonicalFile
            val finalDir = File(canonicalModsRoot, manifest.id).canonicalFile
            require(finalDir.path.startsWith(canonicalModsRoot.path + File.separator)) {
                "Invalid target mod directory for id '${manifest.id}'"
            }

            if (finalDir.exists()) {
                finalDir.deleteRecursively()
            }
            copyDirectoryConfined(canonicalContentRoot, finalDir)

            ModArchiveImportResult(manifest = manifest, installedDir = finalDir)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    internal fun validateZipEntryName(rawName: String) {
        require(rawName.isNotBlank()) { "Zip entry name is empty" }
        require(!rawName.startsWith("/") && !rawName.startsWith("\\")) {
            "Blocked absolute path in zip entry: '$rawName'"
        }
        require(!rawName.contains("\\")) {
            "Blocked Windows backslash path in zip entry: '$rawName'"
        }
        val segments = rawName.split('/')
        require(segments.none { it == ".." }) {
            "Blocked Zip-Slip '..' traversal segment in entry: '$rawName'"
        }
    }

    private fun resolveModRootDir(stagingDir: File): File? {
        val direct = File(stagingDir, "manifest.json")
        if (direct.exists() && direct.isFile) return stagingDir

        val children = stagingDir.listFiles()?.filter { it.isDirectory && it.name != "__MACOSX" }.orEmpty()
        if (children.size == 1) {
            val nested = File(children.first(), "manifest.json")
            if (nested.exists() && nested.isFile) return children.first()
        }
        return null
    }

    private fun copyDirectoryConfined(sourceRoot: File, destRoot: File) {
        if (!destRoot.exists()) destRoot.mkdirs()
        val canonicalSrc = sourceRoot.canonicalFile
        val canonicalDest = destRoot.canonicalFile
        canonicalSrc.walkTopDown().forEach { srcFile ->
            val relPath = srcFile.relativeTo(canonicalSrc).path
            if (relPath.isEmpty()) return@forEach
            val destFile = File(canonicalDest, relPath).canonicalFile
            require(destFile.path.startsWith(canonicalDest.path + File.separator)) {
                "Blocked path escape during mod install"
            }
            if (srcFile.isDirectory) {
                if (!destFile.exists()) destFile.mkdirs()
            } else {
                destFile.parentFile?.mkdirs()
                srcFile.copyTo(destFile, overwrite = true)
            }
        }
    }
}
