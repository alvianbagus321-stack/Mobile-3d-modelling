package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.mcp.ExportEntry
import com.example.mcp.ExportFileManager
import com.example.mcp.McpBindMode
import com.example.mcp.McpLogEntry
import com.example.mcp.McpServerState
import com.example.mcp.McpToolDescriptor
import com.example.mcp.McpToolSchemas
import com.example.ui.theme.StudioTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dedicated inline MCP Server tab panel (replaces old floating modal sheet)
 * with Master ON/OFF switch, Bind Mode, Auth Toggle, Copy URL, Exported AI Files,
 * Registered Tools, Live Logs, and built-in `?` Setup Guide dialog.
 */
@Composable
fun McpInlinePanel(
    serverState: McpServerState,
    logs: List<McpLogEntry>,
    tools: List<McpToolDescriptor>,
    exportedFiles: List<ExportEntry>,
    onResolveExportDownloadUrl: (ExportEntry) -> String,
    onSaveExportToPhone: (ExportEntry) -> Unit,
    onShareExport: (ExportEntry) -> Unit,
    onClearAllExports: () -> Unit,
    onToggleServer: (Boolean) -> Unit,
    onSelectBindMode: (McpBindMode) -> Unit,
    onToggleRequireAuth: (Boolean) -> Unit,
    onRegenerateToken: () -> Unit,
    onRefreshIp: () -> Unit,
    onClearLogs: () -> Unit,
    onCopiedMessage: (String) -> Unit,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var revealToken by remember { mutableStateOf(false) }
    var showToolsList by remember { mutableStateOf(false) }
    var showSetupGuide by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    Column(modifier = modifier.fillMaxSize()) {
        // Header Row with Online Status Dot + Setup Guide (?) + Close (X)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            serverState.isRunning -> StudioTokens.StatusOnline
                            serverState.isStarting -> StudioTokens.StatusWarning
                            else -> StudioTokens.TextLow
                        }
                    )
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MCP AI Server",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTokens.TextHigh
                )
                Text(
                    text = when {
                        serverState.isRunning -> "Online • ${serverState.bindLabel}"
                        serverState.isStarting -> "Starting Ktor CIO Server…"
                        else -> "Offline • JSON-RPC 2.0"
                    },
                    style = StudioTokens.TabularMonoMicro,
                    color = if (serverState.isRunning) StudioTokens.StatusOnline else StudioTokens.TextMedium
                )
            }

            // Setup Guide (?) button
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(StudioTokens.SmallChipShape)
                    .background(StudioTokens.CardSurface)
                    .clickable { showSetupGuide = true }
                    .testTag("mcp_setup_guide_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.HelpOutline,
                    contentDescription = "MCP Setup Guide",
                    tint = StudioTokens.AccentCyan,
                    modifier = Modifier.size(17.dp)
                )
            }

            if (serverState.isStarting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = StudioTokens.AccentOrange
                )
            } else {
                Switch(
                    checked = serverState.isRunning,
                    onCheckedChange = onToggleServer,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioTokens.ViewportBackground,
                        checkedTrackColor = StudioTokens.StatusOnline,
                        uncheckedThumbColor = StudioTokens.TextMedium,
                        uncheckedTrackColor = StudioTokens.CardSurface
                    ),
                    modifier = Modifier.testTag("mcp_server_toggle_switch")
                )
            }

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(StudioTokens.SmallChipShape)
                    .clickable(onClick = onClosePanel)
                    .testTag("mcp_close_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close MCP Panel",
                    tint = StudioTokens.TextMedium,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!serverState.lastError.isNullOrBlank()) {
                Surface(
                    color = StudioTokens.StatusError.copy(alpha = 0.14f),
                    shape = StudioTokens.ControlShape,
                    border = BorderStroke(1.dp, StudioTokens.StatusError.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = serverState.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioTokens.StatusError,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Endpoint URL Card + 1-Tap Copy
            Surface(
                color = StudioTokens.CardSurface,
                shape = StudioTokens.ControlShape,
                border = BorderStroke(
                    1.dp,
                    if (serverState.isRunning) StudioTokens.StatusOnline.copy(alpha = 0.45f) else StudioTokens.SubtleBorder
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Streamable HTTP Endpoint", style = MaterialTheme.typography.labelSmall, color = StudioTokens.TextLow)
                            Text(
                                text = serverState.endpointUrl,
                                style = StudioTokens.TabularMono,
                                color = if (serverState.isRunning) StudioTokens.StatusOnline else StudioTokens.TextHigh,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("mcp_plain_url_text")
                            )
                        }
                        McpInlineChipButton(
                            icon = Icons.Filled.ContentCopy,
                            label = "Copy",
                            tint = StudioTokens.AccentOrange,
                            testTag = "mcp_copy_url_button",
                            onClick = {
                                clipboard.setText(AnnotatedString(serverState.endpointUrl))
                                onCopiedMessage("Endpoint URL copied")
                            }
                        )
                    }

                    AnimatedVisibility(visible = serverState.requireAuth) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HorizontalDivider(color = StudioTokens.SubtleBorder)
                            val readyUrl = if (serverState.bearerToken.isBlank()) {
                                serverState.endpointUrl
                            } else if (revealToken) {
                                serverState.endpointUrlWithToken
                            } else {
                                "${serverState.endpointUrl}?token=${serverState.bearerToken.take(6)}••••${serverState.bearerToken.takeLast(4)}"
                            }
                            Text(
                                text = readyUrl,
                                style = StudioTokens.TabularMonoMicro,
                                color = StudioTokens.AccentOrange,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("mcp_token_url_text")
                            )
                            McpInlineChipButton(
                                icon = Icons.Filled.ContentCopy,
                                label = stringResource(R.string.mcp_copy_url_token),
                                tint = StudioTokens.AccentOrange,
                                testTag = "mcp_copy_url_with_token_button",
                                onClick = {
                                    clipboard.setText(AnnotatedString(serverState.endpointUrlWithToken))
                                    onCopiedMessage("URL + Token copied")
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // Bind Mode: Local vs LAN Wi-Fi
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Network Bind", style = StudioTokens.TabularCompact, color = StudioTokens.TextMedium)
                    Row(
                        modifier = Modifier
                            .clip(StudioTokens.SmallChipShape)
                            .clickable(onClick = onRefreshIp)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("mcp_refresh_ip_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, "Refresh Wi-Fi IP", tint = StudioTokens.AccentCyan, modifier = Modifier.size(13.dp))
                        Text(
                            text = "IP: ${serverState.localWifiIp ?: "—"}",
                            style = StudioTokens.TabularMonoMicro,
                            color = StudioTokens.AccentCyan
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    McpBindOptionPill(
                        icon = Icons.Filled.PhoneAndroid,
                        title = McpBindMode.LOCAL.label,
                        subtitle = "127.0.0.1:${serverState.port}",
                        selected = serverState.bindMode == McpBindMode.LOCAL,
                        testTag = "mcp_bind_local_button",
                        onClick = { onSelectBindMode(McpBindMode.LOCAL) },
                        modifier = Modifier.weight(1f)
                    )
                    McpBindOptionPill(
                        icon = Icons.Filled.Lan,
                        title = McpBindMode.LAN.label,
                        subtitle = "0.0.0.0:${serverState.port}",
                        selected = serverState.bindMode == McpBindMode.LAN,
                        testTag = "mcp_bind_lan_button",
                        onClick = { onSelectBindMode(McpBindMode.LAN) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Auth Toggle Card
            Surface(
                color = StudioTokens.CardSurface,
                shape = StudioTokens.ControlShape,
                border = BorderStroke(
                    1.dp,
                    if (serverState.requireAuth) StudioTokens.AccentOrange.copy(alpha = 0.5f) else StudioTokens.SubtleBorder
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = if (serverState.requireAuth) StudioTokens.AccentOrange else StudioTokens.TextLow,
                                modifier = Modifier.size(16.dp)
                            )
                            Column {
                                Text("Require Auth Token", style = MaterialTheme.typography.labelLarge, color = StudioTokens.TextHigh)
                                Text(
                                    text = if (serverState.requireAuth) "Bearer Header / ?token=" else "Open plug-and-play /mcp",
                                    style = StudioTokens.TabularMonoMicro,
                                    color = StudioTokens.TextMedium
                                )
                            }
                        }
                        Switch(
                            checked = serverState.requireAuth,
                            onCheckedChange = onToggleRequireAuth,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StudioTokens.OnAccentOrange,
                                checkedTrackColor = StudioTokens.AccentOrange
                            ),
                            modifier = Modifier.testTag("mcp_require_auth_switch")
                        )
                    }

                    AnimatedVisibility(visible = serverState.requireAuth) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val displayedToken = if (revealToken) serverState.bearerToken else {
                                    "${serverState.bearerToken.take(6)}••••••••${serverState.bearerToken.takeLast(4)}"
                                }
                                Text(
                                    text = displayedToken,
                                    style = StudioTokens.TabularMonoMicro,
                                    color = StudioTokens.AccentOrange,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(StudioTokens.SmallChipShape)
                                        .clickable { revealToken = !revealToken }
                                        .testTag("mcp_toggle_token_visibility"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (revealToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Reveal token",
                                        tint = StudioTokens.TextMedium,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                McpInlineChipButton(
                                    icon = Icons.Filled.ContentCopy,
                                    label = "Copy Token",
                                    tint = StudioTokens.AccentCyan,
                                    testTag = "mcp_copy_token_button",
                                    onClick = {
                                        if (serverState.bearerToken.isNotBlank()) {
                                            clipboard.setText(AnnotatedString(serverState.bearerToken))
                                            onCopiedMessage("Token copied")
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                McpInlineChipButton(
                                    icon = Icons.Filled.Refresh,
                                    label = "Rotate",
                                    tint = StudioTokens.AccentOrange,
                                    testTag = "mcp_regenerate_token_button",
                                    onClick = onRegenerateToken,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Exported AI Files Card
            Surface(
                color = StudioTokens.CardSurface,
                shape = StudioTokens.ControlShape,
                border = BorderStroke(1.dp, StudioTokens.SubtleBorder),
                modifier = Modifier.testTag("mcp_exported_files_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.FolderZip, null, tint = StudioTokens.AccentOrange, modifier = Modifier.size(15.dp))
                            Text("AI Exported Files (${exportedFiles.size})", style = MaterialTheme.typography.labelLarge, color = StudioTokens.TextHigh)
                        }
                        if (exportedFiles.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                style = StudioTokens.TabularCompact,
                                color = StudioTokens.StatusError,
                                modifier = Modifier
                                    .clickable(onClick = onClearAllExports)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .testTag("mcp_clear_exports_button")
                            )
                        }
                    }
                    if (exportedFiles.isEmpty()) {
                        Text(
                            text = "Files exported via export_asset / export_scene will appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioTokens.TextLow
                        )
                    } else {
                        exportedFiles.forEach { entry ->
                            val dlUrl = onResolveExportDownloadUrl(entry)
                            Surface(
                                color = StudioTokens.ViewportBackground,
                                shape = StudioTokens.SmallChipShape,
                                border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = entry.filename,
                                            style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.SemiBold),
                                            color = StudioTokens.TextHigh,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = ExportFileManager.formatByteSize(entry.sizeBytes),
                                            style = StudioTokens.TabularMonoMicro,
                                            color = StudioTokens.TextMedium
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        McpInlineChipButton(
                                            icon = Icons.Filled.Link,
                                            label = "URL",
                                            tint = StudioTokens.AccentCyan,
                                            testTag = "mcp_export_copy_url_${entry.exportId}",
                                            onClick = {
                                                clipboard.setText(AnnotatedString(dlUrl))
                                                onCopiedMessage("Download URL copied")
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        McpInlineChipButton(
                                            icon = Icons.Filled.Download,
                                            label = "Save",
                                            tint = StudioTokens.StatusOnline,
                                            testTag = "mcp_export_save_${entry.exportId}",
                                            onClick = { onSaveExportToPhone(entry) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        McpInlineChipButton(
                                            icon = Icons.Filled.Share,
                                            label = "Share",
                                            tint = StudioTokens.AccentOrange,
                                            testTag = "mcp_export_share_${entry.exportId}",
                                            onClick = { onShareExport(entry) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Registered Tools Accordion
            Surface(
                color = StudioTokens.CardSurface,
                shape = StudioTokens.ControlShape,
                border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showToolsList = !showToolsList }
                            .padding(10.dp)
                            .testTag("mcp_tools_accordion"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Registered Tools (${tools.size})", style = MaterialTheme.typography.labelLarge, color = StudioTokens.TextHigh)
                            Text(McpToolSchemas.SCENE_RESOURCE_URI, style = StudioTokens.TabularMonoMicro, color = StudioTokens.AccentCyan)
                        }
                        Icon(
                            imageVector = if (showToolsList) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle Tools",
                            tint = StudioTokens.TextMedium,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    AnimatedVisibility(visible = showToolsList) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            HorizontalDivider(color = StudioTokens.SubtleBorder)
                            tools.forEach { tool ->
                                Text(
                                    text = tool.toolName,
                                    style = StudioTokens.TabularMonoMicro,
                                    color = StudioTokens.AccentOrange
                                )
                            }
                        }
                    }
                }
            }

            // Live Logs Viewer
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Live JSON-RPC Logs (${logs.size})", style = StudioTokens.TabularCompact, color = StudioTokens.TextMedium)
                    if (logs.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clickable(onClick = onClearLogs)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("mcp_clear_logs_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Filled.DeleteSweep, "Clear logs", tint = StudioTokens.TextMedium, modifier = Modifier.size(14.dp))
                            Text("Clear", style = StudioTokens.TabularCompact, color = StudioTokens.TextMedium)
                        }
                    }
                }
                Surface(
                    color = StudioTokens.ViewportBackground,
                    shape = StudioTokens.ControlShape,
                    border = BorderStroke(1.dp, StudioTokens.SubtleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 90.dp, max = 180.dp)
                        .testTag("mcp_live_log_viewer")
                ) {
                    if (logs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Waiting for AI Agent calls on POST /mcp…",
                                style = StudioTokens.TabularMonoMicro,
                                color = StudioTokens.TextLow
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            logs.forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = timeFormatter.format(Date(entry.timestampMs)),
                                        style = StudioTokens.TabularMonoMicro,
                                        color = StudioTokens.TextLow
                                    )
                                    Text(
                                        text = entry.toolName ?: entry.method,
                                        style = StudioTokens.TabularMonoMicro,
                                        color = if (entry.success) StudioTokens.AccentOrange else StudioTokens.StatusError,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${entry.durationMs}ms",
                                        style = StudioTokens.TabularMonoMicro,
                                        color = StudioTokens.TextMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    if (showSetupGuide) {
        McpSetupGuideDialog(
            endpointUrl = if (serverState.requireAuth) serverState.endpointUrlWithToken else serverState.endpointUrl,
            onCopySnippet = { snippet ->
                clipboard.setText(AnnotatedString(snippet))
                onCopiedMessage("MCP config JSON copied")
            },
            onDismiss = { showSetupGuide = false }
        )
    }
}

@Composable
private fun McpBindOptionPill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(StudioTokens.ControlShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) StudioTokens.AccentOrangeContainer else StudioTokens.CardSurface,
        shape = StudioTokens.ControlShape,
        border = BorderStroke(1.dp, if (selected) StudioTokens.AccentOrange else StudioTokens.SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, title, tint = if (selected) StudioTokens.AccentOrange else StudioTokens.TextMedium, modifier = Modifier.size(16.dp))
            Column {
                Text(title, style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.SemiBold), color = StudioTokens.TextHigh)
                Text(subtitle, style = StudioTokens.TabularMonoMicro, color = StudioTokens.TextMedium, maxLines = 1)
            }
        }
    }
}

@Composable
private fun McpInlineChipButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(StudioTokens.SmallChipShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = StudioTokens.GlassSurfaceSolid,
        shape = StudioTokens.SmallChipShape,
        border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, style = StudioTokens.TabularCompact, color = StudioTokens.TextHigh, maxLines = 1)
        }
    }
}

@Composable
private fun McpSetupGuideDialog(
    endpointUrl: String,
    onCopySnippet: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val configSnippet = """
        {
          "mcpServers": {
            "meshforge-3d": {
              "type": "streamable-http",
              "url": "$endpointUrl"
            }
          }
        }
    """.trimIndent()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioTokens.GlassSurfaceSolid,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text("MCP Quick Setup Guide", style = MaterialTheme.typography.titleMedium, color = StudioTokens.TextHigh)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. Turn ON the MCP switch above.\n2. Choose Local (on-device Termux/client) or LAN Wi-Fi (PC on same Wi-Fi).\n3. Paste this Streamable HTTP config into Claude Desktop, Cursor, or any MCP client:",
                    style = MaterialTheme.typography.bodySmall,
                    color = StudioTokens.TextMedium
                )
                Surface(
                    color = StudioTokens.ViewportBackground,
                    shape = StudioTokens.SmallChipShape,
                    border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
                ) {
                    Text(
                        text = configSnippet,
                        style = StudioTokens.TabularMonoMicro,
                        color = StudioTokens.AccentCyan,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCopySnippet(configSnippet) }) {
                Text("Copy JSON", color = StudioTokens.AccentOrange)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = StudioTokens.TextMedium)
            }
        }
    )
}
