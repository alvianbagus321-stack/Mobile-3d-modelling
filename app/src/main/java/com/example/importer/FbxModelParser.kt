package com.example.importer

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.Inflater
import kotlin.math.PI

/**
 * Native Kotlin offline FBX parser supporting both:
 * - FBX Binary (versions 7100–7700, 32-bit and 64-bit offsets, zlib-compressed array decoding via java.util.zip.Inflater)
 * - FBX ASCII (legacy / text exports)
 *
 * Reads Geometry (Vertices, PolygonVertexIndex with bitwise-NOT polygon end markers, Normals, UVs),
 * Model nodes (Lcl Translation/Rotation/Scaling), Materials, Connections (OO hierarchy),
 * UnitScaleFactor (cm -> m auto-conversion), and UpAxis detection.
 */
object FbxModelParser {

    data class ParseResult(
        val nodes: List<ImportedNode>,
        val sourceIsZUp: Boolean
    )

    private class FbxNode(
        val name: String,
        val props: List<Any> = emptyList(),
        val children: MutableList<FbxNode> = ArrayList()
    ) {
        fun child(name: String): FbxNode? = children.firstOrNull { it.name == name }
        fun childrenNamed(name: String): List<FbxNode> = children.filter { it.name == name }
    }

    fun parse(
        bundle: VirtualAssetBundle,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): ParseResult {
        val bytes = bundle.primaryBytes
        onProgress?.invoke(0.15f, "Membaca struktur FBX...")

        val rootNodes = if (bundle.primaryFormat == ModelFormat.FBX_BINARY || isBinaryFbx(bytes)) {
            parseBinaryTree(bytes, issues)
        } else {
            parseAsciiTree(String(bytes, StandardCharsets.UTF_8), issues)
        }

        if (rootNodes.isEmpty()) {
            issues.add(ImportIssue(ImportSeverity.WARNING, "FBX_EMPTY", "Tidak ada node FBX yang dapat dibaca."))
            return ParseResult(emptyList(), false)
        }

        // Parse GlobalSettings (UnitScaleFactor & UpAxis)
        var unitScaleCm = 1.0f // FBX default = 1 cm = 0.01 m
        var sourceIsZUp = false
        val globalSettings = rootNodes.firstOrNull { it.name == "GlobalSettings" }
        val gsProps = globalSettings?.child("Properties70") ?: globalSettings?.child("Properties60")
        if (gsProps != null) {
            for (p in gsProps.childrenNamed("P")) {
                val pName = p.props.getOrNull(0) as? String ?: continue
                when (pName) {
                    "UnitScaleFactor" -> {
                        val v = asDouble(p.props.lastOrNull())
                        if (v != null && v > 0.0) unitScaleCm = v.toFloat()
                    }
                    "UpAxis" -> {
                        val axis = asLong(p.props.lastOrNull())
                        if (axis == 2L) sourceIsZUp = true
                    }
                }
            }
        }
        val metersPerUnit = (unitScaleCm * 0.01f).coerceIn(1e-5f, 100f)

        onProgress?.invoke(0.45f, "Mengekstrak geometri & material FBX...")
        val objectsNode = rootNodes.firstOrNull { it.name == "Objects" }
        val connectionsNode = rootNodes.firstOrNull { it.name == "Connections" }

        val geometries = LinkedHashMap<Long, ImportedMeshData>()
        val models = LinkedHashMap<Long, FbxModelInfo>()
        val materials = LinkedHashMap<Long, ImportedMaterial>()

        if (objectsNode != null) {
            for (obj in objectsNode.children) {
                when (obj.name) {
                    "Geometry" -> {
                        val id = asLong(obj.props.getOrNull(0)) ?: continue
                        val rawName = cleanFbxName(obj.props.getOrNull(1) as? String ?: "FbxGeo_$id")
                        val mesh = parseGeometryNode(obj, rawName, metersPerUnit)
                        if (mesh != null) geometries[id] = mesh
                    }
                    "Model" -> {
                        val id = asLong(obj.props.getOrNull(0)) ?: continue
                        val rawName = cleanFbxName(obj.props.getOrNull(1) as? String ?: "FbxModel_$id")
                        models[id] = parseModelInfo(obj, id, rawName, metersPerUnit)
                    }
                    "Material" -> {
                        val id = asLong(obj.props.getOrNull(0)) ?: continue
                        val rawName = cleanFbxName(obj.props.getOrNull(1) as? String ?: "FbxMat_$id")
                        materials[id] = parseMaterialNode(obj, rawName)
                    }
                }
            }
        }

        // Parse OO Connections (childId -> parentId)
        val modelToGeo = HashMap<Long, Long>()
        val modelToMat = HashMap<Long, Long>()
        val modelParent = HashMap<Long, Long>()

        if (connectionsNode != null) {
            for (c in connectionsNode.childrenNamed("C")) {
                val cType = c.props.getOrNull(0) as? String ?: continue
                if (cType != "OO") continue
                val childId = asLong(c.props.getOrNull(1)) ?: continue
                val parentId = asLong(c.props.getOrNull(2)) ?: continue

                when {
                    geometries.containsKey(childId) && models.containsKey(parentId) ->
                        modelToGeo[parentId] = childId
                    materials.containsKey(childId) && models.containsKey(parentId) ->
                        modelToMat.putIfAbsent(parentId, childId)
                    models.containsKey(childId) && models.containsKey(parentId) ->
                        modelParent[childId] = parentId
                }
            }
        }

        onProgress?.invoke(0.75f, "Menyusun hierarki scene FBX...")
        val outNodes = ArrayList<ImportedNode>()
        val usedGeoIds = HashSet<Long>()

        for ((modelId, info) in models) {
            val geoId = modelToGeo[modelId]
            val geo = geoId?.let { geometries[it] }
            if (geoId != null) usedGeoIds.add(geoId)
            val mat = modelToMat[modelId]?.let { materials[it] }
            val finalMesh = if (geo != null && mat != null) geo.copy(material = mat) else geo
            val parentId = modelParent[modelId]

            outNodes.add(
                ImportedNode(
                    nodeId = "fbx_node_$modelId",
                    name = info.name,
                    parentNodeId = parentId?.let { "fbx_node_$it" },
                    position = info.translation,
                    rotationEuler = info.rotationRad,
                    scale = info.scale,
                    mesh = finalMesh
                )
            )
        }

        // Include any standalone geometry not connected to a Model node
        var orphanIdx = 0
        for ((geoId, geo) in geometries) {
            if (geoId !in usedGeoIds) {
                outNodes.add(
                    ImportedNode(
                        nodeId = "fbx_geo_${orphanIdx++}",
                        name = geo.name,
                        mesh = geo
                    )
                )
            }
        }

        issues.add(
            ImportIssue(
                ImportSeverity.INFO,
                "FBX_SCALE_APPLIED",
                "FBX dimuat dengan faktor unit ${"%.4f".format(metersPerUnit)} m/unit (${geometries.size} geometri, ${models.size} node)."
            )
        )

        return ParseResult(nodes = outNodes, sourceIsZUp = sourceIsZUp)
    }

