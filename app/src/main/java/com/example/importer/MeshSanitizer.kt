package com.example.importer

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Post-parse geometry sanitizer, transform normalizer, and mobile high-poly guard:
 * - Filters NaN/Infinity vertices, out-of-bounds indices, and zero-area degenerate triangles
 * - Detects negative-scale mirror nodes and fixes winding order + outward normals
 * - Auto-generates smooth area-weighted normals when missing or invalid
 * - Applies Z-Up -> Y-Up conversion, auto-scale normalization (for extreme bounds > 100 or < 0.01),
 *   centering & grounding to Y = 0, optional position offset, and optional single-mesh merging
 * - Marks meshes > highPolyThresholdTriangles (default 50,000) as readOnlyRenderMesh = true
 */
object MeshSanitizer {

    data class SanitizeResult(
        val nodes: List<ImportedNode>,
        val boundingBox: BoundingBox3,
        val appliedScaleFactor: Float,
        val convertedZUpToYUp: Boolean,
        val groundedToFloor: Boolean,
        val highPolyReadOnlyCount: Int
    )

    fun sanitizeAndNormalize(
        rawNodes: List<ImportedNode>,
        sourceIsZUp: Boolean,
        options: ImportOptions,
        issues: MutableList<ImportIssue>,
        onProgress: ImportProgressCallback? = null
    ): SanitizeResult {
        onProgress?.invoke(0.80f, "Menyaring geometri & memperbaiki normal...")

        // 1. Sanitize each node's mesh geometry and fix negative-scale mirroring
        val sanitizedNodes = ArrayList<ImportedNode>(rawNodes.size)
        val nodeMap = rawNodes.associateBy { it.nodeId }
        val parentMirroredMap = HashMap<String, Boolean>()

        fun hasNegativeParentChain(nodeId: String?): Boolean {
            if (nodeId == null) return false
            parentMirroredMap[nodeId]?.let { return it }
            val n = nodeMap[nodeId] ?: return false
            val selfNeg = (n.scale[0] * n.scale[1] * n.scale[2]) < 0f
            val parentNeg = hasNegativeParentChain(n.parentNodeId)
            val res = selfNeg xor parentNeg
            parentMirroredMap[nodeId] = res
            return res
        }

        var fixedMirrorCount = 0
        for (node in rawNodes) {
            var workingNode = node
            val mesh = node.mesh
            if (mesh != null) {
                // Check if this node's own scale has negative determinant
                val sx = node.scale[0]
                val sy = node.scale[1]
                val sz = node.scale[2]
                val selfDetNeg = (sx * sy * sz) < 0f
                val parentNeg = hasNegativeParentChain(node.parentNodeId)

                var cleanMesh = sanitizeMesh(mesh, issues)
                if (cleanMesh == null) {
                    issues.add(
                        ImportIssue(
                            ImportSeverity.WARNING,
                            "EMPTY_SUBMESH_SKIPPED",
                            "Sub-mesh '${mesh.name}' tidak memiliki segitiga valid setelah sanitasi; dilewati."
                        )
                    )
                    // Keep empty transform node only if it is referenced as a parent
                    workingNode = workingNode.copy(mesh = null)
                } else {
                    if (selfDetNeg) {
                        cleanMesh = bakeNegativeScaleAndFlipWinding(cleanMesh, sx, sy, sz)
                        workingNode = workingNode.copy(
                            scale = floatArrayOf(abs(sx), abs(sy), abs(sz)),
                            mesh = cleanMesh
                        )
                        fixedMirrorCount++
                    } else if (parentNeg) {
                        cleanMesh = flipWindingAndNormals(cleanMesh)
                        workingNode = workingNode.copy(mesh = cleanMesh)
                        fixedMirrorCount++
                    } else {
                        workingNode = workingNode.copy(mesh = cleanMesh)
                    }
                }
            } else {
                // Normalize negative scale on empty parent node if we already flipped its children?
                // Keep parent transform intact so child positions remain faithful; children already flipped winding.
            }

            if (options.namePrefix.isNotBlank()) {
                workingNode = workingNode.copy(name = "${options.namePrefix}${workingNode.name}")
            }
            sanitizedNodes.add(workingNode)
        }

        if (fixedMirrorCount > 0) {
            issues.add(
                ImportIssue(
                    ImportSeverity.INFO,
                    "NEGATIVE_SCALE_FIXED",
                    "Winding segitiga & normal pada $fixedMirrorCount objek berskala negatif (mirror) dibalik otomatis."
                )
            )
        }

        // Remove empty leaf nodes that have no mesh and no children
        val referencedParents = sanitizedNodes.mapNotNull { it.parentNodeId }.toHashSet()
        var workingList = sanitizedNodes.filter { it.mesh != null || it.nodeId in referencedParents }

        if (workingList.isEmpty()) {
            return SanitizeResult(
                nodes = emptyList(),
                boundingBox = BoundingBox3.EMPTY,
                appliedScaleFactor = 1f,
                convertedZUpToYUp = false,
                groundedToFloor = false,
                highPolyReadOnlyCount = 0
            )
        }

        // 2. Apply Up-Axis conversion (Z-Up -> Y-Up) if requested or auto-detected
        val convertZUp = when (options.upAxis) {
            UpAxisOption.Z_UP_TO_Y_UP -> true
            UpAxisOption.Y_UP -> false
            UpAxisOption.AUTO -> sourceIsZUp
        }

        if (convertZUp) {
            workingList = applyZUpToYUp(workingList)
            issues.add(
                ImportIssue(
                    ImportSeverity.INFO,
                    "UP_AXIS_CONVERTED",
                    "Orientasi model dikonversi dari Z-Up ke Y-Up."
                )
            )
        }

        // 3. Optional merge into single object (bakes world transforms into one combined mesh)
        if (options.mergeIntoSingleObject) {
            val merged = mergeNodesIntoSingleMesh(workingList)
            if (merged != null) {
                workingList = listOf(merged)
                issues.add(
                    ImportIssue(
                        ImportSeverity.INFO,
                        "MESHES_MERGED",
                        "Seluruh sub-mesh digabungkan menjadi 1 objek tunggal ('${merged.name}')."
                    )
                )
            }
        }

        onProgress?.invoke(0.90f, "Menormalisasi skala & posisi lantai...")

        // 4. Compute combined world bounding box
        var bbox = computeWorldBoundingBox(workingList)
        var appliedScale = 1f

        // Auto-scale if model is extremely large (> 100) or microscopic (< 0.01)
        if (options.autoScale && bbox.maxExtent > 1e-7f) {
            if (bbox.maxExtent > 100f || bbox.maxExtent < 0.01f) {
                appliedScale = 2.0f / bbox.maxExtent
                workingList = scaleRootNodes(workingList, appliedScale)
                bbox = computeWorldBoundingBox(workingList)
                issues.add(
                    ImportIssue(
                        ImportSeverity.INFO,
                        "AUTO_SCALED",
                        "Skala ekstrem dinormalisasi otomatis (faktor ${"%.5f".format(appliedScale)}) agar pas di viewport."
                    )
                )
            }
        }

        // 5. Center X/Z and ground bottom to Y = 0
        var grounded = false
        if (options.groundToFloor && bbox.maxExtent > 0f) {
            val dx = -bbox.centerX
            val dy = -bbox.minY
            val dz = -bbox.centerZ
            workingList = translateRootNodes(workingList, dx, dy, dz)
            grounded = true
        }

        // 6. Apply explicit user/MCP position offset
        val ox = options.positionOffset.getOrElse(0) { 0f }
        val oy = options.positionOffset.getOrElse(1) { 0f }
        val oz = options.positionOffset.getOrElse(2) { 0f }
        if (abs(ox) > 1e-6f || abs(oy) > 1e-6f || abs(oz) > 1e-6f) {
            workingList = translateRootNodes(workingList, ox, oy, oz)
        }

        bbox = computeWorldBoundingBox(workingList)

        // 7. Mobile High-Poly Guard (> 50,000 triangles -> readOnlyRenderMesh = true)
        var highPolyCount = 0
        workingList = workingList.map { node ->
            val m = node.mesh ?: return@map node
            if (m.triangleCount > options.highPolyThresholdTriangles) {
                highPolyCount++
                issues.add(
                    ImportIssue(
                        ImportSeverity.WARNING,
                        "HIGH_POLY_READONLY_GUARD",
                        "Mesh '${m.name}' memiliki ${m.triangleCount} segitiga (> ${options.highPolyThresholdTriangles}); dimuat dalam mode Render-Only ringan agar FPS stabil."
                    )
                )
                node.copy(mesh = m.copy(readOnlyRenderMesh = true, polygonFaces = null))
            } else {
                node
            }
        }

        return SanitizeResult(
            nodes = workingList,
            boundingBox = bbox,
            appliedScaleFactor = appliedScale,
            convertedZUpToYUp = convertZUp,
            groundedToFloor = grounded,
            highPolyReadOnlyCount = highPolyCount
        )
    }

