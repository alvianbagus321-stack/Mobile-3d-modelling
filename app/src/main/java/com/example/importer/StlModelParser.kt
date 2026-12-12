package com.example.importer

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import kotlin.math.roundToLong

/**
 * Binary & ASCII STL parser with:
 * - Anti-trap header verification (84 + triCount * 50 == fileSize overrides "solid " prefix)
 * - Epsilon spatial-hash vertex welding so imported STL meshes are watertight & editable
 */
object StlModelParser {

    fun parse(
        bundle: VirtualAssetBundle,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): List<ImportedNode> {
        val bytes = bundle.primaryBytes
        val baseName = bundle.primaryEntryPath
            .substringAfterLast('/')
            .substringBeforeLast('.')
            .ifBlank { "ImportedSTL" }

        val isBinary = ImportSourceResolver.isBinaryStl(bytes) || bundle.primaryFormat == ModelFormat.STL_BINARY
        val mesh = if (isBinary) {
            parseBinary(bytes, baseName, issues, onProgress)
        } else {
            parseAscii(bytes, baseName, issues, onProgress)
        }

        return if (mesh != null) {
            listOf(ImportedNode(nodeId = "stl_node_0", name = mesh.name, mesh = mesh))
        } else {
            emptyList()
        }
    }

    private fun parseBinary(
        bytes: ByteArray,
        name: String,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback?
    ): ImportedMeshData? {
        if (bytes.size < 84) {
            issues.add(ImportIssue(ImportSeverity.ERROR, "STL_TRUNCATED", "File STL biner terlalu pendek (< 84 byte)."))
            return null
        }

        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val headerPreview = String(bytes, 0, minOf(80, bytes.size), StandardCharsets.US_ASCII)
        val triCount = bb.getInt(80)
        val maxPossibleTris = (bytes.size - 84) / 50
        val actualTriCount = triCount.coerceIn(0, maxPossibleTris)

        if (headerPreview.trimStart().startsWith("solid", ignoreCase = true)) {
            issues.add(
                ImportIssue(
                    ImportSeverity.INFO,
                    "STL_BINARY_HEADER_TRAP_AVOIDED",
                    "Header STL dimulai dengan 'solid' tetapi terverifikasi sebagai Binary STL ($actualTriCount segitiga)."
                )
            )
        }

        if (actualTriCount <= 0) return null

        val welder = VertexWelder(epsilon = 1e-4f, expectedVertices = actualTriCount)
        val indices = IntArray(actualTriCount * 3)
        var outTri = 0

        for (i in 0 until actualTriCount) {
            if (i % 10000 == 0) {
                onProgress?.invoke(0.15f + 0.65f * (i.toFloat() / actualTriCount), "Membaca STL biner ($i/$actualTriCount)...")
            }
            val offset = 84 + i * 50
            // Skip 12-byte facet normal (we recompute clean normals after welding)
            val v1x = bb.getFloat(offset + 12)
            val v1y = bb.getFloat(offset + 16)
            val v1z = bb.getFloat(offset + 20)
            val v2x = bb.getFloat(offset + 24)
            val v2y = bb.getFloat(offset + 28)
            val v2z = bb.getFloat(offset + 32)
            val v3x = bb.getFloat(offset + 36)
            val v3y = bb.getFloat(offset + 40)
            val v3z = bb.getFloat(offset + 44)

            val i1 = welder.getOrAdd(v1x, v1y, v1z)
            val i2 = welder.getOrAdd(v2x, v2y, v2z)
            val i3 = welder.getOrAdd(v3x, v3y, v3z)
            if (i1 != i2 && i2 != i3 && i3 != i1) {
                indices[outTri * 3] = i1
                indices[outTri * 3 + 1] = i2
                indices[outTri * 3 + 2] = i3
                outTri++
            }
        }

        val finalIndices = if (outTri == actualTriCount) indices else indices.copyOf(outTri * 3)
        val weldedVerts = welder.toFloatArray()
        issues.add(
            ImportIssue(
                ImportSeverity.INFO,
                "STL_VERTICES_WELDED",
                "Vertex STL di-weld otomatis (${actualTriCount * 3} → ${weldedVerts.size / 3} vertex unik)."
            )
        )

        return ImportedMeshData(
            name = name,
            positions = weldedVerts,
            normals = null, // Recomputed smoothly by MeshSanitizer
            uvs = null,
            indices = finalIndices,
            material = ImportedMaterial(name = "${name}_Material", baseColorHex = "#C8D0D8", roughness = 0.45f)
        )
    }

    private fun parseAscii(
        bytes: ByteArray,
        name: String,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback?
    ): ImportedMeshData? {
        onProgress?.invoke(0.2f, "Membaca ASCII STL...")
        val text = String(bytes, StandardCharsets.UTF_8)
        val welder = VertexWelder(epsilon = 1e-4f, expectedVertices = 1024)
        val indices = ArrayList<Int>(2048)
        val loopVerts = IntArray(3)
        var loopCount = 0

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.startsWith("vertex", ignoreCase = true)) {
                val parts = line.split(Regex("\\s+"))
                if (parts.size >= 4) {
                    val x = parts[1].toFloatOrNull() ?: continue
                    val y = parts[2].toFloatOrNull() ?: continue
                    val z = parts[3].toFloatOrNull() ?: continue
                    loopVerts[loopCount++] = welder.getOrAdd(x, y, z)
                    if (loopCount == 3) {
                        val a = loopVerts[0]; val b = loopVerts[1]; val c = loopVerts[2]
                        if (a != b && b != c && c != a) {
                            indices.add(a); indices.add(b); indices.add(c)
                        }
                        loopCount = 0
                    }
                }
            } else if (line.startsWith("endloop", ignoreCase = true)) {
                loopCount = 0
            }
        }

        if (indices.isEmpty()) {
            issues.add(ImportIssue(ImportSeverity.WARNING, "STL_EMPTY", "Tidak ada segitiga valid di ASCII STL."))
            return null
        }

        return ImportedMeshData(
            name = name,
            positions = welder.toFloatArray(),
            normals = null,
            uvs = null,
            indices = indices.toIntArray(),
            material = ImportedMaterial(name = "${name}_Material", baseColorHex = "#C8D0D8", roughness = 0.45f)
        )
    }

    private data class QuantizedKey(val x: Long, val y: Long, val z: Long)

    internal class VertexWelder(epsilon: Float = 1e-4f, expectedVertices: Int = 512) {
        private val invEps = 1.0 / epsilon.coerceAtLeast(1e-7f)
        private val map = HashMap<QuantizedKey, Int>(expectedVertices.coerceIn(64, 131_072))
        private var data = FloatArray((expectedVertices * 3).coerceIn(192, 393_216))
        private var floatSize = 0

        fun getOrAdd(x: Float, y: Float, z: Float): Int {
            val sx = if (x.isFinite()) x else 0f
            val sy = if (y.isFinite()) y else 0f
            val sz = if (z.isFinite()) z else 0f
            val key = QuantizedKey(
                (sx * invEps).roundToLong(),
                (sy * invEps).roundToLong(),
                (sz * invEps).roundToLong()
            )
            return map.getOrPut(key) {
                val idx = floatSize / 3
                if (floatSize + 3 > data.size) {
                    data = data.copyOf(data.size * 2)
                }
                data[floatSize++] = sx
                data[floatSize++] = sy
                data[floatSize++] = sz
                idx
            }
        }

        fun toFloatArray(): FloatArray = data.copyOf(floatSize)
    }
}
