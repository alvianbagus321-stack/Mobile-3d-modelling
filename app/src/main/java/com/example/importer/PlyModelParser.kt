package com.example.importer

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Native Kotlin offline Stanford PLY parser supporting ASCII, binary_little_endian, and binary_big_endian.
 * Reads positions (x, y, z), normals (nx, ny, nz), UVs (s/u, t/v), vertex colors (red/green/blue),
 * and faces (tri/quad/N-gons triangulated via Ear-Clipping).
 */
object PlyModelParser {

    private data class PlyProperty(
        val name: String,
        val isList: Boolean,
        val countType: String = "",
        val valueType: String
    )

    private data class PlyElement(
        val name: String,
        val count: Int,
        val properties: MutableList<PlyProperty> = ArrayList()
    )

    fun parse(
        bundle: VirtualAssetBundle,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): List<ImportedNode> {
        val bytes = bundle.primaryBytes
        val baseName = bundle.primaryEntryPath
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .ifBlank { "ImportedPLY" }

        onProgress?.invoke(0.15f, "Membaca header PLY...")
        val headerEndOffset = findHeaderEndOffset(bytes)
        if (headerEndOffset < 0) {
            issues.add(ImportIssue(ImportSeverity.ERROR, "PLY_INVALID_HEADER", "Header 'end_header' tidak ditemukan di file PLY."))
            return emptyList()
        }

        val headerText = String(bytes, 0, headerEndOffset, StandardCharsets.US_ASCII)
        var format = "ascii"
        val elements = ArrayList<PlyElement>()
        var currentElement: PlyElement? = null

        for (rawLine in headerText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("comment")) continue
            val parts = line.split(Regex("\\s+"))
            when (parts[0]) {
                "format" -> if (parts.size >= 2) format = parts[1].lowercase()
                "element" -> if (parts.size >= 3) {
                    val elem = PlyElement(parts[1].lowercase(), parts[2].toIntOrNull() ?: 0)
                    elements.add(elem)
                    currentElement = elem
                }
                "property" -> {
                    val elem = currentElement ?: continue
                    if (parts.size >= 5 && parts[1] == "list") {
                        elem.properties.add(PlyProperty(parts[4].lowercase(), true, parts[2].lowercase(), parts[3].lowercase()))
                    } else if (parts.size >= 3) {
                        elem.properties.add(PlyProperty(parts[2].lowercase(), false, valueType = parts[1].lowercase()))
                    }
                }
            }
        }

        val vertexElem = elements.firstOrNull { it.name == "vertex" }
        val faceElem = elements.firstOrNull { it.name == "face" }
        if (vertexElem == null || vertexElem.count <= 0) {
            issues.add(ImportIssue(ImportSeverity.WARNING, "PLY_NO_VERTICES", "File PLY tidak memiliki elemen vertex."))
            return emptyList()
        }

        val mesh = when (format) {
            "ascii" -> parseAsciiBody(bytes, headerEndOffset, baseName, elements, vertexElem, faceElem, onProgress)
            "binary_little_endian" -> parseBinaryBody(bytes, headerEndOffset, ByteOrder.LITTLE_ENDIAN, baseName, elements, vertexElem, faceElem, onProgress)
            "binary_big_endian" -> parseBinaryBody(bytes, headerEndOffset, ByteOrder.BIG_ENDIAN, baseName, elements, vertexElem, faceElem, onProgress)
            else -> {
                issues.add(ImportIssue(ImportSeverity.ERROR, "PLY_UNSUPPORTED_FORMAT", "Format PLY tidak didukung: $format"))
                null
            }
        }

