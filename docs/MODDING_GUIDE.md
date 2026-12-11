# MeshForge Modding Guide (`.pblendmod`)

MeshForge supports **hot-loadable JavaScript/WebGL2 Mods** packaged as `.pblendmod` (or `.zip`) archives—no APK rebuild required. Mods run inside the offline Three.js r168 WebGL2 viewport via the sandboxed **`ModAPI`** SDK, can auto-generate native Jetpack Compose Material 3 controls in the **Mod Tools** tab, register custom GLSL / procedural materials in the **Material** tab, hook into the **Global Simulation Clock**, and expose custom **MCP tools** to external AI Agents.

---

## 1. Package Structure

A `.pblendmod` file is a standard ZIP archive with `manifest.json` and an ES Module entry file (e.g., `main.js`) at the root:

```text
my-awesome-mod/
├── manifest.json     # Required: metadata, permissions, uiPanel, mcpTools
├── main.js           # Required: ES Module implementing lifecycle hooks
├── shaders/          # Optional: helper GLSL or JS modules (relative ES imports)
└── assets/           # Optional: lightweight textures or JSON presets
```

> **Security Rules enforced on import:**
> - Relative paths only (no `../`, no backslashes `\`, no leading `/`).
> - Executable Android/JVM binaries (`.dex`, `.jar`, `.so`, `.apk`) are strictly blocked.
> - Maximum 200 files and 15 MB uncompressed per mod package.
> - Mod IDs must match `^[a-z0-9][a-z0-9-_]{1,62}$` and cannot overwrite built-in mod IDs.

---

## 2. `manifest.json` Schema

```json
{
  "id": "starter-mod",
  "name": "Starter Orbit Ring",
  "version": "1.0.0",
  "author": "Your Name",
  "description": "Adds an animated orbital ring around the selected object.",
  "entry": "main.js",
  "permissions": ["scene", "materials", "simulation", "ui", "mcp"],
  "uiPanel": [
    { "id": "sec_main", "type": "section", "label": "Orbit Ring" },
    { "id": "spawn_ring", "type": "button", "label": "Spawn / Reset Orbit Ring", "action": "spawn_ring" },
    { "id": "speed", "type": "slider", "label": "Orbit Speed", "action": "set_speed", "min": 0.1, "max": 5.0, "step": 0.1, "default": 1.2 },
    { "id": "glow", "type": "toggle", "label": "Emissive Glow", "action": "set_glow", "default": true },
    { "id": "tint", "type": "color", "label": "Ring Color", "action": "set_color", "default": "#22D3EE" },
    {
      "id": "style",
      "type": "dropdown",
      "label": "Ring Style",
      "action": "set_style",
      "default": "solid",
      "options": [
        { "value": "solid", "label": "Solid Metallic" },
        { "value": "wire", "label": "Hologram Wireframe" }
      ]
    }
  ],
  "mcpTools": [
    {
      "name": "mod_starter_spawn_ring",
      "description": "Spawn an animated orbital ring around the active object or a target position.",
      "inputSchema": {
        "type": "object",
        "properties": {
          "radius": { "type": "number", "description": "Ring radius in meters (default 1.5)" },
          "color": { "type": "string", "description": "Hex color (e.g., #22D3EE)" }
        }
      }
    }
  ]
}
```

### Supported `uiPanel` Control Types
| `type` | Rendered Material 3 Control | Payload sent to `onAction(actionId, params, api)` |
| :--- | :--- | :--- |
| `section` | Orange section header + divider | *(non-interactive)* |
| `button` | Full-width M3 action button | `{ value: true }` |
| `slider` | Slider with live mono readout (`min`, `max`, `step`, `default`) | `{ value: <number> }` |
| `toggle` | M3 Switch (`default`: boolean) | `{ value: <boolean> }` |
| `color` | Hex input + swatch strip (`default`: `#RRGGBB`) | `{ value: "#RRGGBB" }` |
| `dropdown` | M3 Dropdown menu (`options`: `[{ value, label }]`) | `{ value: "<option.value>" }` |

---

## 3. Lifecycle Hooks (`main.js`)

Export standard ES Module functions (either named exports or a default object):

```javascript
export async function onLoad(api) {
  // Register material presets, simulation tick/reset callbacks, and MCP tools
}

export function onUpdate(dt, api) {
  // Optional: called automatically every frame while Global Simulation Clock is running
  // dt is clamped <= 0.05s and multiplied by simulation speed
}

export async function onAction(actionId, params, api) {
  // Triggered when the user taps a button/slider/toggle/color/dropdown in Mod Tools
  return { ok: true };
}

export async function onUnload(api) {
  // Clean up local references. ModRuntime also auto-disposes all tracked objects/materials/geometries.
}
```

---

## 4. `ModAPI` SDK Reference

Every lifecycle hook receives the `api` object:

- **`api.THREE`**: Full offline Three.js r168 namespace (no CDN import needed).
- **`api.scene`**:
  - `threeScene`: Raw `THREE.Scene`.
  - `addObject(object3d, { parent })`: Adds and tracks an `Object3D` for automatic cleanup on unload.
  - `removeObject(object3d)` / `clearOwnedObjects()`: Removes and deeply disposes geometries, materials, and textures.
  - `findObjectById(id)` / `findObjectByName(name)` / `getSelectedObject()` / `getSelectedRecord()` / `listObjects()`.
- **`api.materials`**:
  - `registerPreset({ id, name, category, previewHex, animated, createMaterial(THREE, overrides) })`: Adds a preset to the **Material** tab. Return `{ material, onUpdate(dt, elapsedSec) }` for animated GLSL shaders.
  - `applyPreset(presetId, objectId, overrides)`: Applies a registered preset to a target or currently selected mesh.
  - `applyCustomMaterial(objectId, material, onUpdate)`: Applies any `THREE.Material` / `THREE.ShaderMaterial` and disposes the previous one cleanly.
  - `trackTexture(tex)` / `trackMaterial(mat)` / `trackGeometry(geom)`: Registers GPU resources for guaranteed `.dispose()` on unload.
- **`api.simulation`**:
  - `onTick(fn)` / `onReset(fn)`: Subscribes to the Global Simulation Clock (`Play` / `Pause` / `Reset`).
  - `isRunning()` / `getElapsed()` / `getSpeed()`.
- **`api.commands`**:
  - `execute(command, payload)`: Dispatches any core `SceneCommandBus` command (e.g., `scene.addPrimitive`, `material.update`).
- **`api.ui`**:
  - `notify(message)`: Shows a Snackbar toast in the Compose UI.
  - `log(message, level)`: Appends a timestamped line (`INFO`, `WARN`, `ERROR`) to the Mod Runtime Console.
  - `syncControl(controlId, value)`: Syncs a declarative `uiPanel` control value from JS back to Kotlin UI.
- **`api.mcp`**:
  - `registerTool(name, async (args, api) => resultObject)`: Binds the runtime handler for a tool declared in `manifest.json` `mcpTools`. When the mod is enabled, the Embedded MCP Server automatically exposes this tool in `tools/list` and routes `tools/call` here.

---

## 5. Performance & WebGL2 Memory Best Practices (60 FPS on Android)

1. **Always use `THREE.InstancedMesh` or `THREE.Points`** for particles/droplets instead of spawning hundreds of individual `THREE.Mesh` objects (keep total draw calls low).
2. **Reuse temporary math objects** (`THREE.Matrix4`, `THREE.Vector3`, `THREE.Object3D`) outside `onUpdate(dt)` to avoid GC frame drops.
3. **Never leak GPU memory**: Either register resources with `api.scene.addObject(...)` / `api.materials.trackTexture(...)` or explicitly call `.dispose()` on geometries, materials, and canvas/data textures when replacing or unloading them.
4. **Use lightweight procedural textures (`128x128`–`256x256`)** and avoid `MeshPhysicalMaterial.transmission` full-scene extra render passes on budget mobile GPUs—use `opacity + clearcoat + envMapIntensity` or custom Fresnel shaders instead.
5. **Check the built-in Performance HUD** (tap the live `FPS` pill at the bottom of the viewport) to monitor **FPS, Draw Calls, Vertices/Edges/Faces, and GPU Geometries/Textures**.

---

## 6. Packaging & Importing Your Mod

1. Copy `mod-templates/starter-mod/` as your starting folder.
2. Package & validate it using the included Python helper:
   ```bash
   python3 scripts/pack_mod.py mod-templates/starter-mod
   ```
   This validates `manifest.json`, checks for unsafe paths/binaries, and outputs `starter-mod.pblendmod`.
3. Transfer `starter-mod.pblendmod` to your Android device.
4. In MeshForge, open the **Mods** tab → tap **Import .pblendmod / .zip** → select your file.
5. Your mod loads immediately! Open **Mod Tools** to interact with its controls, or toggle **MCP Server** to let an AI Agent invoke your custom `mcpTools`.
