package com.example.importer

import com.example.mcp.McpModelImportHelper
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Pure JVM synthetic unit tests for the Native Kotlin Universal 3D Model Importer.
 * Zero external test fixture files required — every binary & text fixture is constructed in memory.
 */
class UniversalModelImporterTest {

    // 1. OBJ edge cases: negative indices, 5/6-sided N-gons, f v / f v//vn / f v/vt/vn, CRLF, continuation, NaN vertex, missing .mtl
    @Test
    fun objEdgeCases_negativeIndicesNgonsCrlfNanAndMissingMtl() = runBlocking {
        val objContent = buildString {
            append("# Synthetic Blender/ZBrush OBJ edge-case test\r\n")
            append("mtllib missing_materials.mtl\r\n")
            append("o EdgeCaseMesh\r\n")
            append("usemtl PaintedMetal\r\n")
            // 5-sided pentagon in XY plane + vertex colors
            append("v 0.0 0.0 0.0 1.0 0.0 0.0\r\n")
            append("v 2.0 0.0 0.0 0.0 1.0 0.0\r\n")
            append("v 2.5 1.5 0.0 0.0 0.0 1.0\r\n")
            append("v 1.0 2.5 0.0 1.0 1.0 0.0\r\n")
            append("v -0.5 1.5 0.0 1.0 0.0 1.0\r\n")
            // 6-sided hexagon shifted in Z (tested with line continuation & f v/vt/vn)
            append("v 0.0 0.0 2.0\r\n")
            append("v 1.0 0.0 2.0\r\n")
            append("v 1.5 1.0 2.0\r\n")
            append("v 1.0 2.0 2.0\r\n")
            append("v 0.0 2.0 2.0\r\n")
            append("v -0.5 1.0 2.0\r\n")
            // Corrupt NaN vertex (index 12)
            append("v NaN 1.0 0.0\r\n")
            // UVs & normals
            append("vt 0.0 0.0\r\n")
            append("vt 1.0 0.0\r\n")
            append("vt 1.0 1.0\r\n")
            append("vn 0.0 0.0 1.0\r\n")
            // Pentagon using f v (5 vertices -> 3 triangles via Ear-Clipping)
            append("f 1 2 3 4 5\r\n")
            // Hexagon using backslash continuation & f v/vt/vn (6 vertices -> 4 triangles)
            append("f 6/1/1 7/2/1 8/3/1 \\\r\n")
            append("  9/1/1 10/2/1 11/3/1\r\n")
            // Triangle using negative indices referencing vertices 6, 7, 8 via f v//vn
            // Total vertices = 12, so -7 -> 6, -6 -> 7, -5 -> 8
            append("f -7//-1 -6//-1 -5//-1\r\n")
            // Triangle referencing the NaN vertex (12) -> must be safely stripped by sanitizer!
            append("f 1 2 12\r\n")
        }

        val pkg = UniversalModelImporter.importFromNamedBytes(
            files = listOf(NamedAssetBytes("edge_cases.obj", objContent.toByteArray(StandardCharsets.UTF_8))),
            options = ImportOptions(autoScale = false, groundToFloor = true)
        )

        assertEquals(ModelFormat.OBJ, pkg.report.detectedFormat)
        assertEquals(1, pkg.report.objectCount)
        // Pentagon (3 tris) + Hexagon (4 tris) + Negative-index tri (1 tri) = 8 valid tris (NaN tri stripped)
        assertEquals(8, pkg.report.totalTriangles)
        assertTrue("Expected MISSING_MTL warning", pkg.report.warnings.any { it.code == "MISSING_MTL" })
        assertTrue("Expected NaN sanitization warning", pkg.report.warnings.any { it.code == "MESH_SANITIZED" || it.code == "OBJ_INVALID_VERTICES" })
        // Verify all output positions & normals are strictly finite
        val mesh = pkg.nodes.first().mesh!!
        assertTrue(mesh.positions.all { it.isFinite() })
        assertNotNull(mesh.normals)
        assertTrue(mesh.normals!!.all { it.isFinite() })
        assertNotNull("Vertex colors should be preserved", mesh.colors)
        assertTrue("Should be grounded to floor Y=0", abs(pkg.report.boundingBox.minY) < 1e-3f)
    }