        return if (mesh != null) {
            listOf(ImportedNode(nodeId = "ply_node_0", name = mesh.name, mesh = mesh))
        } else {
            emptyList()
        }
    }

    private fun parseAsciiBody(
        bytes: ByteArray,
        bodyOffset: Int,
        name: String,
        elements: List<PlyElement>,
        vertexElem: PlyElement,
        faceElem: PlyElement?,
        onProgress: ImportProgressCallback?
    ): ImportedMeshData? {
        val bodyText = String(bytes, bodyOffset, bytes.size - bodyOffset, StandardCharsets.UTF_8)
        val lines = bodyText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.iterator()

        val vCount = vertexElem.count
        val positions = FloatArray(vCount * 3)
        val hasNormals = vertexElem.properties.any { it.name == "nx" }
        val hasColors = vertexElem.properties.any { it.name == "red" || it.name == "r" }
        val hasUvs = vertexElem.properties.any { it.name == "s" || it.name == "u" || it.name == "texture_u" }

        val normals = if (hasNormals) FloatArray(vCount * 3) else null
        val colors = if (hasColors) FloatArray(vCount * 3) else null
        val uvs = if (hasUvs) FloatArray(vCount * 2) else null

        val indices = ArrayList<Int>()
        val polyFaces = ArrayList<IntArray>()

        for (elem in elements) {
            when (elem.name) {
                "vertex" -> {
                    onProgress?.invoke(0.35f, "Membaca vertex PLY ($vCount)...")
                    for (i in 0 until elem.count) {
                        if (!lines.hasNext()) break
                        val toks = lines.next().split(Regex("\\s+"))
                        for ((pIdx, prop) in elem.properties.withIndex()) {
                            val raw = toks.getOrNull(pIdx)?.toFloatOrNull() ?: continue
                            assignVertexProp(prop, raw, i, positions, normals, colors, uvs)
                        }
                    }
                }
                "face" -> {
                    onProgress?.invoke(0.65f, "Membaca face PLY (${elem.count})...")
                    for (i in 0 until elem.count) {
                        if (!lines.hasNext()) break
                        val toks = lines.next().split(Regex("\\s+"))
                        val polyCount = toks.firstOrNull()?.toIntOrNull() ?: continue
                        if (polyCount < 3 || toks.size < 1 + polyCount) continue
                        val poly = IntArray(polyCount) { k -> toks[1 + k].toIntOrNull() ?: 0 }
                        polyFaces.add(poly)
                        val tris = EarClipTriangulator.triangulate(poly, positions)
                        for (t in tris) indices.add(t)
                    }
                }
                else -> {
                    repeat(elem.count) { if (lines.hasNext()) lines.next() }
                }
            }
        }

        if (indices.size < 3) return null
        return ImportedMeshData(
            name = name,
            positions = positions,
            normals = normals,
            uvs = uvs,
            colors = colors,
            indices = indices.toIntArray(),
            polygonFaces = polyFaces,
            material = ImportedMaterial(name = "${name}_Material")
        )
    }

    private fun parseBinaryBody(
        bytes: ByteArray,
        bodyOffset: Int,
        order: ByteOrder,
        name: String,
        elements: List<PlyElement>,
        vertexElem: PlyElement,
        faceElem: PlyElement?,
        onProgress: ImportProgressCallback?
    ): ImportedMeshData? {
        val bb = ByteBuffer.wrap(bytes).order(order)
        var cursor = bodyOffset

        val vCount = vertexElem.count
        val positions = FloatArray(vCount * 3)
        val hasNormals = vertexElem.properties.any { it.name == "nx" }
        val hasColors = vertexElem.properties.any { it.name == "red" || it.name == "r" }
        val hasUvs = vertexElem.properties.any { it.name == "s" || it.name == "u" || it.name == "texture_u" }

        val normals = if (hasNormals) FloatArray(vCount * 3) else null
        val colors = if (hasColors) FloatArray(vCount * 3) else null
        val uvs = if (hasUvs) FloatArray(vCount * 2) else null

        val indices = ArrayList<Int>()
        val polyFaces = ArrayList<IntArray>()

        fun readScalar(type: String): Double {
            if (cursor >= bytes.size) return 0.0
            return when (type) {
                "char", "int8" -> bb.get(cursor++).toDouble()
                "uchar", "uint8" -> (bb.get(cursor++).toInt() and 0xFF).toDouble()
                "short", "int16" -> { val v = bb.getShort(cursor).toDouble(); cursor += 2; v }
                "ushort", "uint16" -> { val v = (bb.getShort(cursor).toInt() and 0xFFFF).toDouble(); cursor += 2; v }
                "int", "int32" -> { val v = bb.getInt(cursor).toDouble(); cursor += 4; v }
                "uint", "uint32" -> { val v = (bb.getInt(cursor).toLong() and 0xFFFFFFFFL).toDouble(); cursor += 4; v }
                "float", "float32" -> { val v = bb.getFloat(cursor).toDouble(); cursor += 4; v }
                "double", "float64" -> { val v = bb.getDouble(cursor); cursor += 8; v }
                else -> 0.0
            }
        }

        for (elem in elements) {
            when (elem.name) {
                "vertex" -> {
                    onProgress?.invoke(0.35f, "Membaca vertex biner PLY ($vCount)...")
                    for (i in 0 until elem.count) {
                        for (prop in elem.properties) {
                            if (prop.isList) {
                                val c = readScalar(prop.countType).toInt().coerceAtLeast(0)
                                repeat(c) { readScalar(prop.valueType) }
                            } else {
                                val v = readScalar(prop.valueType).toFloat()
                                assignVertexProp(prop, v, i, positions, normals, colors, uvs)
                            }
                        }
                    }
                }
                "face" -> {
                    onProgress?.invoke(0.65f, "Membaca face biner PLY (${elem.count})...")
                    for (i in 0 until elem.count) {
                        for (prop in elem.properties) {
                            if (prop.isList) {
                                val polyCount = readScalar(prop.countType).toInt().coerceIn(0, 1024)
                                val poly = IntArray(polyCount) { readScalar(prop.valueType).toInt() }
                                if ((prop.name == "vertex_indices" || prop.name == "vertex_index") && polyCount >= 3) {
                                    polyFaces.add(poly)
                                    val tris = EarClipTriangulator.triangulate(poly, positions)
                                    for (t in tris) indices.add(t)
                                }
                            } else {
                                readScalar(prop.valueType)
                            }
                        }
                    }
                }
                else -> {
                    for (i in 0 until elem.count) {
                        for (prop in elem.properties) {
                            if (prop.isList) {
                                val c = readScalar(prop.countType).toInt().coerceAtLeast(0)
                                repeat(c) { readScalar(prop.valueType) }
                            } else {
                                readScalar(prop.valueType)
                            }
                        }
                    }
                }
            }
        }

        if (indices.size < 3) return null
        return ImportedMeshData(
            name = name,
            positions = positions,
            normals = normals,
            uvs = uvs,
            colors = colors,
            indices = indices.toIntArray(),
            polygonFaces = polyFaces,
            material = ImportedMaterial(name = "${name}_Material")
        )
    }

    private fun assignVertexProp(
        prop: PlyProperty,
        raw: Float,
        vIdx: Int,
        positions: FloatArray,
        normals: FloatArray?,
        colors: FloatArray?,
        uvs: FloatArray?
    ) {
        val isIntColor = prop.valueType in setOf("uchar", "uint8", "char", "int8")
        val colorVal = if (isIntColor || raw > 1.01f) (raw / 255f).coerceIn(0f, 1f) else raw.coerceIn(0f, 1f)
        when (prop.name) {
            "x" -> positions[vIdx * 3] = raw
            "y" -> positions[vIdx * 3 + 1] = raw
            "z" -> positions[vIdx * 3 + 2] = raw
            "nx" -> normals?.set(vIdx * 3, raw)
            "ny" -> normals?.set(vIdx * 3 + 1, raw)
            "nz" -> normals?.set(vIdx * 3 + 2, raw)
            "red", "r" -> colors?.set(vIdx * 3, colorVal)
            "green", "g" -> colors?.set(vIdx * 3 + 1, colorVal)
            "blue", "b" -> colors?.set(vIdx * 3 + 2, colorVal)
            "s", "u", "texture_u" -> uvs?.set(vIdx * 2, raw)
            "t", "v", "texture_v" -> uvs?.set(vIdx * 2 + 1, raw)
        }
    }

    private fun findHeaderEndOffset(bytes: ByteArray): Int {
        val marker = "end_header".toByteArray(StandardCharsets.US_ASCII)
        val searchLimit = minOf(bytes.size, 65536)
        for (i in 0..(searchLimit - marker.size)) {
            var matched = true
            for (j in marker.indices) {
                if (bytes[i + j] != marker[j]) {
                    matched = false
                    break
                }
            }
            if (matched) {
                var end = i + marker.size
                if (end < bytes.size && bytes[end] == '\r'.code.toByte()) end++
                if (end < bytes.size && bytes[end] == '\n'.code.toByte()) end++
                return end
            }
        }
        return -1
    }
}
