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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scripting.SavedScriptEntry
import com.example.scripting.ScriptingApiDocs
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.DangerRed
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PanelDark
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceHover
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import com.example.viewmodel.ScriptEditorUiState
import java.util.Locale

private val JS_KEYWORDS = setOf(
    "const", "let", "var", "function", "return", "if", "else", "for", "while",
    "true", "false", "null", "undefined", "new", "try", "catch", "throw",
    "async", "await", "break", "continue", "class", "this", "of", "in"
)

private val JS_BUILTINS = setOf("studio", "THREE", "Math", "console", "JSON", "Array", "Object")

private val TOKEN_REGEX = Regex(
    """(//[^\n]*)|(/\*[\s\S]*?\*/)|('(?:\\.|[^'\\])*'|"(?:\\.|[^"\\])*"|`(?:\\.|[^`\\])*`)|(\b\d+(?:\.\d+)?\b)|(\b[A-Za-z_]\w*\b)"""
)

private val JsSyntaxTransformation = VisualTransformation { text ->
    val raw = text.text
    val highlighted = buildAnnotatedString {
        append(raw)
        TOKEN_REGEX.findAll(raw).forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            val style = when {
                match.groups[1] != null || match.groups[2] != null ->
                    SpanStyle(color = Color(0xFF6B778C))
                match.groups[3] != null ->
                    SpanStyle(color = Color(0xFF7EE787))
                match.groups[4] != null ->
                    SpanStyle(color = Color(0xFFFFB86C))
                match.groups[5] != null -> {
                    val word = match.value
                    when {
                        word in JS_KEYWORDS -> SpanStyle(color = Color(0xFFFF79C6), fontWeight = FontWeight.SemiBold)
                        word in JS_BUILTINS -> SpanStyle(color = Color(0xFF38BDF8), fontWeight = FontWeight.SemiBold)
                        else -> null
                    }
                }
                else -> null
            }
            if (style != null) {
                addStyle(style, start, end)
            }
        }
    }
    TransformedText(highlighted, OffsetMapping.Identity)
}

private val QUICK_SYMBOLS = listOf(
    "{ }" to "{\n  \n}",
    "( )" to "()",
    "[ ]" to "[]",
    "=>" to " => ",
    ";" to ";",
    "studio." to "studio.",
    "particle." to "studio.particle.",
    "onUpdate" to "studio.onUpdate((dt, elapsed) => {\n  \n});",
    "Indent" to "  "
)

