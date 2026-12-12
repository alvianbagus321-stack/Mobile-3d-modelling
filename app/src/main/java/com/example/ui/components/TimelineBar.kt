package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AnimationTimelineState
import com.example.ui.theme.StudioTokens
import kotlin.math.roundToInt

/**
 * Collapsible Obsidian Glass Timeline Capsule:
 * - Collapsed (Default): Slim 40dp capsule with Play/Pause, tabular "F0 / 120", interactive mini orange scrubber, and expand chevron.
 * - Expanded: Smoothly opens full keyframe diamond track, Stop/Loop/Keyframe actions, and FPS/Length presets.
 */
@Composable
fun TimelineBar(
    timeline: AnimationTimelineState,
    vfxTriggerFrames: List<Int>,
    hasActiveObject: Boolean,
    isExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopAndRewind: () -> Unit,
    onToggleLoop: () -> Unit,
    onSeekFrame: (Int) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetEndFrame: (Int) -> Unit,
    onToggleKeyframe: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasKeyOnCurrent = timeline.currentFrame in timeline.activeObjectKeyframeFrames
    val activeKeySet = timeline.activeObjectKeyframeFrames.toSet()

    FloatingGlassSurface(
        modifier = modifier.fillMaxWidth(),
        shape = if (isExpanded) StudioTokens.PillShape else RoundedCornerShape(20.dp),
        borderColor = if (timeline.playing) {
            StudioTokens.StatusOnline.copy(alpha = 0.6f)
        } else {
            StudioTokens.SubtleBorder
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Collapsed Capsule Row (40dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(StudioTokens.TimelineCollapsedHeight)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Play / Pause button
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (timeline.playing) StudioTokens.StatusOnlineContainer else Color.Transparent
                        )
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("timeline_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (timeline.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (timeline.playing) R.string.timeline_pause else R.string.timeline_play
                        ),
                        tint = if (timeline.playing) StudioTokens.StatusOnline else StudioTokens.TextHigh,
                        modifier = Modifier.size(19.dp)
                    )
                }

                // Frame readout + slim interactive scrubber right inside collapsed capsule
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = StudioTokens.TextHigh, fontWeight = FontWeight.SemiBold)) {
                                append("F${timeline.currentFrame}")
                            }
                            withStyle(SpanStyle(color = StudioTokens.TextMedium, fontWeight = FontWeight.Normal)) {
                                append(" / ${timeline.endFrame}")
                            }
                        },
                        style = StudioTokens.TabularCompact,
                        maxLines = 1
                    )
                    if (!isExpanded) {
                        SlimCapsuleScrubber(
                            startFrame = timeline.startFrame,
                            endFrame = timeline.endFrame,
                            currentFrame = timeline.currentFrame,
                            onSeekFrame = onSeekFrame
                        )
                    }
                }

                // Expand / Collapse Chevron
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleExpanded)
                        .testTag("timeline_expand_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = stringResource(R.string.timeline_expand),
                        tint = StudioTokens.TextMedium,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Expanded Keyframe & Transport Drawer
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TimelineScrubberTrack(
                        startFrame = timeline.startFrame,
                        endFrame = timeline.endFrame,
                        currentFrame = timeline.currentFrame,
                        keyframeFrames = timeline.keyframeFrames,
                        activeObjectKeyframes = activeKeySet,
                        vfxTriggerFrames = vfxTriggerFrames,
                        onSeekFrame = onSeekFrame
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Transport secondary buttons: Rewind, Loop, Keyframe
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TimelineMiniIcon(
                                icon = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.timeline_stop),
                                tint = StudioTokens.TextHigh,
                                bg = StudioTokens.CardSurface,
                                testTag = "timeline_stop_button",
                                onClick = onStopAndRewind
                            )
                            TimelineMiniIcon(
                                icon = Icons.Filled.Loop,
                                contentDescription = stringResource(R.string.timeline_loop),
                                tint = if (timeline.loop) StudioTokens.AccentCyan else StudioTokens.TextLow,
                                bg = if (timeline.loop) StudioTokens.AccentCyanContainer else StudioTokens.CardSurface,
                                testTag = "timeline_loop_button",
                                onClick = onToggleLoop
                            )
                            TimelineMiniIcon(
                                icon = Icons.Filled.Diamond,
                                contentDescription = stringResource(R.string.timeline_keyframe),
                                tint = when {
                                    !hasActiveObject -> StudioTokens.TextLow.copy(alpha = 0.45f)
                                    hasKeyOnCurrent -> StudioTokens.AccentOrange
                                    else -> StudioTokens.TextHigh
                                },
                                bg = if (hasKeyOnCurrent && hasActiveObject) StudioTokens.AccentOrangeContainer else StudioTokens.CardSurface,
                                testTag = "timeline_keyframe_button",
                                onClick = onToggleKeyframe
                            )
                        }

                        // FPS & End-Frame compact selectors
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(24, 30, 60).forEach { fpsOpt ->
                                TimelineMiniPill(
                                    label = "${fpsOpt}fps",
                                    selected = timeline.fps == fpsOpt,
                                    testTag = "timeline_fps_$fpsOpt",
                                    onClick = { onSetFps(fpsOpt) }
                                )
                            }
                            Spacer(modifier = Modifier.width(2.dp))
                            listOf(60, 120, 240).forEach { lenOpt ->
                                TimelineMiniPill(
                                    label = "${lenOpt}f",
                                    selected = timeline.endFrame == lenOpt,
                                    testTag = "timeline_end_$lenOpt",
                                    onClick = { onSetEndFrame(lenOpt) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlimCapsuleScrubber(
    startFrame: Int,
    endFrame: Int,
    currentFrame: Int,
    onSeekFrame: (Int) -> Unit
) {
    val span = (endFrame - startFrame).coerceAtLeast(1)
    val latestStart by rememberUpdatedState(startFrame)
    val latestSpan by rememberUpdatedState(span)
    val latestOnSeek by rememberUpdatedState(onSeekFrame)

    fun mapX(x: Float, width: Float): Int {
        val pad = 6f
        val usable = (width - pad * 2f).coerceAtLeast(1f)
        val t = ((x - pad) / usable).coerceIn(0f, 1f)
        return (latestStart + (t * latestSpan).roundToInt()).coerceIn(latestStart, latestStart + latestSpan)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
            .testTag("timeline_mini_scrubber")
            .pointerInput(Unit) {
                detectTapGestures { offset -> latestOnSeek(mapX(offset.x, size.width.toFloat())) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    latestOnSeek(mapX(change.position.x, size.width.toFloat()))
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val pad = 6f
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cy = size.height * 0.5f
            val t = ((currentFrame - startFrame).toFloat() / span.toFloat()).coerceIn(0f, 1f)
            val cx = pad + t * usableW

            drawRoundRect(
                color = StudioTokens.SubtleBorder,
                topLeft = Offset(pad, cy - 1.5f),
                size = Size(usableW, 3f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRoundRect(
                color = StudioTokens.AccentOrange,
                topLeft = Offset(pad, cy - 1.5f),
                size = Size((cx - pad).coerceAtLeast(0f), 3f),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawCircle(
                color = StudioTokens.AccentOrange,
                radius = 5.2f,
                center = Offset(cx, cy)
            )
        }
    }
}

@Composable
private fun TimelineScrubberTrack(
    startFrame: Int,
    endFrame: Int,
    currentFrame: Int,
    keyframeFrames: List<Int>,
    activeObjectKeyframes: Set<Int>,
    vfxTriggerFrames: List<Int>,
    onSeekFrame: (Int) -> Unit
) {
    val span = (endFrame - startFrame).coerceAtLeast(1)
    val latestStart by rememberUpdatedState(startFrame)
    val latestSpan by rememberUpdatedState(span)
    val latestOnSeek by rememberUpdatedState(onSeekFrame)

    fun mapXToFrame(x: Float, width: Float): Int {
        val pad = 12f
        val usable = (width - pad * 2f).coerceAtLeast(1f)
        val norm = ((x - pad) / usable).coerceIn(0f, 1f)
        return (latestStart + (norm * latestSpan).roundToInt()).coerceIn(latestStart, latestStart + latestSpan)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(StudioTokens.ControlShape)
            .background(StudioTokens.CardSurface)
            .testTag("timeline_scrubber")
            .pointerInput(Unit) {
                detectTapGestures { offset -> latestOnSeek(mapXToFrame(offset.x, size.width.toFloat())) }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    latestOnSeek(mapXToFrame(change.position.x, size.width.toFloat()))
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val pad = 12f
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cy = size.height * 0.5f

            fun xForFrame(frame: Int): Float {
                val t = ((frame - startFrame).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                return pad + t * usableW
            }

            drawRoundRect(
                color = StudioTokens.SubtleBorder,
                topLeft = Offset(pad, cy - 2f),
                size = Size(usableW, 4f),
                cornerRadius = CornerRadius(2f, 2f)
            )

            val curX = xForFrame(currentFrame)
            drawRoundRect(
                color = StudioTokens.AccentOrange,
                topLeft = Offset(pad, cy - 2f),
                size = Size((curX - pad).coerceAtLeast(0f), 4f),
                cornerRadius = CornerRadius(2f, 2f)
            )

            vfxTriggerFrames.forEach { vf ->
                if (vf in startFrame..endFrame) {
                    drawCircle(
                        color = StudioTokens.AccentCyan,
                        radius = 3.6f,
                        center = Offset(xForFrame(vf), 7f)
                    )
                }
            }

            keyframeFrames.forEach { kf ->
                if (kf in startFrame..endFrame) {
                    val kx = xForFrame(kf)
                    val ky = size.height - 7f
                    val r = 4.4f
                    val path = Path().apply {
                        moveTo(kx, ky - r)
                        lineTo(kx + r, ky)
                        lineTo(kx, ky + r)
                        lineTo(kx - r, ky)
                        close()
                    }
                    val color = if (kf in activeObjectKeyframes) StudioTokens.AccentOrange else StudioTokens.TextHigh.copy(alpha = 0.8f)
                    drawPath(path = path, color = color)
                }
            }

            drawLine(
                color = Color.White,
                start = Offset(curX, 4f),
                end = Offset(curX, size.height - 4f),
                strokeWidth = 2f
            )
            drawCircle(
                color = StudioTokens.AccentOrange,
                radius = 6f,
                center = Offset(curX, cy)
            )
        }
    }
}

@Composable
private fun TimelineMiniIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    bg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(StudioTokens.SmallChipShape)
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun TimelineMiniPill(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) StudioTokens.AccentOrangeContainer else StudioTokens.CardSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = StudioTokens.TabularMonoMicro.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) StudioTokens.AccentOrange else StudioTokens.TextMedium
        )
    }
}
