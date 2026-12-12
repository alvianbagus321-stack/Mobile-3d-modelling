package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.JoinLeft
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.LightParams
import com.example.data.MaterialPbr
import com.example.data.ParticleEmitterConfig
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.data.SceneSnapshot
import com.example.data.Vec3
import com.example.mods.ModMaterialPreset
import com.example.ui.theme.StudioTokens
import com.example.viewmodel.InspectSubTab
import org.json.JSONObject

private data class QuickMaterialSphere(
    val presetId: String,
    val label: String,
    val highlightColor: Color,
    val baseColor: Color,
    val shadowColor: Color
)

private val QUICK_MATERIAL_SPHERES = listOf(
    QuickMaterialSphere("clear_glass", "Glass", Color(0xFFE8F7FF), Color(0xFF7CC6E8), Color(0xFF1F384A)),
    QuickMaterialSphere("gold_polished", "Gold", Color(0xFFFFF3B0), Color(0xFFE5A93B), Color(0xFF6B440E)),
    QuickMaterialSphere("oak_wood", "Wood", Color(0xFFD4A373), Color(0xFF9C6644), Color(0xFF4A2C1D)),
    QuickMaterialSphere("molten_lava", "Lava", Color(0xFFFFB703), Color(0xFFFF4D00), Color(0xFF4A1208))
)

/**
 * Smart Contextual Inspector: automatically adapts its sub-tabs to the currently selected object
 * (Mesh, Particle Emitter, Fluid/Physics Helper, or Light).
 */
