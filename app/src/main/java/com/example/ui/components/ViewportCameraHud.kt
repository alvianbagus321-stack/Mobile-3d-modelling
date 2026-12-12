package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.filled.AlignHorizontalCenter
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CameraPreset
import com.example.data.CameraProjection
import com.example.data.EditState
import com.example.data.SelectionMode
import com.example.mods.PerformanceMetrics
import com.example.mods.SimulationState
import com.example.ui.theme.StudioTokens

/**
 * Subtle, non-intrusive top-left sub-HUD matching the minimalist Blender mobile look:
 * "Cube • 12 Tris • 60 FPS" (and optional expanded Performance Telemetry when enabled in overflow menu).
 */
@Composable
fun ViewportSubHud(
    activeObjectName: String?,
    objectCount: Int,
    triangleCount: Int,
    editState: EditState,
    metrics: PerformanceMetrics,
    simulationState: SimulationState,
    showPerfHud: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val summaryText = if (editState.isEditMode) {
            "EDIT • V:${editState.vertexCount} E:${editState.edgeCount} F:${editState.faceCount} • ${metrics.fps} FPS"
        } else {
            val subject = activeObjectName ?: "$objectCount Objects"
            "$subject • $triangleCount Tris • ${metrics.fps} FPS"
        }

        Text(
            text = summaryText,
            style = StudioTokens.TabularCompact,
            color = if (editState.isEditMode) StudioTokens.AccentCyan else StudioTokens.TextMedium.copy(alpha = 0.85f),
            maxLines = 1,
            modifier = Modifier.testTag("viewport_sub_hud_text")
        )

        AnimatedVisibility(visible = showPerfHud) {
            PerformanceHudOverlay(
                metrics = metrics,
                simulationState = simulationState
            )
        }
    }
}

/**
 * Compact "Persp ▾" / "Ortho ▾" floating camera pill placed right below the top-right 3D RGB Axis Gizmo.
 * Tapping opens camera projection toggle, view presets, Frame Selected, and Reset View without clutter.
 */
@Composable
fun CameraProjectionPill(
    cameraProjection: CameraProjection,
    onToggleProjection: () -> Unit,
    onSelectPreset: (CameraPreset) -> Unit,
    onFrameSelected: () -> Unit,
    onResetCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val isOrtho = cameraProjection == CameraProjection.ORTHOGRAPHIC

    Box(modifier = modifier) {
        FloatingGlassSurface(
            modifier = Modifier
                .height(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .clickable { showMenu = true }
                .testTag("camera_projection_toggle"),
            shape = RoundedCornerShape(9.dp),
            borderColor = if (isOrtho) StudioTokens.AccentCyan.copy(alpha = 0.6f) else StudioTokens.SubtleBorder
        ) {
            Row(
                modifier = Modifier.padding(start = 9.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isOrtho) stringResource(R.string.projection_ortho) else stringResource(R.string.projection_persp),
                    style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.Medium),
                    color = if (isOrtho) StudioTokens.AccentCyan else StudioTokens.TextHigh
                )
                Icon(
                    imageVector = Icons.Filled.ArrowDropDown,
                    contentDescription = "Camera View Options",
                    tint = StudioTokens.TextMedium,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            containerColor = StudioTokens.GlassSurfaceSolid,
            shape = RoundedCornerShape(14.dp)
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isOrtho) "Switch to Perspective" else "Switch to Orthographic",
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioTokens.AccentOrange
                    )
                },
                onClick = {
                    showMenu = false
                    onToggleProjection()
                },
                modifier = Modifier.testTag("camera_toggle_projection_item")
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(Icons.Filled.CenterFocusStrong, null, tint = StudioTokens.TextMedium, modifier = Modifier.size(16.dp))
                },
                text = { Text("Frame Selected", style = MaterialTheme.typography.bodySmall, color = StudioTokens.TextHigh) },
                onClick = {
                    showMenu = false
                    onFrameSelected()
                },
                modifier = Modifier.testTag("camera_frame_button")
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(Icons.Filled.RestartAlt, null, tint = StudioTokens.TextMedium, modifier = Modifier.size(16.dp))
                },
                text = { Text("Reset Camera", style = MaterialTheme.typography.bodySmall, color = StudioTokens.TextHigh) },
                onClick = {
                    showMenu = false
                    onResetCamera()
                },
                modifier = Modifier.testTag("camera_reset_button")
            )
            HorizontalDivider(color = StudioTokens.SubtleBorder, modifier = Modifier.padding(vertical = 3.dp))
            CameraPreset.entries.forEach { preset ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTokens.TextHigh
                        )
                    },
                    onClick = {
                        showMenu = false
                        onSelectPreset(preset)
                    },
                    modifier = Modifier.testTag("camera_preset_${preset.wireName}")
                )
            }
        }
    }
}

