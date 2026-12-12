package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ParticleEmitterConfig
import com.example.data.SceneObject
import com.example.data.Vec3
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelDark
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHover
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.MonoMicroStyle
import java.util.Locale
import kotlin.math.roundToInt

private val PARTICLE_COLOR_SWATCHES = listOf(
    "#ffffff", "#fff7cc", "#ffbe0b", "#ff8c2a", "#fb5607", "#ef2d08",
    "#67e8f9", "#38bdf8", "#3b82f6", "#818cf8", "#a855f7", "#e879f9",
    "#a3e635", "#22c55e", "#cbd5e1", "#64748b", "#2a303a"
)

@Composable
fun ParticleInspectorPanel(
    activeObject: SceneObject?,
    parentName: String?,
    onAddPresetEmitter: (String) -> Unit,
    onOpenCustomBuilder: () -> Unit = { onAddPresetEmitter("custom") },
    onApplyPreset: (String, String) -> Unit,
    onUpdateConfig: (String, ParticleEmitterConfig) -> Unit,
    onTriggerBurst: (String) -> Unit,
    onResetEmitter: (String) -> Unit,
    onRequestAttachToObject: (SceneObject) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    if (activeObject == null || !activeObject.primitiveType.isParticleEmitter || activeObject.particle == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceElevated,
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Particle Emitters",
                            tint = BlenderOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "First-Class Particle Emitters",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Build your own custom GPU particle emitter or spawn a quick preset below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = onOpenCustomBuilder,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("particle_empty_custom_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Custom Particle", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ParticleEmitterConfig.PRESETS.forEach { (presetKey, label) ->
                            OutlinedButton(
                                onClick = { onAddPresetEmitter(presetKey) },
                                modifier = Modifier.testTag("particle_empty_spawn_$presetKey"),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, BorderHairline)
                            ) {
                                Text(label, fontSize = 12.sp, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val cfg = activeObject.particle
    val emitterId = activeObject.id
    var activeColorStopIdx by remember(emitterId) { mutableIntStateOf(0) }
    val safeColors = remember(cfg.colorOverLife) {
        when {
            cfg.colorOverLife.size >= 3 -> cfg.colorOverLife.take(3)
            cfg.colorOverLife.size == 2 -> listOf(cfg.colorOverLife[0], cfg.colorOverLife[1], cfg.colorOverLife[1])
            cfg.colorOverLife.size == 1 -> listOf(cfg.colorOverLife[0], cfg.colorOverLife[0], cfg.colorOverLife[0])
            else -> listOf("#ffffff", "#ffbb33", "#ff3300")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + Attach to Object
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = SurfaceElevated,
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeObject.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (parentName != null) "Attached to: $parentName" else "World Root (unattached)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (parentName != null) StudioCyan else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenCustomBuilder,
                        modifier = Modifier.testTag("particle_new_custom_button"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BlenderOrange.copy(alpha = 0.65f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "New Custom Particle",
                            tint = BlenderOrange,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("New", fontSize = 11.sp, color = BlenderOrange)
                    }
                    OutlinedButton(
                        onClick = { onRequestAttachToObject(activeObject) },
                        modifier = Modifier.testTag("particle_attach_object_button"),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = "Attach to Object",
                            tint = StudioCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Attach", fontSize = 11.sp, color = StudioCyan)
                    }
                }
            }
        }

        // Playback & Burst Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { onUpdateConfig(emitterId, cfg.copy(playing = !cfg.playing)) },
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .testTag("particle_play_pause_button"),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (cfg.playing) SuccessGreen.copy(alpha = 0.22f) else BlenderOrange,
                    contentColor = if (cfg.playing) SuccessGreen else Color.Black
                )
            ) {
                Icon(
                    imageVector = if (cfg.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (cfg.playing) "Pause Emitter" else "Play Emitter",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (cfg.playing) "Playing" else "Paused", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = { onTriggerBurst(emitterId) },
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .testTag("particle_trigger_burst_button"),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlenderOrange,
                    contentColor = Color.Black
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Trigger Burst",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text("Burst", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { onResetEmitter(emitterId) },
                modifier = Modifier
                    .height(42.dp)
                    .testTag("particle_reset_button"),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Reset Emitter",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Preset Switcher
        ParticleSectionCard("Preset") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleEmitterConfig.PRESETS.forEach { (presetKey, label) ->
                    val selected = cfg.preset.equals(presetKey, ignoreCase = true)
                    ParticleSelectChip(
                        label = label,
                        selected = selected,
                        testTag = "particle_preset_$presetKey",
                        onClick = { onApplyPreset(emitterId, presetKey) }
                    )
                }
            }
        }

        // Emission Controls
        ParticleSectionCard("Emission") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ParticleSelectChip(
                    label = "Continuous",
                    selected = cfg.mode == "continuous",
                    testTag = "particle_mode_continuous",
                    onClick = { onUpdateConfig(emitterId, cfg.copy(mode = "continuous")) }
                )
                ParticleSelectChip(
                    label = "Burst",
                    selected = cfg.mode == "burst",
                    testTag = "particle_mode_burst",
                    onClick = { onUpdateConfig(emitterId, cfg.copy(mode = "burst")) }
                )
            }

            if (cfg.mode == "continuous") {
                ParticleSliderRow(
                    label = "Rate (particles/s)",
                    value = cfg.rate,
                    valueRange = 0f..500f,
                    formatted = "${cfg.rate.roundToInt()}/s",
                    testTag = "particle_rate_slider",
                    onValueChange = { onUpdateConfig(emitterId, cfg.copy(rate = it)) }
                )
            } else {
                ParticleSliderRow(
                    label = "Burst Count",
                    value = cfg.burstCount.toFloat(),
                    valueRange = 5f..cfg.maxParticles.toFloat().coerceAtLeast(10f),
                    formatted = "${cfg.burstCount}",
                    testTag = "particle_burst_count_slider",
                    onValueChange = { onUpdateConfig(emitterId, cfg.copy(burstCount = it.roundToInt())) }
                )
                ParticleToggleRow(
                    label = "Loop Burst (${String.format(Locale.US, "%.1f", cfg.loopInterval)}s)",
                    checked = cfg.loop,
                    testTag = "particle_loop_switch",
                    onCheckedChange = { onUpdateConfig(emitterId, cfg.copy(loop = it)) }
                )
            }

            ParticleSliderRow(
                label = "Max Particles",
                value = cfg.maxParticles.toFloat(),
                valueRange = 20f..2000f,
                formatted = "${cfg.maxParticles}",
                testTag = "particle_max_particles_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(maxParticles = it.roundToInt())) }
            )

            if (cfg.maxParticles > 1000) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DangerRed.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Performance Warning",
                            tint = DangerRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "High particle count (${cfg.maxParticles}) may reduce mobile FPS. Recommended <= 1000.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Emitter Shape
        ParticleSectionCard("Emitter Shape") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleEmitterConfig.SHAPES.forEach { shapeName ->
                    ParticleSelectChip(
                        label = shapeName.replace("_", " ").replaceFirstChar { it.uppercase() },
                        selected = cfg.shape == shapeName,
                        testTag = "particle_shape_$shapeName",
                        onClick = { onUpdateConfig(emitterId, cfg.copy(shape = shapeName)) }
                    )
                }
            }
            if (cfg.shape == "mesh_surface" && parentName == null) {
                Text(
                    text = "Tip: Tap 'Attach' above to emit particles directly from a parent mesh surface.",
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioCyan
                )
            }
            if (cfg.shape == "sphere" || cfg.shape == "cone" || cfg.shape == "ring") {
                ParticleSliderRow(
                    label = "Shape Radius",
                    value = cfg.shapeRadius,
                    valueRange = 0.05f..6.0f,
                    formatted = String.format(Locale.US, "%.2f", cfg.shapeRadius),
                    testTag = "particle_shape_radius_slider",
                    onValueChange = { onUpdateConfig(emitterId, cfg.copy(shapeRadius = it)) }
                )
            }
        }

        // Physics & Motion
        ParticleSectionCard("Physics & Motion") {
            Text("Direction", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("Up", Vec3(0f, 1f, 0f), 28f),
                    Triple("Down", Vec3(0f, -1f, 0f), 28f),
                    Triple("Forward", Vec3(0f, 0f, 1f), 28f),
                    Triple("Radial", Vec3(0f, 1f, 0f), 180f)
                ).forEach { (label, dir, spr) ->
                    val isSelected = if (label == "Radial") cfg.spreadAngle >= 170f
                    else cfg.spreadAngle < 170f && cfg.direction == dir
                    ParticleSelectChip(
                        label = label,
                        selected = isSelected,
                        testTag = "particle_dir_${label.lowercase()}",
                        onClick = { onUpdateConfig(emitterId, cfg.copy(direction = dir, spreadAngle = spr)) }
                    )
                }
            }
            ParticleSliderRow(
                label = "Speed Min",
                value = cfg.speedMin,
                valueRange = 0f..15f,
                formatted = String.format(Locale.US, "%.1f m/s", cfg.speedMin),
                testTag = "particle_speed_min_slider",
                onValueChange = { next ->
                    onUpdateConfig(emitterId, cfg.copy(speedMin = next, speedMax = cfg.speedMax.coerceAtLeast(next)))
                }
            )
            ParticleSliderRow(
                label = "Speed Max",
                value = cfg.speedMax,
                valueRange = 0.1f..20f,
                formatted = String.format(Locale.US, "%.1f m/s", cfg.speedMax),
                testTag = "particle_speed_slider",
                onValueChange = { next ->
                    onUpdateConfig(emitterId, cfg.copy(speedMin = cfg.speedMin.coerceAtMost(next), speedMax = next))
                }
            )
            ParticleSliderRow(
                label = "Lifetime Min",
                value = cfg.lifetimeMin,
                valueRange = 0.1f..8f,
                formatted = String.format(Locale.US, "%.1f s", cfg.lifetimeMin),
                testTag = "particle_lifetime_min_slider",
                onValueChange = { next ->
                    onUpdateConfig(emitterId, cfg.copy(lifetimeMin = next, lifetimeMax = cfg.lifetimeMax.coerceAtLeast(next)))
                }
            )
            ParticleSliderRow(
                label = "Lifetime Max",
                value = cfg.lifetimeMax,
                valueRange = 0.2f..10f,
                formatted = String.format(Locale.US, "%.1f s", cfg.lifetimeMax),
                testTag = "particle_lifetime_max_slider",
                onValueChange = { next ->
                    onUpdateConfig(emitterId, cfg.copy(lifetimeMin = cfg.lifetimeMin.coerceAtMost(next), lifetimeMax = next))
                }
            )
            ParticleSliderRow(
                label = "Spread Angle",
                value = cfg.spreadAngle,
                valueRange = 0f..180f,
                formatted = "${cfg.spreadAngle.roundToInt()}°",
                testTag = "particle_spread_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(spreadAngle = it)) }
            )
            ParticleSliderRow(
                label = "Gravity Y",
                value = cfg.gravity.y,
                valueRange = -15f..10f,
                formatted = String.format(Locale.US, "%.1f", cfg.gravity.y),
                testTag = "particle_gravity_y_slider",
                onValueChange = {
                    onUpdateConfig(emitterId, cfg.copy(gravity = Vec3(cfg.gravity.x, it, cfg.gravity.z)))
                }
            )
            ParticleSliderRow(
                label = "Turbulence",
                value = cfg.turbulenceStrength,
                valueRange = 0f..6f,
                formatted = String.format(Locale.US, "%.2f", cfg.turbulenceStrength),
                testTag = "particle_turbulence_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(turbulenceStrength = it)) }
            )
            ParticleSliderRow(
                label = "Drag",
                value = cfg.drag,
                valueRange = 0f..5f,
                formatted = String.format(Locale.US, "%.2f", cfg.drag),
                testTag = "particle_drag_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(drag = it)) }
            )
            ParticleToggleRow(
                label = "World Space Trails",
                checked = cfg.worldSpace,
                testTag = "particle_world_space_switch",
                onCheckedChange = { onUpdateConfig(emitterId, cfg.copy(worldSpace = it)) }
            )
            ParticleToggleRow(
                label = "Floor Collision (Y=${String.format(Locale.US, "%.1f", cfg.floorY)})",
                checked = cfg.floorCollisionEnabled,
                testTag = "particle_floor_collision_switch",
                onCheckedChange = { onUpdateConfig(emitterId, cfg.copy(floorCollisionEnabled = it)) }
            )
            if (cfg.floorCollisionEnabled) {
                ParticleSliderRow(
                    label = "Bounciness",
                    value = cfg.floorBounciness,
                    valueRange = 0f..1f,
                    formatted = String.format(Locale.US, "%.2f", cfg.floorBounciness),
                    testTag = "particle_bounciness_slider",
                    onValueChange = { onUpdateConfig(emitterId, cfg.copy(floorBounciness = it)) }
                )
            }
        }

        // Visual Over Life (Color Stops, Size, Sprite, Blending)
        ParticleSectionCard("Visual Over Life") {
            Text("Color Gradient (Start -> Mid -> End)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val stopLabels = listOf("Start", "Mid", "End")
                safeColors.forEachIndexed { idx, hex ->
                    val isSelected = activeColorStopIdx == idx
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSelected) SurfaceHover else PanelDark,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) BlenderOrange else BorderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { activeColorStopIdx = idx }
                            .testTag("particle_color_stop_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(parseParticleHexColor(hex))
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                            )
                            Text(stopLabels[idx], fontSize = 11.sp, color = TextPrimary)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PARTICLE_COLOR_SWATCHES.forEach { hex ->
                    val isCurrent = safeColors.getOrNull(activeColorStopIdx).equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(parseParticleHexColor(hex))
                            .border(
                                width = if (isCurrent) 2.5.dp else 1.dp,
                                color = if (isCurrent) BlenderOrange else Color.White.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                            .clickable {
                                val nextColors = safeColors.toMutableList()
                                nextColors[activeColorStopIdx.coerceIn(0, 2)] = hex
                                onUpdateConfig(emitterId, cfg.copy(colorOverLife = nextColors))
                            }
                            .testTag("particle_swatch_${hex.removePrefix("#")}")
                    )
                }
            }

            ParticleSliderRow(
                label = "Size Start",
                value = cfg.sizeStart,
                valueRange = 0.05f..3.0f,
                formatted = String.format(Locale.US, "%.2f", cfg.sizeStart),
                testTag = "particle_size_start_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(sizeStart = it)) }
            )
            ParticleSliderRow(
                label = "Size Mid",
                value = cfg.sizeMid,
                valueRange = 0.05f..3.0f,
                formatted = String.format(Locale.US, "%.2f", cfg.sizeMid),
                testTag = "particle_size_mid_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(sizeMid = it)) }
            )
            ParticleSliderRow(
                label = "Size End",
                value = cfg.sizeEnd,
                valueRange = 0.02f..3.0f,
                formatted = String.format(Locale.US, "%.2f", cfg.sizeEnd),
                testTag = "particle_size_end_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(sizeEnd = it)) }
            )
            ParticleSliderRow(
                label = "Peak Opacity",
                value = cfg.opacityMid,
                valueRange = 0.1f..1.0f,
                formatted = "${(cfg.opacityMid * 100).roundToInt()}%",
                testTag = "particle_opacity_mid_slider",
                onValueChange = { onUpdateConfig(emitterId, cfg.copy(opacityMid = it)) }
            )

            Text("Sprite Texture", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleEmitterConfig.SPRITES.forEach { spriteName ->
                    ParticleSelectChip(
                        label = spriteName.replace("_", " "),
                        selected = cfg.sprite == spriteName,
                        testTag = "particle_sprite_$spriteName",
                        onClick = { onUpdateConfig(emitterId, cfg.copy(sprite = spriteName)) }
                    )
                }
            }

            Text("Blending Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ParticleSelectChip(
                    label = "Additive (Glow)",
                    selected = cfg.blending == "additive",
                    testTag = "particle_blend_additive",
                    onClick = { onUpdateConfig(emitterId, cfg.copy(blending = "additive")) }
                )
                ParticleSelectChip(
                    label = "Normal (Opaque/Smoke)",
                    selected = cfg.blending == "normal",
                    testTag = "particle_blend_normal",
                    onClick = { onUpdateConfig(emitterId, cfg.copy(blending = "normal")) }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ParticleSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = SurfaceElevated,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = BlenderOrange,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

@Composable
private fun ParticleSelectChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) BlenderOrange.copy(alpha = 0.22f) else PanelDark,
        border = BorderStroke(1.dp, if (selected) BlenderOrange else BorderHairline),
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) BlenderOrange else TextSecondary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ParticleSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formatted: String,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(formatted, style = MonoMicroStyle, color = TextPrimary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = BlenderOrange,
                activeTrackColor = BlenderOrange,
                inactiveTrackColor = PanelDark
            )
        )
    }
}

@Composable
private fun ParticleToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = BlenderOrange,
                uncheckedTrackColor = PanelDark
            )
        )
    }
}

private fun parseParticleHexColor(hex: String): Color = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(Color.White)
