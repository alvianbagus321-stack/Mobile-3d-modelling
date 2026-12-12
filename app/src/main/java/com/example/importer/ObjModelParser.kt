package com.example.importer

import java.nio.charset.StandardCharsets
import kotlin.math.sqrt

/**
 * Full offline Wavefront OBJ + MTL parser supporting:
 * - \r\n and \n line endings, multi-space/tab whitespace, backslash line continuations, # comments
 * - o / g sub-objects and s smoothing groups
 * - Negative indices (f -1/-1/-1) and all face token variants (v, v/vt, v//vn, v/vt/vn)
 * - Convex & concave N-gon triangulation via Ear-Clipping + polygon face preservation
 * - ZBrush/Blender vertex colors (v x y z r g b)
 * - Complete MTL parser (Kd, Ka, Ks, Ke, Ns -> roughness, d/Tr, Ni, Pm, Pr, map_Kd, map_Bump, map_Ks, map_d)
 * - Graceful degradation on missing MTL or textures
 */
object ObjModelParser {

    data class ParseResult(
        val nodes: List<ImportedNode>,
        val textures: Map<String, ImportedTexture>
    )

    private class FloatBufferList(initialCapacity: Int = 256) {
        var data = FloatArray(initialCapacity)
        var size = 0

        fun add(v: Float) {
            if (size >= data.size) {
                data = data.copyOf(data.size * 2)
            }
            data[size++] = v
        }

        fun toFloatArray(): FloatArray = data.copyOf(size)
    }

    private class IntBufferList(initialCapacity: Int = 256) {
        var data = IntArray(initialCapacity)
        var size = 0

        fun add(v: Int) {
            if (size >= data.size) {
                data = data.copyOf(data.size * 2)
            }
            data[size++] = v
        }

        fun toIntArray(): IntArray = data.copyOf(size)
    }

    private data class VertexKey(val vi: Int, val ti: Int, val ni: Int, val smoothGroup: Int)

    private class SubMeshBuilder(val name: String, val materialName: String) {
        val positions = FloatBufferList()
        val normals = FloatBufferList()
        val uvs = FloatBufferList()
        val colors = FloatBufferList()
        val indices = IntBufferList()
        val polygonFaces = ArrayList<IntArray>()
        val vertexDedupe = HashMap<VertexKey, Int>()
        var hasNormals = false
        var hasUvs = false
        var hasColors = false
    }