    // 2. Binary STL header trap ("solid fake_ascii" header with exact 84 + N*50 byte size) + vertex welding
    @Test
    fun stlBinaryHeaderTrap_detectsBinaryAndWeldsSharedVertices() = runBlocking {
        // 2 triangles forming a quad (6 raw vertices -> should weld down to 4 unique vertices!)
        val triCount = 2
        val buf = ByteBuffer.allocate(84 + triCount * 50).order(ByteOrder.LITTLE_ENDIAN)
        val trapHeader = "solid fake_ascii_blender_export".toByteArray(StandardCharsets.US_ASCII)
        buf.put(trapHeader)
        buf.position(80)
        buf.putInt(triCount)

        // Triangle 1: (0,0,0), (1,0,0), (1,1,0)
        putStlTriangle(buf, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 1f, 0f)
        // Triangle 2: (0,0,0), (1,1,0), (0,1,0) — shares 2 corners with Tri 1
        putStlTriangle(buf, 0f, 0f, 0f, 1f, 1f, 0f, 0f, 1f, 0f)

        val bytes = buf.array()
        assertEquals(ModelFormat.STL_BINARY, ImportSourceResolver.detectFormat(bytes, "part.stl"))

        val pkg = UniversalModelImporter.importFromNamedBytes(
            files = listOf(NamedAssetBytes("trap_part.stl", bytes)),
            options = ImportOptions(autoScale = false, groundToFloor = true)
        )

        assertEquals(ModelFormat.STL_BINARY, pkg.report.detectedFormat)
        assertEquals(1, pkg.report.objectCount)
        assertEquals(2, pkg.report.totalTriangles)
        assertEquals("Shared STL vertices should weld from 6 to 4", 4, pkg.report.totalVertices)
        assertTrue(pkg.report.issues.any { it.code == "STL_BINARY_HEADER_TRAP_AVOIDED" })
        assertNotNull(pkg.nodes.first().mesh?.normals)
    }

    // 3. GLB 2.0 multi-node hierarchy with negative scale mirror, embedded PNG texture, PBR+transmission, skinning & animation clip
    @Test
    fun glbMultiNode_negativeScaleTextureTransmissionSkinningAndAnimation() = runBlocking {
        val glbBytes = buildSyntheticGlbWithHierarchyTextureAndAnim()
        assertEquals(ModelFormat.GLB, ImportSourceResolver.detectFormat(glbBytes, "no_ext_file"))

        val pkg = UniversalModelImporter.importFromNamedBytes(
            files = listOf(NamedAssetBytes("character_glass.glb", glbBytes)),
            options = ImportOptions(autoScale = false, groundToFloor = false)
        )

        assertEquals(ModelFormat.GLB, pkg.report.detectedFormat)
        assertTrue("Expected multi-node hierarchy (>= 2 nodes)", pkg.nodes.size >= 2)
        assertEquals(1, pkg.report.textureCount)
        assertTrue("Expected embedded PNG dataUri", pkg.textures.values.first().dataUri.startsWith("data:image/png;base64,"))

        val glassNode = pkg.nodes.firstOrNull { it.mesh != null }
        assertNotNull(glassNode)
        val mesh = glassNode!!.mesh!!
        // Verify negative scale [-1, 1, 1] was baked & normalized to positive scale with winding flipped
        assertTrue("Node X scale should be normalized positive after mirror fix", glassNode.scale[0] > 0f)
        assertTrue(pkg.report.issues.any { it.code == "NEGATIVE_SCALE_FIXED" })
        // Verify KHR_materials_transmission + IOR + clearcoat parsed faithfully
        assertEquals(0.85f, mesh.material.transmission, 0.01f)
        assertEquals(1.52f, mesh.material.ior, 0.01f)
        assertEquals(0.75f, mesh.material.clearcoat, 0.01f)
        assertNotNull(mesh.material.baseColorTextureId)
        // Verify skinning handled gracefully without crash
        assertTrue(pkg.report.issues.any { it.code == "GLTF_SKINNED_BIND_POSE" })
        // Verify animation clip TRS keyframes imported
        assertEquals(1, pkg.animations.size)
        assertEquals("position", pkg.animations.first().property)
        assertEquals(2, pkg.animations.first().keyframes.size)
        // Verify SceneCommandBus JSON serialization succeeds cleanly
        val cmdJson = pkg.toSceneCommandJson()
        assertTrue(cmdJson.containsKey("nodes"))
        assertTrue(cmdJson.containsKey("textures"))
        assertTrue(cmdJson.containsKey("animations"))
    }

