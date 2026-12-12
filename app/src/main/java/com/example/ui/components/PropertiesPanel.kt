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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.mutableFloatStateOf
import com.example.R
import com.example.data.EditState
import com.example.data.LightParams
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.data.Vec3
import com.example.ui.theme.ViewportDark
import com.example.ui.theme.AxisXRed
import com.example.ui.theme.AxisYGreen
import com.example.ui.theme.AxisZBlue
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
import java.util.Locale

private val STUDIO_COLOR_SWATCHES = listOf(
    "#8FA3B8",
    "#E08A4B",
    "#5A9BD4",
    "#5FB88A",
    "#B87ED6",
    "#D96B78",
    "#C8B35B",
    "#E2E8F0"
)

private val SNAP_STEPS = listOf(0.25f, 0.5f, 1.0f)

@Composable
fun PropertiesPanel(
    activeObject: SceneObject?,
    editState: EditState,
    snapEnabled: Boolean,
    snapStep: Float,
    studioLightEnabled: Boolean,
    studioLightIntensity: Float,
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
    modifier: Modifier = Modifier
) {
    if (editState.isEditMode && activeObject != null) {
        EditModePropertiesContent(
            activeObject = activeObject,
            editState = editState,
            snapStep = snapStep,
            onToggleShadeSmooth = onToggleShadeSmooth,
            onTransformEditSelection = onTransformEditSelection,
            onSelectByNormal = onSelectByNormal,
            modifier = modifier
        )
        return
    }

    if (activeObject == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StudioLightPresetCard(
                enabled = studioLightEnabled,
                intensity = studioLightIntensity,
                onUpdate = onUpdateStudioLight
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.properties_no_selection_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                Text(
                    text = stringResource(R.string.properties_no_selection_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val editable = !activeObject.locked

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Object Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = activeObject.name,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Text(
                    text = activeObject.primitiveType.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = BlenderOrange,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated)
                    .clickable { onRenameRequest(activeObject) }
                    .testTag("properties_rename_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.DriveFileRenameOutline,
                    contentDescription = stringResource(R.string.action_rename),
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(SurfaceElevated)
                    .clickable(enabled = editable) { onResetTransform(activeObject.id) }
                    .testTag("properties_reset_transform_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.RestartAlt,
                    contentDescription = stringResource(R.string.action_reset_transform),
                    tint = if (editable) TextPrimary else TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        // Locked Notice Banner
        if (activeObject.locked) {
            Surface(
                color = BlenderOrangeContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BlenderOrange.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = BlenderOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.object_locked_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Unlock",
                        style = MaterialTheme.typography.labelLarge,
                        color = BlenderOrange,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onUnlockObject(activeObject.id) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("properties_unlock_button")
                    )
                }
            }
        }

        Vec3TransformGroup(
            title = "Location (m)",
            value = activeObject.position,
            step = if (snapEnabled) snapStep else 0.25f,
            enabled = editable,
            tagPrefix = "prop_pos",
            onValueCommit = { nextPos ->
                onTransformChange(activeObject.id, nextPos, activeObject.rotationDeg, activeObject.scale)
            }
        )

        Vec3TransformGroup(
            title = "Rotation (°)",
            value = activeObject.rotationDeg,
            step = 15f,
            enabled = editable,
            tagPrefix = "prop_rot",
            onValueCommit = { nextRot ->
                onTransformChange(activeObject.id, activeObject.position, nextRot, activeObject.scale)
            }
        )

        Vec3TransformGroup(
            title = "Scale",
            value = activeObject.scale,
            step = 0.25f,
            enabled = editable,
            tagPrefix = "prop_scale",
            onValueCommit = { nextScale ->
                onTransformChange(activeObject.id, activeObject.position, activeObject.rotationDeg, nextScale)
            }
        )

        // Light Inspector (when Directional Light or Point Light is selected)
        val lightParams = activeObject.light
        if (activeObject.primitiveType.isLight && lightParams != null) {
            LightPropertiesSection(
                objectId = activeObject.id,
                isPointLight = activeObject.primitiveType == PrimitiveType.POINT_LIGHT,
                light = lightParams,
                onUpdateLight = onUpdateLight
            )
        }

        // Normal Smoothing (Shade Flat / Shade Smooth)
        if (activeObject.primitiveType.isMesh) {
            ShadeSmoothRow(
                shadeSmooth = activeObject.shadeSmooth,
                onToggle = onToggleShadeSmooth
            )
        }

        // Snap Grid Step Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Snap Grid Step",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SNAP_STEPS.forEach { step ->
                    val selected = snapEnabled && kotlin.math.abs(snapStep - step) < 0.01f
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable { onSnapStepSelected(step) }
                            .testTag("snap_step_$step"),
                        color = if (selected) StudioCyanContainer else SurfaceElevated,
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, if (selected) StudioCyan else BorderHairline)
                    ) {
                        Text(
                            text = "${step}m",
                            style = MonoNumericStyle,
                            color = if (selected) StudioCyan else TextSecondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Quick Surface Color Swatches for meshes
        if (activeObject.primitiveType.isMesh) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Surface Color",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    STUDIO_COLOR_SWATCHES.forEach { hex ->
                        val parsedColor = remember(hex) {
                            Color(android.graphics.Color.parseColor(hex))
                        }
                        val isCurrent = activeObject.colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(parsedColor)
                                .border(
                                    width = if (isCurrent) 2.5.dp else 1.dp,
                                    color = if (isCurrent) BlenderOrange else BorderHairline,
                                    shape = CircleShape
                                )
                                .clickable { onColorSelected(activeObject.id, hex) }
                                .testTag("color_swatch_$hex")
                        )
                    }
                }
            }
        }

        // Studio Light Preset Card
        StudioLightPresetCard(
            enabled = studioLightEnabled,
            intensity = studioLightIntensity,
            onUpdate = onUpdateStudioLight
        )

        Spacer(modifier = Modifier.height(6.dp))
    }
}

