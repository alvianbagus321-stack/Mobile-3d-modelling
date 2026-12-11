package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CameraPreset
import com.example.data.CameraProjection
import com.example.data.EditState
import com.example.mods.PerformanceMetrics
import com.example.mods.SimulationState
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun RightCameraControls(
    cameraProjection: CameraProjection,
    isLandscape: Boolean = false,
    onToggleProjection: () -> Unit,
    onSelectPreset: (CameraPreset) -> Unit,
    onFrameSelected: () -> Unit,
    onResetCamera: () -> Unit,
    onToggleOrientation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showViewMenu by remember { mutableStateOf(false) }
    val isOrtho = cameraProjection == CameraProjection.ORTHOGRAPHIC

    Surface(
        modifier = modifier,
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderHairline),
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Persp / Ortho Toggle
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isOrtho) StudioCyanContainer else PanelDark.copy(alpha = 0.35f))
                    .clickable(onClick = onToggleProjection)
                    .testTag("camera_projection_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isOrtho) {
                        stringResource(R.string.projection_ortho)
                    } else {
                        stringResource(R.string.projection_persp)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isOrtho) StudioCyan else TextPrimary
                )
            }

            // Camera Preset Menu (Front, Back, Left, Right, Top, Bottom, Iso)
            Box {
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { showViewMenu = true }
                        .testTag("camera_presets_menu_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = "Camera View Presets",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = showViewMenu,
                    onDismissRequest = { showViewMenu = false },
                    containerColor = PanelDark
                ) {
                    CameraPreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            },
                            onClick = {
                                showViewMenu = false
                                onSelectPreset(preset)
                            },
                            modifier = Modifier.testTag("camera_preset_${preset.wireName}")
                        )
                    }
                }
            }

            // Frame Selected
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onFrameSelected)
                    .testTag("camera_frame_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CenterFocusStrong,
                    contentDescription = stringResource(R.string.action_frame_selected),
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Reset Camera View
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onResetCamera)
                    .testTag("camera_reset_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = stringResource(R.string.action_reset_camera),
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Toggle Portrait <-> Landscape Orientation
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 36.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isLandscape) BlenderOrangeContainer else PanelDark.copy(alpha = 0.35f))
                    .clickable(onClick = onToggleOrientation)
                    .testTag("screen_rotate_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.ScreenRotation,
                    contentDescription = stringResource(R.string.action_rotate_screen),
                    tint = if (isLandscape) BlenderOrange else TextPrimary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

@Composable
fun ViewportStatsBadge(
    cameraLabel: String,
    objectCount: Int,
    triangleCount: Int,
    activeObjectName: String?,
    editState: EditState,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = PanelDarkTranslucent.copy(alpha = 0.82f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (editState.isEditMode) StudioCyan.copy(alpha = 0.65f) else BorderHairline.copy(alpha = 0.7f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (editState.isEditMode) {
                Text(
                    text = "EDIT",
                    style = MonoMicroStyle,
                    color = StudioCyan
                )
                Text(
                    text = "V:${editState.vertexCount} E:${editState.edgeCount} F:${editState.faceCount}",
                    style = MonoMicroStyle,
                    color = TextPrimary
                )
                Text(
                    text = "• Sel: ${editState.selectedIndices.size} ${editState.selectionMode.label}",
                    style = MonoMicroStyle,
                    color = BlenderOrange
                )
            } else {
                Text(
                    text = cameraLabel,
                    style = MonoMicroStyle,
                    color = BlenderOrange
                )
                Text(
                    text = "•",
                    style = MonoMicroStyle,
                    color = TextSecondary
                )
                Text(
                    text = "Obj: $objectCount",
                    style = MonoMicroStyle,
                    color = TextPrimary
                )
                Text(
                    text = "Tris: $triangleCount",
                    style = MonoMicroStyle,
                    color = TextSecondary
                )
                if (activeObjectName != null) {
                    Text(
                        text = "| $activeObjectName",
                        style = MonoMicroStyle,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun SimulationAndPerfBar(
    simulationState: SimulationState,
    showPerfHud: Boolean,
    fps: Int,
    onToggleSimulation: () -> Unit,
    onResetSimulation: () -> Unit,
    onTogglePerfHud: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fpsColor = when {
        fps >= 50 -> Color(0xFF22C55E)
        fps >= 30 -> BlenderOrange
        else -> Color(0xFFEF4444)
    }

    Surface(
        modifier = modifier,
        color = PanelDarkTranslucent.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderHairline.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Play / Pause Global Simulation Clock
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (simulationState.running) StudioCyanContainer else PanelDark)
                    .clickable(onClick = onToggleSimulation)
                    .testTag("sim_play_pause_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (simulationState.running) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (simulationState.running) {
                        stringResource(R.string.sim_pause)
                    } else {
                        stringResource(R.string.sim_play)
                    },
                    tint = if (simulationState.running) StudioCyan else TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Reset Simulation
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onResetSimulation)
                    .testTag("sim_reset_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = stringResource(R.string.sim_reset),
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Toggle Performance HUD (with live FPS indicator)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (showPerfHud) BlenderOrangeContainer else Color.Transparent)
                    .clickable(onClick = onTogglePerfHud)
                    .padding(horizontal = 6.dp, vertical = 5.dp)
                    .testTag("perf_hud_toggle_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Speed,
                    contentDescription = stringResource(R.string.perf_hud_toggle),
                    tint = if (showPerfHud) BlenderOrange else fpsColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${fps} FPS",
                    style = MonoMicroStyle,
                    color = if (showPerfHud) BlenderOrange else fpsColor
                )
            }
        }
    }
}

@Composable
fun PerformanceHudOverlay(
    metrics: PerformanceMetrics,
    simulationState: SimulationState,
    modifier: Modifier = Modifier
) {
    val fpsColor = when {
        metrics.fps >= 50 -> Color(0xFF22C55E)
        metrics.fps >= 30 -> BlenderOrange
        else -> Color(0xFFEF4444)
    }

    Surface(
        modifier = modifier.testTag("perf_hud_overlay"),
        color = PanelDarkTranslucent.copy(alpha = 0.88f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FPS ${metrics.fps}",
                    style = MonoMicroStyle,
                    color = fpsColor
                )
                Text(
                    text = "Draw: ${metrics.drawCalls}",
                    style = MonoMicroStyle,
                    color = TextPrimary
                )
                Text(
                    text = "Mods: ${metrics.activeMods}",
                    style = MonoMicroStyle,
                    color = StudioCyan
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "V:${metrics.vertices} E:${metrics.edges} F:${metrics.faces}",
                    style = MonoMicroStyle,
                    color = TextSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "GPU Geo:${metrics.geometries} Tex:${metrics.textures}",
                    style = MonoMicroStyle,
                    color = TextMuted
                )
                Text(
                    text = if (simulationState.running) "Sim: RUN" else "Sim: PAUSE",
                    style = MonoMicroStyle,
                    color = if (simulationState.running) Color(0xFF22C55E) else BlenderOrange
                )
            }
        }
    }
}
