package com.example.importer

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

enum class ModelFormat(val label: String) {
    GLB("glTF Binary (.glb)"),
    GLTF("glTF JSON (.gltf)"),
    OBJ("Wavefront OBJ (.obj)"),
    STL_BINARY("Binary STL (.stl)"),
    STL_ASCII("ASCII STL (.stl)"),
    FBX_BINARY("Binary FBX (.fbx)"),
    FBX_ASCII("ASCII FBX (.fbx)"),
    PLY("Stanford PLY (.ply)"),
    DAE("COLLADA (.dae)"),
    ZIP("ZIP Archive (.zip)"),
    UNKNOWN("Unknown")
}

enum class UpAxisOption(val wireValue: String, val displayLabel: String) {
    AUTO("auto", "Auto"),
    Y_UP("y_up", "Y-Up"),
    Z_UP_TO_Y_UP("z_up", "Z-Up → Y-Up");

    companion object {
        fun fromWire(value: String?): UpAxisOption = when (value?.trim()?.lowercase(Locale.US)) {
            "y_up", "y", "yup" -> Y_UP
            "z_up", "z", "zup", "z_up_to_y_up" -> Z_UP_TO_Y_UP
            else -> AUTO
        }
    }
}

data class ImportOptions(
    val autoScale: Boolean = true,
    val groundToFloor: Boolean = true,
    val upAxis: UpAxisOption = UpAxisOption.AUTO,
    val mergeIntoSingleObject: Boolean = false,
    val autoFocusCamera: Boolean = true,
    val positionOffset: FloatArray = floatArrayOf(0f, 0f, 0f),
    val namePrefix: String = "",
    val maxTextureDimension: Int = 2048,
    val highPolyThresholdTriangles: Int = 50_000
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ImportOptions) return false
        return autoScale == other.autoScale &&
            groundToFloor == other.groundToFloor &&
            upAxis == other.upAxis &&
            mergeIntoSingleObject == other.mergeIntoSingleObject &&
            autoFocusCamera == other.autoFocusCamera &&
            positionOffset.contentEquals(other.positionOffset) &&
            namePrefix == other.namePrefix &&
            maxTextureDimension == other.maxTextureDimension &&
            highPolyThresholdTriangles == other.highPolyThresholdTriangles
    }

    override fun hashCode(): Int {
        var result = autoScale.hashCode()
        result = 31 * result + groundToFloor.hashCode()
        result = 31 * result + upAxis.hashCode()
        result = 31 * result + mergeIntoSingleObject.hashCode()
        result = 31 * result + autoFocusCamera.hashCode()
        result = 31 * result + positionOffset.contentHashCode()
        result = 31 * result + namePrefix.hashCode()
        result = 31 * result + maxTextureDimension
        result = 31 * result + highPolyThresholdTriangles
        return result
    }
}

enum class ImportSeverity(val wireValue: String) {
    INFO("info"),
    WARNING("warning"),
    ERROR("error")
}

data class ImportIssue(
    val severity: ImportSeverity,
    val code: String,
    val message: String
)

data class BoundingBox3(
    val minX: Float,
    val minY: Float,
    val minZ: Float,
    val maxX: Float,
    val maxY: Float,
    val maxZ: Float
) {
    val sizeX: Float get() = (maxX - minX).coerceAtLeast(0f)
    val sizeY: Float get() = (maxY - minY).coerceAtLeast(0f)
    val sizeZ: Float get() = (maxZ - minZ).coerceAtLeast(0f)
    val maxExtent: Float get() = maxOf(sizeX, sizeY, sizeZ)
    val centerX: Float get() = (minX + maxX) * 0.5f
    val centerY: Float get() = (minY + maxY) * 0.5f
    val centerZ: Float get() = (minZ + maxZ) * 0.5f

    fun toJson(): JsonObject = buildJsonObject {
        put("min", buildJsonArray { add(JsonPrimitive(minX)); add(JsonPrimitive(minY)); add(JsonPrimitive(minZ)) })
        put("max", buildJsonArray { add(JsonPrimitive(maxX)); add(JsonPrimitive(maxY)); add(JsonPrimitive(maxZ)) })
        put("size", buildJsonArray { add(JsonPrimitive(sizeX)); add(JsonPrimitive(sizeY)); add(JsonPrimitive(sizeZ)) })
    }

    companion object {
        val EMPTY = BoundingBox3(0f, 0f, 0f, 0f, 0f, 0f)
    }
}

data class ImportedTexture(
    val id: String,
    val name: String,
    val mimeType: String,
    val dataUri: String,
    val width: Int,
    val height: Int,
    val downscaled: Boolean = false
)

