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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PhotoSizeSelectSmall
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AxisConstraint
import com.example.data.TransformTool
import com.example.ui.theme.AxisXRed
import com.example.ui.theme.AxisYGreen
import com.example.ui.theme.AxisZBlue
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.EditOpBarMode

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
    modifier: Modifier = Modifier,
    maxDockHeight: Dp = 460.dp
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = PanelDarkTranslucent,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (isEditMode) StudioCyan.copy(alpha = 0.5f) else BorderHairline
            ),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = maxDockHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Core Transform Tools (work in both Object Mode and Edit Mode!)
                DockToolButton(
                    icon = Icons.Filled.NearMe,
                    label = stringResource(R.string.tool_select),
                    selected = activeTool == TransformTool.SELECT && activeEditOpBar == EditOpBarMode.NONE,
                    testTag = "tool_select_button",
                    onClick = { onSelectTool(TransformTool.SELECT) }
                )
                DockToolButton(
                    icon = Icons.Filled.OpenWith,
                    label = stringResource(R.string.tool_move),
                    selected = activeTool == TransformTool.MOVE,
                    testTag = "tool_move_button",
                    onClick = { onSelectTool(TransformTool.MOVE) }
                )
                DockToolButton(
                    icon = Icons.Filled.Autorenew,
                    label = stringResource(R.string.tool_rotate),
                    selected = activeTool == TransformTool.ROTATE,
                    testTag = "tool_rotate_button",
                    onClick = { onSelectTool(TransformTool.ROTATE) }
                )
                DockToolButton(
                    icon = Icons.Filled.OpenInFull,
                    label = stringResource(R.string.tool_scale),
                    selected = activeTool == TransformTool.SCALE,
                    testTag = "tool_scale_button",
                    onClick = { onSelectTool(TransformTool.SCALE) }
                )

                // Edit Mode Mesh Modeling Tools
                if (isEditMode) {
                    DockDivider()

                    DockUtilityButton(
                        icon = Icons.Filled.Publish,
                        label = stringResource(R.string.tool_extrude),
                        active = activeEditOpBar == EditOpBarMode.EXTRUDE,
                        activeTint = BlenderOrange,
                        activeContainer = BlenderOrangeContainer,
                        defaultTint = StudioCyan,
                        testTag = "edit_tool_extrude",
                        onClick = onExtrudeClick
                    )
                    DockUtilityButton(
                        icon = Icons.Filled.PhotoSizeSelectSmall,
                        label = stringResource(R.string.tool_inset),
                        active = activeEditOpBar == EditOpBarMode.INSET,
                        activeTint = BlenderOrange,
                        activeContainer = BlenderOrangeContainer,
                        defaultTint = StudioCyan,
                        testTag = "edit_tool_inset",
                        onClick = onInsetClick
                    )
                    DockUtilityButton(
                        icon = Icons.Filled.ViewColumn,
                        label = stringResource(R.string.tool_loop_cut),
                        active = activeEditOpBar == EditOpBarMode.LOOP_CUT,
                        activeTint = BlenderOrange,
                        activeContainer = BlenderOrangeContainer,
                        defaultTint = StudioCyan,
                        testTag = "edit_tool_loop_cut",
                        onClick = onLoopCutClick
                    )
                    DockUtilityButton(
                        icon = Icons.Filled.ContentCut,
                        label = stringResource(R.string.tool_knife),
                        active = activeEditOpBar == EditOpBarMode.KNIFE_SPLIT,
                        activeTint = BlenderOrange,
                        activeContainer = BlenderOrangeContainer,
                        defaultTint = StudioCyan,
                        testTag = "edit_tool_knife",
                        onClick = onKnifeClick
                    )
                    DockUtilityButton(
                        icon = Icons.Filled.GridView,
                        label = stringResource(R.string.tool_subdivide),
                        active = false,
                        activeTint = StudioCyan,
                        activeContainer = StudioCyanContainer,
                        defaultTint = TextPrimary,
                        testTag = "edit_tool_subdivide",
                        onClick = onSubdivideClick
                    )
                    DockUtilityButton(
                        icon = Icons.AutoMirrored.Filled.CallSplit,
                        label = stringResource(R.string.tool_separate),
                        active = false,
                        activeTint = StudioCyan,
                        activeContainer = StudioCyanContainer,
                        defaultTint = TextPrimary,
                        testTag = "edit_tool_separate",
                        onClick = onSeparateClick
                    )
                    DockUtilityButton(
                        icon = Icons.AutoMirrored.Filled.CallMerge,
                        label = stringResource(R.string.tool_merge),
                        active = false,
                        activeTint = StudioCyan,
                        activeContainer = StudioCyanContainer,
                        defaultTint = TextPrimary,
                        testTag = "edit_tool_merge",
                        onClick = onMergeClick
                    )
                    DockUtilityButton(
                        icon = Icons.Filled.Compress,
                        label = stringResource(R.string.tool_merge_dist),
                        active = activeEditOpBar == EditOpBarMode.MERGE_BY_DISTANCE,
                        activeTint = BlenderOrange,
                        activeContainer = BlenderOrangeContainer,
                        defaultTint = TextPrimary,
                        testTag = "edit_tool_merge_dist",
                        onClick = onMergeByDistanceClick
                    )
                    DockUtilityButton(
                        icon = Icons.Filled.DeleteOutline,
                        label = stringResource(R.string.tool_delete_elem),
                        active = false,
                        activeTint = DangerRed,
                        activeContainer = SurfaceElevated,
                        defaultTint = DangerRed,
                        testTag = "edit_tool_delete",
                        onClick = onDeleteEditClick
                    )
                }

                DockDivider()

                // Snap-to-Grid Toggle
                DockUtilityButton(
                    icon = Icons.Filled.GridOn,
                    label = stringResource(R.string.tool_snap),
                    active = snapEnabled,
                    activeTint = StudioCyan,
                    activeContainer = StudioCyanContainer,
                    defaultTint = TextSecondary,
                    testTag = "tool_snap_toggle",
                    onClick = onToggleSnap
                )

                // Multi-Select Toggle with Selection Count Badge
                Box(contentAlignment = Alignment.TopEnd) {
                    DockUtilityButton(
                        icon = Icons.Filled.Layers,
                        label = stringResource(R.string.tool_multi_select),
                        active = multiSelectEnabled,
                        activeTint = BlenderOrange,
                        activeContainer = BlenderOrangeContainer,
                        defaultTint = TextSecondary,
                        testTag = "tool_multi_select_toggle",
                        onClick = onToggleMultiSelect
                    )
                    if (selectedCount > 1) {
                        Box(
                            modifier = Modifier
                                .padding(2.dp)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(BlenderOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = selectedCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF14161A)
                            )
                        }
                    }
                }
            }
        }

        // Axis Constraint Pills (visible when Move / Rotate / Scale active)
        AnimatedVisibility(
            visible = activeTool != TransformTool.SELECT,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Surface(
                color = PanelDarkTranslucent,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderHairline),
                tonalElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AxisLockPill(
                        label = "XYZ",
                        selected = axisConstraint == AxisConstraint.ALL,
                        accentColor = BlenderOrange,
                        testTag = "axis_lock_all",
                        onClick = { onSelectAxis(AxisConstraint.ALL) }
                    )
                    AxisLockPill(
                        label = "X",
                        selected = axisConstraint == AxisConstraint.X,
                        accentColor = AxisXRed,
                        testTag = "axis_lock_x",
                        onClick = { onSelectAxis(AxisConstraint.X) }
                    )
                    AxisLockPill(
                        label = "Y",
                        selected = axisConstraint == AxisConstraint.Y,
                        accentColor = AxisYGreen,
                        testTag = "axis_lock_y",
                        onClick = { onSelectAxis(AxisConstraint.Y) }
                    )
                    AxisLockPill(
                        label = "Z",
                        selected = axisConstraint == AxisConstraint.Z,
                        accentColor = AxisZBlue,
                        testTag = "axis_lock_z",
                        onClick = { onSelectAxis(AxisConstraint.Z) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DockDivider() {
    Box(
        modifier = Modifier
            .padding(vertical = 2.dp)
            .width(26.dp)
            .height(1.dp)
            .background(BorderHairline)
    )
}

@Composable
private fun DockToolButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) BlenderOrangeContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) BlenderOrange else TextPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) BlenderOrange else TextSecondary
        )
    }
}

@Composable
private fun DockUtilityButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeTint: Color,
    activeContainer: Color,
    defaultTint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (active) activeContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) activeTint else defaultTint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeTint else TextSecondary
        )
    }
}

@Composable
private fun AxisLockPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 30.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accentColor.copy(alpha = 0.24f) else SurfaceElevated.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accentColor else TextSecondary
        )
    }
}
