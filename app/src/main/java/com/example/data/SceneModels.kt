package com.example.data

import org.json.JSONArray
import org.json.JSONObject

data class Vec3(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("x", x.toDouble())
        put("y", y.toDouble())
        put("z", z.toDouble())
    }

    companion object {
        val ZERO = Vec3(0f, 0f, 0f)
        val ONE = Vec3(1f, 1f, 1f)

        fun fromJson(json: JSONObject?, fallback: Vec3 = ZERO): Vec3 {
            if (json == null) return fallback
            return Vec3(
                x = json.optDouble("x", fallback.x.toDouble()).toFloat(),
                y = json.optDouble("y", fallback.y.toDouble()).toFloat(),
                z = json.optDouble("z", fallback.z.toDouble()).toFloat()
            )
        }
    }
}

enum class WorkspaceMode(val wireName: String) {
    OBJECT("object"),
    EDIT("edit");

    companion object {
        fun fromWire(value: String?): WorkspaceMode =
            entries.firstOrNull { it.wireName == value } ?: OBJECT
    }
}

enum class SelectionMode(val wireName: String, val label: String) {
    VERTEX("vertex", "Vertex"),
    EDGE("edge", "Edge"),
    FACE("face", "Face");

    companion object {
        fun fromWire(value: String?): SelectionMode =
            entries.firstOrNull { it.wireName == value } ?: FACE
    }
}

enum class ShadingMode(val wireName: String, val label: String) {
    WIREFRAME("wireframe", "Wireframe"),
    SOLID("solid", "Solid"),
    MATERIAL_PREVIEW("material", "Material");

    companion object {
        fun fromWire(value: String?): ShadingMode =
            entries.firstOrNull { it.wireName == value } ?: SOLID
    }
}

enum class TransformTool(val wireName: String) {
    SELECT("select"),
    MOVE("translate"),
    ROTATE("rotate"),
    SCALE("scale");

    companion object {
        fun fromWire(value: String?): TransformTool =
            entries.firstOrNull { it.wireName == value } ?: SELECT
    }
}

enum class AxisConstraint(val wireName: String, val label: String) {
    ALL("all", "XYZ"),
    X("x", "X"),
    Y("y", "Y"),
    Z("z", "Z");

    companion object {
        fun fromWire(value: String?): AxisConstraint =
            entries.firstOrNull { it.wireName == value } ?: ALL
    }
}

enum class CameraPreset(val wireName: String, val label: String) {
    FRONT("front", "Front"),
    BACK("back", "Back"),
    LEFT("left", "Left"),
    RIGHT("right", "Right"),
    TOP("top", "Top"),
    BOTTOM("bottom", "Bottom"),
    ISO("iso", "Iso")
}

enum class CameraProjection(val wireName: String) {
    PERSPECTIVE("perspective"),
    ORTHOGRAPHIC("orthographic");

    companion object {
        fun fromWire(value: String?): CameraProjection =
            entries.firstOrNull { it.wireName == value } ?: PERSPECTIVE
    }
}