data class ImportedMaterial(
    val name: String = "ImportedMaterial",
    val baseColorHex: String = "#CCCCCC",
    val metallic: Float = 0.0f,
    val roughness: Float = 0.55f,
    val opacity: Float = 1.0f,
    val transparent: Boolean = false,
    val alphaCutoff: Float = 0.0f,
    val doubleSided: Boolean = false,
    val unlit: Boolean = false,
    val emissiveHex: String = "#000000",
    val emissiveIntensity: Float = 0.0f,
    val transmission: Float = 0.0f,
    val ior: Float = 1.5f,
    val thickness: Float = 0.0f,
    val attenuationColorHex: String = "#FFFFFF",
    val attenuationDistance: Float = 0.0f,
    val clearcoat: Float = 0.0f,
    val clearcoatRoughness: Float = 0.0f,
    val sheen: Float = 0.0f,
    val sheenRoughness: Float = 0.5f,
    val sheenColorHex: String = "#FFFFFF",
    val iridescence: Float = 0.0f,
    val uvScale: FloatArray = floatArrayOf(1f, 1f),
    val uvOffset: FloatArray = floatArrayOf(0f, 0f),
    val uvRotation: Float = 0f,
    val baseColorTextureId: String? = null,
    val normalTextureId: String? = null,
    val roughnessTextureId: String? = null,
    val metallicTextureId: String? = null,
    val emissiveTextureId: String? = null,
    val occlusionTextureId: String? = null
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("name", name)
        put("color", baseColorHex)
        put("metalness", metallic.coerceIn(0f, 1f))
        put("roughness", roughness.coerceIn(0.02f, 1f))
        put("opacity", opacity.coerceIn(0f, 1f))
        put("transparent", transparent || opacity < 0.999f)
        if (alphaCutoff > 0f) put("alphaTest", alphaCutoff.coerceIn(0f, 1f))
        put("doubleSided", doubleSided)
        put("unlit", unlit)
        put("emissive", emissiveHex)
        put("emissiveIntensity", emissiveIntensity.coerceAtLeast(0f))
        put("transmission", transmission.coerceIn(0f, 1f))
        put("ior", ior.coerceIn(1.0f, 2.5f))
        put("thickness", thickness.coerceAtLeast(0f))
        put("attenuationColor", attenuationColorHex)
        put("attenuationDistance", attenuationDistance.coerceAtLeast(0f))
        put("clearcoat", clearcoat.coerceIn(0f, 1f))
        put("clearcoatRoughness", clearcoatRoughness.coerceIn(0f, 1f))
        put("sheen", sheen.coerceIn(0f, 1f))
        put("sheenRoughness", sheenRoughness.coerceIn(0f, 1f))
        put("sheenColor", sheenColorHex)
        put("iridescence", iridescence.coerceIn(0f, 1f))
        put("uvScale", buildJsonArray { add(JsonPrimitive(uvScale[0])); add(JsonPrimitive(uvScale[1])) })
        put("uvOffset", buildJsonArray { add(JsonPrimitive(uvOffset[0])); add(JsonPrimitive(uvOffset[1])) })
        put("uvRotation", uvRotation)
        baseColorTextureId?.let { put("baseColorTextureId", it) }
        normalTextureId?.let { put("normalTextureId", it) }
        roughnessTextureId?.let { put("roughnessTextureId", it) }
        metallicTextureId?.let { put("metallicTextureId", it) }
        emissiveTextureId?.let { put("emissiveTextureId", it) }
        occlusionTextureId?.let { put("occlusionTextureId", it) }
    }
}

data class ImportedMeshData(
    val name: String,
    val positions: FloatArray,               // length = vertexCount * 3
    val normals: FloatArray? = null,         // length = vertexCount * 3
    val uvs: FloatArray? = null,             // length = vertexCount * 2
    val colors: FloatArray? = null,          // length = vertexCount * 3 (RGB 0..1)
    val indices: IntArray,                   // triangle indices (length % 3 == 0)
    val polygonFaces: List<IntArray>? = null, // optional original quads/ngons for EditableMesh
    val material: ImportedMaterial = ImportedMaterial(),
    val readOnlyRenderMesh: Boolean = false
) {
    val vertexCount: Int get() = positions.size / 3
    val triangleCount: Int get() = indices.size / 3
    val faceCount: Int get() = polygonFaces?.size ?: triangleCount
}

data class ImportedNode(
    val nodeId: String,
    val name: String,
    val parentNodeId: String? = null,
    val position: FloatArray = floatArrayOf(0f, 0f, 0f),
    val rotationEuler: FloatArray = floatArrayOf(0f, 0f, 0f), // XYZ radians
    val scale: FloatArray = floatArrayOf(1f, 1f, 1f),
    val mesh: ImportedMeshData? = null
)

data class ImportedKeyframe(
    val timeSec: Float,
    val values: FloatArray // 3 floats for translation/scale, 4 floats (x,y,z,w) for rotation
)

data class ImportedAnimationTrack(
    val clipName: String,
    val targetNodeId: String,
    val property: String, // "position" | "rotation" | "scale"
    val keyframes: List<ImportedKeyframe>
)