    // 4. ZIP bundle (.obj + .mtl + texture in subfolder with Windows absolute path) + Anti-Zip-Slip rejection
    @Test
    fun zipBundle_resolvesSubfolderMtlAndTexture_andBlocksZipSlip() = runBlocking {
        // Part A: Valid multi-folder ZIP bundle
        val validZip = createZipBytes(
            mapOf(
                "assets/models/crate.obj" to (
                    "mtllib ../materials/crate.mtl\n" +
                        "o Crate\n" +
                        "usemtl WoodCrate\n" +
                        "v 0 0 0\nv 1 0 0\nv 1 1 0\nv 0 1 0\n" +
                        "vt 0 0\nvt 1 0\nvt 1 1\nvt 0 1\n" +
                        "f 1/1 2/2 3/3 4/4\n"
                    ).toByteArray(StandardCharsets.UTF_8),
                "assets/materials/crate.mtl" to (
                    "newmtl WoodCrate\n" +
                        "Kd 0.8 0.6 0.4\n" +
                        "Ns 120\n" +
                        "map_Kd C:\\Users\\BlenderArtist\\Desktop\\albedo_wood.png\n"
                    ).toByteArray(StandardCharsets.UTF_8),
                "assets/textures/albedo_wood.png" to TINY_1X1_PNG_BYTES
            )
        )

        val tempCache = File(System.getProperty("java.io.tmpdir"), "meshforge_zip_test_${System.nanoTime()}")
        try {
            val pkg = UniversalModelImporter.importFromNamedBytes(
                files = listOf(NamedAssetBytes("crate_bundle.zip", validZip)),
                options = ImportOptions(autoScale = false, groundToFloor = true),
                cacheBaseDir = tempCache
            )
            assertEquals(ModelFormat.OBJ, pkg.report.detectedFormat)
            assertEquals(1, pkg.report.objectCount)
            assertEquals(2, pkg.report.totalTriangles)
            assertEquals("Basename fallback must resolve Windows-path texture inside ZIP", 1, pkg.report.textureCount)
            assertNotNull(pkg.nodes.first().mesh?.material?.baseColorTextureId)
            assertFalse("Temp ZIP extraction dir should be cleaned up", tempCache.listFiles()?.isNotEmpty() == true)
        } finally {
            tempCache.deleteRecursively()
        }

        // Part B: Adversarial Zip-Slip archive (../../evil.txt) MUST throw SecurityException
        val evilZip = createZipBytes(
            mapOf(
                "../../evil.txt" to "pwned".toByteArray(StandardCharsets.UTF_8),
                "safe.obj" to "v 0 0 0\nv 1 0 0\nv 0 1 0\nf 1 2 3\n".toByteArray(StandardCharsets.UTF_8)
            )
        )
        val evilTemp = File(System.getProperty("java.io.tmpdir"), "meshforge_zipslip_${System.nanoTime()}")
        try {
            try {
                ImportSourceResolver.extractZipSafely(evilZip, evilTemp, mutableListOf())
                fail("Expected SecurityException for Zip-Slip entry '../../evil.txt'")
            } catch (sec: SecurityException) {
                assertTrue(sec.message?.contains("Zip-Slip") == true)
            }
        } finally {
            evilTemp.deleteRecursively()
        }
    }

