package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.StudioTokens
import com.example.viewmodel.StudioMainTab

private data class MainTabSpec(
    val tab: StudioMainTab,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    MainTabSpec(StudioMainTab.SCENE, "Scene", Icons.Filled.ViewInAr, "nav_tab_scene"),
    MainTabSpec(StudioMainTab.INSPECT, "Inspect", Icons.Filled.Tune, "nav_tab_inspect"),
    MainTabSpec(StudioMainTab.FX, "FX", Icons.Filled.AutoAwesome, "nav_tab_fx"),
    MainTabSpec(StudioMainTab.SCRIPT, "Script", Icons.Filled.Code, "nav_tab_script"),
    MainTabSpec(StudioMainTab.MCP, "MCP", Icons.Filled.Memory, "nav_tab_mcp")
)

/**
 * Portrait 5-tab Bottom Navigation Dock with centered drag handle and safe navigation bar padding.
 */
@Composable
fun PortraitBottomNavDock(
    activeTab: StudioMainTab?,
    isMcpRunning: Boolean,
    hasActiveScriptLoop: Boolean,
    onSelectTab: (StudioMainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = StudioTokens.GlassSurfaceSolid.copy(alpha = 0.96f),
        shape = StudioTokens.SheetTopShape,
        border = BorderStroke(1.dp, StudioTokens.SubtleBorder),
        tonalElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 6.dp, bottom = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Subtle centered pill handle
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(3.5.dp)
                    .clip(StudioTokens.CapsuleShape)
                    .background(StudioTokens.TextLow.copy(alpha = 0.55f))
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MAIN_TABS.forEach { spec ->
                    val selected = activeTab == spec.tab
                    val showLiveDot = (spec.tab == StudioMainTab.MCP && isMcpRunning) ||
                        (spec.tab == StudioMainTab.SCRIPT && hasActiveScriptLoop)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(StudioTokens.ControlShape)
                            .clickable { onSelectTab(spec.tab) }
                            .padding(vertical = 5.dp)
                            .testTag(spec.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = spec.label,
                                tint = if (selected) StudioTokens.AccentOrange else StudioTokens.TextMedium,
                                modifier = Modifier.size(20.dp)
                            )
                            if (showLiveDot) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(StudioTokens.StatusOnline)
                                )
                            }
                        }
                        Text(
                            text = spec.label,
                            style = StudioTokens.TabularCompact.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) StudioTokens.AccentOrange else StudioTokens.TextMedium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Landscape slim 56dp Right Vertical Navigation Rail matching Reference Mockups 1 & 3.
 * Features an active orange accent bar on the left edge of the selected tab.
 */