data class ImportReport(
    val sourceName: String,
    val detectedFormat: ModelFormat,
    val objectCount: Int,
    val totalVertices: Int,
    val totalTriangles: Int,
    val totalFaces: Int,
    val materialCount: Int,
    val textureCount: Int,
    val animationTrackCount: Int,
    val boundingBox: BoundingBox3,
    val appliedScaleFactor: Float,
    val convertedZUpToYUp: Boolean,
    val groundedToFloor: Boolean,
    val highPolyReadOnlyCount: Int,
    val issues: List<ImportIssue>
) {
    val warnings: List<ImportIssue> get() = issues.filter { it.severity == ImportSeverity.WARNING }
    val errors: List<ImportIssue> get() = issues.filter { it.severity == ImportSeverity.ERROR }

    fun toJson(): JsonObject = buildJsonObject {
        put("source_name", sourceName)
        put("detected_format", detectedFormat.name)
        put("format_label", detectedFormat.label)
        put("object_count", objectCount)
        put("total_vertices", totalVertices)
        put("total_triangles", totalTriangles)
        put("total_faces", totalFaces)
        put("material_count", materialCount)
        put("texture_count", textureCount)
        put("animation_track_count", animationTrackCount)
        put("bounding_box", boundingBox.toJson())
        put("applied_scale_factor", appliedScaleFactor)
        put("converted_z_up_to_y_up", convertedZUpToYUp)
        put("grounded_to_floor", groundedToFloor)
        put("high_poly_read_only_count", highPolyReadOnlyCount)
        put("issues", buildJsonArray {
            for (issue in issues) {
                add(buildJsonObject {
                    put("severity", issue.severity.wireValue)
                    put("code", issue.code)
                    put("message", issue.message)
                })
            }
        })
    }
}

data class ImportedScenePackage(
    val nodes: List<ImportedNode>,
    val textures: Map<String, ImportedTexture>,
    val animations: List<ImportedAnimationTrack>,
    val report: ImportReport,
    val autoFocusCamera: Boolean = true
) {
    fun toSceneCommandJson(): JsonObject = buildJsonObject {
        put("sourceName", report.sourceName)
        put("format", report.detectedFormat.name)
        put("autoFocusCamera", autoFocusCamera)
        put("textures", buildJsonObject {
            for ((id, tex) in textures) {
                put(id, buildJsonObject {
                    put("name", tex.name)
                    put("mimeType", tex.mimeType)
                    put("dataUri", tex.dataUri)
                    put("width", tex.width)
                    put("height", tex.height)
                })
            }
        })
        put("nodes", buildJsonArray {
            for (node in nodes) {
                add(buildJsonObject {
                    put("nodeId", node.nodeId)
                    put("name", node.name)
                    node.parentNodeId?.let { put("parentNodeId", it) }
                    put("position", floatArrayToJson(node.position))
                    put("rotation", floatArrayToJson(node.rotationEuler))
                    put("scale", floatArrayToJson(node.scale))
                    val m = node.mesh
                    if (m != null) {
                        put("mesh", buildJsonObject {
                            put("name", m.name)
                            put("readOnlyRenderMesh", m.readOnlyRenderMesh)
                            put("positions", floatArrayToJson(m.positions))
                            m.normals?.let { put("normals", floatArrayToJson(it)) }
                            m.uvs?.let { put("uvs", floatArrayToJson(it)) }
                            m.colors?.let { put("colors", floatArrayToJson(it)) }
                            put("indices", intArrayToJson(m.indices))
                            if (!m.readOnlyRenderMesh && !m.polygonFaces.isNullOrEmpty()) {
                                put("faces", buildJsonArray {
                                    for (face in m.polygonFaces) {
                                        add(intArrayToJson(face))
                                    }
                                })
                            }
                            put("material", m.material.toJson())
                        })
                    }
                })
            }
        })
        if (animations.isNotEmpty()) {
            put("animations", buildJsonArray {
                for (track in animations) {
                    add(buildJsonObject {
                        put("clipName", track.clipName)
                        put("targetNodeId", track.targetNodeId)
                        put("property", track.property)
                        put("keyframes", buildJsonArray {
                            for (kf in track.keyframes) {
                                add(buildJsonObject {
                                    put("time", kf.timeSec)
                                    put("values", floatArrayToJson(kf.values))
                                })
                            }
                        })
                    })
                }
            })
        }
        put("report", report.toJson())
    }
}

typealias ImportProgressCallback = (progress: Float, stage: String) -> Unit

internal fun floatArrayToJson(arr: FloatArray): JsonArray = buildJsonArray {
    for (v in arr) {
        val safe = if (v.isFinite()) v else 0f
        add(JsonPrimitive(safe))
    }
}

internal fun intArrayToJson(arr: IntArray): JsonArray = buildJsonArray {
    for (v in arr) {
        add(JsonPrimitive(v))
    }
}

internal fun rgbFloatToHex(r: Float, g: Float, b: Float): String {
    val ri = (r.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val gi = (g.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
    val bi = (b.coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)
    return String.format(Locale.US, "#%02X%02X%02X", ri, gi, bi)
}
