package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Grid4x4
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ShadingMode
import com.example.data.WorkspaceMode
import com.example.ui.theme.StudioTokens

/**
 * Clean, single-row 46dp floating Obsidian Glass Top Bar:
 * [Object | Edit] | Shading Cycle | Undo Redo ... [+ Add] [● MCP] [⋯]
 */
@Composable
fun StudioTopBar(
    workspaceMode: WorkspaceMode,
    canEnterEditMode: Boolean,
    shadingMode: ShadingMode,
    canUndo: Boolean,
    canRedo: Boolean,
    isFileBusy: Boolean,
    isMcpRunning: Boolean,
    showPerfHud: Boolean,
    isLandscape: Boolean,
    onSelectMode: (WorkspaceMode) -> Unit,
    onCycleShading: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddPrimitiveClick: () -> Unit,
    onMcpStatusClick: () -> Unit,
    onSaveProjectClick: () -> Unit,
    onLoadProjectClick: () -> Unit,
    onImport3DClick: () -> Unit,
    onOpenExportSheetClick: () -> Unit,
    onTogglePerfHud: () -> Unit,
    onToggleOrientation: () -> Unit,
    onToggleZenMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    FloatingGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .height(StudioTokens.TopBarHeight),
        shape = StudioTokens.PillShape,
        borderColor = if (workspaceMode == WorkspaceMode.EDIT) {
            StudioTokens.AccentCyan.copy(alpha = 0.6f)
        } else {
            StudioTokens.SubtleBorder
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Segmented [Object | Edit] Mode Pill
            ModeSegmentedPill(
                workspaceMode = workspaceMode,
                canEnterEditMode = canEnterEditMode,
                onSelectMode = onSelectMode
            )

            // Thin vertical hairline divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(20.dp)
                    .background(StudioTokens.SubtleBorder)
            )

            // Single Shading Cycle Button (Wireframe -> Solid -> Material)
            val shadingIcon = when (shadingMode) {
                ShadingMode.WIREFRAME -> Icons.Filled.Grid4x4
                ShadingMode.SOLID -> Icons.Filled.Circle
                ShadingMode.MATERIAL_PREVIEW -> Icons.Filled.AutoAwesome
            }
            val shadingLabel = when (shadingMode) {
                ShadingMode.WIREFRAME -> stringResource(R.string.shading_wireframe)
                ShadingMode.SOLID -> stringResource(R.string.shading_solid)
                ShadingMode.MATERIAL_PREVIEW -> stringResource(R.string.shading_material)
            }
            TopBarCompactIcon(
                icon = shadingIcon,
                contentDescription = "Shading: $shadingLabel",
                tint = if (shadingMode == ShadingMode.MATERIAL_PREVIEW) StudioTokens.TextHigh else StudioTokens.AccentOrange,
                enabled = true,
                testTag = "top_shading_cycle_button",
                onClick = onCycleShading
            )

            // Undo / Redo
            TopBarCompactIcon(
                icon = Icons.AutoMirrored.Filled.Undo,
                contentDescription = stringResource(R.string.action_undo),
                tint = if (canUndo) StudioTokens.TextHigh else StudioTokens.TextLow.copy(alpha = 0.45f),
                enabled = canUndo,
                testTag = "top_undo_button",
                onClick = onUndo
            )
            TopBarCompactIcon(
                icon = Icons.AutoMirrored.Filled.Redo,
                contentDescription = stringResource(R.string.action_redo),
                tint = if (canRedo) StudioTokens.TextHigh else StudioTokens.TextLow.copy(alpha = 0.45f),
                enabled = canRedo,
                testTag = "top_redo_button",
                onClick = onRedo
            )

            Spacer(modifier = Modifier.weight(1f))

            // Primary Warm Orange [+ Add] Pill
            Surface(
                modifier = Modifier
                    .height(32.dp)
                    .clip(StudioTokens.CapsuleShape)
                    .clickable(onClick = onAddPrimitiveClick)
                    .testTag("top_add_primitive_button"),
                color = StudioTokens.AccentOrange,
                shape = StudioTokens.CapsuleShape
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_add),
                        tint = StudioTokens.OnAccentOrange,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_add),
                        style = StudioTokens.TabularLabel.copy(fontWeight = FontWeight.SemiBold),
                        color = StudioTokens.OnAccentOrange,
                        maxLines = 1
                    )
                }
            }

            // MCP Status Indicator Pill (tap opens MCP tab)
            Surface(
                modifier = Modifier
                    .height(32.dp)
                    .clip(StudioTokens.CapsuleShape)
                    .clickable(onClick = onMcpStatusClick)
                    .testTag("top_mcp_status_chip"),
                color = if (isMcpRunning) StudioTokens.StatusOnlineContainer else StudioTokens.CardSurface,
                shape = StudioTokens.CapsuleShape,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isMcpRunning) StudioTokens.StatusOnline.copy(alpha = 0.55f) else StudioTokens.SubtleBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isMcpRunning) StudioTokens.StatusOnline else StudioTokens.TextLow)
                    )
                    Text(
                        text = "MCP",
                        style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isMcpRunning) StudioTokens.TextHigh else StudioTokens.TextMedium,
                        maxLines = 1
                    )
                }
            }

            // Overflow Menu (⋯) — File I/O, Import/Export, Perf HUD, Rotate, Zen Mode
            Box {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showOverflowMenu = true }
                        .testTag("top_overflow_menu_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isFileBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = StudioTokens.AccentOrange
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MoreHoriz,
                            contentDescription = "Studio Menu",
                            tint = StudioTokens.TextHigh,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showOverflowMenu,
                    onDismissRequest = { showOverflowMenu = false },
                    containerColor = StudioTokens.GlassSurfaceSolid,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    OverflowMenuAction(
                        icon = Icons.Filled.Save,
                        label = stringResource(R.string.action_save_pblend),
                        testTag = "menu_save_pblend",
                        onClick = {
                            showOverflowMenu = false
                            onSaveProjectClick()
                        }
                    )
                    OverflowMenuAction(
                        icon = Icons.Filled.FolderOpen,
                        label = stringResource(R.string.action_load_pblend),
                        testTag = "menu_load_pblend",
                        onClick = {
                            showOverflowMenu = false
                            onLoadProjectClick()
                        }
                    )
                    OverflowMenuAction(
                        icon = Icons.Filled.UploadFile,
                        label = "Import 3D Model",
                        testTag = "menu_import_3d",
                        onClick = {
                            showOverflowMenu = false
                            onImport3DClick()
                        }
                    )
                    OverflowMenuAction(
                        icon = Icons.Filled.FolderOpen,
                        label = "Export Scene (GLB / OBJ / MP4)",
                        testTag = "menu_export_sheet",
                        onClick = {
                            showOverflowMenu = false
                            onOpenExportSheetClick()
                        }
                    )

                    HorizontalDivider(color = StudioTokens.SubtleBorder, modifier = Modifier.padding(vertical = 4.dp))

                    OverflowMenuAction(
                        icon = Icons.Filled.Speed,
                        label = if (showPerfHud) "Hide Performance HUD" else "Show Performance HUD",
                        tint = if (showPerfHud) StudioTokens.AccentOrange else StudioTokens.TextMedium,
                        testTag = "menu_toggle_perf_hud",
                        onClick = {
                            showOverflowMenu = false
                            onTogglePerfHud()
                        }
                    )
                    OverflowMenuAction(
                        icon = Icons.Filled.ScreenRotation,
                        label = if (isLandscape) "Switch to Portrait" else "Switch to Landscape",
                        testTag = "menu_rotate_screen",
                        onClick = {
                            showOverflowMenu = false
                            onToggleOrientation()
                        }
                    )
                    OverflowMenuAction(
                        icon = Icons.Filled.Fullscreen,
                        label = "Zen / Focus Mode",
                        tint = StudioTokens.AccentCyan,
                        testTag = "menu_zen_mode",
                        onClick = {
                            showOverflowMenu = false
                            onToggleZenMode()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentedPill(
    workspaceMode: WorkspaceMode,
    canEnterEditMode: Boolean,
    onSelectMode: (WorkspaceMode) -> Unit
) {
    val isObject = workspaceMode == WorkspaceMode.OBJECT
    val isEdit = workspaceMode == WorkspaceMode.EDIT

    Row(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(StudioTokens.CardSurface)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isObject) StudioTokens.AccentOrange else Color.Transparent)
                .clickable { onSelectMode(WorkspaceMode.OBJECT) }
                .padding(horizontal = 10.dp)
                .testTag("mode_object_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.mode_object),
                style = StudioTokens.TabularLabel.copy(fontWeight = FontWeight.SemiBold),
                color = if (isObject) StudioTokens.OnAccentOrange else StudioTokens.TextMedium,
                maxLines = 1
            )
        }

        Box(
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(if (isEdit) StudioTokens.AccentCyan else Color.Transparent)
                .clickable { onSelectMode(WorkspaceMode.EDIT) }
                .padding(horizontal = 10.dp)
                .testTag("mode_edit_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.mode_edit),
                style = StudioTokens.TabularLabel.copy(fontWeight = FontWeight.SemiBold),
                color = when {
                    isEdit -> StudioTokens.ViewportBackground
                    canEnterEditMode -> StudioTokens.TextHigh
                    else -> StudioTokens.TextLow
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TopBarCompactIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun OverflowMenuAction(
    icon: ImageVector,
    label: String,
    testTag: String,
    onClick: () -> Unit,
    tint: Color = StudioTokens.TextMedium
) {
    DropdownMenuItem(
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        },
        text = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = StudioTokens.TextHigh
            )
        },
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    )
}

/**
 * Minimal exit pill displayed in the top-right corner when Zen / Focus Mode is active.
 */
@Composable
fun ZenModeExitPill(
    onExitZenMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingGlassSurface(
        modifier = modifier
            .statusBarsPadding()
            .padding(12.dp)
            .clip(StudioTokens.CapsuleShape)
            .clickable(onClick = onExitZenMode)
            .testTag("zen_mode_exit_button"),
        shape = StudioTokens.CapsuleShape,
        borderColor = StudioTokens.AccentOrange.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Visibility,
                contentDescription = "Exit Zen Mode",
                tint = StudioTokens.AccentOrange,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Show UI",
                style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.SemiBold),
                color = StudioTokens.TextHigh
            )
        }
    }
}
