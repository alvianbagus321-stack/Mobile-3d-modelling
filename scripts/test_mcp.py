#!/usr/bin/env python3
"""
MeshForge Embedded MCP Server End-to-End Test Script (`scripts/test_mcp.py`)

Uses Python 3 standard library only (zero pip dependencies).
Connects to MeshForge's Embedded MCP Server (Local 127.0.0.1:8765 or LAN Wi-Fi IP)
and runs an automated verification suite covering:
  1. Optional Auth Check:
     - Without --token: verifies Auth OFF open access on POST /mcp
     - With --token: verifies HTTP 401 without token + Bearer header, ?token=, and /mcp/{token}
  2. MCP initialize & tools/list (all 26 core tools + dynamic mod tools)
  3. batch_build_commands (low-poly composite scene)
  4. edit_mesh (select_faces_by_normal + inset + extrude)
  5. Dynamic Mod MCP tools (mod_materials_apply_preset & mod_smoke_add_emitter)
  6. Camera & Vision Suite:
     - set_camera (focus + orbit_relative + FOV) & get_camera_state
     - manage_camera_bookmarks (save/load)
     - set_viewport_display (normals / wireframe_overlay / material)
     - analyze_spatial_layout (bounds, floating, overlaps)
     - capture_viewport_screenshot (overlay + clean_render) -> test_output.png
     - capture_multiview_sheet (2x2 ortho+iso turnaround) -> test_multiview.jpg
  7. Phase 6 Animation & VFX Studio:
     - configure_timeline, apply_motion_preset (turntable), set_keyframes
     - spawn_vfx_preset (sword_slash + fire_torch), trigger_camera_and_screen_fx (bloom/vignette)
     - capture_animation_storyboard -> test_storyboard.jpg
     - export_animation (.glb)
  8. export_scene (.glb)

Usage:
    # Auth OFF (default plug-and-play):
    python3 scripts/test_mcp.py --url http://192.168.1.42:8765/mcp

    # Auth ON (verifies 401 rejection + Bearer, ?token=, and /mcp/{token}):
    python3 scripts/test_mcp.py --url http://192.168.1.42:8765/mcp --token YOUR_TOKEN
"""

import argparse
import base64
import hashlib
import json
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

EXPECTED_CORE_TOOLS = {
    "get_scene_hierarchy",
    "add_primitive",
    "transform_object",
    "manage_object",
    "edit_mesh",
    "set_material",
    "batch_build_commands",
    "set_camera",
    "get_camera_state",
    "capture_viewport_screenshot",
    "capture_multiview_sheet",
    "set_viewport_display",
    "manage_camera_bookmarks",
    "analyze_spatial_layout",
    "export_scene",
    "list_and_toggle_mods",
    "configure_timeline",
    "set_keyframes",
    "apply_motion_preset",
    "setup_rig_pivot",
    "create_vfx_emitter",
    "create_vfx_beam_or_trail",
    "trigger_camera_and_screen_fx",
    "spawn_vfx_preset",
    "capture_animation_storyboard",
    "export_animation",
    "merge_and_boolean_objects",
    "cut_and_slice_mesh",
    "separate_mesh",
    "export_asset",
    "list_exported_files",
    "download_exported_file",
    "delete_exported_file",
}


