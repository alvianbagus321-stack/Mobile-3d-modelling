package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ClothState
import com.example.data.FluidObjectState
import com.example.data.PhysicsWorldState
import com.example.data.PrimitiveType
import com.example.data.RigidBodyState
import com.example.data.SceneObject
import com.example.ui.theme.BlenderOrange
import com.example.ui.theme.BlenderOrangeContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DangerRed
import com.example.ui.theme.MonoNumericStyle
import com.example.ui.theme.PanelDark
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioCyanContainer
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViewportDark
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun PhysicsInspectorPanel(
    activeObject: SceneObject?,
    allObjects: List<SceneObject>,
    physicsWorld: PhysicsWorldState,
    isBaking: Boolean,
    onSetGravityPreset: (String) -> Unit,
    onSetGroundPlane: (Boolean) -> Unit,
    onQuickLiquidSetup: (String) -> Unit,
    onUpdateRigidBody: (String, JSONObject) -> Unit,
    onAddConstraint: (String, String, String, Float) -> Unit,
    onRemoveConstraint: (String) -> Unit,
    onUpdateCloth: (String, JSONObject) -> Unit,
    onSetFluidRole: (String, String, JSONObject) -> Unit,
    onUpdateFluidDomain: (String, JSONObject) -> Unit,
    onToggleObjectLiquid: (String, Boolean) -> Unit = { id, en ->
        onSetFluidRole(id, if (en) "liquid" else "none", JSONObject())
    },
    onUpdateObjectLiquid: (String, JSONObject) -> Unit = { id, patch ->
        onSetFluidRole(id, "liquid", patch)
    },
    onFreezeFluidToMesh: (String) -> Unit,
    onFillObjectWithLiquid: (String) -> Unit,
    onBakeToTimeline: () -> Unit,
    onTriggerExplosion: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // World Settings Card
        PhysicsSectionCard(
            title = "Physics World",
            icon = Icons.Filled.Science,
            accent = BlenderOrange
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("earth" to "Earth", "moon" to "Moon", "zero_g" to "Zero-G").forEach { (key, label) ->
                    PhysicsPill(
                        label = label,
                        selected = physicsWorld.gravityPreset == key,
                        accent = BlenderOrange,
                        testTag = "physics_gravity_$key",
                        onClick = { onSetGravityPreset(key) }
                    )
                }
                PhysicsPill(
                    label = if (physicsWorld.groundPlane) "Floor: ON" else "Floor: OFF",
                    selected = physicsWorld.groundPlane,
                    accent = StudioCyan,
                    testTag = "physics_ground_plane_toggle",
                    onClick = { onSetGroundPlane(!physicsWorld.groundPlane) }
                )
                PhysicsPill(
                    label = "Blast",
                    selected = false,
                    accent = DangerRed,
                    testTag = "physics_explosion_button",
                    onClick = onTriggerExplosion
                )
            }
            Text(
                text = "Bodies: ${physicsWorld.rigidBodyCount} • Cloth: ${physicsWorld.clothCount} • Fluid Particles: ${physicsWorld.fluidParticleCount} • Baked: ${physicsWorld.fluidBakedFrames}f",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        if (activeObject == null) {
            Surface(
                color = SurfaceElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StudioCyan.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WaterDrop,
                        contentDescription = null,
                        tint = StudioCyan,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Select an object to configure Physics or 3D Liquid",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Button(
                        onClick = { onQuickLiquidSetup("water") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioCyan,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("physics_empty_quick_liquid")
                    ) {
                        Text("1-Click Quick 3D Liquid Setup", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            return
        }

        // Active Object Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = activeObject.name,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = activeObject.primitiveType.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = StudioCyan
            )
        }

        // 1. RIGID BODY CARD (for meshes)
        if (activeObject.primitiveType.isMesh) {
            RigidBodySection(
                activeObject = activeObject,
                onUpdateRigidBody = onUpdateRigidBody
            )
        }

        // 2. 3D LIQUID / FLUID ROLE CARD
        FluidSection(
            activeObject = activeObject,
            isBaking = isBaking,
            onSetFluidRole = onSetFluidRole,
            onUpdateFluidDomain = onUpdateFluidDomain,
            onToggleObjectLiquid = onToggleObjectLiquid,
            onUpdateObjectLiquid = onUpdateObjectLiquid,
            onFreezeFluidToMesh = onFreezeFluidToMesh,
            onFillObjectWithLiquid = onFillObjectWithLiquid,
            onBakeToTimeline = onBakeToTimeline
        )

        // 3. CLOTH SIMULATION CARD (for mesh objects)
        if (activeObject.primitiveType.isMesh) {
            ClothSection(
                activeObject = activeObject,
                onUpdateCloth = onUpdateCloth
            )
        }

        // 4. CONSTRAINTS CARD (when active object has a Rigid Body)
        if (activeObject.physics?.enabled == true) {
            ConstraintsSection(
                activeObject = activeObject,
                allObjects = allObjects,
                physicsWorld = physicsWorld,
                onAddConstraint = onAddConstraint,
                onRemoveConstraint = onRemoveConstraint
            )
        }
    }
}

@Composable
private fun RigidBodySection(
    activeObject: SceneObject,
    onUpdateRigidBody: (String, JSONObject) -> Unit
) {
    val rb = activeObject.physics
    var showAdvanced by remember(activeObject.id) { mutableStateOf(false) }

    PhysicsSectionCard(
        title = "Rigid Body",
        icon = Icons.Filled.Bolt,
        accent = BlenderOrange,
        trailing = {
            Switch(
                checked = rb?.enabled == true,
                onCheckedChange = { enabled ->
                    onUpdateRigidBody(activeObject.id, JSONObject().put("enabled", enabled))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ViewportDark,
                    checkedTrackColor = BlenderOrange
                ),
                modifier = Modifier.testTag("physics_rb_enable_switch")
            )
        }
    ) {
        if (rb?.enabled == true) {
            // Body Type
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RigidBodyState.BODY_TYPES.forEach { (key, label) ->
                    PhysicsPill(
                        label = label,
                        selected = rb.bodyType == key,
                        accent = BlenderOrange,
                        testTag = "physics_rb_type_$key",
                        modifier = Modifier.weight(1f),
                        onClick = { onUpdateRigidBody(activeObject.id, JSONObject().put("bodyType", key)) }
                    )
                }
            }

            // Material Presets
            Text("Material Preset", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RigidBodyState.MATERIAL_PRESETS.forEach { (key, label) ->
                    PhysicsPill(
                        label = label,
                        selected = rb.materialPreset == key,
                        accent = StudioCyan,
                        testTag = "physics_rb_mat_$key",
                        onClick = { onUpdateRigidBody(activeObject.id, JSONObject().put("materialPreset", key)) }
                    )
                }
            }

            // Collider Shape
            Text("Collider Shape", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RigidBodyState.COLLIDER_SHAPES.forEach { shape ->
                    PhysicsPill(
                        label = shape.replace('_', ' '),
                        selected = rb.colliderShape == shape,
                        accent = BlenderOrange,
                        testTag = "physics_rb_collider_$shape",
                        onClick = { onUpdateRigidBody(activeObject.id, JSONObject().put("colliderShape", shape)) }
                    )
                }
            }

            if (rb.bodyType == "dynamic") {
                PhysicsSliderRow(
                    label = "Mass (kg)",
                    value = rb.mass,
                    range = 0.1f..50f,
                    testTag = "physics_rb_mass_slider",
                    onValueChange = { v -> onUpdateRigidBody(activeObject.id, JSONObject().put("mass", v.toDouble())) }
                )
            }
            PhysicsSliderRow(
                label = "Friction",
                value = rb.friction,
                range = 0f..1.5f,
                testTag = "physics_rb_friction_slider",
                onValueChange = { v -> onUpdateRigidBody(activeObject.id, JSONObject().put("friction", v.toDouble())) }
            )
            PhysicsSliderRow(
                label = "Restitution (Bounce)",
                value = rb.restitution,
                range = 0f..1f,
                testTag = "physics_rb_restitution_slider",
                onValueChange = { v -> onUpdateRigidBody(activeObject.id, JSONObject().put("restitution", v.toDouble())) }
            )
            PhysicsSliderRow(
                label = "Fluid Buoyancy",
                value = rb.buoyancy,
                range = 0f..3f,
                testTag = "physics_rb_buoyancy_slider",
                onValueChange = { v -> onUpdateRigidBody(activeObject.id, JSONObject().put("buoyancy", v.toDouble())) }
            )

            // Expandable Advanced Section
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showAdvanced = !showAdvanced }
                    .padding(vertical = 4.dp)
                    .testTag("physics_rb_advanced_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Advanced (Locks, Layer, Trigger)", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Icon(
                    imageVector = if (showAdvanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "Toggle Advanced Rigid Body Options",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (showAdvanced) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Is Trigger (Sensor)", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(
                        checked = rb.isTrigger,
                        onCheckedChange = { trig ->
                            onUpdateRigidBody(activeObject.id, JSONObject().put("isTrigger", trig))
                        },
                        modifier = Modifier.testTag("physics_rb_trigger_switch")
                    )
                }

                Text("Lock Position Axis", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                AxisLockRow(
                    locks = rb.linearLock,
                    prefix = "lin",
                    onToggle = { idx ->
                        val next = rb.linearLock.toMutableList()
                        next[idx] = !next[idx]
                        onUpdateRigidBody(
                            activeObject.id,
                            JSONObject().put("linearLock", JSONArray().put(next[0]).put(next[1]).put(next[2]))
                        )
                    }
                )

                Text("Lock Rotation Axis", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                AxisLockRow(
                    locks = rb.angularLock,
                    prefix = "ang",
                    onToggle = { idx ->
                        val next = rb.angularLock.toMutableList()
                        next[idx] = !next[idx]
                        onUpdateRigidBody(
                            activeObject.id,
                            JSONObject().put("angularLock", JSONArray().put(next[0]).put(next[1]).put(next[2]))
                        )
                    }
                )
            }
        }
    }
}

private val LIQUID_COLOR_SWATCHES = listOf(
    "#1CA3EC", "#38BDF8", "#0EA5E9", "#F59E0B", "#FF4D00",
    "#78E04A", "#F8FAFC", "#8B0000", "#A855F7", "#EC4899"
)

@Composable
private fun FluidSection(
    activeObject: SceneObject,
    isBaking: Boolean,
    onSetFluidRole: (String, String, JSONObject) -> Unit,
    onUpdateFluidDomain: (String, JSONObject) -> Unit,
    onToggleObjectLiquid: (String, Boolean) -> Unit,
    onUpdateObjectLiquid: (String, JSONObject) -> Unit,
    onFreezeFluidToMesh: (String) -> Unit,
    onFillObjectWithLiquid: (String) -> Unit,
    onBakeToTimeline: () -> Unit
) {
    val fluid = activeObject.fluid
    val currentRole = fluid?.role ?: when (activeObject.primitiveType) {
        PrimitiveType.FLUID_DOMAIN -> "domain"
        PrimitiveType.FLUID_INFLOW -> "inflow"
        PrimitiveType.FLUID_OUTFLOW -> "outflow"
        else -> "none"
    }
    val isLiquidObject = currentRole == "liquid" || currentRole == "geometry"

    PhysicsSectionCard(
        title = "Liquid Property & Fluid",
        icon = Icons.Filled.WaterDrop,
        accent = StudioCyan,
        trailing = if (activeObject.primitiveType.isMesh) {
            {
                Switch(
                    checked = isLiquidObject,
                    onCheckedChange = { enabled -> onToggleObjectLiquid(activeObject.id, enabled) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ViewportDark,
                        checkedTrackColor = StudioCyan
                    ),
                    modifier = Modifier.testTag("physics_liquid_property_switch")
                )
            }
        } else null
    ) {
        if (activeObject.primitiveType.isMesh && !isLiquidObject && currentRole == "none") {
            Text(
                text = "Turn ON the switch above to convert '${activeObject.name}' into a real 3D Liquid (with viscosity & buoyancy), or choose a specialized role below.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FluidObjectState.ROLES.forEach { (roleKey, roleLabel) ->
                val selected = (roleKey == "liquid" && isLiquidObject) || (currentRole == roleKey)
                PhysicsPill(
                    label = roleLabel,
                    selected = selected,
                    accent = StudioCyan,
                    testTag = "physics_fluid_role_$roleKey",
                    onClick = {
                        if (roleKey == "liquid") {
                            onToggleObjectLiquid(activeObject.id, true)
                        } else {
                            onSetFluidRole(activeObject.id, roleKey, JSONObject())
                        }
                    }
                )
            }
        }

        when {
            isLiquidObject -> {
                val f = fluid ?: FluidObjectState(role = "liquid")
                val targetDomainId = f.domainId ?: activeObject.id

                Text("Liquid Preset", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FluidObjectState.LIQUID_PRESETS.forEach { (presetKey, label) ->
                        PhysicsPill(
                            label = label,
                            selected = f.preset == presetKey,
                            accent = StudioCyan,
                            testTag = "physics_liquid_obj_preset_$presetKey",
                            onClick = { onUpdateObjectLiquid(activeObject.id, JSONObject().put("preset", presetKey)) }
                        )
                    }
                }

                Text("Liquid Color", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LIQUID_COLOR_SWATCHES.forEach { hex ->
                        val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(StudioCyan)
                        val selected = f.color.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) BlenderOrange else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable { onUpdateObjectLiquid(activeObject.id, JSONObject().put("color", hex)) }
                                .testTag("physics_liquid_color_${hex.removePrefix("#")}")
                        )
                    }
                }

                PhysicsSliderRow(
                    label = "Viscosity (Kekentalan)",
                    value = f.viscosity,
                    range = 0.005f..0.95f,
                    testTag = "physics_liquid_viscosity_slider",
                    onValueChange = { v ->
                        onUpdateObjectLiquid(activeObject.id, JSONObject().put("viscosity", v.toDouble()))
                    }
                )
                PhysicsSliderRow(
                    label = "Buoyancy (Daya Apung)",
                    value = f.buoyancyForce,
                    range = 0f..5f,
                    testTag = "physics_liquid_buoyancy_slider",
                    onValueChange = { v ->
                        onUpdateObjectLiquid(activeObject.id, JSONObject().put("buoyancyForce", v.toDouble()))
                    }
                )
                PhysicsSliderRow(
                    label = "Surface Tension",
                    value = f.surfaceTension,
                    range = 0f..0.95f,
                    testTag = "physics_liquid_tension_slider",
                    onValueChange = { v ->
                        onUpdateObjectLiquid(activeObject.id, JSONObject().put("surfaceTension", v.toDouble()))
                    }
                )
                PhysicsSliderRow(
                    label = "Particle Size",
                    value = f.particleRadius,
                    range = 0.05f..0.28f,
                    testTag = "physics_liquid_radius_slider",
                    onValueChange = { v ->
                        onUpdateObjectLiquid(activeObject.id, JSONObject().put("particleRadius", v.toDouble()))
                    }
                )

                Text("Render Mode", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FluidObjectState.RENDER_MODES.forEach { (modeKey, label) ->
                        PhysicsPill(
                            label = label,
                            selected = f.renderMode == modeKey,
                            accent = BlenderOrange,
                            testTag = "physics_liquid_render_$modeKey",
                            modifier = Modifier.weight(1f),
                            onClick = { onUpdateObjectLiquid(activeObject.id, JSONObject().put("renderMode", modeKey)) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Hide Solid Source Mesh", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(
                        checked = f.hideSourceMesh,
                        onCheckedChange = { hide ->
                            onUpdateObjectLiquid(activeObject.id, JSONObject().put("hideSourceMesh", hide))
                        },
                        modifier = Modifier.testTag("physics_liquid_hide_source_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onFreezeFluidToMesh(targetDomainId) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioCyan,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("physics_fluid_freeze_button")
                    ) {
                        Icon(Icons.Filled.AcUnit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Freeze Mesh", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onBakeToTimeline,
                        enabled = !isBaking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("physics_fluid_bake_button")
                    ) {
                        Icon(Icons.Filled.MovieFilter, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isBaking) "Baking…" else "Bake", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            currentRole == "domain" -> {
                val f = fluid ?: FluidObjectState(role = "domain")
                Text("Liquid Preset", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FluidObjectState.LIQUID_PRESETS.forEach { (presetKey, label) ->
                        PhysicsPill(
                            label = label,
                            selected = f.preset == presetKey,
                            accent = StudioCyan,
                            testTag = "physics_fluid_preset_$presetKey",
                            onClick = { onUpdateFluidDomain(activeObject.id, JSONObject().put("preset", presetKey)) }
                        )
                    }
                }

                Text("Liquid Color", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LIQUID_COLOR_SWATCHES.forEach { hex ->
                        val parsed = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(StudioCyan)
                        val selected = f.color.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(parsed)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) BlenderOrange else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable { onUpdateFluidDomain(activeObject.id, JSONObject().put("color", hex)) }
                                .testTag("physics_domain_color_${hex.removePrefix("#")}")
                        )
                    }
                }

                Text("Render Mode", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FluidObjectState.RENDER_MODES.forEach { (modeKey, label) ->
                        PhysicsPill(
                            label = label,
                            selected = f.renderMode == modeKey,
                            accent = BlenderOrange,
                            testTag = "physics_fluid_render_$modeKey",
                            modifier = Modifier.weight(1f),
                            onClick = { onUpdateFluidDomain(activeObject.id, JSONObject().put("renderMode", modeKey)) }
                        )
                    }
                }

                PhysicsSliderRow(
                    label = "Max Particles${if (f.maxParticles > 1200) " (Heavy)" else ""}",
                    value = f.maxParticles.toFloat(),
                    range = 100f..2000f,
                    decimals = 0,
                    testTag = "physics_fluid_max_particles_slider",
                    onValueChange = { v ->
                        onUpdateFluidDomain(activeObject.id, JSONObject().put("maxParticles", v.roundToInt()))
                    }
                )
                PhysicsSliderRow(
                    label = "Viscosity (Kekentalan)",
                    value = f.viscosity,
                    range = 0.005f..0.95f,
                    testTag = "physics_fluid_viscosity_slider",
                    onValueChange = { v -> onUpdateFluidDomain(activeObject.id, JSONObject().put("viscosity", v.toDouble())) }
                )
                PhysicsSliderRow(
                    label = "Buoyancy (Daya Apung)",
                    value = f.buoyancyForce,
                    range = 0f..5f,
                    testTag = "physics_fluid_buoyancy_slider",
                    onValueChange = { v -> onUpdateFluidDomain(activeObject.id, JSONObject().put("buoyancyForce", v.toDouble())) }
                )
                PhysicsSliderRow(
                    label = "Surface Tension",
                    value = f.surfaceTension,
                    range = 0f..0.95f,
                    testTag = "physics_fluid_tension_slider",
                    onValueChange = { v -> onUpdateFluidDomain(activeObject.id, JSONObject().put("surfaceTension", v.toDouble())) }
                )
                PhysicsSliderRow(
                    label = "Particle Size",
                    value = f.particleRadius,
                    range = 0.05f..0.28f,
                    testTag = "physics_fluid_radius_slider",
                    onValueChange = { v -> onUpdateFluidDomain(activeObject.id, JSONObject().put("particleRadius", v.toDouble())) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onFreezeFluidToMesh(activeObject.id) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioCyan,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("physics_fluid_freeze_button")
                    ) {
                        Icon(Icons.Filled.AcUnit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Freeze Mesh", style = MaterialTheme.typography.labelMedium)
                    }
                    Button(
                        onClick = onBakeToTimeline,
                        enabled = !isBaking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BlenderOrange,
                            contentColor = ViewportDark
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("physics_fluid_bake_button")
                    ) {
                        Icon(Icons.Filled.MovieFilter, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (isBaking) "Baking…" else "Bake", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            currentRole == "inflow" -> {
                val f = fluid ?: FluidObjectState(role = "inflow")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Emitter Active", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(
                        checked = f.enabled,
                        onCheckedChange = { en ->
                            onSetFluidRole(activeObject.id, "inflow", JSONObject().put("enabled", en))
                        },
                        modifier = Modifier.testTag("physics_inflow_enable_switch")
                    )
                }
                PhysicsSliderRow(
                    label = "Flow Rate (particles/s)",
                    value = f.flowRate,
                    range = 10f..260f,
                    decimals = 0,
                    testTag = "physics_inflow_rate_slider",
                    onValueChange = { v ->
                        onSetFluidRole(activeObject.id, "inflow", JSONObject().put("flowRate", v.toDouble()))
                    }
                )
                PhysicsSliderRow(
                    label = "Vertical Speed (Y)",
                    value = f.flowVelocity.y,
                    range = -8f..4f,
                    testTag = "physics_inflow_vely_slider",
                    onValueChange = { v ->
                        onSetFluidRole(
                            activeObject.id,
                            "inflow",
                            JSONObject().put("flowVelocity", JSONArray().put(f.flowVelocity.x.toDouble()).put(v.toDouble()).put(f.flowVelocity.z.toDouble()))
                        )
                    }
                )
            }

            currentRole == "effector" -> {
                val f = fluid ?: FluidObjectState(role = "effector")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Exact Hollow Mesh Collision", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                    Switch(
                        checked = f.hollowExact,
                        onCheckedChange = { exact ->
                            onSetFluidRole(activeObject.id, "effector", JSONObject().put("hollowExact", exact))
                        },
                        modifier = Modifier.testTag("physics_effector_hollow_switch")
                    )
                }
                PhysicsSliderRow(
                    label = "Wall Thickness",
                    value = f.surfaceThickness,
                    range = 0.02f..0.30f,
                    testTag = "physics_effector_thickness_slider",
                    onValueChange = { v ->
                        onSetFluidRole(activeObject.id, "effector", JSONObject().put("surfaceThickness", v.toDouble()))
                    }
                )
                PhysicsSliderRow(
                    label = "Surface Friction",
                    value = f.friction,
                    range = 0f..1f,
                    testTag = "physics_effector_friction_slider",
                    onValueChange = { v ->
                        onSetFluidRole(activeObject.id, "effector", JSONObject().put("friction", v.toDouble()))
                    }
                )
            }
        }
    }
}

@Composable
private fun ClothSection(
    activeObject: SceneObject,
    onUpdateCloth: (String, JSONObject) -> Unit
) {
    val cloth = activeObject.cloth
    PhysicsSectionCard(
        title = "Cloth Simulation",
        icon = Icons.Filled.Texture,
        accent = Color(0xFFA78BFA),
        trailing = {
            Switch(
                checked = cloth?.enabled == true,
                onCheckedChange = { enabled ->
                    onUpdateCloth(activeObject.id, JSONObject().put("enabled", enabled))
                },
                modifier = Modifier.testTag("physics_cloth_enable_switch")
            )
        }
    ) {
        if (cloth?.enabled == true) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClothState.PIN_MODES.forEach { (key, label) ->
                    PhysicsPill(
                        label = label,
                        selected = cloth.pinMode == key,
                        accent = Color(0xFFA78BFA),
                        testTag = "physics_cloth_pin_$key",
                        onClick = { onUpdateCloth(activeObject.id, JSONObject().put("pinMode", key)) }
                    )
                }
            }
            PhysicsSliderRow(
                label = "Stiffness",
                value = cloth.stiffness,
                range = 0.2f..1.0f,
                testTag = "physics_cloth_stiffness_slider",
                onValueChange = { v -> onUpdateCloth(activeObject.id, JSONObject().put("stiffness", v.toDouble())) }
            )
            PhysicsSliderRow(
                label = "Wind Influence",
                value = cloth.windInfluence,
                range = 0f..3f,
                testTag = "physics_cloth_wind_slider",
                onValueChange = { v -> onUpdateCloth(activeObject.id, JSONObject().put("windInfluence", v.toDouble())) }
            )
        }
    }
}

@Composable
private fun ConstraintsSection(
    activeObject: SceneObject,
    allObjects: List<SceneObject>,
    physicsWorld: PhysicsWorldState,
    onAddConstraint: (String, String, String, Float) -> Unit,
    onRemoveConstraint: (String) -> Unit
) {
    val otherRigidBodies = remember(allObjects, activeObject.id) {
        allObjects.filter { it.id != activeObject.id && it.physics?.enabled == true }
    }
    var selectedType by remember { mutableStateOf("hinge") }
    var selectedTargetId by remember(otherRigidBodies) {
        mutableStateOf(otherRigidBodies.firstOrNull()?.id)
    }

    val relatedConstraints = remember(physicsWorld.constraints, activeObject.id) {
        physicsWorld.constraints.filter { it.bodyAId == activeObject.id || it.bodyBId == activeObject.id }
    }

    PhysicsSectionCard(
        title = "Constraints / Joints",
        icon = Icons.Filled.Link,
        accent = StudioCyan
    ) {
        if (otherRigidBodies.isEmpty()) {
            Text(
                text = "Enable Rigid Body on another object to connect a Joint.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("hinge" to "Hinge", "point_to_point" to "Ball", "spring" to "Spring", "lock" to "Lock").forEach { (key, label) ->
                    PhysicsPill(
                        label = label,
                        selected = selectedType == key,
                        accent = StudioCyan,
                        testTag = "physics_constraint_type_$key",
                        onClick = { selectedType = key }
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                otherRigidBodies.forEach { target ->
                    PhysicsPill(
                        label = target.name,
                        selected = selectedTargetId == target.id,
                        accent = BlenderOrange,
                        testTag = "physics_constraint_target_${target.id}",
                        onClick = { selectedTargetId = target.id }
                    )
                }
            }
            Button(
                onClick = {
                    val target = selectedTargetId ?: return@Button
                    onAddConstraint(selectedType, activeObject.id, target, if (selectedType == "lock") 80f else 0f)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BlenderOrange,
                    contentColor = ViewportDark
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag("physics_constraint_add_button")
            ) {
                Text("Add ${selectedType.replace('_', ' ')} Joint", style = MaterialTheme.typography.labelMedium)
            }
        }

        relatedConstraints.forEach { c ->
            val otherId = if (c.bodyAId == activeObject.id) c.bodyBId else c.bodyAId
            val otherName = allObjects.firstOrNull { it.id == otherId }?.name ?: otherId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(PanelDark)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${c.type} ↔ $otherName${if (c.broken) " (Broken)" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (c.broken) DangerRed else TextPrimary
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onRemoveConstraint(c.id) }
                        .testTag("physics_constraint_remove_${c.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Delete, "Remove constraint", tint = DangerRed, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun PhysicsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        color = SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(icon, null, tint = accent, modifier = Modifier.size(16.dp))
                    Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
                if (trailing != null) trailing()
            }
            content()
        }
    }
}

@Composable
private fun PhysicsPill(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = if (selected) {
        if (accent == StudioCyan) StudioCyanContainer else BlenderOrangeContainer
    } else {
        PanelDark
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PhysicsSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    testTag: String,
    decimals: Int = 2,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                text = if (decimals == 0) value.roundToInt().toString()
                else String.format(Locale.US, "%.${decimals}f", value),
                style = MonoNumericStyle,
                color = BlenderOrange
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = BlenderOrange,
                activeTrackColor = BlenderOrange,
                inactiveTrackColor = BorderHairline
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun AxisLockRow(
    locks: List<Boolean>,
    prefix: String,
    onToggle: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf("X", "Y", "Z").forEachIndexed { idx, axis ->
            val locked = locks.getOrElse(idx) { false }
            PhysicsPill(
                label = "Lock $axis",
                selected = locked,
                accent = DangerRed,
                testTag = "physics_rb_${prefix}_lock_${axis.lowercase()}",
                modifier = Modifier.weight(1f),
                onClick = { onToggle(idx) }
            )
        }
    }
}
