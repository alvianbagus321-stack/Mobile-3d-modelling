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
    ),
    PARTICLE_EMITTER(
        wireName = "particle_emitter",
        displayName = "Particle Emitter",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    FLUID_DOMAIN(
        wireName = "fluid_domain",
        displayName = "Fluid Domain",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    FLUID_INFLOW(
        wireName = "fluid_inflow",
        displayName = "Fluid Inflow",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    FLUID_OUTFLOW(
        wireName = "fluid_outflow",
        displayName = "Fluid Outflow",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    ),
    FORCE_FIELD(
        wireName = "force_field",
        displayName = "Force Field",
        defaultSegmentsA = 0,
        defaultSegmentsB = 0,
        segmentsALabel = "Segments",
        segmentsBLabel = null,
        segmentsARange = 0..0,
        segmentsBRange = null
    );

    val isMesh: Boolean
        get() = this != GROUP &&
            this != JOINT &&
            this != DIRECTIONAL_LIGHT &&
            this != POINT_LIGHT &&
            this != PARTICLE_EMITTER &&
            this != FLUID_DOMAIN &&
            this != FLUID_INFLOW &&
            this != FLUID_OUTFLOW &&
            this != FORCE_FIELD

    val isLight: Boolean
        get() = this == DIRECTIONAL_LIGHT || this == POINT_LIGHT

    val isParticleEmitter: Boolean
        get() = this == PARTICLE_EMITTER

    val isPhysicsFluidHelper: Boolean
        get() = this == FLUID_DOMAIN || this == FLUID_INFLOW || this == FLUID_OUTFLOW || this == FORCE_FIELD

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
    val presetId: String? = null,
    val baseColor: String = "#8FA3B8",
    val roughness: Float = 0.38f,
    val metallic: Float = 0.12f,
    val emissiveColor: String = "#000000",
    val emissiveIntensity: Float = 0f,
    val opacity: Float = 1f,
    val transparent: Boolean = false,
    val transmission: Float = 0f,
    val ior: Float = 1.5f,
    val thickness: Float = 0f,
    val attenuationColor: String = "#FFFFFF",
    val attenuationDistance: Float = 5.0f,
    val clearcoat: Float = 0f,
    val clearcoatRoughness: Float = 0.1f,
    val sheen: Float = 0f,
    val sheenRoughness: Float = 0.5f,
    val sheenColor: String = "#FFFFFF",
    val iridescence: Float = 0f,
    val iridescenceIOR: Float = 1.3f,
    val envMapIntensity: Float = 1.15f,
    val doubleSided: Boolean = false,
    val uvRepeatU: Float = 1f,
    val uvRepeatV: Float = 1f,
    val bumpScale: Float = 0.035f
) {
    fun toJson(objectId: String? = null, objectIds: List<String>? = null): JSONObject = JSONObject().apply {
        if (!objectIds.isNullOrEmpty()) {
            put("ids", JSONArray(objectIds))
        } else if (objectId != null) {
            put("id", objectId)
        }
        if (presetId != null) put("presetId", presetId)
        put("baseColor", baseColor)
        put("roughness", roughness.toDouble())
        put("metallic", metallic.toDouble())
        put("emissiveColor", emissiveColor)
        put("emissiveIntensity", emissiveIntensity.toDouble())
        put("opacity", opacity.toDouble())
        put("transparent", transparent)
        put("transmission", transmission.toDouble())
        put("ior", ior.toDouble())
        put("thickness", thickness.toDouble())
        put("attenuationColor", attenuationColor)
        put("attenuationDistance", attenuationDistance.toDouble())
        put("clearcoat", clearcoat.toDouble())
        put("clearcoatRoughness", clearcoatRoughness.toDouble())
        put("sheen", sheen.toDouble())
        put("sheenRoughness", sheenRoughness.toDouble())
        put("sheenColor", sheenColor)
        put("iridescence", iridescence.toDouble())
        put("iridescenceIOR", iridescenceIOR.toDouble())
        put("envMapIntensity", envMapIntensity.toDouble())
        put("doubleSided", doubleSided)
        put("uvRepeat", JSONArray().put(uvRepeatU.toDouble()).put(uvRepeatV.toDouble()))
        put("uvRepeatU", uvRepeatU.toDouble())
        put("uvRepeatV", uvRepeatV.toDouble())
        put("bumpScale", bumpScale.toDouble())
    }

    companion object {
        fun fromJson(json: JSONObject?, fallbackColor: String = "#8FA3B8"): MaterialPbr {
            if (json == null) return MaterialPbr(baseColor = fallbackColor)
            val uvArr = json.optJSONArray("uvRepeat")
            val uvU = if (uvArr != null && uvArr.length() >= 2) {
                uvArr.optDouble(0, 1.0).toFloat()
            } else {
                json.optDouble("uvRepeatU", 1.0).toFloat()
            }
            val uvV = if (uvArr != null && uvArr.length() >= 2) {
                uvArr.optDouble(1, 1.0).toFloat()
            } else {
                json.optDouble("uvRepeatV", 1.0).toFloat()
            }
            val rawPreset = if (json.isNull("presetId")) null else json.optString("presetId").ifBlank { null }
            return MaterialPbr(
                presetId = rawPreset,
                baseColor = json.optString("baseColor", fallbackColor),
                roughness = json.optDouble("roughness", 0.38).toFloat(),
                metallic = json.optDouble("metallic", 0.12).toFloat(),
                emissiveColor = json.optString("emissiveColor", "#000000"),
                emissiveIntensity = json.optDouble("emissiveIntensity", 0.0).toFloat(),
                opacity = json.optDouble("opacity", 1.0).toFloat(),
                transparent = json.optBoolean("transparent", false),
                transmission = json.optDouble("transmission", 0.0).toFloat(),
                ior = json.optDouble("ior", 1.5).toFloat(),
                thickness = json.optDouble("thickness", 0.0).toFloat(),
                attenuationColor = json.optString("attenuationColor", "#FFFFFF"),
                attenuationDistance = json.optDouble("attenuationDistance", 5.0).toFloat(),
                clearcoat = json.optDouble("clearcoat", 0.0).toFloat(),
                clearcoatRoughness = json.optDouble("clearcoatRoughness", 0.1).toFloat(),
                sheen = json.optDouble("sheen", 0.0).toFloat(),
                sheenRoughness = json.optDouble("sheenRoughness", 0.5).toFloat(),
                sheenColor = json.optString("sheenColor", "#FFFFFF"),
                iridescence = json.optDouble("iridescence", 0.0).toFloat(),
                iridescenceIOR = json.optDouble("iridescenceIOR", 1.3).toFloat(),
                envMapIntensity = json.optDouble("envMapIntensity", 1.15).toFloat(),
                doubleSided = json.optBoolean("doubleSided", false),
                uvRepeatU = uvU,
                uvRepeatV = uvV,
                bumpScale = json.optDouble("bumpScale", 0.035).toFloat()
            )
        }
    }
}

data class EnvironmentState(
    val preset: String = "studio_softbox",
    val intensity: Float = 1.0f
) {
    companion object {
        fun fromJson(json: JSONObject?, fallback: EnvironmentState = EnvironmentState()): EnvironmentState {
            if (json == null) return fallback
            return EnvironmentState(
                preset = json.optString("preset", fallback.preset).ifBlank { fallback.preset },
                intensity = json.optDouble("intensity", fallback.intensity.toDouble()).toFloat()
            )
        }
    }
}

data class LightParams(
    val color: String = "#FFF4DC",
    val intensity: Float = 4.5f,
    val castShadow: Boolean = true,
    val distance: Float = 36f,
    val decay: Float = 1.0f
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
                intensity = json.optDouble("intensity", 4.5).toFloat(),
                castShadow = json.optBoolean("castShadow", true),
                distance = json.optDouble("distance", 36.0).toFloat(),
                decay = json.optDouble("decay", 1.0).toFloat()
            )
        }
    }
}

