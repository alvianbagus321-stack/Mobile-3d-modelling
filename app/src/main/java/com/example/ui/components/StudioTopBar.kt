package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShadingMode
import com.example.data.WorkspaceMode
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BlenderOrangeOnContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark

@Composable
fun StudioTopBar(
    workspaceMode: WorkspaceMode,
    canEnterEditMode: Boolean,
    shadingMode: ShadingMode,
    canUndo: Boolean,
    canRedo: Boolean,
    undoCount: Int,
    isFileBusy: Boolean,
    isMcpRunning: Boolean,
    onSelectMode: (WorkspaceMode) -> Unit,
    onSelectShading: (ShadingMode) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onFileMenuClick: () -> Unit,
    onMcpStatusClick: () -> Unit,
    onAddPrimitiveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (workspaceMode == WorkspaceMode.EDIT) StudioCyan.copy(alpha = 0.65f) else BorderHairline
        ),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Active Mode Switcher (Object <-> Edit)
            ModeSwitcherCluster(
                workspaceMode = workspaceMode,
                canEnterEditMode = canEnterEditMode,
                onSelectMode = onSelectMode
            )

            HeaderVerticalDivider()

            // Shading Mode Segmented Toggle (Wireframe / Solid / Material)
            ShadingSwitcherCluster(
                shadingMode = shadingMode,
                onSelectShading = onSelectShading
            )

            HeaderVerticalDivider()

            // Undo / Redo (50-step SceneCommandBus History)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TopIconAction(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = stringResource(R.string.action_undo),
                    enabled = canUndo,
                    badgeCount = if (undoCount > 0) undoCount else null,
                    testTag = "top_undo_button",
                    onClick = onUndo
                )
                TopIconAction(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    contentDescription = stringResource(R.string.action_redo),
                    enabled = canRedo,
                    badgeCount = null,
                    testTag = "top_redo_button",
                    onClick = onRedo
                )
            }

            HeaderVerticalDivider()

            // Project & 3D File I/O (SAF .pblend / .glb / .obj)
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isFileBusy, onClick = onFileMenuClick)
                    .testTag("top_file_menu_button"),
                color = SurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (isFileBusy) StudioCyan.copy(alpha = 0.7f) else BorderHairline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isFileBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = StudioCyan
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.FolderOpen,
                            contentDescription = stringResource(R.string.action_file_io),
                            tint = StudioCyan,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.action_file_io),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            }

            // Live Embedded MCP Server Status Indicator (Green = ON, Gray = OFF)
            val mcpGreen = Color(0xFF22C55E)
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onMcpStatusClick)
                    .testTag("top_mcp_status_chip"),
                color = if (isMcpRunning) Color(0xFF132A1C) else SurfaceElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(
                    1.dp,
                    if (isMcpRunning) mcpGreen.copy(alpha = 0.65f) else BorderHairline
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isMcpRunning) mcpGreen else TextMuted)
                    )
                    Text(
                        text = stringResource(if (isMcpRunning) R.string.mcp_status_on else R.string.mcp_status_off),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isMcpRunning) mcpGreen else TextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.width(2.dp))

            // Primary Add Primitive & Light CTA
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .clickable(onClick = onAddPrimitiveClick)
                    .testTag("top_add_primitive_button"),
                color = BlenderOrange,
                shape = RoundedCornerShape(9.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_add),
                        tint = ViewportDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_add),
                        style = MaterialTheme.typography.labelLarge,
                        color = ViewportDark
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSwitcherCluster(
    workspaceMode: WorkspaceMode,
    canEnterEditMode: Boolean,
    onSelectMode: (WorkspaceMode) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(SurfaceElevated)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val isObject = workspaceMode == WorkspaceMode.OBJECT
        val isEdit = workspaceMode == WorkspaceMode.EDIT

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (isObject) BlenderOrangeContainer else SurfaceElevated)
                .clickable { onSelectMode(WorkspaceMode.OBJECT) }
                .padding(horizontal = 9.dp, vertical = 6.dp)
                .testTag("mode_object_button")
        ) {
            Text(
                text = stringResource(R.string.mode_object),
                style = MaterialTheme.typography.labelLarge,
                color = if (isObject) BlenderOrangeOnContainer else TextSecondary
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (isEdit) StudioCyanContainer else SurfaceElevated)
                .clickable { onSelectMode(WorkspaceMode.EDIT) }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("mode_edit_button")
        ) {
            Text(
                text = stringResource(R.string.mode_edit),
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    isEdit -> StudioCyan
                    canEnterEditMode -> TextPrimary
                    else -> TextMuted
                }
            )
        }
    }
}

@Composable
private fun ShadingSwitcherCluster(
    shadingMode: ShadingMode,
    onSelectShading: (ShadingMode) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(SurfaceElevated)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        ShadingSegmentItem(
            icon = Icons.Filled.Grid4x4,
            contentDescription = stringResource(R.string.shading_wireframe),
            selected = shadingMode == ShadingMode.WIREFRAME,
            testTag = "shading_wireframe_button",
            onClick = { onSelectShading(ShadingMode.WIREFRAME) }
        )
        ShadingSegmentItem(
            icon = Icons.Filled.Circle,
            contentDescription = stringResource(R.string.shading_solid),
            selected = shadingMode == ShadingMode.SOLID,
            testTag = "shading_solid_button",
            onClick = { onSelectShading(ShadingMode.SOLID) }
        )
        ShadingSegmentItem(
            icon = Icons.Filled.AutoAwesome,
            contentDescription = stringResource(R.string.shading_material),
            selected = shadingMode == ShadingMode.MATERIAL_PREVIEW,
            testTag = "shading_material_button",
            onClick = { onSelectShading(ShadingMode.MATERIAL_PREVIEW) }
        )
    }
}

@Composable
private fun ShadingSegmentItem(
    icon: ImageVector,
    contentDescription: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) BlenderOrangeContainer else SurfaceElevated)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (selected) BlenderOrange else TextSecondary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun TopIconAction(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    badgeCount: Int?,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) TextPrimary else TextMuted.copy(alpha = 0.42f),
            modifier = Modifier.size(19.dp)
        )
        if (badgeCount != null && badgeCount > 0) {
            Text(
                text = badgeCount.toString(),
                style = MonoMicroStyle,
                color = BlenderOrange,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp)
            )
        }
    }
}

@Composable
private fun HeaderVerticalDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(20.dp)
            .background(BorderHairline)
    )
}