@Composable
fun SmartInspectPanel(
    scene: SceneSnapshot,
    activeSubTab: InspectSubTab,
    modMaterialPresets: List<ModMaterialPreset>,
    isPhysicsBaking: Boolean,
    onSelectSubTab: (InspectSubTab) -> Unit,
    onClosePanel: () -> Unit,
    onTransformChange: (String, Vec3, Vec3, Vec3) -> Unit,
    onResetTransform: (String) -> Unit,
    onUnlockObject: (String) -> Unit,
    onRenameRequest: (SceneObject) -> Unit,
    onColorSelected: (String, String) -> Unit,
    onSnapStepSelected: (Float) -> Unit,
    onToggleShadeSmooth: () -> Unit,
    onTransformEditSelection: (Vec3, Vec3, Vec3) -> Unit,
    onSelectByNormal: (Vec3, String) -> Unit,
    onUpdateLight: (String, LightParams) -> Unit,
    onUpdateStudioLight: (Boolean, Float) -> Unit,
    onUpdateMaterial: (String, MaterialPbr) -> Unit,
    onApplyBuiltInMaterialPreset: (String) -> Unit,
    onApplyModMaterialPreset: (String, String) -> Unit,
    onConfigureEnvironment: (String?, Float?) -> Unit,
    onApplySolidifyModifier: (String, Float, Float, Boolean) -> Unit,
    onSwitchToMaterialPreview: () -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    onAddParticleEmitter: (String) -> Unit,
    onOpenCustomParticleBuilder: () -> Unit,
    onApplyParticlePreset: (String, String) -> Unit,
    onUpdateParticleConfig: (String, ParticleEmitterConfig) -> Unit,
    onTriggerParticleBurst: (String) -> Unit,
    onResetParticleEmitter: (String) -> Unit,
    onRequestParent: (SceneObject) -> Unit,
    onSetPhysicsGravityPreset: (String) -> Unit,
    onSetPhysicsGroundPlane: (Boolean) -> Unit,
    onQuickLiquidSetup: (String) -> Unit,
    onUpdateRigidBody: (String, JSONObject) -> Unit,
    onAddPhysicsConstraint: (String, String, String, Float) -> Unit,
    onRemovePhysicsConstraint: (String) -> Unit,
    onUpdateCloth: (String, JSONObject) -> Unit,
    onSetFluidRole: (String, String, JSONObject) -> Unit,
    onUpdateFluidDomain: (String, JSONObject) -> Unit,
    onToggleObjectLiquid: (String, Boolean) -> Unit,
    onUpdateObjectLiquid: (String, JSONObject) -> Unit,
    onFreezeFluidToMesh: (String) -> Unit,
    onFillObjectWithLiquid: (String) -> Unit,
    onBakePhysicsAndFluid: () -> Unit,
    onTriggerExplosion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = scene.activeObject

    // Determine smart sub-tabs based on selected object type
    val availableSubTabs = remember(active?.primitiveType) {
        when {
            active?.primitiveType?.isParticleEmitter == true ->
                listOf(InspectSubTab.PARTICLE, InspectSubTab.TRANSFORM)
            active?.primitiveType?.isPhysicsFluidHelper == true ->
                listOf(InspectSubTab.PHYSICS, InspectSubTab.TRANSFORM)
            active?.primitiveType?.isLight == true ->
                listOf(InspectSubTab.TRANSFORM)
            else ->
                listOf(
                    InspectSubTab.TRANSFORM,
                    InspectSubTab.MATERIAL,
                    InspectSubTab.MODIFIER,
                    InspectSubTab.PHYSICS
                )
        }
    }
    val resolvedSubTab = if (activeSubTab in availableSubTabs) activeSubTab else availableSubTabs.first()

    Column(modifier = modifier.fillMaxSize()) {
        // Inspector Title Header (e.g. "Cube" + quick actions + Close X)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = active?.name ?: "Scene Inspector",
                style = MaterialTheme.typography.titleMedium,
                color = StudioTokens.TextHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (active != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(StudioTokens.SmallChipShape)
                        .clickable { onRenameRequest(active) }
                        .testTag("inspect_rename_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.DriveFileRenameOutline,
                        contentDescription = "Rename Object",
                        tint = StudioTokens.TextMedium,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(StudioTokens.SmallChipShape)
                        .clickable(enabled = !active.locked) { onResetTransform(active.id) }
                        .testTag("inspect_reset_transform_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = "Reset Transform",
                        tint = if (active.locked) StudioTokens.TextLow else StudioTokens.TextMedium,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(StudioTokens.SmallChipShape)
                    .clickable(onClick = onClosePanel)
                    .testTag("inspect_close_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Inspector",
                    tint = StudioTokens.TextMedium,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Pill Sub-Tab Switcher
        if (availableSubTabs.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(StudioTokens.ControlShape)
                    .background(StudioTokens.CardSurface)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                availableSubTabs.forEach { tab ->
                    val selected = resolvedSubTab == tab
                    val label = when (tab) {
                        InspectSubTab.TRANSFORM -> "Transform"
                        InspectSubTab.MATERIAL -> "Material"
                        InspectSubTab.MODIFIER -> "Mod"
                        InspectSubTab.PHYSICS -> "Physics"
                        InspectSubTab.PARTICLE -> "Particle"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(30.dp)
                            .clip(StudioTokens.SmallChipShape)
                            .background(if (selected) StudioTokens.CardSurfaceHover else Color.Transparent)
                            .border(
                                width = if (selected) 1.dp else 0.dp,
                                color = if (selected) StudioTokens.AccentOrange.copy(alpha = 0.65f) else Color.Transparent,
                                shape = StudioTokens.SmallChipShape
                            )
                            .clickable { onSelectSubTab(tab) }
                            .testTag("inspect_subtab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = StudioTokens.TabularCompact.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) StudioTokens.TextHigh else StudioTokens.TextMedium,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        // Body Content
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (resolvedSubTab) {
                InspectSubTab.TRANSFORM -> {
                    if (scene.editState.isEditMode && active != null) {
                        PropertiesPanel(
                            activeObject = active,
                            editState = scene.editState,
                            snapEnabled = scene.snapEnabled,
                            snapStep = scene.snapStep,
                            studioLightEnabled = scene.studioLightEnabled,
                            studioLightIntensity = scene.studioLightIntensity,
                            onTransformChange = onTransformChange,
                            onResetTransform = onResetTransform,
                            onUnlockObject = onUnlockObject,
                            onRenameRequest = onRenameRequest,
                            onColorSelected = onColorSelected,
                            onSnapStepSelected = onSnapStepSelected,
                            onToggleShadeSmooth = onToggleShadeSmooth,
                            onTransformEditSelection = onTransformEditSelection,
                            onSelectByNormal = onSelectByNormal,
                            onUpdateLight = onUpdateLight,
                            onUpdateStudioLight = onUpdateStudioLight,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ScrubbableTransformBody(
                            activeObject = active,
                            snapEnabled = scene.snapEnabled,
                            snapStep = scene.snapStep,
                            studioLightEnabled = scene.studioLightEnabled,
                            studioLightIntensity = scene.studioLightIntensity,
                            onTransformChange = onTransformChange,
                            onUnlockObject = onUnlockObject,
                            onSnapStepSelected = onSnapStepSelected,
                            onToggleShadeSmooth = onToggleShadeSmooth,
                            onApplyBuiltInMaterialPreset = onApplyBuiltInMaterialPreset,
                            onUpdateLight = onUpdateLight,
                            onUpdateStudioLight = onUpdateStudioLight
                        )
                    }
                }

                InspectSubTab.MATERIAL -> {
                    val selectedMeshCount = scene.selectedIds.count { id ->
                        scene.objects.firstOrNull { it.id == id }?.primitiveType?.isMesh == true
                    }.coerceAtLeast(if (active?.primitiveType?.isMesh == true) 1 else 0)
                    MaterialPanel(
                        activeObject = active,
                        selectedMeshCount = selectedMeshCount,
                        shadingMode = scene.shadingMode,
                        environment = scene.environment,
                        modMaterialPresets = modMaterialPresets,
                        onUpdateMaterial = onUpdateMaterial,
                        onApplyBuiltInMaterialPreset = onApplyBuiltInMaterialPreset,
                        onApplyModMaterialPreset = onApplyModMaterialPreset,
                        onConfigureEnvironment = onConfigureEnvironment,
                        onApplySolidifyModifier = onApplySolidifyModifier,
                        onSwitchToMaterialPreview = onSwitchToMaterialPreview,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                InspectSubTab.MODIFIER -> {
                    ModifierSubPanel(
                        scene = scene,
                        onApplySolidifyModifier = onApplySolidifyModifier,
                        onJoinSelected = onJoinSelected,
                        onBooleanSelected = onBooleanSelected,
                        onOpenSliceBar = onOpenSliceBar,
                        onSeparateLooseParts = onSeparateLooseParts,
                        onToggleShadeSmooth = onToggleShadeSmooth
                    )
                }

                InspectSubTab.PHYSICS -> {
                    PhysicsInspectorPanel(
                        activeObject = active,
                        allObjects = scene.objects,
                        physicsWorld = scene.physics,
                        isBaking = isPhysicsBaking,
                        onSetGravityPreset = onSetPhysicsGravityPreset,
                        onSetGroundPlane = onSetPhysicsGroundPlane,
                        onQuickLiquidSetup = onQuickLiquidSetup,
                        onUpdateRigidBody = onUpdateRigidBody,
                        onAddConstraint = onAddPhysicsConstraint,
                        onRemoveConstraint = onRemovePhysicsConstraint,
                        onUpdateCloth = onUpdateCloth,
                        onSetFluidRole = onSetFluidRole,
                        onUpdateFluidDomain = onUpdateFluidDomain,
                        onToggleObjectLiquid = onToggleObjectLiquid,
                        onUpdateObjectLiquid = onUpdateObjectLiquid,
                        onFreezeFluidToMesh = onFreezeFluidToMesh,
                        onFillObjectWithLiquid = onFillObjectWithLiquid,
                        onBakeToTimeline = onBakePhysicsAndFluid,
                        onTriggerExplosion = onTriggerExplosion,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                InspectSubTab.PARTICLE -> {
                    val parentObjName = scene.objects.firstOrNull { it.id == active?.parentId }?.name
                    ParticleInspectorPanel(
                        activeObject = active,
                        parentName = parentObjName,
                        onAddPresetEmitter = onAddParticleEmitter,
                        onOpenCustomBuilder = onOpenCustomParticleBuilder,
                        onApplyPreset = onApplyParticlePreset,
                        onUpdateConfig = onUpdateParticleConfig,
                        onTriggerBurst = onTriggerParticleBurst,
                        onResetEmitter = onResetParticleEmitter,
                        onRequestAttachToObject = onRequestParent,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrubbableTransformBody(
    activeObject: SceneObject?,
    snapEnabled: Boolean,
    snapStep: Float,
    studioLightEnabled: Boolean,
    studioLightIntensity: Float,
    onTransformChange: (String, Vec3, Vec3, Vec3) -> Unit,
    onUnlockObject: (String) -> Unit,
    onSnapStepSelected: (Float) -> Unit,
    onToggleShadeSmooth: () -> Unit,
    onApplyBuiltInMaterialPreset: (String) -> Unit,
    onUpdateLight: (String, LightParams) -> Unit,
    onUpdateStudioLight: (Boolean, Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (activeObject == null) {
            Text(
                text = "Tap any 3D object in the Viewport or Scene tab to inspect its Position, Rotation, Scale, and Quick Materials.",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTokens.TextMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp)
            )
            StudioLightCompactCard(
                enabled = studioLightEnabled,
                intensity = studioLightIntensity,
                onUpdate = onUpdateStudioLight
            )
            return@Column
        }

        val editable = !activeObject.locked

        if (activeObject.locked) {
            Surface(
                color = StudioTokens.AccentOrangeContainer.copy(alpha = 0.7f),
                shape = StudioTokens.ControlShape,
                border = BorderStroke(1.dp, StudioTokens.AccentOrange.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.Lock, null, tint = StudioTokens.AccentOrange, modifier = Modifier.size(15.dp))
                    Text(
                        text = "Object is locked",
                        style = StudioTokens.TabularCompact,
                        color = StudioTokens.TextHigh,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Unlock",
                        style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.SemiBold),
                        color = StudioTokens.AccentOrange,
                        modifier = Modifier
                            .clickable { onUnlockObject(activeObject.id) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("properties_unlock_button")
                    )
                }
            }
        }

        // Position (Scrubbable X / Y / Z)
        ScrubbableVec3Row(
            title = "Position",
            value = activeObject.position,
            step = if (snapEnabled) snapStep else 0.1f,
            decimals = 2,
            defaultVec = Vec3.ZERO,
            enabled = editable,
            tagPrefix = "prop_pos",
            onValueChange = { nextPos ->
                onTransformChange(activeObject.id, nextPos, activeObject.rotationDeg, activeObject.scale)
            }
        )

        // Rotation (Scrubbable X / Y / Z degrees)
        ScrubbableVec3Row(
            title = "Rotation",
            value = activeObject.rotationDeg,
            step = 5f,
            decimals = 1,
            suffix = "°",
            defaultVec = Vec3.ZERO,
            enabled = editable,
            tagPrefix = "prop_rot",
            onValueChange = { nextRot ->
                onTransformChange(activeObject.id, activeObject.position, nextRot, activeObject.scale)
            }
        )

        // Scale (Scrubbable X / Y / Z)
        ScrubbableVec3Row(
            title = "Scale",
            value = activeObject.scale,
            step = 0.1f,
            decimals = 2,
            defaultVec = Vec3.ONE,
            minValue = 0.05f,
            enabled = editable,
            tagPrefix = "prop_scale",
            onValueChange = { nextScale ->
                onTransformChange(activeObject.id, activeObject.position, activeObject.rotationDeg, nextScale)
            }
        )

        // Quick Material Visual Spheres (Glass, Gold, Wood, Lava — matches Reference Mockup 3)
        if (activeObject.primitiveType.isMesh) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Material",
                    style = StudioTokens.TabularCompact,
                    color = StudioTokens.TextMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QUICK_MATERIAL_SPHERES.forEach { sphere ->
                        val activePreset = activeObject.material.presetId == sphere.presetId
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(StudioTokens.ControlShape)
                                .clickable { onApplyBuiltInMaterialPreset(sphere.presetId) }
                                .padding(vertical = 4.dp)
                                .testTag("quick_mat_${sphere.presetId}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(sphere.highlightColor, sphere.baseColor, sphere.shadowColor),
                                            center = Offset(30f, 26f),
                                            radius = 85f
                                        )
                                    )
                                    .border(
                                        width = if (activePreset) 2.dp else 1.dp,
                                        color = if (activePreset) StudioTokens.AccentOrange else StudioTokens.SubtleBorder,
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = sphere.label,
                                style = StudioTokens.TabularCompact,
                                color = if (activePreset) StudioTokens.AccentOrange else StudioTokens.TextMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Shade Smooth / Flat Compact Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Shading Normals",
                    style = StudioTokens.TabularCompact,
                    color = StudioTokens.TextMedium
                )
                Row(
                    modifier = Modifier
                        .clip(StudioTokens.SmallChipShape)
                        .background(StudioTokens.CardSurface)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(false to "Flat", true to "Smooth").forEach { (isSmooth, label) ->
                        val selected = activeObject.shadeSmooth == isSmooth
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) StudioTokens.AccentOrange else Color.Transparent)
                                .clickable(enabled = !selected, onClick = onToggleShadeSmooth)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag(if (isSmooth) "prop_shade_smooth" else "prop_shade_flat")
                        ) {
                            Text(
                                text = label,
                                style = StudioTokens.TabularCompact,
                                color = if (selected) StudioTokens.OnAccentOrange else StudioTokens.TextMedium
                            )
                        }
                    }
                }
            }
        }

        // Light Settings (when a Light object is selected)
        val lightParams = activeObject.light
        if (activeObject.primitiveType.isLight && lightParams != null) {
            CompactLightCard(
                objectId = activeObject.id,
                isPointLight = activeObject.primitiveType == PrimitiveType.POINT_LIGHT,
                light = lightParams,
                studioLightEnabled = studioLightEnabled,
                studioLightIntensity = studioLightIntensity,
                onUpdateLight = onUpdateLight,
                onUpdateStudioLight = onUpdateStudioLight
            )
        }

        // Snap Step Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Snap Grid Step",
                style = StudioTokens.TabularCompact,
                color = StudioTokens.TextMedium
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(0.25f, 0.5f, 1.0f).forEach { stepOpt ->
                    val selected = snapEnabled && kotlin.math.abs(snapStep - stepOpt) < 0.01f
                    Surface(
                        modifier = Modifier
                            .clip(StudioTokens.SmallChipShape)
                            .clickable { onSnapStepSelected(stepOpt) }
                            .testTag("snap_step_$stepOpt"),
                        color = if (selected) StudioTokens.AccentCyanContainer else StudioTokens.CardSurface,
                        shape = StudioTokens.SmallChipShape,
                        border = BorderStroke(1.dp, if (selected) StudioTokens.AccentCyan else StudioTokens.SubtleBorder)
                    ) {
                        Text(
                            text = "${stepOpt}m",
                            style = StudioTokens.TabularMonoMicro,
                            color = if (selected) StudioTokens.AccentCyan else StudioTokens.TextMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        StudioLightCompactCard(
            enabled = studioLightEnabled,
            intensity = studioLightIntensity,
            onUpdate = onUpdateStudioLight
        )

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun ScrubbableVec3Row(
    title: String,
    value: Vec3,
    step: Float,
    decimals: Int,
    defaultVec: Vec3,
    enabled: Boolean,
    tagPrefix: String,
    onValueChange: (Vec3) -> Unit,
    suffix: String = "",
    minValue: Float = -10000f
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = StudioTokens.TabularCompact,
            color = StudioTokens.TextMedium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ScrubbableNumberField(
                label = "X",
                accentColor = StudioTokens.AxisX,
                value = value.x,
                step = step,
                decimals = decimals,
                suffix = suffix,
                minValue = minValue,
                defaultValue = defaultVec.x,
                enabled = enabled,
                testTag = "${tagPrefix}_x",
                onValueChange = { onValueChange(value.copy(x = it)) },
                modifier = Modifier.weight(1f)
            )
            ScrubbableNumberField(
                label = "Y",
                accentColor = StudioTokens.AxisY,
                value = value.y,
                step = step,
                decimals = decimals,
                suffix = suffix,
                minValue = minValue,
                defaultValue = defaultVec.y,
                enabled = enabled,
                testTag = "${tagPrefix}_y",
                onValueChange = { onValueChange(value.copy(y = it)) },
                modifier = Modifier.weight(1f)
            )
            ScrubbableNumberField(
                label = "Z",
                accentColor = StudioTokens.AxisZ,
                value = value.z,
                step = step,
                decimals = decimals,
                suffix = suffix,
                minValue = minValue,
                defaultValue = defaultVec.z,
                enabled = enabled,
                testTag = "${tagPrefix}_z",
                onValueChange = { onValueChange(value.copy(z = it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private val COMPACT_LIGHT_SWATCHES = listOf(
    "#FFF4DC", "#FFFFFF", "#FFD28A", "#93C5FD", "#FCA5A5", "#86EFAC", "#D8B4FE", "#FF8C2A"
)

@Composable
private fun CompactLightCard(
    objectId: String,
    isPointLight: Boolean,
    light: LightParams,
    studioLightEnabled: Boolean,
    studioLightIntensity: Float,
    onUpdateLight: (String, LightParams) -> Unit,
    onUpdateStudioLight: (Boolean, Float) -> Unit
) {
    var intensity by remember(objectId, light.intensity) { mutableFloatStateOf(light.intensity) }
    var distance by remember(objectId, light.distance) { mutableFloatStateOf(light.distance) }
    var decay by remember(objectId, light.decay) { mutableFloatStateOf(light.decay) }
    val isStudioDimmed = !studioLightEnabled || studioLightIntensity <= 0.35f

    Surface(
        color = StudioTokens.CardSurface,
        shape = StudioTokens.ControlShape,
        border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isPointLight) "Point Light" else "Directional Sun Light",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFFACC15)
                )
                Surface(
                    modifier = Modifier
                        .clip(StudioTokens.SmallChipShape)
                        .clickable {
                            if (isStudioDimmed) onUpdateStudioLight(true, 1.0f)
                            else onUpdateStudioLight(true, 0.18f)
                        }
                        .testTag("light_dim_studio_chip"),
                    color = if (isStudioDimmed) StudioTokens.AccentCyanContainer else StudioTokens.GlassSurface,
                    shape = StudioTokens.SmallChipShape,
                    border = BorderStroke(1.dp, if (isStudioDimmed) StudioTokens.AccentCyan else StudioTokens.SubtleBorder)
                ) {
                    Text(
                        text = if (isStudioDimmed) "Restore Studio" else "Dim Studio",
                        style = StudioTokens.TabularMonoMicro,
                        color = if (isStudioDimmed) StudioTokens.AccentCyan else StudioTokens.TextMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                COMPACT_LIGHT_SWATCHES.forEach { hex ->
                    val swatchColor = remember(hex) { Color(android.graphics.Color.parseColor(hex)) }
                    val selected = light.color.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) StudioTokens.AccentOrange else StudioTokens.SubtleBorder,
                                shape = androidx.compose.foundation.shape.CircleShape
                            )
                            .clickable { onUpdateLight(objectId, light.copy(color = hex)) }
                            .testTag("light_swatch_$hex")
                    )
                }
            }

            CompactSlider(
                label = "Intensity",
                value = intensity,
                valueRange = if (isPointLight) 0f..80f else 0f..20f,
                defaultValue = if (isPointLight) 24f else 4.5f,
                accentColor = Color(0xFFFACC15),
                testTag = "light_intensity_slider",
                onValueChange = { intensity = it },
                onValueChangeFinished = { onUpdateLight(objectId, light.copy(intensity = intensity)) }
            )
            if (isPointLight) {
                CompactSlider(
                    label = "Range",
                    value = distance,
                    valueRange = 2f..80f,
                    defaultValue = 36f,
                    suffix = "m",
                    accentColor = StudioTokens.AccentCyan,
                    testTag = "light_distance_slider",
                    onValueChange = { distance = it },
                    onValueChangeFinished = { onUpdateLight(objectId, light.copy(distance = distance)) }
                )
                CompactSlider(
                    label = "Falloff (Decay)",
                    value = decay,
                    valueRange = 0f..3f,
                    defaultValue = 1.0f,
                    accentColor = StudioTokens.AccentOrange,
                    testTag = "light_decay_slider",
                    onValueChange = { decay = it },
                    onValueChangeFinished = { onUpdateLight(objectId, light.copy(decay = decay)) }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Cast Shadow", style = StudioTokens.TabularCompact, color = StudioTokens.TextHigh)
                Switch(
                    checked = light.castShadow,
                    onCheckedChange = { onUpdateLight(objectId, light.copy(castShadow = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioTokens.OnAccentOrange,
                        checkedTrackColor = StudioTokens.AccentOrange
                    ),
                    modifier = Modifier.testTag("light_shadow_switch")
                )
            }
        }
    }
}

@Composable
private fun StudioLightCompactCard(
    enabled: Boolean,
    intensity: Float,
    onUpdate: (Boolean, Float) -> Unit
) {
    var sliderVal by remember(intensity) { mutableFloatStateOf(intensity) }
    Surface(
        color = StudioTokens.CardSurface,
        shape = StudioTokens.ControlShape,
        border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Studio Lighting", style = StudioTokens.TabularCompact, color = StudioTokens.TextHigh)
                Switch(
                    checked = enabled,
                    onCheckedChange = { onUpdate(it, sliderVal) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioTokens.OnAccentOrange,
                        checkedTrackColor = StudioTokens.AccentOrange
                    ),
                    modifier = Modifier.testTag("studio_light_switch")
                )
            }
            if (enabled) {
                CompactSlider(
                    label = "Brightness",
                    value = sliderVal,
                    valueRange = 0.1f..2.2f,
                    defaultValue = 1.0f,
                    testTag = "studio_light_intensity_slider",
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = { onUpdate(true, sliderVal) }
                )
            }
        }
    }
}

@Composable
private fun ModifierSubPanel(
    scene: SceneSnapshot,
    onApplySolidifyModifier: (String, Float, Float, Boolean) -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    onToggleShadeSmooth: () -> Unit
) {
    val active = scene.activeObject
    val isMesh = active?.primitiveType?.isMesh == true
    val selectedMeshCount = scene.selectedIds.count { id ->
        scene.objects.firstOrNull { it.id == id }?.primitiveType?.isMesh == true
    }

    var thickness by remember { mutableFloatStateOf(0.08f) }
    var offset by remember { mutableFloatStateOf(-1.0f) }
    var fillRim by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isMesh || active == null) {
            Text(
                text = "Select a 3D mesh to apply Solidify, Slice/Bisect, Separate, or multi-mesh Boolean operations.",
                style = MaterialTheme.typography.bodySmall,
                color = StudioTokens.TextMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp)
            )
            return@Column
        }

        // Solidify Shell Modifier Card
        Surface(
            color = StudioTokens.CardSurface,
            shape = StudioTokens.ControlShape,
            border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Layers, null, tint = StudioTokens.AccentOrange, modifier = Modifier.size(16.dp))
                    Text("Solidify Shell Modifier", style = MaterialTheme.typography.labelLarge, color = StudioTokens.TextHigh)
                }
                CompactSlider(
                    label = "Wall Thickness",
                    value = thickness,
                    valueRange = 0.01f..0.4f,
                    defaultValue = 0.08f,
                    suffix = "m",
                    testTag = "mod_solidify_thickness",
                    onValueChange = { thickness = it }
                )
                CompactSlider(
                    label = "Offset (-1 In / +1 Out)",
                    value = offset,
                    valueRange = -1.0f..1.0f,
                    defaultValue = -1.0f,
                    testTag = "mod_solidify_offset",
                    onValueChange = { offset = it }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Fill Rim Cap", style = StudioTokens.TabularCompact, color = StudioTokens.TextMedium)
                    Switch(
                        checked = fillRim,
                        onCheckedChange = { fillRim = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioTokens.OnAccentOrange,
                            checkedTrackColor = StudioTokens.AccentOrange
                        )
                    )
                }
                Button(
                    onClick = { onApplySolidifyModifier(active.id, thickness, offset, fillRim) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioTokens.AccentOrange,
                        contentColor = StudioTokens.OnAccentOrange
                    ),
                    shape = StudioTokens.ControlShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .testTag("mod_apply_solidify_button")
                ) {
                    Text("Apply Solidify Shell", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Mesh Operations Card (Slice, Loose Parts, Smooth)
        Surface(
            color = StudioTokens.CardSurface,
            shape = StudioTokens.ControlShape,
            border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Mesh Operations", style = MaterialTheme.typography.labelLarge, color = StudioTokens.TextHigh)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModifierActionButton(
                        icon = Icons.Filled.ContentCut,
                        label = "Slice / Bisect",
                        accent = StudioTokens.AccentOrange,
                        testTag = "mod_bisect_button",
                        onClick = onOpenSliceBar,
                        modifier = Modifier.weight(1f)
                    )
                    ModifierActionButton(
                        icon = Icons.AutoMirrored.Filled.CallSplit,
                        label = "Loose Parts",
                        accent = StudioTokens.AccentCyan,
                        testTag = "mod_separate_loose_button",
                        onClick = onSeparateLooseParts,
                        modifier = Modifier.weight(1f)
                    )
                }
                ModifierActionButton(
                    icon = Icons.Filled.Layers,
                    label = if (active.shadeSmooth) "Switch to Shade Flat" else "Switch to Shade Smooth",
                    accent = StudioTokens.TextHigh,
                    testTag = "mod_toggle_smooth_button",
                    onClick = onToggleShadeSmooth,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Multi-Mesh Boolean & Join Card
        Surface(
            color = StudioTokens.CardSurface,
            shape = StudioTokens.ControlShape,
            border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (selectedMeshCount >= 2) "Boolean & Join ($selectedMeshCount selected)" else "Boolean & Join (Select 2+ meshes)",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selectedMeshCount >= 2) StudioTokens.TextHigh else StudioTokens.TextLow
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModifierActionButton(
                        icon = Icons.AutoMirrored.Filled.CallMerge,
                        label = "Join",
                        accent = StudioTokens.AccentCyan,
                        enabled = selectedMeshCount >= 2,
                        testTag = "mod_join_button",
                        onClick = onJoinSelected,
                        modifier = Modifier.weight(1f)
                    )
                    ModifierActionButton(
                        icon = Icons.Filled.LayersClear,
                        label = "Cut",
                        accent = StudioTokens.StatusError,
                        enabled = selectedMeshCount >= 2,
                        testTag = "mod_bool_cut_button",
                        onClick = { onBooleanSelected("subtract") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ModifierActionButton(
                        icon = Icons.Filled.JoinLeft,
                        label = "Union",
                        accent = StudioTokens.AccentOrange,
                        enabled = selectedMeshCount >= 2,
                        testTag = "mod_bool_union_button",
                        onClick = { onBooleanSelected("union") },
                        modifier = Modifier.weight(1f)
                    )
                    ModifierActionButton(
                        icon = Icons.Filled.JoinInner,
                        label = "Intersect",
                        accent = StudioTokens.AccentCyan,
                        enabled = selectedMeshCount >= 2,
                        testTag = "mod_bool_intersect_button",
                        onClick = { onBooleanSelected("intersect") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun ModifierActionButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Surface(
        modifier = modifier
            .height(36.dp)
            .clip(StudioTokens.SmallChipShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        color = StudioTokens.GlassSurfaceSolid,
        shape = StudioTokens.SmallChipShape,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) StudioTokens.SubtleBorder else StudioTokens.SubtleBorder.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) accent else StudioTokens.TextLow,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = StudioTokens.TabularCompact,
                color = if (enabled) StudioTokens.TextHigh else StudioTokens.TextLow,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