data class ParticleEmitterConfig(
    val preset: String = "fire",
    val sprite: String = "soft_glow",
    val maxParticles: Int = 300,
    val mode: String = "continuous",
    val rate: Float = 80f,
    val burstCount: Int = 80,
    val loop: Boolean = true,
    val loopInterval: Float = 2.0f,
    val playing: Boolean = true,
    val shape: String = "cone",
    val shapeRadius: Float = 0.35f,
    val shapeSize: Vec3 = Vec3(1f, 1f, 1f),
    val lifetimeMin: Float = 0.7f,
    val lifetimeMax: Float = 1.4f,
    val speedMin: Float = 1.2f,
    val speedMax: Float = 2.6f,
    val direction: Vec3 = Vec3(0f, 1f, 0f),
    val spreadAngle: Float = 24f,
    val gravity: Vec3 = Vec3(0f, 0.8f, 0f),
    val drag: Float = 0.4f,
    val turbulenceStrength: Float = 0.8f,
    val turbulenceFrequency: Float = 1.5f,
    val worldSpace: Boolean = true,
    val floorCollisionEnabled: Boolean = false,
    val floorY: Float = 0f,
    val floorBounciness: Float = 0.5f,
    val sizeStart: Float = 0.35f,
    val sizeMid: Float = 0.75f,
    val sizeEnd: Float = 0.12f,
    val colorOverLife: List<String> = listOf("#ffffff", "#ffbb33", "#ff3300"),
    val opacityStart: Float = 0.1f,
    val opacityMid: Float = 0.95f,
    val opacityEnd: Float = 0.0f,
    val rotationSpeed: Float = 1.2f,
    val blending: String = "additive"
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("preset", preset)
        put("sprite", sprite)
        put("maxParticles", maxParticles)
        put("mode", mode)
        put("rate", rate.toDouble())
        put("burstCount", burstCount)
        put("loop", loop)
        put("loopInterval", loopInterval.toDouble())
        put("playing", playing)
        put("shape", shape)
        put("shapeRadius", shapeRadius.toDouble())
        put("shapeSize", JSONArray().put(shapeSize.x.toDouble()).put(shapeSize.y.toDouble()).put(shapeSize.z.toDouble()))
        put("lifetime", JSONArray().put(lifetimeMin.toDouble()).put(lifetimeMax.toDouble()))
        put("speed", JSONArray().put(speedMin.toDouble()).put(speedMax.toDouble()))
        put("direction", JSONArray().put(direction.x.toDouble()).put(direction.y.toDouble()).put(direction.z.toDouble()))
        put("spreadAngle", spreadAngle.toDouble())
        put("gravity", JSONArray().put(gravity.x.toDouble()).put(gravity.y.toDouble()).put(gravity.z.toDouble()))
        put("drag", drag.toDouble())
        put(
            "turbulence",
            JSONObject()
                .put("strength", turbulenceStrength.toDouble())
                .put("frequency", turbulenceFrequency.toDouble())
        )
        put("worldSpace", worldSpace)
        put(
            "floorCollision",
            JSONObject()
                .put("enabled", floorCollisionEnabled)
                .put("floorY", floorY.toDouble())
                .put("bounciness", floorBounciness.toDouble())
        )
        put("sizeOverLife", JSONArray().put(sizeStart.toDouble()).put(sizeMid.toDouble()).put(sizeEnd.toDouble()))
        put("colorOverLife", JSONArray(colorOverLife))
        put("opacityOverLife", JSONArray().put(opacityStart.toDouble()).put(opacityMid.toDouble()).put(opacityEnd.toDouble()))
        put("rotationSpeed", rotationSpeed.toDouble())
        put("blending", blending)
    }

    companion object {
        val PRESETS = listOf(
            "fire" to "Fire",
            "smoke" to "Smoke",
            "sparks" to "Sparks",
            "magic_aura" to "Magic Aura",
            "explosion_burst" to "Explosion",
            "snow_rain" to "Snow / Rain",
            "confetti" to "Confetti"
        )

        val SHAPES = listOf("point", "sphere", "box", "cone", "ring", "mesh_surface")
        val SPRITES = listOf("soft_glow", "spark", "smoke_puff", "ring", "star", "square", "raindrop")

        fun fromJson(json: JSONObject?): ParticleEmitterConfig? {
            if (json == null) return null
            val shapeSizeArr = json.optJSONArray("shapeSize")
            val lifeArr = json.optJSONArray("lifetime")
            val speedArr = json.optJSONArray("speed")
            val dirArr = json.optJSONArray("direction")
            val gravArr = json.optJSONArray("gravity")
            val turbObj = json.optJSONObject("turbulence")
            val floorObj = json.optJSONObject("floorCollision")
            val sizeArr = json.optJSONArray("sizeOverLife")
            val opArr = json.optJSONArray("opacityOverLife")
            val colArr = json.optJSONArray("colorOverLife")

            val colors = buildList {
                if (colArr != null) {
                    for (i in 0 until colArr.length()) {
                        val s = colArr.optString(i)
                        if (s.isNotBlank()) add(s)
                    }
                }
            }.ifEmpty { listOf("#ffffff", "#ffbb33", "#ff3300") }

            return ParticleEmitterConfig(
                preset = json.optString("preset", "custom"),
                sprite = json.optString("sprite", "soft_glow"),
                maxParticles = json.optInt("maxParticles", 300),
                mode = json.optString("mode", "continuous"),
                rate = json.optDouble("rate", 80.0).toFloat(),
                burstCount = json.optInt("burstCount", 80),
                loop = json.optBoolean("loop", true),
                loopInterval = json.optDouble("loopInterval", 2.0).toFloat(),
                playing = json.optBoolean("playing", true),
                shape = json.optString("shape", "cone"),
                shapeRadius = json.optDouble("shapeRadius", 0.35).toFloat(),
                shapeSize = if (shapeSizeArr != null && shapeSizeArr.length() >= 3) {
                    Vec3(
                        shapeSizeArr.optDouble(0, 1.0).toFloat(),
                        shapeSizeArr.optDouble(1, 1.0).toFloat(),
                        shapeSizeArr.optDouble(2, 1.0).toFloat()
                    )
                } else Vec3.ONE,
                lifetimeMin = lifeArr?.optDouble(0, 0.7)?.toFloat() ?: 0.7f,
                lifetimeMax = lifeArr?.optDouble(1, 1.4)?.toFloat() ?: 1.4f,
                speedMin = speedArr?.optDouble(0, 1.2)?.toFloat() ?: 1.2f,
                speedMax = speedArr?.optDouble(1, 2.6)?.toFloat() ?: 2.6f,
                direction = if (dirArr != null && dirArr.length() >= 3) {
                    Vec3(
                        dirArr.optDouble(0, 0.0).toFloat(),
                        dirArr.optDouble(1, 1.0).toFloat(),
                        dirArr.optDouble(2, 0.0).toFloat()
                    )
                } else Vec3(0f, 1f, 0f),
                spreadAngle = json.optDouble("spreadAngle", 24.0).toFloat(),
                gravity = if (gravArr != null && gravArr.length() >= 3) {
                    Vec3(
                        gravArr.optDouble(0, 0.0).toFloat(),
                        gravArr.optDouble(1, 0.8).toFloat(),
                        gravArr.optDouble(2, 0.0).toFloat()
                    )
                } else Vec3(0f, 0.8f, 0f),
                drag = json.optDouble("drag", 0.4).toFloat(),
                turbulenceStrength = turbObj?.optDouble("strength", 0.8)?.toFloat() ?: 0.8f,
                turbulenceFrequency = turbObj?.optDouble("frequency", 1.5)?.toFloat() ?: 1.5f,
                worldSpace = json.optBoolean("worldSpace", true),
                floorCollisionEnabled = floorObj?.optBoolean("enabled", false) ?: false,
                floorY = floorObj?.optDouble("floorY", 0.0)?.toFloat() ?: 0f,
                floorBounciness = floorObj?.optDouble("bounciness", 0.5)?.toFloat() ?: 0.5f,
                sizeStart = sizeArr?.optDouble(0, 0.35)?.toFloat() ?: 0.35f,
                sizeMid = sizeArr?.optDouble(1, 0.75)?.toFloat() ?: 0.75f,
                sizeEnd = sizeArr?.optDouble(2, 0.12)?.toFloat() ?: 0.12f,
                colorOverLife = colors,
                opacityStart = opArr?.optDouble(0, 0.1)?.toFloat() ?: 0.1f,
                opacityMid = opArr?.optDouble(1, 0.95)?.toFloat() ?: 0.95f,
                opacityEnd = opArr?.optDouble(2, 0.0)?.toFloat() ?: 0.0f,
                rotationSpeed = json.optDouble("rotationSpeed", 1.2).toFloat(),
                blending = json.optString("blending", "additive")
            )
        }
    }
}