enum class PrimitiveType(
    val wireName: String,
    val displayName: String,
    val defaultSegmentsA: Int,
    val defaultSegmentsB: Int,
    val segmentsALabel: String,
    val segmentsBLabel: String?,
    val segmentsARange: IntRange,
    val segmentsBRange: IntRange?
) {
    CUBE(
        wireName = "cube",
        displayName = "Cube",
        defaultSegmentsA = 1,
        defaultSegmentsB = 1,
        segmentsALabel = "Width/Depth Segs",
        segmentsBLabel = "Height Segs",
        segmentsARange = 1..12,
        segmentsBRange = 1..12
    ),
    UV_SPHERE(
        wireName = "uv_sphere",
        displayName = "UV Sphere",
        defaultSegmentsA = 24,
        defaultSegmentsB = 16,
        segmentsALabel = "Segments",
        segmentsBLabel = "Rings",
        segmentsARange = 8..48,
        segmentsBRange = 6..32
    ),
    CYLINDER(
        wireName = "cylinder",
        displayName = "Cylinder",
        defaultSegmentsA = 24,
        defaultSegmentsB = 1,
        segmentsALabel = "Vertices",
        segmentsBLabel = "Height Segs",
        segmentsARange = 6..48,
        segmentsBRange = 1..12
    ),
    CONE(
        wireName = "cone",
        displayName = "Cone",
        defaultSegmentsA = 24,
        defaultSegmentsB = 1,
        segmentsALabel = "Vertices",
        segmentsBLabel = "Height Segs",
        segmentsARange = 4..48,
        segmentsBRange = 1..12
    ),
    PLANE(
        wireName = "plane",
        displayName = "Plane",
        defaultSegmentsA = 1,
        defaultSegmentsB = 1,
        segmentsALabel = "Width Segs",
        segmentsBLabel = "Depth Segs",
        segmentsARange = 1..20,
        segmentsBRange = 1..20
    ),
    TORUS(
        wireName = "torus",
        displayName = "Torus",
        defaultSegmentsA = 16,
        defaultSegmentsB = 32,
        segmentsALabel = "Minor Segs",
        segmentsBLabel = "Major Segs",
        segmentsARange = 6..32,
        segmentsBRange = 12..64
    ),
    ICOSPHERE(
        wireName = "icosphere",
        displayName = "Icosphere",
        defaultSegmentsA = 1,
        defaultSegmentsB = 0,
        segmentsALabel = "Subdivisions",
        segmentsBLabel = null,
        segmentsARange = 0..4,
        segmentsBRange = null
    ),
    IMPORTED(
        wireName = "imported",
        displayName = "Imported Mesh",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    DIRECTIONAL_LIGHT(
        wireName = "directional_light",
        displayName = "Sun Light",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    POINT_LIGHT(
        wireName = "point_light",
        displayName = "Point Light",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    GROUP(
        wireName = "group",
        displayName = "Group",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    JOINT(
        wireName = "joint",
        displayName = "Joint / Bone",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    );

    val isMesh: Boolean
        get() = this != GROUP && this != JOINT && this != DIRECTIONAL_LIGHT && this != POINT_LIGHT

    val isLight: Boolean
        get() = this == DIRECTIONAL_LIGHT || this == POINT_LIGHT

    companion object {
        val creatablePrimitives: List<PrimitiveType> =
            listOf(CUBE, UV_SPHERE, CYLINDER, CONE, PLANE, TORUS, ICOSPHERE)

        val creatableLights: List<PrimitiveType> =
            listOf(DIRECTIONAL_LIGHT, POINT_LIGHT)

        fun fromWire(value: String?): PrimitiveType =
            entries.firstOrNull { it.wireName == value } ?: CUBE
    }
}

data class PrimitiveParams(
    val type: PrimitiveType,
    val segmentsA: Int = type.defaultSegmentsA,
    val segmentsB: Int = type.defaultSegmentsB,
    val colorHex: String? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("type", type.wireName)
        put("segmentsA", segmentsA)
        put("segmentsB", segmentsB)
        if (colorHex != null) put("color", colorHex)
    }
}

data class MaterialPbr(
    val baseColor: String = "#8FA3B8",
    val roughness: Float = 0.38f,
    val metallic: Float = 0.15f,
    val emissiveColor: String = "#000000",
    val emissiveIntensity: Float = 0f,
    val opacity: Float = 1f,
    val transparent: Boolean = false
) {
    fun toJson(objectId: String? = null): JSONObject = JSONObject().apply {
        if (objectId != null) put("id", objectId)
        put("baseColor", baseColor)
        put("roughness", roughness.toDouble())
        put("metallic", metallic.toDouble())
        put("emissiveColor", emissiveColor)
        put("emissiveIntensity", emissiveIntensity.toDouble())
        put("opacity", opacity.toDouble())
        put("transparent", transparent)
    }

    companion object {
        fun fromJson(json: JSONObject?, fallbackColor: String = "#8FA3B8"): MaterialPbr {
            if (json == null) return MaterialPbr(baseColor = fallbackColor)
            return MaterialPbr(
                baseColor = json.optString("baseColor", fallbackColor),
                roughness = json.optDouble("roughness", 0.38).toFloat(),
                metallic = json.optDouble("metallic", 0.15).toFloat(),
                emissiveColor = json.optString("emissiveColor", "#000000"),
                emissiveIntensity = json.optDouble("emissiveIntensity", 0.0).toFloat(),
                opacity = json.optDouble("opacity", 1.0).toFloat(),
                transparent = json.optBoolean("transparent", false)
            )
        }
    }
}

data class LightParams(
    val color: String = "#FFF4DC",
    val intensity: Float = 2.2f,
    val castShadow: Boolean = true,
    val distance: Float = 25f,
    val decay: Float = 1.4f
) {
    fun toJson(objectId: String? = null): JSONObject = JSONObject().apply {
        if (objectId != null) put("id", objectId)
        put("color", color)
        put("intensity", intensity.toDouble())
        put("castShadow", castShadow)
        put("distance", distance.toDouble())
        put("decay", decay.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject?): LightParams? {
            if (json == null) return null
            return LightParams(
                color = json.optString("color", "#FFF4DC"),
                intensity = json.optDouble("intensity", 2.2).toFloat(),
                castShadow = json.optBoolean("castShadow", true),
                distance = json.optDouble("distance", 25.0).toFloat(),
                decay = json.optDouble("decay", 1.4).toFloat()
            )
        }
    }
}

data class SceneObject(
    val id: String,
    val name: String,
    val primitiveType: PrimitiveType,
    val parentId: String? = null,
    val position: Vec3 = Vec3.ZERO,
    val rotationDeg: Vec3 = Vec3.ZERO,
    val scale: Vec3 = Vec3.ONE,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val colorHex: String = "#9AA4B2",
    val material: MaterialPbr = MaterialPbr(baseColor = colorHex),
    val light: LightParams? = null,
    val shadeSmooth: Boolean = false,
    val segmentsA: Int = 1,
    val segmentsB: Int = 1
) {
    companion object {
        fun fromJson(json: JSONObject): SceneObject {
            val fallbackColor = json.optString("color", "#9AA4B2")
            val matJson = if (json.isNull("material")) null else json.optJSONObject("material")
            val lightJson = if (json.isNull("light")) null else json.optJSONObject("light")
            return SceneObject(
                id = json.optString("id"),
                name = json.optString("name", "Object"),
                primitiveType = PrimitiveType.fromWire(json.optString("primitiveType", "cube")),
                parentId = if (json.isNull("parentId")) null else json.optString("parentId").ifBlank { null },
                position = Vec3.fromJson(json.optJSONObject("position"), Vec3.ZERO),
                rotationDeg = Vec3.fromJson(json.optJSONObject("rotationDeg"), Vec3.ZERO),
                scale = Vec3.fromJson(json.optJSONObject("scale"), Vec3.ONE),
                visible = json.optBoolean("visible", true),
                locked = json.optBoolean("locked", false),
                colorHex = fallbackColor,
                material = MaterialPbr.fromJson(matJson, fallbackColor),
                light = LightParams.fromJson(lightJson),
                shadeSmooth = json.optBoolean("shadeSmooth", false),
                segmentsA = json.optInt("segmentsA", 1),
                segmentsB = json.optInt("segmentsB", 1)
            )
        }
    }
}

data class EditState(
    val workspaceMode: WorkspaceMode = WorkspaceMode.OBJECT,
    val editObjectId: String? = null,
    val selectionMode: SelectionMode = SelectionMode.FACE,
    val selectedIndices: List<Int> = emptyList(),
    val vertexCount: Int = 0,
    val edgeCount: Int = 0,
    val faceCount: Int = 0,
    val shadeSmooth: Boolean = false,
    val selectionCentroid: Vec3? = null
) {
    val isEditMode: Boolean get() = workspaceMode == WorkspaceMode.EDIT && editObjectId != null

    companion object {
        fun fromJson(json: JSONObject?): EditState {
            if (json == null) return EditState()
            val idxArr = json.optJSONArray("selectedIndices")
            val parsedIdx = if (idxArr != null) {
                buildList {
                    for (i in 0 until idxArr.length()) {
                        add(idxArr.optInt(i))
                    }
                }
            } else emptyList()

            val centroidJson = if (json.isNull("selectionCentroid")) null else json.optJSONObject("selectionCentroid")

            return EditState(
                workspaceMode = WorkspaceMode.fromWire(json.optString("workspaceMode")),
                editObjectId = if (json.isNull("editObjectId")) null else json.optString("editObjectId").ifBlank { null },
                selectionMode = SelectionMode.fromWire(json.optString("selectionMode")),
                selectedIndices = parsedIdx,
                vertexCount = json.optInt("vertexCount", 0),
                edgeCount = json.optInt("edgeCount", 0),
                faceCount = json.optInt("faceCount", 0),
                shadeSmooth = json.optBoolean("shadeSmooth", false),
                selectionCentroid = centroidJson?.let { Vec3.fromJson(it) }
            )
        }
    }
}

data class AnimationTimelineState(
    val fps: Int = 30,
    val startFrame: Int = 0,
    val endFrame: Int = 120,
    val currentFrame: Int = 0,
    val loop: Boolean = true,
    val playing: Boolean = false,
    val trackCount: Int = 0,
    val totalKeyframes: Int = 0,
    val keyframeFrames: List<Int> = emptyList(),
    val activeObjectKeyframeFrames: List<Int> = emptyList()
) {
    companion object {
        fun fromJson(json: JSONObject?): AnimationTimelineState {
            if (json == null) return AnimationTimelineState()
            fun parseIntList(arr: JSONArray?): List<Int> = if (arr == null) emptyList() else buildList {
                for (i in 0 until arr.length()) add(arr.optInt(i))
            }
            return AnimationTimelineState(
                fps = json.optInt("fps", 30).coerceIn(12, 120),
                startFrame = json.optInt("startFrame", 0).coerceAtLeast(0),
                endFrame = json.optInt("endFrame", 120).coerceAtLeast(1),
                currentFrame = json.optInt("currentFrame", 0).coerceAtLeast(0),
                loop = json.optBoolean("loop", true),
                playing = json.optBoolean("playing", false),
                trackCount = json.optInt("trackCount", 0),
                totalKeyframes = json.optInt("totalKeyframes", 0),
                keyframeFrames = parseIntList(json.optJSONArray("keyframeFrames")),
                activeObjectKeyframeFrames = parseIntList(json.optJSONArray("activeObjectKeyframeFrames"))
            )
        }
    }
}

data class PostProcessSummary(
    val bloomEnabled: Boolean = false,
    val bloomStrength: Float = 0.75f,
    val bloomThreshold: Float = 0.72f,
    val vignette: Float = 0f,
    val chromaticAberration: Float = 0f
) {
    companion object {
        fun fromJson(json: JSONObject?): PostProcessSummary {
            if (json == null) return PostProcessSummary()
            return PostProcessSummary(
                bloomEnabled = json.optBoolean("bloomEnabled", false),
                bloomStrength = json.optDouble("bloomStrength", 0.75).toFloat(),
                bloomThreshold = json.optDouble("bloomThreshold", 0.72).toFloat(),
                vignette = json.optDouble("vignette", 0.0).toFloat(),
                chromaticAberration = json.optDouble("chromaticAberration", 0.0).toFloat()
            )
        }
    }
}

data class VfxLayerSummary(
    val id: String,
    val name: String,
    val kind: String,
    val triggerFrame: Int,
    val durationFrames: Int,
    val color: String,
    val detail: String
)

data class VfxStudioSummary(
    val layers: List<VfxLayerSummary> = emptyList(),
    val postProcess: PostProcessSummary = PostProcessSummary()
) {
    val vfxTriggerFrames: List<Int>
        get() = layers.map { it.triggerFrame }.distinct().sorted()

    companion object {
        fun fromJson(json: JSONObject?): VfxStudioSummary {
            if (json == null) return VfxStudioSummary()
            val arr = json.optJSONArray("layers")
            val layers = if (arr != null) buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VfxLayerSummary(
                            id = o.optString("id"),
                            name = o.optString("name", "VFX"),
                            kind = o.optString("kind", "emitter"),
                            triggerFrame = o.optInt("triggerFrame", 0),
                            durationFrames = o.optInt("durationFrames", 30),
                            color = o.optString("color", "#FF8833"),
                            detail = o.optString("detail", "")
                        )
                    )
                }
            } else emptyList()
            return VfxStudioSummary(
                layers = layers,
                postProcess = PostProcessSummary.fromJson(json.optJSONObject("postProcess"))
            )
        }
    }
}

