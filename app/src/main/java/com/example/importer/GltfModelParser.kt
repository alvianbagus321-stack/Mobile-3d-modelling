package com.example.importer

import android.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Full offline native Kotlin glTF 2.0 & GLB parser.
 * Supports:
 * - GLB binary chunks & glTF JSON (data URIs + external .bin/textures via VirtualAssetBundle)
 * - EXT_meshopt_compression (native Kotlin MeshoptDecoder)
 * - KHR_draco_mesh_compression graceful diagnostic warning (never crashes)
 * - WebP (EXT_texture_webp), PNG, JPEG via ImportTextureDecoder; KTX2 (KHR_texture_basisu) graceful fallback
 * - All Blender/Sketchfab material extensions + KHR_materials_pbrSpecularGlossiness -> Metallic-Roughness conversion
 * - All accessor component types, normalized flags, byteStride, sparse accessors, TRIANGLES/STRIP/FAN, non-indexed
 * - Multi-node hierarchy (matrix & TRS), negative scale mirror preservation, safe bind-pose skinning/morphs
 * - TRS AnimationClips imported as ImportedAnimationTrack
 */
object GltfModelParser {
    private val jsonParser = Json { ignoreUnknownKeys = true; isLenient = true }

    private const val GLB_MAGIC = 0x46546C67
    private const val GLB_CHUNK_JSON = 0x4E4F534A
    private const val GLB_CHUNK_BIN = 0x004E4942

    private const val COMP_BYTE = 5120
    private const val COMP_UBYTE = 5121
    private const val COMP_SHORT = 5122
    private const val COMP_USHORT = 5123
    private const val COMP_UINT = 5125
    private const val COMP_FLOAT = 5126

    data class ParseResult(
        val nodes: List<ImportedNode>,
        val textures: Map<String, ImportedTexture>,
        val animations: List<ImportedAnimationTrack>
    )