    private data class FbxModelInfo(
        val id: Long,
        val name: String,
        val translation: FloatArray,
        val rotationRad: FloatArray,
        val scale: FloatArray
    )

    private fun parseModelInfo(node: FbxNode, id: Long, name: String, metersPerUnit: Float): FbxModelInfo {
        var tx = 0f; var ty = 0f; var tz = 0f
        var rx = 0f; var ry = 0f; var rz = 0f
        var sx = 1f; var sy = 1f; var sz = 1f
        val degToRad = (PI / 180.0).toFloat()

        val props70 = node.child("Properties70") ?: node.child("Properties60")
        if (props70 != null) {
            for (p in props70.childrenNamed("P")) {
                val pName = p.props.getOrNull(0) as? String ?: continue
                val n = p.props.size
                if (n < 3) continue
                val x = asDouble(p.props[n - 3])?.toFloat() ?: continue
                val y = asDouble(p.props[n - 2])?.toFloat() ?: continue
                val z = asDouble(p.props[n - 1])?.toFloat() ?: continue
                when (pName) {
                    "Lcl Translation" -> { tx = x * metersPerUnit; ty = y * metersPerUnit; tz = z * metersPerUnit }
                    "Lcl Rotation" -> { rx = x * degToRad; ry = y * degToRad; rz = z * degToRad }
                    "Lcl Scaling" -> { sx = x; sy = y; sz = z }
                }
            }
        }
        return FbxModelInfo(id, name, floatArrayOf(tx, ty, tz), floatArrayOf(rx, ry, rz), floatArrayOf(sx, sy, sz))
    }