    internal fun sanitizeMesh(
        mesh: ImportedMeshData,
        issues: MutableList<ImportIssue>
    ): ImportedMeshData? {
        val rawVertCount = mesh.positions.size / 3
        if (rawVertCount < 3 || mesh.indices.size < 3) return null

        val validVertex = BooleanArray(rawVertCount)
        var nanVertexCount = 0
        val cleanPositions = mesh.positions.copyOf()

        for (i in 0 until rawVertCount) {
            val x = cleanPositions[i * 3]
            val y = cleanPositions[i * 3 + 1]
            val z = cleanPositions[i * 3 + 2]
            if (x.isFinite() && y.isFinite() && z.isFinite()) {
                validVertex[i] = true
            } else {
                validVertex[i] = false
                nanVertexCount++
                cleanPositions[i * 3] = 0f
                cleanPositions[i * 3 + 1] = 0f
                cleanPositions[i * 3 + 2] = 0f
            }
        }

        var oobTriangles = 0
        var degenerateTriangles = 0
        val cleanIndices = IntArray(mesh.indices.size)
        var outIdxCount = 0

        val triCount = mesh.indices.size / 3
        for (t in 0 until triCount) {
            val a = mesh.indices[t * 3]
            val b = mesh.indices[t * 3 + 1]
            val c = mesh.indices[t * 3 + 2]

            if (a < 0 || a >= rawVertCount || b < 0 || b >= rawVertCount || c < 0 || c >= rawVertCount) {
                oobTriangles++
                continue
            }
            if (!validVertex[a] || !validVertex[b] || !validVertex[c]) {
                oobTriangles++
                continue
            }
            if (a == b || b == c || c == a) {
                degenerateTriangles++
                continue
            }

            // Check non-zero triangle area
            val ax = cleanPositions[a * 3]; val ay = cleanPositions[a * 3 + 1]; val az = cleanPositions[a * 3 + 2]
            val bx = cleanPositions[b * 3]; val by = cleanPositions[b * 3 + 1]; val bz = cleanPositions[b * 3 + 2]
            val cx = cleanPositions[c * 3]; val cy = cleanPositions[c * 3 + 1]; val cz = cleanPositions[c * 3 + 2]
            val abx = bx - ax; val aby = by - ay; val abz = bz - az
            val acx = cx - ax; val acy = cy - ay; val acz = cz - az
            val nx = aby * acz - abz * acy
            val ny = abz * acx - abx * acz
            val nz = abx * acy - aby * acx
            val areaSq = nx * nx + ny * ny + nz * nz
            if (!areaSq.isFinite() || areaSq < 1e-18f) {
                degenerateTriangles++
                continue
            }

            cleanIndices[outIdxCount++] = a
            cleanIndices[outIdxCount++] = b
            cleanIndices[outIdxCount++] = c
        }

        if (nanVertexCount > 0 || oobTriangles > 0 || degenerateTriangles > 0) {
            issues.add(
                ImportIssue(
                    ImportSeverity.WARNING,
                    "MESH_SANITIZED",
                    "Mesh '${mesh.name}' disanitasi: NaN vertex=$nanVertexCount, segitiga OOB/invalid=$oobTriangles, degenerat=$degenerateTriangles."
                )
            )
        }

        if (outIdxCount < 3) return null
        val finalIndices = if (outIdxCount == cleanIndices.size) cleanIndices else cleanIndices.copyOf(outIdxCount)

        // Filter polygonFaces if present
        val cleanPolys = mesh.polygonFaces?.mapNotNull { poly ->
            if (poly.size >= 3 && poly.all { it in 0 until rawVertCount && validVertex[it] }) poly else null
        }?.takeIf { it.isNotEmpty() }

        // Sanitize UVs and Colors if present
        val cleanUvs = mesh.uvs?.takeIf { it.size == rawVertCount * 2 }?.let { src ->
            FloatArray(src.size) { idx -> if (src[idx].isFinite()) src[idx] else 0f }
        }
        val cleanColors = mesh.colors?.takeIf { it.size == rawVertCount * 3 }?.let { src ->
            FloatArray(src.size) { idx -> if (src[idx].isFinite()) src[idx].coerceIn(0f, 1f) else 1f }
        }

        // Validate or compute smooth area-weighted vertex normals
        val cleanNormals = if (mesh.normals != null && mesh.normals.size == rawVertCount * 3 && hasValidNormals(mesh.normals)) {
            normalizeNormals(mesh.normals)
        } else {
            computeSmoothVertexNormals(cleanPositions, finalIndices)
        }

        return mesh.copy(
            positions = cleanPositions,
            normals = cleanNormals,
            uvs = cleanUvs,
            colors = cleanColors,
            indices = finalIndices,
            polygonFaces = cleanPolys
        )
    }