private val LIGHT_COLOR_SWATCHES = listOf(
    "#FFF4DC", "#FFFFFF", "#FFD28A", "#93C5FD", "#FCA5A5", "#86EFAC", "#D8B4FE", "#FF8C2A"
)

@Composable
private fun LightPropertiesSection(
    objectId: String,
    isPointLight: Boolean,
    light: LightParams,
    onUpdateLight: (String, LightParams) -> Unit
) {
    var intensity by remember(objectId, light.intensity) { mutableFloatStateOf(light.intensity) }
    var distance by remember(objectId, light.distance) { mutableFloatStateOf(light.distance) }
    var decay by remember(objectId, light.decay) { mutableFloatStateOf(light.decay) }

    Surface(
        color = SurfaceElevated.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (isPointLight) "Point Light Settings" else "Directional Light Settings",
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFFFACC15)
            )

            ColorPickerSection(
                title = "Light Color",
                hexColor = light.color,
                swatches = LIGHT_COLOR_SWATCHES,
                showHueBar = false,
                tagPrefix = "light_color",
                onColorCommit = { nextHex ->
                    onUpdateLight(objectId, light.copy(color = nextHex))
                }
            )

            PbrSliderRow(
                label = "Intensity",
                value = intensity,
                range = if (isPointLight) 0f..80f else 0f..20f,
                accent = Color(0xFFFACC15),
                testTag = "light_intensity_slider",
                onValueChange = { intensity = it },
                onCommit = { onUpdateLight(objectId, light.copy(intensity = intensity)) }
            )

            if (isPointLight) {
                PbrSliderRow(
                    label = "Range (Distance)",
                    value = distance,
                    range = 2f..80f,
                    accent = StudioCyan,
                    testTag = "light_distance_slider",
                    onValueChange = { distance = it },
                    onCommit = { onUpdateLight(objectId, light.copy(distance = distance)) }
                )
                PbrSliderRow(
                    label = "Falloff (Decay)",
                    value = decay,
                    range = 0f..3f,
                    accent = BlenderOrange,
                    testTag = "light_decay_slider",
                    onValueChange = { decay = it },
                    onCommit = { onUpdateLight(objectId, light.copy(decay = decay)) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Cast Shadow",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Switch(
                    checked = light.castShadow,
                    onCheckedChange = { next ->
                        onUpdateLight(objectId, light.copy(castShadow = next))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ViewportDark,
                        checkedTrackColor = BlenderOrange
                    ),
                    modifier = Modifier.testTag("light_shadow_switch")
                )
            }
        }
    }
}

