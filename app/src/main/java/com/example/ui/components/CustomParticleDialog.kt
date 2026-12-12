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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ParticleEmitterConfig
import com.example.data.Vec3
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioTokens
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHover
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private val CUSTOM_PARTICLE_SWATCHES = listOf(
    "#ffffff", "#fff7cc", "#ffbe0b", "#ff8c2a", "#fb5607", "#ef2d08",
    "#67e8f9", "#38bdf8", "#3b82f6", "#818cf8", "#a855f7", "#e879f9",
    "#a3e635", "#22c55e", "#cbd5e1", "#64748b"
)

private fun templateConfigFor(templateKey: String): ParticleEmitterConfig = when (templateKey) {
    "fire" -> ParticleEmitterConfig(
        preset = "custom", sprite = "soft_glow", maxParticles = 320, mode = "continuous",
        rate = 75f, shape = "cone", shapeRadius = 0.35f, lifetimeMin = 0.6f, lifetimeMax = 1.2f,
        speedMin = 1.4f, speedMax = 2.8f, direction = Vec3(0f, 1f, 0f), spreadAngle = 22f,
        gravity = Vec3(0f, 1.2f, 0f), drag = 0.35f, turbulenceStrength = 0.9f,
        sizeStart = 0.38f, sizeMid = 0.72f, sizeEnd = 0.08f,
        colorOverLife = listOf("#fff7cc", "#ff8c2a", "#ef2d08"), blending = "additive"
    )
    "smoke" -> ParticleEmitterConfig(
        preset = "custom", sprite = "smoke_puff", maxParticles = 240, mode = "continuous",
        rate = 32f, shape = "cone", shapeRadius = 0.45f, lifetimeMin = 1.8f, lifetimeMax = 3.2f,
        speedMin = 0.6f, speedMax = 1.4f, direction = Vec3(0f, 1f, 0f), spreadAngle = 28f,
        gravity = Vec3(0f, 0.4f, 0f), drag = 0.6f, turbulenceStrength = 0.75f,
        sizeStart = 0.45f, sizeMid = 1.25f, sizeEnd = 2.0f,
        colorOverLife = listOf("#cbd5e1", "#94a3b8", "#475569"),
        opacityStart = 0.08f, opacityMid = 0.55f, opacityEnd = 0.0f, blending = "normal"
    )
    "sparks" -> ParticleEmitterConfig(
        preset = "custom", sprite = "spark", maxParticles = 360, mode = "continuous",
        rate = 110f, shape = "point", shapeRadius = 0.12f, lifetimeMin = 0.5f, lifetimeMax = 1.1f,
        speedMin = 3.2f, speedMax = 6.5f, direction = Vec3(0f, 1f, 0f), spreadAngle = 68f,
        gravity = Vec3(0f, -9.8f, 0f), drag = 0.15f, turbulenceStrength = 0.4f,
        floorCollisionEnabled = true, floorY = 0f, floorBounciness = 0.65f,
        sizeStart = 0.24f, sizeMid = 0.2f, sizeEnd = 0.05f,
        colorOverLife = listOf("#ffffff", "#ffbe0b", "#fb5607"), blending = "additive"
    )
    "magic_aura" -> ParticleEmitterConfig(
        preset = "custom", sprite = "star", maxParticles = 280, mode = "continuous",
        rate = 55f, shape = "ring", shapeRadius = 0.9f, lifetimeMin = 1.0f, lifetimeMax = 2.2f,
        speedMin = 0.4f, speedMax = 1.2f, direction = Vec3(0f, 1f, 0f), spreadAngle = 40f,
        gravity = Vec3(0f, 0.2f, 0f), drag = 0.3f, turbulenceStrength = 1.4f,
        sizeStart = 0.18f, sizeMid = 0.46f, sizeEnd = 0.06f,
        colorOverLife = listOf("#67e8f9", "#a855f7", "#e879f9"), blending = "additive"
    )
    "explosion_burst" -> ParticleEmitterConfig(
        preset = "custom", sprite = "soft_glow", maxParticles = 450, mode = "burst",
        burstCount = 160, loop = true, loopInterval = 2.2f, shape = "sphere", shapeRadius = 0.2f,
        lifetimeMin = 0.6f, lifetimeMax = 1.4f, speedMin = 3.5f, speedMax = 8.0f,
        direction = Vec3(0f, 1f, 0f), spreadAngle = 180f, gravity = Vec3(0f, -4.5f, 0f),
        drag = 0.9f, turbulenceStrength = 1.1f, floorCollisionEnabled = true, floorBounciness = 0.4f,
        sizeStart = 0.4f, sizeMid = 0.85f, sizeEnd = 0.15f,
        colorOverLife = listOf("#ffffff", "#ffbe0b", "#ef2d08"), blending = "additive"
    )
    else -> ParticleEmitterConfig(
        preset = "custom",
        sprite = "soft_glow",
        maxParticles = 300,
        mode = "continuous",
        rate = 60f,
        burstCount = 90,
        shape = "sphere",
        shapeRadius = 0.45f,
        lifetimeMin = 0.8f,
        lifetimeMax = 1.8f,
        speedMin = 1.0f,
        speedMax = 2.8f,
        direction = Vec3(0f, 1f, 0f),
        spreadAngle = 45f,
        gravity = Vec3(0f, -1.5f, 0f),
        drag = 0.25f,
        turbulenceStrength = 0.6f,
        sizeStart = 0.28f,
        sizeMid = 0.55f,
        sizeEnd = 0.08f,
        colorOverLife = listOf("#67e8f9", "#38bdf8", "#a855f7"),
        opacityStart = 0.15f,
        opacityMid = 0.95f,
        opacityEnd = 0.0f,
        blending = "additive"
    )
}

