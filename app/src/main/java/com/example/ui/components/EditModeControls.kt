package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SelectionMode
import com.example.data.Vec3
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import com.example.viewmodel.EditOpBarMode
import java.util.Locale

private data class NormalPresetOption(
    val label: String,
    val normal: Vec3
)

private val NORMAL_PRESETS = listOf(
    NormalPresetOption("Top (+Y)", Vec3(0f, 1f, 0f)),
    NormalPresetOption("Bottom (-Y)", Vec3(0f, -1f, 0f)),
    NormalPresetOption("Front (+Z)", Vec3(0f, 0f, 1f)),
    NormalPresetOption("Back (-Z)", Vec3(0f, 0f, -1f)),
    NormalPresetOption("Right (+X)", Vec3(1f, 0f, 0f)),
    NormalPresetOption("Left (-X)", Vec3(-1f, 0f, 0f))
)

/**
 * Compact floating Edit Mode Selection bar placed cleanly below the Top Bar:
 * Vertex / Edge / Face switcher, All/None toggle, Normal Face Selection, and Shade Smooth/Flat.
 */
@Composable
fun EditSelectionModeBar(
    selectionMode: SelectionMode,
    shadeSmooth: Boolean,
    selectedCount: Int,
    onSelectMode: (SelectionMode) -> Unit,
    onSelectAll: () -> Unit,
    onSelectByNormal: (Vec3, String) -> Unit,
    onToggleShadeSmooth: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showNormalMenu by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier,
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.55f)),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SelectionModePill(
                icon = Icons.Filled.FiberManualRecord,
                label = stringResource(R.string.selection_vertex),
                selected = selectionMode == SelectionMode.VERTEX,
                testTag = "edit_sel_vertex",
                onClick = { onSelectMode(SelectionMode.VERTEX) }
            )
            SelectionModePill(
                icon = Icons.Filled.HorizontalRule,
                label = stringResource(R.string.selection_edge),
                selected = selectionMode == SelectionMode.EDGE,
                testTag = "edit_sel_edge",
                onClick = { onSelectMode(SelectionMode.EDGE) }
            )
            SelectionModePill(
                icon = Icons.Filled.CropSquare,
                label = stringResource(R.string.selection_face),
                selected = selectionMode == SelectionMode.FACE,
                testTag = "edit_sel_face",
                onClick = { onSelectMode(SelectionMode.FACE) }
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(BorderHairline)
            )

            // Select All / None
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(SurfaceElevated)
                    .clickable(onClick = onSelectAll)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("edit_select_all_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SelectAll,
                    contentDescription = stringResource(R.string.action_select_all),
                    tint = TextPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (selectedCount > 0) "${stringResource(R.string.action_select_all)} ($selectedCount)" else stringResource(R.string.action_select_all),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
            }

            // Select Faces by Normal dropdown
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(SurfaceElevated)
                        .clickable { showNormalMenu = true }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("edit_select_normal_menu"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Explore,
                        contentDescription = stringResource(R.string.action_select_normal),
                        tint = StudioCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_select_normal),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }

                DropdownMenu(
                    expanded = showNormalMenu,
                    onDismissRequest = { showNormalMenu = false },
                    containerColor = PanelDark
                ) {
                    NORMAL_PRESETS.forEach { preset ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            },
                            onClick = {
                                showNormalMenu = false
                                onSelectByNormal(preset.normal, preset.label)
                            },
                            modifier = Modifier.testTag("normal_preset_${preset.label}")
                        )
                    }
                }
            }

            // Shade Smooth / Flat toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (shadeSmooth) BlenderOrangeContainer else SurfaceElevated)
                    .clickable(onClick = onToggleShadeSmooth)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("edit_shade_smooth_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Grain,
                    contentDescription = if (shadeSmooth) stringResource(R.string.shade_smooth) else stringResource(R.string.shade_flat),
                    tint = if (shadeSmooth) BlenderOrange else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (shadeSmooth) stringResource(R.string.shade_smooth) else stringResource(R.string.shade_flat),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (shadeSmooth) BlenderOrange else TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SelectionModePill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) StudioCyanContainer else SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) StudioCyan else TextSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) StudioCyan else TextSecondary
        )
    }
}