    private fun parseMaterialNode(node: FbxNode, name: String): ImportedMaterial {
        var dr = 0.8f; var dg = 0.8f; var db = 0.8f
        var er = 0f; var eg = 0f; var eb = 0f
        var opacity = 1f
        var roughness = 0.5f
        var metallic = 0f

        val props70 = node.child("Properties70") ?: node.child("Properties60")
        if (props70 != null) {
            for (p in props70.childrenNamed("P")) {
                val pName = p.props.getOrNull(0) as? String ?: continue
                val n = p.props.size
                when (pName) {
                    "DiffuseColor", "Diffuse" -> if (n >= 3) {
                        dr = (asDouble(p.props[n - 3]) ?: 0.8).toFloat()
                        dg = (asDouble(p.props[n - 2]) ?: 0.8).toFloat()
                        db = (asDouble(p.props[n - 1]) ?: 0.8).toFloat()
                    }
                    "EmissiveColor", "Emissive" -> if (n >= 3) {
                        er = (asDouble(p.props[n - 3]) ?: 0.0).toFloat()
                        eg = (asDouble(p.props[n - 2]) ?: 0.0).toFloat()
                        eb = (asDouble(p.props[n - 1]) ?: 0.0).toFloat()
                    }
                    "TransparencyFactor" -> {
                        val tf = (asDouble(p.props.lastOrNull()) ?: 0.0).toFloat()
                        if (tf in 0.001f..1f) opacity = (1f - tf).coerceIn(0f, 1f)
                    }
                    "Opacity" -> {
                        val op = (asDouble(p.props.lastOrNull()) ?: 1.0).toFloat()
                        opacity = op.coerceIn(0f, 1f)
                    }
                    "ShininessExponent", "Shininess" -> {
                        val sh = (asDouble(p.props.lastOrNull()) ?: 20.0).toFloat()
                        roughness = (1f - (sh.coerceIn(0f, 100f) / 100f) * 0.85f).coerceIn(0.08f, 0.95f)
                    }
                    "ReflectionFactor", "Metallic" -> {
                        metallic = (asDouble(p.props.lastOrNull()) ?: 0.0).toFloat().coerceIn(0f, 1f)
                    }
                }
            }
        }
        val hasEmissive = er > 0.001f || eg > 0.001f || eb > 0.001f
        return ImportedMaterial(
            name = name,
            baseColorHex = rgbFloatToHex(dr, dg, db),
            metallic = metallic,
            roughness = roughness,
            opacity = opacity,
            transparent = opacity < 0.995f,
            emissiveHex = rgbFloatToHex(er, eg, eb),
            emissiveIntensity = if (hasEmissive) 1f else 0f
        )
    }

    private fun parseGeometryNode(node: FbxNode, name: String, metersPerUnit: Float): ImportedMeshData? {
        val rawVerts = extractFloatArray(node.child("Vertices")) ?: return null
        val rawPolyIdx = extractIntArray(node.child("PolygonVertexIndex")) ?: return null
        if (rawVerts.size < 9 || rawPolyIdx.size < 3) return null

        val scaledVerts = FloatArray(rawVerts.size) { i -> rawVerts[i] * metersPerUnit }
        val vertCount = scaledVerts.size / 3

        val indices = ArrayList<Int>(rawPolyIdx.size * 2)
        val polyFaces = ArrayList<IntArray>()
        val currentPoly = ArrayList<Int>(8)

        for (rawIdx in rawPolyIdx) {
            val isEnd = rawIdx < 0
            val idx = if (isEnd) rawIdx.inv() else rawIdx
            if (idx in 0 until vertCount) {
                currentPoly.add(idx)
            }
            if (isEnd) {
                if (currentPoly.size >= 3) {
                    val poly = currentPoly.toIntArray()
                    polyFaces.add(poly)
                    val tris = EarClipTriangulator.triangulate(poly, scaledVerts)
                    for (t in tris) indices.add(t)
                }
                currentPoly.clear()
            }
        }

        if (indices.size < 3) return null

        // Extract per-control-point UVs if directly mapped
        var uvs: FloatArray? = null
        val uvLayer = node.child("LayerElementUV")
        if (uvLayer != null) {
            val mappingType = uvLayer.child("MappingInformationType")?.props?.firstOrNull() as? String
            val rawUv = extractFloatArray(uvLayer.child("UV"))
            if (rawUv != null && mappingType == "ByVertice" && rawUv.size == vertCount * 2) {
                uvs = rawUv
            }
        }

        return ImportedMeshData(
            name = name,
            positions = scaledVerts,
            normals = null, // Computed cleanly by MeshSanitizer
            uvs = uvs,
            indices = indices.toIntArray(),
            polygonFaces = polyFaces,
            material = ImportedMaterial(name = "${name}_Material")
        )
    }