@Composable
fun CustomParticleDialog(
    onCreate: (String, ParticleEmitterConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var emitterName by remember { mutableStateOf("My Custom Particle") }
    var selectedTemplate by remember { mutableStateOf("blank") }
    var config by remember { mutableStateOf(templateConfigFor("blank")) }
    var activeColorStopIdx by remember { mutableIntStateOf(0) }

    val safeColors = remember(config.colorOverLife) {
        when {
            config.colorOverLife.size >= 3 -> config.colorOverLife.take(3)
            config.colorOverLife.size == 2 -> listOf(config.colorOverLife[0], config.colorOverLife[1], config.colorOverLife[1])
            config.colorOverLife.size == 1 -> listOf(config.colorOverLife[0], config.colorOverLife[0], config.colorOverLife[0])
            else -> listOf("#67e8f9", "#38bdf8", "#a855f7")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(16.dp)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .heightIn(max = 680.dp),
            color = StudioTokens.GlassSurfaceSolid,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, StudioTokens.AccentOrange.copy(alpha = 0.5f)),
            tonalElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = BlenderOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Custom Particle Builder",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .testTag("custom_particle_close_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, "Close", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = emitterName,
                        onValueChange = { emitterName = it },
                        label = { Text("Emitter Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BlenderOrange,
                            unfocusedBorderColor = BorderHairline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            focusedLabelColor = BlenderOrange,
                            unfocusedLabelColor = TextMuted
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_particle_name_input")
                    )

                    // Base Template Quick-Fill
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Base Template", style = MaterialTheme.typography.labelSmall, color = BlenderOrange)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "blank" to "Clean Custom",
                                "fire" to "Fire Base",
                                "smoke" to "Smoke Base",
                                "sparks" to "Sparks Base",
                                "magic_aura" to "Magic Base",
                                "explosion_burst" to "Burst Base"
                            ).forEach { (key, label) ->
                                CustomBuilderChip(
                                    label = label,
                                    selected = selectedTemplate == key,
                                    testTag = "custom_particle_tpl_$key",
                                    onClick = {
                                        selectedTemplate = key
                                        config = templateConfigFor(key)
                                    }
                                )
                            }
                        }
                    }

                    // Mode & Counts
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("EMISSION", style = MaterialTheme.typography.labelSmall, color = BlenderOrange, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CustomBuilderChip(
                                    label = "Continuous",
                                    selected = config.mode == "continuous",
                                    testTag = "custom_particle_mode_continuous",
                                    onClick = { config = config.copy(mode = "continuous") }
                                )
                                CustomBuilderChip(
                                    label = "Burst",
                                    selected = config.mode == "burst",
                                    testTag = "custom_particle_mode_burst",
                                    onClick = { config = config.copy(mode = "burst") }
                                )
                            }
                            if (config.mode == "continuous") {
                                CustomBuilderSlider(
                                    label = "Rate",
                                    value = config.rate,
                                    range = 1f..400f,
                                    formatted = "${config.rate.roundToInt()}/s",
                                    testTag = "custom_particle_rate_slider",
                                    onValueChange = { config = config.copy(rate = it) }
                                )
                            } else {
                                CustomBuilderSlider(
                                    label = "Burst Count",
                                    value = config.burstCount.toFloat(),
                                    range = 5f..config.maxParticles.toFloat().coerceAtLeast(10f),
                                    formatted = "${config.burstCount}",
                                    testTag = "custom_particle_burst_slider",
                                    onValueChange = { config = config.copy(burstCount = it.roundToInt()) }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Loop Burst", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                    Switch(
                                        checked = config.loop,
                                        onCheckedChange = { config = config.copy(loop = it) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = BlenderOrange),
                                        modifier = Modifier.testTag("custom_particle_loop_switch")
                                    )
                                }
                            }
                            CustomBuilderSlider(
                                label = "Max Particles",
                                value = config.maxParticles.toFloat(),
                                range = 20f..1500f,
                                formatted = "${config.maxParticles}",
                                testTag = "custom_particle_max_slider",
                                onValueChange = {
                                    val m = it.roundToInt()
                                    config = config.copy(maxParticles = m, burstCount = config.burstCount.coerceAtMost(m))
                                }
                            )
                        }
                    }

                    // Shape, Sprite, Direction & Physics
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("SHAPE, DIRECTION & PHYSICS", style = MaterialTheme.typography.labelSmall, color = StudioCyan, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ParticleEmitterConfig.SHAPES.forEach { shapeName ->
                                    CustomBuilderChip(
                                        label = shapeName.replace('_', ' '),
                                        selected = config.shape == shapeName,
                                        testTag = "custom_particle_shape_$shapeName",
                                        onClick = { config = config.copy(shape = shapeName) }
                                    )
                                }
                            }
                            CustomBuilderSlider(
                                label = "Shape Radius",
                                value = config.shapeRadius,
                                range = 0.05f..4.0f,
                                formatted = String.format(Locale.US, "%.2f m", config.shapeRadius),
                                testTag = "custom_particle_radius_slider",
                                onValueChange = { config = config.copy(shapeRadius = it) }
                            )

                            Text("Direction", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple("Up", Vec3(0f, 1f, 0f), 35f),
                                    Triple("Down", Vec3(0f, -1f, 0f), 30f),
                                    Triple("Forward", Vec3(0f, 0f, 1f), 30f),
                                    Triple("Radial", Vec3(0f, 1f, 0f), 180f)
                                ).forEach { (label, dir, spr) ->
                                    val selected = if (label == "Radial") config.spreadAngle >= 170f
                                    else config.spreadAngle < 170f && config.direction == dir
                                    CustomBuilderChip(
                                        label = label,
                                        selected = selected,
                                        testTag = "custom_particle_dir_${label.lowercase()}",
                                        onClick = { config = config.copy(direction = dir, spreadAngle = spr) }
                                    )
                                }
                            }

                            CustomBuilderSlider(
                                label = "Spread Angle",
                                value = config.spreadAngle,
                                range = 0f..180f,
                                formatted = "${config.spreadAngle.roundToInt()}°",
                                testTag = "custom_particle_spread_slider",
                                onValueChange = { config = config.copy(spreadAngle = it) }
                            )
                            CustomBuilderSlider(
                                label = "Speed Min",
                                value = config.speedMin,
                                range = 0f..15f,
                                formatted = String.format(Locale.US, "%.1f m/s", config.speedMin),
                                testTag = "custom_particle_speed_min_slider",
                                onValueChange = { v ->
                                    config = config.copy(speedMin = v, speedMax = config.speedMax.coerceAtLeast(v))
                                }
                            )
                            CustomBuilderSlider(
                                label = "Speed Max",
                                value = config.speedMax,
                                range = 0.1f..20f,
                                formatted = String.format(Locale.US, "%.1f m/s", config.speedMax),
                                testTag = "custom_particle_speed_max_slider",
                                onValueChange = { v ->
                                    config = config.copy(speedMax = v, speedMin = config.speedMin.coerceAtMost(v))
                                }
                            )
                            CustomBuilderSlider(
                                label = "Lifetime Min",
                                value = config.lifetimeMin,
                                range = 0.1f..8f,
                                formatted = String.format(Locale.US, "%.1f s", config.lifetimeMin),
                                testTag = "custom_particle_life_min_slider",
                                onValueChange = { v ->
                                    config = config.copy(lifetimeMin = v, lifetimeMax = config.lifetimeMax.coerceAtLeast(v))
                                }
                            )
                            CustomBuilderSlider(
                                label = "Lifetime Max",
                                value = config.lifetimeMax,
                                range = 0.2f..10f,
                                formatted = String.format(Locale.US, "%.1f s", config.lifetimeMax),
                                testTag = "custom_particle_life_max_slider",
                                onValueChange = { v ->
                                    config = config.copy(lifetimeMax = v, lifetimeMin = config.lifetimeMin.coerceAtMost(v))
                                }
                            )
                            CustomBuilderSlider(
                                label = "Gravity Y",
                                value = config.gravity.y,
                                range = -15f..10f,
                                formatted = String.format(Locale.US, "%.1f", config.gravity.y),
                                testTag = "custom_particle_gravity_slider",
                                onValueChange = { config = config.copy(gravity = Vec3(0f, it, 0f)) }
                            )
                            CustomBuilderSlider(
                                label = "Turbulence",
                                value = config.turbulenceStrength,
                                range = 0f..6f,
                                formatted = String.format(Locale.US, "%.2f", config.turbulenceStrength),
                                testTag = "custom_particle_turb_slider",
                                onValueChange = { config = config.copy(turbulenceStrength = it) }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Floor Bounce", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                                Switch(
                                    checked = config.floorCollisionEnabled,
                                    onCheckedChange = { config = config.copy(floorCollisionEnabled = it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = BlenderOrange),
                                    modifier = Modifier.testTag("custom_particle_floor_switch")
                                )
                            }
                        }
                    }

                    // Appearance (Sprite, Blending, Colors, Size, Opacity)
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("APPEARANCE & COLORS", style = MaterialTheme.typography.labelSmall, color = BlenderOrange, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ParticleEmitterConfig.SPRITES.forEach { spriteName ->
                                    CustomBuilderChip(
                                        label = spriteName.replace('_', ' '),
                                        selected = config.sprite == spriteName,
                                        testTag = "custom_particle_sprite_$spriteName",
                                        onClick = { config = config.copy(sprite = spriteName) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CustomBuilderChip(
                                    label = "Additive Glow",
                                    selected = config.blending == "additive",
                                    testTag = "custom_particle_blend_additive",
                                    onClick = { config = config.copy(blending = "additive") }
                                )
                                CustomBuilderChip(
                                    label = "Normal Solid",
                                    selected = config.blending == "normal",
                                    testTag = "custom_particle_blend_normal",
                                    onClick = { config = config.copy(blending = "normal") }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val stopLabels = listOf("Start", "Mid", "End")
                                safeColors.forEachIndexed { idx, hex ->
                                    val isSelected = activeColorStopIdx == idx
                                    val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.White)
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
                                            .testTag("custom_particle_stop_$idx")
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
                                                    .background(parsed)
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
                                CUSTOM_PARTICLE_SWATCHES.forEach { hex ->
                                    val isCurrent = safeColors.getOrNull(activeColorStopIdx).equals(hex, ignoreCase = true)
                                    val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.White)
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(parsed)
                                            .border(
                                                width = if (isCurrent) 2.5.dp else 1.dp,
                                                color = if (isCurrent) BlenderOrange else Color.White.copy(alpha = 0.35f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                val nextColors = safeColors.toMutableList()
                                                nextColors[activeColorStopIdx.coerceIn(0, 2)] = hex
                                                config = config.copy(colorOverLife = nextColors)
                                            }
                                            .testTag("custom_particle_swatch_${hex.removePrefix("#")}")
                                    )
                                }
                            }

                            CustomBuilderSlider(
                                label = "Size Start",
                                value = config.sizeStart,
                                range = 0.05f..2.5f,
                                formatted = String.format(Locale.US, "%.2f", config.sizeStart),
                                testTag = "custom_particle_size_start_slider",
                                onValueChange = { config = config.copy(sizeStart = it) }
                            )
                            CustomBuilderSlider(
                                label = "Size End",
                                value = config.sizeEnd,
                                range = 0.02f..2.5f,
                                formatted = String.format(Locale.US, "%.2f", config.sizeEnd),
                                testTag = "custom_particle_size_end_slider",
                                onValueChange = { config = config.copy(sizeEnd = it) }
                            )
                            CustomBuilderSlider(
                                label = "Peak Opacity",
                                value = config.opacityMid,
                                range = 0.1f..1.0f,
                                formatted = "${(config.opacityMid * 100).roundToInt()}%",
                                testTag = "custom_particle_opacity_slider",
                                onValueChange = { config = config.copy(opacityMid = it) }
                            )
                        }
                    }
                }

                // Footer Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("custom_particle_cancel_button")
                    ) {
                        Text("Cancel", color = TextSecondary)
                    }
                    Button(
                        onClick = { onCreate(emitterName, config) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("custom_particle_create_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Particle", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomBuilderChip(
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
private fun CustomBuilderSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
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
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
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