@Composable
private fun StudioLightPresetCard(
    enabled: Boolean,
    intensity: Float,
    onUpdate: (Boolean, Float) -> Unit
) {
    var sliderVal by remember(intensity) { mutableFloatStateOf(intensity) }

    Surface(
        color = SurfaceElevated.copy(alpha = 0.65f),
        shape = RoundedCornerShape(12.dp),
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
                    text = stringResource(R.string.studio_light_preset),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Switch(
                    checked = enabled,
                    onCheckedChange = { onUpdate(it, sliderVal) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ViewportDark,
                        checkedTrackColor = StudioCyan
                    ),
                    modifier = Modifier.testTag("studio_light_switch")
                )
            }
            if (enabled) {
                PbrSliderRow(
                    label = "Studio Brightness",
                    value = sliderVal,
                    range = 0.1f..2.2f,
                    accent = StudioCyan,
                    testTag = "studio_light_intensity_slider",
                    onValueChange = { sliderVal = it },
                    onCommit = { onUpdate(true, sliderVal) }
                )
            }
        }
    }
}

@Composable
private fun EditModePropertiesContent(
    activeObject: SceneObject,
    editState: EditState,
    snapStep: Float,
    onToggleShadeSmooth: () -> Unit,
    onTransformEditSelection: (Vec3, Vec3, Vec3) -> Unit,
    onSelectByNormal: (Vec3, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasSelection = editState.selectedIndices.isNotEmpty()
    val centroid = editState.selectionCentroid ?: Vec3.ZERO

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Mesh Topology Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Edit Mesh: ${activeObject.name}",
                style = MaterialTheme.typography.titleSmall,
                color = StudioCyan
            )
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Text(
                    text = "V:${editState.vertexCount}  E:${editState.edgeCount}  F:${editState.faceCount}",
                    style = MonoNumericStyle,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        // Shade Smooth / Shade Flat Toggle
        ShadeSmoothRow(
            shadeSmooth = editState.shadeSmooth,
            onToggle = onToggleShadeSmooth
        )

        // Selection Pivot Move (Local Delta)
        Vec3TransformGroup(
            title = if (hasSelection) {
                "Selection Center (${editState.selectedIndices.size} ${editState.selectionMode.label})"
            } else {
                "Selection Center (Tap element in viewport)"
            },
            value = centroid,
            step = snapStep.coerceAtLeast(0.1f),
            enabled = hasSelection,
            tagPrefix = "edit_sel_pos",
            onValueCommit = { nextPos ->
                val delta = Vec3(
                    x = nextPos.x - centroid.x,
                    y = nextPos.y - centroid.y,
                    z = nextPos.z - centroid.z
                )
                onTransformEditSelection(delta, Vec3.ZERO, Vec3.ONE)
            }
        )

        // Quick Scale Selection Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Quick Scale Sel",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("0.75x" to 0.75f, "0.9x" to 0.9f, "1.1x" to 1.1f, "1.25x" to 1.25f).forEach { (label, factor) ->
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(enabled = hasSelection) {
                                onTransformEditSelection(Vec3.ZERO, Vec3.ZERO, Vec3(factor, factor, factor))
                            }
                            .testTag("edit_quick_scale_$label"),
                        color = SurfaceElevated.copy(alpha = if (hasSelection) 1f else 0.45f),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Text(
                            text = label,
                            style = MonoNumericStyle,
                            color = if (hasSelection) TextPrimary else TextMuted,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Select Faces by Normal Presets (also exposed via SceneCommandBus for MCP)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Select Faces by Normal",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NormalQuickChip("+Y Top", AxisYGreen, Vec3(0f, 1f, 0f), onSelectByNormal, Modifier.weight(1f))
                NormalQuickChip("+Z Front", AxisZBlue, Vec3(0f, 0f, 1f), onSelectByNormal, Modifier.weight(1f))
                NormalQuickChip("+X Right", AxisXRed, Vec3(1f, 0f, 0f), onSelectByNormal, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NormalQuickChip("-Y Bot", AxisYGreen, Vec3(0f, -1f, 0f), onSelectByNormal, Modifier.weight(1f))
                NormalQuickChip("-Z Back", AxisZBlue, Vec3(0f, 0f, -1f), onSelectByNormal, Modifier.weight(1f))
                NormalQuickChip("-X Left", AxisXRed, Vec3(-1f, 0f, 0f), onSelectByNormal, Modifier.weight(1f))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun NormalQuickChip(
    label: String,
    accent: Color,
    normal: Vec3,
    onSelect: (Vec3, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onSelect(normal, label) }
            .testTag("prop_normal_$label"),
        color = SurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Text(
            text = label,
            style = MonoNumericStyle,
            color = accent,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        )
    }
}

@Composable
private fun ShadeSmoothRow(
    shadeSmooth: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "Normal Shading",
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SurfaceElevated)
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (!shadeSmooth) BlenderOrangeContainer else SurfaceElevated)
                    .clickable(enabled = shadeSmooth, onClick = onToggle)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("prop_shade_flat"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.shade_flat),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (!shadeSmooth) BlenderOrange else TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (shadeSmooth) StudioCyanContainer else SurfaceElevated)
                    .clickable(enabled = !shadeSmooth, onClick = onToggle)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("prop_shade_smooth"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.shade_smooth),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (shadeSmooth) StudioCyan else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun Vec3TransformGroup(
    title: String,
    value: Vec3,
    step: Float,
    enabled: Boolean,
    tagPrefix: String,
    onValueCommit: (Vec3) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NumericAxisField(
                axisLabel = "X",
                axisColor = AxisXRed,
                value = value.x,
                step = step,
                enabled = enabled,
                testTag = "${tagPrefix}_x",
                onCommit = { onValueCommit(value.copy(x = it)) },
                modifier = Modifier.weight(1f)
            )
            NumericAxisField(
                axisLabel = "Y",
                axisColor = AxisYGreen,
                value = value.y,
                step = step,
                enabled = enabled,
                testTag = "${tagPrefix}_y",
                onCommit = { onValueCommit(value.copy(y = it)) },
                modifier = Modifier.weight(1f)
            )
            NumericAxisField(
                axisLabel = "Z",
                axisColor = AxisZBlue,
                value = value.z,
                step = step,
                enabled = enabled,
                testTag = "${tagPrefix}_z",
                onCommit = { onValueCommit(value.copy(z = it)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NumericAxisField(
    axisLabel: String,
    axisColor: Color,
    value: Float,
    step: Float,
    enabled: Boolean,
    testTag: String,
    onCommit: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    var textValue by remember { mutableStateOf(formatAxisFloat(value)) }

    LaunchedEffect(value, isFocused) {
        if (!isFocused) {
            textValue = formatAxisFloat(value)
        }
    }

    Surface(
        modifier = modifier,
        color = SurfaceElevated.copy(alpha = if (enabled) 1f else 0.5f),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isFocused) axisColor else BorderHairline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(horizontal = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 18.dp, height = 26.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(axisColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = axisLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = axisColor
                )
            }

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .clickable(enabled = enabled) {
                        onCommit(roundTo2Decimals(value - step))
                    }
                    .testTag("${testTag}_dec"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = "Decrease $axisLabel",
                    tint = if (enabled) TextSecondary else TextMuted,
                    modifier = Modifier.size(13.dp)
                )
            }

            BasicTextField(
                value = textValue,
                onValueChange = { next ->
                    if (next.length <= 8) {
                        textValue = next
                    }
                },
                enabled = enabled,
                singleLine = true,
                textStyle = MonoNumericStyle.copy(
                    color = if (enabled) TextPrimary else TextMuted,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(BlenderOrange),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        textValue.replace(',', '.').toFloatOrNull()?.let { parsed ->
                            onCommit(parsed)
                        } ?: run {
                            textValue = formatAxisFloat(value)
                        }
                        focusManager.clearFocus()
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { state ->
                        if (isFocused && !state.isFocused) {
                            textValue.replace(',', '.').toFloatOrNull()?.let { parsed ->
                                if (kotlin.math.abs(parsed - value) > 0.0005f) {
                                    onCommit(parsed)
                                }
                            } ?: run {
                                textValue = formatAxisFloat(value)
                            }
                        }
                        isFocused = state.isFocused
                    }
                    .testTag(testTag)
            )

            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .clickable(enabled = enabled) {
                        onCommit(roundTo2Decimals(value + step))
                    }
                    .testTag("${testTag}_inc"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Increase $axisLabel",
                    tint = if (enabled) TextSecondary else TextMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

private fun formatAxisFloat(value: Float): String {
    val clean = if (kotlin.math.abs(value) < 0.0005f) 0f else value
    return String.format(Locale.US, "%.2f", clean)
}

private fun roundTo2Decimals(v: Float): Float =
    kotlin.math.round(v * 100f) / 100f
