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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.PhysicsWorldState
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelDarkTranslucent
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun PhysicsControlBar(
    physics: PhysicsWorldState,
    isBaking: Boolean,
    onTogglePlayPause: () -> Unit,
    onStepFrame: () -> Unit,
    onResetPhysics: () -> Unit,
    onToggleDebugColliders: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onBakeToTimeline: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("physics_control_bar"),
        color = PanelDarkTranslucent,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            1.dp,
            if (physics.playing) Color(0xFF22C55E).copy(alpha = 0.65f) else BorderHairline
        ),
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            PhysicsControlButton(
                icon = if (physics.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (physics.playing) R.string.physics_pause else R.string.physics_play
                ),
                label = if (physics.playing) "Pause" else "Play",
                highlighted = physics.playing,
                highlightColor = Color(0xFF22C55E),
                testTag = "physics_bar_play_pause",
                onClick = onTogglePlayPause
            )

            PhysicsControlButton(
                icon = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.physics_step),
                label = "+1",
                highlighted = false,
                highlightColor = BlenderOrange,
                testTag = "physics_bar_step",
                onClick = onStepFrame
            )

            PhysicsControlButton(
                icon = Icons.Filled.Replay,
                contentDescription = stringResource(R.string.physics_reset),
                label = "Reset",
                highlighted = false,
                highlightColor = BlenderOrange,
                testTag = "physics_bar_reset",
                onClick = onResetPhysics
            )

            PhysicsControlButton(
                icon = Icons.Filled.ViewInAr,
                contentDescription = stringResource(R.string.physics_debug_colliders),
                label = "Wire",
                highlighted = physics.showDebugColliders,
                highlightColor = StudioCyan,
                testTag = "physics_bar_debug_colliders",
                onClick = onToggleDebugColliders
            )

            PhysicsControlButton(
                icon = Icons.Filled.HealthAndSafety,
                contentDescription = stringResource(R.string.physics_diagnose),
                label = "Check",
                highlighted = false,
                highlightColor = Color(0xFFFACC15),
                testTag = "physics_bar_diagnose",
                onClick = onRunDiagnostics
            )

            // Bake to Timeline
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (isBaking) BlenderOrangeContainer else SurfaceElevated)
                    .clickable(enabled = !isBaking, onClick = onBakeToTimeline)
                    .padding(horizontal = 9.dp, vertical = 7.dp)
                    .testTag("physics_bar_bake"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isBaking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = BlenderOrange
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.MovieFilter,
                        contentDescription = stringResource(R.string.physics_bake),
                        tint = BlenderOrange,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = if (isBaking) "Baking…" else "Bake",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBaking) BlenderOrange else TextPrimary
                )
            }

            // Live telemetry chip
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(PanelDark.copy(alpha = 0.8f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "RB ${physics.rigidBodyCount} · FL ${physics.fluidParticleCount}",
                    style = MonoNumericStyle,
                    color = if (physics.fluidParticleCount > 0) StudioCyan else TextMuted
                )
            }
        }
    }
}

@Composable
private fun PhysicsControlButton(
    icon: ImageVector,
    contentDescription: String,
    label: String,
    highlighted: Boolean,
    highlightColor: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = if (highlighted) {
        if (highlightColor == StudioCyan) StudioCyanContainer else highlightColor.copy(alpha = 0.22f)
    } else {
        SurfaceElevated
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 7.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (highlighted) highlightColor else TextPrimary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) highlightColor else TextSecondary
        )
    }
}

@Composable
fun PhysicsDiagnosticsDialog(
    reportText: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PanelDark,
        titleContentColor = TextPrimary,
        textContentColor = TextSecondary,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.HealthAndSafety,
                    contentDescription = null,
                    tint = StudioCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.physics_diagnostics_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = reportText,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("physics_diagnostics_close_button")
            ) {
                Text(stringResource(R.string.action_close), color = BlenderOrange)
            }
        }
    )
}
