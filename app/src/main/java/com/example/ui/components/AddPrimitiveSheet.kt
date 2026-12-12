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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ParticleEmitterConfig
import com.example.data.PrimitiveParams
import com.example.data.PrimitiveType
import com.example.ui.theme.StudioTokens
import kotlin.math.roundToInt

private enum class AddMenuCategory(val label: String, val icon: ImageVector) {
    MESH("Mesh", Icons.Filled.ViewInAr),
    LIGHT_CAM("Light & Cam", Icons.Filled.WbSunny),
    FX_PARTICLE("FX & Particle", Icons.Filled.AutoAwesome),
    PHYSICS_FLUID("Physics & Fluid", Icons.Filled.Science)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPrimitiveSheet(
    onAddPrimitive: (PrimitiveParams) -> Unit,
    onAddLight: (PrimitiveType) -> Unit = {},
    onAddParticleEmitter: (String) -> Unit = {},
    onQuickLiquidSetup: (String) -> Unit = {},
    onAddFluidHelper: (String) -> Unit = {},
    onAddForceField: (String) -> Unit = {},
    onSpawnVfxPreset: (String) -> Unit = {},
    onResetCamera: () -> Unit = {},
    onFrameSelected: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeCategory by remember { mutableStateOf(AddMenuCategory.MESH) }
    var showMeshCustomParams by remember { mutableStateOf(false) }

    var selectedType by remember { mutableStateOf(PrimitiveType.CUBE) }
    var segmentsA by remember(selectedType) { mutableIntStateOf(selectedType.defaultSegmentsA) }
    var segmentsB by remember(selectedType) { mutableIntStateOf(selectedType.defaultSegmentsB) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioTokens.GlassSurfaceSolid,
        contentColor = StudioTokens.TextHigh,
        shape = StudioTokens.SheetTopShape
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Add to Scene",
                    style = MaterialTheme.typography.titleMedium,
                    color = StudioTokens.TextHigh
                )
                Text(
                    text = "2-Tap Quick Create",
                    style = StudioTokens.TabularCompact,
                    color = StudioTokens.TextLow
                )
            }

