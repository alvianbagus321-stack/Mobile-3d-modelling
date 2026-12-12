package com.example.mcp

import com.example.data.CommandProtocol
import com.example.mods.ModMcpToolSchema

data class McpToolDescriptor(
    val toolName: String,
    val busCommand: String,
    val description: String,
    val sourceLabel: String = "Core"
)

/**
 * Registry summary of the core MCP Tools + dynamically active Mod MCP Tools
 * exposed by MeshForge's Embedded MCP Server.
 */
object McpToolCatalog {
    val officialTools: List<McpToolDescriptor> = listOf(
        McpToolDescriptor("get_scene_hierarchy", CommandProtocol.SCENE_GET_STATE, "List objects, transforms, materials, vertex/face counts"),
        McpToolDescriptor("add_primitive", CommandProtocol.SCENE_ADD_PRIMITIVE, "Spawn cube, sphere, cylinder, cone, plane, torus, icosphere, or light"),
        McpToolDescriptor("transform_object", CommandProtocol.OBJECT_SET_TRANSFORM, "Move, rotate, or scale object (absolute or relative)"),
        McpToolDescriptor("manage_object", CommandProtocol.OBJECT_DUPLICATE, "Duplicate, delete, rename, toggle visibility, or reparent"),
        McpToolDescriptor("edit_mesh", CommandProtocol.EDIT_EXTRUDE, "Select faces/indices, extrude, inset, subdivide, transform, smooth"),
        McpToolDescriptor("set_material", CommandProtocol.MATERIAL_UPDATE, "Apply 34+ presets or configure physical glass (transmission/IOR/clearcoat/sheen/iridescence), UV tiling, bump & PBR"),
        McpToolDescriptor("batch_build_commands", CommandProtocol.SCENE_BATCH_EXECUTE, "Run atomic multi-step model builds as 1 Undo step"),
        McpToolDescriptor("set_camera", CommandProtocol.CAMERA_SET_CUSTOM, "Presets, focus_object_ids, relative orbit/pan, projection & FOV"),
        McpToolDescriptor("get_camera_state", CommandProtocol.CAMERA_GET_STATE, "Inspect camera pose, FOV, viewport size, and visible_object_ids"),
        McpToolDescriptor("capture_viewport_screenshot", CommandProtocol.VIEWPORT_CAPTURE_SCREENSHOT, "JPEG/PNG render with clean_render, transparent_bg, and diagnostic overlays"),
        McpToolDescriptor("capture_multiview_sheet", CommandProtocol.VIEWPORT_CAPTURE_MULTIVIEW, "Capture 2x2 or 3x2 multi-angle orthographic/iso contact sheet in 1 image"),
        McpToolDescriptor("set_viewport_display", CommandProtocol.VIEWPORT_SET_DISPLAY, "Switch shading/normals/wireframe overlay, toggle grid/axes/gizmo, isolate objects"),
        McpToolDescriptor("manage_camera_bookmarks", CommandProtocol.CAMERA_BOOKMARKS, "Save, load, list, or delete named camera views (persisted in .pblend)"),
        McpToolDescriptor("analyze_spatial_layout", CommandProtocol.SCENE_ANALYZE_SPATIAL, "Detect floating/buried objects, AABB overlaps, scene bounds & pair distances"),
        McpToolDescriptor("export_scene", CommandProtocol.IO_EXPORT_GLB, "Export active scene to local .glb or .obj file path"),
        McpToolDescriptor("list_and_toggle_mods", CommandProtocol.MOD_LOAD, "List installed mods and enable/disable mods live via MCP"),
        McpToolDescriptor("configure_timeline", CommandProtocol.ANIMATION_CONFIGURE_TIMELINE, "Set FPS, frame range, loop, play/pause/stop, or seek timeline frame"),
        McpToolDescriptor("set_keyframes", CommandProtocol.ANIMATION_SET_KEYFRAMES, "Add or update keyframes (position, rotation SLERP, scale, material, light, camera) with easing"),
        McpToolDescriptor("apply_motion_preset", CommandProtocol.ANIMATION_APPLY_PRESET, "Bake turntable, orbit_around, bob_float, shake_vibrate, bezier path, recoil, or dolly zoom"),
        McpToolDescriptor("setup_rig_pivot", CommandProtocol.RIG_SETUP_PIVOT, "Shift object pivot (bottom_center/center/top_center/xyz) or create hierarchical joint/bone"),
        McpToolDescriptor("create_vfx_emitter", CommandProtocol.VFX_CREATE_EMITTER, "Spawn deterministic GPU particle emitter (burst/stream, sprites, gradients, drag/gravity)"),
        McpToolDescriptor("create_vfx_beam_or_trail", CommandProtocol.VFX_CREATE_BEAM_OR_TRAIL, "Create procedural GLSL energy beam, motion ribbon trail, or anime slash arc"),
        McpToolDescriptor("trigger_camera_and_screen_fx", CommandProtocol.VFX_TRIGGER_SCREEN_FX, "Add deterministic camera shake, impact frames, and Bloom/Vignette/CA post-processing"),
        McpToolDescriptor("spawn_vfx_preset", CommandProtocol.VFX_SPAWN_PRESET, "Spawn layered VFX preset (explosion, energy_aura, sword_slash, laser_beam, shockwave, fire, portal)"),
        McpToolDescriptor("capture_animation_storyboard", CommandProtocol.VIEWPORT_CAPTURE_STORYBOARD, "Render multi-frame animation contact sheet (2x2 or 3x2) with FXX timestamp badges"),
        McpToolDescriptor("export_animation", CommandProtocol.IO_EXPORT_ANIMATED_GLB, "Export animated scene to .glb (AnimationClip) or .mp4 video (720p/1080p H.264)"),
        McpToolDescriptor("merge_and_boolean_objects", CommandProtocol.MESH_BOOLEAN, "Join meshes or run offline CSG boolean (union, subtract, intersect)"),
        McpToolDescriptor("cut_and_slice_mesh", CommandProtocol.MESH_BISECT, "Plane bisect/slice, Edit Mode loop_cut, or knife_split on a mesh"),
        McpToolDescriptor("separate_mesh", CommandProtocol.MESH_SEPARATE, "Separate selected faces or disconnected loose parts into new objects"),
        McpToolDescriptor("export_asset", CommandProtocol.IO_EXPORT_GLB, "Self-service export (glb/gltf/obj/stl/pblend/png_render/mp4_animation) with SHA-256 & HTTP download URL"),
        McpToolDescriptor("list_exported_files", "exports.list", "List available AI-ready exported files with live tunnel/LAN download URLs"),
        McpToolDescriptor("download_exported_file", "exports.download", "Download exported binary file in verified Base64 chunks over MCP (up to 1MB/chunk)"),
        McpToolDescriptor("delete_exported_file", "exports.delete", "Delete one or all managed exported files to reclaim phone storage"),
        McpToolDescriptor("create_or_update_particle_emitter", CommandProtocol.PARTICLE_CREATE, "Create, update, trigger burst, or delete a first-class GPU ParticleEmitter (7 presets + custom)"),
        McpToolDescriptor("run_script", CommandProtocol.SCRIPT_RUN, "Execute isolated JS script with studio SDK (Three.js, particles, onUpdate) & auto-cleanup"),
        McpToolDescriptor("manage_scripts", CommandProtocol.SCRIPT_LIST_ACTIVE, "List, save, load, delete, stop/stop_all, run saved scripts, or inspect built-in templates"),
        McpToolDescriptor("get_scripting_api_docs", "docs.scripting_api", "Read Markdown reference for studio JS SDK, Physics, 3D Fluid, ParticleEmitter & templates"),
        McpToolDescriptor("configure_physics_world", CommandProtocol.PHYSICS_CONFIGURE_WORLD, "Play/pause/step/reset physics & fluid world, set gravity, ground plane, solver & debug colliders"),
        McpToolDescriptor("set_rigid_body", CommandProtocol.PHYSICS_SET_RIGID_BODY, "Configure Rigid Body (dynamic/static/kinematic), collider shape, material preset, buoyancy & locks"),
        McpToolDescriptor("add_physics_constraint", CommandProtocol.PHYSICS_ADD_CONSTRAINT, "Add or remove hinge, point_to_point, spring, or breakable lock joint between two Rigid Bodies"),
        McpToolDescriptor("apply_physics_force", CommandProtocol.PHYSICS_APPLY_FORCE, "Apply impulse, torque, unified explosion_blast (Rigid+Cloth+Fluid), or spawn Wind/Vortex/Attractor field"),
        McpToolDescriptor("setup_cloth_simulation", CommandProtocol.CLOTH_SETUP, "Enable real-time Verlet Cloth on a mesh with pin modes, stiffness, wind & rigid body collision"),
        McpToolDescriptor("setup_liquid_simulation", CommandProtocol.FLUID_SETUP, "Real 3D PBF Liquid + Marching Cubes (domain, inflow, outflow, liquid volume, hollow effector, presets, freeze_to_mesh)"),
        McpToolDescriptor("bake_physics_and_fluid", CommandProtocol.PHYSICS_BAKE_AND_FLUID, "Deterministically bake Rigid Body keyframes & 3D Fluid frame cache to Timeline for storyboard/MP4/GLB"),
        McpToolDescriptor("physics_query", CommandProtocol.PHYSICS_QUERY, "Run anti-bug physics diagnostics, 3D raycast, body velocity/NaN telemetry, or world status"),
        McpToolDescriptor("list_material_presets", CommandProtocol.MATERIAL_LIST_PRESETS, "List all 34 built-in offline procedural PBR, physical glass, and animated GLSL shader material presets"),
        McpToolDescriptor("configure_environment", CommandProtocol.ENVIRONMENT_CONFIGURE, "Switch offline PMREM studio environment (studio_softbox/bright_day/dark_rim/neon_cyber) & reflection intensity"),
        McpToolDescriptor("apply_modifier", CommandProtocol.MESH_APPLY_MODIFIER, "Apply geometry modifier (solidify shell with wall thickness & rim fill, or subdivide) to a mesh"),
        McpToolDescriptor("import_model", CommandProtocol.IO_IMPORT_NATIVE_MODEL, "Import 3D model (GLB/glTF/OBJ+MTL/STL/FBX/PLY/DAE/ZIP) from local_path, url, or base64 with auto-sanitization & ImportReport")
    )

    fun buildCombinedTools(activeModTools: List<ModMcpToolSchema>): List<McpToolDescriptor> {
        val dynamic = activeModTools.map { modTool ->
            McpToolDescriptor(
                toolName = modTool.name,
                busCommand = CommandProtocol.MOD_INVOKE_MCP_TOOL,
                description = modTool.description,
                sourceLabel = modTool.modId
            )
        }
        return officialTools + dynamic
    }
}
