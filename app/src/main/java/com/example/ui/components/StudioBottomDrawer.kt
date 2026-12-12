package com.example.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import org.json.JSONObject
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LightParams
import com.example.data.MaterialPbr
import com.example.data.ParticleEmitterConfig
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.data.SceneSnapshot
import com.example.data.Vec3
import com.example.mods.InstalledMod
import com.example.mods.ModLogEntry
import com.example.mods.ModMaterialPreset
import com.example.service.VideoExportProgress
import com.example.service.VideoResolution
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.InspectorTab

@Composable
fun StudioBottomDrawer(
    scene: SceneSnapshot,
    isExpanded: Boolean,
    activeTab: InspectorTab,
    maxExpandedHeight: Dp,
    onToggleExpanded: () -> Unit,
    onSelectTab: (InspectorTab) -> Unit,
    onSelectObject: (String) -> Unit,
    onToggleVisibility: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onRequestRename: (SceneObject) -> Unit,
    onDuplicate: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onRequestParent: (SceneObject) -> Unit,
    onClearParent: (String) -> Unit,
    onGroupSelected: () -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    onAddLight: (PrimitiveType) -> Unit,
    onTransformChange: (String, Vec3, Vec3, Vec3) -> Unit,
    onResetTransform: (String) -> Unit,
    onColorSelected: (String, String) -> Unit,
    onSnapStepSelected: (Float) -> Unit,
    onToggleShadeSmooth: () -> Unit,
    onTransformEditSelection: (Vec3, Vec3, Vec3) -> Unit,
    onSelectByNormal: (Vec3, String) -> Unit,
    onUpdateMaterial: (String, MaterialPbr) -> Unit,
    onApplyBuiltInMaterialPreset: (String) -> Unit = {},
    onApplyModMaterialPreset: (String, String) -> Unit,
    onConfigureEnvironment: (String?, Float?) -> Unit = { _, _ -> },
    onApplySolidifyModifier: (String, Float, Float, Boolean) -> Unit = { _, _, _, _ -> },
    onUpdateLight: (String, LightParams) -> Unit,
    onUpdateStudioLight: (Boolean, Float) -> Unit,
    onSwitchToMaterialPreview: () -> Unit,
    installedMods: List<InstalledMod>,
    modLogs: List<ModLogEntry>,
    modMaterialPresets: List<ModMaterialPreset>,
    modControlValues: Map<String, Any>,
    onToggleMod: (String, Boolean) -> Unit,
    onImportModClick: () -> Unit,
    onDeleteExternalMod: (String) -> Unit,
    onClearModLogs: () -> Unit,
    onDispatchModAction: (String, String, Any?) -> Unit,
    videoExportProgress: VideoExportProgress,
    isFileBusy: Boolean,
    onExportAnimatedGlb: () -> Unit,
    onExportMp4: (VideoResolution) -> Unit,
    onApplyMotionPreset: (String) -> Unit,
    onSpawnVfxPreset: (String) -> Unit,
    onUpdateVfxLayerTrigger: (String, Int) -> Unit,
    onRemoveVfxLayer: (String) -> Unit,
    onSeekFrame: (Int) -> Unit,
    onUpdatePostProcessing: (Boolean?, Float?, Float?, Float?, Float?) -> Unit,
    onAddParticleEmitter: (String) -> Unit,
    onApplyParticlePreset: (String, String) -> Unit,
    onUpdateParticleConfig: (String, ParticleEmitterConfig) -> Unit,
    onTriggerParticleBurst: (String) -> Unit,
    onResetParticleEmitter: (String) -> Unit,
    isPhysicsBaking: Boolean = false,
    onSetPhysicsGravityPreset: (String) -> Unit = {},
    onSetPhysicsGroundPlane: (Boolean) -> Unit = {},
    onQuickLiquidSetup: (String) -> Unit = {},
    onUpdateRigidBody: (String, JSONObject) -> Unit = { _, _ -> },
    onAddPhysicsConstraint: (String, String, String, Float) -> Unit = { _, _, _, _ -> },
    onRemovePhysicsConstraint: (String) -> Unit = {},
    onUpdateCloth: (String, JSONObject) -> Unit = { _, _ -> },
    onSetFluidRole: (String, String, JSONObject) -> Unit = { _, _, _ -> },
    onUpdateFluidDomain: (String, JSONObject) -> Unit = { _, _ -> },
    onFreezeFluidToMesh: (String) -> Unit = {},
    onFillObjectWithLiquid: (String) -> Unit = {},
    onBakePhysicsAndFluid: () -> Unit = {},
    onTriggerExplosion: () -> Unit = {},
    modifier: Modifier = Modifier,
    isLandscapeSidePane: Boolean = false
) {
    val isEditMode = scene.editState.isEditMode

    if (isLandscapeSidePane) {
        LandscapeSideInspector(
            scene = scene,
            isExpanded = isExpanded,
            isEditMode = isEditMode,
            activeTab = activeTab,
            onToggleExpanded = onToggleExpanded,
            onSelectTab = onSelectTab,
            onSelectObject = onSelectObject,
            onToggleVisibility = onToggleVisibility,
            onToggleLock = onToggleLock,
            onRequestRename = onRequestRename,
            onDuplicate = onDuplicate,
            onDelete = onDelete,
            onRequestParent = onRequestParent,
            onClearParent = onClearParent,
            onGroupSelected = onGroupSelected,
            onJoinSelected = onJoinSelected,
            onBooleanSelected = onBooleanSelected,
            onOpenSliceBar = onOpenSliceBar,
            onSeparateLooseParts = onSeparateLooseParts,
            onAddLight = onAddLight,
            onTransformChange = onTransformChange,
            onResetTransform = onResetTransform,
            onColorSelected = onColorSelected,
            onSnapStepSelected = onSnapStepSelected,
            onToggleShadeSmooth = onToggleShadeSmooth,
            onTransformEditSelection = onTransformEditSelection,
            onSelectByNormal = onSelectByNormal,
            onUpdateMaterial = onUpdateMaterial,
            onApplyBuiltInMaterialPreset = onApplyBuiltInMaterialPreset,
            onApplyModMaterialPreset = onApplyModMaterialPreset,
            onConfigureEnvironment = onConfigureEnvironment,
            onApplySolidifyModifier = onApplySolidifyModifier,
            onUpdateLight = onUpdateLight,
            onUpdateStudioLight = onUpdateStudioLight,
            onSwitchToMaterialPreview = onSwitchToMaterialPreview,
            installedMods = installedMods,
            modLogs = modLogs,
            modMaterialPresets = modMaterialPresets,
            modControlValues = modControlValues,
            onToggleMod = onToggleMod,
            onImportModClick = onImportModClick,
            onDeleteExternalMod = onDeleteExternalMod,
            onClearModLogs = onClearModLogs,
            onDispatchModAction = onDispatchModAction,
            videoExportProgress = videoExportProgress,
            isFileBusy = isFileBusy,
            onExportAnimatedGlb = onExportAnimatedGlb,
            onExportMp4 = onExportMp4,
            onApplyMotionPreset = onApplyMotionPreset,
            onSpawnVfxPreset = onSpawnVfxPreset,
            onUpdateVfxLayerTrigger = onUpdateVfxLayerTrigger,
            onRemoveVfxLayer = onRemoveVfxLayer,
            onSeekFrame = onSeekFrame,
            onUpdatePostProcessing = onUpdatePostProcessing,
            onAddParticleEmitter = onAddParticleEmitter,
            onApplyParticlePreset = onApplyParticlePreset,
            onUpdateParticleConfig = onUpdateParticleConfig,
            onTriggerParticleBurst = onTriggerParticleBurst,
            onResetParticleEmitter = onResetParticleEmitter,
            isPhysicsBaking = isPhysicsBaking,
            onSetPhysicsGravityPreset = onSetPhysicsGravityPreset,
            onSetPhysicsGroundPlane = onSetPhysicsGroundPlane,
            onQuickLiquidSetup = onQuickLiquidSetup,
            onUpdateRigidBody = onUpdateRigidBody,
            onAddPhysicsConstraint = onAddPhysicsConstraint,
            onRemovePhysicsConstraint = onRemovePhysicsConstraint,
            onUpdateCloth = onUpdateCloth,
            onSetFluidRole = onSetFluidRole,
            onUpdateFluidDomain = onUpdateFluidDomain,
            onFreezeFluidToMesh = onFreezeFluidToMesh,
            onFillObjectWithLiquid = onFillObjectWithLiquid,
            onBakePhysicsAndFluid = onBakePhysicsAndFluid,
            onTriggerExplosion = onTriggerExplosion,
            modifier = modifier
        )
        return
    }

    val targetContentHeight by animateDpAsState(
        targetValue = if (isExpanded) maxExpandedHeight else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drawer_height_anim"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (isEditMode) StudioCyan.copy(alpha = 0.55f) else BorderHairline
        ),
        tonalElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    DrawerTabPill(
                        icon = Icons.Filled.AccountTree,
                        label = stringResource(R.string.tab_outliner),
                        selected = isExpanded && activeTab == InspectorTab.OUTLINER,
                        testTag = "drawer_tab_outliner",
                        onClick = { onSelectTab(InspectorTab.OUTLINER) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.Tune,
                        label = stringResource(R.string.tab_properties),
                        selected = isExpanded && activeTab == InspectorTab.PROPERTIES,
                        testTag = "drawer_tab_properties",
                        onClick = { onSelectTab(InspectorTab.PROPERTIES) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.Palette,
                        label = stringResource(R.string.tab_material),
                        selected = isExpanded && activeTab == InspectorTab.MATERIAL,
                        testTag = "drawer_tab_material",
                        onClick = { onSelectTab(InspectorTab.MATERIAL) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.Grain,
                        label = stringResource(R.string.tab_particle),
                        selected = isExpanded && activeTab == InspectorTab.PARTICLE,
                        testTag = "drawer_tab_particle",
                        onClick = { onSelectTab(InspectorTab.PARTICLE) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.Science,
                        label = stringResource(R.string.tab_physics),
                        selected = isExpanded && activeTab == InspectorTab.PHYSICS,
                        testTag = "drawer_tab_physics",
                        onClick = { onSelectTab(InspectorTab.PHYSICS) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.AutoAwesome,
                        label = stringResource(R.string.tab_vfx_anim),
                        selected = isExpanded && activeTab == InspectorTab.VFX_ANIM,
                        testTag = "drawer_tab_vfx_anim",
                        onClick = { onSelectTab(InspectorTab.VFX_ANIM) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.AutoFixHigh,
                        label = stringResource(R.string.tab_mod_tools),
                        selected = isExpanded && activeTab == InspectorTab.MOD_TOOLS,
                        testTag = "drawer_tab_mod_tools",
                        onClick = { onSelectTab(InspectorTab.MOD_TOOLS) }
                    )

                    DrawerTabPill(
                        icon = Icons.Filled.Extension,
                        label = stringResource(R.string.tab_mods),
                        selected = isExpanded && activeTab == InspectorTab.MODS,
                        testTag = "drawer_tab_mods",
                        onClick = { onSelectTab(InspectorTab.MODS) }
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onToggleExpanded)
                        .testTag("drawer_expand_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = stringResource(R.string.cd_toggle_drawer),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (targetContentHeight > 1.dp) {
                HorizontalDivider(color = BorderHairline, thickness = 1.dp)
                InspectorTabBody(
                    scene = scene,
                    activeTab = activeTab,
                    onSelectObject = onSelectObject,
                    onToggleVisibility = onToggleVisibility,
                    onToggleLock = onToggleLock,
                    onRequestRename = onRequestRename,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    onRequestParent = onRequestParent,
                    onClearParent = onClearParent,
                    onGroupSelected = onGroupSelected,
                    onJoinSelected = onJoinSelected,
                    onBooleanSelected = onBooleanSelected,
                    onOpenSliceBar = onOpenSliceBar,
                    onSeparateLooseParts = onSeparateLooseParts,
                    onAddLight = onAddLight,
                    onTransformChange = onTransformChange,
                    onResetTransform = onResetTransform,
                    onColorSelected = onColorSelected,
                    onSnapStepSelected = onSnapStepSelected,
                    onToggleShadeSmooth = onToggleShadeSmooth,
                    onTransformEditSelection = onTransformEditSelection,
                    onSelectByNormal = onSelectByNormal,
                    onUpdateMaterial = onUpdateMaterial,
                    onApplyBuiltInMaterialPreset = onApplyBuiltInMaterialPreset,
                    onApplyModMaterialPreset = onApplyModMaterialPreset,
                    onConfigureEnvironment = onConfigureEnvironment,
                    onApplySolidifyModifier = onApplySolidifyModifier,
                    onUpdateLight = onUpdateLight,
                    onUpdateStudioLight = onUpdateStudioLight,
                    onSwitchToMaterialPreview = onSwitchToMaterialPreview,
                    installedMods = installedMods,
                    modLogs = modLogs,
                    modMaterialPresets = modMaterialPresets,
                    modControlValues = modControlValues,
                    onToggleMod = onToggleMod,
                    onImportModClick = onImportModClick,
                    onDeleteExternalMod = onDeleteExternalMod,
                    onClearModLogs = onClearModLogs,
                    onDispatchModAction = onDispatchModAction,
                    videoExportProgress = videoExportProgress,
                    isFileBusy = isFileBusy,
                    onExportAnimatedGlb = onExportAnimatedGlb,
                    onExportMp4 = onExportMp4,
                    onApplyMotionPreset = onApplyMotionPreset,
                    onSpawnVfxPreset = onSpawnVfxPreset,
                    onUpdateVfxLayerTrigger = onUpdateVfxLayerTrigger,
                    onRemoveVfxLayer = onRemoveVfxLayer,
                    onSeekFrame = onSeekFrame,
                    onUpdatePostProcessing = onUpdatePostProcessing,
                    onAddParticleEmitter = onAddParticleEmitter,
                    onApplyParticlePreset = onApplyParticlePreset,
                    onUpdateParticleConfig = onUpdateParticleConfig,
                    onTriggerParticleBurst = onTriggerParticleBurst,
                    onResetParticleEmitter = onResetParticleEmitter,
                    isPhysicsBaking = isPhysicsBaking,
                    onSetPhysicsGravityPreset = onSetPhysicsGravityPreset,
                    onSetPhysicsGroundPlane = onSetPhysicsGroundPlane,
                    onQuickLiquidSetup = onQuickLiquidSetup,
                    onUpdateRigidBody = onUpdateRigidBody,
                    onAddPhysicsConstraint = onAddPhysicsConstraint,
                    onRemovePhysicsConstraint = onRemovePhysicsConstraint,
                    onUpdateCloth = onUpdateCloth,
                    onSetFluidRole = onSetFluidRole,
                    onUpdateFluidDomain = onUpdateFluidDomain,
                    onFreezeFluidToMesh = onFreezeFluidToMesh,
                    onFillObjectWithLiquid = onFillObjectWithLiquid,
                    onBakePhysicsAndFluid = onBakePhysicsAndFluid,
                    onTriggerExplosion = onTriggerExplosion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(targetContentHeight)
                )
            }
        }
    }
}

@Composable
private fun LandscapeSideInspector(
    scene: SceneSnapshot,
    isExpanded: Boolean,
    isEditMode: Boolean,
    activeTab: InspectorTab,
    onToggleExpanded: () -> Unit,
    onSelectTab: (InspectorTab) -> Unit,
    onSelectObject: (String) -> Unit,
    onToggleVisibility: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onRequestRename: (SceneObject) -> Unit,
    onDuplicate: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onRequestParent: (SceneObject) -> Unit,
    onClearParent: (String) -> Unit,
    onGroupSelected: () -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    onAddLight: (PrimitiveType) -> Unit,
    onTransformChange: (String, Vec3, Vec3, Vec3) -> Unit,
    onResetTransform: (String) -> Unit,
    onColorSelected: (String, String) -> Unit,
    onSnapStepSelected: (Float) -> Unit,
    onToggleShadeSmooth: () -> Unit,
    onTransformEditSelection: (Vec3, Vec3, Vec3) -> Unit,
    onSelectByNormal: (Vec3, String) -> Unit,
    onUpdateMaterial: (String, MaterialPbr) -> Unit,
    onApplyBuiltInMaterialPreset: (String) -> Unit,
    onApplyModMaterialPreset: (String, String) -> Unit,
    onConfigureEnvironment: (String?, Float?) -> Unit,
    onApplySolidifyModifier: (String, Float, Float, Boolean) -> Unit,
    onUpdateLight: (String, LightParams) -> Unit,
    onUpdateStudioLight: (Boolean, Float) -> Unit,
    onSwitchToMaterialPreview: () -> Unit,
    installedMods: List<InstalledMod>,
    modLogs: List<ModLogEntry>,
    modMaterialPresets: List<ModMaterialPreset>,
    modControlValues: Map<String, Any>,
    onToggleMod: (String, Boolean) -> Unit,
    onImportModClick: () -> Unit,
    onDeleteExternalMod: (String) -> Unit,
    onClearModLogs: () -> Unit,
    onDispatchModAction: (String, String, Any?) -> Unit,
    videoExportProgress: VideoExportProgress,
    isFileBusy: Boolean,
    onExportAnimatedGlb: () -> Unit,
    onExportMp4: (VideoResolution) -> Unit,
    onApplyMotionPreset: (String) -> Unit,
    onSpawnVfxPreset: (String) -> Unit,
    onUpdateVfxLayerTrigger: (String, Int) -> Unit,
    onRemoveVfxLayer: (String) -> Unit,
    onSeekFrame: (Int) -> Unit,
    onUpdatePostProcessing: (Boolean?, Float?, Float?, Float?, Float?) -> Unit,
    onAddParticleEmitter: (String) -> Unit,
    onApplyParticlePreset: (String, String) -> Unit,
    onUpdateParticleConfig: (String, ParticleEmitterConfig) -> Unit,
    onTriggerParticleBurst: (String) -> Unit,
    onResetParticleEmitter: (String) -> Unit,
    isPhysicsBaking: Boolean,
    onSetPhysicsGravityPreset: (String) -> Unit,
    onSetPhysicsGroundPlane: (Boolean) -> Unit,
    onQuickLiquidSetup: (String) -> Unit,
    onUpdateRigidBody: (String, JSONObject) -> Unit,
    onAddPhysicsConstraint: (String, String, String, Float) -> Unit,
    onRemovePhysicsConstraint: (String) -> Unit,
    onUpdateCloth: (String, JSONObject) -> Unit,
    onSetFluidRole: (String, String, JSONObject) -> Unit,
    onUpdateFluidDomain: (String, JSONObject) -> Unit,
    onFreezeFluidToMesh: (String) -> Unit,
    onFillObjectWithLiquid: (String) -> Unit,
    onBakePhysicsAndFluid: () -> Unit,
    onTriggerExplosion: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isExpanded) {
        Surface(
            modifier = modifier
                .navigationBarsPadding()
                .padding(end = 10.dp),
            color = PanelDarkTranslucent,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (isEditMode) StudioCyan.copy(alpha = 0.55f) else BorderHairline
            ),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SideRailTabButton(
                    icon = Icons.Filled.AccountTree,
                    label = "Scene",
                    selected = false,
                    testTag = "drawer_tab_outliner",
                    onClick = { onSelectTab(InspectorTab.OUTLINER) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.Tune,
                    label = "Props",
                    selected = false,
                    testTag = "drawer_tab_properties",
                    onClick = { onSelectTab(InspectorTab.PROPERTIES) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.Palette,
                    label = "Mat",
                    selected = false,
                    testTag = "drawer_tab_material",
                    onClick = { onSelectTab(InspectorTab.MATERIAL) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.Grain,
                    label = "Part",
                    selected = false,
                    testTag = "drawer_tab_particle",
                    onClick = { onSelectTab(InspectorTab.PARTICLE) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.Science,
                    label = "Phys",
                    selected = false,
                    testTag = "drawer_tab_physics",
                    onClick = { onSelectTab(InspectorTab.PHYSICS) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.AutoAwesome,
                    label = "VFX",
                    selected = false,
                    testTag = "drawer_tab_vfx_anim",
                    onClick = { onSelectTab(InspectorTab.VFX_ANIM) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.AutoFixHigh,
                    label = "Tools",
                    selected = false,
                    testTag = "drawer_tab_mod_tools",
                    onClick = { onSelectTab(InspectorTab.MOD_TOOLS) }
                )
                SideRailTabButton(
                    icon = Icons.Filled.Extension,
                    label = "Mods",
                    selected = false,
                    testTag = "drawer_tab_mods",
                    onClick = { onSelectTab(InspectorTab.MODS) }
                )
            }
        }
        return
    }

    Surface(
        modifier = modifier
            .width(316.dp)
            .fillMaxHeight()
            .navigationBarsPadding()
            .padding(end = 10.dp, bottom = 10.dp),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            if (isEditMode) StudioCyan.copy(alpha = 0.55f) else BorderHairline
        ),
        tonalElevation = 6.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DrawerTabPill(
                        icon = Icons.Filled.AccountTree,
                        label = stringResource(R.string.tab_outliner),
                        selected = activeTab == InspectorTab.OUTLINER,
                        testTag = "drawer_tab_outliner",
                        onClick = { onSelectTab(InspectorTab.OUTLINER) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.Tune,
                        label = stringResource(R.string.tab_properties),
                        selected = activeTab == InspectorTab.PROPERTIES,
                        testTag = "drawer_tab_properties",
                        onClick = { onSelectTab(InspectorTab.PROPERTIES) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.Palette,
                        label = stringResource(R.string.tab_material),
                        selected = activeTab == InspectorTab.MATERIAL,
                        testTag = "drawer_tab_material",
                        onClick = { onSelectTab(InspectorTab.MATERIAL) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.Grain,
                        label = stringResource(R.string.tab_particle),
                        selected = activeTab == InspectorTab.PARTICLE,
                        testTag = "drawer_tab_particle",
                        onClick = { onSelectTab(InspectorTab.PARTICLE) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.Science,
                        label = stringResource(R.string.tab_physics),
                        selected = activeTab == InspectorTab.PHYSICS,
                        testTag = "drawer_tab_physics",
                        onClick = { onSelectTab(InspectorTab.PHYSICS) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.AutoAwesome,
                        label = stringResource(R.string.tab_vfx_anim),
                        selected = activeTab == InspectorTab.VFX_ANIM,
                        testTag = "drawer_tab_vfx_anim",
                        onClick = { onSelectTab(InspectorTab.VFX_ANIM) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.AutoFixHigh,
                        label = stringResource(R.string.tab_mod_tools),
                        selected = activeTab == InspectorTab.MOD_TOOLS,
                        testTag = "drawer_tab_mod_tools",
                        onClick = { onSelectTab(InspectorTab.MOD_TOOLS) }
                    )
                    DrawerTabPill(
                        icon = Icons.Filled.Extension,
                        label = stringResource(R.string.tab_mods),
                        selected = activeTab == InspectorTab.MODS,
                        testTag = "drawer_tab_mods",
                        onClick = { onSelectTab(InspectorTab.MODS) }
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onToggleExpanded)
                        .testTag("drawer_expand_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.ChevronRight,
                        contentDescription = stringResource(R.string.cd_toggle_drawer),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = BorderHairline, thickness = 1.dp)

            InspectorTabBody(
                scene = scene,
                activeTab = activeTab,
                onSelectObject = onSelectObject,
                onToggleVisibility = onToggleVisibility,
                onToggleLock = onToggleLock,
                onRequestRename = onRequestRename,
                onDuplicate = onDuplicate,
                onDelete = onDelete,
                onRequestParent = onRequestParent,
                onClearParent = onClearParent,
                onGroupSelected = onGroupSelected,
                onJoinSelected = onJoinSelected,
                onBooleanSelected = onBooleanSelected,
                onOpenSliceBar = onOpenSliceBar,
                onSeparateLooseParts = onSeparateLooseParts,
                onAddLight = onAddLight,
                onTransformChange = onTransformChange,
                onResetTransform = onResetTransform,
                onColorSelected = onColorSelected,
                onSnapStepSelected = onSnapStepSelected,
                onToggleShadeSmooth = onToggleShadeSmooth,
                onTransformEditSelection = onTransformEditSelection,
                onSelectByNormal = onSelectByNormal,
                onUpdateMaterial = onUpdateMaterial,
                onApplyBuiltInMaterialPreset = onApplyBuiltInMaterialPreset,
                onApplyModMaterialPreset = onApplyModMaterialPreset,
                onConfigureEnvironment = onConfigureEnvironment,
                onApplySolidifyModifier = onApplySolidifyModifier,
                onUpdateLight = onUpdateLight,
                onUpdateStudioLight = onUpdateStudioLight,
                onSwitchToMaterialPreview = onSwitchToMaterialPreview,
                installedMods = installedMods,
                modLogs = modLogs,
                modMaterialPresets = modMaterialPresets,
                modControlValues = modControlValues,
                onToggleMod = onToggleMod,
                onImportModClick = onImportModClick,
                onDeleteExternalMod = onDeleteExternalMod,
                onClearModLogs = onClearModLogs,
                onDispatchModAction = onDispatchModAction,
                videoExportProgress = videoExportProgress,
                isFileBusy = isFileBusy,
                onExportAnimatedGlb = onExportAnimatedGlb,
                onExportMp4 = onExportMp4,
                onApplyMotionPreset = onApplyMotionPreset,
                onSpawnVfxPreset = onSpawnVfxPreset,
                onUpdateVfxLayerTrigger = onUpdateVfxLayerTrigger,
                onRemoveVfxLayer = onRemoveVfxLayer,
                onSeekFrame = onSeekFrame,
                onUpdatePostProcessing = onUpdatePostProcessing,
                onAddParticleEmitter = onAddParticleEmitter,
                onApplyParticlePreset = onApplyParticlePreset,
                onUpdateParticleConfig = onUpdateParticleConfig,
                onTriggerParticleBurst = onTriggerParticleBurst,
                onResetParticleEmitter = onResetParticleEmitter,
                isPhysicsBaking = isPhysicsBaking,
                onSetPhysicsGravityPreset = onSetPhysicsGravityPreset,
                onSetPhysicsGroundPlane = onSetPhysicsGroundPlane,
                onQuickLiquidSetup = onQuickLiquidSetup,
                onUpdateRigidBody = onUpdateRigidBody,
                onAddPhysicsConstraint = onAddPhysicsConstraint,
                onRemovePhysicsConstraint = onRemovePhysicsConstraint,
                onUpdateCloth = onUpdateCloth,
                onSetFluidRole = onSetFluidRole,
                onUpdateFluidDomain = onUpdateFluidDomain,
                onFreezeFluidToMesh = onFreezeFluidToMesh,
                onFillObjectWithLiquid = onFillObjectWithLiquid,
                onBakePhysicsAndFluid = onBakePhysicsAndFluid,
                onTriggerExplosion = onTriggerExplosion,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }
}

@Composable
private fun InspectorTabBody(
    scene: SceneSnapshot,
    activeTab: InspectorTab,
    onSelectObject: (String) -> Unit,
    onToggleVisibility: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onRequestRename: (SceneObject) -> Unit,
    onDuplicate: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onRequestParent: (SceneObject) -> Unit,
    onClearParent: (String) -> Unit,
    onGroupSelected: () -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    onAddLight: (PrimitiveType) -> Unit,
    onTransformChange: (String, Vec3, Vec3, Vec3) -> Unit,
    onResetTransform: (String) -> Unit,
    onColorSelected: (String, String) -> Unit,
    onSnapStepSelected: (Float) -> Unit,
    onToggleShadeSmooth: () -> Unit,
    onTransformEditSelection: (Vec3, Vec3, Vec3) -> Unit,
    onSelectByNormal: (Vec3, String) -> Unit,
    onUpdateMaterial: (String, MaterialPbr) -> Unit,
    onApplyBuiltInMaterialPreset: (String) -> Unit,
    onApplyModMaterialPreset: (String, String) -> Unit,
    onConfigureEnvironment: (String?, Float?) -> Unit,
    onApplySolidifyModifier: (String, Float, Float, Boolean) -> Unit,
    onUpdateLight: (String, LightParams) -> Unit,
    onUpdateStudioLight: (Boolean, Float) -> Unit,
    onSwitchToMaterialPreview: () -> Unit,
    installedMods: List<InstalledMod>,
    modLogs: List<ModLogEntry>,
    modMaterialPresets: List<ModMaterialPreset>,
    modControlValues: Map<String, Any>,
    onToggleMod: (String, Boolean) -> Unit,
    onImportModClick: () -> Unit,
    onDeleteExternalMod: (String) -> Unit,
    onClearModLogs: () -> Unit,
    onDispatchModAction: (String, String, Any?) -> Unit,
    videoExportProgress: VideoExportProgress,
    isFileBusy: Boolean,
    onExportAnimatedGlb: () -> Unit,
    onExportMp4: (VideoResolution) -> Unit,
    onApplyMotionPreset: (String) -> Unit,
    onSpawnVfxPreset: (String) -> Unit,
    onUpdateVfxLayerTrigger: (String, Int) -> Unit,
    onRemoveVfxLayer: (String) -> Unit,
    onSeekFrame: (Int) -> Unit,
    onUpdatePostProcessing: (Boolean?, Float?, Float?, Float?, Float?) -> Unit,
    onAddParticleEmitter: (String) -> Unit,
    onApplyParticlePreset: (String, String) -> Unit,
    onUpdateParticleConfig: (String, ParticleEmitterConfig) -> Unit,
    onTriggerParticleBurst: (String) -> Unit,
    onResetParticleEmitter: (String) -> Unit,
    isPhysicsBaking: Boolean,
    onSetPhysicsGravityPreset: (String) -> Unit,
    onSetPhysicsGroundPlane: (Boolean) -> Unit,
    onQuickLiquidSetup: (String) -> Unit,
    onUpdateRigidBody: (String, JSONObject) -> Unit,
    onAddPhysicsConstraint: (String, String, String, Float) -> Unit,
    onRemovePhysicsConstraint: (String) -> Unit,
    onUpdateCloth: (String, JSONObject) -> Unit,
    onSetFluidRole: (String, String, JSONObject) -> Unit,
    onUpdateFluidDomain: (String, JSONObject) -> Unit,
    onFreezeFluidToMesh: (String) -> Unit,
    onFillObjectWithLiquid: (String) -> Unit,
    onBakePhysicsAndFluid: () -> Unit,
    onTriggerExplosion: () -> Unit,
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = activeTab,
        label = "inspector_tab_crossfade",
        modifier = modifier
    ) { tab ->
        when (tab) {
            InspectorTab.OUTLINER -> OutlinerPanel(
                objects = scene.objects,
                selectedIds = scene.selectedIds,
                activeObjectId = scene.activeObjectId,
                onSelectObject = onSelectObject,
                onToggleVisibility = onToggleVisibility,
                onToggleLock = onToggleLock,
                onRequestRename = onRequestRename,
                onDuplicate = onDuplicate,
                onDelete = onDelete,
                onRequestParent = onRequestParent,
                onClearParent = onClearParent,
                onGroupSelected = onGroupSelected,
                onJoinSelected = onJoinSelected,
                onBooleanSelected = onBooleanSelected,
                onOpenSliceBar = onOpenSliceBar,
                onSeparateLooseParts = onSeparateLooseParts,
                onAddLight = onAddLight,
                modifier = Modifier.fillMaxSize()
            )

            InspectorTab.PROPERTIES -> PropertiesPanel(
                activeObject = scene.activeObject,
                editState = scene.editState,
                snapEnabled = scene.snapEnabled,
                snapStep = scene.snapStep,
                studioLightEnabled = scene.studioLightEnabled,
                studioLightIntensity = scene.studioLightIntensity,
                onTransformChange = onTransformChange,
                onResetTransform = onResetTransform,
                onUnlockObject = { id -> onToggleLock(id, false) },
                onRenameRequest = onRequestRename,
                onColorSelected = onColorSelected,
                onSnapStepSelected = onSnapStepSelected,
                onToggleShadeSmooth = onToggleShadeSmooth,
                onTransformEditSelection = onTransformEditSelection,
                onSelectByNormal = onSelectByNormal,
                onUpdateLight = onUpdateLight,
                onUpdateStudioLight = onUpdateStudioLight,
                modifier = Modifier.fillMaxSize()
            )

            InspectorTab.MATERIAL -> {
                val selectedMeshCount = scene.selectedIds.count { id ->
                    scene.objects.firstOrNull { it.id == id }?.primitiveType?.isMesh == true
                }.coerceAtLeast(if (scene.activeObject?.primitiveType?.isMesh == true) 1 else 0)
                MaterialPanel(
                    activeObject = scene.activeObject,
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

            InspectorTab.PARTICLE -> {
                val parentObjName = scene.objects.firstOrNull {
                    it.id == scene.activeObject?.parentId
                }?.name
                ParticleInspectorPanel(
                    activeObject = scene.activeObject,
                    parentName = parentObjName,
                    onAddPresetEmitter = onAddParticleEmitter,
                    onApplyPreset = onApplyParticlePreset,
                    onUpdateConfig = onUpdateParticleConfig,
                    onTriggerBurst = onTriggerParticleBurst,
                    onResetEmitter = onResetParticleEmitter,
                    onRequestAttachToObject = onRequestParent,
                    modifier = Modifier.fillMaxSize()
                )
            }

            InspectorTab.PHYSICS -> PhysicsInspectorPanel(
                activeObject = scene.activeObject,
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
                onFreezeFluidToMesh = onFreezeFluidToMesh,
                onFillObjectWithLiquid = onFillObjectWithLiquid,
                onBakeToTimeline = onBakePhysicsAndFluid,
                onTriggerExplosion = onTriggerExplosion,
                modifier = Modifier.fillMaxSize()
            )

            InspectorTab.VFX_ANIM -> VfxAndAnimationPanel(
                scene = scene,
                videoExportProgress = videoExportProgress,
                isFileBusy = isFileBusy,
                onExportAnimatedGlb = onExportAnimatedGlb,
                onExportMp4 = onExportMp4,
                onApplyMotionPreset = onApplyMotionPreset,
                onSpawnVfxPreset = onSpawnVfxPreset,
                onUpdateVfxLayerTrigger = onUpdateVfxLayerTrigger,
                onRemoveVfxLayer = onRemoveVfxLayer,
                onSeekFrame = onSeekFrame,
                onUpdatePostProcessing = onUpdatePostProcessing,
                modifier = Modifier.fillMaxSize()
            )

            InspectorTab.MOD_TOOLS -> ModToolsPanel(
                mods = installedMods,
                controlValues = modControlValues,
                onDispatchModAction = onDispatchModAction,
                modifier = Modifier.fillMaxSize()
            )

            InspectorTab.MODS -> ModsManagerPanel(
                mods = installedMods,
                logs = modLogs,
                onToggleMod = onToggleMod,
                onImportModClick = onImportModClick,
                onDeleteExternalMod = onDeleteExternalMod,
                onClearLogs = onClearModLogs,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SideRailTabButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) BlenderOrangeContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) BlenderOrange else TextPrimary,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) BlenderOrange else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DrawerTabPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) BlenderOrangeContainer else SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) BlenderOrange else TextSecondary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) BlenderOrange else TextPrimary,
            maxLines = 1
        )
    }
}
