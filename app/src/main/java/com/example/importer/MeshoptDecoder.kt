package com.example.importer

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure-Kotlin offline decoder for glTF `EXT_meshopt_compression` (meshoptimizer codec):
 * - Modes: ATTRIBUTES, TRIANGLES, INDICES
 * - Filters: NONE, OCTAHEDRAL, QUATERNION, EXPONENTIAL
 * Reference specification: https://github.com/zeux/meshoptimizer (MIT license).
 */
object MeshoptDecoder {

    fun decodeBuffer(
        encoded: ByteArray,
        count: Int,
        byteStride: Int,
        mode: String,
        filter: String? = null
    ): ByteArray {
        val output = when (mode.uppercase()) {
            "ATTRIBUTES" -> decodeVertexBuffer(encoded, count, byteStride)
            "TRIANGLES" -> decodeIndexBuffer(encoded, count, byteStride)
            "INDICES" -> decodeIndexSequence(encoded, count, byteStride)
            else -> throw IllegalArgumentException("Unsupported meshopt mode: $mode")
        }
        when (filter?.uppercase()) {
            null, "", "NONE" -> Unit
            "OCTAHEDRAL" -> decodeFilterOct(output, count, byteStride)
            "QUATERNION" -> decodeFilterQuat(output, count, byteStride)
            "EXPONENTIAL" -> decodeFilterExp(output, count, byteStride)
        }
        return output
    }

    // ---- Vertex Buffer Codec (ATTRIBUTES) ----

    private fun decodeVertexBuffer(src: ByteArray, vertexCount: Int, vertexSize: Int): ByteArray {
        require(vertexSize in 4..256 && vertexSize % 4 == 0) {
            "Invalid meshopt vertex stride: $vertexSize"
        }
        val dst = ByteArray(vertexCount * vertexSize)
        if (vertexCount == 0) return dst
        require(src.isNotEmpty()) { "Empty meshopt vertex buffer" }

        val header = src[0].toInt() and 0xFF
        val magic = header and 0xF0
        val version = header and 0x0F
        require(magic == 0xA0 && version <= 1) {
            "Unsupported meshopt vertex header: 0x${header.toString(16)}"
        }

        val lastVertex = ByteArray(vertexSize)
        var srcOffset = 1
        var dstOffset = 0
        val vertexBlockSize = getVertexBlockSize(vertexSize)
        var remaining = vertexCount

        while (remaining > 0) {
            val blockVerts = minOf(remaining, vertexBlockSize)
            srcOffset = decodeVertexBlock(src, srcOffset, dst, dstOffset, blockVerts, vertexSize, lastVertex)
            System.arraycopy(dst, dstOffset + (blockVerts - 1) * vertexSize, lastVertex, 0, vertexSize)
            dstOffset += blockVerts * vertexSize
            remaining -= blockVerts
        }
        return dst
    }

    private fun getVertexBlockSize(vertexSize: Int): Int {
        val result = (8192 / vertexSize) and 15.inv()
        return result.coerceAtMost(256).coerceAtLeast(16)
    }

    private fun decodeVertexBlock(
        src: ByteArray,
        startOffset: Int,
        dst: ByteArray,
        dstOffset: Int,
        vertexCount: Int,
        vertexSize: Int,
        lastVertex: ByteArray
    ): Int {
        val vertexCountAligned = (vertexCount + 15) and 15.inv()
        val headerSize = (vertexCountAligned + 3) / 4
        var cursor = startOffset
        val channelBuf = ByteArray(vertexCountAligned)

        for (k in 0 until vertexSize) {
            val headerOffset = cursor
            cursor += headerSize
            var v = lastVertex[k].toInt() and 0xFF
            var outPos = 0

            for (g in 0 until vertexCountAligned step 16) {
                val hByte = src[headerOffset + (g / 64)].toInt() and 0xFF
                val bitsCode = (hByte ushr ((g / 16) % 4 * 2)) and 3
                val bits = when (bitsCode) {
                    0 -> 0
                    1 -> 2
                    2 -> 4
                    else -> 8
                }
                cursor = decodeBytesGroup(src, cursor, channelBuf, outPos, bits)
                for (j in 0 until 16) {
                    val delta = unzigzag8(channelBuf[outPos + j].toInt() and 0xFF)
                    v = (v + delta) and 0xFF
                    channelBuf[outPos + j] = v.toByte()
                }
                outPos += 16
            }

            for (i in 0 until vertexCount) {
                dst[dstOffset + i * vertexSize + k] = channelBuf[i]
            }
        }
        return cursor
    }

