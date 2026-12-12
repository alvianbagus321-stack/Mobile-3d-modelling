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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EnvironmentState
import com.example.data.MaterialPbr
import com.example.data.SceneObject
import com.example.data.ShadingMode
import com.example.mods.ModMaterialPreset
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import java.util.Locale

private val BASE_COLOR_SWATCHES = listOf(
    "#FFFFFF", "#8FA3B8", "#E08A4B", "#D94B4B", "#5A9BD4",
    "#5FB88A", "#B87ED6", "#E2C044", "#334155", "#1E293B"
)

private val EMISSIVE_SWATCHES = listOf(
    "#000000", "#FF8C2A", "#22D3EE", "#4ADE80",
    "#F43F5E", "#A855F7", "#FACC15", "#FFFFFF"
)

@Composable
fun MaterialPanel(
    activeObject: SceneObject?,
    selectedMeshCount: Int = 1,
    shadingMode: ShadingMode,
    environment: EnvironmentState = EnvironmentState(),
    modMaterialPresets: List<ModMaterialPreset> = emptyList(),
    onUpdateMaterial: (String, MaterialPbr) -> Unit,
    onApplyBuiltInMaterialPreset: (String) -> Unit = {},
    onApplyModMaterialPreset: (String, String) -> Unit = { _, _ -> },
    onConfigureEnvironment: (String?, Float?) -> Unit = { _, _ -> },
    onApplySolidifyModifier: (String, Float, Float, Boolean) -> Unit = { _, _, _, _ -> },
    onSwitchToMaterialPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (activeObject == null || !activeObject.primitiveType.isMesh) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.material_no_mesh_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                Text(
                    text = stringResource(R.string.material_no_mesh_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val mat = activeObject.material
    var roughness by remember(activeObject.id, mat.roughness) { mutableFloatStateOf(mat.roughness) }
    var metallic by remember(activeObject.id, mat.metallic) { mutableFloatStateOf(mat.metallic) }
    var emissiveIntensity by remember(activeObject.id, mat.emissiveIntensity) { mutableFloatStateOf(mat.emissiveIntensity) }
    var opacity by remember(activeObject.id, mat.opacity) { mutableFloatStateOf(mat.opacity) }
    var uvRepeat by remember(activeObject.id, mat.uvRepeatU) { mutableFloatStateOf(mat.uvRepeatU) }
    var bumpScale by remember(activeObject.id, mat.bumpScale) { mutableFloatStateOf(mat.bumpScale) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Material Preview hint banner when not in Material Preview shading mode
        if (shadingMode != ShadingMode.MATERIAL_PREVIEW) {
            Surface(
                color = BlenderOrangeContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BlenderOrange.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = BlenderOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.material_preview_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onSwitchToMaterialPreview)
                            .testTag("material_switch_preview_button"),
                        color = BlenderOrange,
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_switch_material_preview),
                            style = MaterialTheme.typography.labelMedium,
                            color = ViewportDark,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Unified 34-Preset Offline Material Browser (Search + Categories + 2-column Grid)
        MaterialPresetBrowserSection(
            activePresetId = mat.presetId,
            selectedMeshCount = selectedMeshCount,
            onApplyPreset = onApplyBuiltInMaterialPreset
        )

        // Bonus Mod-registered Shaders (e.g., Ocean Water)
        if (modMaterialPresets.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mod Shaders",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioCyan
                    )
                    Text(
                        text = "${modMaterialPresets.size} extra",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    modMaterialPresets.forEach { preset ->
                        val swatchColor = remember(preset.previewHex) { parseHexSafe(preset.previewHex) }
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onApplyModMaterialPreset(preset.id, activeObject.id) }
                                .testTag("mod_mat_preset_${preset.id}"),
                            color = StudioCyanContainer.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(swatchColor)
                                        .border(1.dp, BorderHairline, CircleShape)
                                )
                                Text(
                                    text = if (preset.animated) "${preset.name} • Live" else preset.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Studio Environment Presets (PMREM) + 1-Click Solidify Shell
        StudioEnvironmentAndSolidifyCard(
            environment = environment,
            objectId = activeObject.id,
            onConfigureEnvironment = onConfigureEnvironment,
            onApplySolidify = onApplySolidifyModifier
        )

        // Base Color / Tint Picker + Texture Tiling & Bump Strength
        ColorPickerSection(
            title = "Color Tint / Base Color",
            hexColor = mat.baseColor,
            swatches = BASE_COLOR_SWATCHES,
            showHueBar = true,
            tagPrefix = "mat_base_color",
            onColorCommit = { nextHex ->
                onUpdateMaterial(activeObject.id, mat.copy(baseColor = nextHex))
            }
        )

        PbrSliderRow(
            label = "Texture Tiling / Scale",
            value = uvRepeat,
            range = 0.25f..12f,
            accent = StudioCyan,
            testTag = "mat_uv_repeat_slider",
            onValueChange = { uvRepeat = it },
            onCommit = {
                onUpdateMaterial(activeObject.id, mat.copy(uvRepeatU = uvRepeat, uvRepeatV = uvRepeat))
            }
        )

        PbrSliderRow(
            label = "Bump Strength",
            value = bumpScale,
            range = 0f..0.25f,
            accent = BlenderOrange,
            testTag = "mat_bump_scale_slider",
            onValueChange = { bumpScale = it },
            onCommit = {
                onUpdateMaterial(activeObject.id, mat.copy(bumpScale = bumpScale))
            }
        )

        // Core PBR Roughness & Metallic
        PbrSliderRow(
            label = "Roughness",
            value = roughness,
            range = 0f..1f,
            accent = BlenderOrange,
            testTag = "mat_roughness_slider",
            onValueChange = { roughness = it },
            onCommit = {
                onUpdateMaterial(activeObject.id, mat.copy(roughness = roughness))
            }
        )

        PbrSliderRow(
            label = "Metallic",
            value = metallic,
            range = 0f..1f,
            accent = StudioCyan,
            testTag = "mat_metallic_slider",
            onValueChange = { metallic = it },
            onCommit = {
                onUpdateMaterial(activeObject.id, mat.copy(metallic = metallic))
            }
        )

        // Expandable Glass & Physical (Transmission / IOR / Clearcoat / Sheen / Iridescence)
        PhysicalGlassAndCoatSection(
            objectId = activeObject.id,
            mat = mat,
            onUpdateMaterial = onUpdateMaterial
        )

        // Emissive Color + Emissive Intensity
        ColorPickerSection(
            title = "Emissive Color",
            hexColor = mat.emissiveColor,
            swatches = EMISSIVE_SWATCHES,
            showHueBar = false,
            tagPrefix = "mat_emissive_color",
            onColorCommit = { nextHex ->
                val boostedIntensity = if (nextHex != "#000000" && mat.emissiveIntensity < 0.05f) {
                    1.0f
                } else {
                    mat.emissiveIntensity
                }
                onUpdateMaterial(
                    activeObject.id,
                    mat.copy(emissiveColor = nextHex, emissiveIntensity = boostedIntensity)
                )
            }
        )

        PbrSliderRow(
            label = "Emissive Intensity",
            value = emissiveIntensity,
            range = 0f..5f,
            accent = BlenderOrange,
            testTag = "mat_emissive_intensity_slider",
            onValueChange = { emissiveIntensity = it },
            onCommit = {
                onUpdateMaterial(activeObject.id, mat.copy(emissiveIntensity = emissiveIntensity))
            }
        )

        // Transparent Toggle + Opacity Slider
        Surface(
            color = SurfaceElevated.copy(alpha = 0.7f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderHairline)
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
                    Text(
                        text = "Transparent Surface",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Switch(
                        checked = mat.transparent,
                        onCheckedChange = { enabled ->
                            val nextOpacity = if (enabled && mat.opacity >= 0.99f) 0.55f else if (!enabled) 1.0f else mat.opacity
                            onUpdateMaterial(
                                activeObject.id,
                                mat.copy(transparent = enabled, opacity = nextOpacity)
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ViewportDark,
                            checkedTrackColor = StudioCyan
                        ),
                        modifier = Modifier.testTag("mat_transparent_switch")
                    )
                }

                PbrSliderRow(
                    label = "Opacity",
                    value = opacity,
                    range = 0.05f..1f,
                    accent = StudioCyan,
                    testTag = "mat_opacity_slider",
                    onValueChange = { opacity = it },
                    onCommit = {
                        onUpdateMaterial(
                            activeObject.id,
                            mat.copy(
                                opacity = opacity,
                                transparent = mat.transparent || opacity < 0.99f
                            )
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
internal fun ColorPickerSection(
    title: String,
    hexColor: String,
    swatches: List<String>,
    showHueBar: Boolean,
    tagPrefix: String,
    onColorCommit: (String) -> Unit
) {
    val focusManager = LocalFocusManager.current
    var hexInput by remember(hexColor) { mutableStateOf(hexColor.uppercase()) }
    val parsedColor = remember(hexColor) { parseHexSafe(hexColor) }
    val initialHsv = remember(hexColor) {
        FloatArray(3).apply {
            android.graphics.Color.colorToHSV(android.graphics.Color.parseColor(normalizeHexOrDefault(hexColor)), this)
        }
    }
    var hue by remember(hexColor) { mutableFloatStateOf(initialHsv[0]) }

    LaunchedEffect(hexColor) {
        hexInput = hexColor.uppercase()
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(parsedColor)
                        .border(1.5.dp, BorderHairline, CircleShape)
                )
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(7.dp),
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    BasicTextField(
                        value = hexInput,
                        onValueChange = { next ->
                            if (next.length <= 7) hexInput = next.uppercase()
                        },
                        singleLine = true,
                        textStyle = MonoNumericStyle.copy(color = TextPrimary, textAlign = TextAlign.Center),
                        cursorBrush = SolidColor(BlenderOrange),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                validateHexOrNull(hexInput)?.let { valid ->
                                    onColorCommit(valid)
                                } ?: run {
                                    hexInput = hexColor.uppercase()
                                }
                                focusManager.clearFocus()
                            }
                        ),
                        modifier = Modifier
                            .width(74.dp)
                            .padding(horizontal = 6.dp, vertical = 5.dp)
                            .testTag("${tagPrefix}_hex_input")
                    )
                }
            }
        }

        if (showHueBar) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Red,
                                    Color.Yellow,
                                    Color.Green,
                                    Color.Cyan,
                                    Color.Blue,
                                    Color.Magenta,
                                    Color.Red
                                )
                            )
                        )
                )
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    onValueChangeFinished = {
                        val sat = initialHsv[1].coerceAtLeast(0.45f)
                        val v = initialHsv[2].coerceAtLeast(0.65f)
                        val argb = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, v))
                        val hex = String.format(Locale.US, "#%06X", 0xFFFFFF and argb)
                        onColorCommit(hex)
                    },
                    valueRange = 0f..360f,
                    colors = SliderDefaults.colors(
                        thumbColor = TextPrimary,
                        activeTrackColor = Color.Transparent,
                        inactiveTrackColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_hue_slider")
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            swatches.forEach { hex ->
                val color = remember(hex) { parseHexSafe(hex) }
                val isCurrent = hexColor.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isCurrent) 2.5.dp else 1.dp,
                            color = if (isCurrent) BlenderOrange else BorderHairline,
                            shape = CircleShape
                        )
                        .clickable { onColorCommit(hex) }
                        .testTag("${tagPrefix}_swatch_$hex")
                )
            }
        }
    }
}

@Composable
internal fun PbrSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    testTag: String,
    onValueChange: (Float) -> Unit,
    onCommit: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Text(
                text = String.format(Locale.US, "%.2f", value),
                style = MonoNumericStyle,
                color = accent
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onCommit,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = BorderHairline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(30.dp)
                .testTag(testTag)
        )
    }
}

internal fun validateHexOrNull(raw: String): String? {
    val trimmed = raw.trim()
    val withHash = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
    return if (Regex("^#[0-9A-Fa-f]{6}$").matches(withHash)) withHash.uppercase() else null
}

internal fun normalizeHexOrDefault(raw: String, fallback: String = "#8FA3B8"): String =
    validateHexOrNull(raw) ?: fallback

internal fun parseHexSafe(raw: String): Color =
    Color(android.graphics.Color.parseColor(normalizeHexOrDefault(raw)))