@Composable
fun ScriptEditorPanel(
    state: ScriptEditorUiState,
    onCodeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onStopAll: () -> Unit,
    onSave: () -> Unit,
    onSelectTemplate: (String) -> Unit,
    onLoadSavedScript: (SavedScriptEntry) -> Unit,
    onDeleteSavedScript: (String) -> Unit,
    onToggleReplacePrevious: (Boolean) -> Unit,
    onToggleAutoRunOnLoad: (Boolean) -> Unit,
    onToggleFullscreen: () -> Unit,
    onClearLogs: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isLandscapeSplit: Boolean = false,
    applyNavBarPadding: Boolean = true
) {
    val clipboard = LocalClipboardManager.current
    var showTemplatesMenu by remember { mutableStateOf(false) }
    var showSavedMenu by remember { mutableStateOf(false) }
    var textFieldValue by remember { mutableStateOf(TextFieldValue(state.code)) }

    LaunchedEffect(state.code) {
        if (textFieldValue.text != state.code) {
            textFieldValue = TextFieldValue(
                text = state.code,
                selection = TextRange(state.code.length)
            )
        }
    }

    fun insertAtCursor(snippet: String) {
        val current = textFieldValue
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val nextText = current.text.substring(0, start) + snippet + current.text.substring(end)
        val cursorPos = when (snippet) {
            "()" -> start + 1
            "[]" -> start + 1
            "{\n  \n}" -> start + 4
            else -> start + snippet.length
        }
        textFieldValue = TextFieldValue(nextText, TextRange(cursorPos))
        onCodeChange(nextText)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(if (applyNavBarPadding) Modifier.navigationBarsPadding() else Modifier)
            .testTag("script_editor_panel"),
        shape = when {
            state.isFullscreen -> RoundedCornerShape(0.dp)
            isLandscapeSplit -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)
            else -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        },
        color = PanelDark,
        border = BorderStroke(1.dp, BorderHairline),
        shadowElevation = 12.dp
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Code,
                    contentDescription = "Script Editor",
                    tint = BlenderOrange,
                    modifier = Modifier.size(18.dp)
                )

                BasicTextField(
                    value = state.scriptName,
                    onValueChange = onNameChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    cursorBrush = SolidColor(BlenderOrange),
                    modifier = Modifier
                        .weight(1f)
                        .background(PanelDark, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("script_name_input")
                )

                // Templates Dropdown
                Box {
                    IconButton(
                        onClick = { showTemplatesMenu = true },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("script_templates_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Description,
                            contentDescription = "Script Templates",
                            tint = StudioCyan,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showTemplatesMenu,
                        onDismissRequest = { showTemplatesMenu = false },
                        containerColor = SurfaceElevated
                    ) {
                        ScriptingApiDocs.BUILTIN_TEMPLATES.forEach { tpl ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(tpl.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text(tpl.description, color = TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                },
                                onClick = {
                                    showTemplatesMenu = false
                                    onSelectTemplate(tpl.id)
                                },
                                modifier = Modifier.testTag("script_template_${tpl.id}")
                            )
                        }
                    }
                }

                // Saved Scripts Dropdown
                Box {
                    IconButton(
                        onClick = { showSavedMenu = true },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("script_saved_list_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = "Saved Scripts",
                            tint = TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showSavedMenu,
                        onDismissRequest = { showSavedMenu = false },
                        containerColor = SurfaceElevated
                    ) {
                        if (state.savedScripts.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("No saved scripts yet", color = TextMuted, fontSize = 12.sp) },
                                onClick = { showSavedMenu = false }
                            )
                        } else {
                            state.savedScripts.forEach { entry ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(entry.name, color = TextPrimary, fontSize = 13.sp)
                                                Text("${entry.id}.js", color = TextMuted, fontSize = 10.sp)
                                            }
                                            IconButton(
                                                onClick = {
                                                    showSavedMenu = false
                                                    onDeleteSavedScript(entry.id)
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete Saved Script",
                                                    tint = DangerRed,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        showSavedMenu = false
                                        onLoadSavedScript(entry)
                                    }
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onSave,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("script_save_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = "Save Script",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("script_fullscreen_toggle")
                ) {
                    Icon(
                        imageVector = if (state.isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        contentDescription = if (state.isFullscreen) "Split View" else "Fullscreen Editor",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("script_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Script Editor",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Action & Lifecycle Strip (Run, Stop, Replace Previous, Auto-Run)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PanelDark)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SuccessGreen,
                    modifier = Modifier
                        .clickable(enabled = !state.isExecuting, onClick = onRun)
                        .testTag("script_run_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Run Script",
                            tint = Color.Black,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (state.isExecuting) "Running..." else "Run",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = DangerRed.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .clickable(onClick = onStop)
                        .testTag("script_stop_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Stop & Clean Script",
                            tint = DangerRed,
                            modifier = Modifier.size(15.dp)
                        )
                        Text("Stop/Clean", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = DangerRed)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (state.replacePrevious) BlenderOrange.copy(alpha = 0.2f) else SurfaceElevated,
                    border = BorderStroke(1.dp, if (state.replacePrevious) BlenderOrange else BorderHairline),
                    modifier = Modifier
                        .clickable { onToggleReplacePrevious(!state.replacePrevious) }
                        .testTag("script_replace_previous_toggle")
                ) {
                    Text(
                        text = if (state.replacePrevious) "Replace Prev: ON" else "Replace Prev: OFF",
                        fontSize = 11.sp,
                        color = if (state.replacePrevious) BlenderOrange else TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (state.autoRunOnLoad) StudioCyan.copy(alpha = 0.2f) else SurfaceElevated,
                    border = BorderStroke(1.dp, if (state.autoRunOnLoad) StudioCyan else BorderHairline),
                    modifier = Modifier
                        .clickable { onToggleAutoRunOnLoad(!state.autoRunOnLoad) }
                        .testTag("script_autorun_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkBorder,
                            contentDescription = "Auto Run on Project Load",
                            tint = if (state.autoRunOnLoad) StudioCyan else TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Auto-Run",
                            fontSize = 11.sp,
                            color = if (state.autoRunOnLoad) StudioCyan else TextSecondary
                        )
                    }
                }

                if (state.hasRunningLoop) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SuccessGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .clickable(onClick = onStopAll)
                            .testTag("script_stop_all_chip")
                    ) {
                        Text(
                            text = "LOOP LIVE (${state.activeScripts.count { it.running }}) • Stop All",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            // Code Editor with Line Numbers & Lightweight Syntax Highlighting
            val editorVerticalScroll = rememberScrollState()
            val editorHorizontalScroll = rememberScrollState()
            val lineCount = remember(textFieldValue.text) {
                textFieldValue.text.count { it == '\n' } + 1
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ViewportDark)
                    .verticalScroll(editorVerticalScroll)
                    .padding(vertical = 8.dp)
            ) {
                // Line numbers gutter
                Column(
                    modifier = Modifier
                        .width(36.dp)
                        .padding(end = 6.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    val gutterText = remember(lineCount) {
                        (1..lineCount).joinToString("\n")
                    }
                    Text(
                        text = gutterText,
                        style = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = TextMuted
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(BorderHairline.copy(alpha = 0.5f))
                )

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { next ->
                        textFieldValue = next
                        onCodeChange(next.text)
                    },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = TextPrimary
                    ),
                    cursorBrush = SolidColor(BlenderOrange),
                    visualTransformation = JsSyntaxTransformation,
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(editorHorizontalScroll)
                        .padding(horizontal = 8.dp)
                        .testTag("script_code_textfield")
                )
            }

            HorizontalDivider(color = BorderHairline)

            // Quick Symbol Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceElevated)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QUICK_SYMBOLS.forEach { (label, snippet) ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SurfaceHover,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .clickable { insertAtCursor(snippet) }
                            .testTag("script_sym_${label.replace(" ", "_").replace(".", "")}")
                    ) {
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            // Live Output Console
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 78.dp, max = if (state.isFullscreen) 170.dp else 108.dp)
                    .background(Color(0xFF101318))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceElevated.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "CONSOLE (${state.consoleLogs.size})",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                        state.lastExecutionMs?.let { ms ->
                            Text(
                                text = "${String.format(Locale.US, "%.1f", ms)} ms",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                color = SuccessGreen
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Console Logs",
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    val all = state.consoleLogs.joinToString("\n") { "[${it.level}] ${it.message}" }
                                    clipboard.setText(AnnotatedString(all))
                                }
                                .testTag("script_console_copy")
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Clear",
                            fontSize = 10.sp,
                            color = TextSecondary,
                            modifier = Modifier
                                .clickable(onClick = onClearLogs)
                                .testTag("script_console_clear")
                        )
                    }
                }

                if (state.consoleLogs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Tap ▶ Run to execute script. studio.log() and runtime errors appear here.",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        items(state.consoleLogs) { entry ->
                            val tint = when (entry.level.lowercase()) {
                                "error" -> DangerRed
                                "warn" -> BlenderOrange
                                else -> TextPrimary
                            }
                            Text(
                                text = "[${entry.level.uppercase()}] ${entry.message}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = tint
                            )
                        }
                    }
                }
            }
        }
    }
}