class McpClient:
    def __init__(self, url: str, token: str | None = None, timeout: float = 30.0):
        self.url = url.rstrip("/")
        self.token = token.strip() if token else None
        self.timeout = timeout
        self._req_id = 0

    def post_raw(
        self,
        payload: dict,
        include_auth: bool = True,
        target_url: str | None = None,
    ) -> tuple[int, str]:
        data = json.dumps(payload).encode("utf-8")
        headers = {
            "Content-Type": "application/json",
            "Accept": "application/json",
        }
        if include_auth and self.token:
            headers["Authorization"] = f"Bearer {self.token}"

        req = urllib.request.Request(
            target_url or self.url,
            data=data,
            headers=headers,
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=self.timeout) as resp:
                return resp.status, resp.read().decode("utf-8", errors="replace")
        except urllib.error.HTTPError as err:
            body = err.read().decode("utf-8", errors="replace") if err.fp else str(err)
            return err.code, body

    def rpc(self, method: str, params: dict | None = None) -> dict:
        self._req_id += 1
        body: dict = {"jsonrpc": "2.0", "id": self._req_id, "method": method}
        if params is not None:
            body["params"] = params
        status, text = self.post_raw(body, include_auth=bool(self.token))
        if status not in (200, 202):
            raise RuntimeError(f"HTTP {status} for {method}: {text[:300]}")
        if not text.strip():
            return {}
        parsed = json.loads(text)
        if "error" in parsed and parsed["error"] is not None:
            raise RuntimeError(f"JSON-RPC error on {method}: {parsed['error']}")
        return parsed.get("result", {})

    def call_tool(self, name: str, arguments: dict | None = None) -> dict:
        result = self.rpc("tools/call", {"name": name, "arguments": arguments or {}})
        if result.get("isError"):
            content = result.get("content", [])
            msg = content[0].get("text", str(result)) if content else str(result)
            raise RuntimeError(f"Tool '{name}' returned error: {msg}")
        return result


def extract_tool_json(tool_result: dict) -> dict:
    for item in tool_result.get("content", []):
        if item.get("type") == "text":
            try:
                return json.loads(item["text"])
            except json.JSONDecodeError:
                return {"raw": item["text"]}
    return {}


