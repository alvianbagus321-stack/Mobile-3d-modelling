package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Centralized Blender-inspired Obsidian Dark design tokens for the Mobile 3D Studio.
 * Single source of truth for floating chrome surfaces, accent colors, radii, and tabular typography.
 */
object StudioTokens {
    // Deep Obsidian Canvas & Grid
    val ViewportBackground = Color(0xFF0B0D11)
    val ViewportGrid = Color(0xFF1C212B)

    // Floating Glass / Pill Surfaces (0.86 alpha over 3D viewport)
    val GlassSurfaceBase = Color(0xFF14171E)
    val GlassSurface = GlassSurfaceBase.copy(alpha = 0.86f)
    val GlassSurfaceSolid = Color(0xFF14171E)
    val CardSurface = Color(0xFF1B1F29)
    val CardSurfaceHover = Color(0xFF232836)
    val SubtleBorder = Color(0xFF262B36)
    val SubtleDivider = Color(0xFF232834)

    // Primary Accent (Warm Orange)
    val AccentOrange = Color(0xFFFF5A00)
    val AccentOrangeSoft = Color(0xFFFF5A00).copy(alpha = 0.16f)
    val AccentOrangeContainer = Color(0xFF3A1A09)
    val OnAccentOrange = Color(0xFFFFFFFF)

    // Secondary Technical Accent (Edit Mode / Selection)
    val AccentCyan = Color(0xFF38BDF8)
    val AccentCyanContainer = Color(0xFF112C3C)

    // Status Indicators
    val StatusOnline = Color(0xFF22C55E)
    val StatusOnlineContainer = Color(0xFF11291B)
    val StatusWarning = Color(0xFFF59E0B)
    val StatusError = Color(0xFFEF4444)

    // Axis Accents (Scrubbable Number Fields & Gizmo)
    val AxisX = Color(0xFFEF4444)
    val AxisY = Color(0xFF22C55E)
    val AxisZ = Color(0xFF3B82F6)

    // Text Hierarchy
    val TextHigh = Color(0xFFF1F5F9)
    val TextMedium = Color(0xFF94A3B8)
    val TextLow = Color(0xFF64748B)

    // Shapes & Metrics
    val PillShape = RoundedCornerShape(16.dp)
    val CapsuleShape = RoundedCornerShape(999.dp)
    val ControlShape = RoundedCornerShape(10.dp)
    val SmallChipShape = RoundedCornerShape(8.dp)
    val SheetTopShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    val SideDrawerShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp)

    val TopBarHeight = 46.dp
    val LeftToolRailWidth = 48.dp
    val RightNavRailWidth = 56.dp
    val SideInspectorWidth = 300.dp
    val TimelineCollapsedHeight = 40.dp
    val TouchTargetMin = 42.dp

    // Crisp Tabular Typography (prevents layout jitter for FPS, Frame, Transform X/Y/Z)
    val TabularLabel = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )

    val TabularCompact = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )

    val TabularMono = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )

    val TabularMonoMicro = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
}
