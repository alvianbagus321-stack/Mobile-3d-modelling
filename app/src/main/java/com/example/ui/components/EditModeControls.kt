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
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.HorizontalRule
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.JoinLeft
import androidx.compose.material.icons.filled.LayersClear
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.AxisXRed
import com.example.ui.theme.AxisYGreen
import com.example.ui.theme.AxisZBlue
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DangerRed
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
import kotlin.math.roundToInt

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
 * Interactive floating parameter bar for Extrude, Inset, Loop Cut, Knife Split,
 * and Merge by Distance.
 */
@Composable
fun EditOperationParamBar(
    mode: EditOpBarMode,
    onApplyExtrude: (Float) -> Unit,
    onApplyInset: (Float, Float) -> Unit,
    onPreviewLoopCut: (String, Int, Float) -> Unit,
    onApplyLoopCut: (Int, Float, String) -> Unit,
    onApplyKnifeSplit: () -> Unit,
    onSeparateSelection: () -> Unit,
    onApplyMergeByDistance: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    multiSelectEnabled: Boolean = false,
    selectionMode: SelectionMode = SelectionMode.FACE,
    selectedEditCount: Int = 0,
    knifePendingCount: Int = 0,
    onToggleMultiSelect: () -> Unit = {},
    onSetSelectionMode: (SelectionMode) -> Unit = {}
) {
    var extrudeDist by remember(mode) { mutableFloatStateOf(0.5f) }
    var extrudeText by remember(mode) { mutableStateOf("0.50") }

    var insetThickness by remember(mode) { mutableFloatStateOf(0.25f) }
    var insetDepth by remember(mode) { mutableFloatStateOf(0f) }

    var loopAxis by remember(mode) { mutableStateOf("y") }
    var loopCuts by remember(mode) { mutableIntStateOf(1) }
    var loopSlide by remember(mode) { mutableFloatStateOf(0f) }

    var mergeThreshold by remember(mode) { mutableFloatStateOf(0.001f) }

    val titleText = when (mode) {
        EditOpBarMode.EXTRUDE -> "Extrude Selection"
        EditOpBarMode.INSET -> "Inset Faces"
        EditOpBarMode.LOOP_CUT -> "Loop Cut & Slide"
        EditOpBarMode.KNIFE_SPLIT -> "Knife / Face Split"
        EditOpBarMode.MERGE_BY_DISTANCE -> "Merge by Distance"
        EditOpBarMode.NONE -> ""
    }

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
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall,
                    color = BlenderOrange
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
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

            when (mode) {
                EditOpBarMode.EXTRUDE -> {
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
                }

                EditOpBarMode.INSET -> {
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

                EditOpBarMode.LOOP_CUT -> {
                    Text(
                        text = "Tap an edge in the viewport to preview cut ring, or choose an Axis:",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Axis",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        listOf(
                            Triple("x", "X", AxisXRed),
                            Triple("y", "Y", AxisYGreen),
                            Triple("z", "Z", AxisZBlue)
                        ).forEach { (key, label, accent) ->
                            val selected = loopAxis == key
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        loopAxis = key
                                        onPreviewLoopCut(loopAxis, loopCuts, loopSlide)
                                    }
                                    .testTag("loop_cut_axis_$key"),
                                color = if (selected) accent.copy(alpha = 0.24f) else SurfaceElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) accent else BorderHairline)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) accent else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = "Cuts: $loopCuts",
                            style = MonoNumericStyle,
                            color = StudioCyan
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Cuts",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.width(46.dp)
                        )
                        Slider(
                            value = loopCuts.toFloat(),
                            onValueChange = {
                                val next = it.roundToInt().coerceIn(1, 10)
                                if (next != loopCuts) {
                                    loopCuts = next
                                    onPreviewLoopCut(loopAxis, loopCuts, loopSlide)
                                }
                            },
                            valueRange = 1f..10f,
                            steps = 8,
                            colors = SliderDefaults.colors(
                                thumbColor = StudioCyan,
                                activeTrackColor = StudioCyan,
                                inactiveTrackColor = BorderHairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loop_cut_cuts_slider")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Slide",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                            modifier = Modifier.width(46.dp)
                        )
                        Slider(
                            value = loopSlide,
                            onValueChange = {
                                val snapped = (kotlin.math.round(it * 20f) / 20f).coerceIn(-0.9f, 0.9f)
                                if (snapped != loopSlide) {
                                    loopSlide = snapped
                                    onPreviewLoopCut(loopAxis, loopCuts, loopSlide)
                                }
                            },
                            valueRange = -0.9f..0.9f,
                            colors = SliderDefaults.colors(
                                thumbColor = BlenderOrange,
                                activeTrackColor = BlenderOrange,
                                inactiveTrackColor = BorderHairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loop_cut_slide_slider")
                        )
                        Text(
                            text = String.format(Locale.US, "%.2f", loopSlide),
                            style = MonoNumericStyle,
                            color = BlenderOrange
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = { onApplyLoopCut(loopCuts, loopSlide, loopAxis) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BlenderOrange,
                                contentColor = ViewportDark
                            ),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.testTag("loop_cut_apply_button")
                        ) {
                            Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_apply), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                EditOpBarMode.KNIFE_SPLIT -> {
                    val statusText = when {
                        knifePendingCount > 0 -> "Point 1 placed — tap Point 2 anywhere on the mesh to slice!"
                        selectionMode == SelectionMode.VERTEX && selectedEditCount >= 2 ->
                            "$selectedEditCount vertices selected — tap Split Face to cut between the last 2 vertices."
                        else ->
                            "Tap 2 points on the mesh to slice, OR pick 2 vertices with Multi-Select and tap Split Face."
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (knifePendingCount > 0) StudioCyan else TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { onSetSelectionMode(SelectionMode.VERTEX) }
                                .testTag("knife_vertex_mode_chip"),
                            color = if (selectionMode == SelectionMode.VERTEX) StudioCyanContainer else SurfaceElevated,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(
                                1.dp,
                                if (selectionMode == SelectionMode.VERTEX) StudioCyan else BorderHairline
                            )
                        ) {
                            Text(
                                text = "Vertex",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selectionMode == SelectionMode.VERTEX) StudioCyan else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(onClick = onToggleMultiSelect)
                                .testTag("knife_multi_select_chip"),
                            color = if (multiSelectEnabled) StudioCyanContainer else SurfaceElevated,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(
                                1.dp,
                                if (multiSelectEnabled) StudioCyan else BorderHairline
                            )
                        ) {
                            Text(
                                text = if (multiSelectEnabled) "Multi ON" else "Multi",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (multiSelectEnabled) StudioCyan else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(onClick = onSeparateSelection)
                                .testTag("knife_separate_button"),
                            color = SurfaceElevated,
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CallSplit, null, tint = StudioCyan, modifier = Modifier.size(15.dp))
                                Text(
                                    text = stringResource(R.string.tool_separate),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioCyan
                                )
                            }
                        }

                        Button(
                            onClick = onApplyKnifeSplit,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BlenderOrange,
                                contentColor = ViewportDark
                            ),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.testTag("knife_apply_button")
                        ) {
                            Icon(Icons.Filled.ContentCut, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Split Face", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                EditOpBarMode.MERGE_BY_DISTANCE -> {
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
                            value = mergeThreshold.coerceIn(0.001f, 0.25f),
                            onValueChange = { mergeThreshold = (kotlin.math.round(it * 1000f) / 1000f) },
                            valueRange = 0.001f..0.25f,
                            colors = SliderDefaults.colors(
                                thumbColor = StudioCyan,
                                activeTrackColor = StudioCyan,
                                inactiveTrackColor = BorderHairline
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("merge_dist_slider")
                        )
                        Text(
                            text = String.format(Locale.US, "%.3f", mergeThreshold),
                            style = MonoNumericStyle,
                            color = StudioCyan
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(0.001f, 0.01f, 0.05f).forEach { preset ->
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { mergeThreshold = preset },
                                color = if (kotlin.math.abs(mergeThreshold - preset) < 0.0005f) StudioCyanContainer else SurfaceElevated,
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(1.dp, BorderHairline)
                            ) {
                                Text(
                                    text = "${preset}m",
                                    style = MonoNumericStyle,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Button(
                            onClick = { onApplyMergeByDistance(mergeThreshold) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BlenderOrange,
                                contentColor = ViewportDark
                            ),
                            shape = RoundedCornerShape(9.dp),
                            modifier = Modifier.testTag("merge_dist_apply_button")
                        ) {
                            Icon(Icons.Filled.Check, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Weld", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                EditOpBarMode.NONE -> Unit
            }
        }
    }
}

/**
 * Floating viewport action pill strip for Object Mode Cut / Join / Boolean / Separate operations.
 */
@Composable
fun ObjectMeshOpsStrip(
    selectedMeshCount: Int,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selectedMeshCount <= 0) return

    Surface(
        modifier = modifier,
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderHairline),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selectedMeshCount >= 2) {
                StripOpChip(
                    icon = Icons.AutoMirrored.Filled.CallMerge,
                    label = stringResource(R.string.action_join),
                    tint = StudioCyan,
                    testTag = "viewport_join_button",
                    onClick = onJoinSelected
                )
                StripOpChip(
                    icon = Icons.Filled.LayersClear,
                    label = stringResource(R.string.action_bool_cut),
                    tint = DangerRed,
                    testTag = "viewport_bool_cut_button",
                    onClick = { onBooleanSelected("subtract") }
                )
                StripOpChip(
                    icon = Icons.Filled.JoinLeft,
                    label = stringResource(R.string.action_bool_union),
                    tint = BlenderOrange,
                    testTag = "viewport_bool_union_button",
                    onClick = { onBooleanSelected("union") }
                )
                StripOpChip(
                    icon = Icons.Filled.JoinInner,
                    label = stringResource(R.string.action_bool_intersect),
                    tint = StudioCyan,
                    testTag = "viewport_bool_intersect_button",
                    onClick = { onBooleanSelected("intersect") }
                )
            } else {
                StripOpChip(
                    icon = Icons.Filled.ContentCut,
                    label = stringResource(R.string.action_bisect),
                    tint = BlenderOrange,
                    testTag = "viewport_slice_button",
                    onClick = onOpenSliceBar
                )
                StripOpChip(
                    icon = Icons.AutoMirrored.Filled.CallSplit,
                    label = stringResource(R.string.action_sep_loose),
                    tint = StudioCyan,
                    testTag = "viewport_loose_parts_button",
                    onClick = onSeparateLooseParts
                )
            }
        }
    }
}