@Composable
fun LandscapeRightNavRail(
    activeTab: StudioMainTab?,
    isMcpRunning: Boolean,
    hasActiveScriptLoop: Boolean,
    onSelectTab: (StudioMainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .width(StudioTokens.RightNavRailWidth)
            .fillMaxHeight(),
        color = StudioTokens.GlassSurfaceSolid.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, StudioTokens.SubtleBorder),
        tonalElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
        ) {
            // Subtle center-left rail grip pill when no tab is active
            if (activeTab == null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 3.dp)
                        .width(3.dp)
                        .height(34.dp)
                        .clip(StudioTokens.CapsuleShape)
                        .background(StudioTokens.TextLow.copy(alpha = 0.55f))
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                MAIN_TABS.forEach { spec ->
                    val selected = activeTab == spec.tab
                    val showLiveDot = (spec.tab == StudioMainTab.MCP && isMcpRunning) ||
                        (spec.tab == StudioMainTab.SCRIPT && hasActiveScriptLoop)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clickable { onSelectTab(spec.tab) }
                            .testTag(spec.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(topEnd = 3.dp, bottomEnd = 3.dp))
                                    .background(StudioTokens.AccentOrange)
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Icon(
                                    imageVector = spec.icon,
                                    contentDescription = spec.label,
                                    tint = if (selected) StudioTokens.AccentOrange else StudioTokens.TextMedium,
                                    modifier = Modifier.size(20.dp)
                                )
                                if (showLiveDot) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(StudioTokens.StatusOnline)
                                    )
                                }
                            }
                            Text(
                                text = spec.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (selected) StudioTokens.AccentOrange else StudioTokens.TextMedium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Portrait Draggable Bottom Sheet Container (default ~44% height, draggable up to ~86% or swipe-down to close).
 */
@Composable
fun PortraitDraggableSheet(
    visible: Boolean,
    maxScreenHeight: Dp,
    sheetFraction: Float,
    onSheetFractionChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val maxHeightPx = with(density) { maxScreenHeight.toPx().coerceAtLeast(300f) }
    val latestFraction by rememberUpdatedState(sheetFraction)
    val latestOnFractionChange by rememberUpdatedState(onSheetFractionChange)
    val latestOnDismiss by rememberUpdatedState(onDismiss)

    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = modifier
    ) {
        val targetHeight = (maxScreenHeight * sheetFraction.coerceIn(0.36f, 0.86f)).coerceAtLeast(240.dp)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(targetHeight),
            color = StudioTokens.GlassSurfaceSolid.copy(alpha = 0.96f),
            shape = StudioTokens.SheetTopShape,
            border = BorderStroke(1.dp, StudioTokens.SubtleBorder),
            tonalElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Drag Handle Bar (drag up/down to resize or swipe down to dismiss)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .pointerInput(maxHeightPx) {
                            detectVerticalDragGestures(
                                onDragStart = { dragAccumulatedPx = 0f },
                                onDragEnd = {
                                    if (latestFraction < 0.37f && dragAccumulatedPx > 40f) {
                                        latestOnDismiss()
                                        latestOnFractionChange(0.44f)
                                    } else {
                                        // Snap smoothly to medium (0.44) or tall (0.82)
                                        val snapped = if (latestFraction > 0.62f) 0.82f else 0.44f
                                        latestOnFractionChange(snapped)
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    dragAccumulatedPx += dragAmount
                                    val deltaFraction = -dragAmount / maxHeightPx
                                    latestOnFractionChange((latestFraction + deltaFraction).coerceIn(0.32f, 0.86f))
                                }
                            )
                        }
                        .testTag("portrait_sheet_drag_handle"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(StudioTokens.CapsuleShape)
                            .background(StudioTokens.TextLow.copy(alpha = 0.65f))
                    )
                }

                HorizontalDivider(color = StudioTokens.SubtleBorder.copy(alpha = 0.6f))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    content()
                }
            }
        }
    }
}

/**
 * Landscape Right Side Inspector Drawer (300dp wide) sliding smoothly beside the 56dp Right Rail.
 */
@Composable
fun LandscapeSideDrawer(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInHorizontally { it },
        exit = fadeOut() + slideOutHorizontally { it },
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .width(StudioTokens.SideInspectorWidth)
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = StudioTokens.GlassSurfaceSolid.copy(alpha = 0.96f),
            shape = StudioTokens.SideDrawerShape,
            border = BorderStroke(1.dp, StudioTokens.SubtleBorder),
            tonalElevation = 10.dp
        ) {
            content()
        }
    }
}

/**
 * Clean header wrapper for Scene Hierarchy panel so all 5 tabs share consistent chrome.
 */
@Composable
fun ScenePanelContainer(
    objectCount: Int,
    onClosePanel: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Scene",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTokens.TextHigh
                )
                Surface(
                    color = StudioTokens.CardSurface,
                    shape = StudioTokens.SmallChipShape,
                    border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
                ) {
                    Text(
                        text = "$objectCount",
                        style = StudioTokens.TabularMonoMicro,
                        color = StudioTokens.TextMedium,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(StudioTokens.SmallChipShape)
                    .clickable(onClick = onClosePanel)
                    .testTag("scene_close_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Scene Panel",
                    tint = StudioTokens.TextMedium,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        HorizontalDivider(color = StudioTokens.SubtleBorder.copy(alpha = 0.6f))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            content()
        }
    }
}
