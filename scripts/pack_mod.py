#!/usr/bin/env python3
"""
MeshForge Mod Packager (`scripts/pack_mod.py`)
Validates a mod folder (manifest.json schema, entry JS file, security rules)
and builds a clean `<mod_id>.pblendmod` archive ready to import via Android SAF.

Usage:
    python3 scripts/pack_mod.py mod-templates/starter-mod
    python3 scripts/pack_mod.py path/to/my-mod --output dist/my-mod.pblendmod
"""

import argparse
import json
import os
import re
import sys
import zipfile
from pathlib import Path

MOD_ID_REGEX = re.compile(r"^[a-z0-9][a-z0-9-_]{1,62}$")
VALID_UI_TYPES = {"section", "button", "slider", "toggle", "color", "dropdown"}
VALID_PERMISSIONS = {"scene", "materials", "simulation", "ui", "mcp"}
BLOCKED_EXTENSIONS = {".dex", ".jar", ".so", ".apk", ".exe", ".dll", ".sh", ".bat"}
MAX_ENTRIES = 200
MAX_UNCOMPRESSED_BYTES = 15 * 1024 * 1024


def validate_manifest(manifest_path: Path, mod_dir: Path) -> dict:
    if not manifest_path.is_file():
        raise ValueError(f"Missing required manifest.json in {mod_dir}")

    try:
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as exc:
        raise ValueError(f"manifest.json is not valid JSON: {exc}") from exc

    if not isinstance(manifest, dict):
        raise ValueError("manifest.json root must be a JSON object")

    mod_id = str(manifest.get("id", "")).strip()
    if not MOD_ID_REGEX.match(mod_id):
        raise ValueError(
            f"Invalid mod id '{mod_id}'. Must match ^[a-z0-9][a-z0-9-_]{{1,62}}$"
        )

    for required_field in ("name", "version", "entry"):
        val = str(manifest.get(required_field, "")).strip()
        if not val:
            raise ValueError(f"manifest.json missing required field '{required_field}'")

    entry = str(manifest["entry"]).strip()
    if (
        entry.startswith("/")
        or "\\" in entry
        or ".." in entry.split("/")
        or not entry.lower().endswith(".js")
    ):
        raise ValueError(
            f"Invalid entry '{entry}'. Must be a relative .js path inside the mod folder."
        )

    entry_file = (mod_dir / entry).resolve()
    if not str(entry_file).startswith(str(mod_dir.resolve()) + os.sep):
        raise ValueError("Entry path escapes mod directory")
    if not entry_file.is_file():
        raise ValueError(f"Entry JS file not found: {entry}")

    permissions = manifest.get("permissions", [])
    if not isinstance(permissions, list):
        raise ValueError("'permissions' must be an array")
    for perm in permissions:
        if perm not in VALID_PERMISSIONS:
            raise ValueError(
                f"Unknown permission '{perm}'. Allowed: {sorted(VALID_PERMISSIONS)}"
            )

    ui_panel = manifest.get("uiPanel", [])
    if not isinstance(ui_panel, list):
        raise ValueError("'uiPanel' must be an array")
    for idx, ctrl in enumerate(ui_panel):
        if not isinstance(ctrl, dict):
            raise ValueError(f"uiPanel[{idx}] must be an object")
        ctrl_type = str(ctrl.get("type", "")).strip().lower()
        if ctrl_type not in VALID_UI_TYPES:
            raise ValueError(
                f"uiPanel[{idx}] has invalid type '{ctrl_type}'. Allowed: {sorted(VALID_UI_TYPES)}"
            )
        if not str(ctrl.get("id", "")).strip() or not str(ctrl.get("label", "")).strip():
            raise ValueError(f"uiPanel[{idx}] must include non-empty 'id' and 'label'")

    mcp_tools = manifest.get("mcpTools", [])
    if not isinstance(mcp_tools, list):
        raise ValueError("'mcpTools' must be an array")
    for idx, tool in enumerate(mcp_tools):
        if not isinstance(tool, dict):
            raise ValueError(f"mcpTools[{idx}] must be an object")
        t_name = str(tool.get("name", "")).strip()
        if not re.match(r"^[a-zA-Z0-9_-]{2,64}$", t_name):
            raise ValueError(f"mcpTools[{idx}] invalid tool name '{t_name}'")
        schema = tool.get("inputSchema")
        if schema is not None and not isinstance(schema, dict):
            raise ValueError(f"mcpTools[{idx}].inputSchema must be a JSON object")

    return manifest


def collect_mod_files(mod_dir: Path) -> list[tuple[Path, str]]:
    files: list[tuple[Path, str]] = []
    total_bytes = 0
    resolved_root = mod_dir.resolve()

    for root, dirs, filenames in os.walk(resolved_root):
        # Skip hidden folders like .git or __pycache__
        dirs[:] = sorted(d for d in dirs if not d.startswith(".") and d != "__pycache__")
        for fname in sorted(filenames):
            if fname.startswith(".") or fname == "Thumbs.db":
                continue
            full_path = Path(root) / fname
            if full_path.is_symlink():
                raise ValueError(f"Symlinks are not allowed in mod packages: {full_path}")
            ext = full_path.suffix.lower()
            if ext in BLOCKED_EXTENSIONS:
                raise ValueError(f"Blocked executable/binary file inside mod: {full_path.name}")

            rel_posix = full_path.relative_to(resolved_root).as_posix()
            if ".." in rel_posix.split("/") or rel_posix.startswith("/"):
                raise ValueError(f"Unsafe relative path: {rel_posix}")

            size = full_path.stat().st_size
            total_bytes += size
            files.append((full_path, rel_posix))

    if len(files) > MAX_ENTRIES:
        raise ValueError(f"Too many files ({len(files)} > {MAX_ENTRIES})")
    if total_bytes > MAX_UNCOMPRESSED_BYTES:
        raise ValueError(
            f"Uncompressed size ({total_bytes} bytes) exceeds 15 MB limit"
        )
    return files


def main() -> int:
    parser = argparse.ArgumentParser(
        description="Validate and package a MeshForge mod folder into a .pblendmod archive."
    )
    parser.add_argument("mod_folder", help="Path to mod source folder containing manifest.json")
    parser.add_argument(
        "-o",
        "--output",
        help="Optional output .pblendmod file path (defaults to <mod_id>.pblendmod in current directory)",
    )
    args = parser.parse_args()

    mod_dir = Path(args.mod_folder)
    if not mod_dir.is_dir():
        print(f"[ERROR] Mod folder not found: {mod_dir}", file=sys.stderr)
        return 1

    try:
        manifest = validate_manifest(mod_dir / "manifest.json", mod_dir)
        files = collect_mod_files(mod_dir)
    except ValueError as err:
        print(f"[VALIDATION FAILED] {err}", file=sys.stderr)
        return 1

    mod_id = manifest["id"]
    out_path = Path(args.output) if args.output else Path(f"{mod_id}.pblendmod")
    out_path.parent.mkdir(parents=True, exist_ok=True)

    with zipfile.ZipFile(out_path, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as zf:
        for full_path, rel_posix in files:
            zf.write(full_path, arcname=rel_posix)

    archive_kb = out_path.stat().st_size / 1024.0
    print(f"[OK] Packed mod '{manifest['name']}' (id={mod_id}, v{manifest['version']})")
    print(f"     Files   : {len(files)}")
    print(f"     MCPTools: {len(manifest.get('mcpTools', []))}")
    print(f"     Output  : {out_path.resolve()} ({archive_kb:.1f} KB)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