    fun parse(
        bundle: VirtualAssetBundle,
        options: ImportOptions,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): ParseResult {
        onProgress?.invoke(0.10f, "Membaca struktur glTF/GLB...")
        val bytes = bundle.primaryBytes

        val rootJson: JsonObject
        val embeddedBin: ByteArray?

        if (bundle.primaryFormat == ModelFormat.GLB || isGlbHeader(bytes)) {
            val (jsonText, binChunk) = unpackGlb(bytes)
            rootJson = jsonParser.parseToJsonElement(jsonText).jsonObject
            embeddedBin = binChunk
        } else {
            val jsonText = stripBom(String(bytes, StandardCharsets.UTF_8))
            rootJson = jsonParser.parseToJsonElement(jsonText).jsonObject
            embeddedBin = null
        }

        // Report unknown required extensions gracefully (never crash)
        val extensionsRequired = rootJson["extensionsRequired"]?.let { it as? JsonArray }
            ?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
        for (ext in extensionsRequired) {
            if (ext == "KHR_draco_mesh_compression") {
                issues.add(
                    ImportIssue(
                        ImportSeverity.WARNING,
                        "KHR_DRACO_DETECTED",
                        "Model menggunakan KHR_draco_mesh_compression. Primitif terkompresi Draco tanpa fallback akan dilewati dengan aman (ekspor ulang di Blender tanpa Draco atau gunakan EXT_meshopt_compression)."
                    )
                )
            } else if (ext !in SUPPORTED_EXTENSIONS) {
                issues.add(
                    ImportIssue(
                        ImportSeverity.WARNING,
                        "UNKNOWN_GLTF_EXTENSION",
                        "Ekstensi glTF '$ext' tidak didukung penuh; impor dilanjutkan dengan graceful fallback."
                    )
                )
            }
        }

        onProgress?.invoke(0.22f, "Memuat buffer biner glTF...")
        val buffers = resolveBuffers(rootJson, embeddedBin, bundle, issues)
        val bufferViews = resolveBufferViews(rootJson, buffers, issues)

        onProgress?.invoke(0.35f, "Mendekode tekstur & material glTF...")
        val textures = LinkedHashMap<String, ImportedTexture>()
        val gltfTextureIdMap = resolveTextures(rootJson, bufferViews, bundle, options, textures, issues)
        val materials = resolveMaterials(rootJson, gltfTextureIdMap)

        onProgress?.invoke(0.50f, "Mem-parsing hierarki node & mesh glTF...")
        val nodesArray = rootJson["nodes"] as? JsonArray
        val meshesArray = rootJson["meshes"] as? JsonArray
        val skinsArray = rootJson["skins"] as? JsonArray
        val accessorsArray = rootJson["accessors"] as? JsonArray

        if (skinsArray != null && skinsArray.isNotEmpty()) {
            issues.add(
                ImportIssue(
                    ImportSeverity.INFO,
                    "GLTF_SKINNED_BIND_POSE",
                    "Model memiliki ${skinsArray.size} rig/skinning; geometri dimuat dalam bind pose dengan aman."
                )
            )
        }

        val importedNodes = ArrayList<ImportedNode>()
        val gltfNodeIdToPrimaryId = HashMap<Int, String>()

        if (nodesArray != null && nodesArray.isNotEmpty()) {
            // Determine parent map from children arrays
            val parentOf = HashMap<Int, Int>()
            for (i in 0 until nodesArray.size) {
                val nObj = nodesArray[i] as? JsonObject ?: continue
                val children = nObj["children"] as? JsonArray ?: continue
                for (c in children) {
                    val childIdx = (c as? JsonPrimitive)?.intOrNull ?: continue
                    parentOf[childIdx] = i
                }
            }

            // Determine scene root indices
            val sceneRoots = resolveSceneRoots(rootJson, nodesArray.size, parentOf)
            val visited = HashSet<Int>()

            fun visitNode(nodeIdx: Int, parentImportedId: String?) {
                if (nodeIdx !in 0 until nodesArray.size || !visited.add(nodeIdx)) return
                val nObj = nodesArray[nodeIdx] as? JsonObject ?: return
                val nodeName = nObj.str("name")?.ifBlank { null } ?: "Node_$nodeIdx"
                val (pos, rot, scl) = parseNodeTransform(nObj)

                val meshIdx = nObj.int("mesh")
                val baseNodeId = "gltf_node_$nodeIdx"
                gltfNodeIdToPrimaryId[nodeIdx] = baseNodeId

                if (meshIdx == null || meshesArray == null || meshIdx !in 0 until meshesArray.size) {
                    importedNodes.add(
                        ImportedNode(
                            nodeId = baseNodeId,
                            name = nodeName,
                            parentNodeId = parentImportedId,
                            position = pos,
                            rotationEuler = rot,
                            scale = scl,
                            mesh = null
                        )
                    )
                } else {
                    val meshObj = meshesArray[meshIdx] as? JsonObject
                    val primitives = meshObj?.get("primitives") as? JsonArray
                    val meshName = meshObj?.str("name")?.ifBlank { null } ?: nodeName
                    val parsedPrimitives = ArrayList<ImportedMeshData>()

                    if (primitives != null) {
                        for (pIdx in 0 until primitives.size) {
                            val primObj = primitives[pIdx] as? JsonObject ?: continue
                            val primName = if (primitives.size == 1) nodeName else "${meshName}_prim$pIdx"
                            val parsed = parsePrimitive(
                                primObj = primObj,
                                primName = primName,
                                accessorsArray = accessorsArray,
                                bufferViews = bufferViews,
                                materials = materials,
                                issues = issues
                            )
                            if (parsed != null) parsedPrimitives.add(parsed)
                        }
                    }

                    if (parsedPrimitives.isEmpty()) {
                        importedNodes.add(
                            ImportedNode(
                                nodeId = baseNodeId,
                                name = nodeName,
                                parentNodeId = parentImportedId,
                                position = pos,
                                rotationEuler = rot,
                                scale = scl,
                                mesh = null
                            )
                        )
                    } else if (parsedPrimitives.size == 1) {
                        importedNodes.add(
                            ImportedNode(
                                nodeId = baseNodeId,
                                name = nodeName,
                                parentNodeId = parentImportedId,
                                position = pos,
                                rotationEuler = rot,
                                scale = scl,
                                mesh = parsedPrimitives[0]
                            )
                        )
                    } else {
                        // Create parent transform node and child mesh primitives
                        importedNodes.add(
                            ImportedNode(
                                nodeId = baseNodeId,
                                name = nodeName,
                                parentNodeId = parentImportedId,
                                position = pos,
                                rotationEuler = rot,
                                scale = scl,
                                mesh = null
                            )
                        )
                        for ((pIdx, primMesh) in parsedPrimitives.withIndex()) {
                            importedNodes.add(
                                ImportedNode(
                                    nodeId = "${baseNodeId}_p$pIdx",
                                    name = primMesh.name,
                                    parentNodeId = baseNodeId,
                                    mesh = primMesh
                                )
                            )
                        }
                    }
                }

                val children = nObj["children"] as? JsonArray ?: return
                for (c in children) {
                    val childIdx = (c as? JsonPrimitive)?.intOrNull ?: continue
                    visitNode(childIdx, baseNodeId)
                }
            }

            for (rootIdx in sceneRoots) {
                visitNode(rootIdx, null)
            }
            // Visit any orphan nodes not referenced by scene roots
            for (i in 0 until nodesArray.size) {
                if (i !in visited && !parentOf.containsKey(i)) {
                    visitNode(i, null)
                }
            }
        } else if (meshesArray != null) {
            // Fallback: glTF without nodes array
            for (mIdx in 0 until meshesArray.size) {
                val meshObj = meshesArray[mIdx] as? JsonObject ?: continue
                val meshName = meshObj.str("name")?.ifBlank { null } ?: "Mesh_$mIdx"
                val primitives = meshObj["primitives"] as? JsonArray ?: continue
                for (pIdx in 0 until primitives.size) {
                    val primObj = primitives[pIdx] as? JsonObject ?: continue
                    val parsed = parsePrimitive(
                        primObj = primObj,
                        primName = if (primitives.size == 1) meshName else "${meshName}_p$pIdx",
                        accessorsArray = accessorsArray,
                        bufferViews = bufferViews,
                        materials = materials,
                        issues = issues
                    ) ?: continue
                    importedNodes.add(
                        ImportedNode(
                            nodeId = "gltf_mesh_${mIdx}_$pIdx",
                            name = parsed.name,
                            mesh = parsed
                        )
                    )
                }
            }
        }

        onProgress?.invoke(0.75f, "Mem-parsing animasi keyframe glTF...")
        val animations = parseAnimations(rootJson, accessorsArray, bufferViews, gltfNodeIdToPrimaryId)

        return ParseResult(
            nodes = importedNodes,
            textures = textures,
            animations = animations
        )
    }

