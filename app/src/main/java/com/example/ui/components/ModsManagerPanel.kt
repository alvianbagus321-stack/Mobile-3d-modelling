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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.mods.InstalledMod
import com.example.mods.ModLogEntry
import com.example.mods.ModSource
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ModsManagerPanel(
    mods: List<InstalledMod>,
    logs: List<ModLogEntry>,
    onToggleMod: (String, Boolean) -> Unit,
    onImportModClick: () -> Unit,
    onDeleteExternalMod: (String) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showLogs by remember { mutableStateOf(false) }
    val activeCount = mods.count { it.enabled }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header action bar: Import Mod + Log Viewer toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onImportModClick)
                    .testTag("mods_import_button"),
                color = BlenderOrange,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.action_import_mod),
                        tint = ViewportDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(5.dp))
                    Text(
                        text = stringResource(R.string.action_import_mod),
                        style = MaterialTheme.typography.labelLarge,
                        color = ViewportDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showLogs = !showLogs }
                    .testTag("mods_toggle_logs_button"),
                color = if (showLogs) StudioCyanContainer else SurfaceElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (showLogs) StudioCyan else BorderHairline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = stringResource(R.string.action_mod_logs),
                        tint = if (showLogs) StudioCyan else TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (showLogs) "Mods ($activeCount)" else "Logs (${logs.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (showLogs) StudioCyan else TextPrimary
                    )
                }
            }
        }

        if (showLogs) {
            ModLogsSection(
                logs = logs,
                onClearLogs = onClearLogs,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else if (mods.isEmpty()) {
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
                    Icon(
                        imageVector = Icons.Filled.Extension,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = stringResource(R.string.mods_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    Text(
                        text = stringResource(R.string.mods_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                items(mods, key = { it.id }) { mod ->
                    ModCardItem(
                        mod = mod,
                        onToggle = { enabled -> onToggleMod(mod.id, enabled) },
                        onDelete = { onDeleteExternalMod(mod.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModCardItem(
    mod: InstalledMod,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val isBuiltin = mod.source == ModSource.BUILTIN
    val statusGreen = Color(0xFF22C55E)
    val errorRed = Color(0xFFEF4444)

    Surface(
        color = SurfaceElevated.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                mod.lastError != null -> errorRed.copy(alpha = 0.6f)
                mod.enabled -> StudioCyan.copy(alpha = 0.4f)
                else -> BorderHairline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mod_card_${mod.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = mod.manifest.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            color = if (isBuiltin) BlenderOrangeContainer else StudioCyanContainer,
                            shape = RoundedCornerShape(5.dp)
                        ) {
                            Text(
                                text = if (isBuiltin) "BUILT-IN" else "EXTERNAL",
                                style = MonoMicroStyle,
                                color = if (isBuiltin) BlenderOrange else StudioCyan,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "v${mod.manifest.version} • ${mod.manifest.author} • ${mod.id}",
                        style = MonoMicroStyle,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isBuiltin) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDelete)
                            .testTag("mod_delete_${mod.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Delete ${mod.manifest.name}",
                            tint = errorRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Switch(
                    checked = mod.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ViewportDark,
                        checkedTrackColor = statusGreen
                    ),
                    modifier = Modifier.testTag("mod_toggle_${mod.id}")
                )
            }

            if (mod.manifest.description.isNotBlank()) {
                Text(
                    text = mod.manifest.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // MCP Tools & Permissions badges
            if (mod.manifest.mcpTools.isNotEmpty() || mod.manifest.permissions.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    mod.manifest.mcpTools.forEach { tool ->
                        Surface(
                            color = Color(0xFF12261A),
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, statusGreen.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "MCP: ${tool.name}",
                                style = MonoMicroStyle,
                                color = statusGreen,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    mod.manifest.permissions.forEach { perm ->
                        Surface(
                            color = ViewportDark.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(5.dp),
                            border = BorderStroke(1.dp, BorderHairline)
                        ) {
                            Text(
                                text = perm,
                                style = MonoMicroStyle,
                                color = TextMuted,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            if (mod.lastError != null) {
                Surface(
                    color = Color(0xFF2B1316),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, errorRed.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Mod error",
                            tint = errorRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = mod.lastError,
                            style = MonoMicroStyle,
                            color = Color(0xFFFCA5A5),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModLogsSection(
    logs: List<ModLogEntry>,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Mod Runtime Console",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary
            )
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(onClick = onClearLogs)
                    .testTag("mods_clear_logs_button"),
                color = SurfaceElevated,
                shape = RoundedCornerShape(7.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Text(
                    text = "Clear",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Surface(
            color = ViewportDark,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (logs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No mod logs yet",
                        style = MonoMicroStyle,
                        color = TextMuted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(logs.reversed(), key = { it.id }) { log ->
                        val levelColor = when (log.level) {
                            "ERROR" -> Color(0xFFEF4444)
                            "WARN" -> BlenderOrange
                            else -> StudioCyan
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = timeFmt.format(Date(log.timestampMs)),
                                style = MonoMicroStyle,
                                color = TextMuted
                            )
                            Text(
                                text = "[${log.modId}]",
                                style = MonoMicroStyle,
                                color = levelColor
                            )
                            Text(
                                text = log.message,
                                style = MonoMicroStyle,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