data class SceneSnapshot(
    val objects: List<SceneObject> = emptyList(),
    val selectedIds: List<String> = emptyList(),
    val activeObjectId: String? = null,
    val shadingMode: ShadingMode = ShadingMode.SOLID,
    val transformTool: TransformTool = TransformTool.SELECT,
    val axisConstraint: AxisConstraint = AxisConstraint.ALL,
    val snapEnabled: Boolean = false,
    val snapStep: Float = 0.5f,
    val multiSelectEnabled: Boolean = false,
    val studioLightEnabled: Boolean = true,
    val studioLightIntensity: Float = 1.0f,
    val cameraProjection: CameraProjection = CameraProjection.PERSPECTIVE,
    val activeCameraLabel: String = "User Persp",
    val triangleCount: Int = 0,
    val animation: AnimationTimelineState = AnimationTimelineState(),
    val vfx: VfxStudioSummary = VfxStudioSummary(),
    val editState: EditState = EditState()
) {
    val activeObject: SceneObject?
        get() = activeObjectId?.let { id -> objects.firstOrNull { it.id == id } }

    companion object {
        fun fromEngineStateJson(json: JSONObject, previous: SceneSnapshot = SceneSnapshot()): SceneSnapshot {
            val objectsArray = json.optJSONArray("objects")
            val parsedObjects = if (objectsArray != null) {
                buildList {
                    for (i in 0 until objectsArray.length()) {
                        objectsArray.optJSONObject(i)?.let { add(SceneObject.fromJson(it)) }
                    }
                }
            } else {
                previous.objects
            }

            val selectedArray = json.optJSONArray("selectedIds")
            val parsedSelected = if (selectedArray != null) {
                buildList {
                    for (i in 0 until selectedArray.length()) {
                        val id = selectedArray.optString(i)
                        if (id.isNotBlank()) add(id)
                    }
                }
            } else {
                previous.selectedIds
            }

            val parsedActiveId = when {
                !json.has("activeObjectId") -> previous.activeObjectId
                json.isNull("activeObjectId") -> null
                else -> json.optString("activeObjectId").ifBlank { null }
            }

            val parsedEditState = if (json.has("editState")) {
                EditState.fromJson(json.optJSONObject("editState"))
            } else previous.editState

            return previous.copy(
                objects = parsedObjects,
                selectedIds = parsedSelected,
                activeObjectId = parsedActiveId,
                shadingMode = if (json.has("shadingMode")) {
                    ShadingMode.fromWire(json.optString("shadingMode"))
                } else previous.shadingMode,
                transformTool = if (json.has("transformTool")) {
                    TransformTool.fromWire(json.optString("transformTool"))
                } else previous.transformTool,
                axisConstraint = if (json.has("axisConstraint")) {
                    AxisConstraint.fromWire(json.optString("axisConstraint"))
                } else previous.axisConstraint,
                snapEnabled = if (json.has("snapEnabled")) {
                    json.optBoolean("snapEnabled")
                } else previous.snapEnabled,
                snapStep = if (json.has("snapStep")) {
                    json.optDouble("snapStep", previous.snapStep.toDouble()).toFloat()
                } else previous.snapStep,
                multiSelectEnabled = if (json.has("multiSelectEnabled")) {
                    json.optBoolean("multiSelectEnabled")
                } else previous.multiSelectEnabled,
                studioLightEnabled = if (json.has("studioLightEnabled")) {
                    json.optBoolean("studioLightEnabled")
                } else previous.studioLightEnabled,
                studioLightIntensity = if (json.has("studioLightIntensity")) {
                    json.optDouble("studioLightIntensity", previous.studioLightIntensity.toDouble()).toFloat()
                } else previous.studioLightIntensity,
                cameraProjection = if (json.has("cameraProjection")) {
                    CameraProjection.fromWire(json.optString("cameraProjection"))
                } else previous.cameraProjection,
                activeCameraLabel = json.optString("activeCameraLabel", previous.activeCameraLabel),
                triangleCount = json.optInt("triangleCount", previous.triangleCount),
                animation = if (json.has("animation") && !json.isNull("animation")) {
                    AnimationTimelineState.fromJson(json.optJSONObject("animation"))
                } else previous.animation,
                vfx = if (json.has("vfx") && !json.isNull("vfx")) {
                    VfxStudioSummary.fromJson(json.optJSONObject("vfx"))
                } else previous.vfx,
                editState = parsedEditState
            )
        }
    }
}

