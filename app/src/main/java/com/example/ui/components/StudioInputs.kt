package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.StudioTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Translucent Obsidian Glass surface used consistently across floating studio pills,
 * rails, and contextual action bars.
 */
@Composable
fun FloatingGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = StudioTokens.PillShape,
    borderColor: Color = StudioTokens.SubtleBorder,
    containerColor: Color = StudioTokens.GlassSurface,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 4.dp,
        content = content
    )
}

/**
 * Thumb-friendly Blender-style scrubbable numeric field:
 * - Horizontal finger drag scrubs smoothly along the step increment.
 * - Single tap opens a compact precision numeric keypad dialog.
 * - Uses tabular numerals (`tnum`) to prevent layout jitter.
 */
@Composable
fun ScrubbableNumberField(
    label: String,
    accentColor: Color,
    value: Float,
    step: Float = 0.1f,
    decimals: Int = 2,
    suffix: String = "",
    minValue: Float = -10000f,
    maxValue: Float = 10000f,
    defaultValue: Float = 0f,
    enabled: Boolean = true,
    testTag: String,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubValue by remember { mutableFloatStateOf(value) }
    var accumulatedDragPx by remember { mutableFloatStateOf(0f) }
    var showPrecisionDialog by remember { mutableStateOf(false) }

    val latestValue by rememberUpdatedState(value)
    val latestStep by rememberUpdatedState(step)
    val latestEnabled by rememberUpdatedState(enabled)
    val latestOnChange by rememberUpdatedState(onValueChange)

    LaunchedEffect(value, isScrubbing) {
        if (!isScrubbing) {
            scrubValue = value
        }
    }

    val displayValue = if (isScrubbing) scrubValue else value
    val cleanDisplay = if (abs(displayValue) < 0.0005f) 0f else displayValue
    val formatted = remember(cleanDisplay, decimals, suffix) {
        String.format(Locale.US, "%.${decimals}f%s", cleanDisplay, suffix)
    }

    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(StudioTokens.ControlShape)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { showPrecisionDialog = true },
                    onDoubleTap = { latestOnChange(defaultValue) }
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = {
                        isScrubbing = true
                        scrubValue = latestValue
                        accumulatedDragPx = 0f
                    },
                    onDragEnd = {
                        isScrubbing = false
                        latestOnChange(roundValue(scrubValue, decimals))
                    },
                    onDragCancel = {
                        isScrubbing = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!latestEnabled) return@detectHorizontalDragGestures
                        change.consume()
                        accumulatedDragPx += dragAmount
                        val sensitivityPx = 14f
                        val deltaSteps = accumulatedDragPx / sensitivityPx
                        if (abs(deltaSteps) >= 0.25f) {
                            val next = (scrubValue + deltaSteps * latestStep)
                                .coerceIn(minValue, maxValue)
                            scrubValue = next
                            accumulatedDragPx = 0f
                            latestOnChange(roundValue(next, decimals))
                        }
                    }
                )
            }
            .testTag(testTag),
        color = if (enabled) StudioTokens.CardSurface else StudioTokens.CardSurface.copy(alpha = 0.45f),
        shape = StudioTokens.ControlShape,
        border = BorderStroke(
            width = if (isScrubbing) 1.5.dp else 1.dp,
            color = if (isScrubbing) accentColor else StudioTokens.SubtleBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left color accent bar (Red X / Green Y / Blue Z)
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(if (enabled) accentColor else accentColor.copy(alpha = 0.4f))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) accentColor else StudioTokens.TextLow,
                maxLines = 1
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = formatted,
                style = StudioTokens.TabularMono,
                color = if (enabled) StudioTokens.TextHigh else StudioTokens.TextLow,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 7.dp)
            )
        }
    }

    if (showPrecisionDialog) {
        PrecisionNumberDialog(
            title = "Set $label",
            initialValue = value,
            step = step,
            decimals = decimals,
            defaultValue = defaultValue,
            minValue = minValue,
            maxValue = maxValue,
            accentColor = accentColor,
            onDismiss = { showPrecisionDialog = false },
            onConfirm = { parsed ->
                showPrecisionDialog = false
                onValueChange(roundValue(parsed.coerceIn(minValue, maxValue), decimals))
            }
        )
    }
}