    // ---- FBX Binary Reader (v7100 - v7700) ----

    private fun isBinaryFbx(bytes: ByteArray): Boolean {
        if (bytes.size < 27) return false
        return String(bytes, 0, 18, StandardCharsets.US_ASCII) == "Kaydara FBX Binary"
    }

    private fun parseBinaryTree(bytes: ByteArray, issues: MutableList<ImportIssue>): List<FbxNode> {
        if (bytes.size < 27) return emptyList()
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val version = bb.getInt(23)
        val is64Bit = version >= 7500
        val nodes = ArrayList<FbxNode>()
        var cursor = 27

        while (cursor < bytes.size) {
            val (node, nextOffset) = readBinaryNode(bytes, bb, cursor, is64Bit, issues)
            if (node == null || nextOffset <= cursor) break
            nodes.add(node)
            cursor = nextOffset
        }
        return nodes
    }

    private fun readBinaryNode(
        bytes: ByteArray,
        bb: ByteBuffer,
        offset: Int,
        is64Bit: Boolean,
        issues: MutableList<ImportIssue>
    ): Pair<FbxNode?, Int> {
        val headerSize = if (is64Bit) 25 else 13
        if (offset + headerSize > bytes.size) return null to offset

        val endOffset: Long
        val numProperties: Long
        val propertyListLen: Long
        val nameLen: Int
        var cur = offset

        if (is64Bit) {
            endOffset = bb.getLong(cur); cur += 8
            numProperties = bb.getLong(cur); cur += 8
            propertyListLen = bb.getLong(cur); cur += 8
            nameLen = bb.get(cur).toInt() and 0xFF; cur += 1
        } else {
            endOffset = bb.getInt(cur).toLong() and 0xFFFFFFFFL; cur += 4
            numProperties = bb.getInt(cur).toLong() and 0xFFFFFFFFL; cur += 4
            propertyListLen = bb.getInt(cur).toLong() and 0xFFFFFFFFL; cur += 4
            nameLen = bb.get(cur).toInt() and 0xFF; cur += 1
        }

        // Null sentinel node marks end of children list
        if (endOffset == 0L && numProperties == 0L && propertyListLen == 0L && nameLen == 0) {
            return null to cur
        }
        if (cur + nameLen > bytes.size || endOffset > bytes.size) {
            return null to bytes.size
        }

        val name = String(bytes, cur, nameLen, StandardCharsets.UTF_8)
        cur += nameLen

        val props = ArrayList<Any>(numProperties.toInt().coerceIn(0, 128))
        val propsEnd = (cur + propertyListLen).toInt().coerceAtMost(bytes.size)
        for (i in 0 until numProperties.toInt().coerceAtLeast(0)) {
            if (cur >= propsEnd) break
            val (propVal, nextCur) = readBinaryProperty(bytes, bb, cur, issues)
            if (propVal != null) props.add(propVal)
            if (nextCur <= cur) break
            cur = nextCur
        }
        cur = propsEnd

        val children = ArrayList<FbxNode>()
        val nullSentinelSize = if (is64Bit) 25 else 13
        val endInt = endOffset.toInt()
        while (cur + nullSentinelSize <= endInt) {
            val (child, nextOffset) = readBinaryNode(bytes, bb, cur, is64Bit, issues)
            if (child == null) {
                cur = endInt
                break
            }
            children.add(child)
            if (nextOffset <= cur) break
            cur = nextOffset
        }

        return FbxNode(name, props, children) to endInt
    }