/**
 * Contextual Floating Action Pill shown cleanly below the Top Bar ONLY when relevant:
 * 1. Edit Mode: [Vertex | Edge | Face] + All + Smooth
 * 2. Multi-Object Selection (2+): [Join | Cut (Bool) | Align | Group]
 * 3. Physics / Fluid active: [▶ Play / ⏸ | ↺ Reset | Bake]
 */
@Composable
fun ContextualActionPill(
    isEditMode: Boolean,
    editState: EditState,
    selectedCount: Int,
    selectedMeshCount: Int,
    hasPhysicsOrFluid: Boolean,
    isPhysicsPlaying: Boolean,
    isPhysicsBaking: Boolean,
    onSelectEditMode: (SelectionMode) -> Unit,
    onSelectAllEdit: () -> Unit,
    onToggleShadeSmooth: () -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanCutSelected: () -> Unit,
    onAlignSelected: () -> Unit,
    onGroupSelected: () -> Unit,
    onTogglePhysicsPlay: () -> Unit,
    onResetPhysics: () -> Unit,
    onBakePhysics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visible = isEditMode || selectedCount >= 2 || hasPhysicsOrFluid

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { -it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        FloatingGlassSurface(
            shape = StudioTokens.CapsuleShape,
            borderColor = when {
                isEditMode -> StudioTokens.AccentCyan.copy(alpha = 0.6f)
                selectedCount >= 2 -> StudioTokens.AccentOrange.copy(alpha = 0.55f)
                else -> StudioTokens.SubtleBorder
            }
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when {
                    isEditMode -> {
                        ContextPillChip(
                            icon = Icons.Filled.FiberManualRecord,
                            label = "Vertex",
                            selected = editState.selectionMode == SelectionMode.VERTEX,
                            accent = StudioTokens.AccentCyan,
                            testTag = "edit_sel_vertex",
                            onClick = { onSelectEditMode(SelectionMode.VERTEX) }
                        )
                        ContextPillChip(
                            icon = Icons.Filled.HorizontalRule,
                            label = "Edge",
                            selected = editState.selectionMode == SelectionMode.EDGE,
                            accent = StudioTokens.AccentCyan,
                            testTag = "edit_sel_edge",
                            onClick = { onSelectEditMode(SelectionMode.EDGE) }
                        )
                        ContextPillChip(
                            icon = Icons.Filled.CropSquare,
                            label = "Face",
                            selected = editState.selectionMode == SelectionMode.FACE,
                            accent = StudioTokens.AccentCyan,
                            testTag = "edit_sel_face",
                            onClick = { onSelectEditMode(SelectionMode.FACE) }
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(StudioTokens.SubtleBorder)
                        )
                        ContextPillChip(
                            icon = Icons.Filled.SelectAll,
                            label = if (editState.selectedIndices.isNotEmpty()) "All (${editState.selectedIndices.size})" else "All",
                            selected = false,
                            accent = StudioTokens.TextHigh,
                            testTag = "edit_select_all_button",
                            onClick = onSelectAllEdit
                        )
                        ContextPillChip(
                            icon = null,
                            label = if (editState.shadeSmooth) "Smooth" else "Flat",
                            selected = editState.shadeSmooth,
                            accent = StudioTokens.AccentOrange,
                            testTag = "edit_shade_smooth_toggle",
                            onClick = onToggleShadeSmooth
                        )
                    }

                    selectedCount >= 2 -> {
                        if (selectedMeshCount >= 2) {
                            ContextPillChip(
                                icon = Icons.AutoMirrored.Filled.CallMerge,
                                label = "Join",
                                selected = false,
                                accent = StudioTokens.AccentCyan,
                                testTag = "viewport_join_button",
                                onClick = onJoinSelected
                            )
                            ContextPillChip(
                                icon = Icons.Filled.LayersClear,
                                label = "Cut",
                                selected = false,
                                accent = StudioTokens.StatusError,
                                testTag = "viewport_bool_cut_button",
                                onClick = onBooleanCutSelected
                            )
                        }
                        ContextPillChip(
                            icon = Icons.Filled.AlignHorizontalCenter,
                            label = "Align",
                            selected = false,
                            accent = StudioTokens.AccentOrange,
                            testTag = "viewport_align_button",
                            onClick = onAlignSelected
                        )
                        ContextPillChip(
                            icon = Icons.Filled.FolderCopy,
                            label = "Group",
                            selected = false,
                            accent = StudioTokens.TextHigh,
                            testTag = "viewport_group_button",
                            onClick = onGroupSelected
                        )
                    }

                    hasPhysicsOrFluid -> {
                        ContextPillChip(
                            icon = if (isPhysicsPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            label = if (isPhysicsPlaying) "Pause" else "Play Sim",
                            selected = isPhysicsPlaying,
                            accent = StudioTokens.StatusOnline,
                            testTag = "physics_play_pause_button",
                            onClick = onTogglePhysicsPlay
                        )
                        ContextPillChip(
                            icon = Icons.Filled.RestartAlt,
                            label = "Reset",
                            selected = false,
                            accent = StudioTokens.TextHigh,
                            testTag = "physics_reset_button",
                            onClick = onResetPhysics
                        )
                        ContextPillChip(
                            icon = Icons.Filled.LocalFireDepartment,
                            label = if (isPhysicsBaking) "Baking…" else "Bake",
                            selected = isPhysicsBaking,
                            accent = StudioTokens.AccentOrange,
                            testTag = "physics_bake_quick_button",
                            onClick = onBakePhysics
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContextPillChip(
    icon: ImageVector?,
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(28.dp)
            .clip(StudioTokens.CapsuleShape)
            .background(if (selected) accent.copy(alpha = 0.22f) else StudioTokens.CardSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) accent else accent.copy(alpha = 0.9f),
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.Medium),
            color = if (selected) accent else StudioTokens.TextHigh,
            maxLines = 1
        )
    }
}

@Composable
fun PerformanceHudOverlay(
    metrics: PerformanceMetrics,
    simulationState: SimulationState,
    modifier: Modifier = Modifier
) {
    val fpsColor = when {
        metrics.fps >= 50 -> StudioTokens.StatusOnline
        metrics.fps >= 30 -> StudioTokens.StatusWarning
        else -> StudioTokens.StatusError
    }

    FloatingGlassSurface(
        modifier = modifier.testTag("perf_hud_overlay"),
        shape = RoundedCornerShape(10.dp),
        borderColor = StudioTokens.AccentCyan.copy(alpha = 0.4f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("FPS ${metrics.fps}", style = StudioTokens.TabularMonoMicro, color = fpsColor)
                Text("Draw ${metrics.drawCalls}", style = StudioTokens.TabularMonoMicro, color = StudioTokens.TextHigh)
                Text("Mods ${metrics.activeMods}", style = StudioTokens.TabularMonoMicro, color = StudioTokens.AccentCyan)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Geo ${metrics.geometries} • Tex ${metrics.textures}",
                    style = StudioTokens.TabularMonoMicro,
                    color = StudioTokens.TextMedium
                )
                Text(
                    text = if (simulationState.running) "SIM RUN" else "SIM PAUSE",
                    style = StudioTokens.TabularMonoMicro,
                    color = if (simulationState.running) StudioTokens.StatusOnline else StudioTokens.TextLow
                )
            }
        }
    }
}
