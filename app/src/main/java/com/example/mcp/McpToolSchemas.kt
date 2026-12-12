package com.example.mcp

import com.example.mods.ModMcpToolSchema
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Complete MCP JSON-RPC 2.0 `tools/list` and `resources/list` schemas for MeshForge's
 * 37 core modeling, cut/slice/boolean, camera/vision, animation, rigging, VFX, particle emitter,
 * in-app scripting, and self-service export/download tools plus dynamically merged active Mod tools.
 */
object McpToolSchemas {
    const val PROTOCOL_VERSION = "2025-03-26"
    const val SERVER_NAME = "MeshForge Embedded MCP"
    const val SERVER_VERSION = "1.3.0"
    const val SCENE_RESOURCE_URI = "scene://current/json"
    const val MODS_RESOURCE_URI = "mods://installed/json"
    const val SCRIPTING_DOCS_RESOURCE_URI = "docs://scripting-api/md"

    private fun vec3Schema(description: String): JsonObject = buildJsonObject {
        put("description", "$description. Accepts {x, y, z} object or [x, y, z] array.")
        putJsonObject("properties") {
            putJsonObject("x") { put("type", "number") }
            putJsonObject("y") { put("type", "number") }
            putJsonObject("z") { put("type", "number") }
        }
    }

    fun buildToolsList(dynamicModTools: List<ModMcpToolSchema> = emptyList()): JsonArray = buildJsonArray {
        // 1. get_scene_hierarchy
        add(buildJsonObject {
            put("name", "get_scene_hierarchy")
            put(
                "description",
                "Returns the full live 3D scene hierarchy including object IDs, names, types, parent IDs, transforms (position, rotationDeg, scale), PBR materials, lights, vertex/face/triangle counts, active selection, and camera metadata."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {}
            }
        })

        // 2. add_primitive
        add(buildJsonObject {
            put("name", "add_primitive")
            put(
                "description",
                "Adds a new editable 3D primitive mesh (cube, sphere, cylinder, cone, plane, torus, icosphere) or light (directional_light, point_light) to the scene."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("type") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("cube")
                            add("sphere")
                            add("cylinder")
                            add("cone")
                            add("plane")
                            add("torus")
                            add("icosphere")
                            add("directional_light")
                            add("point_light")
                        }
                        put("description", "Primitive mesh or light type to spawn.")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "Optional custom name shown in the Scene Outliner.")
                    }
                    put("position", vec3Schema("Spawn world position (x, y, z)"))
                    put("rotation", vec3Schema("Initial Euler rotation in degrees (x, y, z)"))
                    put("scale", vec3Schema("Initial scale (x, y, z)"))
                    putJsonObject("segments") {
                        put("type", "integer")
                        put("description", "Primary subdivision/radial segment count (or [segmentsA, segmentsB]).")
                    }
                    putJsonObject("segments_b") {
                        put("type", "integer")
                        put("description", "Optional secondary segment count (e.g., sphere rings or torus major segments).")
                    }
                    putJsonObject("color_hex") {
                        put("type", "string")
                        put("description", "Optional hex color string, e.g. #E08A4B.")
                    }
                }
                putJsonArray("required") { add("type") }
            }
        })

        // 3. transform_object
        add(buildJsonObject {
            put("name", "transform_object")
            put(
                "description",
                "Transforms a scene object's position, rotation (degrees), and/or scale in either 'absolute' or 'relative' mode."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Target object ID (defaults to currently active object if omitted).")
                    }
                    putJsonObject("mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("absolute")
                            add("relative")
                        }
                        put("description", "Use 'absolute' to set exact values or 'relative' to apply delta offsets/multipliers.")
                    }
                    put("position", vec3Schema("Position vector"))
                    put("rotation", vec3Schema("Rotation vector in degrees"))
                    put("scale", vec3Schema("Scale vector"))
                }
                putJsonArray("required") { add("object_id") }
            }
        })

        // 4. manage_object
        add(buildJsonObject {
            put("name", "manage_object")
            put(
                "description",
                "Manages scene objects and hierarchy: duplicate, delete, rename, set_visibility, or set_parent."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("duplicate")
                            add("delete")
                            add("rename")
                            add("set_visibility")
                            add("set_parent")
                        }
                        put("description", "Object management operation to execute.")
                    }
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Primary object ID.")
                    }
                    putJsonObject("object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional list of object IDs for duplicate or delete.")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "New name (required for 'rename').")
                    }
                    putJsonObject("visible") {
                        put("type", "boolean")
                        put("description", "Visibility flag (required for 'set_visibility').")
                    }
                    putJsonObject("parent_id") {
                        put("type", "string")
                        put("description", "Parent object ID for 'set_parent' (null or empty to unparent to scene root).")
                    }
                }
                putJsonArray("required") { add("action") }
            }
        })

        // 5. edit_mesh
        add(buildJsonObject {
            put("name", "edit_mesh")
            put(
                "description",
                "Performs Blender-style Edit Mode mesh modeling operations on an object's EditableMesh: select_faces_by_normal, select_indices, extrude, inset, subdivide, transform_selection, shade_smooth, delete, or merge_vertices."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Mesh object ID to edit (auto-enters Edit Mode if needed).")
                    }
                    putJsonObject("operation") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("select_faces_by_normal")
                            add("select_indices")
                            add("extrude")
                            add("inset")
                            add("subdivide")
                            add("transform_selection")
                            add("shade_smooth")
                            add("delete")
                            add("merge_vertices")
                        }
                        put("description", "Edit Mode operation to perform.")
                    }
                    putJsonObject("selection_mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("vertex")
                            add("edge")
                            add("face")
                        }
                        put("description", "Element selection mode for select_indices or editing.")
                    }
                    put("normal", vec3Schema("Target face normal direction for select_faces_by_normal, e.g. [0,1,0] for top"))
                    putJsonObject("angle_threshold_deg") {
                        put("type", "number")
                        put("description", "Max angle deviation in degrees for select_faces_by_normal (default 35).")
                    }
                    putJsonObject("indices") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "integer") }
                        put("description", "Element indices for select_indices.")
                    }
                    putJsonObject("additive") {
                        put("type", "boolean")
                        put("description", "Add to existing selection instead of replacing.")
                    }
                    putJsonObject("distance") {
                        put("type", "number")
                        put("description", "Extrusion distance for 'extrude' (default 0.5).")
                    }
                    putJsonObject("thickness") {
                        put("type", "number")
                        put("description", "Inset fraction 0.05..0.9 for 'inset' (default 0.25).")
                    }
                    putJsonObject("depth") {
                        put("type", "number")
                        put("description", "Optional normal offset depth for 'inset' (default 0.0).")
                    }
                    put("delta_position", vec3Schema("Translation delta for transform_selection"))
                    put("delta_rotation", vec3Schema("Euler rotation delta (deg) for transform_selection"))
                    put("scale", vec3Schema("Scale factor around selection pivot for transform_selection"))
                    putJsonObject("smooth") {
                        put("type", "boolean")
                        put("description", "True for Shade Smooth, false for Shade Flat (for 'shade_smooth').")
                    }
                    putJsonObject("exit_edit_mode") {
                        put("type", "boolean")
                        put("description", "If true, returns to Object Mode after applying the operation.")
                    }
                }
                putJsonArray("required") { add("operation") }
            }
        })

        // 6. set_material
        add(buildJsonObject {
            put("name", "set_material")
            put(
                "description",
                "Applies any of the 34 built-in offline procedural/physical/shader presets (call list_material_presets to discover IDs) and/or configures MeshPhysicalMaterial properties (transmission/glass, IOR, thickness, attenuation, clearcoat, sheen, iridescence, UV repeat, bump scale, color tint, roughness, metallic, emissive, opacity, double-sided) on one or multiple mesh objects."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Single target mesh object ID (defaults to active object if object_ids is omitted).")
                    }
                    putJsonObject("object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional array of mesh object IDs to update simultaneously.")
                    }
                    putJsonObject("preset") {
                        put("type", "string")
                        put("description", "Built-in material preset ID (e.g. 'clear_glass', 'frosted_glass', 'crystal_diamond', 'polished_gold', 'red_brick', 'wood_planks', 'carbon_fiber', 'scifi_hologram', 'animated_lava').")
                    }
                    putJsonObject("color_hex") {
                        put("type", "string")
                        put("description", "Base albedo / tint color in hex format, e.g. #E6B84C.")
                    }
                    putJsonObject("color_tint") {
                        put("type", "string")
                        put("description", "Alias for color_hex — tints procedural PBR or physical preset color.")
                    }
                    putJsonObject("roughness") {
                        put("type", "number")
                        put("description", "Surface roughness from 0.0 (mirror) to 1.0 (matte).")
                    }
                    putJsonObject("metallic") {
                        put("type", "number")
                        put("description", "Metallic factor from 0.0 (dielectric) to 1.0 (metal).")
                    }
                    putJsonObject("emissive") {
                        put("type", "string")
                        put("description", "Emissive glow color in hex format, e.g. #22D3EE.")
                    }
                    putJsonObject("emissive_intensity") {
                        put("type", "number")
                        put("description", "Emissive intensity multiplier (0.0 to 10.0; defaults to 1.2 if emissive hex is non-black).")
                    }
                    putJsonObject("opacity") {
                        put("type", "number")
                        put("description", "Opacity from 0.05 to 1.0 (automatically enables transparency if < 0.99).")
                    }
                    putJsonObject("transparent") {
                        put("type", "boolean")
                        put("description", "Explicit transparency toggle.")
                    }
                    putJsonObject("transmission") {
                        put("type", "number")
                        put("description", "Physical glass/liquid optical transmission from 0.0 (opaque) to 1.0 (fully refractive glass).")
                    }
                    putJsonObject("ior") {
                        put("type", "number")
                        put("description", "Index of Refraction (1.0 to 2.5; water=1.33, glass=1.5, diamond=2.42).")
                    }
                    putJsonObject("thickness") {
                        put("type", "number")
                        put("description", "Optical volume thickness for refraction distortion (0.0 to 5.0).")
                    }
                    putJsonObject("attenuation_color") {
                        put("type", "string")
                        put("description", "Volumetric tint color hex for transmitted light (e.g. '#16804A' for emerald bottle glass).")
                    }
                    putJsonObject("attenuation_distance") {
                        put("type", "number")
                        put("description", "Mean free path distance for volumetric attenuation (0.05 to 100.0).")
                    }
                    putJsonObject("clearcoat") {
                        put("type", "number")
                        put("description", "Glossy protective topcoat layer intensity (0.0 to 1.0) for car paint, ceramic, carbon fiber.")
                    }
                    putJsonObject("clearcoat_roughness") {
                        put("type", "number")
                        put("description", "Roughness of the clearcoat layer (0.0 to 1.0).")
                    }
                    putJsonObject("sheen") {
                        put("type", "number")
                        put("description", "Microfiber grazing sheen intensity (0.0 to 1.0) for velvet and woven fabric.")
                    }
                    putJsonObject("sheen_roughness") {
                        put("type", "number")
                        put("description", "Sheen roughness (0.0 to 1.0).")
                    }
                    putJsonObject("sheen_color") {
                        put("type", "string")
                        put("description", "Sheen highlight color hex.")
                    }
                    putJsonObject("iridescence") {
                        put("type", "number")
                        put("description", "Thin-film rainbow iridescence factor (0.0 to 1.0) for soap bubbles & crystals.")
                    }
                    putJsonObject("iridescence_ior") {
                        put("type", "number")
                        put("description", "Iridescence thin-film IOR (1.0 to 2.5).")
                    }
                    putJsonObject("env_map_intensity") {
                        put("type", "number")
                        put("description", "Studio PMREM environment reflection multiplier (0.0 to 3.0).")
                    }
                    putJsonObject("double_sided") {
                        put("type", "boolean")
                        put("description", "Render both front and back faces (useful for thin sheets or soap bubbles).")
                    }
                    putJsonObject("uv_repeat") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "number") }
                        put("description", "Texture tiling scale [u, v] (e.g. [2, 2] or [4, 4]) for procedural PBR materials.")
                    }
                    putJsonObject("bump_scale") {
                        put("type", "number")
                        put("description", "Procedural micro-surface bump depth (0.0 to 0.5).")
                    }
                }
            }
        })

        // 7. batch_build_commands
        add(buildJsonObject {
            put("name", "batch_build_commands")
            put(
                "description",
                "Executes an array of modeling commands atomically in a single call and records ONE Undo entry. Automatically rolls back if any step fails. Supports '\$last' or '\$step:<index>' inside object_id/parent_id to reference objects created by earlier steps in the same batch."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("commands") {
                        put("type", "array")
                        put("description", "Ordered list of tool calls ({tool, arguments}) or engine commands ({command, payload}).")
                        putJsonObject("items") {
                            put("type", "object")
                            putJsonObject("properties") {
                                putJsonObject("tool") {
                                    put("type", "string")
                                    put("description", "MCP tool name (e.g. add_primitive, transform_object, manage_object, edit_mesh, set_material, set_camera).")
                                }
                                putJsonObject("arguments") {
                                    put("type", "object")
                                    put("description", "Arguments object matching the named MCP tool schema.")
                                }
                                putJsonObject("command") {
                                    put("type", "string")
                                    put("description", "Optional low-level SceneCommandBus command name.")
                                }
                                putJsonObject("payload") {
                                    put("type", "object")
                                    put("description", "Optional payload for low-level command.")
                                }
                            }
                        }
                    }
                }
                putJsonArray("required") { add("commands") }
            }
        })

        // 8. set_camera (Upgraded)
        add(buildJsonObject {
            put("name", "set_camera")
            put(
                "description",
                "Controls the 3D viewport camera immediately: presets (front, back, left, right, top, bottom, isometric, fit_all), focusing specific objects (focus_object_ids + padding + angle_preset), relative orbit/pan movements, projection switch (perspective/orthographic), and FOV (15-110). Returns the updated camera state."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("front")
                            add("back")
                            add("left")
                            add("right")
                            add("top")
                            add("bottom")
                            add("isometric")
                            add("fit_all")
                        }
                        put("description", "Camera view preset.")
                    }
                    putJsonObject("focus_object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional list of object IDs to frame tightly inside the viewport.")
                    }
                    putJsonObject("padding") {
                        put("type", "number")
                        put("description", "Framing margin multiplier when using focus_object_ids or fit_all (default 1.3).")
                    }
                    putJsonObject("angle_preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("front")
                            add("back")
                            add("left")
                            add("right")
                            add("top")
                            add("bottom")
                            add("isometric")
                        }
                        put("description", "Optional viewing angle when focusing focus_object_ids (e.g. 'isometric' or 'front').")
                    }
                    put("position", vec3Schema("Custom camera world position"))
                    put("look_at", vec3Schema("Custom camera look-at target point"))
                    putJsonObject("orbit_relative") {
                        put("type", "object")
                        put("description", "Relative spherical orbit around current look_at target without manual math.")
                        putJsonObject("properties") {
                            putJsonObject("yaw_deg") {
                                put("type", "number")
                                put("description", "Horizontal orbit delta in degrees.")
                            }
                            putJsonObject("pitch_deg") {
                                put("type", "number")
                                put("description", "Vertical pitch delta in degrees (positive pitches upward).")
                            }
                            putJsonObject("zoom_factor") {
                                put("type", "number")
                                put("description", "Zoom multiplier (>1 zooms in closer, <1 zooms out farther, default 1.0).")
                            }
                        }
                    }
                    putJsonObject("pan_relative") {
                        put("type", "object")
                        put("description", "Screen-space relative camera pan along camera right (dx) and up (dy) axes.")
                        putJsonObject("properties") {
                            putJsonObject("dx") { put("type", "number") }
                            putJsonObject("dy") { put("type", "number") }
                        }
                    }
                    putJsonObject("projection") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("perspective")
                            add("orthographic")
                        }
                        put("description", "Projection mode switch.")
                    }
                    putJsonObject("fov") {
                        put("type", "number")
                        put("description", "Vertical Field of View in degrees for perspective camera (15 to 110, default 50).")
                    }
                }
            }
        })

        // 9. get_camera_state
        add(buildJsonObject {
            put("name", "get_camera_state")
            put(
                "description",
                "Returns the live camera position, look_at target, projection type, FOV, viewport pixel dimensions, and visible_object_ids (all scene objects whose world bounding box intersects the active camera frustum)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {}
            }
        })

        // 10. capture_viewport_screenshot (Upgraded)
        add(buildJsonObject {
            put("name", "capture_viewport_screenshot")
            put(
                "description",
                "Captures the live WebGL 3D viewport as MCP Image Content (JPEG or PNG) with configurable resolution, clean_render (hides grid/axes/gizmo/outlines), transparent_bg (PNG), and optional 2D diagnostic overlays (object_labels, bounding_boxes, or EditableMesh face_indices)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("width") {
                        put("type", "integer")
                        put("description", "Output width in pixels (64..1920, default 768).")
                    }
                    putJsonObject("height") {
                        put("type", "integer")
                        put("description", "Output height in pixels (64..1920, default 768).")
                    }
                    putJsonObject("format") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("jpeg")
                            add("png")
                        }
                        put("description", "Output image format ('jpeg' default for speed, or 'png').")
                    }
                    putJsonObject("quality") {
                        put("type", "number")
                        put("description", "JPEG encoding quality from 0.1 to 1.0 (default 0.85).")
                    }
                    putJsonObject("clean_render") {
                        put("type", "boolean")
                        put("description", "Temporarily hide floor grid, world axes, selection highlight, and gizmo during capture (default false).")
                    }
                    putJsonObject("transparent_bg") {
                        put("type", "boolean")
                        put("description", "Render with transparent background (applies when format is 'png', default false).")
                    }
                    putJsonObject("overlay") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("none")
                            add("object_labels")
                            add("bounding_boxes")
                            add("face_indices")
                        }
                        put("description", "Optional 2D diagnostic annotation overlay drawn on the captured image.")
                    }
                    putJsonObject("target_object_id") {
                        put("type", "string")
                        put("description", "Optional target object ID when overlay='face_indices' (defaults to active selected object).")
                    }
                    putJsonObject("max_width") {
                        put("type", "integer")
                        put("description", "Legacy shorthand max width (used only if width/height are omitted).")
                    }
                    putJsonObject("hide_gizmo") {
                        put("type", "boolean")
                        put("description", "Hide transform gizmo during capture when clean_render is false (default true).")
                    }
                }
            }
        })

        // 11. capture_multiview_sheet
        add(buildJsonObject {
            put("name", "capture_multiview_sheet")
            put(
                "description",
                "Renders a multi-angle orthographic/isometric turnaround contact sheet (e.g. Front, Right, Top, Isometric in a 2x2 or 3x2 labeled grid) in a single MCP Image Content response, then restores the user's exact camera state."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("views") {
                        put("type", "array")
                        putJsonObject("items") {
                            put("type", "string")
                            putJsonArray("enum") {
                                add("front")
                                add("back")
                                add("left")
                                add("right")
                                add("top")
                                add("bottom")
                                add("isometric")
                            }
                        }
                        put("description", "Up to 6 camera angles to render (default ['front','right','top','isometric']).")
                    }
                    putJsonObject("target_object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional object IDs to frame tightly; omit or leave empty for full scene.")
                    }
                    putJsonObject("layout") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("grid_2x2")
                            add("grid_3x2")
                        }
                        put("description", "Grid layout ('grid_2x2' default, or 'grid_3x2').")
                    }
                    putJsonObject("tile_size") {
                        put("type", "integer")
                        put("description", "Square resolution per view tile in pixels (128..1024, default 512).")
                    }
                    putJsonObject("orthographic_for_ortho_views") {
                        put("type", "boolean")
                        put("description", "Use orthographic projection for front/back/left/right/top/bottom and perspective for isometric (default true).")
                    }
                    putJsonObject("clean_render") {
                        put("type", "boolean")
                        put("description", "Hide grid, axes, outlines, and gizmo during sheet capture (default true).")
                    }
                    putJsonObject("format") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("jpeg")
                            add("png")
                        }
                        put("description", "Output image format ('jpeg' default, or 'png').")
                    }
                }
            }
        })

        // 12. set_viewport_display
        add(buildJsonObject {
            put("name", "set_viewport_display")
            put(
                "description",
                "Controls viewport diagnostic display modes: shading_mode (wireframe, solid, material, normals, wireframe_overlay), visibility of grid/axes/gizmo/wireframe overlay, and Local/Solo View object isolation (isolate_object_ids)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("shading_mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("wireframe")
                            add("solid")
                            add("material")
                            add("normals")
                            add("wireframe_overlay")
                        }
                        put("description", "Viewport shading or diagnostic mode ('normals' visualizes face normals; 'wireframe_overlay' shows topology edges on shaded surfaces).")
                    }
                    putJsonObject("show_grid") {
                        put("type", "boolean")
                        put("description", "Toggle floor grid visibility.")
                    }
                    putJsonObject("show_axes") {
                        put("type", "boolean")
                        put("description", "Toggle X/Y/Z world axis lines.")
                    }
                    putJsonObject("show_gizmo") {
                        put("type", "boolean")
                        put("description", "Toggle Transform Gizmo visibility.")
                    }
                    putJsonObject("show_wireframe_overlay") {
                        put("type", "boolean")
                        put("description", "Overlay topology wireframe edges on top of solid/material surfaces.")
                    }
                    putJsonObject("isolate_object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Local/Solo View: hide all other objects except these IDs. Pass empty array [] to restore original visibility.")
                    }
                    putJsonObject("unisolate") {
                        put("type", "boolean")
                        put("description", "Set true to restore all objects hidden by Local/Solo View isolation.")
                    }
                }
            }
        })

        // 13. manage_camera_bookmarks
        add(buildJsonObject {
            put("name", "manage_camera_bookmarks")
            put(
                "description",
                "Saves, loads, lists, or deletes named camera bookmarks (position, look_at, projection, fov) stored in project memory and persisted inside .pblend files."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("save")
                            add("load")
                            add("list")
                            add("delete")
                        }
                        put("description", "Bookmark operation.")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "Bookmark name (e.g. 'hero_shot'; required for save, load, delete).")
                    }
                }
                putJsonArray("required") { add("action") }
            }
        })

        // 14. analyze_spatial_layout
        add(buildJsonObject {
            put("name", "analyze_spatial_layout")
            put(
                "description",
                "Performs deterministic 3D world bounding-box spatial inspection: detects floating objects above ground_y, objects penetrating below ground_y, overlapping object pairs, overall scene_bounds, and optional exact center distance & surface gap between a pair of objects."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional list of object IDs to inspect (omit or leave empty for all visible mesh objects).")
                    }
                    putJsonObject("ground_y") {
                        put("type", "number")
                        put("description", "Reference ground plane Y coordinate (default 0.0).")
                    }
                    putJsonObject("tolerance") {
                        put("type", "number")
                        put("description", "Floating/penetration/overlap tolerance in world units (default 0.01).")
                    }
                    putJsonObject("measure_pair") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional 2-element [objectIdA, objectIdB] array to measure exact center_distance and surface_gap.")
                    }
                }
            }
        })

        // 15. export_scene
        add(buildJsonObject {
            put("name", "export_scene")
            put(
                "description",
                "Exports the active 3D scene to local storage in binary glTF (.glb), Wavefront (.obj), or MeshForge project (.pblend) format and returns the saved file path."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("format") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("glb")
                            add("obj")
                            add("pblend")
                        }
                        put("description", "Export file format ('glb' or 'obj').")
                    }
                    putJsonObject("filename") {
                        put("type", "string")
                        put("description", "Desired output filename (automatically sanitized).")
                    }
                }
                putJsonArray("required") { add("format") }
            }
        })

        // 16. list_and_toggle_mods
        add(buildJsonObject {
            put("name", "list_and_toggle_mods")
            put(
                "description",
                "Lists all installed built-in and external MeshForge mods (with enabled/runtime status and exposed MCP tools), and optionally enables or disables a mod by 'mod_id' in real time without restarting the app."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("mod_id") {
                        put("type", "string")
                        put("description", "Optional mod ID to toggle (e.g. 'smoke-simulation', 'liquid-simulation', 'more-materials').")
                    }
                    putJsonObject("enabled") {
                        put("type", "boolean")
                        put("description", "Desired enabled state when 'mod_id' is provided.")
                    }
                }
            }
        })

        // 17. configure_timeline
        add(buildJsonObject {
            put("name", "configure_timeline")
            put(
                "description",
                "Configures the deterministic animation timeline (fps 24/30/60, start_frame, end_frame, current_frame seek, loop, playing, or transport action: play/pause/stop)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("fps") {
                        put("type", "integer")
                        put("description", "Timeline frame rate (24, 30, or 60 recommended; range 12..120).")
                    }
                    putJsonObject("start_frame") {
                        put("type", "integer")
                        put("description", "Timeline start frame (default 0).")
                    }
                    putJsonObject("end_frame") {
                        put("type", "integer")
                        put("description", "Timeline end frame (default 120).")
                    }
                    putJsonObject("current_frame") {
                        put("type", "integer")
                        put("description", "Jump deterministically to this frame index.")
                    }
                    putJsonObject("loop") {
                        put("type", "boolean")
                        put("description", "Loop playback at end_frame.")
                    }
                    putJsonObject("playing") {
                        put("type", "boolean")
                        put("description", "Set playback state directly.")
                    }
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("play")
                            add("pause")
                            add("stop")
                        }
                        put("description", "Transport action ('play', 'pause', or 'stop' to rewind to start_frame).")
                    }
                }
            }
        })

        // 18. set_keyframes
        add(buildJsonObject {
            put("name", "set_keyframes")
            put(
                "description",
                "Sets or updates one or more animation keyframes across object transforms (Quaternion SLERP rotation), visibility, PBR materials, lights, or camera properties with customizable easing curves."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("target_id") {
                        put("type", "string")
                        put("description", "Default target object ID (or '__camera__') when omitted on individual keyframe items.")
                    }
                    putJsonObject("keyframes") {
                        put("type", "array")
                        put("description", "List of keyframe entries.")
                        putJsonObject("items") {
                            put("type", "object")
                            putJsonObject("properties") {
                                putJsonObject("target_id") {
                                    put("type", "string")
                                    put("description", "Object ID or '__camera__' for camera tracks.")
                                }
                                putJsonObject("property") {
                                    put("type", "string")
                                    putJsonArray("enum") {
                                        add("position")
                                        add("rotation")
                                        add("scale")
                                        add("visibility")
                                        add("material.color")
                                        add("material.emissiveIntensity")
                                        add("material.opacity")
                                        add("light.intensity")
                                        add("light.color")
                                        add("camera.position")
                                        add("camera.look_at")
                                        add("camera.fov")
                                    }
                                    put("description", "Animatable property name.")
                                }
                                putJsonObject("frame") {
                                    put("type", "integer")
                                    put("description", "Frame number >= 0.")
                                }
                                putJsonObject("value") {
                                    put("description", "Value matching property type (vec3 {x,y,z} or [x,y,z], hex string '#RRGGBB', number, or boolean).")
                                }
                                putJsonObject("easing") {
                                    put("type", "string")
                                    putJsonArray("enum") {
                                        add("linear")
                                        add("ease_in")
                                        add("ease_out")
                                        add("ease_in_out")
                                        add("bounce")
                                        add("elastic")
                                        add("step")
                                        add("cubic_bezier")
                                    }
                                    put("description", "Interpolation easing curve.")
                                }
                                putJsonObject("bezier") {
                                    put("type", "array")
                                    putJsonObject("items") { put("type", "number") }
                                    put("description", "Optional 4-element [p1x, p1y, p2x, p2y] control points when easing='cubic_bezier'.")
                                }
                            }
                            putJsonArray("required") {
                                add("property")
                                add("frame")
                                add("value")
                            }
                        }
                    }
                }
                putJsonArray("required") { add("keyframes") }
            }
        })

        // 19. apply_motion_preset
        add(buildJsonObject {
            put("name", "apply_motion_preset")
            put(
                "description",
                "Bakes a procedural motion preset into editable keyframes: turntable, orbit_around, bob_float, shake_vibrate, follow_path_bezier, recoil_punch, or camera_dolly_zoom."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("turntable")
                            add("orbit_around")
                            add("bob_float")
                            add("shake_vibrate")
                            add("follow_path_bezier")
                            add("recoil_punch")
                            add("camera_dolly_zoom")
                        }
                        put("description", "Motion preset name.")
                    }
                    putJsonObject("target_id") {
                        put("type", "string")
                        put("description", "Target object ID (defaults to active object; not required for camera_dolly_zoom).")
                    }
                    putJsonObject("start_frame") {
                        put("type", "integer")
                        put("description", "Start frame (defaults to timeline start_frame).")
                    }
                    putJsonObject("end_frame") {
                        put("type", "integer")
                        put("description", "End frame (defaults to timeline end_frame).")
                    }
                    putJsonObject("params") {
                        put("type", "object")
                        put(
                            "description",
                            "Preset options: axis/cycles/reverse (turntable/bob_float), center/radius/face_center (orbit_around), amplitude/decay (shake_vibrate), control_points/align_to_path (follow_path_bezier), strength/direction (recoil_punch), start_fov/end_fov/target_object_id (camera_dolly_zoom)."
                        )
                    }
                }
                putJsonArray("required") { add("preset") }
            }
        })

        // 20. setup_rig_pivot
        add(buildJsonObject {
            put("name", "setup_rig_pivot")
            put(
                "description",
                "Configures lightweight rigging: either shifts an object's local origin/pivot ('set_pivot': bottom_center, center, top_center, or [x,y,z]) without moving vertices in world space, or spawns a hierarchical Joint/Bone node ('create_joint')."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("set_pivot")
                            add("create_joint")
                        }
                        put("description", "Rigging mode.")
                    }
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Mesh object ID for 'set_pivot'.")
                    }
                    putJsonObject("pivot") {
                        put("description", "Pivot preset ('bottom_center', 'center', 'top_center') or local [x,y,z] offset for 'set_pivot'.")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "Name for the new joint node ('create_joint').")
                    }
                    put("position", vec3Schema("World position for 'create_joint'"))
                    putJsonObject("parent_id") {
                        put("type", "string")
                        put("description", "Optional parent object/joint ID for 'create_joint'.")
                    }
                    putJsonObject("child_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional child object IDs to parent under the new joint ('create_joint').")
                    }
                    putJsonObject("show_helper") {
                        put("type", "boolean")
                        put("description", "Display octahedral joint wireframe helper in viewport (default true).")
                    }
                }
                putJsonArray("required") { add("mode") }
            }
        })

        // 21. create_vfx_emitter
        add(buildJsonObject {
            put("name", "create_vfx_emitter")
            put(
                "description",
                "Creates a deterministic seeded GPU particle emitter (max 1000 particles) supporting burst or continuous stream, procedural sprites, color/size/opacity curves, drag, gravity, and optional object attachment."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("name") { put("type", "string") }
                    putJsonObject("mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("burst")
                            add("stream")
                        }
                        put("description", "Emission mode: single 'burst' or continuous 'stream'.")
                    }
                    putJsonObject("trigger_frame") { put("type", "integer") }
                    putJsonObject("duration_frames") { put("type", "integer") }
                    putJsonObject("lifetime_frames") { put("type", "integer") }
                    putJsonObject("particle_count") {
                        put("type", "integer")
                        put("description", "Number of particles (1..1000, default 120).")
                    }
                    putJsonObject("shape") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("point")
                            add("sphere")
                            add("cone")
                            add("ring")
                            add("box")
                        }
                    }
                    putJsonObject("shape_radius") { put("type", "number") }
                    put("position", vec3Schema("Emitter world position (or local offset if attach_to_object_id is set)"))
                    put("velocity", vec3Schema("Base velocity vector"))
                    putJsonObject("speed") { put("type", "number") }
                    putJsonObject("spread") { put("type", "number") }
                    putJsonObject("gravity") { put("type", "number") }
                    putJsonObject("drag") { put("type", "number") }
                    putJsonObject("size_over_life") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "number") }
                    }
                    putJsonObject("color_over_life") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Array of hex colors interpolated over particle life.")
                    }
                    putJsonObject("opacity_over_life") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "number") }
                    }
                    putJsonObject("blending") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("additive")
                            add("normal")
                        }
                    }
                    putJsonObject("sprite") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("soft_glow")
                            add("spark")
                            add("smoke_puff")
                            add("shockwave_ring")
                            add("star")
                            add("debris_chunk")
                        }
                    }
                    putJsonObject("attach_to_object_id") { put("type", "string") }
                    putJsonObject("seed") { put("type", "integer") }
                }
            }
        })

        // 22. create_vfx_beam_or_trail
        add(buildJsonObject {
            put("name", "create_vfx_beam_or_trail")
            put(
                "description",
                "Creates a procedural GLSL mesh VFX layer: 'beam' (animated plasma/laser beam between points or objects), 'trail' (motion ribbon following an animated object), or 'slash_arc' (sweeping anime weapon slash arc)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("kind") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("beam")
                            add("trail")
                            add("slash_arc")
                        }
                    }
                    putJsonObject("name") { put("type", "string") }
                    putJsonObject("trigger_frame") { put("type", "integer") }
                    putJsonObject("duration_frames") { put("type", "integer") }
                    put("start", vec3Schema("Beam start point"))
                    put("end", vec3Schema("Beam end point"))
                    putJsonObject("start_object_id") { put("type", "string") }
                    putJsonObject("end_object_id") { put("type", "string") }
                    putJsonObject("target_object_id") {
                        put("type", "string")
                        put("description", "Animated object ID to follow for 'trail'.")
                    }
                    putJsonObject("attach_to_object_id") {
                        put("type", "string")
                        put("description", "Optional object ID to follow for 'slash_arc'.")
                    }
                    put("position", vec3Schema("Center position or local offset for 'slash_arc'"))
                    put("rotation_deg", vec3Schema("Euler orientation in degrees for 'slash_arc'"))
                    putJsonObject("radius") { put("type", "number") }
                    putJsonObject("arc_deg") { put("type", "number") }
                    putJsonObject("trail_frames") { put("type", "integer") }
                    putJsonObject("width") { put("type", "number") }
                    putJsonObject("color") { put("type", "string") }
                    putJsonObject("core_color") { put("type", "string") }
                }
                putJsonArray("required") { add("kind") }
            }
        })

        // 23. trigger_camera_and_screen_fx
        add(buildJsonObject {
            put("name", "trigger_camera_and_screen_fx")
            put(
                "description",
                "Adds deterministic camera_shake, stylized impact_frame (white_flash, bw_high_contrast, color_tint), and/or configures half-res GPU post_process (Bloom, Vignette, Chromatic Aberration)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("camera_shake") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("start_frame") { put("type", "integer") }
                            putJsonObject("duration_frames") { put("type", "integer") }
                            putJsonObject("intensity") { put("type", "number") }
                            putJsonObject("frequency") { put("type", "number") }
                        }
                    }
                    putJsonObject("impact_frame") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("frame") { put("type", "integer") }
                            putJsonObject("duration_frames") { put("type", "integer") }
                            putJsonObject("mode") {
                                put("type", "string")
                                putJsonArray("enum") {
                                    add("white_flash")
                                    add("bw_high_contrast")
                                    add("color_tint")
                                }
                            }
                            putJsonObject("color_hex") { put("type", "string") }
                        }
                    }
                    putJsonObject("post_process") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("bloom_enabled") { put("type", "boolean") }
                            putJsonObject("bloom_strength") { put("type", "number") }
                            putJsonObject("bloom_threshold") { put("type", "number") }
                            putJsonObject("vignette") { put("type", "number") }
                            putJsonObject("chromatic_aberration") { put("type", "number") }
                        }
                    }
                }
            }
        })

        // 24. spawn_vfx_preset
        add(buildJsonObject {
            put("name", "spawn_vfx_preset")
            put(
                "description",
                "Spawns a complete multi-layered mobile VFX preset at trigger_frame: explosion, energy_aura, sword_slash, laser_beam, shockwave_impact, fire_torch, or magic_portal."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("explosion")
                            add("energy_aura")
                            add("sword_slash")
                            add("laser_beam")
                            add("shockwave_impact")
                            add("fire_torch")
                            add("magic_portal")
                        }
                    }
                    put("position", vec3Schema("World spawn position"))
                    put("end", vec3Schema("Optional beam end position for laser_beam"))
                    putJsonObject("target_object_id") {
                        put("type", "string")
                        put("description", "Optional object ID to anchor/attach the VFX preset.")
                    }
                    putJsonObject("trigger_frame") { put("type", "integer") }
                    putJsonObject("scale") { put("type", "number") }
                    putJsonObject("color") { put("type", "string") }
                }
                putJsonArray("required") { add("preset") }
            }
        })

        // 25. capture_animation_storyboard
        add(buildJsonObject {
            put("name", "capture_animation_storyboard")
            put(
                "description",
                "Deterministically seeks across start_frame..end_frame and renders a labeled multi-frame Storyboard contact sheet ('FXX (0.Xs)' pill badges) in a single MCP Image Content response for rapid motion & VFX inspection."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("frame_count") {
                        put("type", "integer")
                        put("description", "Number of evenly spaced sample frames (2..12, default 6).")
                    }
                    putJsonObject("start_frame") { put("type", "integer") }
                    putJsonObject("end_frame") { put("type", "integer") }
                    putJsonObject("layout") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("auto")
                            add("grid_2x2")
                            add("grid_3x2")
                        }
                    }
                    putJsonObject("tile_size") {
                        put("type", "integer")
                        put("description", "Square tile resolution in pixels (160..768, default 440).")
                    }
                    putJsonObject("clean_render") { put("type", "boolean") }
                    putJsonObject("format") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("jpeg")
                            add("png")
                        }
                    }
                    putJsonObject("quality") { put("type", "number") }
                }
            }
        })

        // 26. export_animation
        add(buildJsonObject {
            put("name", "export_animation")
            put(
                "description",
                "Exports the animated 3D sequence to local storage as either binary glTF (.glb with baked AnimationClip tracks) or deterministic H.264 video (.mp4 at 720p or 1080p)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("format") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("glb")
                            add("mp4")
                        }
                        put("description", "Export format ('glb' or 'mp4').")
                    }
                    putJsonObject("filename") {
                        put("type", "string")
                        put("description", "Output filename (sanitized).")
                    }
                    putJsonObject("resolution") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("720p")
                            add("1080p")
                        }
                        put("description", "Video resolution when format='mp4' (default '720p').")
                    }
                    putJsonObject("fps") {
                        put("type", "integer")
                        put("description", "Optional FPS override for MP4 rendering (defaults to timeline FPS).")
                    }
                }
                putJsonArray("required") { add("format") }
            }
        })

        // 27. merge_and_boolean_objects
        add(buildJsonObject {
            put("name", "merge_and_boolean_objects")
            put(
                "description",
                "Joins multiple mesh objects into target_id (baking world transforms) or executes 100% offline CSG Boolean operations (union, subtract, intersect) with optional vertex welding."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("operation") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("join")
                            add("union")
                            add("subtract")
                            add("intersect")
                        }
                        put("description", "Join or CSG boolean operation.")
                    }
                    putJsonObject("target_id") {
                        put("type", "string")
                        put("description", "Target mesh object ID that receives the merged/boolean result.")
                    }
                    putJsonObject("operand_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "One or more operand mesh object IDs to join or boolean against target_id.")
                    }
                    putJsonObject("delete_operands") {
                        put("type", "boolean")
                        put("description", "Whether to remove operand objects after operation (default true).")
                    }
                    putJsonObject("merge_distance_threshold") {
                        put("type", "number")
                        put("description", "Optional vertex weld distance threshold after join/boolean (e.g. 0.001).")
                    }
                }
                putJsonArray("required") {
                    add("operation")
                    add("target_id")
                    add("operand_ids")
                }
            }
        })

        // 28. cut_and_slice_mesh
        add(buildJsonObject {
            put("name", "cut_and_slice_mesh")
            put(
                "description",
                "Cuts or slices an EditableMesh using 'bisect' (3D plane cut with optional fill_cap, clear_side, or split_into_two), 'loop_cut' (edge ring multi-cut + slide), or 'knife_split' (split a face between point_a and point_b)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Target mesh object ID (auto-enters Edit Mode for loop_cut/knife_split if needed).")
                    }
                    putJsonObject("mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("bisect")
                            add("loop_cut")
                            add("knife_split")
                        }
                        put("description", "Cutting mode.")
                    }
                    put("plane_origin", vec3Schema("World space plane origin point for 'bisect'"))
                    put("plane_normal", vec3Schema("World space plane normal vector for 'bisect' (e.g. [0,1,0])"))
                    putJsonObject("fill_cap") {
                        put("type", "boolean")
                        put("description", "Cap/triangulate cut cross-section when bisecting (default true).")
                    }
                    putJsonObject("split_into_two") {
                        put("type", "boolean")
                        put("description", "Split into 2 independent scene objects at the bisect plane (default false).")
                    }
                    putJsonObject("clear_side") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("none")
                            add("positive")
                            add("negative")
                        }
                        put("description", "Discard one side of bisect plane when split_into_two=false (default 'none').")
                    }
                    putJsonObject("edge_index") {
                        put("type", "integer")
                        put("description", "Optional Edit Mode edge index for 'loop_cut'.")
                    }
                    putJsonObject("axis") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("x")
                            add("y")
                            add("z")
                        }
                        put("description", "Auto edge-ring axis when edge_index is omitted for 'loop_cut' (default 'y').")
                    }
                    putJsonObject("cuts") {
                        put("type", "integer")
                        put("description", "Number of loop cuts from 1 to 10 (default 1).")
                    }
                    putJsonObject("slide") {
                        put("type", "number")
                        put("description", "Loop cut slide offset from -0.9 to 0.9 (default 0.0).")
                    }
                    putJsonObject("face_index") {
                        put("type", "integer")
                        put("description", "Target face index for 'knife_split' (defaults to currently selected face).")
                    }
                    put("point_a", vec3Schema("Start cut point on face for 'knife_split'"))
                    put("point_b", vec3Schema("End cut point on face for 'knife_split'"))
                    putJsonObject("exit_edit_mode") {
                        put("type", "boolean")
                        put("description", "Optional flag for loop_cut/knife_split to exit Edit Mode after cutting.")
                    }
                }
                putJsonArray("required") { add("mode") }
            }
        })

        // 29. separate_mesh
        add(buildJsonObject {
            put("name", "separate_mesh")
            put(
                "description",
                "Separates selected faces ('by_selection') or disconnected topology shells ('by_loose_parts') from an EditableMesh into new independent objects in the Outliner."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Source mesh object ID (defaults to active object).")
                    }
                    putJsonObject("mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("by_selection")
                            add("by_loose_parts")
                        }
                        put("description", "Separation mode.")
                    }
                    putJsonObject("face_indices") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "integer") }
                        put("description", "Optional list of face indices when mode='by_selection' (uses active Edit Mode face selection if omitted).")
                    }
                }
                putJsonArray("required") { add("mode") }
            }
        })

        // 30. export_asset
        add(buildJsonObject {
            put("name", "export_asset")
            put(
                "description",
                "Exports the active 3D scene, selected object_ids subset, clean render PNG, or animated MP4 into managed download storage and returns download_url, sha256, mime_type, size_bytes, mcp_resource_uri, and optional inline base64_data."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("format") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("glb")
                            add("gltf")
                            add("obj")
                            add("stl")
                            add("pblend")
                            add("png_render")
                            add("mp4_animation")
                        }
                        put("description", "Asset export format.")
                    }
                    putJsonObject("filename") {
                        put("type", "string")
                        put("description", "Optional desired filename (automatically sanitized).")
                    }
                    putJsonObject("object_ids") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "string") }
                        put("description", "Optional list of object IDs to export as a subset (applies to glb, gltf, obj, stl).")
                    }
                    putJsonObject("width") {
                        put("type", "integer")
                        put("description", "Optional render width for png_render (64..1920, default 1024) or mp4_animation (1920 for 1080p).")
                    }
                    putJsonObject("height") {
                        put("type", "integer")
                        put("description", "Optional render height for png_render (64..1920, default 1024) or mp4_animation.")
                    }
                    putJsonObject("fps") {
                        put("type", "integer")
                        put("description", "Optional FPS override for mp4_animation.")
                    }
                    putJsonObject("clean_render") {
                        put("type", "boolean")
                        put("description", "Hide viewport grid/axes/gizmo when exporting png_render (default true).")
                    }
                    putJsonObject("include_base64_if_under_kb") {
                        put("type", "integer")
                        put("description", "Optional inline base64 threshold in KB (0..2048, default 0). If > 0 and file size <= threshold*1024, returns inline 'base64_data'.")
                    }
                }
                putJsonArray("required") { add("format") }
            }
        })

        // 31. list_exported_files
        add(buildJsonObject {
            put("name", "list_exported_files")
            put(
                "description",
                "Lists all AI-exported files currently available in managed download storage with export_id, filename, format, size_bytes, sha256, created_at_iso, download_url, and mcp_resource_uri."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {}
            }
        })

        // 32. download_exported_file
        add(buildJsonObject {
            put("name", "download_exported_file")
            put(
                "description",
                "Downloads an exported file in deterministic Base64 chunks over MCP JSON-RPC (no HTTP GET required). Loop while eof=false using next_offset as offset_bytes, then verify SHA-256."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("export_id") {
                        put("type", "string")
                        put("description", "Target export_id returned by export_asset / list_exported_files.")
                    }
                    putJsonObject("offset_bytes") {
                        put("type", "integer")
                        put("description", "Byte offset to start reading from (default 0).")
                    }
                    putJsonObject("chunk_bytes") {
                        put("type", "integer")
                        put("description", "Chunk size in bytes (1..1048576, default 262144).")
                    }
                }
                putJsonArray("required") { add("export_id") }
            }
        })

        // 33. delete_exported_file
        add(buildJsonObject {
            put("name", "delete_exported_file")
            put(
                "description",
                "Deletes a specific exported file by export_id or clears all managed export files (delete_all=true)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("export_id") {
                        put("type", "string")
                        put("description", "Specific export_id to delete.")
                    }
                    putJsonObject("delete_all") {
                        put("type", "boolean")
                        put("description", "Set true to delete all managed exported files.")
                    }
                }
            }
        })

        // 34. create_or_update_particle_emitter
        add(buildJsonObject {
            put("name", "create_or_update_particle_emitter")
            put(
                "description",
                "Creates, updates, triggers a burst on, or deletes a first-class GPU ParticleEmitter scene object (selectable in Outliner/Viewport, transformable with Gizmo, attachable via parent_id, saved in .pblend). Supports 7 built-in presets (fire, smoke, sparks, magic_aura, explosion_burst, snow_rain, confetti) plus custom procedural sprites and physics."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("create")
                            add("update")
                            add("trigger_burst")
                            add("delete")
                        }
                        put("description", "Particle emitter operation to perform.")
                    }
                    putJsonObject("emitter_id") {
                        put("type", "string")
                        put("description", "Target ParticleEmitter object ID (required for update, trigger_burst, and delete).")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "Optional display name in the Scene Outliner.")
                    }
                    putJsonObject("preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("fire")
                            add("smoke")
                            add("sparks")
                            add("magic_aura")
                            add("explosion_burst")
                            add("snow_rain")
                            add("confetti")
                            add("custom")
                        }
                        put("description", "Built-in particle preset to apply (default 'fire' on create if config is omitted).")
                    }
                    put("position", vec3Schema("Optional world position [x, y, z]"))
                    putJsonObject("parent_id") {
                        put("type", "string")
                        put("description", "Optional parent scene object ID (enables moving with parent or emitting from mesh_surface).")
                    }
                    putJsonObject("burst_count") {
                        put("type", "integer")
                        put("description", "Optional particle count override when action='trigger_burst' (1..2000).")
                    }
                    putJsonObject("config") {
                        put("type", "object")
                        put("description", "Detailed emitter configuration overrides.")
                        putJsonObject("properties") {
                            putJsonObject("sprite") {
                                put("type", "string")
                                putJsonArray("enum") {
                                    add("soft_glow")
                                    add("spark")
                                    add("smoke_puff")
                                    add("ring")
                                    add("star")
                                    add("square")
                                    add("raindrop")
                                }
                            }
                            putJsonObject("maxParticles") { put("type", "integer"); put("description", "Pool capacity 1..2000 (default 300).") }
                            putJsonObject("mode") {
                                put("type", "string")
                                putJsonArray("enum") { add("continuous"); add("burst") }
                            }
                            putJsonObject("rate") { put("type", "number"); put("description", "Particles emitted per second (continuous mode).") }
                            putJsonObject("burstCount") { put("type", "integer") }
                            putJsonObject("loop") { put("type", "boolean") }
                            putJsonObject("playing") { put("type", "boolean") }
                            putJsonObject("shape") {
                                put("type", "string")
                                putJsonArray("enum") {
                                    add("point"); add("sphere"); add("box"); add("cone"); add("ring"); add("mesh_surface")
                                }
                            }
                            putJsonObject("shapeRadius") { put("type", "number") }
                            put("shapeSize", vec3Schema("Box emitter dimensions [x, y, z]"))
                            putJsonObject("lifetime") {
                                put("type", "array")
                                putJsonObject("items") { put("type", "number") }
                                put("description", "[minSeconds, maxSeconds]")
                            }
                            putJsonObject("speed") {
                                put("type", "array")
                                putJsonObject("items") { put("type", "number") }
                                put("description", "[minSpeed, maxSpeed]")
                            }
                            put("direction", vec3Schema("Initial emission direction vector"))
                            putJsonObject("spreadAngle") { put("type", "number"); put("description", "Cone spread angle in degrees (0..180).") }
                            put("gravity", vec3Schema("Gravity acceleration vector [x, y, z]"))
                            putJsonObject("drag") { put("type", "number") }
                            putJsonObject("turbulence") {
                                put("type", "object")
                                putJsonObject("properties") {
                                    putJsonObject("strength") { put("type", "number") }
                                    putJsonObject("frequency") { put("type", "number") }
                                }
                            }
                            putJsonObject("worldSpace") { put("type", "boolean") }
                            putJsonObject("floorCollision") {
                                put("type", "object")
                                putJsonObject("properties") {
                                    putJsonObject("enabled") { put("type", "boolean") }
                                    putJsonObject("floorY") { put("type", "number") }
                                    putJsonObject("bounciness") { put("type", "number") }
                                }
                            }
                            putJsonObject("sizeOverLife") {
                                put("type", "array")
                                putJsonObject("items") { put("type", "number") }
                                put("description", "[startSize, midSize, endSize]")
                            }
                            putJsonObject("colorOverLife") {
                                put("type", "array")
                                putJsonObject("items") { put("type", "string") }
                                put("description", "Hex color gradient array, e.g. [\"#ffffff\", \"#ffaa00\", \"#ff2200\"]")
                            }
                            putJsonObject("opacityOverLife") {
                                put("type", "array")
                                putJsonObject("items") { put("type", "number") }
                                put("description", "[startOpacity, midOpacity, endOpacity]")
                            }
                            putJsonObject("rotationSpeed") { put("type", "number") }
                            putJsonObject("blending") {
                                put("type", "string")
                                putJsonArray("enum") { add("additive"); add("normal") }
                            }
                        }
                    }
                }
                putJsonArray("required") { add("action") }
            }
        })

        // 35. run_script
        add(buildJsonObject {
            put("name", "run_script")
            put(
                "description",
                "Executes a JavaScript script directly inside MeshForge's isolated in-app Scripting Runtime with full access to `studio` SDK (`studio.THREE`, `studio.scene`, `studio.mesh`, `studio.material`, `studio.particle`, `studio.onUpdate`, `studio.command`, `studio.log`). Automatically tracks created objects/emitters/update loops by `script_id` and cleans up prior runs when `replace_previous=true`."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("code") {
                        put("type", "string")
                        put("description", "JavaScript source code using the `studio` SDK.")
                    }
                    putJsonObject("script_id") {
                        put("type", "string")
                        put("description", "Unique script identifier for auto-tracking & cleanup (default 'mcp_temp_script').")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "Optional human-readable script name.")
                    }
                    putJsonObject("replace_previous") {
                        put("type", "boolean")
                        put("description", "If true (default), disposes objects, particle emitters, and onUpdate loops from previous runs of this script_id before running.")
                    }
                    putJsonObject("save_to_project") {
                        put("type", "boolean")
                        put("description", "If true, stores this script inside the active .pblend project metadata (default false).")
                    }
                    putJsonObject("auto_run_on_load") {
                        put("type", "boolean")
                        put("description", "When save_to_project=true, automatically re-executes this script when the .pblend project is reopened (default false).")
                    }
                }
                putJsonArray("required") { add("code") }
            }
        })

        // 36. manage_scripts
        add(buildJsonObject {
            put("name", "manage_scripts")
            put(
                "description",
                "Manages saved local scripts, built-in templates, and live running scripts: list, get, save, delete, stop, stop_all, run_saved, or list_templates."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("list")
                            add("get")
                            add("save")
                            add("delete")
                            add("stop")
                            add("stop_all")
                            add("run_saved")
                            add("list_templates")
                        }
                        put("description", "Script management action.")
                    }
                    putJsonObject("script_id") {
                        put("type", "string")
                        put("description", "Target script ID (required for get, save, delete, stop, run_saved).")
                    }
                    putJsonObject("name") {
                        put("type", "string")
                        put("description", "Display name when saving a script.")
                    }
                    putJsonObject("code") {
                        put("type", "string")
                        put("description", "JavaScript source code (required for action='save').")
                    }
                    putJsonObject("auto_run_on_load") {
                        put("type", "boolean")
                        put("description", "Auto-run flag when saving a script.")
                    }
                    putJsonObject("remove_objects") {
                        put("type", "boolean")
                        put("description", "For stop/stop_all: also delete and dispose objects/emitters created by the stopped script(s) (default true).")
                    }
                }
                putJsonArray("required") { add("action") }
            }
        })

        // 37. get_scripting_api_docs
        add(buildJsonObject {
            put("name", "get_scripting_api_docs")
            put(
                "description",
                "Returns the complete Markdown reference for MeshForge's `studio` JavaScript Scripting SDK (including `studio.physics` & `studio.fluid`), `ParticleEmitter` parameters, 7 particle presets, 7 procedural sprites, and 8 ready-to-run script templates."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("include_templates") {
                        put("type", "boolean")
                        put("description", "Include full source code of the 8 built-in templates (default true).")
                    }
                }
            }
        })

        // 38. configure_physics_world
        add(buildJsonObject {
            put("name", "configure_physics_world")
            put(
                "description",
                "Controls and configures the unified offline 3D Physics & Fluid simulation world (cannon-es + Verlet Cloth + 3D PBF Liquid): play, pause, toggle, reset (restores clean initial snapshot with zero velocity), step deterministic 1/60s frames, set gravity/presets (earth, moon, zero_g), auto ground plane, solver iterations, allowSleep, and debug collider wireframes."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("configure")
                            add("play")
                            add("pause")
                            add("toggle")
                            add("reset")
                            add("step")
                        }
                        put("description", "Simulation playback/control action (default 'configure').")
                    }
                    put("gravity", vec3Schema("Custom gravity vector [x, y, z] in m/s^2 (default [0, -9.81, 0])"))
                    putJsonObject("gravity_preset") {
                        put("type", "string")
                        putJsonArray("enum") { add("earth"); add("moon"); add("zero_g") }
                        put("description", "Quick gravity preset.")
                    }
                    putJsonObject("ground_plane") {
                        put("type", "boolean")
                        put("description", "Enable/disable automatic infinite ground plane at ground_y (default true).")
                    }
                    putJsonObject("ground_y") { put("type", "number"); put("description", "Ground plane Y height (default 0.0).") }
                    putJsonObject("solver_iterations") { put("type", "integer"); put("description", "Constraint solver iterations 5..30 (default 12).") }
                    putJsonObject("allow_sleep") { put("type", "boolean"); put("description", "Allow resting rigid bodies to sleep for stability & 60 FPS performance (default true).") }
                    putJsonObject("show_debug_colliders") { put("type", "boolean"); put("description", "Toggle green/cyan collider wireframe overlays in the 3D Viewport.") }
                    putJsonObject("steps") { put("type", "integer"); put("description", "Number of deterministic 1/60s frames to advance when action='step' (1..120, default 1).") }
                }
            }
        })

        // 39. set_rigid_body
        add(buildJsonObject {
            put("name", "set_rigid_body")
            put(
                "description",
                "Attaches, updates, or disables a Rigid Body on a 3D scene object with automatic Center-of-Mass sync, material ContactMaterial presets (wood, metal, rubber_ball, ice, stone_concrete), anti-bug dynamic-trimesh protection, buoyancy coupling with 3D liquid, collision layers, trigger sensor mode, and axis locks."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") { put("type", "string"); put("description", "Target 3D object ID.") }
                    putJsonObject("enabled") { put("type", "boolean"); put("description", "Set false to remove the rigid body (default true).") }
                    putJsonObject("body_type") {
                        put("type", "string")
                        putJsonArray("enum") { add("dynamic"); add("static"); add("kinematic") }
                        put("description", "Rigid body motion type (default 'dynamic').")
                    }
                    putJsonObject("collider_shape") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("auto"); add("box"); add("sphere"); add("cylinder")
                            add("capsule"); add("compound_box"); add("convex_hull"); add("trimesh")
                        }
                        put("description", "Collider shape ('trimesh' is static-only; dynamic trimesh safely auto-falls back to convex_hull with a warning).")
                    }
                    putJsonObject("material_preset") {
                        put("type", "string")
                        putJsonArray("enum") { add("wood"); add("metal"); add("rubber_ball"); add("ice"); add("stone_concrete") }
                        put("description", "Physics material preset configuring realistic ContactMaterial friction & restitution.")
                    }
                    putJsonObject("mass") { put("type", "number"); put("description", "Mass in kg for dynamic bodies (default 1.0).") }
                    putJsonObject("friction") { put("type", "number"); put("description", "Surface friction 0..2.") }
                    putJsonObject("restitution") { put("type", "number"); put("description", "Bounciness 0..1.") }
                    putJsonObject("linear_damping") { put("type", "number") }
                    putJsonObject("angular_damping") { put("type", "number") }
                    putJsonObject("gravity_scale") { put("type", "number") }
                    putJsonObject("buoyancy") { put("type", "number"); put("description", "Liquid buoyancy multiplier (0=sink, 1=neutral, 1.5..2.5=float wood/cork).") }
                    putJsonObject("collision_layer") { put("type", "integer"); put("description", "Collision layer 1..8.") }
                    putJsonObject("collision_mask") { put("type", "integer"); put("description", "Bitmask of layers this body collides with (1..255).") }
                    putJsonObject("is_trigger") { put("type", "boolean"); put("description", "Sensor mode: detects overlaps without physical push.") }
                    putJsonObject("linear_lock") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "boolean") }
                        put("description", "[lockX, lockY, lockZ] linear translation locks.")
                    }
                    putJsonObject("angular_lock") {
                        put("type", "array")
                        putJsonObject("items") { put("type", "boolean") }
                        put("description", "[lockX, lockY, lockZ] angular rotation locks.")
                    }
                }
                putJsonArray("required") { add("object_id") }
            }
        })

        // 40. add_physics_constraint
        add(buildJsonObject {
            put("name", "add_physics_constraint")
            put(
                "description",
                "Adds or removes a Physics Constraint / Joint between two Rigid Bodies: hinge (with optional motor), point_to_point, spring (stiffness/damping/rest_length), or breakable lock (break_force). Defaults collide_connected=false to prevent self-collision explosions."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") { add("add"); add("remove") }
                        put("description", "Add or remove a constraint (default 'add').")
                    }
                    putJsonObject("constraint_id") { put("type", "string"); put("description", "Constraint ID (required when action='remove').") }
                    putJsonObject("type") {
                        put("type", "string")
                        putJsonArray("enum") { add("hinge"); add("point_to_point"); add("spring"); add("lock") }
                        put("description", "Joint constraint type.")
                    }
                    putJsonObject("body_a_id") { put("type", "string"); put("description", "First rigid body object ID.") }
                    putJsonObject("body_b_id") { put("type", "string"); put("description", "Second rigid body object ID.") }
                    put("pivot_a", vec3Schema("Local pivot on body A"))
                    put("pivot_b", vec3Schema("Local pivot on body B"))
                    put("axis_a", vec3Schema("Hinge axis on body A"))
                    put("axis_b", vec3Schema("Hinge axis on body B"))
                    putJsonObject("stiffness") { put("type", "number") }
                    putJsonObject("damping") { put("type", "number") }
                    putJsonObject("rest_length") { put("type", "number") }
                    putJsonObject("break_force") { put("type", "number"); put("description", "Force threshold to snap a 'lock' constraint (0 = unbreakable).") }
                    putJsonObject("motor_speed") { put("type", "number") }
                    putJsonObject("motor_max_force") { put("type", "number") }
                    putJsonObject("collide_connected") { put("type", "boolean"); put("description", "Default false for stability.") }
                }
            }
        })

        // 41. apply_physics_force
        add(buildJsonObject {
            put("name", "apply_physics_force")
            put(
                "description",
                "Applies instant physics forces (apply_impulse, apply_torque, apply_force, or unified explosion_blast that affects Rigid Bodies, Cloth, AND splashes 3D Fluid!) or spawns persistent Force Field objects (wind, vortex, attractor)."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("mode") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("apply_impulse")
                            add("apply_torque")
                            add("apply_force")
                            add("explosion_blast")
                            add("create_force_field")
                        }
                        put("description", "Force action mode.")
                    }
                    putJsonObject("object_id") { put("type", "string"); put("description", "Target rigid body ID (for impulse/torque/force).") }
                    put("vector", vec3Schema("Impulse, torque, or force vector [x, y, z]"))
                    put("point", vec3Schema("Optional local point of application for impulse"))
                    put("position", vec3Schema("World center of explosion_blast or persistent Force Field"))
                    putJsonObject("radius") { put("type", "number"); put("description", "Effect radius for explosion_blast or Force Field.") }
                    putJsonObject("strength") { put("type", "number"); put("description", "Force magnitude for explosion_blast or Force Field.") }
                    putJsonObject("upward_lift") { put("type", "number"); put("description", "Upward lift bias for explosion_blast (0..3, default 0.45).") }
                    putJsonObject("field_type") {
                        put("type", "string")
                        putJsonArray("enum") { add("wind"); add("vortex"); add("attractor") }
                        put("description", "Persistent force field type when mode='create_force_field'.")
                    }
                    put("direction", vec3Schema("Flow/axis direction for wind or vortex field"))
                    putJsonObject("name") { put("type", "string"); put("description", "Optional Outliner name for created Force Field.") }
                }
                putJsonArray("required") { add("mode") }
            }
        })

        // 42. setup_cloth_simulation
        add(buildJsonObject {
            put("name", "setup_cloth_simulation")
            put(
                "description",
                "Configures lightweight real-time Verlet Cloth simulation on a mesh (auto-subdivides 12x12..24x24 plane grids) with pinned edges/corners, wind & explosion response, floor & rigid body collision."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") { put("type", "string"); put("description", "Target mesh object ID (typically a Plane).") }
                    putJsonObject("enabled") { put("type", "boolean"); put("description", "Enable or disable cloth simulation (default true).") }
                    putJsonObject("pin_mode") {
                        put("type", "string")
                        putJsonArray("enum") { add("top_edge"); add("top_corners"); add("left_edge"); add("none"); add("custom") }
                        put("description", "Vertex pinning strategy.")
                    }
                    putJsonObject("segments_x") { put("type", "integer"); put("description", "Horizontal grid subdivisions 12..24 (default 16).") }
                    putJsonObject("segments_y") { put("type", "integer"); put("description", "Vertical grid subdivisions 12..24 (default 16).") }
                    putJsonObject("stiffness") { put("type", "number"); put("description", "Structural constraint stiffness 0.1..1.0 (default 0.85).") }
                    putJsonObject("damping") { put("type", "number"); put("description", "Velocity damping 0.002..0.25 (default 0.03).") }
                    putJsonObject("wind_influence") { put("type", "number"); put("description", "Multiplier for Wind/Vortex Force Fields (default 1.0).") }
                    putJsonObject("gravity_scale") { put("type", "number") }
                    putJsonObject("floor_collision") { put("type", "boolean") }
                    putJsonObject("floor_y") { put("type", "number") }
                }
                putJsonArray("required") { add("object_id") }
            }
        })

        // 43. setup_liquid_simulation
        add(buildJsonObject {
            put("name", "setup_liquid_simulation")
            put(
                "description",
                "Controls the REAL 3D Position-Based Fluids (PBF) Liquid Simulation Engine + offline Marching Cubes Isosurface Mesher (NOT fake plane waves!). Create fluid domains, inflow faucets, outflow drains, convert any 3D mesh into a liquid volume, mark hollow cups/bowls as exact triangle-mesh Fluid Effectors, switch 6 liquid presets (water, honey_syrup, molten_lava, slime_gel, milk_paint, blood_oil) & 3 render modes (smooth_surface, metaball_droplets, debug_particles), run 1-click quick_setup, or freeze_to_mesh for GLB/OBJ/STL export."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("action") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("create_domain")
                            add("add_inflow")
                            add("add_outflow")
                            add("make_liquid")
                            add("update_liquid")
                            add("add_geometry_volume")
                            add("set_effector")
                            add("set_preset")
                            add("set_render_mode")
                            add("update_domain")
                            add("freeze_to_mesh")
                            add("quick_setup")
                            add("clear_particles")
                        }
                        put("description", "3D PBF Liquid simulation action. Use 'make_liquid'/'update_liquid' on any object_id to give it a real 3D liquid property with custom viscosity, buoyancy_force, surface_tension, and color.")
                    }
                    putJsonObject("object_id") { put("type", "string"); put("description", "Target scene object ID (required for make_liquid, update_liquid, add_geometry_volume, and set_effector; optional for add_inflow/add_outflow/update_domain).") }
                    putJsonObject("domain_id") { put("type", "string"); put("description", "Target Fluid Domain ID (defaults to first domain in scene).") }
                    putJsonObject("name") { put("type", "string"); put("description", "Optional Outliner display name.") }
                    put("position", vec3Schema("World position [x, y, z] for created domain/inflow/outflow"))
                    put("scale", vec3Schema("Box dimensions [x, y, z] for domain/inflow/outflow"))
                    putJsonObject("preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("water"); add("honey_syrup"); add("molten_lava")
                            add("slime_gel"); add("milk_paint"); add("blood_oil")
                        }
                        put("description", "Physical & optical liquid material preset.")
                    }
                    putJsonObject("render_mode") {
                        put("type", "string")
                        putJsonArray("enum") { add("smooth_surface"); add("metaball_droplets"); add("debug_particles") }
                        put("description", "Liquid surface rendering mode (default 'smooth_surface' Marching Cubes isosurface).")
                    }
                    putJsonObject("max_particles") { put("type", "integer"); put("description", "Max PBF particles in domain (50..2000, default 600).") }
                    putJsonObject("viscosity") { put("type", "number"); put("description", "XSPH fluid viscosity 0..1.") }
                    putJsonObject("surface_tension") { put("type", "number"); put("description", "Cohesion/surface tension 0..1.") }
                    putJsonObject("buoyancy_force") { put("type", "number"); put("description", "Two-way buoyancy coupling strength on dynamic rigid bodies.") }
                    putJsonObject("particle_radius") { put("type", "number") }
                    putJsonObject("color") { put("type", "string"); put("description", "Hex color override (e.g. '#1CA3EC').") }
                    putJsonObject("flow_rate") { put("type", "number"); put("description", "Particles emitted per second for add_inflow.") }
                    put("flow_velocity", vec3Schema("Initial pour velocity [x, y, z] for add_inflow"))
                    putJsonObject("start_frame") { put("type", "integer") }
                    putJsonObject("end_frame") { put("type", "integer") }
                    putJsonObject("enabled") { put("type", "boolean") }
                    putJsonObject("hollow_exact") { put("type", "boolean"); put("description", "Use exact triangle-mesh spatial-grid collision for hollow cups/bowls/funnels (default true).") }
                    putJsonObject("surface_thickness") { put("type", "number"); put("description", "Collision wall margin for Fluid Effector (default 0.08).") }
                    putJsonObject("friction") { put("type", "number") }
                    putJsonObject("bounciness") { put("type", "number") }
                    putJsonObject("hide_source_mesh") { put("type", "boolean"); put("description", "Hide original mesh after add_geometry_volume (default true).") }
                    putJsonObject("spacing") { put("type", "number"); put("description", "Particle grid spacing when filling a volume mesh.") }
                }
                putJsonArray("required") { add("action") }
            }
        })

        // 44. bake_physics_and_fluid
        add(buildJsonObject {
            put("name", "bake_physics_and_fluid")
            put(
                "description",
                "Deterministically steps the unified Physics & 3D Fluid engines across start_frame..end_frame, baking Rigid Body position/rotation keyframes into the Animation Timeline and caching per-frame 3D Fluid particle states for scrubbable playback, capture_animation_storyboard, and MP4/GLB export."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("start_frame") { put("type", "integer"); put("description", "Start frame (default 0).") }
                    putJsonObject("end_frame") { put("type", "integer"); put("description", "End frame (default 90, max 300).") }
                    putJsonObject("fps") { put("type", "integer"); put("description", "Timeline FPS (default 30).") }
                    putJsonObject("sample_step") { put("type", "integer"); put("description", "Keyframe stride (1..10, default 2).") }
                    putJsonObject("bake_rigid_bodies") { put("type", "boolean"); put("description", "Write Rigid Body keyframes to Animation Timeline (default true).") }
                    putJsonObject("bake_fluid") { put("type", "boolean"); put("description", "Cache per-frame 3D Fluid particle states for deterministic playback/rendering (default true).") }
                    putJsonObject("reset_before_bake") { put("type", "boolean"); put("description", "Reset physics & fluid to initial snapshot before baking (default false).") }
                }
            }
        })

        // 45. physics_query
        add(buildJsonObject {
            put("name", "physics_query")
            put(
                "description",
                "Inspects and validates the live physics & fluid simulation: 'diagnose' (runs full anti-bug audit: overlapping rigid bodies, invalid dynamic trimesh, extreme scales, inflow outside domain, NaN/velocity warnings), 'raycast' (3D physics ray intersection), 'body_telemetry' (position, linear/angular velocity, sleep state, NaN safety check), or 'world_status'."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("query_type") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("diagnose")
                            add("raycast")
                            add("body_telemetry")
                            add("world_status")
                        }
                        put("description", "Query mode (default 'diagnose').")
                    }
                    putJsonObject("object_id") { put("type", "string"); put("description", "Target Rigid Body ID when query_type='body_telemetry'.") }
                    put("origin", vec3Schema("Ray start point [x, y, z] for query_type='raycast'"))
                    put("direction", vec3Schema("Ray direction vector [x, y, z] for query_type='raycast'"))
                    putJsonObject("max_distance") { put("type", "number"); put("description", "Max raycast distance (default 100).") }
                }
                putJsonArray("required") { add("query_type") }
            }
        })

        // 46. list_material_presets
        add(buildJsonObject {
            put("name", "list_material_presets")
            put(
                "description",
                "Lists all 34 built-in offline procedural PBR, physical refractive glass, metal, wood, stone, fabric, and animated GLSL shader material presets available for set_material."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("category") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("all")
                            add("glass")
                            add("metal")
                            add("wood")
                            add("stone")
                            add("fabric")
                            add("scifi")
                        }
                        put("description", "Optional category filter (default 'all').")
                    }
                    putJsonObject("search") {
                        put("type", "string")
                        put("description", "Optional keyword filter across preset name, ID, and description.")
                    }
                }
            }
        })

        // 47. configure_environment
        add(buildJsonObject {
            put("name", "configure_environment")
            put(
                "description",
                "Configures the 100% offline PMREM studio environment reflection map (essential for realistic refractive glass, chrome, gold, and car paint) and optional studio light settings."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("preset") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("studio_softbox")
                            add("bright_day")
                            add("dark_rim")
                            add("neon_cyber")
                        }
                        put("description", "Offline procedural PMREM reflection environment preset.")
                    }
                    putJsonObject("env_intensity") {
                        put("type", "number")
                        put("description", "Environment reflection intensity (0.0 to 3.0, default 1.0).")
                    }
                    putJsonObject("studio_light_enabled") {
                        put("type", "boolean")
                        put("description", "Optional toggle for the 3-point studio directional lights.")
                    }
                    putJsonObject("studio_light_intensity") {
                        put("type", "number")
                        put("description", "Optional intensity multiplier (0.0 to 2.5) for studio lights.")
                    }
                }
            }
        })

        // 48. apply_modifier
        add(buildJsonObject {
            put("name", "apply_modifier")
            put(
                "description",
                "Applies a destructive geometry modifier to a mesh object: 'solidify' (extrudes physical wall thickness with reversed inner shell and stitched rim quads — ideal for turning thin planes/cups into realistic refractive glass vessels) or 'subdivide'."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("object_id") {
                        put("type", "string")
                        put("description", "Target mesh object ID (defaults to active object).")
                    }
                    putJsonObject("modifier") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("solidify")
                            add("subdivide")
                        }
                        put("description", "Modifier type ('solidify' or 'subdivide').")
                    }
                    putJsonObject("thickness") {
                        put("type", "number")
                        put("description", "Wall thickness for solidify modifier (0.002 to 5.0, default 0.08).")
                    }
                    putJsonObject("offset") {
                        put("type", "number")
                        put("description", "Shell offset (-1.0 inward, 0.0 centered, +1.0 outward; default -1.0).")
                    }
                    putJsonObject("fill_rim") {
                        put("type", "boolean")
                        put("description", "Bridge open boundary edges with rim quads (default true).")
                    }
                }
                putJsonArray("required") { add("modifier") }
            }
        })

        // 49. import_model
        add(buildJsonObject {
            put("name", "import_model")
            put(
                "description",
                "Imports a 3D model (.glb, .gltf, .obj, .stl, .fbx, .ply, .dae, or .zip bundle with textures/MTL) natively in Kotlin from a confined local_path, public HTTP(S) url, or base64 string. Auto-sanitizes NaN/OOB geometry, repairs negative-scale mirrors, converts up-axis, normalizes scale/floor placement, and returns imported_object_ids, total_vertices, total_faces, bounding_box, and import_report."
            )
            putJsonObject("inputSchema") {
                put("type", "object")
                putJsonObject("properties") {
                    putJsonObject("source_type") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("local_path")
                            add("url")
                            add("base64")
                        }
                        put("description", "Source transport type: 'local_path' (confined to app storage), 'url' (public HTTP/HTTPS), or 'base64'.")
                    }
                    putJsonObject("source") {
                        put("type", "string")
                        put("description", "Relative/app-storage file path, public HTTP(S) URL, or base64-encoded binary/ZIP payload.")
                    }
                    putJsonObject("filename") {
                        put("type", "string")
                        put("description", "Optional filename hint (e.g. 'character.glb', 'bundle.zip', 'part.stl'). Magic-byte sniffing also runs automatically.")
                    }
                    putJsonObject("auto_scale") {
                        put("type", "boolean")
                        put("description", "Normalize extreme dimensions (>100 or <0.01) to ~2m (default true).")
                    }
                    putJsonObject("ground_to_floor") {
                        put("type", "boolean")
                        put("description", "Center X/Z and place bottom bounding box on Y=0 (default true).")
                    }
                    putJsonObject("up_axis") {
                        put("type", "string")
                        putJsonArray("enum") {
                            add("auto")
                            add("y_up")
                            add("z_up")
                        }
                        put("description", "Up-axis handling: 'auto' (detects FBX/DAE Z-Up), 'y_up', or 'z_up' (convert Z-Up to Y-Up).")
                    }
                    put("position", vec3Schema("Optional world position offset [x, y, z] applied after grounding"))
                    putJsonObject("name_prefix") {
                        put("type", "string")
                        put("description", "Optional prefix prepended to imported object names in the Outliner.")
                    }
                    putJsonObject("merge_into_single") {
                        put("type", "boolean")
                        put("description", "Merge all imported sub-meshes into a single mesh object (default false).")
                    }
                }
                putJsonArray("required") {
                    add("source_type")
                    add("source")
                }
            }
        })

        // Dynamic tools registered by currently enabled mods
        val coreNames = setOf(
            "get_scene_hierarchy", "add_primitive", "transform_object", "manage_object",
            "edit_mesh", "set_material", "batch_build_commands", "set_camera",
            "get_camera_state", "capture_viewport_screenshot", "capture_multiview_sheet",
            "set_viewport_display", "manage_camera_bookmarks", "analyze_spatial_layout",
            "export_scene", "list_and_toggle_mods",
            "configure_timeline", "set_keyframes", "apply_motion_preset", "setup_rig_pivot",
            "create_vfx_emitter", "create_vfx_beam_or_trail", "trigger_camera_and_screen_fx",
            "spawn_vfx_preset", "capture_animation_storyboard", "export_animation",
            "merge_and_boolean_objects", "cut_and_slice_mesh", "separate_mesh",
            "export_asset", "list_exported_files", "download_exported_file", "delete_exported_file",
            "create_or_update_particle_emitter", "run_script", "manage_scripts", "get_scripting_api_docs",
            "configure_physics_world", "set_rigid_body", "add_physics_constraint", "apply_physics_force",
            "setup_cloth_simulation", "setup_liquid_simulation", "bake_physics_and_fluid", "physics_query",
            "list_material_presets", "configure_environment", "apply_modifier", "import_model"
        )
        val emitted = mutableSetOf<String>()
        for (modTool in dynamicModTools) {
            if (modTool.name in coreNames || !emitted.add(modTool.name)) continue
            add(buildJsonObject {
                put("name", modTool.name)
                put("description", "[Mod: ${modTool.modId}] ${modTool.description}")
                put("inputSchema", modTool.inputSchema)
            })
        }
    }

    fun buildResourcesList(exportedFiles: List<ExportEntry> = emptyList()): JsonArray = buildJsonArray {
        add(buildJsonObject {
            put("uri", SCENE_RESOURCE_URI)
            put("name", "Current 3D Scene JSON")
            put(
                "description",
                "Real-time JSON snapshot of the MeshForge 3D scene hierarchy, object transforms, PBR materials, lights, particle emitters, vertex/face counts, and Edit Mode state."
            )
            put("mimeType", "application/json")
        })
        add(buildJsonObject {
            put("uri", MODS_RESOURCE_URI)
            put("name", "Installed Mods Registry JSON")
            put(
                "description",
                "Live JSON catalog of installed built-in and external MeshForge mods, their enabled/loaded state, permissions, UI panels, and exposed MCP tool names."
            )
            put("mimeType", "application/json")
        })
        add(buildJsonObject {
            put("uri", SCRIPTING_DOCS_RESOURCE_URI)
            put("name", "MeshForge Scripting & Particle API Documentation")
            put(
                "description",
                "Complete Markdown reference for the in-app `studio` JavaScript SDK, first-class GPU `ParticleEmitter` parameters, 7 presets, and ready-to-run script examples."
            )
            put("mimeType", "text/markdown")
        })
        for (entry in exportedFiles) {
            add(buildJsonObject {
                put("uri", entry.mcpResourceUri)
                put("name", "Exported ${entry.format.uppercase()}: ${entry.filename}")
                put(
                    "description",
                    "AI-ready ${entry.format.uppercase()} export (${ExportFileManager.formatByteSize(entry.sizeBytes)}, sha256=${entry.sha256.take(12)}). Read binary blob (<= 8 MB) or download via HTTP GET ${entry.relativeDownloadPath}."
                )
                put("mimeType", entry.mimeType)
            })
        }
    }
}
