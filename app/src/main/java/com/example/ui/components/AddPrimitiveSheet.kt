package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PrimitiveParams
import com.example.data.PrimitiveType
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPrimitiveSheet(
    onDismiss: () -> Unit,
    onAddPrimitive: (PrimitiveParams) -> Unit,
    onAddLight: (PrimitiveType) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedType by remember { mutableStateOf(PrimitiveType.CUBE) }
    var segmentsA by remember(selectedType) { mutableIntStateOf(selectedType.defaultSegmentsA) }
    var segmentsB by remember(selectedType) { mutableIntStateOf(selectedType.defaultSegmentsB) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = PanelDark,
        contentColor = TextPrimary,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.add_primitive_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Text(
                    text = selectedType.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = BlenderOrange
                )
            }

            // Quick Scene Lights Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimitiveType.creatableLights.forEach { lightType ->
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { onAddLight(lightType) }
                            .testTag("add_light_${lightType.wireName}"),
                        color = SurfaceElevated,
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, Color(0xFFFACC15).copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = primitiveIconFor(lightType),
                                contentDescription = lightType.displayName,
                                tint = Color(0xFFFACC15),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "+ ${lightType.displayName}",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 94.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp)
            ) {
                items(PrimitiveType.creatablePrimitives, key = { it.wireName }) { type ->
                    val isSelected = type == selectedType
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedType = type }
                            .testTag("primitive_option_${type.wireName}"),
                        color = if (isSelected) BlenderOrangeContainer else SurfaceElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (isSelected) BlenderOrange else BorderHairline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = primitiveIconFor(type),
                                contentDescription = type.displayName,
                                tint = if (isSelected) BlenderOrange else TextPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = type.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) TextPrimary else TextSecondary
                            )
                        }
                    }
                }
            }

            // Segment Options
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderHairline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SegmentSliderRow(
                        label = selectedType.segmentsALabel,
                        value = segmentsA,
                        range = selectedType.segmentsARange,
                        testTag = "primitive_segments_a_slider",
                        onValueChange = { segmentsA = it }
                    )

                    val bLabel = selectedType.segmentsBLabel
                    val bRange = selectedType.segmentsBRange
                    if (bLabel != null && bRange != null) {
                        SegmentSliderRow(
                            label = bLabel,
                            value = segmentsB,
                            range = bRange,
                            testTag = "primitive_segments_b_slider",
                            onValueChange = { segmentsB = it }
                        )
                    }
                }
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
                    containerColor = BlenderOrange,
                    contentColor = ViewportDark
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("add_primitive_confirm_button")
            ) {
                Text(
                    text = "${stringResource(R.string.add_primitive_confirm)} (${selectedType.displayName})",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun SegmentSliderRow(
    label: String,
    value: Int,
    range: IntRange,
    testTag: String,
    onValueChange: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(PanelDark)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = value.toString(),
                    style = MonoNumericStyle,
                    color = BlenderOrange
                )
            }
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = BlenderOrange,
                activeTrackColor = BlenderOrange,
                inactiveTrackColor = BorderHairline
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

fun primitiveIconFor(type: PrimitiveType): ImageVector = when (type) {
    PrimitiveType.CUBE -> Icons.Filled.ViewInAr
    PrimitiveType.UV_SPHERE -> Icons.Filled.Circle
    PrimitiveType.CYLINDER -> Icons.Filled.Category
    PrimitiveType.CONE -> Icons.Filled.ChangeHistory
    PrimitiveType.PLANE -> Icons.Filled.CropSquare
    PrimitiveType.TORUS -> Icons.Filled.DonutLarge
    PrimitiveType.ICOSPHERE -> Icons.Filled.Hexagon
    PrimitiveType.IMPORTED -> Icons.Filled.ViewInAr
    PrimitiveType.DIRECTIONAL_LIGHT -> Icons.Filled.WbSunny
    PrimitiveType.POINT_LIGHT -> Icons.Filled.Lightbulb
    PrimitiveType.GROUP -> Icons.Filled.ViewInAr
    PrimitiveType.JOINT -> Icons.Filled.AccountTree
}