    private fun readBinaryProperty(
        bytes: ByteArray,
        bb: ByteBuffer,
        offset: Int,
        issues: MutableList<ImportIssue>
    ): Pair<Any?, Int> {
        if (offset >= bytes.size) return null to offset
        val typeCode = bytes[offset].toInt().toChar()
        var cur = offset + 1
        return when (typeCode) {
            'Y' -> if (cur + 2 <= bytes.size) bb.getShort(cur).toInt() to (cur + 2) else null to bytes.size
            'C' -> if (cur + 1 <= bytes.size) (bytes[cur].toInt() != 0) to (cur + 1) else null to bytes.size
            'I' -> if (cur + 4 <= bytes.size) bb.getInt(cur) to (cur + 4) else null to bytes.size
            'F' -> if (cur + 4 <= bytes.size) bb.getFloat(cur) to (cur + 4) else null to bytes.size
            'D' -> if (cur + 8 <= bytes.size) bb.getDouble(cur) to (cur + 8) else null to bytes.size
            'L' -> if (cur + 8 <= bytes.size) bb.getLong(cur) to (cur + 8) else null to bytes.size
            'S', 'R' -> {
                if (cur + 4 > bytes.size) return null to bytes.size
                val len = bb.getInt(cur).coerceAtLeast(0)
                cur += 4
                if (cur + len > bytes.size) return null to bytes.size
                val value: Any = if (typeCode == 'S') {
                    String(bytes, cur, len, StandardCharsets.UTF_8)
                } else {
                    bytes.copyOfRange(cur, cur + len)
                }
                value to (cur + len)
            }
            'f', 'd', 'i', 'l', 'b' -> {
                if (cur + 12 > bytes.size) return null to bytes.size
                val arrayLen = bb.getInt(cur)
                val encoding = bb.getInt(cur + 4)
                val compLen = bb.getInt(cur + 8)
                cur += 12
                if (compLen < 0 || cur + compLen > bytes.size) return null to bytes.size

                val elemBytes = when (typeCode) {
                    'd', 'l' -> 8
                    'f', 'i' -> 4
                    else -> 1
                }
                val expectedBytes = arrayLen * elemBytes
                val rawData = if (encoding == 1) {
                    inflateZlib(bytes, cur, compLen, expectedBytes, issues)
                } else {
                    bytes.copyOfRange(cur, cur + compLen)
                }
                val nextCur = cur + compLen
                if (rawData == null) return null to nextCur
                val arrBb = ByteBuffer.wrap(rawData).order(ByteOrder.LITTLE_ENDIAN)
                val decoded: Any = when (typeCode) {
                    'd' -> DoubleArray(minOf(arrayLen, rawData.size / 8)) { idx -> arrBb.getDouble(idx * 8) }
                    'f' -> FloatArray(minOf(arrayLen, rawData.size / 4)) { idx -> arrBb.getFloat(idx * 4) }
                    'i' -> IntArray(minOf(arrayLen, rawData.size / 4)) { idx -> arrBb.getInt(idx * 4) }
                    'l' -> LongArray(minOf(arrayLen, rawData.size / 8)) { idx -> arrBb.getLong(idx * 8) }
                    else -> rawData
                }
                decoded to nextCur
            }
            else -> null to bytes.size
        }
    }

    private fun inflateZlib(
        src: ByteArray,
        offset: Int,
        length: Int,
        expectedSize: Int,
        issues: MutableList<ImportIssue>
    ): ByteArray? {
        if (expectedSize <= 0 || expectedSize > 128 * 1024 * 1024) return null
        val inflater = Inflater()
        return try {
            inflater.setInput(src, offset, length)
            val out = ByteArray(expectedSize)
            var total = 0
            while (!inflater.finished() && total < expectedSize) {
                val n = inflater.inflate(out, total, expectedSize - total)
                if (n == 0) {
                    if (inflater.needsInput() || inflater.needsDictionary()) break
                }
                total += n
            }
            if (total == expectedSize) out else out.copyOf(total)
        } catch (t: Throwable) {
            issues.add(
                ImportIssue(
                    ImportSeverity.WARNING,
                    "FBX_ZLIB_ERROR",
                    "Gagal mendekompresi array zlib FBX: ${t.message}"
                )
            )
            null
        } finally {
            inflater.end()
        }
    }

    // ---- Lightweight FBX ASCII Parser ----

