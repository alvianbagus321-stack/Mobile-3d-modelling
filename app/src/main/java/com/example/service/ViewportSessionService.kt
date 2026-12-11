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

    suspend fun updateMaterial(objectId: String, material: com.example.data.MaterialPbr): CommandResult =
        commandBus.dispatch(CommandProtocol.MATERIAL_UPDATE, material.toJson(objectId))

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

    // ==================== HISTORY (COMMAND BUS OWNED) ====================

    suspend fun undo(): CommandResult = commandBus.undo()

    suspend fun redo(): CommandResult = commandBus.redo()
}
