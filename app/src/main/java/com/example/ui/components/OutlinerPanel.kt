package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.JoinInner
import androidx.compose.material.icons.filled.JoinLeft
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PrimitiveType
import com.example.data.SceneObject
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PanelDark
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private data class OutlinerTreeNode(
    val obj: SceneObject,
    val depth: Int,
    val hasChildren: Boolean
)

@Composable
fun OutlinerPanel(
    objects: List<SceneObject>,
    selectedIds: List<String>,
    activeObjectId: String?,
    onSelectObject: (String) -> Unit,
    onToggleVisibility: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onRequestRename: (SceneObject) -> Unit,
    onDuplicate: (List<String>) -> Unit,
    onDelete: (List<String>) -> Unit,
    onRequestParent: (SceneObject) -> Unit,
    onClearParent: (String) -> Unit,
    onGroupSelected: () -> Unit,
    onJoinSelected: () -> Unit,
    onBooleanSelected: (String) -> Unit,
    onOpenSliceBar: () -> Unit,
    onSeparateLooseParts: () -> Unit,
    onAddLight: (PrimitiveType) -> Unit,
    modifier: Modifier = Modifier
) {
    val collapsedParents = remember { mutableStateMapOf<String, Boolean>() }
    val selectedMeshCount = remember(objects, selectedIds) {
        objects.count { it.id in selectedIds && it.primitiveType.isMesh }
    }

    val flattenedNodes = remember(objects, collapsedParents.toMap()) {
        val childrenByParent = objects.groupBy { it.parentId }
        val knownIds = objects.map { it.id }.toSet()
        val roots = objects.filter { it.parentId == null || it.parentId !in knownIds }

        buildList {
            fun visit(node: SceneObject, depth: Int) {
                val children = childrenByParent[node.id].orEmpty()
                add(OutlinerTreeNode(node, depth, children.isNotEmpty()))
                if (children.isNotEmpty() && collapsedParents[node.id] != true) {
                    children.forEach { child -> visit(child, depth + 1) }
                }
            }
            roots.forEach { root -> visit(root, 0) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Outliner Quick Action Bar (Join / Boolean / Slice / Group / Duplicate / Delete + Quick Lights)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hasSelection = selectedIds.isNotEmpty()
            if (selectedMeshCount >= 2) {
                OutlinerActionChip(
                    icon = Icons.AutoMirrored.Filled.CallMerge,
                    label = stringResource(R.string.action_join),
                    enabled = true,
                    tint = StudioCyan,
                    testTag = "outliner_join_button",
                    onClick = onJoinSelected
                )
                OutlinerActionChip(
                    icon = Icons.Filled.LayersClear,
                    label = stringResource(R.string.action_bool_cut),
                    enabled = true,
                    tint = DangerRed,
                    testTag = "outliner_bool_cut_button",
                    onClick = { onBooleanSelected("subtract") }
                )
                OutlinerActionChip(
                    icon = Icons.Filled.JoinLeft,
                    label = stringResource(R.string.action_bool_union),
                    enabled = true,
                    tint = BlenderOrange,
                    testTag = "outliner_bool_union_button",
                    onClick = { onBooleanSelected("union") }
                )
                OutlinerActionChip(
                    icon = Icons.Filled.JoinInner,
                    label = stringResource(R.string.action_bool_intersect),
                    enabled = true,
                    tint = StudioCyan,
                    testTag = "outliner_bool_intersect_button",
                    onClick = { onBooleanSelected("intersect") }
                )
            } else if (selectedMeshCount == 1) {
                OutlinerActionChip(
                    icon = Icons.Filled.ContentCut,
                    label = stringResource(R.string.action_bisect),
                    enabled = true,
                    tint = BlenderOrange,
                    testTag = "outliner_slice_button",
                    onClick = onOpenSliceBar
                )
                OutlinerActionChip(
                    icon = Icons.AutoMirrored.Filled.CallSplit,
                    label = stringResource(R.string.action_sep_loose),
                    enabled = true,
                    tint = StudioCyan,
                    testTag = "outliner_loose_parts_button",
                    onClick = onSeparateLooseParts
                )
            }
            OutlinerActionChip(
                icon = Icons.Filled.AccountTree,
                label = stringResource(R.string.action_group),
                enabled = hasSelection,
                tint = StudioCyan,
                testTag = "outliner_group_button",
                onClick = onGroupSelected
            )
            OutlinerActionChip(
                icon = Icons.Filled.ContentCopy,
                label = stringResource(R.string.action_duplicate),
                enabled = hasSelection,
                tint = TextPrimary,
                testTag = "outliner_duplicate_button",
                onClick = { onDuplicate(selectedIds) }
            )
            OutlinerActionChip(
                icon = Icons.Filled.Delete,
                label = stringResource(R.string.action_delete),
                enabled = hasSelection,
                tint = DangerRed,
                testTag = "outliner_delete_button",
                onClick = { onDelete(selectedIds) }
            )
            OutlinerActionChip(
                icon = Icons.Filled.WbSunny,
                label = stringResource(R.string.action_add_sun_light),
                enabled = true,
                tint = Color(0xFFFACC15),
                testTag = "outliner_add_sun_light",
                onClick = { onAddLight(PrimitiveType.DIRECTIONAL_LIGHT) }
            )
            OutlinerActionChip(
                icon = Icons.Filled.Lightbulb,
                label = stringResource(R.string.action_add_point_light),
                enabled = true,
                tint = Color(0xFFFACC15),
                testTag = "outliner_add_point_light",
                onClick = { onAddLight(PrimitiveType.POINT_LIGHT) }
            )
            Text(
                text = "${objects.size} items",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        if (flattenedNodes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.outliner_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = stringResource(R.string.outliner_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("outliner_list"),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(flattenedNodes, key = { it.obj.id }) { node ->
                    val isSelected = node.obj.id in selectedIds
                    val isActive = node.obj.id == activeObjectId
                    val isCollapsed = collapsedParents[node.obj.id] == true

                    OutlinerRow(
                        node = node,
                        isSelected = isSelected,
                        isActive = isActive,
                        isCollapsed = isCollapsed,
                        onToggleExpand = {
                            collapsedParents[node.obj.id] = !isCollapsed
                        },
                        onSelect = { onSelectObject(node.obj.id) },
                        onToggleVisibility = { onToggleVisibility(node.obj.id, !node.obj.visible) },
                        onToggleLock = { onToggleLock(node.obj.id, !node.obj.locked) },
                        onRename = { onRequestRename(node.obj) },
                        onDuplicate = { onDuplicate(listOf(node.obj.id)) },
                        onSetParent = { onRequestParent(node.obj) },
                        onClearParent = { onClearParent(node.obj.id) },
                        onDelete = { onDelete(listOf(node.obj.id)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OutlinerRow(
    node: OutlinerTreeNode,
    isSelected: Boolean,
    isActive: Boolean,
    isCollapsed: Boolean,
    onToggleExpand: () -> Unit,
    onSelect: () -> Unit,
    onToggleVisibility: () -> Unit,
    onToggleLock: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onSetParent: () -> Unit,
    onClearParent: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val rowBg = when {
        isActive -> BlenderOrangeContainer.copy(alpha = 0.72f)
        isSelected -> BlenderOrangeContainer.copy(alpha = 0.36f)
        else -> SurfaceElevated.copy(alpha = 0.65f)
    }

    val borderColor = when {
        isActive -> BlenderOrange
        isSelected -> BlenderOrange.copy(alpha = 0.45f)
        else -> Color.Transparent
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .testTag("outliner_item_${node.obj.id}"),
        color = rowBg,
        shape = RoundedCornerShape(10.dp),
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(start = (8 + node.depth * 16).dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (node.hasChildren) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleExpand),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCollapsed) {
                            Icons.Filled.KeyboardArrowRight
                        } else {
                            Icons.Filled.KeyboardArrowDown
                        },
                        contentDescription = "Expand or collapse children",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else if (node.depth > 0) {
                Spacer(modifier = Modifier.width(12.dp))
            }

            Icon(
                imageVector = if (node.obj.primitiveType == PrimitiveType.GROUP) {
                    Icons.Filled.Folder
                } else {
                    primitiveIconFor(node.obj.primitiveType)
                },
                contentDescription = node.obj.primitiveType.displayName,
                tint = when {
                    !node.obj.visible -> TextMuted
                    isActive -> BlenderOrange
                    node.obj.primitiveType == PrimitiveType.FLUID_DOMAIN || node.obj.primitiveType == PrimitiveType.FLUID_INFLOW -> StudioCyan
                    node.obj.primitiveType == PrimitiveType.FLUID_OUTFLOW -> DangerRed
                    node.obj.primitiveType == PrimitiveType.FORCE_FIELD -> Color(0xFFC084FC)
                    node.obj.primitiveType.isParticleEmitter -> BlenderOrange
                    node.obj.primitiveType.isLight -> Color(0xFFFACC15)
                    node.obj.primitiveType == PrimitiveType.GROUP || node.obj.primitiveType == PrimitiveType.JOINT -> StudioCyan
                    else -> TextSecondary
                },
                modifier = Modifier.size(17.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = node.obj.name,
                style = MaterialTheme.typography.bodyMedium,
                color = if (node.obj.visible) TextPrimary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            val simBadge = when {
                node.obj.fluid != null -> "FL" to StudioCyan
                node.obj.cloth != null -> "CL" to Color(0xFFA78BFA)
                node.obj.physics != null -> "RB" to BlenderOrange
                node.obj.forceField != null -> "FF" to Color(0xFFC084FC)
                else -> null
            }
            if (simBadge != null) {
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(simBadge.second.copy(alpha = 0.16f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = simBadge.first,
                        style = MaterialTheme.typography.labelSmall,
                        color = simBadge.second
                    )
                }
            }

            // Hide / Show Toggle
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onToggleVisibility)
                    .testTag("outliner_vis_${node.obj.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (node.obj.visible) {
                        Icons.Filled.Visibility
                    } else {
                        Icons.Filled.VisibilityOff
                    },
                    contentDescription = stringResource(R.string.cd_visibility_toggle),
                    tint = if (node.obj.visible) TextSecondary else TextMuted,
                    modifier = Modifier.size(17.dp)
                )
            }

            // Lock / Unlock Toggle
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onToggleLock)
                    .testTag("outliner_lock_${node.obj.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (node.obj.locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = stringResource(R.string.cd_lock_toggle),
                    tint = if (node.obj.locked) BlenderOrange else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Overflow Context Menu
            Box {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable { menuExpanded = true }
                        .testTag("outliner_menu_${node.obj.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_object_menu),
                        tint = TextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = PanelDark
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_rename), color = TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.DriveFileRenameOutline, null, tint = TextSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_duplicate), color = TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.ContentCopy, null, tint = TextSecondary)
                        },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_parent), color = TextPrimary) },
                        leadingIcon = {
                            Icon(Icons.Filled.Link, null, tint = StudioCyan)
                        },
                        onClick = {
                            menuExpanded = false
                            onSetParent()
                        }
                    )
                    if (node.obj.parentId != null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_unparent), color = TextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Filled.LinkOff, null, tint = TextSecondary)
                            },
                            onClick = {
                                menuExpanded = false
                                onClearParent()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete), color = DangerRed) },
                        leadingIcon = {
                            Icon(Icons.Filled.Delete, null, tint = DangerRed)
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun OutlinerActionChip(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        color = SurfaceElevated.copy(alpha = if (enabled) 1f else 0.45f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, BorderHairline.copy(alpha = if (enabled) 1f else 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) tint else TextMuted,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) TextPrimary else TextMuted
            )
        }
    }
}