    private fun decodeBytesGroup(src: ByteArray, offset: Int, dst: ByteArray, dstOffset: Int, bits: Int): Int {
        var cur = offset
        when (bits) {
            0 -> {
                for (i in 0 until 16) dst[dstOffset + i] = 0
            }
            2 -> {
                for (i in 0 until 4) {
                    val b = src[cur++].toInt() and 0xFF
                    dst[dstOffset + i * 4 + 0] = ((b ushr 6) and 3).toByte()
                    dst[dstOffset + i * 4 + 1] = ((b ushr 4) and 3).toByte()
                    dst[dstOffset + i * 4 + 2] = ((b ushr 2) and 3).toByte()
                    dst[dstOffset + i * 4 + 3] = (b and 3).toByte()
                }
            }
            4 -> {
                for (i in 0 until 8) {
                    val b = src[cur++].toInt() and 0xFF
                    dst[dstOffset + i * 2 + 0] = ((b ushr 4) and 15).toByte()
                    dst[dstOffset + i * 2 + 1] = (b and 15).toByte()
                }
            }
            8 -> {
                System.arraycopy(src, cur, dst, dstOffset, 16)
                cur += 16
            }
        }
        return cur
    }

    private fun unzigzag8(v: Int): Int = (v ushr 1) xor -(v and 1)

    // ---- Index Buffer Codec (TRIANGLES) ----

    private fun decodeIndexBuffer(src: ByteArray, indexCount: Int, indexSize: Int): ByteArray {
        require(indexCount % 3 == 0 && (indexSize == 2 || indexSize == 4)) {
            "Invalid meshopt triangle index params: count=$indexCount, stride=$indexSize"
        }
        val dst = ByteArray(indexCount * indexSize)
        if (indexCount == 0) return dst
        require(src.size >= 1 + 16) { "Truncated meshopt index buffer" }

        val header = src[0].toInt() and 0xFF
        val magic = header and 0xF0
        val version = header and 0x0F
        require(magic == 0xE0 && version <= 1) {
            "Unsupported meshopt index header: 0x${header.toString(16)}"
        }

        val codeauxTableOffset = src.size - 16
        var codeOffset = 1
        var dataOffset = 1 + indexCount / 3

        val edgeFifo = Array(16) { intArrayOf(-1, -1) }
        var edgeFifoOffset = 0
        val vertexFifo = IntArray(16) { -1 }
        var vertexFifoOffset = 0
        var next = 0
        var last = 0

        fun pushEdge(a: Int, b: Int) {
            edgeFifo[edgeFifoOffset][0] = a
            edgeFifo[edgeFifoOffset][1] = b
            edgeFifoOffset = (edgeFifoOffset + 1) and 15
        }

        fun pushVertex(v: Int) {
            vertexFifo[vertexFifoOffset] = v
            vertexFifoOffset = (vertexFifoOffset + 1) and 15
        }

        fun decodeVByte(): Int {
            var lead = src[dataOffset++].toInt() and 0xFF
            if (lead < 128) return lead
            var result = lead and 127
            var shift = 7
            while (true) {
                lead = src[dataOffset++].toInt() and 0xFF
                result = result or ((lead and 127) shl shift)
                if (lead < 128) break
                shift += 7
            }
            return result
        }

        fun decodeIndex(prev: Int): Int {
            val v = decodeVByte()
            val d = (v ushr 1) xor -(v and 1)
            return prev + d
        }

        val outBuf = ByteBuffer.wrap(dst).order(ByteOrder.LITTLE_ENDIAN)
        fun writeIdx(v: Int) {
            if (indexSize == 2) outBuf.putShort(v.toShort()) else outBuf.putInt(v)
        }

        val triCount = indexCount / 3
        for (i in 0 until triCount) {
            val code = src[codeOffset++].toInt() and 0xFF
            if (code < 0xF0) {
                val fe = code ushr 4
                val edge = edgeFifo[(edgeFifoOffset - 1 - fe) and 15]
                val a = edge[0]
                val b = edge[1]
                val fec = code and 15
                val c = if (fec != 15) {
                    if (fec == 0) next++ else vertexFifo[(vertexFifoOffset - 1 - fec) and 15]
                } else {
                    val decoded = decodeIndex(last)
                    last = decoded
                    pushVertex(decoded)
                    decoded
                }
                writeIdx(a); writeIdx(b); writeIdx(c)
                pushEdge(c, b)
                pushEdge(a, c)
            } else {
                val codeaux = if (code < 0xFE) {
                    src[codeauxTableOffset + (code and 15)].toInt() and 0xFF
                } else {
                    src[dataOffset++].toInt() and 0xFF
                }
                val feb = codeaux ushr 4
                val fec = codeaux and 15
                var a = if (code == 0xFE) 0 else next++
                var b = when {
                    feb == 0 -> next++
                    feb < 15 -> a + feb - 1
                    else -> {
                        val d = decodeIndex(last); last = d; d
                    }
                }
                var c = when {
                    fec == 0 -> next++
                    fec < 15 -> a + fec - 1
                    else -> {
                        val d = decodeIndex(last); last = d; d
                    }
                }
                if (code == 0xFE) {
                    val d = decodeIndex(last); last = d; a = d
                }
                if (code == 0xFF) {
                    // restart token
                    a = decodeIndex(last); last = a
                    b = decodeIndex(last); last = b
                    c = decodeIndex(last); last = c
                }
                writeIdx(a); writeIdx(b); writeIdx(c)
                pushVertex(a); pushVertex(b); pushVertex(c)
                pushEdge(b, a); pushEdge(c, b); pushEdge(a, c)
            }
        }
        return dst
    }