def main() -> int:
    parser = argparse.ArgumentParser(
        description="End-to-end verification suite for MeshForge Embedded MCP Server."
    )
    parser.add_argument(
        "--url",
        default="http://127.0.0.1:8765/mcp",
        help="MCP Streamable HTTP endpoint (default: http://127.0.0.1:8765/mcp)",
    )
    parser.add_argument(
        "--token",
        required=False,
        default=None,
        help="Optional auth token (omit when 'Wajibkan Token (Auth)' is OFF)",
    )
    parser.add_argument(
        "--screenshot-out",
        default="test_output.png",
        help="Output path for viewport screenshot (default: test_output.png)",
    )
    parser.add_argument(
        "--multiview-out",
        default="test_multiview.jpg",
        help="Output path for multiview contact sheet (default: test_multiview.jpg)",
    )
    parser.add_argument(
        "--storyboard-out",
        default="test_storyboard.jpg",
        help="Output path for animation storyboard contact sheet (default: test_storyboard.jpg)",
    )
    args = parser.parse_args()

    client = McpClient(args.url, args.token)
    results: list[tuple[str, bool, str]] = []
    tower_object_id: str | None = None

    def run_step(title: str, fn):
        try:
            detail = fn()
            results.append((title, True, detail))
            print(f"[PASS] {title} — {detail}")
        except Exception as exc:  # noqa: BLE001
            results.append((title, False, str(exc)))
            print(f"[FAIL] {title} — {exc}")

    # Step 1: Verify Auth mode (OFF open access vs ON Bearer + ?token= + /mcp/{token})
    def step_auth_check():
        ping_payload = {"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {}}
        if not client.token:
            status, _ = client.post_raw(ping_payload, include_auth=False)
            if status != 200:
                raise AssertionError(
                    f"Expected HTTP 200 without token (Auth OFF), got HTTP {status}. "
                    "Pass --token if 'Wajibkan Token (Auth)' is ON."
                )
            return "Auth OFF: open access accepted without token (HTTP 200)"

        # Auth ON checks
        status_no_auth, _ = client.post_raw(ping_payload, include_auth=False)
        if status_no_auth != 401:
            raise AssertionError(f"Expected HTTP 401 without token (Auth ON), got HTTP {status_no_auth}")

        # Query parameter ?token=
        sep = "&" if "?" in client.url else "?"
        query_url = f"{client.url}{sep}token={urllib.parse.quote(client.token, safe='')}"
        status_query, _ = client.post_raw(ping_payload, include_auth=False, target_url=query_url)
        if status_query != 200:
            raise AssertionError(f"Expected HTTP 200 via ?token= query param, got HTTP {status_query}")

        # Path parameter /mcp/{token}
        base_url = client.url.split("?")[0].rstrip("/")
        path_url = f"{base_url}/{urllib.parse.quote(client.token, safe='')}"
        status_path, _ = client.post_raw(ping_payload, include_auth=False, target_url=path_url)
        if status_path != 200:
            raise AssertionError(f"Expected HTTP 200 via /mcp/{{token}} path param, got HTTP {status_path}")

        return "Auth ON verified: 401 without token; 200 via Bearer, ?token=, and /mcp/{token}"

    # Step 2: Initialize & verify tools/list includes all 16 core tools + mod tools
    def step_init_and_tools():
        init_res = client.rpc("initialize", {"clientInfo": {"name": "test_mcp.py", "version": "2.0"}})
        server_name = init_res.get("serverInfo", {}).get("name", "unknown")
        client.post_raw(
            {"jsonrpc": "2.0", "method": "notifications/initialized"},
            include_auth=bool(client.token),
        )

        tools_res = client.rpc("tools/list")
        tool_names = {t["name"] for t in tools_res.get("tools", [])}
        missing = EXPECTED_CORE_TOOLS - tool_names
        if missing:
            raise AssertionError(f"Missing core tools: {sorted(missing)}")

        mod_tools = sorted(t for t in tool_names if t.startswith("mod_"))
        resources_res = client.rpc("resources/list")
        res_uris = {r["uri"] for r in resources_res.get("resources", [])}
        if "mods://installed/json" not in res_uris:
            raise AssertionError(f"Missing mods://installed/json resource; got {sorted(res_uris)}")
        return (
            f"server={server_name}, total_tools={len(tool_names)}, "
            f"active_mod_tools={mod_tools}"
        )

    # Step 3: batch_build_commands (low-poly pedestal + tower composite)
    def step_batch_build():
        nonlocal tower_object_id
        res = client.call_tool(
            "batch_build_commands",
            {
                "commands": [
                    {
                        "command": "scene.addPrimitive",
                        "payload": {
                            "type": "cylinder",
                            "name": "MCP_Pedestal",
                            "segmentsA": 12,
                            "color": "#475569",
                            "position": {"x": 0, "y": 0.2, "z": 0},
                            "scale": {"x": 1.6, "y": 0.4, "z": 1.6},
                        },
                    },
                    {
                        "command": "scene.addPrimitive",
                        "payload": {
                            "type": "cube",
                            "name": "MCP_Tower",
                            "color": "#94A3B8",
                            "position": {"x": 0, "y": 1.0, "z": 0},
                            "scale": {"x": 1.0, "y": 1.2, "z": 1.0},
                        },
                    },
                ]
            },
        )
        data = extract_tool_json(res)
        tower_object_id = data.get("last_object_id") or data.get("lastObjectId") or None
        if not tower_object_id:
            raise AssertionError(f"Batch did not return last_object_id: {data}")
        return f"executed={data.get('executed_count') or data.get('executedCount')}, towerId={tower_object_id}"

    # Step 4: edit_mesh (select_faces_by_normal + inset + extrude on top face)
    def step_edit_mesh():
        if not tower_object_id:
            raise AssertionError("Skipped because tower_object_id was not created")
        client.call_tool(
            "edit_mesh",
            {
                "object_id": tower_object_id,
                "operation": "select_faces_by_normal",
                "normal": [0, 1, 0],
                "angle_threshold_deg": 35,
            },
        )
        client.call_tool(
            "edit_mesh",
            {
                "object_id": tower_object_id,
                "operation": "inset",
                "thickness": 0.18,
                "depth": 0.0,
            },
        )
        ext = client.call_tool(
            "edit_mesh",
            {
                "object_id": tower_object_id,
                "operation": "extrude",
                "distance": 0.55,
                "exit_edit_mode": True,
            },
        )
        return f"Inset & extruded top face on {tower_object_id}: {extract_tool_json(ext).get('ok', True)}"

    # Step 5: Dynamic Mod Tools (more-materials & smoke-simulation)
    def step_mod_tools():
        if not tower_object_id:
            raise AssertionError("Skipped because tower_object_id was not created")
        client.call_tool("list_and_toggle_mods", {"mod_id": "more-materials", "enabled": True})
        client.call_tool("list_and_toggle_mods", {"mod_id": "smoke-simulation", "enabled": True})

        mat_res = client.call_tool(
            "mod_materials_apply_preset",
            {"preset": "Animated Lava", "object_id": tower_object_id},
        )
        smoke_res = client.call_tool(
            "mod_smoke_add_emitter",
            {"position": [0, 2.2, 0], "density": 0.75, "color": "#CBD5E1"},
        )
        return (
            f"material={extract_tool_json(mat_res).get('presetId', 'applied')}, "
            f"smoke={extract_tool_json(smoke_res).get('emitterId', 'spawned')}"
        )

    # Step 6: Camera Control, Bookmarks, Viewport Display, & Spatial Layout Inspection
    def step_vision_and_inspection():
        client.call_tool(
            "set_camera",
            {
                "focus_object_ids": [tower_object_id] if tower_object_id else [],
                "angle_preset": "isometric",
                "padding": 1.4,
                "fov": 48,
                "projection": "perspective",
            },
        )
        client.call_tool("manage_camera_bookmarks", {"action": "save", "name": "hero_shot"})
        cam_state = extract_tool_json(client.call_tool("get_camera_state", {}))
        visible_ids = cam_state.get("visible_object_ids", [])

        # Toggle diagnostic display modes and restore Material Preview
        client.call_tool("set_viewport_display", {"shading_mode": "normals"})
        client.call_tool("set_viewport_display", {"shading_mode": "wireframe_overlay"})
        client.call_tool(
            "set_viewport_display",
            {"shading_mode": "material", "show_grid": True, "show_axes": True},
        )

        spatial = extract_tool_json(client.call_tool("analyze_spatial_layout", {"ground_y": 0.0}))
        if "scene_bounds" not in spatial:
            raise AssertionError(f"analyze_spatial_layout missing scene_bounds: {spatial}")

        return (
            f"visible={len(visible_ids)}, floating={len(spatial.get('floating_objects', []))}, "
            f"overlaps={len(spatial.get('overlaps', []))}"
        )

    # Step 7: capture_viewport_screenshot + capture_multiview_sheet
    def step_screenshots_and_multiview():
        shot = client.call_tool(
            "capture_viewport_screenshot",
            {
                "width": 768,
                "height": 768,
                "format": "png",
                "clean_render": True,
                "overlay": "object_labels",
            },
        )
        img_item = next((c for c in shot.get("content", []) if c.get("type") == "image"), None)
        if not img_item or not img_item.get("data"):
            raise AssertionError(f"Screenshot response missing base64 image block: {shot}")
        png_bytes = base64.b64decode(img_item["data"])
        out_file = Path(args.screenshot_out)
        out_file.write_bytes(png_bytes)

        sheet = client.call_tool(
            "capture_multiview_sheet",
            {
                "views": ["front", "right", "top", "isometric"],
                "layout": "grid_2x2",
                "tile_size": 512,
                "orthographic_for_ortho_views": True,
                "clean_render": True,
                "format": "jpeg",
            },
        )
        mv_item = next((c for c in sheet.get("content", []) if c.get("type") == "image"), None)
        if not mv_item or not mv_item.get("data"):
            raise AssertionError(f"Multiview sheet missing base64 image block: {sheet}")
        mv_bytes = base64.b64decode(mv_item["data"])
        mv_file = Path(args.multiview_out)
        mv_file.write_bytes(mv_bytes)

        return (
            f"Saved {out_file.name} ({len(png_bytes)}B) & "
            f"{mv_file.name} ({len(mv_bytes)}B)"
        )

    # Step 8: Phase 6 Animation, VFX Studio & Post-Processing
    def step_animation_and_vfx():
        if not tower_object_id:
            raise AssertionError("Skipped because tower_object_id was not created")
        client.call_tool(
            "configure_timeline",
            {"fps": 30, "start_frame": 0, "end_frame": 90, "loop": True, "current_frame": 0},
        )
        preset_res = extract_tool_json(
            client.call_tool(
                "apply_motion_preset",
                {
                    "preset": "turntable",
                    "target_id": tower_object_id,
                    "start_frame": 0,
                    "end_frame": 90,
                    "params": {"axis": "y", "cycles": 1},
                },
            )
        )
        client.call_tool(
            "spawn_vfx_preset",
            {
                "preset": "sword_slash",
                "target_object_id": tower_object_id,
                "trigger_frame": 30,
                "scale": 1.1,
            },
        )
        client.call_tool(
            "spawn_vfx_preset",
            {
                "preset": "fire_torch",
                "position": [0, 2.2, 0],
                "trigger_frame": 0,
                "scale": 0.9,
            },
        )
        client.call_tool(
            "trigger_camera_and_screen_fx",
            {
                "post_process": {
                    "bloom_enabled": True,
                    "bloom_strength": 0.85,
                    "bloom_threshold": 0.68,
                    "vignette": 0.25,
                    "chromatic_aberration": 0.12,
                }
            },
        )
        return f"Baked {preset_res.get('keyframes_baked', 0)} keys + sword_slash + fire_torch + bloom"

    # Step 9: Storyboard Capture & Export Animated GLB
    def step_storyboard_and_export_anim():
        sb = client.call_tool(
            "capture_animation_storyboard",
            {
                "frame_count": 6,
                "start_frame": 0,
                "end_frame": 90,
                "layout": "grid_3x2",
                "tile_size": 360,
                "clean_render": True,
                "format": "jpeg",
            },
        )
        sb_item = next((c for c in sb.get("content", []) if c.get("type") == "image"), None)
        if not sb_item or not sb_item.get("data"):
            raise AssertionError(f"Storyboard response missing image block: {sb}")
        sb_bytes = base64.b64decode(sb_item["data"])
        sb_file = Path(args.storyboard_out)
        sb_file.write_bytes(sb_bytes)

        exp_anim = extract_tool_json(
            client.call_tool("export_animation", {"format": "glb", "filename": "mcp_animated_tower"})
        )
        return (
            f"Saved {sb_file.name} ({len(sb_bytes)}B) & GLB -> "
            f"{exp_anim.get('file_path') or exp_anim.get('message')}"
        )

    # Step 10: Cut, Slice, Loop Cut, Join, Boolean Subtract, & Separate
    def step_cut_slice_join_boolean():
        # 1. Join 2 cubes into 1 mesh
        cube_a = extract_tool_json(
            client.call_tool(
                "add_primitive",
                {"type": "cube", "name": "Join_Base", "position": [3.5, 0.5, 0], "scale": [1.0, 1.0, 1.0]},
            )
        )["object_id"]
        cube_b = extract_tool_json(
            client.call_tool(
                "add_primitive",
                {"type": "cube", "name": "Join_Top", "position": [3.5, 1.4, 0], "scale": [0.6, 0.6, 0.6]},
            )
        )["object_id"]
        join_res = extract_tool_json(
            client.call_tool(
                "merge_and_boolean_objects",
                {"operation": "join", "target_id": cube_a, "operand_ids": [cube_b], "delete_operands": True},
            )
        )
        if not join_res.get("ok"):
            raise AssertionError(f"Join failed: {join_res}")

        # 2. Separate loose parts back into 2 objects
        sep_res = extract_tool_json(
            client.call_tool("separate_mesh", {"object_id": cube_a, "mode": "by_loose_parts"})
        )
        if not sep_res.get("ok") or not sep_res.get("separated_ids"):
            raise AssertionError(f"Separate by_loose_parts failed: {sep_res}")

        # 3. Boolean subtract hole into a wall block
        wall_id = extract_tool_json(
            client.call_tool(
                "add_primitive",
                {"type": "cube", "name": "Bool_Wall", "position": [-3.5, 1.0, 0], "scale": [2.0, 2.0, 0.6]},
            )
        )["object_id"]
        cutter_id = extract_tool_json(
            client.call_tool(
                "add_primitive",
                {"type": "cube", "name": "Bool_Window", "position": [-3.5, 1.0, 0], "scale": [0.8, 0.8, 1.4]},
            )
        )["object_id"]
        sub_res = extract_tool_json(
            client.call_tool(
                "merge_and_boolean_objects",
                {
                    "operation": "subtract",
                    "target_id": wall_id,
                    "operand_ids": [cutter_id],
                    "delete_operands": True,
                    "merge_distance_threshold": 0.001,
                },
            )
        )
        if not sub_res.get("ok") or sub_res.get("face_count", 0) <= 6:
            raise AssertionError(f"Boolean subtract did not carve expected faces: {sub_res}")

        # 4. Bisect a cube into 2 independent objects + Loop Cut
        slice_target = extract_tool_json(
            client.call_tool(
                "add_primitive",
                {"type": "cube", "name": "Bisect_Target", "position": [0, 0.5, 3.5]},
            )
        )["object_id"]
        bisect_res = extract_tool_json(
            client.call_tool(
                "cut_and_slice_mesh",
                {
                    "object_id": slice_target,
                    "mode": "bisect",
                    "plane_origin": [0, 0.5, 3.5],
                    "plane_normal": [0, 1, 0],
                    "fill_cap": True,
                    "split_into_two": True,
                },
            )
        )
        split_obj_id = bisect_res.get("split_object_id")
        if not split_obj_id:
            raise AssertionError(f"Bisect split_into_two=True did not create second object: {bisect_res}")

        loop_res = extract_tool_json(
            client.call_tool(
                "cut_and_slice_mesh",
                {"object_id": split_obj_id, "mode": "loop_cut", "axis": "x", "cuts": 2, "slide": 0.0, "exit_edit_mode": True},
            )
        )
        if not loop_res.get("ok"):
            raise AssertionError(f"Loop cut failed: {loop_res}")

        return (
            f"joined={cube_a}, bool_faces={sub_res.get('face_count')}, "
            f"bisect_split={split_obj_id}"
        )

    # Step 11: export_scene (.glb)
    def step_export_glb():
        exp = client.call_tool("export_scene", {"format": "glb", "filename": "mcp_test_scene"})
        data = extract_tool_json(exp)
        return f"Exported GLB -> {data.get('download_url') or data.get('file_path') or data.get('message') or data}"

    # Step 12: Self-Service Export + HTTP Download + Chunked MCP Base64 Download + Delete
    def step_self_service_export_and_download():
        exp = extract_tool_json(
            client.call_tool(
                "export_asset",
                {
                    "format": "glb",
                    "filename": "mcp_test_model.glb",
                    "include_base64_if_under_kb": 0,
                },
            )
        )
        export_id = exp.get("export_id")
        download_url = exp.get("download_url")
        expected_sha = exp.get("sha256")
        resource_uri = exp.get("mcp_resource_uri")
        if not export_id or not download_url or not expected_sha:
            raise AssertionError(f"export_asset missing required metadata: {exp}")

        # 12a. Direct HTTP GET download_url (with Bearer header if token supplied, and ?token= already in URL when Auth ON)
        req = urllib.request.Request(download_url, method="GET")
        if client.token:
            req.add_header("Authorization", f"Bearer {client.token}")
        with urllib.request.urlopen(req, timeout=30.0) as resp:
            if resp.status != 200:
                raise AssertionError(f"HTTP GET {download_url} failed with {resp.status}")
            http_bytes = resp.read()
        http_sha = hashlib.sha256(http_bytes).hexdigest()
        if http_sha != expected_sha:
            raise AssertionError(f"HTTP download SHA mismatch: {http_sha} != {expected_sha}")
        Path("downloaded_via_http.glb").write_bytes(http_bytes)

        # 12b. Chunked Base64 download via MCP tool `download_exported_file`
        chunks = bytearray()
        offset = 0
        while True:
            chunk = extract_tool_json(
                client.call_tool(
                    "download_exported_file",
                    {"export_id": export_id, "offset_bytes": offset, "chunk_bytes": 65536},
                )
            )
            b64 = chunk.get("chunk_base64", "")
            if b64:
                chunks.extend(base64.b64decode(b64))
            if chunk.get("eof"):
                break
            offset = int(chunk["next_offset"])
        mcp_bytes = bytes(chunks)
        mcp_sha = hashlib.sha256(mcp_bytes).hexdigest()
        if mcp_sha != expected_sha:
            raise AssertionError(f"Chunked MCP download SHA mismatch: {mcp_sha} != {expected_sha}")
        Path("downloaded_via_mcp.glb").write_bytes(mcp_bytes)

        # 12c. list_exported_files + resources/read export://{id}/{filename}
        listed = extract_tool_json(client.call_tool("list_exported_files", {}))
        ids = {e.get("export_id") for e in listed.get("exports", [])}
        if export_id not in ids:
            raise AssertionError(f"Export {export_id} missing from list_exported_files: {listed}")

        if resource_uri:
            res_read = client.rpc("resources/read", {"uri": resource_uri})
            contents = res_read.get("contents", [])
            if not contents or not contents[0].get("blob"):
                raise AssertionError(f"resources/read {resource_uri} missing blob: {res_read}")

        # 12d. Cleanup test export
        del_res = extract_tool_json(client.call_tool("delete_exported_file", {"export_id": export_id}))
        if del_res.get("deleted_count") != 1:
            raise AssertionError(f"delete_exported_file did not delete {export_id}: {del_res}")

        return (
            f"HTTP & MCP chunked GLB verified ({len(http_bytes)}B, sha256={expected_sha[:12]}…) + deleted"
        )

    mode_label = "Auth ON (token supplied)" if client.token else "Auth OFF (no token)"
    print(f"=== MeshForge MCP End-to-End Test ({args.url} | {mode_label}) ===")
    run_step("1. Auth Mode Verification", step_auth_check)
    run_step("2. Initialize + Tools/Resources Discovery (33 Core Tools)", step_init_and_tools)
    run_step("3. Batch Build Low-Poly Composite", step_batch_build)
    run_step("4. Edit Mesh (Normal Select + Inset + Extrude)", step_edit_mesh)
    run_step("5. Dynamic Mod MCP Tools (Lava + Smoke)", step_mod_tools)
    run_step("6. Vision Camera + Bookmarks + Display + Spatial Layout", step_vision_and_inspection)
    run_step("7. Screenshot Overlay + Multiview Sheet (test_multiview.jpg)", step_screenshots_and_multiview)
    run_step("8. Phase 6 Timeline, Motion Preset, VFX & Bloom", step_animation_and_vfx)
    run_step("9. Storyboard Contact Sheet (test_storyboard.jpg) + Export Animated GLB", step_storyboard_and_export_anim)
    run_step("10. Join, Boolean Subtract, Separate, Bisect Split-2, Loop Cut", step_cut_slice_join_boolean)
    run_step("11. Export Scene (.glb)", step_export_glb)
    run_step("12. Self-Service Export + HTTP & Chunked MCP Download + SHA-256", step_self_service_export_and_download)

    passed = sum(1 for _, ok, _ in results if ok)
    total = len(results)
    print("\n" + "=" * 60)
    print(f"SUMMARY: {passed}/{total} PASSED")
    print("=" * 60)
    for title, ok, detail in results:
        print(f"  [{'PASS' if ok else 'FAIL'}] {title}")
    return 0 if passed == total else 1


if __name__ == "__main__":
    sys.exit(main())