    // 5. MeshSanitizer test: OOB indices, NaN vertices, degenerate triangles, missing normals, auto-scale & high-poly guard
    @Test
    fun meshSanitizer_filtersCorruptGeometryGeneratesNormalsAndGuardsHighPoly() {
        val issues = mutableListOf<ImportIssue>()
        val rawMesh = ImportedMeshData(
            name = "DirtyMesh",
            positions = floatArrayOf(
                0f, 0f, 0f,       // v0 valid
                200f, 0f, 0f,     // v1 valid (extreme > 100 scale!)
                0f, 200f, 0f,     // v2 valid
                Float.NaN, 1f, 0f // v3 NaN corrupt
            ),
            normals = null, // missing -> must be auto-generated
            indices = intArrayOf(
                0, 1, 2,   // valid triangle
                0, 1, 3,   // references NaN vertex -> drop
                0, 1, 99,  // out-of-bounds index -> drop
                -1, 0, 1,  // negative OOB index -> drop
                0, 0, 1    // degenerate zero-area -> drop
            )
        )

        val res = MeshSanitizer.sanitizeAndNormalize(
            rawNodes = listOf(ImportedNode("n0", "DirtyMesh", mesh = rawMesh)),
            sourceIsZUp = false,
            options = ImportOptions(autoScale = true, groundToFloor = true, highPolyThresholdTriangles = 0),
            issues = issues
        )

        assertEquals(1, res.nodes.size)
        val clean = res.nodes.first().mesh!!
        assertEquals("Only 1 valid triangle should remain", 1, clean.triangleCount)
        assertTrue("Auto-scale should normalize >100m model down to ~2m", res.boundingBox.maxExtent in 1.9f..2.1f)
        assertTrue("Model should rest on floor Y=0", abs(res.boundingBox.minY) < 1e-3f)
        assertTrue("High-poly threshold guard should set readOnlyRenderMesh=true", clean.readOnlyRenderMesh)
        assertEquals(1, res.highPolyReadOnlyCount)
        // Verify auto-generated normals are unit-length
        val n = clean.normals!!
        val len0 = sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2])
        assertEquals(1f, len0, 1e-3f)
    }

    // 6. FBX Binary (v7400 zlib-compressed Vertices & PolygonVertexIndex) + PLY ASCII/Binary
    @Test
    fun fbxBinaryZlibAndPly_parseCorrectlyOffline() = runBlocking {
        // Synthetic Binary FBX v7400 with zlib-compressed quad vertices (cm -> m) & Z-Up GlobalSettings
        val fbxBytes = buildSyntheticBinaryFbx7400()
        assertEquals(ModelFormat.FBX_BINARY, ImportSourceResolver.detectFormat(fbxBytes, "mesh.fbx"))

        val fbxPkg = UniversalModelImporter.importFromNamedBytes(
            files = listOf(NamedAssetBytes("mesh.fbx", fbxBytes)),
            options = ImportOptions(autoScale = false, groundToFloor = true, upAxis = UpAxisOption.AUTO)
        )
        assertEquals(ModelFormat.FBX_BINARY, fbxPkg.report.detectedFormat)
        assertEquals(1, fbxPkg.report.objectCount)
        assertEquals("Quad in FBX PolygonVertexIndex should triangulate to 2 tris", 2, fbxPkg.report.totalTriangles)
        assertTrue("FBX UpAxis=2 should auto-convert Z-Up to Y-Up", fbxPkg.report.convertedZUpToYUp)

        // Synthetic ASCII PLY with vertex colors & quad face
        val plyText = """
            ply
            format ascii 1.0
            element vertex 4
            property float x
            property float y
            property float z
            property uchar red
            property uchar green
            property uchar blue
            element face 1
            property list uchar int vertex_indices
            end_header
            0 0 0 255 0 0
            1 0 0 0 255 0
            1 1 0 0 0 255
            0 1 0 255 255 0
            4 0 1 2 3
        """.trimIndent()

        val plyPkg = UniversalModelImporter.importFromNamedBytes(
            files = listOf(NamedAssetBytes("scan.ply", plyText.toByteArray(StandardCharsets.UTF_8))),
            options = ImportOptions(autoScale = false, groundToFloor = true)
        )
        assertEquals(ModelFormat.PLY, plyPkg.report.detectedFormat)
        assertEquals(2, plyPkg.report.totalTriangles)
        assertNotNull("PLY vertex colors should be parsed", plyPkg.nodes.first().mesh?.colors)
    }

    // 7. MCP import_model security guards (local path confinement & anti-SSRF URL validation)
    @Test
    fun mcpImportModel_blocksPathTraversalAndSsrfPrivateUrls() {
        val parsed = McpModelImportHelper.parseArgs(buildJsonObject {
            put("source_type", "base64")
            put("source", "diAwIDAgMAp2IDEgMCAwCnYgMCAxIDAKZiAxIDIgMwo=")
            put("filename", "tri.obj")
            put("auto_scale", true)
            put("ground_to_floor", true)
            put("up_axis", "z_up")
        })
        assertEquals("base64", parsed.sourceType)
        assertEquals(UpAxisOption.Z_UP_TO_Y_UP, parsed.options.upAxis)

        // Path traversal must be rejected
        val sandboxRoot = File(System.getProperty("java.io.tmpdir"), "mcp_sandbox_${System.nanoTime()}").apply { mkdirs() }
        try {
            try {
                McpModelImportHelper.resolveLocalPathSafely("../../etc/passwd", listOf(sandboxRoot.canonicalFile))
                fail("Expected SecurityException for relative path traversal")
            } catch (_: SecurityException) {
                // Expected
            }
            try {
                McpModelImportHelper.resolveLocalPathSafely("/etc/passwd", listOf(sandboxRoot.canonicalFile))
                fail("Expected SecurityException for absolute path outside app storage")
            } catch (_: SecurityException) {
                // Expected
            }
        } finally {
            sandboxRoot.deleteRecursively()
        }

        // SSRF / non-HTTP URLs must be rejected
        val forbiddenUrls = listOf(
            "file:///etc/passwd",
            "http://127.0.0.1:8765/mcp",
            "http://localhost/secret.glb",
            "http://169.254.169.254/latest/meta-data/",
            "http://192.168.1.1/model.glb",
            "http://10.0.0.1/model.glb"
        )
        for (url in forbiddenUrls) {
            try {
                McpModelImportHelper.validateRemoteUrlForSsrf(url)
                fail("Expected SecurityException for SSRF/unsafe URL: $url")
            } catch (_: SecurityException) {
                // Expected
            }
        }
    }

    // ---- Synthetic Binary Fixture Builders ----

    private fun putStlTriangle(
        bb: ByteBuffer,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float
    ) {
        bb.putFloat(0f); bb.putFloat(0f); bb.putFloat(1f) // normal
        bb.putFloat(x1); bb.putFloat(y1); bb.putFloat(z1)
        bb.putFloat(x2); bb.putFloat(y2); bb.putFloat(z2)
        bb.putFloat(x3); bb.putFloat(y3); bb.putFloat(z3)
        bb.putShort(0) // attribute byte count
    }

    private fun createZipBytes(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, data) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun buildSyntheticGlbWithHierarchyTextureAndAnim(): ByteArray {
        // Binary buffer layout:
        // [0..35]   3 positions (VEC3 float = 36 bytes)
        // [36..59]  3 UVs (VEC2 float = 24 bytes)
        // [60..65]  3 indices (USHORT = 6 bytes) + 2 bytes pad -> [68]
        // [68..75]  2 anim times (SCALAR float = 8 bytes)
        // [76..99]  2 anim translations (VEC3 float = 24 bytes)
        // [100..100+pngLen] embedded 1x1 PNG
        val pngOff = 100
        val pngLen = TINY_1X1_PNG_BYTES.size
        val rawBinLen = pngOff + pngLen
        val paddedBinLen = (rawBinLen + 3) and 3.inv()
        val bin = ByteArray(paddedBinLen)
        val bb = ByteBuffer.wrap(bin).order(ByteOrder.LITTLE_ENDIAN)

        // Positions
        bb.putFloat(0, 0f); bb.putFloat(4, 0f); bb.putFloat(8, 0f)
        bb.putFloat(12, 1f); bb.putFloat(16, 0f); bb.putFloat(20, 0f)
        bb.putFloat(24, 0f); bb.putFloat(28, 1f); bb.putFloat(32, 0f)
        // UVs
        bb.putFloat(36, 0f); bb.putFloat(40, 0f)
        bb.putFloat(44, 1f); bb.putFloat(48, 0f)
        bb.putFloat(52, 0f); bb.putFloat(56, 1f)
        // Indices
        bb.putShort(60, 0); bb.putShort(62, 1); bb.putShort(64, 2)
        // Anim times: 0.0s, 1.0s
        bb.putFloat(68, 0f); bb.putFloat(72, 1f)
        // Anim translations: [0,0,0] -> [0,2,0]
        bb.putFloat(76, 0f); bb.putFloat(80, 0f); bb.putFloat(84, 0f)
        bb.putFloat(88, 0f); bb.putFloat(92, 2f); bb.putFloat(96, 0f)
        // Embedded PNG
        System.arraycopy(TINY_1X1_PNG_BYTES, 0, bin, pngOff, pngLen)

        val jsonStr = """
            {
              "asset": { "version": "2.0" },
              "scene": 0,
              "scenes": [{ "nodes": [0] }],
              "nodes": [
                { "name": "RootRig", "children": [1], "translation": [0, 0, 0] },
                { "name": "GlassMirrorMesh", "mesh": 0, "skin": 0, "scale": [-1, 1, 1] }
              ],
              "skins": [{ "joints": [0] }],
              "meshes": [{
                "name": "GlassTri",
                "primitives": [{
                  "attributes": { "POSITION": 0, "TEXCOORD_0": 1 },
                  "indices": 2,
                  "material": 0
                }]
              }],
              "materials": [{
                "name": "CrystalGlass",
                "pbrMetallicRoughness": {
                  "baseColorFactor": [0.9, 0.95, 1.0, 1.0],
                  "metallicFactor": 0.0,
                  "roughnessFactor": 0.05,
                  "baseColorTexture": { "index": 0 }
                },
                "extensions": {
                  "KHR_materials_transmission": { "transmissionFactor": 0.85 },
                  "KHR_materials_ior": { "ior": 1.52 },
                  "KHR_materials_clearcoat": { "clearcoatFactor": 0.75, "clearcoatRoughnessFactor": 0.08 }
                }
              }],
              "textures": [{ "source": 0 }],
              "images": [{ "bufferView": 5, "mimeType": "image/png", "name": "glass_tint.png" }],
              "animations": [{
                "name": "FloatUp",
                "samplers": [{ "input": 3, "output": 4, "interpolation": "LINEAR" }],
                "channels": [{ "sampler": 0, "target": { "node": 0, "path": "translation" } }]
              }],
              "buffers": [{ "byteLength": $paddedBinLen }],
              "bufferViews": [
                { "buffer": 0, "byteOffset": 0, "byteLength": 36 },
                { "buffer": 0, "byteOffset": 36, "byteLength": 24 },
                { "buffer": 0, "byteOffset": 60, "byteLength": 6 },
                { "buffer": 0, "byteOffset": 68, "byteLength": 8 },
                { "buffer": 0, "byteOffset": 76, "byteLength": 24 },
                { "buffer": 0, "byteOffset": $pngOff, "byteLength": $pngLen }
              ],
              "accessors": [
                { "bufferView": 0, "componentType": 5126, "count": 3, "type": "VEC3" },
                { "bufferView": 1, "componentType": 5126, "count": 3, "type": "VEC2" },
                { "bufferView": 2, "componentType": 5123, "count": 3, "type": "SCALAR" },
                { "bufferView": 3, "componentType": 5126, "count": 2, "type": "SCALAR" },
                { "bufferView": 4, "componentType": 5126, "count": 2, "type": "VEC3" }
              ]
            }
        """.trimIndent()

        val jsonBytesRaw = jsonStr.toByteArray(StandardCharsets.UTF_8)
        val paddedJsonLen = (jsonBytesRaw.size + 3) and 3.inv()
        val jsonBytes = ByteArray(paddedJsonLen) { i -> if (i < jsonBytesRaw.size) jsonBytesRaw[i] else 0x20 }

        val totalLen = 12 + 8 + paddedJsonLen + 8 + paddedBinLen
        val out = ByteBuffer.allocate(totalLen).order(ByteOrder.LITTLE_ENDIAN)
        out.putInt(0x46546C67) // 'glTF'
        out.putInt(2)          // version
        out.putInt(totalLen)
        // JSON chunk
        out.putInt(paddedJsonLen)
        out.putInt(0x4E4F534A) // 'JSON'
        out.put(jsonBytes)
        // BIN chunk
        out.putInt(paddedBinLen)
        out.putInt(0x004E4942) // 'BIN\0'
        out.put(bin)
        return out.array()
    }

    private fun buildSyntheticBinaryFbx7400(): ByteArray {
        val out = ByteArrayOutputStream()
        // 23-byte magic + 4-byte version 7400
        out.write("Kaydara FBX Binary  \u0000\u001A\u0000".toByteArray(StandardCharsets.ISO_8859_1))
        out.write(leInt(7400))

        // Build GlobalSettings node (UpAxis = 2 Z-Up, UnitScaleFactor = 1.0 cm)
        val pUpAxis = buildFbxNode(
            "P",
            listOf(fbxPropString("UpAxis"), fbxPropString("int"), fbxPropString("Integer"), fbxPropString(""), fbxPropInt(2)),
            emptyList()
        )
        val pUnitScale = buildFbxNode(
            "P",
            listOf(fbxPropString("UnitScaleFactor"), fbxPropString("double"), fbxPropString("Number"), fbxPropString(""), fbxPropDouble(1.0)),
            emptyList()
        )
        val props70 = buildFbxNode("Properties70", emptyList(), listOf(pUpAxis, pUnitScale))
        val globalSettings = buildFbxNode("GlobalSettings", emptyList(), listOf(props70))

        // Build Objects -> Geometry with zlib-compressed Vertices (100cm quad -> 1m) & PolygonVertexIndex [0, 1, 2, ~3]
        val vertsRaw = ByteBuffer.allocate(12 * 8).order(ByteOrder.LITTLE_ENDIAN).apply {
            for (v in doubleArrayOf(0.0, 0.0, 0.0, 100.0, 0.0, 0.0, 100.0, 100.0, 0.0, 0.0, 100.0, 0.0)) putDouble(v)
        }.array()
        val polyIdxRaw = ByteBuffer.allocate(4 * 4).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0); putInt(1); putInt(2); putInt(3.inv())
        }.array()

        val verticesNode = buildFbxNode("Vertices", listOf(fbxPropZlibArray('d', 12, vertsRaw)), emptyList())
        val polyIdxNode = buildFbxNode("PolygonVertexIndex", listOf(fbxPropZlibArray('i', 4, polyIdxRaw)), emptyList())
        val geoNode = buildFbxNode(
            "Geometry",
            listOf(fbxPropLong(1001L), fbxPropString("Geometry::ZlibQuad"), fbxPropString("Mesh")),
            listOf(verticesNode, polyIdxNode)
        )
        val objectsNode = buildFbxNode("Objects", emptyList(), listOf(geoNode))

        // Write top-level nodes using accurate absolute offsets
        var offset = 27
        val gsBytes = finalizeFbxNodeAtOffset(globalSettings, offset)
        out.write(gsBytes)
        offset += gsBytes.size

        val objBytes = finalizeFbxNodeAtOffset(objectsNode, offset)
        out.write(objBytes)

        // Top-level null sentinel (13 bytes for v7400)
        out.write(ByteArray(13))
        return out.toByteArray()
    }

    private class PendingFbxNode(
        val name: String,
        val encodedProps: List<ByteArray>,
        val children: List<PendingFbxNode>
    )

    private fun buildFbxNode(name: String, props: List<ByteArray>, children: List<PendingFbxNode>) =
        PendingFbxNode(name, props, children)

    private fun finalizeFbxNodeAtOffset(node: PendingFbxNode, startOffset: Int): ByteArray {
        val nameBytes = node.name.toByteArray(StandardCharsets.UTF_8)
        val propsBytes = ByteArrayOutputStream().apply { node.encodedProps.forEach { write(it) } }.toByteArray()
        val headerAndPropsLen = 13 + nameBytes.size + propsBytes.size

        val childrenOut = ByteArrayOutputStream()
        var childCursor = startOffset + headerAndPropsLen
        for (child in node.children) {
            val cb = finalizeFbxNodeAtOffset(child, childCursor)
            childrenOut.write(cb)
            childCursor += cb.size
        }
        if (node.children.isNotEmpty()) {
            childrenOut.write(ByteArray(13)) // null sentinel
            childCursor += 13
        }
        val endOffset = childCursor

        val result = ByteArrayOutputStream()
        result.write(leInt(endOffset))
        result.write(leInt(node.encodedProps.size))
        result.write(leInt(propsBytes.size))
        result.write(nameBytes.size and 0xFF)
        result.write(nameBytes)
        result.write(propsBytes)
        result.write(childrenOut.toByteArray())
        return result.toByteArray()
    }

    private fun fbxPropString(s: String): ByteArray {
        val b = s.toByteArray(StandardCharsets.UTF_8)
        return ByteArrayOutputStream().apply {
            write('S'.code); write(leInt(b.size)); write(b)
        }.toByteArray()
    }

    private fun fbxPropInt(v: Int): ByteArray = ByteArrayOutputStream().apply {
        write('I'.code); write(leInt(v))
    }.toByteArray()

    private fun fbxPropLong(v: Long): ByteArray = ByteArrayOutputStream().apply {
        write('L'.code)
        write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putLong(v).array())
    }.toByteArray()

    private fun fbxPropDouble(v: Double): ByteArray = ByteArrayOutputStream().apply {
        write('D'.code)
        write(ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN).putDouble(v).array())
    }.toByteArray()

    private fun fbxPropZlibArray(typeCode: Char, arrayLen: Int, rawData: ByteArray): ByteArray {
        val deflater = Deflater()
        deflater.setInput(rawData)
        deflater.finish()
        val compressedOut = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            compressedOut.write(buf, 0, n)
        }
        deflater.end()
        val comp = compressedOut.toByteArray()
        return ByteArrayOutputStream().apply {
            write(typeCode.code)
            write(leInt(arrayLen))
            write(leInt(1)) // encoding = 1 (zlib)
            write(leInt(comp.size))
            write(comp)
        }.toByteArray()
    }

    private fun leInt(v: Int): ByteArray = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    companion object {
        // Minimal valid 1x1 white PNG
        private val TINY_1X1_PNG_BYTES = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x02, 0x00, 0x00, 0x00, 0x90.toByte(), 0x77, 0x53, 0xDE.toByte(),
            0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41, 0x54,
            0x08, 0xD7.toByte(), 0x63, 0xF8.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x3F,
            0x00, 0x05, 0xFE.toByte(), 0x02, 0xFE.toByte(), 0xDC.toByte(), 0xCC.toByte(), 0x59, 0xE7.toByte(),
            0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
            0xAE.toByte(), 0x42, 0x60, 0x82.toByte()
        )
    }
}