    internal fun computeSmoothVertexNormals(positions: FloatArray, indices: IntArray): FloatArray {
        val normals = FloatArray(positions.size)
        val triCount = indices.size / 3
        for (t in 0 until triCount) {
            val a = indices[t * 3]
            val b = indices[t * 3 + 1]
            val c = indices[t * 3 + 2]
            val ax = positions[a * 3]; val ay = positions[a * 3 + 1]; val az = positions[a * 3 + 2]
            val bx = positions[b * 3]; val by = positions[b * 3 + 1]; val bz = positions[b * 3 + 2]
            val cx = positions[c * 3]; val cy = positions[c * 3 + 1]; val cz = positions[c * 3 + 2]
            val abx = bx - ax; val aby = by - ay; val abz = bz - az
            val acx = cx - ax; val acy = cy - ay; val acz = cz - az
            val nx = aby * acz - abz * acy
            val ny = abz * acx - abx * acz
            val nz = abx * acy - aby * acx
            if (nx.isFinite() && ny.isFinite() && nz.isFinite()) {
                normals[a * 3] += nx; normals[a * 3 + 1] += ny; normals[a * 3 + 2] += nz
                normals[b * 3] += nx; normals[b * 3 + 1] += ny; normals[b * 3 + 2] += nz
                normals[c * 3] += nx; normals[c * 3 + 1] += ny; normals[c * 3 + 2] += nz
            }
        }
        return normalizeNormals(normals)
    }

