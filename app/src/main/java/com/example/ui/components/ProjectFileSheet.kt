package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.PanelDark
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectFileSheet(
    onDismiss: () -> Unit,
    onSavePblend: () -> Unit,
    onLoadPblend: () -> Unit,
    onExportGlb: () -> Unit,
    onExportObj: () -> Unit,
    onExportMp4: () -> Unit,
    onImport3D: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PanelDark,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.file_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )

            Text(
                text = "Local Project (.pblend)",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            FileActionCard(
                icon = Icons.Filled.Save,
                title = stringResource(R.string.action_save_pblend),
                subtitle = "Hierarchy, EditableMesh, PBR materials, lights & camera",
                accent = BlenderOrange,
                testTag = "file_save_pblend_button",
                onClick = onSavePblend
            )

            FileActionCard(
                icon = Icons.Filled.FolderOpen,
                title = stringResource(R.string.action_load_pblend),
                subtitle = "Restore saved MeshForge project via Android Files",
                accent = StudioCyan,
                testTag = "file_load_pblend_button",
                onClick = onLoadPblend
            )

            HorizontalDivider(color = BorderHairline)

            Text(
                text = "Standard 3D Import & Export",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )

            FileActionCard(
                icon = Icons.Filled.ViewInAr,
                title = stringResource(R.string.action_export_glb),
                subtitle = "Industry-standard binary glTF 2.0 with PBR materials & animations",
                accent = BlenderOrange,
                testTag = "file_export_glb_button",
                onClick = onExportGlb
            )

            FileActionCard(
                icon = Icons.Filled.Movie,
                title = stringResource(R.string.action_export_mp4),
                subtitle = "Render deterministic timeline + VFX sequence to 720p/1080p MP4",
                accent = StudioCyan,
                testTag = "file_export_mp4_button",
                onClick = onExportMp4
            )

            FileActionCard(
                icon = Icons.Filled.Download,
                title = stringResource(R.string.action_export_obj),
                subtitle = "Wavefront OBJ geometry mesh export",
                accent = TextPrimary,
                testTag = "file_export_obj_button",
                onClick = onExportObj
            )

            FileActionCard(
                icon = Icons.Filled.UploadFile,
                title = stringResource(R.string.action_import_3d),
                subtitle = "Import external .glb, .gltf, or .obj into editable scene objects",
                accent = StudioCyan,
                testTag = "file_import_3d_button",
                onClick = onImport3D
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FileActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
    }
}