            // 4-Category Pill Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(StudioTokens.ControlShape)
                    .background(StudioTokens.CardSurface)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AddMenuCategory.entries.forEach { category ->
                    val selected = activeCategory == category
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                            .clip(StudioTokens.SmallChipShape)
                            .background(if (selected) StudioTokens.AccentOrange else Color.Transparent)
                            .clickable { activeCategory = category }
                            .testTag("add_category_${category.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = category.label,
                            style = StudioTokens.TabularCompact.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) StudioTokens.OnAccentOrange else StudioTokens.TextMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Category Body
            when (activeCategory) {
                AddMenuCategory.MESH -> {
                    val meshTypes = PrimitiveType.creatablePrimitives
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        meshTypes.chunked(3).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { type ->
                                    AddIconCard(
                                        icon = primitiveIconFor(type),
                                        label = type.displayName,
                                        accent = StudioTokens.AccentOrange,
                                        selected = showMeshCustomParams && selectedType == type,
                                        testTag = "add_primitive_${type.wireName}",
                                        onClick = {
                                            selectedType = type
                                            if (!showMeshCustomParams) {
                                                onAddPrimitive(PrimitiveParams(type = type))
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Optional Custom Geometry Parameters Accordion
                        Surface(
                            color = StudioTokens.CardSurface,
                            shape = StudioTokens.ControlShape,
                            border = BorderStroke(1.dp, StudioTokens.SubtleBorder)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showMeshCustomParams = !showMeshCustomParams }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("add_mesh_custom_toggle"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Tune,
                                            contentDescription = null,
                                            tint = StudioTokens.TextMedium,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (showMeshCustomParams) "Customize ${selectedType.displayName} Dimensions" else "Customize Dimensions & Segments",
                                            style = StudioTokens.TabularLabel,
                                            color = StudioTokens.TextHigh
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showMeshCustomParams) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                        contentDescription = null,
                                        tint = StudioTokens.TextMedium,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                AnimatedVisibility(visible = showMeshCustomParams) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val rangeA = selectedType.segmentsARange
                                        if (rangeA.last > rangeA.first) {
                                            CompactSlider(
                                                label = selectedType.segmentsALabel,
                                                value = segmentsA.toFloat(),
                                                valueRange = rangeA.first.toFloat()..rangeA.last.toFloat(),
                                                defaultValue = selectedType.defaultSegmentsA.toFloat(),
                                                decimals = 0,
                                                testTag = "add_param_segments_a",
                                                onValueChange = { segmentsA = it.roundToInt().coerceIn(rangeA.first, rangeA.last) }
                                            )
                                        }
                                        val labelB = selectedType.segmentsBLabel
                                        val rangeB = selectedType.segmentsBRange
                                        if (labelB != null && rangeB != null && rangeB.last > rangeB.first) {
                                            CompactSlider(
                                                label = labelB,
                                                value = segmentsB.toFloat(),
                                                valueRange = rangeB.first.toFloat()..rangeB.last.toFloat(),
                                                defaultValue = selectedType.defaultSegmentsB.toFloat(),
                                                decimals = 0,
                                                testTag = "add_param_segments_b",
                                                onValueChange = { segmentsB = it.roundToInt().coerceIn(rangeB.first, rangeB.last) }
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                onAddPrimitive(
                                                    PrimitiveParams(
                                                        type = selectedType,
                                                        segmentsA = segmentsA,
                                                        segmentsB = segmentsB
                                                    )
                                                )
                                            },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StudioTokens.AccentOrange,
                                                contentColor = StudioTokens.OnAccentOrange
                                            ),
                                            shape = StudioTokens.ControlShape,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(42.dp)
                                                .testTag("add_primitive_confirm_button")
                                        ) {
                                            Text(
                                                text = "Add Custom ${selectedType.displayName}",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                AddMenuCategory.LIGHT_CAM -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Scene Lighting",
                            style = StudioTokens.TabularCompact,
                            color = StudioTokens.TextMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AddIconCard(
                                icon = Icons.Filled.WbSunny,
                                label = "Sun Light",
                                subtitle = "Directional",
                                accent = Color(0xFFFACC15),
                                selected = false,
                                testTag = "add_light_sun",
                                onClick = { onAddLight(PrimitiveType.DIRECTIONAL_LIGHT) },
                                modifier = Modifier.weight(1f)
                            )
                            AddIconCard(
                                icon = Icons.Filled.Lightbulb,
                                label = "Point Light",
                                subtitle = "Omni Bulb",
                                accent = Color(0xFFFACC15),
                                selected = false,
                                testTag = "add_light_point",
                                onClick = { onAddLight(PrimitiveType.POINT_LIGHT) },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Camera Actions",
                            style = StudioTokens.TabularCompact,
                            color = StudioTokens.TextMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AddIconCard(
                                icon = Icons.Filled.Videocam,
                                label = "Frame Active",
                                subtitle = "Focus Object",
                                accent = StudioTokens.AccentCyan,
                                selected = false,
                                testTag = "add_cam_frame",
                                onClick = {
                                    onDismiss()
                                    onFrameSelected()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            AddIconCard(
                                icon = Icons.Filled.Videocam,
                                label = "Reset View",
                                subtitle = "Default Orbit",
                                accent = StudioTokens.AccentCyan,
                                selected = false,
                                testTag = "add_cam_reset",
                                onClick = {
                                    onDismiss()
                                    onResetCamera()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                AddMenuCategory.FX_PARTICLE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Particle Emitters (GPU 60 FPS)",
                            style = StudioTokens.TabularCompact,
                            color = StudioTokens.TextMedium
                        )
                        val emitterItems = ParticleEmitterConfig.PRESETS + ("custom" to "Custom")
                        emitterItems.chunked(4).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowItems.forEach { (presetKey, label) ->
                                    AddIconCard(
                                        icon = when (presetKey) {
                                            "fire", "explosion" -> Icons.Filled.LocalFireDepartment
                                            "smoke" -> Icons.Filled.BlurOn
                                            "sparks", "magic" -> Icons.Filled.AutoAwesome
                                            "rain", "snow" -> Icons.Filled.Grain
                                            else -> Icons.Filled.Flare
                                        },
                                        label = label,
                                        accent = StudioTokens.AccentOrange,
                                        selected = false,
                                        compact = true,
                                        testTag = "add_particle_$presetKey",
                                        onClick = { onAddParticleEmitter(presetKey) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        Text(
                            text = "Instant VFX Layers",
                            style = StudioTokens.TabularCompact,
                            color = StudioTokens.TextMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "slash_arc" to "Slash Arc",
                                "shockwave" to "Shockwave",
                                "hit_flash" to "Hit Flash"
                            ).forEach { (id, title) ->
                                AddIconCard(
                                    icon = Icons.Filled.AutoAwesome,
                                    label = title,
                                    accent = StudioTokens.AccentCyan,
                                    selected = false,
                                    compact = true,
                                    testTag = "add_vfx_$id",
                                    onClick = {
                                        onDismiss()
                                        onSpawnVfxPreset(id)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                AddMenuCategory.PHYSICS_FLUID -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        // 1-Click Quick Liquid Setup Hero Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(StudioTokens.ControlShape)
                                .clickable { onQuickLiquidSetup("water") }
                                .testTag("add_quick_liquid_setup_button"),
                            color = StudioTokens.AccentCyanContainer,
                            shape = StudioTokens.ControlShape,
                            border = BorderStroke(1.dp, StudioTokens.AccentCyan.copy(alpha = 0.7f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WaterDrop,
                                    contentDescription = null,
                                    tint = StudioTokens.AccentCyan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Quick 3D Liquid Setup (1-Click)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StudioTokens.AccentCyan
                                    )
                                    Text(
                                        text = "Creates Fluid Domain + Inflow Tap + Hollow Glass Vessel",
                                        style = StudioTokens.TabularCompact,
                                        color = StudioTokens.TextMedium
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AddIconCard(
                                icon = Icons.Filled.Inventory2,
                                label = "Fluid Domain",
                                accent = StudioTokens.AccentCyan,
                                selected = false,
                                compact = true,
                                testTag = "add_fluid_domain_button",
                                onClick = { onAddFluidHelper("create_domain") },
                                modifier = Modifier.weight(1f)
                            )
                            AddIconCard(
                                icon = Icons.Filled.WaterDrop,
                                label = "Inflow Tap",
                                accent = StudioTokens.AccentCyan,
                                selected = false,
                                compact = true,
                                testTag = "add_fluid_inflow_button",
                                onClick = { onAddFluidHelper("add_inflow") },
                                modifier = Modifier.weight(1f)
                            )
                            AddIconCard(
                                icon = Icons.Filled.WaterDrop,
                                label = "Outflow Drain",
                                accent = StudioTokens.TextMedium,
                                selected = false,
                                compact = true,
                                testTag = "add_fluid_outflow_button",
                                onClick = { onAddFluidHelper("add_outflow") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = "Force Fields",
                            style = StudioTokens.TabularCompact,
                            color = StudioTokens.TextMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AddIconCard(
                                icon = Icons.Filled.Air,
                                label = "Wind",
                                accent = StudioTokens.AccentOrange,
                                selected = false,
                                compact = true,
                                testTag = "add_force_wind_button",
                                onClick = { onAddForceField("wind") },
                                modifier = Modifier.weight(1f)
                            )
                            AddIconCard(
                                icon = Icons.Filled.Cyclone,
                                label = "Vortex",
                                accent = StudioTokens.AccentOrange,
                                selected = false,
                                compact = true,
                                testTag = "add_force_vortex_button",
                                onClick = { onAddForceField("vortex") },
                                modifier = Modifier.weight(1f)
                            )
                            AddIconCard(
                                icon = Icons.Filled.Science,
                                label = "Gravity",
                                accent = StudioTokens.AccentOrange,
                                selected = false,
                                compact = true,
                                testTag = "add_force_gravity_button",
                                onClick = { onAddForceField("gravity") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun AddIconCard(
    icon: ImageVector,
    label: String,
    accent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    compact: Boolean = false
) {
    Surface(
        modifier = modifier
            .clip(StudioTokens.ControlShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        color = if (selected) StudioTokens.AccentOrangeContainer else StudioTokens.CardSurface,
        shape = StudioTokens.ControlShape,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) StudioTokens.AccentOrange else StudioTokens.SubtleBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (compact) 10.dp else 13.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) StudioTokens.AccentOrange else accent,
                modifier = Modifier.size(if (compact) 20.dp else 22.dp)
            )
            Text(
                text = label,
                style = StudioTokens.TabularCompact.copy(fontWeight = FontWeight.Medium),
                color = StudioTokens.TextHigh,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = StudioTokens.TextLow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal fun primitiveIconFor(type: PrimitiveType): ImageVector = when (type) {
    PrimitiveType.CUBE -> Icons.Filled.ViewInAr
    PrimitiveType.UV_SPHERE -> Icons.Filled.Circle
    PrimitiveType.ICOSPHERE -> Icons.Filled.Hexagon
    PrimitiveType.CYLINDER -> Icons.Filled.Category
    PrimitiveType.PLANE -> Icons.Filled.CropSquare
    PrimitiveType.CONE -> Icons.Filled.ChangeHistory
    PrimitiveType.TORUS -> Icons.Filled.DonutLarge
    PrimitiveType.DIRECTIONAL_LIGHT -> Icons.Filled.WbSunny
    PrimitiveType.POINT_LIGHT -> Icons.Filled.Lightbulb
    PrimitiveType.PARTICLE_EMITTER -> Icons.Filled.LocalFireDepartment
    PrimitiveType.FLUID_DOMAIN, PrimitiveType.FLUID_INFLOW, PrimitiveType.FLUID_OUTFLOW -> Icons.Filled.WaterDrop
    PrimitiveType.FORCE_FIELD -> Icons.Filled.Air
    PrimitiveType.GROUP -> Icons.Filled.Inventory2
    else -> Icons.Filled.ViewInAr
}