    private fun parseAsciiTree(text: String, issues: MutableList<ImportIssue>): List<FbxNode> {
        val stack = ArrayDeque<FbxNode>()
        val roots = ArrayList<FbxNode>()
        val lines = text.lineSequence().iterator()

        while (lines.hasNext()) {
            val raw = lines.next().trim()
            if (raw.isEmpty() || raw.startsWith(";")) continue
            if (raw == "}") {
                if (stack.isNotEmpty()) stack.removeLast()
                continue
            }
            val colonIdx = raw.indexOf(':')
            if (colonIdx <= 0) continue
            val name = raw.substring(0, colonIdx).trim()
            var rest = raw.substring(colonIdx + 1).trim()
            val opensBlock = rest.endsWith("{")
            if (opensBlock) rest = rest.dropLast(1).trim()

            // Handle array notation: Vertices: *24 { a: 0,1,2,... }
            if (name == "a" && stack.isNotEmpty()) {
                val parent = stack.last()
                val nums = ArrayList<Double>()
                parseAsciiNumberList(rest, nums)
                // Consume continuation lines if comma-terminated
                while (rest.endsWith(",") && lines.hasNext()) {
                    rest = lines.next().trim()
                    if (rest == "}") {
                        stack.removeLast()
                        break
                    }
                    parseAsciiNumberList(rest.trimEnd('}'), nums)
                    if (rest.endsWith("}")) {
                        stack.removeLast()
                        break
                    }
                }
                val arrProp: Any = if (parent.name == "PolygonVertexIndex") {
                    IntArray(nums.size) { nums[it].toInt() }
                } else {
                    DoubleArray(nums.size) { nums[it] }
                }
                val updated = FbxNode(parent.name, listOf(arrProp), parent.children)
                stack.removeLast()
                if (stack.isNotEmpty()) {
                    val gp = stack.last()
                    val idx = gp.children.indexOf(parent)
                    if (idx >= 0) gp.children[idx] = updated
                } else {
                    val idx = roots.indexOf(parent)
                    if (idx >= 0) roots[idx] = updated
                }
                stack.addLast(updated)
                continue
            }

            val props = parseAsciiProps(rest)
            val node = FbxNode(name, props)
            if (stack.isNotEmpty()) stack.last().children.add(node) else roots.add(node)
            if (opensBlock) stack.addLast(node)
        }
        return roots
    }

    private fun parseAsciiNumberList(line: String, out: MutableList<Double>) {
        for (tok in line.split(',')) {
            val v = tok.trim().toDoubleOrNull() ?: continue
            out.add(v)
        }
    }

    private fun parseAsciiProps(rest: String): List<Any> {
        if (rest.isEmpty() || rest.startsWith("*")) return emptyList()
        val result = ArrayList<Any>()
        val token = StringBuilder()
        var inQuote = false
        for (ch in rest) {
            when {
                ch == '"' -> inQuote = !inQuote
                ch == ',' && !inQuote -> {
                    val s = token.toString().trim()
                    if (s.isNotEmpty()) result.add(parseAsciiScalar(s))
                    token.setLength(0)
                }
                else -> token.append(ch)
            }
        }
        val last = token.toString().trim()
        if (last.isNotEmpty()) result.add(parseAsciiScalar(last))
        return result
    }

    private fun parseAsciiScalar(s: String): Any {
        s.toLongOrNull()?.let { return it }
        s.toDoubleOrNull()?.let { return it }
        return s
    }

    private fun extractFloatArray(node: FbxNode?): FloatArray? {
        val p = node?.props?.firstOrNull() ?: return null
        return when (p) {
            is FloatArray -> p
            is DoubleArray -> FloatArray(p.size) { p[it].toFloat() }
            is IntArray -> FloatArray(p.size) { p[it].toFloat() }
            else -> null
        }
    }

    private fun extractIntArray(node: FbxNode?): IntArray? {
        val p = node?.props?.firstOrNull() ?: return null
        return when (p) {
            is IntArray -> p
            is LongArray -> IntArray(p.size) { p[it].toInt() }
            is DoubleArray -> IntArray(p.size) { p[it].toInt() }
            else -> null
        }
    }

    private fun cleanFbxName(raw: String): String {
        val beforeNull = raw.substringBefore('\u0000')
        val afterColon = beforeNull.substringAfter("::", beforeNull)
        return afterColon.ifBlank { "FbxObject" }
    }

    private fun asLong(v: Any?): Long? = when (v) {
        is Long -> v
        is Int -> v.toLong()
        is Short -> v.toLong()
        is Double -> v.toLong()
        is Float -> v.toLong()
        is String -> v.toLongOrNull()
        else -> null
    }

    private fun asDouble(v: Any?): Double? = when (v) {
        is Double -> v
        is Float -> v.toDouble()
        is Long -> v.toDouble()
        is Int -> v.toDouble()
        is Short -> v.toDouble()
        is String -> v.toDoubleOrNull()
        else -> null
    }
}
