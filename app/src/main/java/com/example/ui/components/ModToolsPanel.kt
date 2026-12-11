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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.mods.InstalledMod
import com.example.mods.ModUiControl
import com.example.mods.ModUiControlType
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import java.util.Locale

private val MOD_COLOR_SWATCHES = listOf(
    "#CBD5E1", "#0EA5E9", "#FF5719", "#22D3EE",
    "#4ADE80", "#F472B6", "#FACC15", "#FFFFFF", "#475569"
)

/**
 * Dynamically renders native Material 3 controls directly from `manifest.json` `uiPanel`
 * for every active Mod and routes user interactions to `onAction(actionId, params)` via SceneCommandBus.
 */
@Composable
fun ModToolsPanel(
    mods: List<InstalledMod>,
    controlValues: Map<String, Any>,
    onDispatchModAction: (modId: String, actionId: String, value: Any?) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeUiMods = remember(mods) {
        mods.filter { it.enabled && it.manifest.uiPanel.isNotEmpty() }
    }

    if (activeUiMods.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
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
                    text = stringResource(R.string.mod_tools_empty_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextSecondary
                )
                Text(
                    text = stringResource(R.string.mod_tools_empty_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    var selectedModId by remember(activeUiMods) {
        mutableStateOf(activeUiMods.first().id)
    }
    LaunchedEffect(activeUiMods) {
        if (activeUiMods.none { it.id == selectedModId }) {
            selectedModId = activeUiMods.first().id
        }
    }

    val selectedMod = activeUiMods.firstOrNull { it.id == selectedModId } ?: activeUiMods.first()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Horizontal active mod selector pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            activeUiMods.forEach { mod ->
                val isSelected = mod.id == selectedMod.id
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { selectedModId = mod.id }
                        .testTag("mod_tools_select_${mod.id}"),
                    color = if (isSelected) StudioCyanContainer else SurfaceElevated,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, if (isSelected) StudioCyan else BorderHairline)
                ) {
                    Text(
                        text = mod.manifest.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) StudioCyan else TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Scrollable declarative UI controls for selected mod
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            selectedMod.manifest.uiPanel.forEach { control ->
                val stateKey = "${selectedMod.id}:${control.id}"
                val syncedValue = controlValues[stateKey]
                RenderDeclarativeControl(
                    modId = selectedMod.id,
                    control = control,
                    syncedValue = syncedValue,
                    onDispatch = { value ->
                        onDispatchModAction(selectedMod.id, control.action, value)
                    }
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun RenderDeclarativeControl(
    modId: String,
    control: ModUiControl,
    syncedValue: Any?,
    onDispatch: (Any?) -> Unit
) {
    when (control.type) {
        ModUiControlType.SECTION -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = control.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = BlenderOrange
                )
                HorizontalDivider(color = BorderHairline, thickness = 1.dp)
            }
        }

        ModUiControlType.BUTTON -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onDispatch(true) }
                    .testTag("mod_ctrl_btn_${modId}_${control.id}"),
                color = BlenderOrangeContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BlenderOrange.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = BlenderOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = control.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        ModUiControlType.SLIDER -> {
            val externalVal = (syncedValue as? Number)?.toFloat() ?: control.defaultFloat
            var sliderValue by remember(modId, control.id, externalVal) {
                mutableFloatStateOf(externalVal.coerceIn(control.min, control.max))
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = control.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Text(
                        text = String.format(Locale.US, "%.2f", sliderValue),
                        style = MonoNumericStyle,
                        color = StudioCyan
                    )
                }
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { onDispatch(sliderValue.toDouble()) },
                    valueRange = control.min..control.max,
                    colors = SliderDefaults.colors(
                        thumbColor = StudioCyan,
                        activeTrackColor = StudioCyan,
                        inactiveTrackColor = BorderHairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .testTag("mod_ctrl_slider_${modId}_${control.id}")
                )
            }
        }

        ModUiControlType.TOGGLE -> {
            val checked = (syncedValue as? Boolean) ?: control.defaultBool
            Surface(
                color = SurfaceElevated.copy(alpha = 0.7f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = control.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Switch(
                        checked = checked,
                        onCheckedChange = { next -> onDispatch(next) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ViewportDark,
                            checkedTrackColor = StudioCyan
                        ),
                        modifier = Modifier.testTag("mod_ctrl_toggle_${modId}_${control.id}")
                    )
                }
            }
        }

        ModUiControlType.COLOR -> {
            val hex = (syncedValue as? String)?.takeIf { it.isNotBlank() }
                ?: control.defaultString.ifBlank { "#8FA3B8" }
            ColorPickerSection(
                title = control.label,
                hexColor = hex,
                swatches = MOD_COLOR_SWATCHES,
                showHueBar = false,
                tagPrefix = "mod_ctrl_color_${modId}_${control.id}",
                onColorCommit = { nextHex -> onDispatch(nextHex) }
            )
        }

        ModUiControlType.DROPDOWN -> {
            val currentVal = (syncedValue as? String)?.takeIf { it.isNotBlank() }
                ?: control.defaultString.ifBlank { control.options.firstOrNull()?.value.orEmpty() }
            val currentLabel = control.options.firstOrNull { it.value == currentVal }?.label ?: currentVal
            var expanded by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = control.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .clickable { expanded = true }
                            .testTag("mod_ctrl_dropdown_${modId}_${control.id}"),
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(1.dp, BorderHairline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = currentLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.ArrowDropDown,
                                contentDescription = control.label,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        containerColor = PanelDark
                    ) {
                        control.options.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (option.value == currentVal) StudioCyan else TextPrimary
                                    )
                                },
                                onClick = {
                                    expanded = false
                                    onDispatch(option.value)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
