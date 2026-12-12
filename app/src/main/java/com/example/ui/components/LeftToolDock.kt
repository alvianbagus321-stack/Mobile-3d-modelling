package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PhotoSizeSelectSmall
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AxisConstraint
import com.example.data.TransformTool
import com.example.ui.theme.StudioTokens
import com.example.viewmodel.EditOpBarMode

/**
 * Slim 48dp floating vertical left tool rail containing strictly 5 primary icons per mode:
 * - Object Mode: Select, Move, Rotate, Scale, Snap (+ compact Axis Lock pill when transforming)
 * - Edit Mode: Select, Extrude, Inset, Loop Cut, More (pop-out menu for Knife/Subdiv/Merge/Separate/Delete/Transform)
 */
@Composable
fun LeftToolDock(
    isEditMode: Boolean,
    activeTool: TransformTool,
    activeEditOpBar: EditOpBarMode,
    axisConstraint: AxisConstraint,
    snapEnabled: Boolean,
    multiSelectEnabled: Boolean,
    selectedCount: Int,
    onSelectTool: (TransformTool) -> Unit,
    onSelectAxis: (AxisConstraint) -> Unit,
    onToggleSnap: () -> Unit,
    onToggleMultiSelect: () -> Unit,
    onExtrudeClick: () -> Unit,
    onInsetClick: () -> Unit,
    onSubdivideClick: () -> Unit,
    onLoopCutClick: () -> Unit,
    onKnifeClick: () -> Unit,
    onSeparateClick: () -> Unit,
    onMergeClick: () -> Unit,
    onMergeByDistanceClick: () -> Unit,
    onDeleteEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMoreEditMenu by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FloatingGlassSurface(
            modifier = Modifier.width(StudioTokens.LeftToolRailWidth),
            shape = StudioTokens.PillShape,
            borderColor = if (isEditMode) StudioTokens.AccentCyan.copy(alpha = 0.55f) else StudioTokens.SubtleBorder
        ) {
            Column(
                modifier = Modifier.padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (!isEditMode) {
                    // Object Mode: 5 clean core icons
                    RailIconButton(
                        icon = Icons.Filled.NearMe,
                        contentDescription = stringResource(R.string.tool_select),
                        selected = activeTool == TransformTool.SELECT,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "tool_select_button",
                        onClick = { onSelectTool(TransformTool.SELECT) }
                    )
                    RailIconButton(
                        icon = Icons.Filled.OpenWith,
                        contentDescription = stringResource(R.string.tool_move),
                        selected = activeTool == TransformTool.MOVE,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "tool_move_button",
                        onClick = { onSelectTool(TransformTool.MOVE) }
                    )
                    RailIconButton(
                        icon = Icons.Filled.Autorenew,
                        contentDescription = stringResource(R.string.tool_rotate),
                        selected = activeTool == TransformTool.ROTATE,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "tool_rotate_button",
                        onClick = { onSelectTool(TransformTool.ROTATE) }
                    )
                    RailIconButton(
                        icon = Icons.Filled.OpenInFull,
                        contentDescription = stringResource(R.string.tool_scale),
                        selected = activeTool == TransformTool.SCALE,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "tool_scale_button",
                        onClick = { onSelectTool(TransformTool.SCALE) }
                    )
                    RailIconButton(
                        icon = Icons.Filled.GridOn,
                        contentDescription = stringResource(R.string.tool_snap),
                        selected = snapEnabled,
                        activeBg = StudioTokens.AccentCyanContainer,
                        activeTint = StudioTokens.AccentCyan,
                        testTag = "tool_snap_toggle",
                        onClick = onToggleSnap
                    )
                } else {
                    // Edit Mode: 5 clean modeling icons (Select, Extrude, Inset, Loop Cut, More)
                    RailIconButton(
                        icon = Icons.Filled.NearMe,
                        contentDescription = stringResource(R.string.tool_select),
                        selected = activeTool == TransformTool.SELECT && activeEditOpBar == EditOpBarMode.NONE,
                        activeBg = StudioTokens.AccentCyan,
                        activeTint = StudioTokens.ViewportBackground,
                        testTag = "tool_select_button",
                        onClick = { onSelectTool(TransformTool.SELECT) }
                    )
                    RailIconButton(
                        icon = Icons.Filled.Publish,
                        contentDescription = stringResource(R.string.tool_extrude),
                        selected = activeEditOpBar == EditOpBarMode.EXTRUDE,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "edit_tool_extrude",
                        onClick = onExtrudeClick
                    )
                    RailIconButton(
                        icon = Icons.Filled.PhotoSizeSelectSmall,
                        contentDescription = stringResource(R.string.tool_inset),
                        selected = activeEditOpBar == EditOpBarMode.INSET,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "edit_tool_inset",
                        onClick = onInsetClick
                    )
                    RailIconButton(
                        icon = Icons.Filled.ViewColumn,
                        contentDescription = stringResource(R.string.tool_loop_cut),
                        selected = activeEditOpBar == EditOpBarMode.LOOP_CUT,
                        activeBg = StudioTokens.AccentOrange,
                        activeTint = StudioTokens.OnAccentOrange,
                        testTag = "edit_tool_loop_cut",
                        onClick = onLoopCutClick
                    )

                    Box {
                        val moreActive = activeEditOpBar == EditOpBarMode.KNIFE_SPLIT ||
                            activeEditOpBar == EditOpBarMode.MERGE_BY_DISTANCE ||
                            activeTool != TransformTool.SELECT
                        RailIconButton(
                            icon = Icons.Filled.MoreHoriz,
                            contentDescription = "More Edit Tools",
                            selected = moreActive,
                            activeBg = StudioTokens.AccentCyanContainer,
                            activeTint = StudioTokens.AccentCyan,
                            testTag = "edit_tool_more",
                            onClick = { showMoreEditMenu = true }
                        )

                        DropdownMenu(
                            expanded = showMoreEditMenu,
                            onDismissRequest = { showMoreEditMenu = false },
                            containerColor = StudioTokens.GlassSurfaceSolid,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            EditMoreMenuItem(
                                icon = Icons.Filled.OpenWith,
                                label = "Move Selection",
                                active = activeTool == TransformTool.MOVE,
                                testTag = "edit_more_move",
                                onClick = {
                                    showMoreEditMenu = false
                                    onSelectTool(TransformTool.MOVE)
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.Filled.Autorenew,
                                label = "Rotate Selection",
                                active = activeTool == TransformTool.ROTATE,
                                testTag = "edit_more_rotate",
                                onClick = {
                                    showMoreEditMenu = false
                                    onSelectTool(TransformTool.ROTATE)
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.Filled.OpenInFull,
                                label = "Scale Selection",
                                active = activeTool == TransformTool.SCALE,
                                testTag = "edit_more_scale",
                                onClick = {
                                    showMoreEditMenu = false
                                    onSelectTool(TransformTool.SCALE)
                                }
                            )
                            HorizontalDivider(color = StudioTokens.SubtleBorder, modifier = Modifier.padding(vertical = 3.dp))
                            EditMoreMenuItem(
                                icon = Icons.Filled.GridView,
                                label = "Subdivide",
                                testTag = "edit_tool_subdivide",
                                onClick = {
                                    showMoreEditMenu = false
                                    onSubdivideClick()
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.Filled.ContentCut,
                                label = "Knife Split",
                                active = activeEditOpBar == EditOpBarMode.KNIFE_SPLIT,
                                testTag = "edit_tool_knife",
                                onClick = {
                                    showMoreEditMenu = false
                                    onKnifeClick()
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.AutoMirrored.Filled.CallSplit,
                                label = "Separate Selection",
                                testTag = "edit_tool_separate",
                                onClick = {
                                    showMoreEditMenu = false
                                    onSeparateClick()
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.AutoMirrored.Filled.CallMerge,
                                label = "Merge Elements",
                                testTag = "edit_tool_merge",
                                onClick = {
                                    showMoreEditMenu = false
                                    onMergeClick()
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.Filled.Compress,
                                label = "Merge by Distance",
                                active = activeEditOpBar == EditOpBarMode.MERGE_BY_DISTANCE,
                                testTag = "edit_tool_merge_dist",
                                onClick = {
                                    showMoreEditMenu = false
                                    onMergeByDistanceClick()
                                }
                            )
                            HorizontalDivider(color = StudioTokens.SubtleBorder, modifier = Modifier.padding(vertical = 3.dp))
                            EditMoreMenuItem(
                                icon = Icons.Filled.Layers,
                                label = if (multiSelectEnabled) "Multi-Select: ON ($selectedCount)" else "Multi-Select: OFF",
                                active = multiSelectEnabled,
                                testTag = "edit_more_multi_select",
                                onClick = {
                                    showMoreEditMenu = false
                                    onToggleMultiSelect()
                                }
                            )
                            EditMoreMenuItem(
                                icon = Icons.Filled.DeleteOutline,
                                label = "Delete Element",
                                tint = StudioTokens.StatusError,
                                testTag = "edit_tool_delete",
                                onClick = {
                                    showMoreEditMenu = false
                                    onDeleteEditClick()
                                }
                            )
                        }
                    }
                }
            }
        }

        // Dedicated 1-tap Multi-Select pill visible in BOTH Object Mode and Edit Mode
        Surface(
            modifier = Modifier
                .width(StudioTokens.LeftToolRailWidth)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleMultiSelect)
                .testTag("tool_multi_select_toggle"),
            color = if (multiSelectEnabled) StudioTokens.AccentCyanContainer else StudioTokens.GlassSurface,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.dp,
                if (multiSelectEnabled) StudioTokens.AccentCyan else StudioTokens.SubtleBorder
            )
        ) {
            Column(
                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Layers,
                    contentDescription = "Multi-Select",
                    tint = if (multiSelectEnabled) StudioTokens.AccentCyan else StudioTokens.TextMedium,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (multiSelectEnabled) "M+$selectedCount" else "Multi",
                    style = StudioTokens.TabularCompact,
                    color = if (multiSelectEnabled) StudioTokens.AccentCyan else StudioTokens.TextLow,
                    maxLines = 1
                )
            }
        }

        // Compact Axis Constraint pill appears only when Move / Rotate / Scale is active
        AnimatedVisibility(
            visible = activeTool != TransformTool.SELECT,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            FloatingGlassSurface(
                modifier = Modifier.width(StudioTokens.LeftToolRailWidth),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    AxisMiniChip(
                        label = "XYZ",
                        selected = axisConstraint == AxisConstraint.ALL,
                        accent = StudioTokens.AccentOrange,
                        testTag = "axis_lock_all",
                        onClick = { onSelectAxis(AxisConstraint.ALL) }
                    )
                    AxisMiniChip(
                        label = "X",
                        selected = axisConstraint == AxisConstraint.X,
                        accent = StudioTokens.AxisX,
                        testTag = "axis_lock_x",
                        onClick = { onSelectAxis(AxisConstraint.X) }
                    )
                    AxisMiniChip(
                        label = "Y",
                        selected = axisConstraint == AxisConstraint.Y,
                        accent = StudioTokens.AxisY,
                        testTag = "axis_lock_y",
                        onClick = { onSelectAxis(AxisConstraint.Y) }
                    )
                    AxisMiniChip(
                        label = "Z",
                        selected = axisConstraint == AxisConstraint.Z,
                        accent = StudioTokens.AxisZ,
                        testTag = "axis_lock_z",
                        onClick = { onSelectAxis(AxisConstraint.Z) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RailIconButton(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    activeBg: Color,
    activeTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) activeBg else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) activeTint else StudioTokens.TextMedium,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun EditMoreMenuItem(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    active: Boolean = false,
    tint: Color? = null
) {
    val resolvedTint = tint ?: if (active) StudioTokens.AccentOrange else StudioTokens.TextMedium
    DropdownMenuItem(
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier.size(17.dp)
            )
        },
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = tint ?: if (active) StudioTokens.AccentOrange else StudioTokens.TextHigh
            )
        },
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun AxisMiniChip(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = StudioTokens.TabularCompact,
            color = if (selected) accent else StudioTokens.TextLow
        )
    }
}
