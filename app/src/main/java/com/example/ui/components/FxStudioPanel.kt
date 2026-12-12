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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ParticleEmitterConfig
import com.example.data.SceneObject
import com.example.data.SceneSnapshot
import com.example.mods.InstalledMod
import com.example.mods.ModLogEntry
import com.example.service.VideoExportProgress
import com.example.service.VideoResolution
import com.example.ui.theme.StudioTokens
import com.example.viewmodel.FxSubTab
import org.json.JSONObject

/**
 * Unified FX Tab combining VFX & Post-Processing, Particle Emitters, 3D Liquid Studio, and Mods/Mod Tools.
 */
@Composable
fun FxStudioPanel(
    scene: SceneSnapshot,
    activeSubTab: FxSubTab,
    installedMods: List<InstalledMod>,
    modLogs: List<ModLogEntry>,
    modControlValues: Map<String, Any>,
    videoExportProgress: VideoExportProgress,
    isFileBusy: Boolean,
    isPhysicsBaking: Boolean,
    onSelectSubTab: (FxSubTab) -> Unit,
    onClosePanel: () -> Unit,
    onExportAnimatedGlb: () -> Unit,
    onExportMp4: (VideoResolution) -> Unit,
    onApplyMotionPreset: (String) -> Unit,
    onSpawnVfxPreset: (String) -> Unit,
    onUpdateVfxLayerTrigger: (String, Int) -> Unit,
    onRemoveVfxLayer: (String) -> Unit,
    onSeekFrame: (Int) -> Unit,
    onUpdatePostProcessing: (Boolean?, Float?, Float?, Float?, Float?) -> Unit,
    onAddParticleEmitter: (String) -> Unit,
    onOpenCustomParticleBuilder: () -> Unit,
    onApplyParticlePreset: (String, String) -> Unit,
    onUpdateParticleConfig: (String, ParticleEmitterConfig) -> Unit,
    onTriggerParticleBurst: (String) -> Unit,
    onResetParticleEmitter: (String) -> Unit,
    onRequestParent: (SceneObject) -> Unit,
    onQuickLiquidSetup: (String) -> Unit,
    onAddFluidHelper: (String) -> Unit,
    onSetPhysicsGravityPreset: (String) -> Unit,
    onSetPhysicsGroundPlane: (Boolean) -> Unit,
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
    onToggleMod: (String, Boolean) -> Unit,
    onImportModClick: () -> Unit,
    onDeleteExternalMod: (String) -> Unit,
    onClearModLogs: () -> Unit,
    onDispatchModAction: (String, String, Any?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "FX & Simulation",
                style = MaterialTheme.typography.titleMedium,
                color = StudioTokens.TextHigh
            )
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(StudioTokens.SmallChipShape)
                    .clickable(onClick = onClosePanel)
                    .testTag("fx_close_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close FX Panel",
                    tint = StudioTokens.TextMedium,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // 4 Sub-Tab Pill Bar: VFX | Particles | Liquid | Mods
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(StudioTokens.ControlShape)
                .background(StudioTokens.CardSurface)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(
                FxSubTab.VFX to "VFX",
                FxSubTab.PARTICLES to "Particles",
                FxSubTab.LIQUID to "Liquid",
                FxSubTab.MODS to "Mods"
            ).forEach { (tab, label) ->
                val selected = activeSubTab == tab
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
                        .testTag("fx_subtab_${tab.name.lowercase()}"),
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (activeSubTab) {
                FxSubTab.VFX -> VfxAndAnimationPanel(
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

                FxSubTab.PARTICLES -> {
                    val parentObjName = scene.objects.firstOrNull { it.id == scene.activeObject?.parentId }?.name
                    ParticleInspectorPanel(
                        activeObject = scene.activeObject,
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

                FxSubTab.LIQUID -> Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Quick 3D Liquid Launchpad strip
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "water" to "Water Setup",
                                "honey_syrup" to "Honey",
                                "molten_lava" to "Lava"
                            ).forEach { (preset, label) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(StudioTokens.SmallChipShape)
                                        .clickable { onQuickLiquidSetup(preset) }
                                        .testTag("fx_liquid_quick_$preset"),
                                    color = StudioTokens.AccentCyanContainer,
                                    shape = StudioTokens.SmallChipShape,
                                    border = BorderStroke(1.dp, StudioTokens.AccentCyan.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                                    ) {
                                        Icon(Icons.Filled.WaterDrop, null, tint = StudioTokens.AccentCyan, modifier = Modifier.size(13.dp))
                                        Text(label, style = StudioTokens.TabularCompact, color = StudioTokens.AccentCyan, maxLines = 1)
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "create_domain" to "+ Domain",
                                "add_inflow" to "+ Inflow",
                                "add_outflow" to "+ Outflow"
                            ).forEach { (action, label) ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(StudioTokens.SmallChipShape)
                                        .clickable { onAddFluidHelper(action) }
                                        .testTag("fx_liquid_$action"),
                                    color = StudioTokens.CardSurface,
                                    shape = StudioTokens.SmallChipShape,
                                    border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(label, style = StudioTokens.TabularCompact, color = StudioTokens.TextHigh)
                                    }
                                }
                            }
                        }
                    }

                    PhysicsInspectorPanel(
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
                        onToggleObjectLiquid = onToggleObjectLiquid,
                        onUpdateObjectLiquid = onUpdateObjectLiquid,
                        onFreezeFluidToMesh = onFreezeFluidToMesh,
                        onFillObjectWithLiquid = onFillObjectWithLiquid,
                        onBakeToTimeline = onBakePhysicsAndFluid,
                        onTriggerExplosion = onTriggerExplosion,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }

                FxSubTab.MODS -> {
                    val hasModTools = installedMods.any { it.enabled && it.manifest.uiPanel.isNotEmpty() }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasModTools) {
                            Box(modifier = Modifier.height(260.dp)) {
                                ModToolsPanel(
                                    mods = installedMods,
                                    controlValues = modControlValues,
                                    onDispatchModAction = onDispatchModAction,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Box(modifier = Modifier.height(420.dp)) {
                            ModsManagerPanel(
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
            }
        }
    }
}