/**
 * Interactive floating parameter bar for Extrude (distance slider + exact numeric input)
 * and Inset (thickness + depth sliders + exact numeric inputs).
 */
@Composable
fun EditOperationParamBar(
    mode: EditOpBarMode,
    onApplyExtrude: (Float) -> Unit,
    onApplyInset: (Float, Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var extrudeDist by remember(mode) { mutableFloatStateOf(0.5f) }
    var extrudeText by remember(mode) { mutableStateOf("0.50") }

    var insetThickness by remember(mode) { mutableFloatStateOf(0.25f) }
    var insetDepth by remember(mode) { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BlenderOrange.copy(alpha = 0.7f)),
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (mode == EditOpBarMode.EXTRUDE) "Extrude Selection" else "Inset Faces",
                    style = MaterialTheme.typography.titleSmall,
                    color = BlenderOrange
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onDismiss)
                        .testTag("edit_op_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (mode == EditOpBarMode.EXTRUDE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Distance",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Slider(
                        value = extrudeDist.coerceIn(-2f, 2f),
                        onValueChange = { v ->
                            extrudeDist = (kotlin.math.round(v * 20f) / 20f)
                            extrudeText = String.format(Locale.US, "%.2f", extrudeDist)
                        },
                        valueRange = -2f..2f,
                        colors = SliderDefaults.colors(
                            thumbColor = BlenderOrange,
                            activeTrackColor = BlenderOrange,
                            inactiveTrackColor = BorderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("extrude_distance_slider")
                    )
                    Surface(
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        BasicTextField(
                            value = extrudeText,
                            onValueChange = { next ->
                                if (next.length <= 7) {
                                    extrudeText = next
                                    next.replace(',', '.').toFloatOrNull()?.let { extrudeDist = it }
                                }
                            },
                            singleLine = true,
                            textStyle = MonoNumericStyle.copy(
                                color = TextPrimary,
                                textAlign = TextAlign.Center
                            ),
                            cursorBrush = SolidColor(BlenderOrange),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .width(60.dp)
                                .padding(horizontal = 6.dp, vertical = 7.dp)
                                .testTag("extrude_distance_input")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0.25f, 0.5f, 1.0f, -0.25f).forEach { preset ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable {
                                    extrudeDist = preset
                                    extrudeText = String.format(Locale.US, "%.2f", preset)
                                },
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            Text(
                                text = "${preset}m",
                                style = MonoNumericStyle,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { onApplyExtrude(extrudeDist) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("extrude_apply_button")
                    ) {
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_apply), style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else if (mode == EditOpBarMode.INSET) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Thickness",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        modifier = Modifier.width(62.dp)
                    )
                    Slider(
                        value = insetThickness,
                        onValueChange = { insetThickness = (kotlin.math.round(it * 20f) / 20f) },
                        valueRange = 0.05f..0.85f,
                        colors = SliderDefaults.colors(
                            thumbColor = BlenderOrange,
                            activeTrackColor = BlenderOrange,
                            inactiveTrackColor = BorderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inset_thickness_slider")
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", insetThickness),
                        style = MonoNumericStyle,
                        color = BlenderOrange
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Depth",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        modifier = Modifier.width(62.dp)
                    )
                    Slider(
                        value = insetDepth,
                        onValueChange = { insetDepth = (kotlin.math.round(it * 20f) / 20f) },
                        valueRange = -0.5f..0.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = StudioCyan,
                            activeTrackColor = StudioCyan,
                            inactiveTrackColor = BorderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("inset_depth_slider")
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", insetDepth),
                        style = MonoNumericStyle,
                        color = StudioCyan
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = { onApplyInset(insetThickness, insetDepth) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(9.dp),
                        modifier = Modifier.testTag("inset_apply_button")
                    ) {
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.action_apply), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
