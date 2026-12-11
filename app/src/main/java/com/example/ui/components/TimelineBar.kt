package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AnimationTimelineState
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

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

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (timeline.playing) SuccessGreen.copy(alpha = 0.65f) else BorderHairline
        ),
        tonalElevation = 5.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Compact Transport Header (always visible)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TimelineIconButton(
                    icon = if (timeline.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(
                        if (timeline.playing) R.string.timeline_pause else R.string.timeline_play
                    ),
                    tint = if (timeline.playing) SuccessGreen else TextPrimary,
                    bg = if (timeline.playing) SuccessGreen.copy(alpha = 0.16f) else SurfaceElevated,
                    testTag = "timeline_play_pause_button",
                    onClick = onTogglePlayPause
                )

                TimelineIconButton(
                    icon = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.timeline_stop),
                    tint = TextPrimary,
                    bg = SurfaceElevated,
                    testTag = "timeline_stop_button",
                    onClick = onStopAndRewind
                )

                TimelineIconButton(
                    icon = Icons.Filled.Loop,
                    contentDescription = stringResource(R.string.timeline_loop),
                    tint = if (timeline.loop) StudioCyan else TextMuted,
                    bg = if (timeline.loop) StudioCyanContainer else SurfaceElevated,
                    testTag = "timeline_loop_button",
                    onClick = onToggleLoop
                )

                TimelineIconButton(
                    icon = Icons.Filled.Diamond,
                    contentDescription = stringResource(R.string.timeline_keyframe),
                    tint = when {
                        !hasActiveObject -> TextMuted.copy(alpha = 0.45f)
                        hasKeyOnCurrent -> BlenderOrange
                        else -> TextPrimary
                    },
                    bg = if (hasKeyOnCurrent && hasActiveObject) BlenderOrangeContainer else SurfaceElevated,
                    testTag = "timeline_keyframe_button",
                    onClick = onToggleKeyframe
                )

                Spacer(modifier = Modifier.width(2.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "F${timeline.currentFrame} / ${timeline.endFrame}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "${timeline.fps}fps • ${timeline.totalKeyframes} key • ${vfxTriggerFrames.size} vfx",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceElevated)
                        .clickable(onClick = onToggleExpanded)
                        .testTag("timeline_expand_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isExpanded) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                        contentDescription = stringResource(R.string.timeline_expand),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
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

                    // FPS & Length Quick Pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "FPS",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            listOf(24, 30, 60).forEach { fpsOpt ->
                                TimelineMiniPill(
                                    label = "$fpsOpt",
                                    selected = timeline.fps == fpsOpt,
                                    testTag = "timeline_fps_$fpsOpt",
                                    onClick = { onSetFps(fpsOpt) }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Len",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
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
        val pad = 14f
        val usable = (width - pad * 2f).coerceAtLeast(1f)
        val norm = ((x - pad) / usable).coerceIn(0f, 1f)
        return (latestStart + (norm * latestSpan).roundToInt()).coerceIn(latestStart, latestStart + latestSpan)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(SurfaceElevated.copy(alpha = 0.72f))
            .testTag("timeline_scrubber")
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    latestOnSeek(mapXToFrame(offset.x, size.width.toFloat()))
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    latestOnSeek(mapXToFrame(change.position.x, size.width.toFloat()))
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val pad = 14f
            val usableW = (size.width - pad * 2f).coerceAtLeast(1f)
            val cy = size.height * 0.5f

            fun xForFrame(frame: Int): Float {
                val t = ((frame - startFrame).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                return pad + t * usableW
            }

            // Track background
            drawRoundRect(
                color = BorderHairline,
                topLeft = Offset(pad, cy - 2.5f),
                size = Size(usableW, 5f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Active progress bar
            val curX = xForFrame(currentFrame)
            drawRoundRect(
                color = BlenderOrange.copy(alpha = 0.85f),
                topLeft = Offset(pad, cy - 2.5f),
                size = Size((curX - pad).coerceAtLeast(0f), 5f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Frame tick lines every 10 frames (or 20 if span > 150)
            val tickStep = if (span > 150) 20 else 10
            var tick = ((startFrame + tickStep - 1) / tickStep) * tickStep
            while (tick <= endFrame) {
                val tx = xForFrame(tick)
                drawLine(
                    color = TextMuted.copy(alpha = 0.45f),
                    start = Offset(tx, cy - 7f),
                    end = Offset(tx, cy + 7f),
                    strokeWidth = 1.5f
                )
                tick += tickStep
            }

            // VFX trigger markers (top cyan dots)
            vfxTriggerFrames.forEach { vf ->
                if (vf in startFrame..endFrame) {
                    val vx = xForFrame(vf)
                    drawCircle(
                        color = StudioCyan,
                        radius = 4.2f,
                        center = Offset(vx, 7.5f)
                    )
                }
            }

            // Keyframe diamond markers (bottom track)
            keyframeFrames.forEach { kf ->
                if (kf in startFrame..endFrame) {
                    val kx = xForFrame(kf)
                    val ky = size.height - 7.5f
                    val r = 4.8f
                    val path = Path().apply {
                        moveTo(kx, ky - r)
                        lineTo(kx + r, ky)
                        lineTo(kx, ky + r)
                        lineTo(kx - r, ky)
                        close()
                    }
                    val color = if (kf in activeObjectKeyframes) BlenderOrange else TextPrimary.copy(alpha = 0.8f)
                    drawPath(path = path, color = color)
                }
            }

            // Playhead needle + thumb
            drawLine(
                color = Color.White,
                start = Offset(curX, 3f),
                end = Offset(curX, size.height - 3f),
                strokeWidth = 2.5f
            )
            drawCircle(
                color = BlenderOrange,
                radius = 6.5f,
                center = Offset(curX, cy)
            )
            drawCircle(
                color = Color.White,
                radius = 2.8f,
                center = Offset(curX, cy)
            )
        }
    }
}

@Composable
private fun TimelineIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    bg: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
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
            .background(if (selected) BlenderOrangeContainer else SurfaceElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 3.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) BlenderOrange else TextSecondary
        )
    }
}