data class ScriptLogEntry(
    val scriptId: String,
    val level: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ActiveScriptStatus(
    val scriptId: String,
    val name: String,
    val running: Boolean,
    val createdObjectCount: Int,
    val createdEmitterCount: Int,
    val lastError: String? = null
)

data class RigidBodyState(
    val enabled: Boolean = true,
    val bodyType: String = "dynamic",
    val colliderShape: String = "auto",
    val materialPreset: String = "wood",
    val mass: Float = 1f,
    val friction: Float = 0.45f,
    val restitution: Float = 0.25f,
    val linearDamping: Float = 0.04f,
    val angularDamping: Float = 0.08f,
    val gravityScale: Float = 1f,
    val collisionLayer: Int = 1,
    val collisionMask: Int = 255,
    val isTrigger: Boolean = false,
    val linearLock: List<Boolean> = listOf(false, false, false),
    val angularLock: List<Boolean> = listOf(false, false, false),
    val buoyancy: Float = 1f
) {
    companion object {
        val BODY_TYPES = listOf("dynamic" to "Dynamic", "static" to "Static", "kinematic" to "Kinematic")
        val COLLIDER_SHAPES = listOf("auto", "box", "sphere", "cylinder", "capsule", "compound_box", "convex_hull", "trimesh")
        val MATERIAL_PRESETS = listOf(
            "wood" to "Wood",
            "metal" to "Metal",
            "rubber_ball" to "Rubber",
            "ice" to "Ice",
            "stone_concrete" to "Stone"
        )

        private fun parseBool3(arr: JSONArray?): List<Boolean> {
            if (arr == null || arr.length() < 3) return listOf(false, false, false)
            return listOf(arr.optBoolean(0, false), arr.optBoolean(1, false), arr.optBoolean(2, false))
        }

        fun fromJson(json: JSONObject?): RigidBodyState? {
            if (json == null) return null
            if (!json.optBoolean("enabled", true)) return null
            return RigidBodyState(
                enabled = json.optBoolean("enabled", true),
                bodyType = json.optString("bodyType", "dynamic"),
                colliderShape = json.optString("colliderShape", "auto"),
                materialPreset = json.optString("materialPreset", "wood"),
                mass = json.optDouble("mass", 1.0).toFloat(),
                friction = json.optDouble("friction", 0.45).toFloat(),
                restitution = json.optDouble("restitution", 0.25).toFloat(),
                linearDamping = json.optDouble("linearDamping", 0.04).toFloat(),
                angularDamping = json.optDouble("angularDamping", 0.08).toFloat(),
                gravityScale = json.optDouble("gravityScale", 1.0).toFloat(),
                collisionLayer = json.optInt("collisionLayer", 1).coerceIn(1, 8),
                collisionMask = json.optInt("collisionMask", 255),
                isTrigger = json.optBoolean("isTrigger", false),
                linearLock = parseBool3(json.optJSONArray("linearLock")),
                angularLock = parseBool3(json.optJSONArray("angularLock")),
                buoyancy = json.optDouble("buoyancy", 1.0).toFloat()
            )
        }
    }
}

data class FluidObjectState(
    val role: String = "none",
    val preset: String = "water",
    val renderMode: String = "smooth_surface",
    val maxParticles: Int = 600,
    val viscosity: Float = 0.03f,
    val surfaceTension: Float = 0.08f,
    val buoyancyForce: Float = 1.0f,
    val particleRadius: Float = 0.095f,
    val color: String = "#1CA3EC",
    val flowRate: Float = 90f,
    val flowVelocity: Vec3 = Vec3(0f, -2.5f, 0f),
    val enabled: Boolean = true,
    val startFrame: Int = 0,
    val endFrame: Int = 240,
    val hollowExact: Boolean = true,
    val surfaceThickness: Float = 0.08f,
    val friction: Float = 0.05f,
    val bounciness: Float = 0.15f,
    val hideSourceMesh: Boolean = true,
    val domainId: String? = null
) {
    val isLiquidRole: Boolean
        get() = role == "liquid" || role == "geometry"

    companion object {
        val ROLES = listOf(
            "none" to "None",
            "liquid" to "Liquid Object",
            "domain" to "Domain",
            "inflow" to "Inflow",
            "effector" to "Effector",
            "outflow" to "Outflow"
        )
        val LIQUID_PRESETS = listOf(
            "water" to "Water",
            "honey_syrup" to "Honey",
            "molten_lava" to "Lava",
            "slime_gel" to "Slime",
            "milk_paint" to "Milk",
            "blood_oil" to "Oil"
        )
        val RENDER_MODES = listOf(
            "smooth_surface" to "Smooth Mesh",
            "metaball_droplets" to "Droplets",
            "debug_particles" to "Debug"
        )

        fun fromJson(json: JSONObject?): FluidObjectState? {
            if (json == null) return null
            val role = json.optString("role", "none")
            if (role == "none" || role.isBlank()) return null
            val velArr = json.optJSONArray("flowVelocity")
            val flowVel = if (velArr != null && velArr.length() >= 3) {
                Vec3(
                    velArr.optDouble(0, 0.0).toFloat(),
                    velArr.optDouble(1, -2.5).toFloat(),
                    velArr.optDouble(2, 0.0).toFloat()
                )
            } else Vec3(0f, -2.5f, 0f)
            return FluidObjectState(
                role = role,
                preset = json.optString("preset", "water"),
                renderMode = json.optString("renderMode", "smooth_surface"),
                maxParticles = json.optInt("maxParticles", 600),
                viscosity = json.optDouble("viscosity", 0.03).toFloat(),
                surfaceTension = json.optDouble("surfaceTension", 0.08).toFloat(),
                buoyancyForce = json.optDouble("buoyancyForce", 1.0).toFloat(),
                particleRadius = json.optDouble("particleRadius", 0.095).toFloat(),
                color = json.optString("color", "#1CA3EC"),
                flowRate = json.optDouble("flowRate", 90.0).toFloat(),
                flowVelocity = flowVel,
                enabled = json.optBoolean("enabled", true),
                startFrame = json.optInt("startFrame", 0),
                endFrame = json.optInt("endFrame", 240),
                hollowExact = json.optBoolean("hollowExact", true),
                surfaceThickness = json.optDouble("surfaceThickness", 0.08).toFloat(),
                friction = json.optDouble("friction", 0.05).toFloat(),
                bounciness = json.optDouble("bounciness", 0.15).toFloat(),
                hideSourceMesh = json.optBoolean("hideSourceMesh", true),
                domainId = if (json.isNull("domainId")) null else json.optString("domainId").ifBlank { null }
            )
        }
    }
}

data class ClothState(
    val enabled: Boolean = true,
    val pinMode: String = "top_edge",
    val segmentsX: Int = 16,
    val segmentsY: Int = 16,
    val stiffness: Float = 0.85f,
    val damping: Float = 0.03f,
    val windInfluence: Float = 1.0f,
    val gravityScale: Float = 1.0f,
    val floorCollision: Boolean = true
) {
    companion object {
        val PIN_MODES = listOf(
            "top_edge" to "Top Edge",
            "top_corners" to "Top Corners",
            "left_edge" to "Left Edge",
            "none" to "Free Fall"
        )

        fun fromJson(json: JSONObject?): ClothState? {
            if (json == null || !json.optBoolean("enabled", true)) return null
            return ClothState(
                enabled = true,
                pinMode = json.optString("pinMode", "top_edge"),
                segmentsX = json.optInt("segmentsX", 16),
                segmentsY = json.optInt("segmentsY", 16),
                stiffness = json.optDouble("stiffness", 0.85).toFloat(),
                damping = json.optDouble("damping", 0.03).toFloat(),
                windInfluence = json.optDouble("windInfluence", 1.0).toFloat(),
                gravityScale = json.optDouble("gravityScale", 1.0).toFloat(),
                floorCollision = json.optBoolean("floorCollision", true)
            )
        }
    }
}

data class ForceFieldState(
    val enabled: Boolean = true,
    val fieldType: String = "wind",
    val strength: Float = 12f,
    val radius: Float = 8f,
    val direction: Vec3 = Vec3(1f, 0f, 0f)
) {
    companion object {
        fun fromJson(json: JSONObject?): ForceFieldState? {
            if (json == null) return null
            val dirArr = json.optJSONArray("direction")
            val dir = if (dirArr != null && dirArr.length() >= 3) {
                Vec3(
                    dirArr.optDouble(0, 1.0).toFloat(),
                    dirArr.optDouble(1, 0.0).toFloat(),
                    dirArr.optDouble(2, 0.0).toFloat()
                )
            } else Vec3(1f, 0f, 0f)
            return ForceFieldState(
                enabled = json.optBoolean("enabled", true),
                fieldType = json.optString("fieldType", "wind"),
                strength = json.optDouble("strength", 12.0).toFloat(),
                radius = json.optDouble("radius", 8.0).toFloat(),
                direction = dir
            )
        }
    }
}

data class PhysicsConstraintSummary(
    val id: String,
    val type: String,
    val bodyAId: String,
    val bodyBId: String,
    val broken: Boolean = false
)

data class PhysicsWorldState(
    val playing: Boolean = false,
    val simTime: Float = 0f,
    val gravityPreset: String = "earth",
    val gravity: Vec3 = Vec3(0f, -9.81f, 0f),
    val groundPlane: Boolean = true,
    val groundY: Float = 0f,
    val solverIterations: Int = 12,
    val allowSleep: Boolean = true,
    val showDebugColliders: Boolean = false,
    val rigidBodyCount: Int = 0,
    val constraintCount: Int = 0,
    val clothCount: Int = 0,
    val fluidDomainCount: Int = 0,
    val fluidParticleCount: Int = 0,
    val fluidBakedFrames: Int = 0,
    val constraints: List<PhysicsConstraintSummary> = emptyList()
) {
    val hasAnySimulation: Boolean
        get() = rigidBodyCount > 0 || clothCount > 0 || fluidDomainCount > 0 || constraintCount > 0

    companion object {
        fun fromJson(json: JSONObject?): PhysicsWorldState {
            if (json == null) return PhysicsWorldState()
            val gArr = json.optJSONArray("gravity")
            val gravity = if (gArr != null && gArr.length() >= 3) {
                Vec3(
                    gArr.optDouble(0, 0.0).toFloat(),
                    gArr.optDouble(1, -9.81).toFloat(),
                    gArr.optDouble(2, 0.0).toFloat()
                )
            } else Vec3(0f, -9.81f, 0f)
            val cArr = json.optJSONArray("constraints")
            val constraints = if (cArr != null) buildList {
                for (i in 0 until cArr.length()) {
                    val o = cArr.optJSONObject(i) ?: continue
                    add(
                        PhysicsConstraintSummary(
                            id = o.optString("id"),
                            type = o.optString("type", "hinge"),
                            bodyAId = o.optString("bodyAId"),
                            bodyBId = o.optString("bodyBId"),
                            broken = o.optBoolean("broken", false)
                        )
                    )
                }
            } else emptyList()
            return PhysicsWorldState(
                playing = json.optBoolean("playing", false),
                simTime = json.optDouble("simTime", 0.0).toFloat(),
                gravityPreset = json.optString("gravityPreset", "earth"),
                gravity = gravity,
                groundPlane = json.optBoolean("groundPlane", true),
                groundY = json.optDouble("groundY", 0.0).toFloat(),
                solverIterations = json.optInt("solverIterations", 12),
                allowSleep = json.optBoolean("allowSleep", true),
                showDebugColliders = json.optBoolean("showDebugColliders", false),
                rigidBodyCount = json.optInt("rigidBodyCount", 0),
                constraintCount = json.optInt("constraintCount", 0),
                clothCount = json.optInt("clothCount", 0),
                fluidDomainCount = json.optInt("fluidDomainCount", 0),
                fluidParticleCount = json.optInt("fluidParticleCount", 0),
                fluidBakedFrames = json.optInt("fluidBakedFrames", 0),
                constraints = constraints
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
    val particle: ParticleEmitterConfig? = null,
    val physics: RigidBodyState? = null,
    val fluid: FluidObjectState? = null,
    val cloth: ClothState? = null,
    val forceField: ForceFieldState? = null,
    val shadeSmooth: Boolean = false,
    val segmentsA: Int = 1,
    val segmentsB: Int = 1
) {
    companion object {
        fun fromJson(json: JSONObject): SceneObject {
            val fallbackColor = json.optString("color", "#9AA4B2")
            val matJson = if (json.isNull("material")) null else json.optJSONObject("material")
            val lightJson = if (json.isNull("light")) null else json.optJSONObject("light")
            val particleJson = if (json.isNull("particle")) null else json.optJSONObject("particle")
            val physicsJson = if (json.isNull("physics")) null else json.optJSONObject("physics")
            val fluidJson = if (json.isNull("fluid")) null else json.optJSONObject("fluid")
            val clothJson = if (json.isNull("cloth")) null else json.optJSONObject("cloth")
            val forceFieldJson = if (json.isNull("forceField")) null else json.optJSONObject("forceField")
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
                particle = ParticleEmitterConfig.fromJson(particleJson),
                physics = RigidBodyState.fromJson(physicsJson),
                fluid = FluidObjectState.fromJson(fluidJson),
                cloth = ClothState.fromJson(clothJson),
                forceField = ForceFieldState.fromJson(forceFieldJson),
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
    val selectionCentroid: Vec3? = null,
    val interactiveTool: String? = null,
    val knifePendingCount: Int = 0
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
            val toolRaw = if (json.isNull("interactiveTool")) null else json.optString("interactiveTool").ifBlank { null }

            return EditState(
                workspaceMode = WorkspaceMode.fromWire(json.optString("workspaceMode")),
                editObjectId = if (json.isNull("editObjectId")) null else json.optString("editObjectId").ifBlank { null },
                selectionMode = SelectionMode.fromWire(json.optString("selectionMode")),
                selectedIndices = parsedIdx,
                vertexCount = json.optInt("vertexCount", 0),
                edgeCount = json.optInt("edgeCount", 0),
                faceCount = json.optInt("faceCount", 0),
                shadeSmooth = json.optBoolean("shadeSmooth", false),
                selectionCentroid = centroidJson?.let { Vec3.fromJson(it) },
                interactiveTool = toolRaw,
                knifePendingCount = json.optInt("knifePendingCount", 0)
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
    val shadingMode: ShadingMode = ShadingMode.MATERIAL_PREVIEW,
    val transformTool: TransformTool = TransformTool.SELECT,
    val axisConstraint: AxisConstraint = AxisConstraint.ALL,
    val snapEnabled: Boolean = false,
    val snapStep: Float = 0.5f,
    val multiSelectEnabled: Boolean = false,
    val studioLightEnabled: Boolean = true,
    val studioLightIntensity: Float = 1.0f,
    val environment: EnvironmentState = EnvironmentState(),
    val cameraProjection: CameraProjection = CameraProjection.PERSPECTIVE,
    val activeCameraLabel: String = "User Persp",
    val triangleCount: Int = 0,
    val animation: AnimationTimelineState = AnimationTimelineState(),
    val vfx: VfxStudioSummary = VfxStudioSummary(),
    val physics: PhysicsWorldState = PhysicsWorldState(),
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
                environment = if (json.has("environment") && !json.isNull("environment")) {
                    EnvironmentState.fromJson(json.optJSONObject("environment"), previous.environment)
                } else previous.environment,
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
                physics = if (json.has("physics") && !json.isNull("physics")) {
                    PhysicsWorldState.fromJson(json.optJSONObject("physics"))
                } else previous.physics,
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
    data class ScriptLog(val scriptId: String, val level: String, val message: String, val timestampMs: Long) : EngineEvent
    data class ScriptStateChanged(val payloadJson: JSONObject) : EngineEvent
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
    const val MATERIAL_LIST_PRESETS = "material.listPresets"
    const val ENVIRONMENT_CONFIGURE = "environment.configure"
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
    const val IO_IMPORT_NATIVE_MODEL = "io.importNativeModel"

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
    const val MESH_APPLY_MODIFIER = "mesh.applyModifier"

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

    const val PARTICLE_CREATE = "particle.create"
    const val PARTICLE_UPDATE = "particle.update"
    const val PARTICLE_TRIGGER_BURST = "particle.triggerBurst"
    const val PARTICLE_RESET = "particle.reset"
    const val PARTICLE_DELETE = "particle.delete"

    const val SCRIPT_RUN = "script.run"
    const val SCRIPT_STOP = "script.stop"
    const val SCRIPT_STOP_ALL = "script.stopAll"
    const val SCRIPT_LIST_ACTIVE = "script.listActive"
    const val SCRIPT_SAVE_PROJECT = "script.saveProject"
    const val SCRIPT_DELETE_PROJECT = "script.deleteProject"

    const val PHYSICS_CONFIGURE_WORLD = "physics.configureWorld"
    const val PHYSICS_SET_RIGID_BODY = "physics.setRigidBody"
    const val PHYSICS_ADD_CONSTRAINT = "physics.addConstraint"
    const val PHYSICS_REMOVE_CONSTRAINT = "physics.removeConstraint"
    const val PHYSICS_APPLY_FORCE = "physics.applyForce"
    const val PHYSICS_BAKE_AND_FLUID = "physics.bakeAndFluid"
    const val PHYSICS_QUERY = "physics.query"
    const val CLOTH_SETUP = "cloth.setup"
    const val FLUID_SETUP = "fluid.setup"
    const val FLUID_SET_ROLE = "fluid.setRole"
}