data class CommandEnvelope(
    val requestId: String,
    val command: String,
    val payload: JSONObject = JSONObject()
) {
    fun toJsonString(): String = JSONObject().apply {
        put("requestId", requestId)
        put("command", command)
        put("payload", payload)
    }.toString()
}

data class CommandResult(
    val requestId: String,
    val command: String,
    val ok: Boolean,
    val result: JSONObject = JSONObject(),
    val error: String? = null
)

data class CommandAuditEntry(
    val requestId: String,
    val command: String,
    val ok: Boolean,
    val timestampMs: Long,
    val error: String? = null
)

data class CommandHistoryEntry(
    val commandName: String,
    val beforeSnapshot: JSONObject,
    val afterSnapshot: JSONObject,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed interface EngineEvent {
    data object Ready : EngineEvent
    data class SceneStateSynced(val stateJson: JSONObject) : EngineEvent
    data class CameraUpdated(val projection: CameraProjection, val label: String) : EngineEvent
    data class EngineError(val message: String) : EngineEvent
    data class ModLog(val modId: String, val level: String, val message: String) : EngineEvent
    data class ModToast(val modId: String, val message: String) : EngineEvent
    data class ModRuntimeStatus(val modId: String, val loaded: Boolean, val error: String?) : EngineEvent
    data class ModPresetsChanged(val presetsJson: JSONArray) : EngineEvent
    data class ModUiSync(val modId: String, val controlId: String, val value: Any?) : EngineEvent
    data class SimulationStateChanged(val stateJson: JSONObject) : EngineEvent
    data class PerfMetricsUpdated(val metricsJson: JSONObject) : EngineEvent
    data class AnimationTick(val timelineJson: JSONObject) : EngineEvent
}

object CommandProtocol {
    const val SCENE_GET_STATE = "scene.getState"
    const val SCENE_RESTORE_SNAPSHOT = "scene.restoreSnapshot"
    const val SCENE_ADD_PRIMITIVE = "scene.addPrimitive"
    const val SCENE_ADD_LIGHT = "scene.addLight"
    const val SCENE_SET_STUDIO_LIGHT = "scene.setStudioLight"
    const val SCENE_GROUP_SELECTION = "scene.groupSelection"
    const val SCENE_BATCH_EXECUTE = "scene.batchExecute"
    const val SCENE_ANALYZE_SPATIAL = "scene.analyzeSpatial"

    const val MATERIAL_UPDATE = "material.update"
    const val LIGHT_UPDATE = "light.update"

    const val PROJECT_EXPORT_PBLEND = "project.exportPblend"
    const val PROJECT_LOAD_PBLEND = "project.loadPblend"
    const val IO_EXPORT_GLB = "io.exportGlb"
    const val IO_EXPORT_GLTF = "io.exportGltf"
    const val IO_EXPORT_ANIMATED_GLB = "io.exportAnimatedGlb"
    const val IO_EXPORT_OBJ = "io.exportObj"
    const val IO_EXPORT_STL = "io.exportStl"
    const val IO_IMPORT_GLTF = "io.importGltf"
    const val IO_IMPORT_OBJ = "io.importObj"

    const val WORKSPACE_SET_MODE = "workspace.setMode"

    const val EDIT_SET_SELECTION_MODE = "edit.setSelectionMode"
    const val EDIT_SELECT_INDICES = "edit.selectIndices"
    const val EDIT_SELECT_ALL = "edit.selectAll"
    const val EDIT_SELECT_FACES_BY_NORMAL = "edit.selectFacesByNormal"
    const val EDIT_EXTRUDE = "edit.extrude"
    const val EDIT_INSET = "edit.inset"
    const val EDIT_SUBDIVIDE = "edit.subdivide"
    const val EDIT_DELETE = "edit.delete"
    const val EDIT_MERGE_VERTICES = "edit.mergeVertices"
    const val EDIT_SET_SHADE_SMOOTH = "edit.setShadeSmooth"
    const val EDIT_TRANSFORM_SELECTION = "edit.transformSelection"
    const val EDIT_SET_INTERACTIVE_TOOL = "edit.setInteractiveTool"
    const val EDIT_PREVIEW_LOOP_CUT = "edit.previewLoopCut"
    const val EDIT_LOOP_CUT = "edit.loopCut"
    const val EDIT_KNIFE_SPLIT = "edit.knifeSplit"
    const val EDIT_MERGE_BY_DISTANCE = "edit.mergeByDistance"

    const val MESH_JOIN = "mesh.join"
    const val MESH_BOOLEAN = "mesh.boolean"
    const val MESH_BISECT = "mesh.bisect"
    const val MESH_SEPARATE = "mesh.separate"

    const val OBJECT_SELECT = "object.select"
    const val OBJECT_SET_TRANSFORM = "object.setTransform"
    const val OBJECT_RESET_TRANSFORM = "object.resetTransform"
    const val OBJECT_RENAME = "object.rename"
    const val OBJECT_SET_VISIBILITY = "object.setVisibility"
    const val OBJECT_SET_LOCKED = "object.setLocked"
    const val OBJECT_SET_COLOR = "object.setColor"
    const val OBJECT_SET_SHADE_SMOOTH = "object.setShadeSmooth"
    const val OBJECT_DUPLICATE = "object.duplicate"
    const val OBJECT_DELETE = "object.delete"
    const val OBJECT_SET_PARENT = "object.setParent"

    const val VIEWPORT_SET_SHADING = "viewport.setShading"
    const val VIEWPORT_SET_DISPLAY = "viewport.setDisplay"
    const val VIEWPORT_SET_TOOL = "viewport.setTool"
    const val VIEWPORT_SET_AXIS_CONSTRAINT = "viewport.setAxisConstraint"
    const val VIEWPORT_SET_SNAP = "viewport.setSnap"
    const val VIEWPORT_SET_MULTI_SELECT = "viewport.setMultiSelect"
    const val VIEWPORT_SET_LAYOUT = "viewport.setLayout"
    const val VIEWPORT_CAPTURE_SCREENSHOT = "viewport.captureScreenshot"
    const val VIEWPORT_CAPTURE_MULTIVIEW = "viewport.captureMultiview"
    const val VIEWPORT_CAPTURE_STORYBOARD = "viewport.captureStoryboard"

    const val CAMERA_SET_PRESET = "camera.setPreset"
    const val CAMERA_SET_CUSTOM = "camera.setCustom"
    const val CAMERA_GET_STATE = "camera.getState"
    const val CAMERA_BOOKMARKS = "camera.bookmarks"
    const val CAMERA_SET_PROJECTION = "camera.setProjection"
    const val CAMERA_FRAME_SELECTED = "camera.frameSelected"
    const val CAMERA_RESET = "camera.reset"

    const val MOD_LOAD = "mod.load"
    const val MOD_UNLOAD = "mod.unload"
    const val MOD_ACTION = "mod.action"
    const val MOD_INVOKE_MCP_TOOL = "mod.invokeMcpTool"
    const val MOD_APPLY_MATERIAL_PRESET = "mod.applyMaterialPreset"
    const val SIMULATION_CONTROL = "simulation.control"

    const val ANIMATION_CONFIGURE_TIMELINE = "animation.configureTimeline"
    const val ANIMATION_SET_KEYFRAMES = "animation.setKeyframes"
    const val ANIMATION_CAPTURE_CURRENT_KEYFRAMES = "animation.captureCurrentKeyframes"
    const val ANIMATION_REMOVE_KEYFRAMES_AT_FRAME = "animation.removeKeyframesAtFrame"
    const val ANIMATION_APPLY_PRESET = "animation.applyPreset"
    const val RIG_SETUP_PIVOT = "rig.setupPivot"
    const val VFX_CREATE_EMITTER = "vfx.createEmitter"
    const val VFX_CREATE_BEAM_OR_TRAIL = "vfx.createBeamOrTrail"
    const val VFX_TRIGGER_SCREEN_FX = "vfx.triggerScreenFx"
    const val VFX_SPAWN_PRESET = "vfx.spawnPreset"
    const val VFX_UPDATE_LAYER = "vfx.updateLayer"
    const val VFX_REMOVE_LAYER = "vfx.removeLayer"
}
