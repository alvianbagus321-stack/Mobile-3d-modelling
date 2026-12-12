package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.importer.ImportOptions
import com.example.importer.ImportReport
import com.example.importer.ImportSeverity
import com.example.importer.UpAxisOption
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.PanelDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import java.util.Locale

@Composable
fun ModelImportOptionsDialog(
    selectedFileNames: List<String>,
    options: ImportOptions,
    onOptionsChange: (ImportOptions) -> Unit,
    onDismiss: () -> Unit,
    onConfirmImport: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelDark,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FileUpload,
                    contentDescription = null,
                    tint = BlenderOrange,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Import 3D Model Options",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${selectedFileNames.size} file terpilih (GLB/glTF/OBJ/STL/FBX/PLY/DAE/ZIP)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Selected files preview chip box
                Surface(
                    color = ViewportDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectedFileNames.take(4).forEach { name ->
                            Text(
                                text = "• $name",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selectedFileNames.size > 4) {
                            Text(
                                text = "+ ${selectedFileNames.size - 4} file pendukung lainnya",
                                style = MaterialTheme.typography.labelSmall,
                                color = BlenderOrange
                            )
                        }
                    }
                }

                // Up-Axis selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Orientasi Sumbu Atas (Up-Axis)",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        UpAxisOption.entries.forEach { axis ->
                            val selected = options.upAxis == axis
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) BlenderOrange.copy(alpha = 0.22f) else ViewportDark)
                                    .border(
                                        1.dp,
                                        if (selected) BlenderOrange else BorderHairline,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable { onOptionsChange(options.copy(upAxis = axis)) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp)
                                    .testTag("import_axis_${axis.wireValue}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = axis.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) BlenderOrange else TextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = BorderHairline)

                ImportToggleRow(
                    title = "Auto-Scale Ekstrem",
                    subtitle = "Normalisasi ukuran >100m atau <1cm ke ~2m",
                    checked = options.autoScale,
                    testTag = "import_toggle_autoscale",
                    onCheckedChange = { onOptionsChange(options.copy(autoScale = it)) }
                )
                ImportToggleRow(
                    title = "Center & Ground to Floor",
                    subtitle = "Pusatkan di X/Z=0 & letakkan dasar di Y=0",
                    checked = options.groundToFloor,
                    testTag = "import_toggle_ground",
                    onCheckedChange = { onOptionsChange(options.copy(groundToFloor = it)) }
                )
                ImportToggleRow(
                    title = "Gabung Jadi 1 Objek",
                    subtitle = "Merge seluruh sub-mesh menjadi satu objek tunggal",
                    checked = options.mergeIntoSingleObject,
                    testTag = "import_toggle_merge",
                    onCheckedChange = { onOptionsChange(options.copy(mergeIntoSingleObject = it)) }
                )
                ImportToggleRow(
                    title = "Auto-Focus Kamera",
                    subtitle = "Arahkan viewport otomatis ke model hasil impor",
                    checked = options.autoFocusCamera,
                    testTag = "import_toggle_autofocus",
                    onCheckedChange = { onOptionsChange(options.copy(autoFocusCamera = it)) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmImport,
                colors = ButtonDefaults.buttonColors(containerColor = BlenderOrange, contentColor = Color.Black),
                modifier = Modifier.testTag("confirm_import_model_button")
            ) {
                Text("Import Model", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_import_model_button")
            ) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun ImportToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = BlenderOrange,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = ViewportDark
            )
        )
    }
}

@Composable
fun ModelImportProgressBanner(
    progress: Float,
    stage: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("model_import_progress_banner"),
        color = SurfaceElevated.copy(alpha = 0.96f),
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .border(1.dp, BlenderOrange.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stage.ifBlank { "Memproses model 3D..." },
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = BlenderOrange,
                    fontWeight = FontWeight.Bold
                )
            }
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                color = BlenderOrange,
                trackColor = ViewportDark
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelImportReportDialog(
    report: ImportReport,
    onDismiss: () -> Unit
) {
    val hasWarnings = report.warnings.isNotEmpty() || report.errors.isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelDark,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (hasWarnings) Icons.Default.Warning else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (hasWarnings) Color(0xFFF59E0B) else Color(0xFF22C55E),
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Laporan Impor 3D",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${report.sourceName} • ${report.detectedFormat.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Tutup", tint = TextSecondary)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportStatChip("Objek", report.objectCount.toString())
                    ReportStatChip("Vertex", formatCompactCount(report.totalVertices))
                    ReportStatChip("Face/Tri", formatCompactCount(report.totalTriangles))
                    ReportStatChip("Material", report.materialCount.toString())
                    if (report.textureCount > 0) ReportStatChip("Tekstur", report.textureCount.toString())
                    if (report.animationTrackCount > 0) ReportStatChip("Animasi", "${report.animationTrackCount} track")
                }

                // Bounding box & transforms summary
                val bb = report.boundingBox
                Surface(
                    color = ViewportDark,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Dimensi (W × H × D): %.2f × %.2f × %.2f m",
                                bb.sizeX, bb.sizeY, bb.sizeZ
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        val notes = buildList {
                            if (report.appliedScaleFactor != 1f) add("Auto-Scale ${String.format(Locale.US, "%.3fx", report.appliedScaleFactor)}")
                            if (report.convertedZUpToYUp) add("Z-Up → Y-Up")
                            if (report.groundedToFloor) add("Grounded Y=0")
                            if (report.highPolyReadOnlyCount > 0) add("${report.highPolyReadOnlyCount} High-Poly Render-Only")
                        }
                        if (notes.isNotEmpty()) {
                            Text(
                                text = notes.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = BlenderOrange
                            )
                        }
                    }
                }

                if (report.issues.isNotEmpty()) {
                    Text(
                        text = "Catatan & Diagnostik (${report.issues.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Medium
                    )
                    report.issues.forEach { issue ->
                        val (icon, tint) = when (issue.severity) {
                            ImportSeverity.ERROR -> Icons.Default.Error to Color(0xFFEF4444)
                            ImportSeverity.WARNING -> Icons.Default.Warning to Color(0xFFF59E0B)
                            ImportSeverity.INFO -> Icons.Default.Info to Color(0xFF38BDF8)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(tint.copy(alpha = 0.10f))
                                .border(1.dp, tint.copy(alpha = 0.30f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp)
                            )
                            Text(
                                text = issue.message,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = BlenderOrange, contentColor = Color.Black),
                modifier = Modifier.testTag("dismiss_import_report_button")
            ) {
                Text("Selesai", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ReportStatChip(label: String, value: String) {
    Surface(
        color = ViewportDark,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(text = value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

private fun formatCompactCount(count: Int): String = when {
    count >= 1_000_000 -> String.format(Locale.US, "%.2fM", count / 1_000_000f)
    count >= 10_000 -> String.format(Locale.US, "%.1fK", count / 1_000f)
    else -> count.toString()
}
