# Starter Orbit Ring Mod (`starter-mod`)

A clean, minimal template for building your own MeshForge `.pblendmod` plugins.

## Quick Start

1. Edit `manifest.json` (change `id`, `name`, `author`, `uiPanel`, and `mcpTools`).
2. Edit `main.js` using the `ModAPI` SDK (`api.THREE`, `api.scene`, `api.materials`, `api.simulation`, `api.ui`, `api.mcp`).
3. Package and validate into a `.pblendmod` file from the repo root:
   ```bash
   python3 scripts/pack_mod.py mod-templates/starter-mod
   ```
4. Copy `starter-mod.pblendmod` to your Android device and import it in **MeshForge → Mods → Import .pblendmod / .zip**.

See [`../../docs/MODDING_GUIDE.md`](../../docs/MODDING_GUIDE.md) for the full SDK reference.