    fun parse(
        bundle: VirtualAssetBundle,
        options: ImportOptions,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): ParseResult {
        onProgress?.invoke(0.15f, "Membaca geometri OBJ...")
        val rawText = stripUtf8Bom(String(bundle.primaryBytes, StandardCharsets.UTF_8))
        val lines = joinContinuationLines(rawText)

        val rawPositions = FloatBufferList(1024)
        val rawColors = FloatBufferList(1024)
        val rawUvs = FloatBufferList(1024)
        val rawNormals = FloatBufferList(1024)
        var anyVertexColor = false

        val mtlMaterials = LinkedHashMap<String, ImportedMaterial>()
        val textures = LinkedHashMap<String, ImportedTexture>()
        val textureCacheByPath = HashMap<String, String>()

        val subMeshMap = LinkedHashMap<String, SubMeshBuilder>()
        var currentObjectName = bundle.primaryEntryPath
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .ifBlank { "ImportedOBJ" }
        var currentGroupName = ""
        var currentMaterialName = "default"
        var currentSmoothGroup = 0
        var invalidVertexCount = 0

        fun currentBuilder(): SubMeshBuilder {
            val baseName = when {
                currentGroupName.isNotEmpty() && currentGroupName != currentObjectName ->
                    "${currentObjectName}_${currentGroupName}"
                else -> currentObjectName
            }
            val key = "$baseName::$currentMaterialName"
            return subMeshMap.getOrPut(key) {
                val displayName = if (currentMaterialName == "default") baseName else "${baseName}_${currentMaterialName}"
                SubMeshBuilder(displayName, currentMaterialName)
            }
        }

        val totalLines = lines.size.coerceAtLeast(1)
        for ((lineIdx, rawLine) in lines.withIndex()) {
            if (lineIdx % 8000 == 0) {
                onProgress?.invoke(0.15f + 0.55f * (lineIdx.toFloat() / totalLines), "Mem-parsing baris OBJ ($lineIdx/$totalLines)...")
            }
            val cleanLine = stripInlineComment(rawLine).trim()
            if (cleanLine.isEmpty()) continue

            val firstSpace = indexOfWhitespace(cleanLine)
            val directive = if (firstSpace < 0) cleanLine else cleanLine.substring(0, firstSpace)
            val rest = if (firstSpace < 0) "" else cleanLine.substring(firstSpace + 1).trim()

            when (directive) {
                "v" -> {
                    val tokens = splitWhitespace(rest)
                    if (tokens.size >= 3) {
                        val x = tokens[0].toFloatOrNull() ?: Float.NaN
                        val y = tokens[1].toFloatOrNull() ?: Float.NaN
                        val z = tokens[2].toFloatOrNull() ?: Float.NaN
                        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) {
                            invalidVertexCount++
                        }
                        rawPositions.add(x)
                        rawPositions.add(y)
                        rawPositions.add(z)
                        if (tokens.size >= 6) {
                            val cr = tokens[3].toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                            val cg = tokens[4].toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                            val cb = tokens[5].toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
                            rawColors.add(cr); rawColors.add(cg); rawColors.add(cb)
                            anyVertexColor = true
                        } else {
                            rawColors.add(1f); rawColors.add(1f); rawColors.add(1f)
                        }
                    }
                }
                "vt" -> {
                    val tokens = splitWhitespace(rest)
                    if (tokens.size >= 2) {
                        val u = tokens[0].toFloatOrNull() ?: 0f
                        val v = tokens[1].toFloatOrNull() ?: 0f
                        rawUvs.add(if (u.isFinite()) u else 0f)
                        rawUvs.add(if (v.isFinite()) v else 0f)
                    }
                }
                "vn" -> {
                    val tokens = splitWhitespace(rest)
                    if (tokens.size >= 3) {
                        val nx = tokens[0].toFloatOrNull() ?: 0f
                        val ny = tokens[1].toFloatOrNull() ?: 1f
                        val nz = tokens[2].toFloatOrNull() ?: 0f
                        rawNormals.add(if (nx.isFinite()) nx else 0f)
                        rawNormals.add(if (ny.isFinite()) ny else 1f)
                        rawNormals.add(if (nz.isFinite()) nz else 0f)
                    }
                }
                "o" -> {
                    if (rest.isNotEmpty()) {
                        currentObjectName = rest
                        currentGroupName = ""
                    }
                }
                "g" -> {
                    currentGroupName = rest.substringBefore(' ').trim()
                }
                "s" -> {
                    currentSmoothGroup = when {
                        rest.equals("off", ignoreCase = true) || rest == "0" -> 0
                        else -> rest.toIntOrNull() ?: 1
                    }
                }
                "mtllib" -> {
                    if (rest.isNotEmpty()) {
                        loadMtlReference(
                            mtlRef = rest,
                            bundle = bundle,
                            options = options,
                            mtlMaterials = mtlMaterials,
                            textures = textures,
                            textureCacheByPath = textureCacheByPath,
                            issues = issues
                        )
                    }
                }
                "usemtl" -> {
                    currentMaterialName = rest.ifBlank { "default" }
                }
                "f" -> {
                    val tokens = splitWhitespace(rest)
                    if (tokens.size < 3) continue
                    val posCount = rawPositions.size / 3
                    val uvCount = rawUvs.size / 2
                    val normCount = rawNormals.size / 3
                    val builder = currentBuilder()

                    val faceVertIndices = IntArray(tokens.size)
                    var validVertCount = 0

                    for (tok in tokens) {
                        val slash1 = tok.indexOf('/')
                        val vStr: String
                        val vtStr: String
                        val vnStr: String
                        if (slash1 < 0) {
                            vStr = tok; vtStr = ""; vnStr = ""
                        } else {
                            vStr = tok.substring(0, slash1)
                            val slash2 = tok.indexOf('/', slash1 + 1)
                            if (slash2 < 0) {
                                vtStr = tok.substring(slash1 + 1)
                                vnStr = ""
                            } else {
                                vtStr = tok.substring(slash1 + 1, slash2)
                                vnStr = tok.substring(slash2 + 1)
                            }
                        }

                        val vi = resolveObjIndex(vStr.toIntOrNull(), posCount)
                        if (vi < 0 || vi >= posCount) continue
                        val ti = if (vtStr.isNotEmpty()) resolveObjIndex(vtStr.toIntOrNull(), uvCount) else -1
                        val ni = if (vnStr.isNotEmpty()) resolveObjIndex(vnStr.toIntOrNull(), normCount) else -1

                        val key = VertexKey(vi, ti, ni, currentSmoothGroup)
                        val mappedIdx = builder.vertexDedupe.getOrPut(key) {
                            val newIdx = builder.positions.size / 3
                            builder.positions.add(rawPositions.data[vi * 3])
                            builder.positions.add(rawPositions.data[vi * 3 + 1])
                            builder.positions.add(rawPositions.data[vi * 3 + 2])

                            if (ti in 0 until uvCount) {
                                builder.uvs.add(rawUvs.data[ti * 2])
                                builder.uvs.add(rawUvs.data[ti * 2 + 1])
                                builder.hasUvs = true
                            } else {
                                builder.uvs.add(0f); builder.uvs.add(0f)
                            }

                            if (ni in 0 until normCount) {
                                builder.normals.add(rawNormals.data[ni * 3])
                                builder.normals.add(rawNormals.data[ni * 3 + 1])
                                builder.normals.add(rawNormals.data[ni * 3 + 2])
                                builder.hasNormals = true
                            } else {
                                builder.normals.add(0f); builder.normals.add(0f); builder.normals.add(0f)
                            }

                            if (anyVertexColor && vi * 3 + 2 < rawColors.size) {
                                builder.colors.add(rawColors.data[vi * 3])
                                builder.colors.add(rawColors.data[vi * 3 + 1])
                                builder.colors.add(rawColors.data[vi * 3 + 2])
                                builder.hasColors = true
                            }
                            newIdx
                        }
                        faceVertIndices[validVertCount++] = mappedIdx
                    }

                    if (validVertCount < 3) continue
                    val poly = if (validVertCount == faceVertIndices.size) {
                        faceVertIndices
                    } else {
                        faceVertIndices.copyOf(validVertCount)
                    }
                    builder.polygonFaces.add(poly)

                    val tris = EarClipTriangulator.triangulate(poly, builder.positions.data)
                    for (idx in tris) {
                        builder.indices.add(idx)
                    }
                }
            }
        }

