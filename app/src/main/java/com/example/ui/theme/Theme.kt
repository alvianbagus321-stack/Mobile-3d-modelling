package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MeshForgeDarkColorScheme = darkColorScheme(
    primary = BlenderOrange,
    onPrimary = ViewportDark,
    primaryContainer = BlenderOrangeContainer,
    onPrimaryContainer = BlenderOrangeOnContainer,
    secondary = StudioCyan,
    onSecondary = ViewportDark,
    secondaryContainer = StudioCyanContainer,
    onSecondaryContainer = TextPrimary,
    background = ViewportDark,
    onBackground = TextPrimary,
    surface = PanelDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline,
    outlineVariant = SurfaceHover,
    error = DangerRed,
    errorContainer = DangerContainer,
    onErrorContainer = TextPrimary
)

private val MeshForgeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun MeshForgeTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MeshForgeDarkColorScheme,
        typography = StudioTypography,
        shapes = MeshForgeShapes,
        content = content
    )
}
