package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.BuiltInMaterialPreset
import com.example.data.EnvironmentState
import com.example.data.MaterialPbr
import com.example.data.MaterialPresetCatalog
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark

private val ATTENUATION_SWATCHES = listOf(
    "#FFFFFF", "#E4F8EE", "#16804A", "#38BDF8",
    "#A855F7", "#F59E0B", "#EF4444", "#EC4899"
)

private val SHEEN_SWATCHES = listOf(
    "#FFFFFF", "#F9A8D4", "#D6E6FA", "#FDE68A",
    "#A7E88B", "#C4B5FD", "#CBD5E1"
)

@Composable
internal fun MaterialPresetBrowserSection(
    activePresetId: String?,
    selectedMeshCount: Int,
    onApplyPreset: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }

    val filteredPresets = remember(selectedCategory, searchQuery) {
        MaterialPresetCatalog.filter(selectedCategory, searchQuery)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Header + count badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.material_library_title),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Text(
                text = if (selectedMeshCount > 1) {
                    "${filteredPresets.size} presets • $selectedMeshCount meshes"
                } else {
                    "${filteredPresets.size} / ${MaterialPresetCatalog.PRESETS.size} presets"
                },
                style = MaterialTheme.typography.labelSmall,
                color = StudioCyan
            )
        }

        // Search Material input
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.material_search_hint),
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.material_search_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = TextPrimary),
                        cursorBrush = SolidColor(BlenderOrange),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("material_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = TextSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { searchQuery = "" }
                            .testTag("material_search_clear")
                    )
                }
            }
        }

        // Category filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MaterialPresetCatalog.CATEGORIES.forEach { cat ->
                val isSelected = selectedCategory == cat.id
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { selectedCategory = cat.id }
                        .testTag("mat_cat_${cat.id}"),
                    color = if (isSelected) BlenderOrange else SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) BlenderOrange else BorderHairline
                    )
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) ViewportDark else TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Preset 2-column grid (capped at clean scrollable height or compact chunked rows)
        if (filteredPresets.isEmpty()) {
            Text(
                text = stringResource(R.string.material_no_search_results),
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            val rows = remember(filteredPresets) { filteredPresets.chunked(2) }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { preset ->
                            MaterialPresetCard(
                                preset = preset,
                                isActive = activePresetId.equals(preset.id, ignoreCase = true),
                                onClick = { onApplyPreset(preset.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaterialPresetCard(
    preset: BuiltInMaterialPreset,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryColor = remember(preset.previewHex) { parseHexSafe(preset.previewHex) }
    val accentColor = remember(preset.accentHex) { parseHexSafe(preset.accentHex) }

    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag("mat_preset_${preset.id}"),
        color = if (isActive) BlenderOrangeContainer.copy(alpha = 0.55f) else SurfaceElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) BlenderOrange else BorderHairline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Styled spherical preview orb
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accentColor, primaryColor, primaryColor.copy(alpha = 0.72f)),
                            center = Offset(9f, 8f),
                            radius = 36f
                        )
                    )
                    .border(
                        width = if (preset.category == "glass") 1.5.dp else 1.dp,
                        color = if (preset.category == "glass") Color.White.copy(alpha = 0.65f) else BorderHairline,
                        shape = CircleShape
                    )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val badge = when {
                    preset.animated -> "Live GLSL"
                    preset.type == "shader" -> "Shader"
                    preset.category == "glass" -> "Refractive"
                    preset.type == "procedural_pbr" -> "Procedural"
                    else -> "Physical"
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (preset.animated) StudioCyan else TextMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
internal fun StudioEnvironmentAndSolidifyCard(
    environment: EnvironmentState,
    objectId: String,
    onConfigureEnvironment: (String?, Float?) -> Unit,
    onApplySolidify: (String, Float, Float, Boolean) -> Unit
) {
    var envIntensity by remember(environment.intensity) { mutableFloatStateOf(environment.intensity) }
    var solidifyThickness by remember { mutableFloatStateOf(0.08f) }
    var solidifyOffset by remember { mutableFloatStateOf(-1.0f) }
    var solidifyFillRim by remember { mutableStateOf(true) }

    Surface(
        color = SurfaceElevated.copy(alpha = 0.75f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.WbSunny,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = stringResource(R.string.material_env_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MaterialPresetCatalog.ENVIRONMENT_PRESETS.forEach { opt ->
                    val selected = environment.preset.equals(opt.id, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onConfigureEnvironment(opt.id, null) }
                            .testTag("env_preset_${opt.id}"),
                        color = if (selected) StudioCyanContainer else SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) StudioCyan else BorderHairline)
                    ) {
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) StudioCyan else TextPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            PbrSliderRow(
                label = stringResource(R.string.material_env_intensity),
                value = envIntensity,
                range = 0f..3f,
                accent = StudioCyan,
                testTag = "env_intensity_slider",
                onValueChange = { envIntensity = it },
                onCommit = { onConfigureEnvironment(null, envIntensity) }
            )

            // 1-click Solidify Shell modifier (ideal for thin glass vessels/windows)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onApplySolidify(objectId, solidifyThickness, solidifyOffset, solidifyFillRim) }
                        .testTag("mat_solidify_button"),
                    color = BlenderOrangeContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, BlenderOrange.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Layers,
                            contentDescription = stringResource(R.string.material_solidify_action),
                            tint = BlenderOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.material_solidify_action),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
            PbrSliderRow(
                label = stringResource(R.string.material_solidify_thickness),
                value = solidifyThickness,
                range = 0.01f..0.5f,
                accent = BlenderOrange,
                testTag = "mat_solidify_thickness_slider",
                onValueChange = { solidifyThickness = it },
                onCommit = {}
            )
            PbrSliderRow(
                label = stringResource(R.string.material_solidify_offset),
                value = solidifyOffset,
                range = -1.0f..1.0f,
                accent = BlenderOrange,
                testTag = "mat_solidify_offset_slider",
                onValueChange = { solidifyOffset = it },
                onCommit = {}
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.material_solidify_fill_rim),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Switch(
                    checked = solidifyFillRim,
                    onCheckedChange = { solidifyFillRim = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ViewportDark,
                        checkedTrackColor = BlenderOrange
                    ),
                    modifier = Modifier.testTag("mat_solidify_fill_rim_switch")
                )
            }
        }
    }
}

@Composable
internal fun PhysicalGlassAndCoatSection(
    objectId: String,
    mat: MaterialPbr,
    onUpdateMaterial: (String, MaterialPbr) -> Unit
) {
    var expanded by remember(objectId) {
        mutableStateOf(mat.transmission > 0.01f || mat.clearcoat > 0.01f || mat.sheen > 0.01f || mat.iridescence > 0.01f)
    }

    var transmission by remember(objectId, mat.transmission) { mutableFloatStateOf(mat.transmission) }
    var ior by remember(objectId, mat.ior) { mutableFloatStateOf(mat.ior) }
    var thickness by remember(objectId, mat.thickness) { mutableFloatStateOf(mat.thickness) }
    var attenuationDistance by remember(objectId, mat.attenuationDistance) { mutableFloatStateOf(mat.attenuationDistance) }
    var clearcoat by remember(objectId, mat.clearcoat) { mutableFloatStateOf(mat.clearcoat) }
    var clearcoatRoughness by remember(objectId, mat.clearcoatRoughness) { mutableFloatStateOf(mat.clearcoatRoughness) }
    var sheen by remember(objectId, mat.sheen) { mutableFloatStateOf(mat.sheen) }
    var sheenRoughness by remember(objectId, mat.sheenRoughness) { mutableFloatStateOf(mat.sheenRoughness) }
    var iridescence by remember(objectId, mat.iridescence) { mutableFloatStateOf(mat.iridescence) }
    var iridescenceIor by remember(objectId, mat.iridescenceIOR) { mutableFloatStateOf(mat.iridescenceIOR) }
    var envMapIntensity by remember(objectId, mat.envMapIntensity) { mutableFloatStateOf(mat.envMapIntensity) }

    Surface(
        color = SurfaceElevated.copy(alpha = 0.72f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (expanded) StudioCyan.copy(alpha = 0.55f) else BorderHairline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("mat_physical_expand_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.material_physical_section_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioCyan
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PbrSliderRow(
                        label = "Transmission (Glass)",
                        value = transmission,
                        range = 0f..1f,
                        accent = StudioCyan,
                        testTag = "mat_transmission_slider",
                        onValueChange = { transmission = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(transmission = transmission)) }
                    )
                    PbrSliderRow(
                        label = "IOR (Refraction Index)",
                        value = ior,
                        range = 1.0f..2.5f,
                        accent = StudioCyan,
                        testTag = "mat_ior_slider",
                        onValueChange = { ior = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(ior = ior)) }
                    )
                    PbrSliderRow(
                        label = "Volume Thickness",
                        value = thickness,
                        range = 0f..5f,
                        accent = StudioCyan,
                        testTag = "mat_thickness_slider",
                        onValueChange = { thickness = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(thickness = thickness)) }
                    )
                    ColorPickerSection(
                        title = "Attenuation Color (Glass Tint)",
                        hexColor = mat.attenuationColor,
                        swatches = ATTENUATION_SWATCHES,
                        showHueBar = false,
                        tagPrefix = "mat_attenuation_color",
                        onColorCommit = { hex ->
                            onUpdateMaterial(objectId, mat.copy(attenuationColor = hex))
                        }
                    )
                    PbrSliderRow(
                        label = "Attenuation Distance",
                        value = attenuationDistance,
                        range = 0.05f..20f,
                        accent = StudioCyan,
                        testTag = "mat_attenuation_distance_slider",
                        onValueChange = { attenuationDistance = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(attenuationDistance = attenuationDistance)) }
                    )
                    PbrSliderRow(
                        label = "Clearcoat (Car / Ceramic)",
                        value = clearcoat,
                        range = 0f..1f,
                        accent = BlenderOrange,
                        testTag = "mat_clearcoat_slider",
                        onValueChange = { clearcoat = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(clearcoat = clearcoat)) }
                    )
                    PbrSliderRow(
                        label = "Clearcoat Roughness",
                        value = clearcoatRoughness,
                        range = 0f..1f,
                        accent = BlenderOrange,
                        testTag = "mat_clearcoat_rough_slider",
                        onValueChange = { clearcoatRoughness = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(clearcoatRoughness = clearcoatRoughness)) }
                    )
                    PbrSliderRow(
                        label = "Sheen (Fabric / Velvet)",
                        value = sheen,
                        range = 0f..1f,
                        accent = StudioCyan,
                        testTag = "mat_sheen_slider",
                        onValueChange = { sheen = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(sheen = sheen)) }
                    )
                    PbrSliderRow(
                        label = "Sheen Roughness",
                        value = sheenRoughness,
                        range = 0f..1f,
                        accent = StudioCyan,
                        testTag = "mat_sheen_rough_slider",
                        onValueChange = { sheenRoughness = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(sheenRoughness = sheenRoughness)) }
                    )
                    ColorPickerSection(
                        title = "Sheen Color",
                        hexColor = mat.sheenColor,
                        swatches = SHEEN_SWATCHES,
                        showHueBar = false,
                        tagPrefix = "mat_sheen_color",
                        onColorCommit = { hex ->
                            onUpdateMaterial(objectId, mat.copy(sheenColor = hex))
                        }
                    )
                    PbrSliderRow(
                        label = "Iridescence (Bubble / Crystal)",
                        value = iridescence,
                        range = 0f..1f,
                        accent = BlenderOrange,
                        testTag = "mat_iridescence_slider",
                        onValueChange = { iridescence = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(iridescence = iridescence)) }
                    )
                    PbrSliderRow(
                        label = "Iridescence IOR",
                        value = iridescenceIor,
                        range = 1.0f..2.5f,
                        accent = BlenderOrange,
                        testTag = "mat_iridescence_ior_slider",
                        onValueChange = { iridescenceIor = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(iridescenceIOR = iridescenceIor)) }
                    )
                    PbrSliderRow(
                        label = "Env Reflection Intensity",
                        value = envMapIntensity,
                        range = 0f..3f,
                        accent = StudioCyan,
                        testTag = "mat_env_intensity_slider",
                        onValueChange = { envMapIntensity = it },
                        onCommit = { onUpdateMaterial(objectId, mat.copy(envMapIntensity = envMapIntensity)) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Double-Sided Surface",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                        Switch(
                            checked = mat.doubleSided,
                            onCheckedChange = { ds ->
                                onUpdateMaterial(objectId, mat.copy(doubleSided = ds))
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ViewportDark,
                                checkedTrackColor = StudioCyan
                            ),
                            modifier = Modifier.testTag("mat_double_sided_switch")
                        )
                    }
                }
            }
        }
    }
}