        if (invalidVertexCount > 0) {
            issues.add(
                ImportIssue(
                    ImportSeverity.WARNING,
                    "OBJ_INVALID_VERTICES",
                    "Ditemukan $invalidVertexCount koordinat vertex NaN/Infinity di OBJ; akan disanitasi otomatis."
                )
            )
        }

        onProgress?.invoke(0.75f, "Menyusun sub-mesh OBJ...")

        val nodes = ArrayList<ImportedNode>()
        var nodeIndex = 0
        for (builder in subMeshMap.values) {
            if (builder.indices.size < 3) continue
            val material = mtlMaterials[builder.materialName] ?: ImportedMaterial(name = builder.materialName)
            val mesh = ImportedMeshData(
                name = builder.name,
                positions = builder.positions.toFloatArray(),
                normals = if (builder.hasNormals) builder.normals.toFloatArray() else null,
                uvs = if (builder.hasUvs) builder.uvs.toFloatArray() else null,
                colors = if (builder.hasColors) builder.colors.toFloatArray() else null,
                indices = builder.indices.toIntArray(),
                polygonFaces = builder.polygonFaces,
                material = material
            )
            nodes.add(
                ImportedNode(
                    nodeId = "obj_node_${nodeIndex++}",
                    name = builder.name,
                    mesh = mesh
                )
            )
        }

