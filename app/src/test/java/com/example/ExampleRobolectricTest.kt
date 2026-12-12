package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.CommandProtocol
import com.example.data.FluidObjectState
import com.example.data.LightParams
import com.example.data.PrimitiveType
import com.example.data.SceneSnapshot
import com.example.data.ShadingMode
import com.example.mcp.McpToolExecutor
import com.example.scripting.ScriptRepository
import com.example.viewmodel.FxSubTab
import com.example.viewmodel.InspectSubTab
import com.example.viewmodel.StudioMainTab
import com.example.viewmodel.StudioUiState
import com.example.viewmodel.StudioViewModel
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("MeshForge", appName)
  }

  @Test
  fun phase6_sceneSnapshotAnimationVfxParse() {
    val stateJson = JSONObject(
      """
      {
        "animation": {
          "fps": 60,
          "startFrame": 0,
          "endFrame": 180,
          "currentFrame": 45,
          "loop": true,
          "playing": true,
          "trackCount": 2,
          "totalKeyframes": 6,
          "keyframeFrames": [0, 45, 90],
          "activeObjectKeyframeFrames": [0, 45]
        },
        "vfx": {
          "layers": [
            {
              "id": "vfx_1",
              "name": "Sword Slash",
              "kind": "slash_arc",
              "triggerFrame": 30,
              "durationFrames": 14,
              "color": "#38BDF8",
              "detail": "Slash VFX"
            }
          ],
          "postProcess": {
            "bloomEnabled": true,
            "bloomStrength": 1.1,
            "bloomThreshold": 0.65,
            "vignette": 0.25,
            "chromaticAberration": 0.15
          }
        }
      }
      """.trimIndent()
    )
    val snap = SceneSnapshot.fromEngineStateJson(stateJson)
    assertEquals(60, snap.animation.fps)
    assertEquals(45, snap.animation.currentFrame)
    assertEquals(listOf(0, 45, 90), snap.animation.keyframeFrames)
    assertEquals(listOf(0, 45), snap.animation.activeObjectKeyframeFrames)
    assertEquals(1, snap.vfx.layers.size)
    assertEquals(listOf(30), snap.vfx.vfxTriggerFrames)
    assertTrue(snap.vfx.postProcess.bloomEnabled)
    assertEquals(0.25f, snap.vfx.postProcess.vignette, 0.001f)
  }

  @Test
  fun particleEmitter_sceneSnapshotRoundTrip() {
    val stateJson = JSONObject(
      """
      {
        "activeObjectId": "obj_fire_1",
        "selectedIds": ["obj_fire_1"],
        "objects": [
          {
            "id": "obj_fire_1",
            "name": "Torch Fire",
            "primitiveType": "particle_emitter",
            "visible": true,
            "locked": false,
            "position": {"x": 0.0, "y": 1.5, "z": 0.0},
            "rotationDeg": {"x": 0.0, "y": 0.0, "z": 0.0},
            "scale": {"x": 1.0, "y": 1.0, "z": 1.0},
            "particle": {
              "preset": "fire",
              "sprite": "soft_glow",
              "maxParticles": 350,
              "mode": "continuous",
              "rate": 75.0,
              "shape": "cone",
              "shapeRadius": 0.35,
              "worldSpace": true,
              "blending": "additive",
              "colorOverLife": ["#ffffff", "#ffaa00", "#ff2200"],
              "sizeOverLife": [0.35, 0.55, 0.08],
              "opacityOverLife": [0.95, 0.7, 0.0],
              "floorCollision": {"enabled": true, "floorY": 0.0, "bounciness": 0.45}
            }
          }
        ]
      }
      """.trimIndent()
    )
    val snap = SceneSnapshot.fromEngineStateJson(stateJson)
    val emitter = snap.activeObject
    assertNotNull(emitter)
    assertEquals(PrimitiveType.PARTICLE_EMITTER, emitter!!.primitiveType)
    assertTrue(emitter.primitiveType.isParticleEmitter)
    assertFalse(emitter.primitiveType.isMesh)
    val cfg = emitter.particle
    assertNotNull(cfg)
    assertEquals("fire", cfg!!.preset)
    assertEquals(350, cfg.maxParticles)
    assertEquals("cone", cfg.shape)
    assertTrue(cfg.floorCollisionEnabled)
    assertEquals(3, cfg.colorOverLife.size)
  }

  @Test
  fun particleEmitter_compilerValidatesPresetsClampsMaxParticlesAndRejectsInvalidPayloads() {
    val createArgs = buildJsonObject {
      put("action", "create")
      put("preset", "fire")
      put("name", "Campfire")
      put("parent_id", "obj_torch")
      put("config", buildJsonObject {
        put("maxParticles", 99999)
        put("rate", 80)
      })
    }
    val (cmd, payload) = McpToolExecutor.compileParticleEmitterCommand(createArgs)
    assertEquals(CommandProtocol.PARTICLE_CREATE, cmd)
    assertEquals("fire", payload.optString("preset"))
    assertEquals("Campfire", payload.optString("name"))
    assertEquals("obj_torch", payload.optString("parentId"))
    assertEquals(2000, payload.optJSONObject("config")?.optInt("maxParticles"))

    val (burstCmd, burstPayload) = McpToolExecutor.compileParticleEmitterCommand(
      buildJsonObject {
        put("action", "trigger_burst")
        put("emitter_id", "obj_fire_1")
        put("burst_count", 5000)
      }
    )
    assertEquals(CommandProtocol.PARTICLE_TRIGGER_BURST, burstCmd)
    assertEquals("obj_fire_1", burstPayload.optString("emitterId"))
    assertEquals(2000, burstPayload.optInt("count"))

    val updateErr = runCatching {
      McpToolExecutor.compileParticleEmitterCommand(buildJsonObject { put("action", "update") })
    }
    assertTrue(updateErr.isFailure)

    val presetErr = runCatching {
      McpToolExecutor.compileParticleEmitterCommand(
        buildJsonObject {
          put("action", "create")
          put("preset", "nonexistent_preset")
        }
      )
    }
    assertTrue(presetErr.isFailure)
  }

  @Test
  fun runScript_compilerAppliesDefaultsAndRejectsBlankCode() {
    val (cmd, payload) = McpToolExecutor.compileRunScriptCommand(
      buildJsonObject {
        put("code", "studio.log('hello');")
      }
    )
    assertEquals(CommandProtocol.SCRIPT_RUN, cmd)
    assertEquals("mcp_temp_script", payload.optString("scriptId"))
    assertEquals(true, payload.optBoolean("replacePrevious"))
    assertEquals(false, payload.optBoolean("saveToProject"))
    assertEquals(false, payload.optBoolean("autoRunOnLoad"))

    val blankErr = runCatching {
      McpToolExecutor.compileRunScriptCommand(buildJsonObject { put("code", "   ") })
    }
    assertTrue(blankErr.isFailure)

    val missingErr = runCatching {
      McpToolExecutor.compileRunScriptCommand(buildJsonObject {})
    }
    assertTrue(missingErr.isFailure)
  }

  @Test
  fun scriptRepository_crudAndPathTraversalSanitization() {
    val dir = tempFolder.newFolder("scripts_repo_test")
    val repo = ScriptRepository()
    repo.setDirectoryForTesting(dir)

    val saved = repo.saveScript(
      context = null,
      rawId = "../../evil/torch_script.js",
      name = "Torch Script",
      code = "studio.log('hi');",
      autoRunOnLoad = true
    )
    assertFalse(saved.id.contains(".."))
    assertFalse(saved.id.contains("/"))
    assertTrue(File(dir, "${saved.id}.js").isFile)
    assertFalse(File(tempFolder.root, "evil").exists())

    val fetched = repo.getScript(null, saved.id)
    assertNotNull(fetched)
    assertEquals("Torch Script", fetched!!.name)
    assertEquals("studio.log('hi');", fetched.code)
    assertTrue(fetched.autoRunOnLoad)

    assertEquals(1, repo.listScripts(null).size)
    assertTrue(repo.deleteScript(null, saved.id))
    assertTrue(repo.listScripts(null).isEmpty())
  }

  @Test
  fun physicsAndFluid_sceneSnapshotParsesWorldRigidBodyFluidClothAndForceField() {
    val stateJson = JSONObject(
      """
      {
        "activeObjectId": "obj_domain_1",
        "selectedIds": ["obj_domain_1"],
        "physics": {
          "playing": true,
          "simTime": 1.25,
          "gravityPreset": "earth",
          "gravity": [0, -9.81, 0],
          "groundPlane": true,
          "showDebugColliders": true,
          "rigidBodyCount": 2,
          "constraintCount": 1,
          "clothCount": 1,
          "fluidDomainCount": 1,
          "fluidParticleCount": 420,
          "fluidBakedFrames": 60,
          "constraints": [
            {"id": "c_1", "type": "hinge", "bodyAId": "obj_a", "bodyBId": "obj_b", "broken": false}
          ]
        },
        "objects": [
          {
            "id": "obj_domain_1",
            "name": "Water Domain",
            "primitiveType": "fluid_domain",
            "fluid": {
              "role": "domain",
              "preset": "honey_syrup",
              "renderMode": "smooth_surface",
              "maxParticles": 750,
              "viscosity": 0.45,
              "surfaceTension": 0.14
            }
          },
          {
            "id": "obj_box_rb",
            "name": "Buoyant Crate",
            "primitiveType": "cube",
            "physics": {
              "enabled": true,
              "bodyType": "dynamic",
              "colliderShape": "box",
              "materialPreset": "wood",
              "mass": 2.5,
              "buoyancy": 1.8,
              "linearLock": [false, false, true],
              "angularLock": [true, false, false]
            }
          },
          {
            "id": "obj_flag",
            "name": "Flag Cloth",
            "primitiveType": "plane",
            "cloth": {
              "enabled": true,
              "pinMode": "left_edge",
              "stiffness": 0.9,
              "windInfluence": 1.5
            }
          },
          {
            "id": "obj_wind",
            "name": "Wind Field",
            "primitiveType": "force_field",
            "forceField": {
              "enabled": true,
              "fieldType": "wind",
              "strength": 14.0,
              "radius": 10.0,
              "direction": [1, 0, 0]
            }
          }
        ]
      }
      """.trimIndent()
    )
    val snap = SceneSnapshot.fromEngineStateJson(stateJson)
    assertTrue(snap.physics.playing)
    assertTrue(snap.physics.hasAnySimulation)
    assertTrue(snap.physics.showDebugColliders)
    assertEquals(420, snap.physics.fluidParticleCount)
    assertEquals(1, snap.physics.constraints.size)

    val domain = snap.objects.first { it.id == "obj_domain_1" }
    assertEquals(PrimitiveType.FLUID_DOMAIN, domain.primitiveType)
    assertTrue(domain.primitiveType.isPhysicsFluidHelper)
    assertFalse(domain.primitiveType.isMesh)
    assertEquals("honey_syrup", domain.fluid?.preset)
    assertEquals(750, domain.fluid?.maxParticles)

    val crate = snap.objects.first { it.id == "obj_box_rb" }
    assertEquals("wood", crate.physics?.materialPreset)
    assertEquals(1.8f, crate.physics?.buoyancy ?: 0f, 0.001f)
    assertEquals(listOf(false, false, true), crate.physics?.linearLock)

    val cloth = snap.objects.first { it.id == "obj_flag" }
    assertEquals("left_edge", cloth.cloth?.pinMode)

    val wind = snap.objects.first { it.id == "obj_wind" }
    assertEquals(PrimitiveType.FORCE_FIELD, wind.primitiveType)
    assertEquals("wind", wind.forceField?.fieldType)
  }

  @Test
  fun physicsAndFluid_mcpCompilersValidateAndNormalizeAll8Tools() {
    // 1. configure_physics_world
    val (worldCmd, worldPayload) = McpToolExecutor.compileConfigurePhysicsWorld(
      buildJsonObject {
        put("action", "configure")
        put("gravity_preset", "moon")
        put("ground_plane", true)
        put("solver_iterations", 99)
      }
    )
    assertEquals(CommandProtocol.PHYSICS_CONFIGURE_WORLD, worldCmd)
    assertEquals("moon", worldPayload.optString("gravityPreset"))
    assertEquals(30, worldPayload.optInt("solverIterations"))

    // 2. set_rigid_body
    val (rbCmd, rbPayload) = McpToolExecutor.compileSetRigidBody(
      buildJsonObject {
        put("object_id", "obj_1")
        put("body_type", "dynamic")
        put("material_preset", "rubber_ball")
        put("buoyancy", 1.75)
      }
    )
    assertEquals(CommandProtocol.PHYSICS_SET_RIGID_BODY, rbCmd)
    assertEquals("obj_1", rbPayload.optString("objectId"))
    assertEquals("rubber_ball", rbPayload.optString("materialPreset"))
    assertEquals(1.75, rbPayload.optDouble("buoyancy"), 0.001)

    // 3. add_physics_constraint (defaults collideConnected=false)
    val (cCmd, cPayload) = McpToolExecutor.compileAddPhysicsConstraint(
      buildJsonObject {
        put("type", "lock")
        put("body_a_id", "obj_a")
        put("body_b_id", "obj_b")
        put("break_force", 65.0)
      }
    )
    assertEquals(CommandProtocol.PHYSICS_ADD_CONSTRAINT, cCmd)
    assertFalse(cPayload.optBoolean("collideConnected", true))
    assertEquals(65.0, cPayload.optDouble("breakForce"), 0.001)

    // 4. apply_physics_force (create_force_field + explosion_blast)
    val (fCmd, fPayload) = McpToolExecutor.compileApplyPhysicsForce(
      buildJsonObject {
        put("mode", "create_force_field")
        put("field_type", "vortex")
        put("strength", 18.0)
      }
    )
    assertEquals(CommandProtocol.PHYSICS_APPLY_FORCE, fCmd)
    assertEquals("vortex", fPayload.optString("fieldType"))

    // 5. setup_cloth_simulation (clamps segments to 12..24)
    val (clCmd, clPayload) = McpToolExecutor.compileSetupClothSimulation(
      buildJsonObject {
        put("object_id", "obj_plane")
        put("pin_mode", "top_corners")
        put("segments_x", 100)
      }
    )
    assertEquals(CommandProtocol.CLOTH_SETUP, clCmd)
    assertEquals(24, clPayload.optInt("segmentsX"))

    // 6. setup_liquid_simulation (validates presets, clamps max_particles, requires object_id on set_effector)
    val (liqCmd, liqPayload) = McpToolExecutor.compileSetupLiquidSimulation(
      buildJsonObject {
        put("action", "create_domain")
        put("preset", "molten_lava")
        put("render_mode", "smooth_surface")
        put("max_particles", 9999)
      }
    )
    assertEquals(CommandProtocol.FLUID_SETUP, liqCmd)
    assertEquals("molten_lava", liqPayload.optString("preset"))
    assertEquals(2000, liqPayload.optInt("maxParticles"))

    val missingObjErr = runCatching {
      McpToolExecutor.compileSetupLiquidSimulation(buildJsonObject { put("action", "set_effector") })
    }
    assertTrue(missingObjErr.isFailure)

    val badPresetErr = runCatching {
      McpToolExecutor.compileSetupLiquidSimulation(
        buildJsonObject {
          put("action", "create_domain")
          put("preset", "fake_wave_plane")
        }
      )
    }
    assertTrue(badPresetErr.isFailure)

    // 7. bake_physics_and_fluid
    val (bakeCmd, bakePayload) = McpToolExecutor.compileBakePhysicsAndFluid(
      buildJsonObject {
        put("start_frame", 0)
        put("end_frame", 60)
        put("fps", 30)
      }
    )
    assertEquals(CommandProtocol.PHYSICS_BAKE_AND_FLUID, bakeCmd)
    assertEquals(60, bakePayload.optInt("endFrame"))

    // 8. physics_query
    val (qCmd, qPayload) = McpToolExecutor.compilePhysicsQuery(
      buildJsonObject { put("query_type", "diagnose") }
    )
    assertEquals(CommandProtocol.PHYSICS_QUERY, qCmd)
    assertEquals("diagnose", qPayload.optString("queryType"))
  }

  @Test
  fun materialEngine_sceneSnapshotParsesPhysicalMaterialAndEnvironment() {
    assertEquals(ShadingMode.MATERIAL_PREVIEW, SceneSnapshot().shadingMode)

    val stateJson = JSONObject(
      """
      {
        "activeObjectId": "obj_glass_1",
        "selectedIds": ["obj_glass_1"],
        "shadingMode": "material",
        "environment": {
          "preset": "neon_cyber",
          "intensity": 1.45
        },
        "objects": [
          {
            "id": "obj_glass_1",
            "name": "Crystal Cup",
            "primitiveType": "cylinder",
            "material": {
              "presetId": "tinted_bottle_glass",
              "baseColor": "#DDF4FF",
              "roughness": 0.06,
              "metallic": 0.0,
              "transmission": 0.96,
              "ior": 1.52,
              "thickness": 0.65,
              "attenuationColor": "#22A861",
              "attenuationDistance": 1.2,
              "clearcoat": 0.85,
              "clearcoatRoughness": 0.08,
              "sheen": 0.15,
              "sheenRoughness": 0.4,
              "sheenColor": "#FFFFFF",
              "iridescence": 0.35,
              "iridescenceIOR": 1.33,
              "envMapIntensity": 1.4,
              "doubleSided": true,
              "uvRepeat": [2.5, 3.0],
              "bumpScale": 0.04
            }
          }
        ]
      }
      """.trimIndent()
    )

    val snap = SceneSnapshot.fromEngineStateJson(stateJson)
    assertEquals("neon_cyber", snap.environment.preset)
    assertEquals(1.45f, snap.environment.intensity, 0.001f)

    val mat = snap.activeObject!!.material
    assertEquals("tinted_bottle_glass", mat.presetId)
    assertEquals(0.96f, mat.transmission, 0.001f)
    assertEquals(1.52f, mat.ior, 0.001f)
    assertEquals(0.65f, mat.thickness, 0.001f)
    assertEquals("#22A861", mat.attenuationColor)
    assertEquals(1.2f, mat.attenuationDistance, 0.001f)
    assertEquals(0.85f, mat.clearcoat, 0.001f)
    assertEquals(0.35f, mat.iridescence, 0.001f)
    assertEquals(1.33f, mat.iridescenceIOR, 0.001f)
    assertEquals(1.4f, mat.envMapIntensity, 0.001f)
    assertTrue(mat.doubleSided)
    assertEquals(2.5f, mat.uvRepeatU, 0.001f)
    assertEquals(3.0f, mat.uvRepeatV, 0.001f)
    assertEquals(0.04f, mat.bumpScale, 0.001f)
  }

  @Test
  fun materialEngine_mcpCompilersValidateSetMaterialEnvironmentAndModifier() {
    // 1. set_material with preset + multi-object + physical & UV overrides
    val (matCmd, matPayload) = McpToolExecutor.compileSetMaterialCommand(
      buildJsonObject {
        put("object_ids", buildJsonArray { add("obj_a"); add("obj_b") })
        put("preset", "clear_glass")
        put("color_tint", "#E0F2FE")
        put("transmission", 1.5) // clamped to 1.0
        put("ior", 1.52)
        put("clearcoat", 0.9)
        put("bump_scale", 0.05)
        put("uv_repeat", buildJsonArray { add(3.0); add(2.0) })
      }
    )
    assertEquals(CommandProtocol.MATERIAL_UPDATE, matCmd)
    assertEquals("clear_glass", matPayload.optString("preset"))
    assertEquals("#E0F2FE", matPayload.optString("baseColor"))
    assertEquals(2, matPayload.optJSONArray("ids")?.length())
    assertEquals(1.0, matPayload.optDouble("transmission"), 0.001)
    assertEquals(1.52, matPayload.optDouble("ior"), 0.001)
    assertEquals(0.9, matPayload.optDouble("clearcoat"), 0.001)
    assertEquals(3.0, matPayload.optJSONArray("uvRepeat")?.optDouble(0) ?: 0.0, 0.001)

    // 2. configure_environment valid + invalid preset rejection
    val (envCmd, envPayload) = McpToolExecutor.compileConfigureEnvironmentCommand(
      buildJsonObject {
        put("preset", "dark_rim")
        put("env_intensity", 1.8)
        put("studio_light_enabled", false)
      }
    )
    assertEquals(CommandProtocol.ENVIRONMENT_CONFIGURE, envCmd)
    assertEquals("dark_rim", envPayload.optString("preset"))
    assertEquals(1.8, envPayload.optDouble("envIntensity"), 0.001)
    assertFalse(envPayload.optBoolean("studioLightEnabled", true))

    val badEnvErr = runCatching {
      McpToolExecutor.compileConfigureEnvironmentCommand(buildJsonObject { put("preset", "sunset_hdr") })
    }
    assertTrue(badEnvErr.isFailure)

    // 3. apply_modifier solidify clamping + invalid modifier rejection
    val (modCmd, modPayload) = McpToolExecutor.compileApplyModifierCommand(
      buildJsonObject {
        put("object_id", "obj_cup")
        put("modifier", "solidify")
        put("thickness", 0.08)
        put("offset", -1.0)
        put("fill_rim", true)
      }
    )
    assertEquals(CommandProtocol.MESH_APPLY_MODIFIER, modCmd)
    assertEquals("obj_cup", modPayload.optString("objectId"))
    assertEquals("solidify", modPayload.optString("modifier"))
    assertEquals(0.08, modPayload.optDouble("thickness"), 0.001)
    assertTrue(modPayload.optBoolean("fillRim"))

    val badModErr = runCatching {
      McpToolExecutor.compileApplyModifierCommand(buildJsonObject { put("modifier", "decimate") })
    }
    assertTrue(badModErr.isFailure)
  }

  @Test
  fun uiRedesign_viewportFirstDefaultsAndFiveTabNavigation() {
    val defaultState = StudioUiState()
    assertNull(defaultState.activeMainTab)
    assertFalse(defaultState.isTimelineExpanded)
    assertFalse(defaultState.isZenMode)
    assertEquals(0.44f, defaultState.portraitSheetFraction, 0.001f)
    assertEquals(5, StudioMainTab.entries.size)

    val vm = StudioViewModel()
    assertNull(vm.uiState.value.activeMainTab)

    // Opening Scene tab activates it
    vm.toggleMainTab(StudioMainTab.SCENE)
    assertEquals(StudioMainTab.SCENE, vm.uiState.value.activeMainTab)

    // Switching to Inspect tab updates activeMainTab and supports sub-tab switching
    vm.toggleMainTab(StudioMainTab.INSPECT)
    assertEquals(StudioMainTab.INSPECT, vm.uiState.value.activeMainTab)
    vm.selectInspectSubTab(InspectSubTab.MATERIAL)
    assertEquals(InspectSubTab.MATERIAL, vm.uiState.value.inspectSubTab)

    // Switching to FX tab and sub-tab
    vm.toggleMainTab(StudioMainTab.FX)
    assertEquals(StudioMainTab.FX, vm.uiState.value.activeMainTab)
    vm.selectFxSubTab(FxSubTab.LIQUID)
    assertEquals(FxSubTab.LIQUID, vm.uiState.value.fxSubTab)

    // Switching to Script tab syncs scriptEditor.isOpen
    vm.toggleMainTab(StudioMainTab.SCRIPT)
    assertEquals(StudioMainTab.SCRIPT, vm.uiState.value.activeMainTab)
    assertTrue(vm.uiState.value.scriptEditor.isOpen)

    // Re-tapping the active tab closes it back to pure Viewport-First state
    vm.toggleMainTab(StudioMainTab.SCRIPT)
    assertNull(vm.uiState.value.activeMainTab)
    assertFalse(vm.uiState.value.scriptEditor.isOpen)
  }

  @Test
  fun uiRedesign_zenModeAndSheetDetentClamping() {
    val vm = StudioViewModel()
    vm.toggleMainTab(StudioMainTab.MCP)
    vm.toggleTimelineExpanded()
    assertEquals(StudioMainTab.MCP, vm.uiState.value.activeMainTab)
    assertTrue(vm.uiState.value.isTimelineExpanded)

    // Entering Zen Mode hides open panels and collapses timeline
    vm.toggleZenMode()
    assertTrue(vm.uiState.value.isZenMode)
    assertNull(vm.uiState.value.activeMainTab)
    assertFalse(vm.uiState.value.isTimelineExpanded)

    // Opening any tab while in Zen Mode automatically exits Zen Mode
    vm.openMainTab(StudioMainTab.SCENE)
    assertFalse(vm.uiState.value.isZenMode)
    assertEquals(StudioMainTab.SCENE, vm.uiState.value.activeMainTab)

    // Portrait sheet detent clamps safely within bounds (0.36f..0.86f)
    vm.setPortraitSheetFraction(0.10f)
    assertEquals(0.36f, vm.uiState.value.portraitSheetFraction, 0.001f)
    vm.setPortraitSheetFraction(1.25f)
    assertEquals(0.86f, vm.uiState.value.portraitSheetFraction, 0.001f)
    vm.setPortraitSheetFraction(0.55f)
    assertEquals(0.55f, vm.uiState.value.portraitSheetFraction, 0.001f)

    // Close active panel resets tab to null
    vm.closeActivePanel()
    assertNull(vm.uiState.value.activeMainTab)
  }

  @Test
  fun liquidObjectProperty_parsesRoleViscosityBuoyancyAndCompilesMcp() {
    val stateJson = JSONObject(
      """
      {
        "activeObjectId": "obj_cube_liquid",
        "selectedIds": ["obj_cube_liquid"],
        "editState": {
          "mode": "edit",
          "interactiveTool": "knife_split",
          "knifePendingCount": 1
        },
        "objects": [
          {
            "id": "obj_cube_liquid",
            "name": "Honey Blob",
            "primitiveType": "cube",
            "fluid": {
              "role": "liquid",
              "preset": "honey_syrup",
              "renderMode": "smooth_surface",
              "viscosity": 0.42,
              "buoyancyForce": 2.35,
              "surfaceTension": 0.18,
              "particleRadius": 0.11,
              "color": "#F59E0B",
              "hideSourceMesh": true,
              "domainId": "obj_auto_dom"
            }
          }
        ]
      }
      """.trimIndent()
    )
    val snap = SceneSnapshot.fromEngineStateJson(stateJson)
    assertEquals("knife_split", snap.editState.interactiveTool)
    assertEquals(1, snap.editState.knifePendingCount)

    val liquidObj = snap.activeObject!!
    val f = liquidObj.fluid!!
    assertTrue(f.isLiquidRole)
    assertEquals("liquid", f.role)
    assertEquals("honey_syrup", f.preset)
    assertEquals(0.42f, f.viscosity, 0.001f)
    assertEquals(2.35f, f.buoyancyForce, 0.001f)
    assertEquals("#F59E0B", f.color)
    assertTrue(f.hideSourceMesh)

    val (cmd, payload) = McpToolExecutor.compileSetupLiquidSimulation(
      buildJsonObject {
        put("action", "make_liquid")
        put("object_id", "obj_cube_liquid")
        put("preset", "honey_syrup")
        put("viscosity", 0.5)
        put("buoyancy_force", 2.4)
        put("color", "#F59E0B")
        put("hide_source_mesh", true)
      }
    )
    assertEquals(CommandProtocol.FLUID_SETUP, cmd)
    assertEquals("make_liquid", payload.optString("action"))
    assertEquals("obj_cube_liquid", payload.optString("objectId"))
    assertEquals(2.4, payload.optDouble("buoyancyForce"), 0.001)
    assertEquals(0.5, payload.optDouble("viscosity"), 0.001)

    val missingMakeLiquidObj = runCatching {
      McpToolExecutor.compileSetupLiquidSimulation(buildJsonObject { put("action", "make_liquid") })
    }
    assertTrue(missingMakeLiquidObj.isFailure)
  }

  @Test
  fun customParticleAndLightDefaults_builderStateAndMcpValidation() {
    val vm = StudioViewModel()
    assertFalse(vm.uiState.value.showCustomParticleDialog)
    vm.addParticleEmitter("custom")
    assertTrue(vm.uiState.value.showCustomParticleDialog)
    vm.dismissCustomParticleBuilder()
    assertFalse(vm.uiState.value.showCustomParticleDialog)

    val (pCmd, pPayload) = McpToolExecutor.compileParticleEmitterCommand(
      buildJsonObject {
        put("action", "create")
        put("preset", "custom")
        put("name", "Arcane Vortex")
        put("config", buildJsonObject {
          put("mode", "continuous")
          put("rate", 95)
          put("maxParticles", 450)
          put("sprite", "star")
        })
      }
    )
    assertEquals(CommandProtocol.PARTICLE_CREATE, pCmd)
    assertEquals("custom", pPayload.optString("preset"))
    assertEquals("Arcane Vortex", pPayload.optString("name"))
    assertEquals(450, pPayload.optJSONObject("config")?.optInt("maxParticles"))

    val defaultLight = LightParams()
    assertEquals(4.5f, defaultLight.intensity, 0.01f)
    assertEquals(36f, defaultLight.distance, 0.01f)
    assertEquals(1.0f, defaultLight.decay, 0.01f)

    val parsedPoint = LightParams.fromJson(JSONObject().put("intensity", 24.0).put("distance", 36.0).put("decay", 1.0))!!
    assertEquals(24f, parsedPoint.intensity, 0.01f)
    assertEquals(36f, parsedPoint.distance, 0.01f)
    assertEquals(1.0f, parsedPoint.decay, 0.01f)
  }
}