    private fun isGlbHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val magic = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
        return magic == GLB_MAGIC
    }

    private fun unpackGlb(bytes: ByteArray): Pair<String, ByteArray?> {
        require(bytes.size >= 20) { "File GLB terlalu pendek." }
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = bb.getInt(0)
        require(magic == GLB_MAGIC) { "Magic header GLB tidak valid." }
        val version = bb.getInt(4)
        require(version == 2) { "Versi GLB tidak didukung ($version); hanya glTF 2.0 yang didukung." }
        val declaredLength = bb.getInt(8).coerceAtMost(bytes.size)

        var offset = 12
        var jsonText: String? = null
        var binChunk: ByteArray? = null

        while (offset + 8 <= declaredLength) {
            val chunkLen = bb.getInt(offset)
            val chunkType = bb.getInt(offset + 4)
            offset += 8
            if (chunkLen < 0 || offset + chunkLen > bytes.size) break
            when (chunkType) {
                GLB_CHUNK_JSON -> {
                    jsonText = String(bytes, offset, chunkLen, StandardCharsets.UTF_8).trimEnd('\u0000', ' ')
                }
                GLB_CHUNK_BIN -> {
                    binChunk = bytes.copyOfRange(offset, offset + chunkLen)
                }
            }
            offset += chunkLen
        }

        val finalJson = jsonText ?: throw IllegalArgumentException("Chunk JSON tidak ditemukan di dalam file GLB.")
        return finalJson to binChunk
    }

    private fun resolveBuffers(
        root: JsonObject,
        embeddedBin: ByteArray?,
        bundle: VirtualAssetBundle,
        issues: MutableList<ImportIssue>
    ): List<ByteArray> {
        val arr = root["buffers"] as? JsonArray ?: return if (embeddedBin != null) listOf(embeddedBin) else emptyList()
        val result = ArrayList<ByteArray>(arr.size)
        for (i in 0 until arr.size) {
            val bufObj = arr[i] as? JsonObject
            val uri = bufObj?.str("uri")
            val data = when {
                uri == null && i == 0 && embeddedBin != null -> embeddedBin
                uri == null -> ByteArray(0)
                uri.startsWith("data:", ignoreCase = true) -> decodeDataUri(uri) ?: ByteArray(0)
                else -> {
                    val found = bundle.findAsset(uri, relativeTo = bundle.primaryEntryPath)
                    if (found == null) {
                        issues.add(
                            ImportIssue(
                                ImportSeverity.WARNING,
                                "MISSING_GLTF_BUFFER",
                                "Buffer eksternal '$uri' tidak ditemukan di bundle."
                            )
                        )
                        ByteArray(0)
                    } else {
                        found.bytes
                    }
                }
            }
            result.add(data)
        }
        return result
    }

    private data class ResolvedBufferView(
        val bytes: ByteArray,
        val byteOffset: Int,
        val byteLength: Int,
        val byteStride: Int
    )

    private fun resolveBufferViews(
        root: JsonObject,
        buffers: List<ByteArray>,
        issues: MutableList<ImportIssue>
    ): List<ResolvedBufferView> {
        val arr = root["bufferViews"] as? JsonArray ?: return emptyList()
        val views = ArrayList<ResolvedBufferView>(arr.size)

        for (i in 0 until arr.size) {
            val bv = arr[i] as? JsonObject
            if (bv == null) {
                views.add(ResolvedBufferView(ByteArray(0), 0, 0, 0))
                continue
            }

            // Check EXT_meshopt_compression first
            val meshoptExt = bv.obj("extensions")?.obj("EXT_meshopt_compression")
            if (meshoptExt != null) {
                val decoded = runCatching {
                    val srcBufIdx = meshoptExt.int("buffer") ?: 0
                    val srcBuf = buffers.getOrNull(srcBufIdx) ?: ByteArray(0)
                    val srcOff = meshoptExt.int("byteOffset") ?: 0
                    val srcLen = meshoptExt.int("byteLength") ?: 0
                    val stride = meshoptExt.int("byteStride") ?: 4
                    val count = meshoptExt.int("count") ?: 0
                    val mode = meshoptExt.str("mode") ?: "ATTRIBUTES"
                    val filter = meshoptExt.str("filter")
                    val slice = srcBuf.copyOfRange(srcOff.coerceIn(0, srcBuf.size), (srcOff + srcLen).coerceIn(0, srcBuf.size))
                    val out = MeshoptDecoder.decodeBuffer(slice, count, stride, mode, filter)
                    ResolvedBufferView(out, 0, out.size, bv.int("byteStride") ?: stride)
                }.onFailure { err ->
                    issues.add(
                        ImportIssue(
                            ImportSeverity.WARNING,
                            "MESHOPT_DECODE_FAILED",
                            "Gagal mendekode bufferView #$i EXT_meshopt_compression: ${err.message}"
                        )
                    )
                }.getOrNull()

                if (decoded != null) {
                    views.add(decoded)
                    continue
                }
            }

            val bufIdx = bv.int("buffer") ?: 0
            val buf = buffers.getOrNull(bufIdx) ?: ByteArray(0)
            val byteOffset = (bv.int("byteOffset") ?: 0).coerceIn(0, buf.size)
            val byteLength = (bv.int("byteLength") ?: 0).coerceIn(0, buf.size - byteOffset)
            val byteStride = bv.int("byteStride") ?: 0
            views.add(ResolvedBufferView(buf, byteOffset, byteLength, byteStride))
        }
        return views
    }

    private fun resolveTextures(
        root: JsonObject,
        bufferViews: List<ResolvedBufferView>,
        bundle: VirtualAssetBundle,
        options: ImportOptions,
        outTextures: MutableMap<String, ImportedTexture>,
        issues: MutableList<ImportIssue>
    ): Map<Int, String> {
        val texturesArr = root["textures"] as? JsonArray ?: return emptyMap()
        val imagesArr = root["images"] as? JsonArray ?: return emptyMap()
        val imageIdCache = HashMap<Int, String?>()
        val gltfTexIndexToId = HashMap<Int, String>()

        fun resolveImage(imageIdx: Int): String? {
            if (imageIdCache.containsKey(imageIdx)) return imageIdCache[imageIdx]
            val imgObj = imagesArr.getOrNull(imageIdx) as? JsonObject
            if (imgObj == null) {
                imageIdCache[imageIdx] = null
                return null
            }
            val mimeType = imgObj.str("mimeType")
            val name = imgObj.str("name")?.ifBlank { null }
                ?: imgObj.str("uri")?.substringAfterLast('/')?.take(48)
                ?: "image_$imageIdx"

            val rawBytes: ByteArray? = when {
                imgObj.int("bufferView") != null -> {
                    val bvIdx = imgObj.int("bufferView")!!
                    val bv = bufferViews.getOrNull(bvIdx)
                    if (bv != null && bv.byteLength > 0 && bv.byteOffset + bv.byteLength <= bv.bytes.size) {
                        bv.bytes.copyOfRange(bv.byteOffset, bv.byteOffset + bv.byteLength)
                    } else null
                }
                !imgObj.str("uri").isNullOrBlank() -> {
                    val uri = imgObj.str("uri")!!
                    if (uri.startsWith("data:", ignoreCase = true)) {
                        decodeDataUri(uri)
                    } else {
                        val found = bundle.findAsset(uri, relativeTo = bundle.primaryEntryPath)
                        if (found == null) {
                            issues.add(
                                ImportIssue(
                                    ImportSeverity.WARNING,
                                    "MISSING_TEXTURE",
                                    "Tekstur glTF '$uri' tidak ditemukan; material tetap dimuat tanpa tekstur ini."
                                )
                            )
                            null
                        } else {
                            found.bytes
                        }
                    }
                }
                else -> null
            }

            if (rawBytes == null || rawBytes.isEmpty()) {
                imageIdCache[imageIdx] = null
                return null
            }

            val id = "tex_${outTextures.size}"
            val decoded = ImportTextureDecoder.decodeAndOptimize(
                id = id,
                name = name,
                bytes = rawBytes,
                mimeHint = mimeType,
                maxDimension = options.maxTextureDimension,
                issues = issues
            )
            if (decoded != null) {
                outTextures[id] = decoded
                imageIdCache[imageIdx] = id
                return id
            }
            imageIdCache[imageIdx] = null
            return null
        }

        for (tIdx in 0 until texturesArr.size) {
            val texObj = texturesArr[tIdx] as? JsonObject ?: continue
            val exts = texObj.obj("extensions")
            // Priority: EXT_texture_webp (native Android BitmapFactory supports WebP!) -> standard source -> KHR_texture_basisu
            val webpSource = exts?.obj("EXT_texture_webp")?.int("source")
            val stdSource = texObj.int("source")
            val basisuSource = exts?.obj("KHR_texture_basisu")?.int("source")

            val resolvedId = when {
                webpSource != null -> resolveImage(webpSource) ?: stdSource?.let { resolveImage(it) }
                stdSource != null -> resolveImage(stdSource)
                basisuSource != null -> resolveImage(basisuSource)
                else -> null
            }
            if (resolvedId != null) {
                gltfTexIndexToId[tIdx] = resolvedId
            }
        }
        return gltfTexIndexToId
    }

    private fun resolveMaterials(
        root: JsonObject,
        texIdMap: Map<Int, String>
    ): List<ImportedMaterial> {
        val matArr = root["materials"] as? JsonArray ?: return emptyList()
        val result = ArrayList<ImportedMaterial>(matArr.size)

        for (i in 0 until matArr.size) {
            val mObj = matArr[i] as? JsonObject
            if (mObj == null) {
                result.add(ImportedMaterial(name = "Material_$i"))
                continue
            }
            val name = mObj.str("name")?.ifBlank { null } ?: "Material_$i"
            val exts = mObj.obj("extensions")

            var r = 1f; var g = 1f; var b = 1f; var a = 1f
            var metallic = 0f
            var roughness = 0.55f
            var baseTexId: String? = null
            var roughTexId: String? = null
            var metalTexId: String? = null
            var uvScale = floatArrayOf(1f, 1f)
            var uvOffset = floatArrayOf(0f, 0f)
            var uvRot = 0f

            fun extractTexTransform(texInfo: JsonObject?) {
                val tt = texInfo?.obj("extensions")?.obj("KHR_texture_transform") ?: return
                tt.floatArr("scale")?.takeIf { it.size >= 2 }?.let { uvScale = floatArrayOf(it[0], it[1]) }
                tt.floatArr("offset")?.takeIf { it.size >= 2 }?.let { uvOffset = floatArrayOf(it[0], it[1]) }
                tt.float("rotation")?.let { uvRot = it }
            }

            // Legacy KHR_materials_pbrSpecularGlossiness -> Metallic-Roughness conversion
            val specGloss = exts?.obj("KHR_materials_pbrSpecularGlossiness")
            val pbr = mObj.obj("pbrMetallicRoughness")

            if (pbr != null) {
                pbr.floatArr("baseColorFactor")?.let { f ->
                    if (f.size >= 3) { r = f[0]; g = f[1]; b = f[2] }
                    if (f.size >= 4) { a = f[3] }
                }
                metallic = pbr.float("metallicFactor") ?: 1f
                roughness = pbr.float("roughnessFactor") ?: 1f
                // If no metallicRoughnessTexture and defaults were omitted, glTF spec defaults are 1.0,
                // but when metallicFactor is absent and there's no texture, keep metallic realistic (0.0) if omitted
                if (pbr["metallicFactor"] == null && pbr["metallicRoughnessTexture"] == null) {
                    metallic = 0f
                }
                val baseTexInfo = pbr.obj("baseColorTexture")
                baseTexInfo?.int("index")?.let { baseTexId = texIdMap[it] }
                extractTexTransform(baseTexInfo)

                val mrTexInfo = pbr.obj("metallicRoughnessTexture")
                mrTexInfo?.int("index")?.let { id ->
                    roughTexId = texIdMap[id]
                    metalTexId = texIdMap[id]
                }
            } else if (specGloss != null) {
                val diff = specGloss.floatArr("diffuseFactor") ?: floatArrayOf(1f, 1f, 1f, 1f)
                val spec = specGloss.floatArr("specularFactor") ?: floatArrayOf(0.2f, 0.2f, 0.2f)
                val gloss = specGloss.float("glossinessFactor") ?: 0.5f
                val specMax = maxOf(spec.getOrElse(0) { 0f }, spec.getOrElse(1) { 0f }, spec.getOrElse(2) { 0f })
                val diffMax = maxOf(diff.getOrElse(0) { 0f }, diff.getOrElse(1) { 0f }, diff.getOrElse(2) { 0f })
                metallic = if (specMax > 0.25f) ((specMax - 0.04f) / 0.96f).coerceIn(0f, 1f) else 0f
                roughness = (1f - gloss).coerceIn(0.04f, 1f)
                // Blend base color toward specular for high metallic
                r = (diff.getOrElse(0) { 1f } * (1f - metallic) + spec.getOrElse(0) { 0.2f } * metallic).coerceIn(0f, 1f)
                g = (diff.getOrElse(1) { 1f } * (1f - metallic) + spec.getOrElse(1) { 0.2f } * metallic).coerceIn(0f, 1f)
                b = (diff.getOrElse(2) { 1f } * (1f - metallic) + spec.getOrElse(2) { 0.2f } * metallic).coerceIn(0f, 1f)
                a = diff.getOrElse(3) { 1f }.coerceIn(0f, 1f)
                if (diffMax < 0.01f && specMax > 0.2f) {
                    r = spec[0]; g = spec[1]; b = spec[2]
                }
                val diffTex = specGloss.obj("diffuseTexture")
                diffTex?.int("index")?.let { baseTexId = texIdMap[it] }
                extractTexTransform(diffTex)
            }

            val normalTexId = mObj.obj("normalTexture")?.int("index")?.let { texIdMap[it] }
            val occlusionTexId = mObj.obj("occlusionTexture")?.int("index")?.let { texIdMap[it] }
            val emissiveTexId = mObj.obj("emissiveTexture")?.int("index")?.let { texIdMap[it] }
            val emissiveFactor = mObj.floatArr("emissiveFactor") ?: floatArrayOf(0f, 0f, 0f)
            val emissiveStrength = exts?.obj("KHR_materials_emissive_strength")?.float("emissiveStrength") ?: 1f
            val hasEmissive = emissiveFactor.any { it > 0.001f } || emissiveTexId != null

            val alphaMode = mObj.str("alphaMode")?.uppercase() ?: "OPAQUE"
            val alphaCutoff = if (alphaMode == "MASK") (mObj.float("alphaCutoff") ?: 0.5f) else 0f
            val transparent = alphaMode == "BLEND" || a < 0.999f
            val doubleSided = mObj.bool("doubleSided") ?: false
            val unlit = exts?.containsKey("KHR_materials_unlit") == true

            val transmissionExt = exts?.obj("KHR_materials_transmission")
            val volumeExt = exts?.obj("KHR_materials_volume")
            val iorExt = exts?.obj("KHR_materials_ior")
            val clearcoatExt = exts?.obj("KHR_materials_clearcoat")
            val sheenExt = exts?.obj("KHR_materials_sheen")
            val iridExt = exts?.obj("KHR_materials_iridescence")

            val attColor = volumeExt?.floatArr("attenuationColor") ?: floatArrayOf(1f, 1f, 1f)
            val sheenColor = sheenExt?.floatArr("sheenColorFactor") ?: floatArrayOf(1f, 1f, 1f)

            result.add(
                ImportedMaterial(
                    name = name,
                    baseColorHex = rgbFloatToHex(r, g, b),
                    metallic = metallic.coerceIn(0f, 1f),
                    roughness = roughness.coerceIn(0.02f, 1f),
                    opacity = a.coerceIn(0f, 1f),
                    transparent = transparent,
                    alphaCutoff = alphaCutoff,
                    doubleSided = doubleSided,
                    unlit = unlit,
                    emissiveHex = rgbFloatToHex(
                        emissiveFactor.getOrElse(0) { 0f },
                        emissiveFactor.getOrElse(1) { 0f },
                        emissiveFactor.getOrElse(2) { 0f }
                    ),
                    emissiveIntensity = if (hasEmissive) emissiveStrength.coerceAtLeast(0f) else 0f,
                    transmission = (transmissionExt?.float("transmissionFactor") ?: 0f).coerceIn(0f, 1f),
                    ior = (iorExt?.float("ior") ?: 1.5f).coerceIn(1.0f, 2.5f),
                    thickness = (volumeExt?.float("thicknessFactor") ?: 0f).coerceAtLeast(0f),
                    attenuationColorHex = rgbFloatToHex(
                        attColor.getOrElse(0) { 1f },
                        attColor.getOrElse(1) { 1f },
                        attColor.getOrElse(2) { 1f }
                    ),
                    attenuationDistance = (volumeExt?.float("attenuationDistance") ?: 0f).coerceAtLeast(0f),
                    clearcoat = (clearcoatExt?.float("clearcoatFactor") ?: 0f).coerceIn(0f, 1f),
                    clearcoatRoughness = (clearcoatExt?.float("clearcoatRoughnessFactor") ?: 0f).coerceIn(0f, 1f),
                    sheen = if (sheenExt != null) 1f else 0f,
                    sheenRoughness = (sheenExt?.float("sheenRoughnessFactor") ?: 0.5f).coerceIn(0f, 1f),
                    sheenColorHex = rgbFloatToHex(
                        sheenColor.getOrElse(0) { 1f },
                        sheenColor.getOrElse(1) { 1f },
                        sheenColor.getOrElse(2) { 1f }
                    ),
                    iridescence = (iridExt?.float("iridescenceFactor") ?: 0f).coerceIn(0f, 1f),
                    uvScale = uvScale,
                    uvOffset = uvOffset,
                    uvRotation = uvRot,
                    baseColorTextureId = baseTexId,
                    normalTextureId = normalTexId,
                    roughnessTextureId = roughTexId,
                    metallicTextureId = metalTexId,
                    emissiveTextureId = emissiveTexId,
                    occlusionTextureId = occlusionTexId
                )
            )
        }
        return result
    }

    private fun parsePrimitive(
        primObj: JsonObject,
        primName: String,
        accessorsArray: JsonArray?,
        bufferViews: List<ResolvedBufferView>,
        materials: List<ImportedMaterial>,
        issues: MutableList<ImportIssue>
    ): ImportedMeshData? {
        val mode = primObj.int("mode") ?: 4 // 4 = TRIANGLES, 5 = TRIANGLE_STRIP, 6 = TRIANGLE_FAN
        if (mode !in listOf(4, 5, 6)) {
            issues.add(
                ImportIssue(
                    ImportSeverity.INFO,
                    "GLTF_NON_TRIANGLE_PRIMITIVE",
                    "Primitif '$primName' menggunakan mode=$mode (point/line); dilewati."
                )
            )
            return null
        }

        val dracoExt = primObj.obj("extensions")?.obj("KHR_draco_mesh_compression")
        val attrs = primObj.obj("attributes") ?: return null
        val posAccIdx = attrs.int("POSITION") ?: return null

        val positions = readAccessorAsFloatArray(posAccIdx, accessorsArray, bufferViews, expectedComponents = 3)
        if (positions == null || positions.size < 9) {
            if (dracoExt != null) {
                issues.add(
                    ImportIssue(
                        ImportSeverity.WARNING,
                        "KHR_DRACO_PRIMITIVE_SKIPPED",
                        "Primitif '$primName' terkompresi KHR_draco_mesh_compression tanpa data fallback; dilewati dengan aman."
                    )
                )
            }
            return null
        }

        val vertexCount = positions.size / 3
        val normals = attrs.int("NORMAL")?.let {
            readAccessorAsFloatArray(it, accessorsArray, bufferViews, expectedComponents = 3)
        }?.takeIf { it.size == vertexCount * 3 }

        val uvs = attrs.int("TEXCOORD_0")?.let {
            readAccessorAsFloatArray(it, accessorsArray, bufferViews, expectedComponents = 2)
        }?.takeIf { it.size == vertexCount * 2 }

        val colors = attrs.int("COLOR_0")?.let { accIdx ->
            val acc = accessorsArray?.getOrNull(accIdx) as? JsonObject
            val type = acc?.str("type")
            if (type == "VEC4") {
                val rgba = readAccessorAsFloatArray(accIdx, accessorsArray, bufferViews, expectedComponents = 4)
                rgba?.let { arr ->
                    val rgb = FloatArray(vertexCount * 3)
                    for (i in 0 until minOf(vertexCount, arr.size / 4)) {
                        rgb[i * 3] = arr[i * 4]
                        rgb[i * 3 + 1] = arr[i * 4 + 1]
                        rgb[i * 3 + 2] = arr[i * 4 + 2]
                    }
                    rgb
                }
            } else {
                readAccessorAsFloatArray(accIdx, accessorsArray, bufferViews, expectedComponents = 3)
            }
        }?.takeIf { it.size == vertexCount * 3 }

        val rawIndices = primObj.int("indices")?.let {
            readAccessorAsIntArray(it, accessorsArray, bufferViews)
        } ?: IntArray(vertexCount) { it }

        val triIndices = when (mode) {
            4 -> rawIndices
            5 -> convertStripToTriangles(rawIndices)
            6 -> convertFanToTriangles(rawIndices)
            else -> rawIndices
        }

        if (triIndices.size < 3) return null

        val matIdx = primObj.int("material")
        val material = if (matIdx != null && matIdx in materials.indices) {
            materials[matIdx]
        } else {
            ImportedMaterial(name = "${primName}_DefaultMat")
        }

        if ((primObj["targets"] as? JsonArray)?.isNotEmpty() == true) {
            issues.add(
                ImportIssue(
                    ImportSeverity.INFO,
                    "GLTF_MORPH_TARGETS_BIND_POSE",
                    "Primitif '$primName' memiliki morph targets; dimuat dalam bentuk dasar (bind pose)."
                )
            )
        }

        return ImportedMeshData(
            name = primName,
            positions = positions,
            normals = normals,
            uvs = uvs,
            colors = colors,
            indices = triIndices,
            material = material
        )
    }

    private fun readAccessorAsFloatArray(
        accessorIdx: Int,
        accessorsArray: JsonArray?,
        bufferViews: List<ResolvedBufferView>,
        expectedComponents: Int? = null
    ): FloatArray? {
        val acc = accessorsArray?.getOrNull(accessorIdx) as? JsonObject ?: return null
        val count = acc.int("count") ?: return null
        if (count <= 0) return FloatArray(0)
        val type = acc.str("type") ?: "SCALAR"
        val numComp = expectedComponents ?: componentCountForType(type)
        val compType = acc.int("componentType") ?: COMP_FLOAT
        val normalized = acc.bool("normalized") ?: false
        val compBytes = byteSizeForComponent(compType)
        val out = FloatArray(count * numComp)

        val bvIdx = acc.int("bufferView")
        if (bvIdx != null) {
            val bv = bufferViews.getOrNull(bvIdx) ?: return null
            if (bv.bytes.isEmpty()) return null
            val accOffset = acc.int("byteOffset") ?: 0
            val baseOffset = bv.byteOffset + accOffset
            val stride = if (bv.byteStride > 0) bv.byteStride else numComp * compBytes
            val bb = ByteBuffer.wrap(bv.bytes).order(ByteOrder.LITTLE_ENDIAN)

            for (i in 0 until count) {
                val elemOff = baseOffset + i * stride
                if (elemOff + numComp * compBytes > bv.bytes.size) break
                for (c in 0 until numComp) {
                    out[i * numComp + c] = readComponentAsFloat(bb, elemOff + c * compBytes, compType, normalized)
                }
            }
        }

        // Apply sparse overrides if present
        val sparse = acc.obj("sparse")
        if (sparse != null) {
            val sparseCount = sparse.int("count") ?: 0
            val idxObj = sparse.obj("indices")
            val valObj = sparse.obj("values")
            if (sparseCount > 0 && idxObj != null && valObj != null) {
                val idxBv = idxObj.int("bufferView")?.let { bufferViews.getOrNull(it) }
                val valBv = valObj.int("bufferView")?.let { bufferViews.getOrNull(it) }
                if (idxBv != null && valBv != null) {
                    val idxCompType = idxObj.int("componentType") ?: COMP_USHORT
                    val idxCompBytes = byteSizeForComponent(idxCompType)
                    val idxBase = idxBv.byteOffset + (idxObj.int("byteOffset") ?: 0)
                    val valBase = valBv.byteOffset + (valObj.int("byteOffset") ?: 0)
                    val idxBb = ByteBuffer.wrap(idxBv.bytes).order(ByteOrder.LITTLE_ENDIAN)
                    val valBb = ByteBuffer.wrap(valBv.bytes).order(ByteOrder.LITTLE_ENDIAN)
                    for (s in 0 until sparseCount) {
                        val iOff = idxBase + s * idxCompBytes
                        val vOff = valBase + s * numComp * compBytes
                        if (iOff + idxCompBytes > idxBv.bytes.size || vOff + numComp * compBytes > valBv.bytes.size) break
                        val targetIdx = readComponentAsInt(idxBb, iOff, idxCompType)
                        if (targetIdx in 0 until count) {
                            for (c in 0 until numComp) {
                                out[targetIdx * numComp + c] = readComponentAsFloat(valBb, vOff + c * compBytes, compType, normalized)
                            }
                        }
                    }
                }
            }
        }
        return out
    }

    private fun readAccessorAsIntArray(
        accessorIdx: Int,
        accessorsArray: JsonArray?,
        bufferViews: List<ResolvedBufferView>
    ): IntArray? {
        val acc = accessorsArray?.getOrNull(accessorIdx) as? JsonObject ?: return null
        val count = acc.int("count") ?: return null
        if (count <= 0) return IntArray(0)
        val compType = acc.int("componentType") ?: COMP_USHORT
        val compBytes = byteSizeForComponent(compType)
        val bvIdx = acc.int("bufferView") ?: return null
        val bv = bufferViews.getOrNull(bvIdx) ?: return null
        if (bv.bytes.isEmpty()) return null

        val baseOffset = bv.byteOffset + (acc.int("byteOffset") ?: 0)
        val stride = if (bv.byteStride > 0) bv.byteStride else compBytes
        val bb = ByteBuffer.wrap(bv.bytes).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        for (i in 0 until count) {
            val off = baseOffset + i * stride
            if (off + compBytes > bv.bytes.size) break
            out[i] = readComponentAsInt(bb, off, compType)
        }
        return out
    }

    private fun readComponentAsFloat(bb: ByteBuffer, offset: Int, compType: Int, normalized: Boolean): Float {
        return when (compType) {
            COMP_FLOAT -> bb.getFloat(offset)
            COMP_BYTE -> {
                val v = bb.get(offset).toInt()
                if (normalized) max(v / 127f, -1f) else v.toFloat()
            }
            COMP_UBYTE -> {
                val v = bb.get(offset).toInt() and 0xFF
                if (normalized) v / 255f else v.toFloat()
            }
            COMP_SHORT -> {
                val v = bb.getShort(offset).toInt()
                if (normalized) max(v / 32767f, -1f) else v.toFloat()
            }
            COMP_USHORT -> {
                val v = bb.getShort(offset).toInt() and 0xFFFF
                if (normalized) v / 65535f else v.toFloat()
            }
            COMP_UINT -> {
                val v = bb.getInt(offset).toLong() and 0xFFFFFFFFL
                v.toFloat()
            }
            else -> 0f
        }
    }

    private fun readComponentAsInt(bb: ByteBuffer, offset: Int, compType: Int): Int {
        return when (compType) {
            COMP_BYTE -> bb.get(offset).toInt()
            COMP_UBYTE -> bb.get(offset).toInt() and 0xFF
            COMP_SHORT -> bb.getShort(offset).toInt()
            COMP_USHORT -> bb.getShort(offset).toInt() and 0xFFFF
            COMP_UINT -> bb.getInt(offset)
            COMP_FLOAT -> bb.getFloat(offset).toInt()
            else -> 0
        }
    }

    private fun componentCountForType(type: String): Int = when (type) {
        "SCALAR" -> 1
        "VEC2" -> 2
        "VEC3" -> 3
        "VEC4", "MAT2" -> 4
        "MAT3" -> 9
        "MAT4" -> 16
        else -> 1
    }

    private fun byteSizeForComponent(compType: Int): Int = when (compType) {
        COMP_BYTE, COMP_UBYTE -> 1
        COMP_SHORT, COMP_USHORT -> 2
        COMP_UINT, COMP_FLOAT -> 4
        else -> 4
    }

    private fun convertStripToTriangles(strip: IntArray): IntArray {
        if (strip.size < 3) return IntArray(0)
        val out = IntArray((strip.size - 2) * 3)
        var k = 0
        for (i in 0 until strip.size - 2) {
            if (i % 2 == 0) {
                out[k++] = strip[i]; out[k++] = strip[i + 1]; out[k++] = strip[i + 2]
            } else {
                out[k++] = strip[i]; out[k++] = strip[i + 2]; out[k++] = strip[i + 1]
            }
        }
        return out
    }

    private fun convertFanToTriangles(fan: IntArray): IntArray {
        if (fan.size < 3) return IntArray(0)
        val out = IntArray((fan.size - 2) * 3)
        var k = 0
        for (i in 1 until fan.size - 1) {
            out[k++] = fan[0]; out[k++] = fan[i]; out[k++] = fan[i + 1]
        }
        return out
    }

    private fun resolveSceneRoots(root: JsonObject, nodeCount: Int, parentOf: Map<Int, Int>): List<Int> {
        val scenes = root["scenes"] as? JsonArray
        val sceneIdx = root.int("scene") ?: 0
        val sceneObj = scenes?.getOrNull(sceneIdx) as? JsonObject
        val rootArr = sceneObj?.get("nodes") as? JsonArray
        if (rootArr != null && rootArr.isNotEmpty()) {
            return rootArr.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
        }
        return (0 until nodeCount).filter { !parentOf.containsKey(it) }
    }

    private fun parseNodeTransform(nodeObj: JsonObject): Triple<FloatArray, FloatArray, FloatArray> {
        val mat = nodeObj.floatArr("matrix")
        if (mat != null && mat.size == 16) {
            return decomposeColumnMajorMatrix4(mat)
        }
        val t = nodeObj.floatArr("translation")?.takeIf { it.size >= 3 }
            ?.let { floatArrayOf(it[0], it[1], it[2]) }
            ?: floatArrayOf(0f, 0f, 0f)
        val q = nodeObj.floatArr("rotation")?.takeIf { it.size >= 4 }
        val euler = if (q != null) quaternionToEulerXYZ(q[0], q[1], q[2], q[3]) else floatArrayOf(0f, 0f, 0f)
        val s = nodeObj.floatArr("scale")?.takeIf { it.size >= 3 }
            ?.let { floatArrayOf(it[0], it[1], it[2]) }
            ?: floatArrayOf(1f, 1f, 1f)
        return Triple(t, euler, s)
    }

    internal fun decomposeColumnMajorMatrix4(m: FloatArray): Triple<FloatArray, FloatArray, FloatArray> {
        val tx = m[12]; val ty = m[13]; val tz = m[14]
        var sx = sqrt(m[0] * m[0] + m[1] * m[1] + m[2] * m[2])
        val sy = sqrt(m[4] * m[4] + m[5] * m[5] + m[6] * m[6])
        val sz = sqrt(m[8] * m[8] + m[9] * m[9] + m[10] * m[10])

        // Check determinant of upper-left 3x3 for negative scale (mirror)
        val det = m[0] * (m[5] * m[10] - m[6] * m[9]) -
            m[4] * (m[1] * m[10] - m[2] * m[9]) +
            m[8] * (m[1] * m[6] - m[2] * m[5])
        if (det < 0f) sx = -sx

        val invSx = if (abs(sx) > 1e-8f) 1f / sx else 0f
        val invSy = if (abs(sy) > 1e-8f) 1f / sy else 0f
        val invSz = if (abs(sz) > 1e-8f) 1f / sz else 0f

        val r00 = m[0] * invSx; val r10 = m[1] * invSx; val r20 = m[2] * invSx
        val r01 = m[4] * invSy; val r11 = m[5] * invSy; val r21 = m[6] * invSy
        val r02 = m[8] * invSz; val r12 = m[9] * invSz; val r22 = m[10] * invSz

        val euler = rotationMatrixToEulerXYZ(r00, r01, r02, r10, r11, r12, r20, r21, r22)
        return Triple(
            floatArrayOf(tx, ty, tz),
            euler,
            floatArrayOf(
                if (abs(sx) > 1e-8f) sx else 1f,
                if (abs(sy) > 1e-8f) sy else 1f,
                if (abs(sz) > 1e-8f) sz else 1f
            )
        )
    }

    internal fun quaternionToEulerXYZ(qx: Float, qy: Float, qz: Float, qw: Float): FloatArray {
        val len = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-8f)
        val x = qx / len; val y = qy / len; val z = qz / len; val w = qw / len
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z

        val r00 = 1f - 2f * (yy + zz)
        val r01 = 2f * (xy - wz)
        val r02 = 2f * (xz + wy)
        val r10 = 2f * (xy + wz)
        val r11 = 1f - 2f * (xx + zz)
        val r12 = 2f * (yz - wx)
        val r20 = 2f * (xz - wy)
        val r21 = 2f * (yz + wx)
        val r22 = 1f - 2f * (xx + yy)
        return rotationMatrixToEulerXYZ(r00, r01, r02, r10, r11, r12, r20, r21, r22)
    }

    private fun rotationMatrixToEulerXYZ(
        m11: Float, m12: Float, m13: Float,
        m21: Float, m22: Float, m23: Float,
        m31: Float, m32: Float, m33: Float
    ): FloatArray {
        val ry = asin(m13.coerceIn(-1f, 1f))
        val rx: Float
        val rz: Float
        if (abs(m13) < 0.99999f) {
            rx = atan2(-m23, m33)
            rz = atan2(-m12, m11)
        } else {
            rx = atan2(m32, m22)
            rz = 0f
        }
        return floatArrayOf(rx, ry, rz)
    }

    private fun parseAnimations(
        root: JsonObject,
        accessorsArray: JsonArray?,
        bufferViews: List<ResolvedBufferView>,
        gltfNodeIdMap: Map<Int, String>
    ): List<ImportedAnimationTrack> {
        val anims = root["animations"] as? JsonArray ?: return emptyList()
        val tracks = ArrayList<ImportedAnimationTrack>()

        for (aIdx in 0 until anims.size) {
            val anim = anims[aIdx] as? JsonObject ?: continue
            val clipName = anim.str("name")?.ifBlank { null } ?: "Clip_$aIdx"
            val samplers = anim["samplers"] as? JsonArray ?: continue
            val channels = anim["channels"] as? JsonArray ?: continue

            for (cIdx in 0 until channels.size) {
                val ch = channels[cIdx] as? JsonObject ?: continue
                val samplerIdx = ch.int("sampler") ?: continue
                val target = ch.obj("target") ?: continue
                val targetNodeIdx = target.int("node") ?: continue
                val targetNodeId = gltfNodeIdMap[targetNodeIdx] ?: continue
                val path = target.str("path") ?: continue
                val prop = when (path) {
                    "translation" -> "position"
                    "rotation" -> "rotation"
                    "scale" -> "scale"
                    else -> continue
                }

                val sampler = samplers.getOrNull(samplerIdx) as? JsonObject ?: continue
                val inputIdx = sampler.int("input") ?: continue
                val outputIdx = sampler.int("output") ?: continue
                val times = readAccessorAsFloatArray(inputIdx, accessorsArray, bufferViews, expectedComponents = 1) ?: continue
                val compCount = if (prop == "rotation") 4 else 3
                val values = readAccessorAsFloatArray(outputIdx, accessorsArray, bufferViews, expectedComponents = compCount) ?: continue
                if (times.isEmpty() || values.size < compCount) continue

                val interpolation = sampler.str("interpolation") ?: "LINEAR"
                val strideMultiplier = if (interpolation == "CUBICSPLINE") 3 else 1
                val keyCount = minOf(times.size, values.size / (compCount * strideMultiplier))
                // Cap exported keyframes per track to 120 for lightweight mobile Timeline ingestion
                val step = (keyCount / 120).coerceAtLeast(1)
                val keyframes = ArrayList<ImportedKeyframe>()
                var k = 0
                while (k < keyCount) {
                    val vOffset = if (strideMultiplier == 3) {
                        (k * 3 + 1) * compCount
                    } else {
                        k * compCount
                    }
                    if (vOffset + compCount <= values.size) {
                        val kfVals = if (prop == "rotation") {
                            quaternionToEulerXYZ(values[vOffset], values[vOffset + 1], values[vOffset + 2], values[vOffset + 3])
                        } else {
                            floatArrayOf(values[vOffset], values[vOffset + 1], values[vOffset + 2])
                        }
                        keyframes.add(ImportedKeyframe(times[k], kfVals))
                    }
                    k += step
                }
                if (keyframes.isNotEmpty()) {
                    tracks.add(ImportedAnimationTrack(clipName, targetNodeId, prop, keyframes))
                }
            }
        }
        return tracks
    }

    private fun decodeDataUri(uri: String): ByteArray? {
        val comma = uri.indexOf(',')
        if (comma < 0) return null
        val payload = uri.substring(comma + 1)
        return try {
            Base64.decode(payload, Base64.DEFAULT)
        } catch (_: Throwable) {
            runCatching { java.util.Base64.getDecoder().decode(payload) }.getOrNull()
        }
    }

    private fun stripBom(text: String): String =
        if (text.isNotEmpty() && text[0] == '\uFEFF') text.substring(1) else text

    private val SUPPORTED_EXTENSIONS = setOf(
        "EXT_meshopt_compression",
        "EXT_texture_webp",
        "KHR_texture_transform",
        "KHR_materials_pbrSpecularGlossiness",
        "KHR_materials_transmission",
        "KHR_materials_volume",
        "KHR_materials_ior",
        "KHR_materials_clearcoat",
        "KHR_materials_sheen",
        "KHR_materials_iridescence",
        "KHR_materials_emissive_strength",
        "KHR_materials_unlit",
        "KHR_materials_specular"
    )

    // Compact JSON access helpers
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.content
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull
    private fun JsonObject.float(key: String): Float? = (this[key] as? JsonPrimitive)?.floatOrNull
        ?: (this[key] as? JsonPrimitive)?.doubleOrNull?.toFloat()
    private fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull
    private fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject
    private fun JsonObject.floatArr(key: String): FloatArray? {
        val arr = this[key] as? JsonArray ?: return null
        return FloatArray(arr.size) { i ->
            (arr[i] as? JsonPrimitive)?.floatOrNull ?: 0f
        }
    }
}