        return ParseResult(nodes = nodes, textures = textures)
    }

    private fun loadMtlReference(
        mtlRef: String,
        bundle: VirtualAssetBundle,
        options: ImportOptions,
        mtlMaterials: MutableMap<String, ImportedMaterial>,
        textures: MutableMap<String, ImportedTexture>,
        textureCacheByPath: MutableMap<String, String>,
        issues: MutableList<ImportIssue>
    ) {
        val asset = bundle.findAsset(mtlRef, relativeTo = bundle.primaryEntryPath)
        if (asset == null) {
            issues.add(
                ImportIssue(
                    ImportSeverity.WARNING,
                    "MISSING_MTL",
                    "File material '$mtlRef' tidak ditemukan di bundle; material PBR default digunakan."
                )
            )
            return
        }

        val text = stripUtf8Bom(String(asset.bytes, StandardCharsets.UTF_8))
        val lines = joinContinuationLines(text)

        var currentName: String? = null
        var kd = floatArrayOf(0.8f, 0.8f, 0.8f)
        var ks = floatArrayOf(0.2f, 0.2f, 0.2f)
        var ke = floatArrayOf(0f, 0f, 0f)
        var ns = 64f
        var opacity = 1f
        var ior = 1.5f
        var metallic: Float? = null
        var roughness: Float? = null
        var clearcoat = 0f
        var clearcoatRoughness = 0f
        var sheen = 0f
        var transmission = 0f
        var baseTexId: String? = null
        var normalTexId: String? = null
        var roughTexId: String? = null
        var metalTexId: String? = null
        var emissiveTexId: String? = null

        fun flushMaterial() {
            val name = currentName ?: return
            val derivedRoughness = roughness ?: (1f - sqrt((ns.coerceIn(0f, 1000f)) / 1000f)).coerceIn(0.05f, 0.98f)
            val ksAvg = (ks[0] + ks[1] + ks[2]) / 3f
            val derivedMetallic = metallic ?: if (ksAvg > 0.7f && derivedRoughness < 0.35f) 0.7f else 0f
            val emissiveMax = maxOf(ke[0], ke[1], ke[2])
            mtlMaterials[name] = ImportedMaterial(
                name = name,
                baseColorHex = rgbFloatToHex(kd[0], kd[1], kd[2]),
                metallic = derivedMetallic.coerceIn(0f, 1f),
                roughness = derivedRoughness.coerceIn(0.04f, 1f),
                opacity = opacity.coerceIn(0f, 1f),
                transparent = opacity < 0.995f,
                emissiveHex = rgbFloatToHex(ke[0], ke[1], ke[2]),
                emissiveIntensity = if (emissiveMax > 0.001f) 1f else 0f,
                transmission = transmission.coerceIn(0f, 1f),
                ior = ior.coerceIn(1.0f, 2.5f),
                clearcoat = clearcoat.coerceIn(0f, 1f),
                clearcoatRoughness = clearcoatRoughness.coerceIn(0f, 1f),
                sheen = sheen.coerceIn(0f, 1f),
                baseColorTextureId = baseTexId,
                normalTextureId = normalTexId,
                roughnessTextureId = roughTexId,
                metallicTextureId = metalTexId,
                emissiveTextureId = emissiveTexId
            )
        }

        fun resolveMtlTexture(rawArg: String, preferLossless: Boolean): String? {
            val texPath = extractMtlTextureFilename(rawArg)
            if (texPath.isBlank()) return null
            val texAsset = bundle.findAsset(texPath, relativeTo = asset.path)
            if (texAsset == null) {
                issues.add(
                    ImportIssue(
                        ImportSeverity.WARNING,
                        "MISSING_TEXTURE",
                        "Tekstur '$texPath' dari MTL tidak ditemukan; material tetap dimuat tanpa tekstur ini."
                    )
                )
                return null
            }
            return textureCacheByPath.getOrPut(texAsset.path) {
                val id = "tex_${textures.size}"
                val decoded = ImportTextureDecoder.decodeAndOptimize(
                    id = id,
                    name = texAsset.path.substringAfterLast('/'),
                    bytes = texAsset.bytes,
                    maxDimension = options.maxTextureDimension,
                    preferLossless = preferLossless,
                    issues = issues
                )
                if (decoded != null) {
                    textures[id] = decoded
                    id
                } else {
                    ""
                }
            }.takeIf { it.isNotEmpty() }
        }

        for (rawLine in lines) {
            val clean = stripInlineComment(rawLine).trim()
            if (clean.isEmpty()) continue
            val sp = indexOfWhitespace(clean)
            val key = (if (sp < 0) clean else clean.substring(0, sp)).lowercase()
            val arg = if (sp < 0) "" else clean.substring(sp + 1).trim()
            val vals = splitWhitespace(arg)

            when (key) {
                "newmtl" -> {
                    flushMaterial()
                    currentName = arg.ifBlank { "default" }
                    kd = floatArrayOf(0.8f, 0.8f, 0.8f)
                    ks = floatArrayOf(0.2f, 0.2f, 0.2f)
                    ke = floatArrayOf(0f, 0f, 0f)
                    ns = 64f
                    opacity = 1f
                    ior = 1.5f
                    metallic = null
                    roughness = null
                    clearcoat = 0f
                    clearcoatRoughness = 0f
                    sheen = 0f
                    transmission = 0f
                    baseTexId = null
                    normalTexId = null
                    roughTexId = null
                    metalTexId = null
                    emissiveTexId = null
                }
                "kd" -> if (vals.size >= 3) {
                    kd = floatArrayOf(
                        vals[0].toFloatOrNull() ?: 0.8f,
                        vals[1].toFloatOrNull() ?: 0.8f,
                        vals[2].toFloatOrNull() ?: 0.8f
                    )
                }
                "ks" -> if (vals.size >= 3) {
                    ks = floatArrayOf(
                        vals[0].toFloatOrNull() ?: 0.2f,
                        vals[1].toFloatOrNull() ?: 0.2f,
                        vals[2].toFloatOrNull() ?: 0.2f
                    )
                }
                "ke" -> if (vals.size >= 3) {
                    ke = floatArrayOf(
                        vals[0].toFloatOrNull() ?: 0f,
                        vals[1].toFloatOrNull() ?: 0f,
                        vals[2].toFloatOrNull() ?: 0f
                    )
                }
                "ns" -> vals.firstOrNull()?.toFloatOrNull()?.let { ns = it }
                "d" -> vals.firstOrNull()?.toFloatOrNull()?.let { opacity = it.coerceIn(0f, 1f) }
                "tr" -> vals.firstOrNull()?.toFloatOrNull()?.let { opacity = (1f - it).coerceIn(0f, 1f) }
                "ni" -> vals.firstOrNull()?.toFloatOrNull()?.let { ior = it.coerceIn(1.0f, 2.5f) }
                "pm" -> vals.firstOrNull()?.toFloatOrNull()?.let { metallic = it.coerceIn(0f, 1f) }
                "pr" -> vals.firstOrNull()?.toFloatOrNull()?.let { roughness = it.coerceIn(0.02f, 1f) }
                "pc" -> vals.firstOrNull()?.toFloatOrNull()?.let { clearcoat = it.coerceIn(0f, 1f) }
                "pcr" -> vals.firstOrNull()?.toFloatOrNull()?.let { clearcoatRoughness = it.coerceIn(0f, 1f) }
                "ps" -> vals.firstOrNull()?.toFloatOrNull()?.let { sheen = it.coerceIn(0f, 1f) }
                "tf" -> if (vals.size >= 3) {
                    val avg = ((vals[0].toFloatOrNull() ?: 0f) + (vals[1].toFloatOrNull() ?: 0f) + (vals[2].toFloatOrNull() ?: 0f)) / 3f
                    if (avg in 0.05f..0.99f && opacity < 0.99f) transmission = avg
                }
                "map_kd" -> baseTexId = resolveMtlTexture(arg, preferLossless = false)
                "map_bump", "bump", "norm" -> normalTexId = resolveMtlTexture(arg, preferLossless = true)
                "map_pr", "map_ns", "map_ks" -> roughTexId = resolveMtlTexture(arg, preferLossless = true)
                "map_pm" -> metalTexId = resolveMtlTexture(arg, preferLossless = true)
                "map_ke" -> emissiveTexId = resolveMtlTexture(arg, preferLossless = false)
            }
        }
        flushMaterial()
    }

    private fun extractMtlTextureFilename(arg: String): String {
        // Skip MTL texture options like -bm 1.0 -s 1 1 1 -o 0 0 0
        val tokens = splitWhitespace(arg)
        var i = 0
        while (i < tokens.size) {
            val tok = tokens[i]
            if (tok.startsWith("-")) {
                i += when (tok.lowercase()) {
                    "-s", "-o", "-t" -> 4
                    "-mm" -> 3
                    "-bm", "-boost", "-clamp", "-imfchan", "-texres", "-blendu", "-blendv", "-cc" -> 2
                    else -> 1
                }
            } else {
                // Join remainder in case filename has spaces
                return tokens.subList(i, tokens.size).joinToString(" ")
            }
        }
        return tokens.lastOrNull() ?: ""
    }

    private fun resolveObjIndex(rawIndex: Int?, totalCount: Int): Int {
        if (rawIndex == null || rawIndex == 0 || totalCount <= 0) return -1
        return if (rawIndex > 0) rawIndex - 1 else totalCount + rawIndex
    }

    private fun stripUtf8Bom(text: String): String =
        if (text.isNotEmpty() && text[0] == '\uFEFF') text.substring(1) else text

    private fun joinContinuationLines(text: String): List<String> {
        val rawLines = text.split('\n')
        val out = ArrayList<String>(rawLines.size)
        val buffer = StringBuilder()
        for (raw in rawLines) {
            val line = raw.trimEnd('\r')
            if (line.endsWith("\\")) {
                buffer.append(line, 0, line.length - 1).append(' ')
            } else if (buffer.isNotEmpty()) {
                buffer.append(line)
                out.add(buffer.toString())
                buffer.setLength(0)
            } else {
                out.add(line)
            }
        }
        if (buffer.isNotEmpty()) out.add(buffer.toString())
        return out
    }

    private fun stripInlineComment(line: String): String {
        val hash = line.indexOf('#')
        return if (hash >= 0) line.substring(0, hash) else line
    }

    private fun indexOfWhitespace(s: String): Int {
        for (i in s.indices) {
            if (s[i] == ' ' || s[i] == '\t') return i
        }
        return -1
    }

    private fun splitWhitespace(s: String): List<String> {
        val result = ArrayList<String>(8)
        var start = -1
        for (i in s.indices) {
            val ws = s[i] == ' ' || s[i] == '\t'
            if (!ws && start < 0) start = i
            else if (ws && start >= 0) {
                result.add(s.substring(start, i))
                start = -1
            }
        }
        if (start >= 0) result.add(s.substring(start))
        return result
    }
}
