package com.example.service

import com.example.data.AxisConstraint
import com.example.data.CameraPreset
import com.example.data.CameraProjection
import com.example.data.CommandProtocol
import com.example.data.CommandResult
import com.example.data.PrimitiveParams
import com.example.data.SelectionMode
import com.example.data.ShadingMode
import com.example.data.TransformTool
import com.example.data.Vec3
import com.example.data.WorkspaceMode
import com.example.engine.SceneCommandBus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Coordinates all Object Mode, Edit Mode, Viewport, and History operations
 * strictly through SceneCommandBus.
 */
class ViewportSessionService(
    private val commandBus: SceneCommandBus
) {
    suspend fun syncSceneState(): CommandResult =
        commandBus.dispatch(CommandProtocol.SCENE_GET_STATE)

    // ==================== WORKSPACE & EDIT MODE ====================

    suspend fun setWorkspaceMode(
        mode: WorkspaceMode,
        objectId: String? = null,
        selectionMode: SelectionMode? = null
    ): CommandResult {
        val payload = JSONObject().apply {
            put("mode", mode.wireName)
            if (objectId != null) put("objectId", objectId)
            if (selectionMode != null) put("selectionMode", selectionMode.wireName)
        }
        return commandBus.dispatch(CommandProtocol.WORKSPACE_SET_MODE, payload)
    }

    suspend fun setSelectionMode(mode: SelectionMode): CommandResult {
        val payload = JSONObject().put("mode", mode.wireName)
        return commandBus.dispatch(CommandProtocol.EDIT_SET_SELECTION_MODE, payload)
    }

    suspend fun selectIndices(
        indices: List<Int>,
        mode: SelectionMode? = null,
        additive: Boolean = false
    ): CommandResult {
        val payload = JSONObject().apply {
            val arr = JSONArray()
            indices.forEach { arr.put(it) }
            put("indices", arr)
            if (mode != null) put("mode", mode.wireName)
            put("additive", additive)
        }
        return commandBus.dispatch(CommandProtocol.EDIT_SELECT_INDICES, payload)
    }

    suspend fun selectAllOrNone(): CommandResult =
        commandBus.dispatch(CommandProtocol.EDIT_SELECT_ALL)

    suspend fun selectFacesByNormal(
        normal: Vec3,
        angleThresholdDeg: Float = 35f,
        space: String = "world",
        additive: Boolean = false
    ): CommandResult {
        val payload = JSONObject().apply {
            put("normal", normal.toJson())
            put("angleThresholdDeg", angleThresholdDeg.toDouble())
            put("space", space)
            put("additive", additive)
        }
        return commandBus.dispatch(CommandProtocol.EDIT_SELECT_FACES_BY_NORMAL, payload)
    }

    suspend fun extrudeSelection(distance: Float): CommandResult {
        val payload = JSONObject().put("distance", distance.toDouble())
        return commandBus.dispatch(CommandProtocol.EDIT_EXTRUDE, payload)
    }

    suspend fun insetSelection(thickness: Float, depth: Float = 0f): CommandResult {
        val payload = JSONObject().apply {
            put("thickness", thickness.toDouble())
            put("depth", depth.toDouble())
        }
        return commandBus.dispatch(CommandProtocol.EDIT_INSET, payload)
    }

    suspend fun subdivideSelection(): CommandResult =
        commandBus.dispatch(CommandProtocol.EDIT_SUBDIVIDE)

    suspend fun deleteEditSelection(): CommandResult =
        commandBus.dispatch(CommandProtocol.EDIT_DELETE)

    suspend fun mergeSelectedVertices(): CommandResult =
        commandBus.dispatch(CommandProtocol.EDIT_MERGE_VERTICES)

    suspend fun setEditShadeSmooth(smooth: Boolean): CommandResult {
        val payload = JSONObject().put("smooth", smooth)
        return commandBus.dispatch(CommandProtocol.EDIT_SET_SHADE_SMOOTH, payload)
    }

    suspend fun transformEditSelection(
        deltaPosition: Vec3 = Vec3.ZERO,
        deltaRotationDeg: Vec3 = Vec3.ZERO,
        scale: Vec3 = Vec3.ONE
    ): CommandResult {
        val payload = JSONObject().apply {
            put("deltaPosition", deltaPosition.toJson())
            put("deltaRotationDeg", deltaRotationDeg.toJson())
            put("scale", scale.toJson())
        }
        return commandBus.dispatch(CommandProtocol.EDIT_TRANSFORM_SELECTION, payload)
    }

    suspend fun setEditInteractiveTool(
        tool: String?,
        axis: String? = null,
        cuts: Int? = null,
        slide: Float? = null
    ): CommandResult {
        val payload = JSONObject().apply {
            if (tool != null) put("tool", tool) else put("tool", JSONObject.NULL)
            if (axis != null) put("axis", axis)
            if (cuts != null) put("cuts", cuts)
            if (slide != null) put("slide", slide.toDouble())
        }
        return commandBus.dispatch(CommandProtocol.EDIT_SET_INTERACTIVE_TOOL, payload)
    }

    suspend fun previewLoopCut(
        axis: String = "y",
        cuts: Int = 1,
        slide: Float = 0f,
        edgeIndex: Int = -1
    ): CommandResult {
        val payload = JSONObject().apply {
            put("axis", axis)
            put("cuts", cuts.coerceIn(1, 10))
            put("slide", slide.coerceIn(-0.9f, 0.9f).toDouble())
            if (edgeIndex >= 0) put("edgeIndex", edgeIndex)
        }
        return commandBus.dispatch(CommandProtocol.EDIT_PREVIEW_LOOP_CUT, payload)
    }

    suspend fun applyLoopCut(
        cuts: Int = 1,
        slide: Float = 0f,
        axis: String = "y",
        edgeIndex: Int = -1
    ): CommandResult {
        val payload = JSONObject().apply {
            put("cuts", cuts.coerceIn(1, 10))
            put("slide", slide.coerceIn(-0.9f, 0.9f).toDouble())
            put("axis", axis)
            if (edgeIndex >= 0) put("edgeIndex", edgeIndex)
        }
        return commandBus.dispatch(CommandProtocol.EDIT_LOOP_CUT, payload)
    }

    suspend fun applyKnifeSplit(faceIndex: Int = -1): CommandResult {
        val payload = JSONObject().apply {
            if (faceIndex >= 0) put("faceIndex", faceIndex)
        }
        return commandBus.dispatch(CommandProtocol.EDIT_KNIFE_SPLIT, payload)
    }

    suspend fun applyMergeByDistance(threshold: Float = 0.001f): CommandResult {
        val payload = JSONObject().put("threshold", threshold.toDouble())
        return commandBus.dispatch(CommandProtocol.EDIT_MERGE_BY_DISTANCE, payload)
    }

    suspend fun joinObjects(
        targetId: String,
        operandIds: List<String>,
        deleteOperands: Boolean = true,
        mergeDistanceThreshold: Float? = null
    ): CommandResult {
        val payload = JSONObject().apply {
            put("targetId", targetId)
            put("operandIds", JSONArray(operandIds))
            put("deleteOperands", deleteOperands)
            if (mergeDistanceThreshold != null) {
                put("mergeDistanceThreshold", mergeDistanceThreshold.toDouble())
            }
        }
        return commandBus.dispatch(CommandProtocol.MESH_JOIN, payload)
    }

    suspend fun booleanObjects(
        operation: String,
        targetId: String,
        operandIds: List<String>,
        deleteOperands: Boolean = true,
        mergeDistanceThreshold: Float? = null
    ): CommandResult {
        val payload = JSONObject().apply {
            put("operation", operation)
            put("targetId", targetId)
            put("operandIds", JSONArray(operandIds))
            put("deleteOperands", deleteOperands)
            if (mergeDistanceThreshold != null) {
                put("mergeDistanceThreshold", mergeDistanceThreshold.toDouble())
            }
        }
        return commandBus.dispatch(CommandProtocol.MESH_BOOLEAN, payload, timeoutMs = 15_000L)
    }

    suspend fun bisectObject(
        objectId: String,
        planeOrigin: Vec3,
        planeNormal: Vec3,
        fillCap: Boolean = true,
        splitIntoTwo: Boolean = false,
        clearSide: String = "none"
    ): CommandResult {
        val payload = JSONObject().apply {
            put("objectId", objectId)
            put("planeOrigin", planeOrigin.toJson())
            put("planeNormal", planeNormal.toJson())
            put("fillCap", fillCap)
            put("splitIntoTwo", splitIntoTwo)
            put("clearSide", clearSide)
        }
        return commandBus.dispatch(CommandProtocol.MESH_BISECT, payload)
    }

    suspend fun separateObject(
        objectId: String,
        mode: String,
        faceIndices: List<Int> = emptyList()
    ): CommandResult {
        val payload = JSONObject().apply {
            put("objectId", objectId)
            put("mode", mode)
            if (faceIndices.isNotEmpty()) {
                put("faceIndices", JSONArray(faceIndices))
            }
        }
        return commandBus.dispatch(CommandProtocol.MESH_SEPARATE, payload)
    }

    // ==================== OBJECT MODE ====================

    suspend fun addPrimitive(params: PrimitiveParams): CommandResult =
        commandBus.dispatch(CommandProtocol.SCENE_ADD_PRIMITIVE, params.toJson())

    suspend fun selectObjects(ids: List<String>, toggle: Boolean = false): CommandResult {
        val payload = JSONObject().apply {
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            put("ids", arr)
            put("toggle", toggle)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SELECT, payload)
    }

    suspend fun setTransform(
        objectId: String,
        position: Vec3,
        rotationDeg: Vec3,
        scale: Vec3
    ): CommandResult {
        val payload = JSONObject().apply {
            put("id", objectId)
            put("position", position.toJson())
            put("rotationDeg", rotationDeg.toJson())
            put("scale", scale.toJson())
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SET_TRANSFORM, payload)
    }

    suspend fun resetTransform(objectId: String): CommandResult {
        val payload = JSONObject().put("id", objectId)
        return commandBus.dispatch(CommandProtocol.OBJECT_RESET_TRANSFORM, payload)
    }

    suspend fun renameObject(objectId: String, newName: String): CommandResult {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) {
            return CommandResult("", CommandProtocol.OBJECT_RENAME, false, error = "Name cannot be empty")
        }
        val payload = JSONObject().apply {
            put("id", objectId)
            put("name", trimmed)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_RENAME, payload)
    }

    suspend fun setVisibility(objectId: String, visible: Boolean): CommandResult {
        val payload = JSONObject().apply {
            put("id", objectId)
            put("visible", visible)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SET_VISIBILITY, payload)
    }

    suspend fun setLocked(objectId: String, locked: Boolean): CommandResult {
        val payload = JSONObject().apply {
            put("id", objectId)
            put("locked", locked)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SET_LOCKED, payload)
    }

    suspend fun setColor(objectId: String, colorHex: String): CommandResult {
        val payload = JSONObject().apply {
            put("id", objectId)
            put("color", colorHex)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SET_COLOR, payload)
    }

    suspend fun setObjectShadeSmooth(objectId: String, smooth: Boolean): CommandResult {
        val payload = JSONObject().apply {
            put("id", objectId)
            put("smooth", smooth)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SET_SHADE_SMOOTH, payload)
    }

    suspend fun duplicateObjects(ids: List<String>): CommandResult {
        if (ids.isEmpty()) {
            return CommandResult("", CommandProtocol.OBJECT_DUPLICATE, false, error = "No objects selected")
        }
        val payload = JSONObject().apply {
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            put("ids", arr)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_DUPLICATE, payload)
    }

    suspend fun deleteObjects(ids: List<String>): CommandResult {
        if (ids.isEmpty()) {
            return CommandResult("", CommandProtocol.OBJECT_DELETE, false, error = "No objects selected")
        }
        val payload = JSONObject().apply {
            val arr = JSONArray()
            ids.forEach { arr.put(it) }
            put("ids", arr)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_DELETE, payload)
    }

    suspend fun setParent(objectId: String, parentId: String?): CommandResult {
        val payload = JSONObject().apply {
            put("id", objectId)
            if (parentId != null) put("parentId", parentId) else put("parentId", JSONObject.NULL)
        }
        return commandBus.dispatch(CommandProtocol.OBJECT_SET_PARENT, payload)
    }

    suspend fun groupSelection(): CommandResult =
        commandBus.dispatch(CommandProtocol.SCENE_GROUP_SELECTION)

    // ==================== VIEWPORT & CAMERA ====================

    suspend fun setShadingMode(mode: ShadingMode): CommandResult {
        val payload = JSONObject().put("mode", mode.wireName)
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_SHADING, payload)
    }

    suspend fun setTransformTool(tool: TransformTool): CommandResult {
        val payload = JSONObject().put("tool", tool.wireName)
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_TOOL, payload)
    }

    suspend fun setAxisConstraint(axis: AxisConstraint): CommandResult {
        val payload = JSONObject().put("axis", axis.wireName)
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_AXIS_CONSTRAINT, payload)
    }

    suspend fun setSnap(enabled: Boolean, step: Float): CommandResult {
        val payload = JSONObject().apply {
            put("enabled", enabled)
            put("step", step.toDouble())
        }
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_SNAP, payload)
    }

    suspend fun setMultiSelect(enabled: Boolean): CommandResult {
        val payload = JSONObject().put("enabled", enabled)
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_MULTI_SELECT, payload)
    }

    suspend fun setCameraPreset(preset: CameraPreset): CommandResult {
        val payload = JSONObject().put("preset", preset.wireName)
        return commandBus.dispatch(CommandProtocol.CAMERA_SET_PRESET, payload)
    }

    suspend fun setCameraProjection(projection: CameraProjection): CommandResult {
        val payload = JSONObject().put("projection", projection.wireName)
        return commandBus.dispatch(CommandProtocol.CAMERA_SET_PROJECTION, payload)
    }

    suspend fun frameSelected(): CommandResult =
        commandBus.dispatch(CommandProtocol.CAMERA_FRAME_SELECTED)

    suspend fun resetCamera(): CommandResult =
        commandBus.dispatch(CommandProtocol.CAMERA_RESET)

    // ==================== MATERIAL PBR & LIGHTING ====================

    suspend fun updateMaterial(
        objectId: String,
        material: com.example.data.MaterialPbr,
        objectIds: List<String>? = null
    ): CommandResult =
        commandBus.dispatch(CommandProtocol.MATERIAL_UPDATE, material.toJson(objectId, objectIds))

    suspend fun applyBuiltInMaterialPreset(
        presetId: String,
        objectIds: List<String>
    ): CommandResult {
        val payload = JSONObject().apply {
            if (objectIds.isNotEmpty()) put("ids", JSONArray(objectIds))
            put("preset", presetId)
        }
        return commandBus.dispatch(CommandProtocol.MATERIAL_UPDATE, payload)
    }

    suspend fun configureEnvironment(
        preset: String? = null,
        envIntensity: Float? = null
    ): CommandResult {
        val payload = JSONObject().apply {
            if (!preset.isNullOrBlank()) put("preset", preset)
            if (envIntensity != null) put("envIntensity", envIntensity.toDouble())
        }
        return commandBus.dispatch(CommandProtocol.ENVIRONMENT_CONFIGURE, payload)
    }

    suspend fun applyMeshModifier(
        objectId: String,
        modifier: String = "solidify",
        thickness: Float = 0.08f,
        offset: Float = -1.0f,
        fillRim: Boolean = true
    ): CommandResult {
        val payload = JSONObject().apply {
            put("objectId", objectId)
            put("modifier", modifier)
            put("thickness", thickness.toDouble())
            put("offset", offset.toDouble())
            put("fillRim", fillRim)
        }
        return commandBus.dispatch(CommandProtocol.MESH_APPLY_MODIFIER, payload)
    }

    suspend fun addLight(type: com.example.data.PrimitiveType): CommandResult {
        val payload = JSONObject().put("type", type.wireName)
        return commandBus.dispatch(CommandProtocol.SCENE_ADD_LIGHT, payload)
    }

    suspend fun updateLight(objectId: String, light: com.example.data.LightParams): CommandResult =
        commandBus.dispatch(CommandProtocol.LIGHT_UPDATE, light.toJson(objectId))

    suspend fun setStudioLight(enabled: Boolean, intensity: Float): CommandResult {
        val payload = JSONObject().apply {
            put("enabled", enabled)
            put("intensity", intensity.toDouble())
        }
        return commandBus.dispatch(CommandProtocol.SCENE_SET_STUDIO_LIGHT, payload)
    }

    suspend fun setSideInspectorOpen(open: Boolean): CommandResult {
        val payload = JSONObject().put("sideInspectorOpen", open)
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_LAYOUT, payload)
    }

    suspend fun setViewportLayout(
        sideInspectorOpen: Boolean,
        rightInsetDp: Int,
        topInsetDp: Int,
        zenMode: Boolean
    ): CommandResult {
        val payload = JSONObject().apply {
            put("sideInspectorOpen", sideInspectorOpen)
            put("rightInsetDp", rightInsetDp)
            put("topInsetDp", topInsetDp)
            put("zenMode", zenMode)
        }
        return commandBus.dispatch(CommandProtocol.VIEWPORT_SET_LAYOUT, payload)
    }

    // ==================== PARTICLE EMITTER SYSTEM ====================

    suspend fun createParticleEmitter(
        preset: String = "fire",
        name: String? = null,
        config: JSONObject? = null,
        parentId: String? = null
    ): CommandResult {
        val payload = JSONObject().apply {
            put("preset", preset)
            if (!name.isNullOrBlank()) put("name", name)
            if (config != null) put("config", config)
            if (!parentId.isNullOrBlank()) put("parentId", parentId)
        }
        return commandBus.dispatch(CommandProtocol.PARTICLE_CREATE, payload)
    }

    suspend fun updateParticleEmitter(
        emitterId: String,
        patch: JSONObject
    ): CommandResult {
        val payload = JSONObject().apply {
            put("emitterId", emitterId)
            put("config", patch)
        }
        return commandBus.dispatch(CommandProtocol.PARTICLE_UPDATE, payload)
    }

    suspend fun triggerParticleBurst(emitterId: String, count: Int? = null): CommandResult {
        val payload = JSONObject().apply {
            put("emitterId", emitterId)
            if (count != null) put("count", count)
        }
        return commandBus.dispatch(CommandProtocol.PARTICLE_TRIGGER_BURST, payload)
    }

    suspend fun resetParticleEmitter(emitterId: String): CommandResult {
        val payload = JSONObject().put("emitterId", emitterId)
        return commandBus.dispatch(CommandProtocol.PARTICLE_RESET, payload)
    }

    suspend fun deleteParticleEmitter(emitterId: String): CommandResult {
        val payload = JSONObject().put("emitterId", emitterId)
        return commandBus.dispatch(CommandProtocol.PARTICLE_DELETE, payload)
    }

    // ==================== IN-APP SCRIPTING ENGINE ====================

    suspend fun runScript(
        code: String,
        scriptId: String = "default_script",
        name: String? = null,
        replacePrevious: Boolean = true,
        saveToProject: Boolean = false,
        autoRunOnLoad: Boolean = false
    ): CommandResult {
        val payload = JSONObject().apply {
            put("code", code)
            put("scriptId", scriptId)
            if (!name.isNullOrBlank()) put("name", name)
            put("replacePrevious", replacePrevious)
            put("saveToProject", saveToProject)
            put("autoRunOnLoad", autoRunOnLoad)
        }
        return commandBus.dispatch(CommandProtocol.SCRIPT_RUN, payload, timeoutMs = 15_000L)
    }

    suspend fun stopScript(scriptId: String, removeCreatedObjects: Boolean = true): CommandResult {
        val payload = JSONObject().apply {
            put("scriptId", scriptId)
            put("removeCreatedObjects", removeCreatedObjects)
        }
        return commandBus.dispatch(CommandProtocol.SCRIPT_STOP, payload)
    }

    suspend fun stopAllScripts(removeCreatedObjects: Boolean = true): CommandResult {
        val payload = JSONObject().put("removeCreatedObjects", removeCreatedObjects)
        return commandBus.dispatch(CommandProtocol.SCRIPT_STOP_ALL, payload)
    }

    suspend fun saveProjectScript(
        scriptId: String,
        name: String,
        code: String,
        autoRunOnLoad: Boolean = false
    ): CommandResult {
        val payload = JSONObject().apply {
            put("scriptId", scriptId)
            put("name", name)
            put("code", code)
            put("autoRunOnLoad", autoRunOnLoad)
        }
        return commandBus.dispatch(CommandProtocol.SCRIPT_SAVE_PROJECT, payload)
    }

    // ==================== UNIFIED PHYSICS & 3D FLUID ENGINE ====================

    suspend fun configurePhysicsWorld(payload: JSONObject): CommandResult =
        commandBus.dispatch(CommandProtocol.PHYSICS_CONFIGURE_WORLD, payload)

    suspend fun setRigidBody(objectId: String, payload: JSONObject): CommandResult {
        val merged = JSONObject(payload.toString()).put("objectId", objectId)
        return commandBus.dispatch(CommandProtocol.PHYSICS_SET_RIGID_BODY, merged)
    }

    suspend fun addPhysicsConstraint(payload: JSONObject): CommandResult =
        commandBus.dispatch(CommandProtocol.PHYSICS_ADD_CONSTRAINT, payload)

    suspend fun removePhysicsConstraint(constraintId: String): CommandResult =
        commandBus.dispatch(CommandProtocol.PHYSICS_REMOVE_CONSTRAINT, JSONObject().put("constraintId", constraintId))

    suspend fun applyPhysicsForce(payload: JSONObject): CommandResult =
        commandBus.dispatch(CommandProtocol.PHYSICS_APPLY_FORCE, payload)

    suspend fun setupCloth(objectId: String, payload: JSONObject): CommandResult {
        val merged = JSONObject(payload.toString()).put("objectId", objectId)
        return commandBus.dispatch(CommandProtocol.CLOTH_SETUP, merged)
    }

    suspend fun setupFluid(payload: JSONObject): CommandResult =
        commandBus.dispatch(CommandProtocol.FLUID_SETUP, payload, timeoutMs = 18_000L)

    suspend fun setFluidRole(objectId: String, role: String, payload: JSONObject = JSONObject()): CommandResult {
        val merged = JSONObject(payload.toString())
            .put("objectId", objectId)
            .put("role", role)
        return commandBus.dispatch(CommandProtocol.FLUID_SET_ROLE, merged)
    }

    suspend fun bakePhysicsAndFluid(payload: JSONObject = JSONObject()): CommandResult =
        commandBus.dispatch(CommandProtocol.PHYSICS_BAKE_AND_FLUID, payload, timeoutMs = 35_000L)

    suspend fun queryPhysics(queryType: String, payload: JSONObject = JSONObject()): CommandResult {
        val merged = JSONObject(payload.toString()).put("queryType", queryType)
        return commandBus.dispatch(CommandProtocol.PHYSICS_QUERY, merged)
    }

    // ==================== HISTORY (COMMAND BUS OWNED) ====================

    suspend fun undo(): CommandResult = commandBus.undo()

    suspend fun redo(): CommandResult = commandBus.redo()
}
