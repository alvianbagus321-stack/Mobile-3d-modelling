package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SceneSnapshot
import com.example.data.VfxLayerSummary
import com.example.service.VideoExportProgress
import com.example.service.VideoResolution
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelDark
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

private data class StudioPresetChip(
    val id: String,
    val label: String
)

private val MOTION_PRESETS = listOf(
    StudioPresetChip("turntable", "Turntable"),
    StudioPresetChip("orbit_around", "Orbit"),
    StudioPresetChip("bob_float", "Bob Float"),
    StudioPresetChip("shake_vibrate", "Shake"),
    StudioPresetChip("recoil_punch", "Recoil"),
    StudioPresetChip("camera_dolly_zoom", "Dolly Zoom")
)

private val VFX_PRESETS = listOf(
    StudioPresetChip("explosion", "Explosion"),
    StudioPresetChip("energy_aura", "Energy Aura"),
    StudioPresetChip("sword_slash", "Sword Slash"),
    StudioPresetChip("laser_beam", "Laser Beam"),
    StudioPresetChip("shockwave_impact", "Shockwave"),
    StudioPresetChip("fire_torch", "Fire Torch"),
    StudioPresetChip("magic_portal", "Magic Portal")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VfxAndAnimationPanel(
    scene: SceneSnapshot,
    videoExportProgress: VideoExportProgress,
    isFileBusy: Boolean,
    onExportAnimatedGlb: () -> Unit,
    onExportMp4: (VideoResolution) -> Unit,
    onApplyMotionPreset: (String) -> Unit,
    onSpawnVfxPreset: (String) -> Unit,
    onUpdateVfxLayerTrigger: (String, Int) -> Unit,
    onRemoveVfxLayer: (String) -> Unit,
    onSeekFrame: (Int) -> Unit,
    onUpdatePostProcessing: (
        bloomEnabled: Boolean?,
        bloomStrength: Float?,
        bloomThreshold: Float?,
        vignette: Float?,
        chromaticAberration: Float?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedResolution by rememberSaveable { mutableStateOf(VideoResolution.HD_720P) }
    val pp = scene.vfx.postProcess
    val activeObjectName = scene.activeObject?.name

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Export Video (.mp4) & Animated GLB Card
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = BlenderOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Export Animation & Video",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "MP4 Size:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    VideoResolution.entries.forEach { resOpt ->
                        val selected = selectedResolution == resOpt
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (selected) StudioCyanContainer else PanelDark)
                                .clickable { selectedResolution = resOpt }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                .testTag("vfx_mp4_res_${resOpt.wireName}")
                        ) {
                            Text(
                                text = resOpt.wireName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) StudioCyan else TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "F${scene.animation.startFrame}..${scene.animation.endFrame} @ ${scene.animation.fps}fps",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = TextMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportAnimatedGlb,
                        enabled = !isFileBusy && !videoExportProgress.active,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vfx_export_glb_button"),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ViewInAr,
                            contentDescription = null,
                            tint = StudioCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.action_export_animated_glb),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = { onExportMp4(selectedResolution) },
                        enabled = !isFileBusy && !videoExportProgress.active,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vfx_export_mp4_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Movie,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = "Render .mp4",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                if (videoExportProgress.active) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vfx_export_progress_bar"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val fraction = (videoExportProgress.currentFrame.toFloat() /
                            videoExportProgress.totalFrames.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = BlenderOrange,
                            trackColor = PanelDark
                        )
                        Text(
                            text = videoExportProgress.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = StudioCyan
                        )
                    }
                }
            }
        }

        // 2. Post-Processing Pipeline Card
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Post-Processing Pipeline",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "Half-res Bloom, Vignette & Chromatic Aberration",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    Switch(
                        checked = pp.bloomEnabled,
                        onCheckedChange = { enabled ->
                            onUpdatePostProcessing(enabled, null, null, null, null)
                        },
                        modifier = Modifier.testTag("pp_bloom_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.Black,
                            checkedTrackColor = BlenderOrange
                        )
                    )
                }

                if (pp.bloomEnabled) {
                    PostProcessSliderRow(
                        label = "Bloom Strength",
                        value = pp.bloomStrength,
                        range = 0.0f..2.5f,
                        onValueChange = { onUpdatePostProcessing(true, it, null, null, null) }
                    )
                    PostProcessSliderRow(
                        label = "Bloom Threshold",
                        value = pp.bloomThreshold,
                        range = 0.1f..1.0f,
                        onValueChange = { onUpdatePostProcessing(true, null, it, null, null) }
                    )
                }

                PostProcessSliderRow(
                    label = "Vignette",
                    value = pp.vignette,
                    range = 0.0f..1.0f,
                    onValueChange = { onUpdatePostProcessing(null, null, null, it, null) }
                )

                PostProcessSliderRow(
                    label = "Chromatic Aberration",
                    value = pp.chromaticAberration,
                    range = 0.0f..1.0f,
                    onValueChange = { onUpdatePostProcessing(null, null, null, null, it) }
                )
            }
        }

        // 3. Quick Motion Presets
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Animation,
                        contentDescription = null,
                        tint = StudioCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Quick Motion Presets",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }
                Text(
                    text = if (activeObjectName != null) {
                        "Target: $activeObjectName (frames ${scene.animation.startFrame}..${scene.animation.endFrame})"
                    } else {
                        "Select an object for object presets, or tap Dolly Zoom for camera"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MOTION_PRESETS.forEach { preset ->
                        PresetPillButton(
                            label = preset.label,
                            accent = StudioCyan,
                            testTag = "motion_preset_${preset.id}",
                            onClick = { onApplyMotionPreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 4. Spawn Layered VFX Presets
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = BlenderOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "VFX Studio Presets (at F${scene.animation.currentFrame})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    VFX_PRESETS.forEach { preset ->
                        PresetPillButton(
                            label = preset.label,
                            accent = BlenderOrange,
                            testTag = "vfx_preset_${preset.id}",
                            onClick = { onSpawnVfxPreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 5. Active VFX Layers List
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Active VFX Layers (${scene.vfx.layers.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )

                if (scene.vfx.layers.isEmpty()) {
                    Text(
                        text = "No VFX emitters, beams, or bursts yet. Tap any VFX Preset above to spawn at current frame.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    scene.vfx.layers.forEach { layer ->
                        VfxLayerRow(
                            layer = layer,
                            onSeekFrame = { onSeekFrame(layer.triggerFrame) },
                            onAdjustTrigger = { delta ->
                                onUpdateVfxLayerTrigger(layer.id, (layer.triggerFrame + delta).coerceAtLeast(0))
                            },
                            onRemove = { onRemoveVfxLayer(layer.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VfxLayerRow(
    layer: VfxLayerSummary,
    onSeekFrame: () -> Unit,
    onAdjustTrigger: (Int) -> Unit,
    onRemove: () -> Unit
) {
    val swatchColor = runCatching {
        Color(android.graphics.Color.parseColor(layer.color))
    }.getOrDefault(BlenderOrange)

    Surface(
        color = PanelDark,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(swatchColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onSeekFrame)
            ) {
                Text(
                    text = layer.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${layer.kind} • ${layer.detail} • dur ${layer.durationFrames}f",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                MiniStepChip("-5") { onAdjustTrigger(-5) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(BlenderOrangeContainer)
                        .clickable(onClick = onSeekFrame)
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "F${layer.triggerFrame}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = BlenderOrange
                    )
                }
                MiniStepChip("+5") { onAdjustTrigger(5) }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(28.dp)
                    .testTag("vfx_remove_${layer.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Remove VFX layer",
                    tint = DangerRed,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniStepChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = TextSecondary
        )
    }
}

@Composable
private fun PresetPillButton(
    label: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = PanelDark,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun PostProcessSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Text(
                text = String.format(Locale.US, "%.2f", value),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = TextPrimary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BlenderOrange,
                activeTrackColor = BlenderOrange,
                inactiveTrackColor = PanelDark
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