    private fun hasValidNormals(normals: FloatArray): Boolean {
        var nonZeroCount = 0
        val count = normals.size / 3
        for (i in 0 until count) {
            val nx = normals[i * 3]; val ny = normals[i * 3 + 1]; val nz = normals[i * 3 + 2]
            if (!nx.isFinite() || !ny.isFinite() || !nz.isFinite()) return false
            if (nx * nx + ny * ny + nz * nz > 1e-6f) nonZeroCount++
        }
        return nonZeroCount > count / 4
    }

    private fun normalizeNormals(normals: FloatArray): FloatArray {
        val out = FloatArray(normals.size)
        val count = normals.size / 3
        for (i in 0 until count) {
            val nx = normals[i * 3]; val ny = normals[i * 3 + 1]; val nz = normals[i * 3 + 2]
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len.isFinite() && len > 1e-6f) {
                out[i * 3] = nx / len
                out[i * 3 + 1] = ny / len
                out[i * 3 + 2] = nz / len
            } else {
                out[i * 3] = 0f
                out[i * 3 + 1] = 1f
                out[i * 3 + 2] = 0f
            }
        }
        return out
    }

    private fun bakeNegativeScaleAndFlipWinding(
        mesh: ImportedMeshData,
        sx: Float,
        sy: Float,
        sz: Float
    ): ImportedMeshData {
        val signX = if (sx < 0f) -1f else 1f
        val signY = if (sy < 0f) -1f else 1f
        val signZ = if (sz < 0f) -1f else 1f

        val pos = FloatArray(mesh.positions.size)
        for (i in 0 until mesh.positions.size / 3) {
            pos[i * 3] = mesh.positions[i * 3] * signX
            pos[i * 3 + 1] = mesh.positions[i * 3 + 1] * signY
            pos[i * 3 + 2] = mesh.positions[i * 3 + 2] * signZ
        }

        val flippedIdx = mesh.indices.copyOf()
        for (t in 0 until flippedIdx.size / 3) {
            val tmp = flippedIdx[t * 3 + 1]
            flippedIdx[t * 3 + 1] = flippedIdx[t * 3 + 2]
            flippedIdx[t * 3 + 2] = tmp
        }

        val flippedPolys = mesh.polygonFaces?.map { poly -> poly.reversedArray() }
        val recomputedNormals = computeSmoothVertexNormals(pos, flippedIdx)

        return mesh.copy(
            positions = pos,
            normals = recomputedNormals,
            indices = flippedIdx,
            polygonFaces = flippedPolys
        )
    }

    private fun flipWindingAndNormals(mesh: ImportedMeshData): ImportedMeshData {
        val flippedIdx = mesh.indices.copyOf()
        for (t in 0 until flippedIdx.size / 3) {
            val tmp = flippedIdx[t * 3 + 1]
            flippedIdx[t * 3 + 1] = flippedIdx[t * 3 + 2]
            flippedIdx[t * 3 + 2] = tmp
        }
        val flippedPolys = mesh.polygonFaces?.map { it.reversedArray() }
        val recomputedNormals = computeSmoothVertexNormals(mesh.positions, flippedIdx)
        return mesh.copy(
            normals = recomputedNormals,
            indices = flippedIdx,
            polygonFaces = flippedPolys
        )
    }

    private fun applyZUpToYUp(nodes: List<ImportedNode>): List<ImportedNode> {
        // Rotate -90 deg around X on root nodes: (x, y, z) -> (x, z, -y)
        val halfPiNeg = (-Math.PI / 2.0).toFloat()
        return nodes.map { node ->
            if (node.parentNodeId == null) {
                val p = node.position
                val newPos = floatArrayOf(p[0], p[2], -p[1])
                val newRot = floatArrayOf(node.rotationEuler[0] + halfPiNeg, node.rotationEuler[1], node.rotationEuler[2])
                node.copy(position = newPos, rotationEuler = newRot)
            } else {
                node
            }
        }
    }

    private fun scaleRootNodes(nodes: List<ImportedNode>, factor: Float): List<ImportedNode> {
        return nodes.map { node ->
            if (node.parentNodeId == null) {
                node.copy(
                    position = floatArrayOf(node.position[0] * factor, node.position[1] * factor, node.position[2] * factor),
                    scale = floatArrayOf(node.scale[0] * factor, node.scale[1] * factor, node.scale[2] * factor)
                )
            } else {
                node
            }
        }
    }

    private fun translateRootNodes(nodes: List<ImportedNode>, dx: Float, dy: Float, dz: Float): List<ImportedNode> {
        return nodes.map { node ->
            if (node.parentNodeId == null) {
                node.copy(
                    position = floatArrayOf(node.position[0] + dx, node.position[1] + dy, node.position[2] + dz)
                )
            } else {
                node
            }
        }
    }

    private fun mergeNodesIntoSingleMesh(nodes: List<ImportedNode>): ImportedNode? {
        val meshNodes = nodes.filter { it.mesh != null }
        if (meshNodes.isEmpty()) return null
        if (meshNodes.size == 1 && nodes.size == 1) return meshNodes[0]

        val worldMats = computeWorldMatrices(nodes)
        val totalVerts = meshNodes.sumOf { it.mesh!!.vertexCount }
        val totalIndices = meshNodes.sumOf { it.mesh!!.indices.size }
        val mergedPos = FloatArray(totalVerts * 3)
        val mergedNorm = FloatArray(totalVerts * 3)
        val anyUvs = meshNodes.any { it.mesh!!.uvs != null }
        val anyColors = meshNodes.any { it.mesh!!.colors != null }
        val mergedUvs = if (anyUvs) FloatArray(totalVerts * 2) else null
        val mergedColors = if (anyColors) FloatArray(totalVerts * 3) { 1f } else null
        val mergedIndices = IntArray(totalIndices)

        var vOffset = 0
        var iOffset = 0
        for (node in meshNodes) {
            val m = node.mesh!!
            val mat = worldMats[node.nodeId] ?: identityMatrix4()
            val vc = m.vertexCount
            for (v in 0 until vc) {
                val x = m.positions[v * 3]; val y = m.positions[v * 3 + 1]; val z = m.positions[v * 3 + 2]
                val wx = mat[0] * x + mat[4] * y + mat[8] * z + mat[12]
                val wy = mat[1] * x + mat[5] * y + mat[9] * z + mat[13]
                val wz = mat[2] * x + mat[6] * y + mat[10] * z + mat[14]
                val dst = (vOffset + v) * 3
                mergedPos[dst] = wx; mergedPos[dst + 1] = wy; mergedPos[dst + 2] = wz

                val nrm = m.normals
                if (nrm != null) {
                    val nx = nrm[v * 3]; val ny = nrm[v * 3 + 1]; val nz = nrm[v * 3 + 2]
                    val wnx = mat[0] * nx + mat[4] * ny + mat[8] * nz
                    val wny = mat[1] * nx + mat[5] * ny + mat[9] * nz
                    val wnz = mat[2] * nx + mat[6] * ny + mat[10] * nz
                    val len = sqrt(wnx * wnx + wny * wny + wnz * wnz).coerceAtLeast(1e-6f)
                    mergedNorm[dst] = wnx / len; mergedNorm[dst + 1] = wny / len; mergedNorm[dst + 2] = wnz / len
                }
                if (mergedUvs != null && m.uvs != null) {
                    mergedUvs[(vOffset + v) * 2] = m.uvs[v * 2]
                    mergedUvs[(vOffset + v) * 2 + 1] = m.uvs[v * 2 + 1]
                }
                if (mergedColors != null && m.colors != null) {
                    mergedColors[dst] = m.colors[v * 3]
                    mergedColors[dst + 1] = m.colors[v * 3 + 1]
                    mergedColors[dst + 2] = m.colors[v * 3 + 2]
                }
            }
            for (idx in m.indices) {
                mergedIndices[iOffset++] = idx + vOffset
            }
            vOffset += vc
        }

        val firstMesh = meshNodes.first().mesh!!
        return ImportedNode(
            nodeId = "merged_root",
            name = firstMesh.name,
            mesh = ImportedMeshData(
                name = firstMesh.name,
                positions = mergedPos,
                normals = mergedNorm,
                uvs = mergedUvs,
                colors = mergedColors,
                indices = mergedIndices,
                material = firstMesh.material
            )
        )
    }

    internal fun computeWorldBoundingBox(nodes: List<ImportedNode>): BoundingBox3 {
        val worldMats = computeWorldMatrices(nodes)
        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var anyPoint = false

        for (node in nodes) {
            val mesh = node.mesh ?: continue
            val m = worldMats[node.nodeId] ?: identityMatrix4()
            val pos = mesh.positions
            val vc = pos.size / 3
            for (i in 0 until vc) {
                val x = pos[i * 3]; val y = pos[i * 3 + 1]; val z = pos[i * 3 + 2]
                val wx = m[0] * x + m[4] * y + m[8] * z + m[12]
                val wy = m[1] * x + m[5] * y + m[9] * z + m[13]
                val wz = m[2] * x + m[6] * y + m[10] * z + m[14]
                if (wx.isFinite() && wy.isFinite() && wz.isFinite()) {
                    minX = min(minX, wx); minY = min(minY, wy); minZ = min(minZ, wz)
                    maxX = max(maxX, wx); maxY = max(maxY, wy); maxZ = max(maxZ, wz)
                    anyPoint = true
                }
            }
        }
        return if (anyPoint) BoundingBox3(minX, minY, minZ, maxX, maxY, maxZ) else BoundingBox3.EMPTY
    }

    private fun computeWorldMatrices(nodes: List<ImportedNode>): Map<String, FloatArray> {
        val byId = nodes.associateBy { it.nodeId }
        val cache = HashMap<String, FloatArray>(nodes.size)
        val visiting = HashSet<String>()

        fun getWorld(id: String): FloatArray {
            cache[id]?.let { return it }
            val node = byId[id] ?: return identityMatrix4()
            if (!visiting.add(id)) return composeTRS(node.position, node.rotationEuler, node.scale)
            val local = composeTRS(node.position, node.rotationEuler, node.scale)
            val world = if (node.parentNodeId != null && byId.containsKey(node.parentNodeId)) {
                mulMat4(getWorld(node.parentNodeId), local)
            } else {
                local
            }
            visiting.remove(id)
            cache[id] = world
            return world
        }

        for (n in nodes) getWorld(n.nodeId)
        return cache
    }

    private fun identityMatrix4(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )

    private fun composeTRS(t: FloatArray, r: FloatArray, s: FloatArray): FloatArray {
        val cx = cos(r[0]); val sx = sin(r[0])
        val cy = cos(r[1]); val sy = sin(r[1])
        val cz = cos(r[2]); val sz = sin(r[2])

        // XYZ intrinsic Euler rotation matrix (matches Three.js default Euler order 'XYZ')
        val r00 = cy * cz
        val r01 = -cy * sz
        val r02 = sy

        val r10 = sx * sy * cz + cx * sz
        val r11 = -sx * sy * sz + cx * cz
        val r12 = -sx * cy

        val r20 = -cx * sy * cz + sx * sz
        val r21 = cx * sy * sz + sx * cz
        val r22 = cx * cy

        return floatArrayOf(
            r00 * s[0], r10 * s[0], r20 * s[0], 0f,
            r01 * s[1], r11 * s[1], r21 * s[1], 0f,
            r02 * s[2], r12 * s[2], r22 * s[2], 0f,
            t[0], t[1], t[2], 1f
        )
    }

    private fun mulMat4(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                out[col * 4 + row] =
                    a[0 * 4 + row] * b[col * 4 + 0] +
                    a[1 * 4 + row] * b[col * 4 + 1] +
                    a[2 * 4 + row] * b[col * 4 + 2] +
                    a[3 * 4 + row] * b[col * 4 + 3]
            }
        }
        return out
    }
}
