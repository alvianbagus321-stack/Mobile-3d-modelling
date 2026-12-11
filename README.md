# MeshForge — Offline Android 3D Studio + Embedded MCP Server + Dynamic Mod System

**MeshForge** is a lightweight, offline-first, Blender-inspired 3D modeling studio for Android built with **Kotlin**, **Jetpack Compose (Material 3 Dark Theme)**, and **Three.js r168 (WebGL2)** served 100% locally via `WebViewAssetLoader`. It features a full **Object & Edit Mode** pipeline, **PBR Material & Lighting Studio**, **Offline `.pblend` / `.glb` / `.obj` I/O**, an **Embedded MCP Server (JSON-RPC 2.0 Streamable HTTP)** for AI Agents, and a **Hot-Loadable Mod/Plugin System (`.pblendmod`)**.

---

## Key Features

- **100% Offline 3D Viewport (Portrait & Landscape):**
  - Bundled Three.js r168 (`OrbitControls`, `TransformControls`, `GLTFExporter`, `GLTFLoader`, `OBJExporter`, `OBJLoader`) with zero CDN dependencies.
  - Adaptive **Portrait** (bottom collapsible drawer) and **Landscape** (right-side collapsible inspector + 1-tap Screen Rotate toggle) layouts with full scene preservation across rotations.
- **Object Mode & Edit Mode + 50-Step Undo/Redo:**
  - `EditableMesh` indexed polygon topology (quads/tris) supporting **Vertex / Edge / Face** touch selection, **Select by Normal**, **Extrude**, **Inset**, **Subdivide**, **Merge**, **Delete**, and **Shade Smooth/Flat**.
  - Single Source of Truth **`SceneCommandBus`** with 50-step Undo/Redo history.
- **PBR Materials, Studio Lighting, & File I/O:**
  - Full PBR editor (Base Color + Hex, Roughness, Metallic, Emissive, Opacity/Transparent), Studio Light preset, Directional & Point Lights with shadow toggle.
  - Android SAF `.pblend` project Save/Load, `.glb` & `.obj` Export, and `.glb/.gltf/.obj` Import.
- **Embedded MCP Server for AI Agents:**
  - Runs Ktor CIO inside an Android **Foreground Service** with Local (`127.0.0.1:8765`) and LAN Wi-Fi (`0.0.0.0:8765`) bind modes, constant-time **Bearer Token** auth, and live request logs.
  - Exposes **10 Core Tools**, `list_and_toggle_mods`, dynamic mod tools, `scene://current/json`, and `mods://installed/json`.
- **Hot-Loadable Mod System (`.pblendmod`) & 3 Built-in Mods:**
  - **`smoke-simulation`**: Volumetric instanced billboard smoke emitter (density, buoyancy, turbulence, dissipation, color, wind).
  - **`liquid-simulation`**: Dual-mode animated Gerstner wave Water Surface shader + instanced Droplet Cascade particle emitter (≤ 450 instances).
  - **`more-materials`**: 8 procedural/GLSL shaders (*Clear Glass*, *Animated Lava*, *Toon / Cel-Shading*, *Sci-Fi Hologram*, *Ocean Water*, *Brushed Metal*, *Procedural Wood*, *Procedural Marble*).
  - Global Simulation Clock (`Play` / `Pause` / `Reset`) and toggleable **Performance HUD** (FPS, Verts/Edges/Faces, Draw Calls, GPU Geo/Tex, Active Mods).

---

## Architecture Overview

```text
app/src/main/
├── java/com/example/
│   ├── ui/          # Compose Material 3 Studio UI, Mod Tools, Mods Manager, MCP Console
│   ├── viewmodel/   # StudioViewModel (state, mod lifecycle, SAF, simulation clock)
│   ├── engine/      # SceneCommandBus, CommandHistoryStack, ViewportWebViewController
│   ├── mods/        # ModRepository, ModManifestParser, ModZipValidator (anti Zip-Slip)
│   ├── mcp/         # McpProtocolHandler (JSON-RPC 2.0), McpToolExecutor, McpConfigStore
│   ├── service/     # McpServerService (Foreground Service + Ktor), ProjectFileService
│   └── data/        # SceneModels, SceneRepository
└── assets/
    ├── engine/      # Offline Three.js r168, EditableMesh, SceneManager, ModRuntime SDK
    └── builtin_mods/
        ├── smoke-simulation/
        ├── liquid-simulation/
        └── more-materials/
```

---

## Build & Test (Gradle)

```bash
# Run JVM Unit Tests (MCP JSON-RPC 2.0, Bearer Auth, Zip-Slip Mod Importer)
./gradlew testDebugUnitTest

# Build Debug APK
./gradlew assembleDebug
```

---

## Connecting an AI Agent (Embedded MCP Server)

1. Open **MeshForge** and tap the **MCP Off** chip in the Top Bar to open **MCP Server Console**.
2. Choose **Local (127.0.0.1)** (for on-device agents) or **LAN Wi-Fi (0.0.0.0)** (for PC agents on the same Wi-Fi network).
3. Toggle the MCP Server **ON** and copy the **Endpoint URL** and **Bearer Token**.
4. Run the included end-to-end verification script from your PC (Python 3 stdlib only):
   ```bash
   python3 scripts/test_mcp.py --url http://<PHONE_WIFI_IP>:8765/mcp --token <YOUR_TOKEN>
   ```
   This tests authentication, tool discovery (including dynamic mod tools), batch low-poly modeling, Edit Mode inset/extrude, Lava material + Smoke emitter mod tools, viewport screenshot (`test_output.png`), and `.glb` export.

---

## Creating & Importing Custom Mods

1. Read the complete developer guide in [`docs/MODDING_GUIDE.md`](docs/MODDING_GUIDE.md).
2. Start from [`mod-templates/starter-mod/`](mod-templates/starter-mod/).
3. Validate and package your mod into `.pblendmod`:
   ```bash
   python3 scripts/pack_mod.py mod-templates/starter-mod
   ```
4. Import the `.pblendmod` file directly inside **MeshForge → Mods → Import .pblendmod / .zip**.
