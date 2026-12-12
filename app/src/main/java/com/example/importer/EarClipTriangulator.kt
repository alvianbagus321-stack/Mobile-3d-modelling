package com.example.importer

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * 3D polygon Ear-Clipping triangulator supporting both convex and concave N-gons.
 * Projects vertices onto the polygon's best-fit 2D plane computed via Newell's method.
 */
object EarClipTriangulator {

    fun triangulate(
        polygonVertexIndices: IntArray,
        positions: FloatArray
    ): IntArray {
        val n = polygonVertexIndices.size
        if (n < 3) return IntArray(0)
        if (n == 3) return polygonVertexIndices.copyOf()
        if (n == 4) {
            // Fast quad check: pick diagonal that avoids fold-over in concave quads
            return triangulatePolygonEarClip(polygonVertexIndices, positions)
        }
        return triangulatePolygonEarClip(polygonVertexIndices, positions)
    }

    private fun triangulatePolygonEarClip(poly: IntArray, positions: FloatArray): IntArray {
        val n = poly.size
        // Compute Newell normal of the 3D polygon
        var nx = 0.0
        var ny = 0.0
        var nz = 0.0
        for (i in 0 until n) {
            val a = poly[i] * 3
            val b = poly[(i + 1) % n] * 3
            if (a < 0 || a + 2 >= positions.size || b < 0 || b + 2 >= positions.size) continue
            val ax = positions[a].toDouble()
            val ay = positions[a + 1].toDouble()
            val az = positions[a + 2].toDouble()
            val bx = positions[b].toDouble()
            val by = positions[b + 1].toDouble()
            val bz = positions[b + 2].toDouble()
            nx += (ay - by) * (az + bz)
            ny += (az - bz) * (ax + bx)
            nz += (ax - bx) * (ay + by)
        }
        val nLen = sqrt(nx * nx + ny * ny + nz * nz)
        if (nLen < 1e-12) {
            // Degenerate fallback to fan
            return fanFallback(poly)
        }
        nx /= nLen
        ny /= nLen
        nz /= nLen

        // Build orthonormal 2D basis (uAxis, vAxis) on polygon plane
        val refX: Double
        val refY: Double
        val refZ: Double
        if (abs(nx) < 0.9) {
            refX = 1.0; refY = 0.0; refZ = 0.0
        } else {
            refX = 0.0; refY = 1.0; refZ = 0.0
        }
        var ux = ny * refZ - nz * refY
        var uy = nz * refX - nx * refZ
        var uz = nx * refY - ny * refX
        val uLen = sqrt(ux * ux + uy * uy + uz * uz)
        if (uLen < 1e-12) return fanFallback(poly)
        ux /= uLen; uy /= uLen; uz /= uLen

        val vx = ny * uz - nz * uy
        val vy = nz * ux - nx * uz
        val vz = nx * uy - ny * ux

        val px = DoubleArray(n)
        val py = DoubleArray(n)
        for (i in 0 until n) {
            val idx = poly[i] * 3
            if (idx < 0 || idx + 2 >= positions.size) return fanFallback(poly)
            val x = positions[idx].toDouble()
            val y = positions[idx + 1].toDouble()
            val z = positions[idx + 2].toDouble()
            px[i] = x * ux + y * uy + z * uz
            py[i] = x * vx + y * vy + z * vz
        }

        // Compute signed 2D area to know winding (CCW > 0, CW < 0)
        var signedArea = 0.0
        for (i in 0 until n) {
            val j = (i + 1) % n
            signedArea += px[i] * py[j] - px[j] * py[i]
        }
        val ccw = signedArea >= 0.0

        val remaining = ArrayList<Int>(n)
        for (i in 0 until n) remaining.add(i)

        val outTriangles = IntArray((n - 2) * 3)
        var outCursor = 0
        var guard = n * n * 2

        while (remaining.size > 3 && guard-- > 0) {
            val m = remaining.size
            var earFound = false
            for (i in 0 until m) {
                val prev = remaining[(i + m - 1) % m]
                val curr = remaining[i]
                val next = remaining[(i + 1) % m]

                val cross = cross2d(
                    px[curr] - px[prev], py[curr] - py[prev],
                    px[next] - px[curr], py[next] - py[curr]
                )
                val isConvex = if (ccw) cross > 1e-10 else cross < -1e-10
                if (!isConvex) continue

                var containsPoint = false
                for (j in 0 until m) {
                    val candidate = remaining[j]
                    if (candidate == prev || candidate == curr || candidate == next) continue
                    if (pointInTriangle2d(
                            px[candidate], py[candidate],
                            px[prev], py[prev],
                            px[curr], py[curr],
                            px[next], py[next],
                            ccw
                        )
                    ) {
                        containsPoint = true
                        break
                    }
                }
                if (!containsPoint) {
                    outTriangles[outCursor++] = poly[prev]
                    outTriangles[outCursor++] = poly[curr]
                    outTriangles[outCursor++] = poly[next]
                    remaining.removeAt(i)
                    earFound = true
                    break
                }
            }
            if (!earFound) {
                // Relax collinear/near-degenerate corner
                val prev = remaining[remaining.size - 1]
                val curr = remaining[0]
                val next = remaining[1]
                outTriangles[outCursor++] = poly[prev]
                outTriangles[outCursor++] = poly[curr]
                outTriangles[outCursor++] = poly[next]
                remaining.removeAt(0)
            }
        }

        if (remaining.size == 3 && outCursor + 3 <= outTriangles.size) {
            outTriangles[outCursor++] = poly[remaining[0]]
            outTriangles[outCursor++] = poly[remaining[1]]
            outTriangles[outCursor++] = poly[remaining[2]]
        }

        return if (outCursor == outTriangles.size) outTriangles else outTriangles.copyOf(outCursor)
    }

    private fun fanFallback(poly: IntArray): IntArray {
        val out = IntArray((poly.size - 2) * 3)
        var k = 0
        for (i in 1 until poly.size - 1) {
            out[k++] = poly[0]
            out[k++] = poly[i]
            out[k++] = poly[i + 1]
        }
        return out
    }

    private fun cross2d(ax: Double, ay: Double, bx: Double, by: Double): Double =
        ax * by - ay * bx

    private fun pointInTriangle2d(
        px: Double, py: Double,
        ax: Double, ay: Double,
        bx: Double, by: Double,
        cx: Double, cy: Double,
        ccw: Boolean
    ): Boolean {
        val d1 = cross2d(bx - ax, by - ay, px - ax, py - ay)
        val d2 = cross2d(cx - bx, cy - by, px - bx, py - by)
        val d3 = cross2d(ax - cx, ay - cy, px - cx, py - cy)
        val eps = 1e-10
        return if (ccw) {
            d1 >= -eps && d2 >= -eps && d3 >= -eps
        } else {
            d1 <= eps && d2 <= eps && d3 <= eps
        }
    }
}
