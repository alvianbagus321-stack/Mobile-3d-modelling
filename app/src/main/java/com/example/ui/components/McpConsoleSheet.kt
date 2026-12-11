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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PanelDark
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

private val McpLiveGreen = Color(0xFF22C55E)
private val McpLiveGreenContainer = Color(0xFF132A1C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun McpConsoleSheet(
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
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    var revealToken by remember { mutableStateOf(false) }
    var showToolsList by remember { mutableStateOf(false) }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Master ON/OFF Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    serverState.isRunning -> McpLiveGreen
                                    serverState.isStarting -> BlenderOrange
                                    else -> TextMuted
                                }
                            )
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.mcp_console_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = when {
                                serverState.isRunning -> "Active • ${serverState.bindLabel} (Foreground Service)"
                                serverState.isStarting -> "Starting Embedded Ktor CIO Server…"
                                else -> "Offline • Streamable HTTP (JSON-RPC 2.0)"
                            },
                            style = MonoMicroStyle,
                            color = if (serverState.isRunning) McpLiveGreen else TextSecondary
                        )
                    }
                }

                if (serverState.isStarting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = StudioCyan
                    )
                } else {
                    Switch(
                        checked = serverState.isRunning,
                        onCheckedChange = onToggleServer,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ViewportDark,
                            checkedTrackColor = McpLiveGreen,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = SurfaceElevated
                        ),
                        modifier = Modifier.testTag("mcp_server_toggle_switch")
                    )
                }
            }

            if (!serverState.lastError.isNullOrBlank()) {
                Surface(
                    color = DangerRed.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = serverState.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = DangerRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Network Bind Mode (Local vs LAN Wi-Fi)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.mcp_bind_mode_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(onClick = onRefreshIp)
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("mcp_refresh_ip_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh Wi-Fi IP",
                            tint = StudioCyan,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Wi-Fi IP: ${serverState.localWifiIp ?: "Unavailable"}",
                            style = MonoMicroStyle,
                            color = StudioCyan
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BindModeOptionCard(
                        icon = Icons.Filled.PhoneAndroid,
                        title = McpBindMode.LOCAL.label,
                        subtitle = "127.0.0.1:${serverState.port}",
                        selected = serverState.bindMode == McpBindMode.LOCAL,
                        testTag = "mcp_bind_local_button",
                        onClick = { onSelectBindMode(McpBindMode.LOCAL) },
                        modifier = Modifier.weight(1f)
                    )
                    BindModeOptionCard(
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

            // Toggle: Wajibkan Token (Auth) — Default OFF
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (serverState.requireAuth) BlenderOrange.copy(alpha = 0.5f) else BorderHairline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            tint = if (serverState.requireAuth) BlenderOrange else TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.mcp_require_auth_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = stringResource(
                                    if (serverState.requireAuth) R.string.mcp_require_auth_on_desc
                                    else R.string.mcp_require_auth_off_desc
                                ),
                                style = MonoMicroStyle,
                                color = if (serverState.requireAuth) BlenderOrange else TextSecondary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = serverState.requireAuth,
                        onCheckedChange = onToggleRequireAuth,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ViewportDark,
                            checkedTrackColor = BlenderOrange,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = PanelDark
                        ),
                        modifier = Modifier.testTag("mcp_require_auth_switch")
                    )
                }
            }

            // Endpoint URL Card (Plain URL always; plus Ready-to-Paste URL + Token when Auth ON)
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (serverState.isRunning) McpLiveGreen.copy(alpha = 0.4f) else BorderHairline
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.mcp_endpoint_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = serverState.endpointUrl,
                                style = MonoNumericStyle,
                                color = if (serverState.isRunning) McpLiveGreen else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("mcp_plain_url_text")
                            )
                        }
                        ConsoleChipButton(
                            icon = Icons.Filled.ContentCopy,
                            label = stringResource(R.string.mcp_copy_url),
                            tint = StudioCyan,
                            testTag = "mcp_copy_url_button",
                            onClick = {
                                clipboard.setText(AnnotatedString(serverState.endpointUrl))
                                onCopiedMessage("Endpoint URL copied")
                            }
                        )
                    }

                    AnimatedVisibility(visible = serverState.requireAuth) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            HorizontalDivider(color = BorderHairline)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.mcp_endpoint_with_token_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BlenderOrange
                                )
                                val displayedReadyUrl = if (serverState.bearerToken.isBlank()) {
                                    serverState.endpointUrl
                                } else if (revealToken) {
                                    serverState.endpointUrlWithToken
                                } else {
                                    "${serverState.endpointUrl}?token=${serverState.bearerToken.take(6)}••••${serverState.bearerToken.takeLast(4)}"
                                }
                                Text(
                                    text = displayedReadyUrl,
                                    style = MonoNumericStyle,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("mcp_token_url_text")
                                )
                                ConsoleChipButton(
                                    icon = Icons.Filled.ContentCopy,
                                    label = stringResource(R.string.mcp_copy_url_token),
                                    tint = BlenderOrange,
                                    testTag = "mcp_copy_url_with_token_button",
                                    onClick = {
                                        clipboard.setText(AnnotatedString(serverState.endpointUrlWithToken))
                                        onCopiedMessage("URL + Token siap pakai copied")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            // Token Management Card (shown when Auth is ON)
            AnimatedVisibility(visible = serverState.requireAuth) {
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = BlenderOrange,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.mcp_token_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable { revealToken = !revealToken }
                                    .testTag("mcp_toggle_token_visibility"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (revealToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle token visibility",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        val displayedToken = if (serverState.bearerToken.isBlank()) {
                            "Generating secure token…"
                        } else if (revealToken) {
                            serverState.bearerToken
                        } else {
                            val prefix = serverState.bearerToken.take(7)
                            val suffix = serverState.bearerToken.takeLast(4)
                            "$prefix••••••••••••••••$suffix"
                        }

                        Text(
                            text = displayedToken,
                            style = MonoNumericStyle,
                            color = BlenderOrange,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConsoleChipButton(
                                icon = Icons.Filled.ContentCopy,
                                label = stringResource(R.string.mcp_copy_token),
                                tint = StudioCyan,
                                testTag = "mcp_copy_token_button",
                                onClick = {
                                    if (serverState.bearerToken.isNotBlank()) {
                                        clipboard.setText(AnnotatedString(serverState.bearerToken))
                                        onCopiedMessage("Token copied")
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            ConsoleChipButton(
                                icon = Icons.Filled.Refresh,
                                label = stringResource(R.string.mcp_regenerate),
                                tint = BlenderOrange,
                                testTag = "mcp_regenerate_token_button",
                                onClick = onRegenerateToken,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Collapsible Tools & Resources Reference
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showToolsList = !showToolsList }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("mcp_tools_accordion"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Registered MCP Capabilities",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = "${tools.size} Tools • Resource: ${McpToolSchemas.SCENE_RESOURCE_URI}",
                                style = MonoMicroStyle,
                                color = StudioCyan
                            )
                        }
                        Icon(
                            imageVector = if (showToolsList) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle tools list",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(visible = showToolsList) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HorizontalDivider(color = BorderHairline)
                            tools.forEach { tool ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = tool.toolName,
                                        style = MonoMicroStyle,
                                        color = BlenderOrange,
                                        modifier = Modifier.width(156.dp)
                                    )
                                    Text(
                                        text = tool.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Exported Files (AI Ready) Card
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.testTag("mcp_exported_files_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            Icon(
                                imageVector = Icons.Filled.FolderZip,
                                contentDescription = null,
                                tint = BlenderOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.mcp_exported_files_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                            Surface(
                                color = BlenderOrangeContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = exportedFiles.size.toString(),
                                    style = MonoMicroStyle,
                                    color = BlenderOrange,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (exportedFiles.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(onClick = onClearAllExports)
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                    .testTag("mcp_clear_exports_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = stringResource(R.string.mcp_exports_clear_all),
                                    tint = DangerRed,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = stringResource(R.string.mcp_exports_clear_all),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DangerRed
                                )
                            }
                        }
                    }

                    if (exportedFiles.isEmpty()) {
                        Text(
                            text = stringResource(R.string.mcp_exported_files_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            exportedFiles.forEach { entry ->
                                val downloadUrl = onResolveExportDownloadUrl(entry)
                                ExportedFileItemRow(
                                    entry = entry,
                                    onCopyUrl = {
                                        clipboard.setText(AnnotatedString(downloadUrl))
                                        onCopiedMessage("Download URL copied (${entry.filename})")
                                    },
                                    onSaveToPhone = { onSaveExportToPhone(entry) },
                                    onShare = { onShareExport(entry) }
                                )
                            }
                        }
                    }
                }
            }

            // Live Log Viewer
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.mcp_live_logs),
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Surface(
                            color = StudioCyanContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = logs.size.toString(),
                                style = MonoMicroStyle,
                                color = StudioCyan,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    if (logs.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(onClick = onClearLogs)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("mcp_clear_logs_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear logs",
                                tint = TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Surface(
                    color = ViewportDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 240.dp)
                        .testTag("mcp_live_log_viewer")
                ) {
                    if (logs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Waiting for AI Agent JSON-RPC calls on POST /mcp…",
                                style = MonoMicroStyle,
                                color = TextMuted
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            logs.forEach { entry ->
                                McpLogRow(
                                    entry = entry,
                                    formattedTime = timeFormatter.format(Date(entry.timestampMs))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun BindModeOptionCard(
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
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) BlenderOrangeContainer else SurfaceElevated,
        shape = RoundedCornerShape(11.dp),
        border = BorderStroke(1.dp, if (selected) BlenderOrange else BorderHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) BlenderOrange else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) BlenderOrange else TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MonoMicroStyle,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ConsoleChipButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = PanelDark,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun McpLogRow(
    entry: McpLogEntry,
    formattedTime: String
) {
    Surface(
        color = SurfaceElevated.copy(alpha = 0.65f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (entry.success) BorderHairline else DangerRed.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = formattedTime,
                    style = MonoMicroStyle,
                    color = TextMuted
                )
                Surface(
                    color = if (entry.success) McpLiveGreenContainer else DangerRed.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = if (entry.success) "OK" else "ERR",
                        style = MonoMicroStyle,
                        color = if (entry.success) McpLiveGreen else DangerRed,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
                Text(
                    text = entry.toolName ?: entry.method,
                    style = MonoMicroStyle,
                    color = if (entry.toolName != null) BlenderOrange else StudioCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${entry.durationMs}ms",
                    style = MonoMicroStyle,
                    color = TextSecondary
                )
            }
            if (entry.summary.isNotBlank()) {
                Text(
                    text = entry.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.success) TextSecondary else DangerRed,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ExportedFileItemRow(
    entry: ExportEntry,
    onCopyUrl: () -> Unit,
    onSaveToPhone: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        color = ViewportDark,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.testTag("mcp_export_item_${entry.exportId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = StudioCyanContainer,
                    shape = RoundedCornerShape(5.dp)
                ) {
                    Text(
                        text = entry.format.uppercase(),
                        style = MonoMicroStyle,
                        color = StudioCyan,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = entry.filename,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = ExportFileManager.formatByteSize(entry.sizeBytes),
                    style = MonoMicroStyle,
                    color = TextSecondary
                )
            }

            Text(
                text = "ID: ${entry.exportId} • sha256: ${entry.sha256.take(12)}…",
                style = MonoMicroStyle,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ConsoleChipButton(
                    icon = Icons.Filled.Link,
                    label = stringResource(R.string.mcp_exports_copy_url),
                    tint = StudioCyan,
                    testTag = "mcp_export_copy_url_${entry.exportId}",
                    onClick = onCopyUrl,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                )
                ConsoleChipButton(
                    icon = Icons.Filled.Download,
                    label = stringResource(R.string.mcp_exports_save_saf),
                    tint = McpLiveGreen,
                    testTag = "mcp_export_save_${entry.exportId}",
                    onClick = onSaveToPhone,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                )
                ConsoleChipButton(
                    icon = Icons.Filled.Share,
                    label = stringResource(R.string.mcp_exports_share),
                    tint = BlenderOrange,
                    testTag = "mcp_export_share_${entry.exportId}",
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                )
            }
        }
    }
}
