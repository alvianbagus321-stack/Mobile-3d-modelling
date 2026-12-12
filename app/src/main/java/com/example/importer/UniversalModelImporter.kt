package com.example.importer

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Central offline Native Kotlin 3D Model Importer Pipeline.
 * Always executes parsing, decompression, texture optimization, and sanitization on Dispatchers.IO,
 * cleans up temporary ZIP directories in `finally`, and produces an ImportReport alongside the scene package.
 */
object UniversalModelImporter {

    suspend fun importFromUris(
        context: Context,
        uris: List<Uri>,
        options: ImportOptions = ImportOptions(),
        onProgress: ImportProgressCallback? = null
    ): ImportedScenePackage = withContext(Dispatchers.IO) {
        val issues = ArrayList<ImportIssue>()
        var bundle: VirtualAssetBundle? = null
        try {
            onProgress?.invoke(0.05f, "Membaca file & mendeteksi format...")
            bundle = ImportSourceResolver.resolveFromUris(context, uris, issues)
            runPipeline(bundle, options, issues, onProgress)
        } finally {
            bundle?.cleanup()
        }
    }

    suspend fun importFromNamedBytes(
        files: List<NamedAssetBytes>,
        options: ImportOptions = ImportOptions(),
        cacheBaseDir: File? = null,
        onProgress: ImportProgressCallback? = null
    ): ImportedScenePackage = withContext(Dispatchers.IO) {
        val issues = ArrayList<ImportIssue>()
        var bundle: VirtualAssetBundle? = null
        try {
            onProgress?.invoke(0.05f, "Mendeteksi header biner file...")
            bundle = ImportSourceResolver.resolveFromNamedBytes(files, cacheBaseDir, issues)
            runPipeline(bundle, options, issues, onProgress)
        } finally {
            bundle?.cleanup()
        }
    }

    suspend fun importFromLocalFile(
        file: File,
        options: ImportOptions = ImportOptions(),
        cacheBaseDir: File? = null,
        onProgress: ImportProgressCallback? = null
    ): ImportedScenePackage = withContext(Dispatchers.IO) {
        require(file.exists() && file.isFile) { "File tidak ditemukan: ${file.name}" }
        val bytes = file.readBytes()
        val namedFiles = mutableListOf(NamedAssetBytes(file.name, bytes))

        // If OBJ or glTF on disk, opportunistically include sibling sidecar files (.mtl, .bin, images) in same directory
        val parentDir = file.parentFile
        val fmt = ImportSourceResolver.detectFormat(bytes, file.name)
        if (parentDir != null && parentDir.isDirectory && (fmt == ModelFormat.OBJ || fmt == ModelFormat.GLTF)) {
            val allowedSidecarExts = setOf("mtl", "bin", "png", "jpg", "jpeg", "webp", "bmp")
            parentDir.listFiles()?.take(64)?.forEach { sibling ->
                if (sibling.isFile && sibling != file &&
                    sibling.extension.lowercase() in allowedSidecarExts &&
                    sibling.length() <= 32L * 1024L * 1024L
                ) {
                    runCatching {
                        namedFiles.add(NamedAssetBytes(sibling.name, sibling.readBytes()))
                    }
                }
            }
        }
        importFromNamedBytes(namedFiles, options, cacheBaseDir, onProgress)
    }

    private fun runPipeline(
        bundle: VirtualAssetBundle,
        options: ImportOptions,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback?
    ): ImportedScenePackage {
        val format = bundle.primaryFormat
        val sourceName = bundle.primaryEntryPath.substringAfterLast('/').ifBlank { "ImportedModel" }

        val rawNodes: List<ImportedNode>
        var textures: Map<String, ImportedTexture> = emptyMap()
        var animations: List<ImportedAnimationTrack> = emptyList()
        var sourceIsZUp = false

        when (format) {
            ModelFormat.GLB, ModelFormat.GLTF -> {
                val res = GltfModelParser.parse(bundle, options, issues, onProgress)
                rawNodes = res.nodes
                textures = res.textures
                animations = res.animations
            }
            ModelFormat.OBJ -> {
                val res = ObjModelParser.parse(bundle, options, issues, onProgress)
                rawNodes = res.nodes
                textures = res.textures
            }
            ModelFormat.STL_BINARY, ModelFormat.STL_ASCII -> {
                rawNodes = StlModelParser.parse(bundle, issues, onProgress)
            }
            ModelFormat.FBX_BINARY, ModelFormat.FBX_ASCII -> {
                val res = FbxModelParser.parse(bundle, issues, onProgress)
                rawNodes = res.nodes
                sourceIsZUp = res.sourceIsZUp
            }
            ModelFormat.PLY -> {
                rawNodes = PlyModelParser.parse(bundle, issues, onProgress)
            }
            ModelFormat.DAE -> {
                val res = DaeModelParser.parse(bundle, issues, onProgress)
                rawNodes = res.nodes
                sourceIsZUp = res.sourceIsZUp
            }
            else -> {
                throw IllegalArgumentException("Format model belum didukung: ${format.label}")
            }
        }

        val sanitized = MeshSanitizer.sanitizeAndNormalize(
            rawNodes = rawNodes,
            sourceIsZUp = sourceIsZUp,
            options = options,
            issues = issues,
            onProgress = onProgress
        )

        if (sanitized.nodes.none { it.mesh != null }) {
            throw IllegalArgumentException(
                "Tidak ada geometri 3D valid yang berhasil diekstrak dari '$sourceName'. Periksa laporan peringatan impor."
            )
        }

        // Filter animations to only target nodes that survived sanitization
        val survivingIds = sanitized.nodes.map { it.nodeId }.toHashSet()
        val validAnims = animations.filter { it.targetNodeId in survivingIds }

        val meshNodes = sanitized.nodes.mapNotNull { it.mesh }
        val totalVertices = meshNodes.sumOf { it.vertexCount }
        val totalTriangles = meshNodes.sumOf { it.triangleCount }
        val totalFaces = meshNodes.sumOf { it.faceCount }
        val distinctMaterialCount = meshNodes.map { it.material.name }.toSet().size

        val report = ImportReport(
            sourceName = sourceName,
            detectedFormat = format,
            objectCount = meshNodes.size,
            totalVertices = totalVertices,
            totalTriangles = totalTriangles,
            totalFaces = totalFaces,
            materialCount = distinctMaterialCount,
            textureCount = textures.size,
            animationTrackCount = validAnims.size,
            boundingBox = sanitized.boundingBox,
            appliedScaleFactor = sanitized.appliedScaleFactor,
            convertedZUpToYUp = sanitized.convertedZUpToYUp,
            groundedToFloor = sanitized.groundedToFloor,
            highPolyReadOnlyCount = sanitized.highPolyReadOnlyCount,
            issues = issues.toList()
        )

        onProgress?.invoke(1.0f, "Selesai mengimpor ${meshNodes.size} objek.")

        return ImportedScenePackage(
            nodes = sanitized.nodes,
            textures = textures,
            animations = validAnims,
            report = report,
            autoFocusCamera = options.autoFocusCamera
        )
    }
}
