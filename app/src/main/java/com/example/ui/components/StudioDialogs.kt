package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SceneObject
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.PanelDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark

@Composable
fun RenameObjectDialog(
    target: SceneObject,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var nameInput by remember(target.id) { mutableStateOf(target.name) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelDark,
        title = {
            Text(
                text = stringResource(R.string.rename_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        },
        text = {
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                singleLine = true,
                label = { Text(stringResource(R.string.rename_label)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BlenderOrange,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = BlenderOrange,
                    focusedLabelColor = BlenderOrange,
                    unfocusedLabelColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rename_object_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(nameInput.trim()) },
                enabled = nameInput.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlenderOrange,
                    contentColor = ViewportDark
                ),
                modifier = Modifier.testTag("rename_confirm_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = TextSecondary)
            }
        }
    )
}

@Composable
fun ParentPickerDialog(
    target: SceneObject,
    allObjects: List<SceneObject>,
    onDismiss: () -> Unit,
    onSelectParent: (String?) -> Unit
) {
    // Filter out self and descendants to prevent cyclic hierarchy
    val validParents = remember(target, allObjects) {
        val byId = allObjects.associateBy { it.id }
        fun isDescendantOfTarget(candidateId: String): Boolean {
            var cursor = byId[candidateId]?.parentId
            while (cursor != null) {
                if (cursor == target.id) return true
                cursor = byId[cursor]?.parentId
            }
            return false
        }
        allObjects.filter { it.id != target.id && !isDescendantOfTarget(it.id) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelDark,
        title = {
            Text(
                text = "${stringResource(R.string.parent_dialog_title)}: ${target.name}",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    ParentCandidateRow(
                        label = stringResource(R.string.parent_scene_root),
                        selected = target.parentId == null,
                        testTag = "parent_option_root",
                        onClick = { onSelectParent(null) }
                    )
                }
                items(validParents, key = { it.id }) { candidate ->
                    ParentCandidateRow(
                        label = "${candidate.name} (${candidate.primitiveType.displayName})",
                        selected = target.parentId == candidate.id,
                        testTag = "parent_option_${candidate.id}",
                        onClick = { onSelectParent(candidate.id) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = TextSecondary)
            }
        }
    )
}

@Composable
private fun ParentCandidateRow(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) SurfaceElevated else PanelDark,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (selected) BlenderOrange else BorderHairline)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) BlenderOrange else TextPrimary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