@Composable
private fun StripOpChip(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = TextPrimary
        )
    }
}

/**
 * Interactive Plane Slice / Bisect parameter bar for Object Mode.
 */
@Composable
fun BisectSliceParamBar(
    targetObjectName: String,
    onApplyBisect: (axis: String, offset: Float, fillCap: Boolean, splitIntoTwo: Boolean, clearSide: String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var axis by remember { mutableStateOf("y") }
    var offset by remember { mutableFloatStateOf(0f) }
    var fillCap by remember { mutableStateOf(true) }
    var splitIntoTwo by remember { mutableStateOf(true) }
    var clearSide by remember { mutableStateOf("none") }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.7f)),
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
                    text = "Slice / Bisect: $targetObjectName",
                    style = MaterialTheme.typography.titleSmall,
                    color = StudioCyan
                )
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onDismiss)
                        .testTag("bisect_bar_close"),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Plane",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                listOf(
                    Triple("x", "X", AxisXRed),
                    Triple("y", "Y", AxisYGreen),
                    Triple("z", "Z", AxisZBlue)
                ).forEach { (key, label, accent) ->
                    val selected = axis == key
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { axis = key }
                            .testTag("bisect_axis_$key"),
                        color = if (selected) accent.copy(alpha = 0.24f) else SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (selected) accent else BorderHairline)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) accent else TextSecondary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { fillCap = !fillCap }
                        .testTag("bisect_fill_cap_toggle"),
                    color = if (fillCap) StudioCyanContainer else SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (fillCap) StudioCyan else BorderHairline)
                ) {
                    Text(
                        text = "Fill Cap",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (fillCap) StudioCyan else TextSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { splitIntoTwo = !splitIntoTwo }
                        .testTag("bisect_split_two_toggle"),
                    color = if (splitIntoTwo) BlenderOrangeContainer else SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (splitIntoTwo) BlenderOrange else BorderHairline)
                ) {
                    Text(
                        text = "Split 2",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (splitIntoTwo) BlenderOrange else TextSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Offset",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Slider(
                    value = offset,
                    onValueChange = { offset = (kotlin.math.round(it * 20f) / 20f) },
                    valueRange = -1.5f..1.5f,
                    colors = SliderDefaults.colors(
                        thumbColor = StudioCyan,
                        activeTrackColor = StudioCyan,
                        inactiveTrackColor = BorderHairline
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bisect_offset_slider")
                )
                Text(
                    text = String.format(Locale.US, "%.2f", offset),
                    style = MonoNumericStyle,
                    color = StudioCyan
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!splitIntoTwo) {
                    listOf(
                        "none" to "Both",
                        "negative" to "Keep +",
                        "positive" to "Keep -"
                    ).forEach { (sideKey, label) ->
                        val selected = clearSide == sideKey
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable { clearSide = sideKey },
                            color = if (selected) BlenderOrangeContainer else SurfaceElevated,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, if (selected) BlenderOrange else BorderHairline)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) BlenderOrange else TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = { onApplyBisect(axis, offset, fillCap, splitIntoTwo, clearSide) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlenderOrange,
                        contentColor = ViewportDark
                    ),
                    shape = RoundedCornerShape(9.dp),
                    modifier = Modifier.testTag("bisect_apply_button")
                ) {
                    Icon(Icons.Filled.ContentCut, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Slice", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