    // ---- Index Sequence Codec (INDICES) ----

    private fun decodeIndexSequence(src: ByteArray, indexCount: Int, indexSize: Int): ByteArray {
        require(indexSize == 2 || indexSize == 4) { "Invalid meshopt sequence stride: $indexSize" }
        val dst = ByteArray(indexCount * indexSize)
        if (indexCount == 0) return dst
        val header = src[0].toInt() and 0xFF
        require((header and 0xF0) == 0xD0) { "Unsupported meshopt sequence header: 0x${header.toString(16)}" }

        var dataOffset = 1
        val last = intArrayOf(0, 0)
        var current = 0
        val outBuf = ByteBuffer.wrap(dst).order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until indexCount) {
            var lead = src[dataOffset++].toInt() and 0xFF
            var v = lead and 127
            var shift = 7
            while (lead >= 128) {
                lead = src[dataOffset++].toInt() and 0xFF
                v = v or ((lead and 127) shl shift)
                shift += 7
            }
            val op = v and 1
            val delta = (v ushr 1)
            val signedDelta = (delta ushr 1) xor -(delta and 1)
            current = current xor op
            last[current] += signedDelta
            if (indexSize == 2) outBuf.putShort(last[current].toShort()) else outBuf.putInt(last[current])
        }
        return dst
    }

    // ---- Post-Filters ----

    private fun decodeFilterOct(data: ByteArray, count: Int, stride: Int) {
        if (stride == 4) {
            for (i in 0 until count) {
                val base = i * 4
                val x = data[base].toInt()
                val y = data[base + 1].toInt()
                val one = data[base + 2].toInt()
                val w = data[base + 3]
                val maxVal = one.coerceAtLeast(1).toFloat()
                val fx = x / maxVal
                val fy = y / maxVal
                var fz = 1f - abs(fx) - abs(fy)
                val t = max(-fz, 0f)
                val ox = fx + if (fx >= 0f) -t else t
                val oy = fy + if (fy >= 0f) -t else t
                val len = sqrt(ox * ox + oy * oy + fz * fz).coerceAtLeast(1e-8f)
                data[base] = ((ox / len) * 127f).roundToInt().coerceIn(-127, 127).toByte()
                data[base + 1] = ((oy / len) * 127f).roundToInt().coerceIn(-127, 127).toByte()
                data[base + 2] = ((fz / len) * 127f).roundToInt().coerceIn(-127, 127).toByte()
                data[base + 3] = w
            }
        } else if (stride == 8) {
            val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until count) {
                val base = i * 8
                val x = bb.getShort(base).toInt()
                val y = bb.getShort(base + 2).toInt()
                val one = bb.getShort(base + 4).toInt().coerceAtLeast(1).toFloat()
                val fx = x / one
                val fy = y / one
                val fz = 1f - abs(fx) - abs(fy)
                val t = max(-fz, 0f)
                val ox = fx + if (fx >= 0f) -t else t
                val oy = fy + if (fy >= 0f) -t else t
                val len = sqrt(ox * ox + oy * oy + fz * fz).coerceAtLeast(1e-8f)
                bb.putShort(base, ((ox / len) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
                bb.putShort(base + 2, ((oy / len) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
                bb.putShort(base + 4, ((fz / len) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort())
            }
        }
    }

    private fun decodeFilterQuat(data: ByteArray, count: Int, stride: Int) {
        if (stride != 8) return
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val scale = 1.0 / sqrt(2.0)
        for (i in 0 until count) {
            val base = i * 8
            val input0 = bb.getShort(base).toInt()
            val input1 = bb.getShort(base + 2).toInt()
            val input2 = bb.getShort(base + 4).toInt()
            val input3 = bb.getShort(base + 6).toInt()
            val qc = input3 and 3
            val bits = (input3 ushr 2) + 4
            val denom = ((1 shl bits) - 1).toDouble()
            val x = input0 / denom * scale
            val y = input1 / denom * scale
            val z = input2 / denom * scale
            val w = sqrt((1.0 - x * x - y * y - z * z).coerceAtLeast(0.0))
            val out = DoubleArray(4)
            out[(qc + 1) and 3] = x
            out[(qc + 2) and 3] = y
            out[(qc + 3) and 3] = z
            out[qc] = w
            for (c in 0 until 4) {
                bb.putShort(base + c * 2, (out[c] * 32767.0).roundToInt().coerceIn(-32767, 32767).toShort())
            }
        }
    }

    private fun decodeFilterExp(data: ByteArray, count: Int, stride: Int) {
        if (stride % 4 != 0) return
        val bb = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val elements = (count * stride) / 4
        for (i in 0 until elements) {
            val v = bb.getInt(i * 4)
            val exp = v shr 24
            val mantissa = (v shl 8) shr 8
            val f = mantissa.toDouble() * 2.0.pow(exp.toDouble())
            bb.putFloat(i * 4, f.toFloat())
        }
    }
}