@Composable
private fun PrecisionNumberDialog(
    title: String,
    initialValue: Float,
    step: Float,
    decimals: Int,
    defaultValue: Float,
    minValue: Float,
    maxValue: Float,
    accentColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    var inputText by remember(initialValue) {
        mutableStateOf(String.format(Locale.US, "%.${decimals}f", initialValue))
    }

    fun applyParsed() {
        val parsed = inputText.trim().replace(',', '.').toFloatOrNull()
        if (parsed != null) {
            onConfirm(parsed)
        } else {
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioTokens.GlassSurfaceSolid,
        titleContentColor = StudioTokens.TextHigh,
        textContentColor = StudioTokens.TextMedium,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = accentColor
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { if (it.length <= 12) inputText = it },
                    singleLine = true,
                    textStyle = StudioTokens.TabularMono.copy(color = StudioTokens.TextHigh),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { applyParsed() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = StudioTokens.SubtleBorder,
                        focusedContainerColor = StudioTokens.CardSurface,
                        unfocusedContainerColor = StudioTokens.CardSurface,
                        cursorColor = StudioTokens.AccentOrange
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("precision_number_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val cur = inputText.replace(',', '.').toFloatOrNull() ?: initialValue
                    QuickStepChip(
                        label = "-${trimStep(step)}",
                        onClick = {
                            val next = (cur - step).coerceIn(minValue, maxValue)
                            inputText = String.format(Locale.US, "%.${decimals}f", next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    QuickStepChip(
                        label = "Reset",
                        onClick = {
                            inputText = String.format(Locale.US, "%.${decimals}f", defaultValue)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    QuickStepChip(
                        label = "+${trimStep(step)}",
                        onClick = {
                            val next = (cur + step).coerceIn(minValue, maxValue)
                            inputText = String.format(Locale.US, "%.${decimals}f", next)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { applyParsed() },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioTokens.AccentOrange,
                    contentColor = StudioTokens.OnAccentOrange
                ),
                shape = StudioTokens.ControlShape,
                modifier = Modifier.testTag("precision_number_confirm")
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = StudioTokens.TextMedium)
            }
        }
    )
}

@Composable
private fun QuickStepChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(34.dp)
            .clip(StudioTokens.SmallChipShape)
            .clickable(onClick = onClick),
        color = StudioTokens.CardSurface,
        shape = StudioTokens.SmallChipShape,
        border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = StudioTokens.TabularCompact,
                color = StudioTokens.TextHigh
            )
        }
    }
}

/**
 * Slim high-density slider with warm orange thumb/active bar, right-aligned tabular readout,
 * and double-tap-to-reset back to [defaultValue].
 */
@Composable
fun CompactSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    defaultValue: Float = valueRange.start,
    decimals: Int = 2,
    suffix: String = "",
    accentColor: Color = StudioTokens.AccentOrange,
    testTag: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latestDefault by rememberUpdatedState(defaultValue)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        latestOnChange(latestDefault)
                        latestOnFinished()
                    }
                )
            },
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = StudioTokens.TabularCompact,
                color = StudioTokens.TextMedium
            )
            Text(
                text = String.format(Locale.US, "%.${decimals}f%s", value, suffix),
                style = StudioTokens.TabularMonoMicro,
                color = StudioTokens.TextHigh
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = StudioTokens.SubtleBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .testTag(testTag)
        )
    }
}

private fun roundValue(v: Float, decimals: Int): Float {
    val factor = when (decimals) {
        0 -> 1f
        1 -> 10f
        2 -> 100f
        else -> 1000f
    }
    return round(v * factor) / factor
}

private fun trimStep(step: Float): String {
    return if (step == step.toInt().toFloat()) {
        step.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", step).trimEnd('0').trimEnd('.')
    }
}
