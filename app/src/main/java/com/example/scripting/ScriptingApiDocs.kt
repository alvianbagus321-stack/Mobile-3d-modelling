package com.example.scripting

data class ScriptTemplateInfo(
    val id: String,
    val name: String,
    val description: String,
    val code: String
)

object ScriptingApiDocs {

    val BUILTIN_TEMPLATES: List<ScriptTemplateInfo> = listOf(
        ScriptTemplateInfo(
            id = "campfire_sparks",
            name = "Campfire & Sparks",
            description = "Procedural wooden logs, stone ring, flickering embers, fire, smoke & bouncing sparks.",
            code = """
// Campfire & Sparks — Procedural logs, glowing embers, fire, smoke & sparks
const logCount = 6;
for (let i = 0; i < logCount; i++) {
  const angle = (i / logCount) * Math.PI * 2;
  const log = studio.mesh.addCylinder({
    name: `CampfireLog_${'$'}{i + 1}`,
    position: [Math.cos(angle) * 0.45, 0.16, Math.sin(angle) * 0.45],
    rotation: [Math.sin(angle) * 68, (angle * 180) / Math.PI, Math.cos(angle) * 68],
    scale: [0.22, 1.15, 0.22],
    color: '#5C3A21'
  });
  studio.material.setPBR(log.id, { color: '#5C3A21', roughness: 0.9, metallic: 0.0 });
}

for (let i = 0; i < 8; i++) {
  const a = (i / 8) * Math.PI * 2;
  const rock = studio.mesh.addSphere({
    name: `FireStone_${'$'}{i + 1}`,
    position: [Math.cos(a) * 0.92, 0.14, Math.sin(a) * 0.92],
    scale: [0.32, 0.22, 0.28],
    color: '#565D69'
  });
  studio.material.setPBR(rock.id, { color: '#565D69', roughness: 0.85, metallic: 0.05 });
}

const ember = studio.mesh.addSphere({
  name: 'GlowingEmber',
  position: [0, 0.18, 0],
  scale: [0.55, 0.18, 0.55],
  color: '#FF5500'
});
studio.material.setPBR(ember.id, {
  color: '#FF4400',
  emissive: '#FF6600',
  emissiveIntensity: 2.4,
  roughness: 0.7
});

const fire = studio.particle.fromPreset('fire', {
  name: 'CampfireFlames',
  position: [0, 0.24, 0],
  rate: 110,
  maxParticles: 340
});

const smoke = studio.particle.fromPreset('smoke', {
  name: 'CampfireSmoke',
  position: [0, 1.05, 0],
  rate: 22,
  maxParticles: 160
});

const sparks = studio.particle.fromPreset('sparks', {
  name: 'CampfireSparks',
  position: [0, 0.32, 0],
  rate: 38,
  speed: [2.2, 4.8],
  spreadAngle: 42
});

studio.onUpdate((dt, elapsed) => {
  const flicker = 1.9 + Math.sin(elapsed * 11.0) * 0.45 + Math.cos(elapsed * 17.0) * 0.25;
  studio.material.setPBR(ember.id, { emissive: '#FF5500', emissiveIntensity: flicker });
});

studio.log('Campfire ready with', fire.id, smoke.id, sparks.id);
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "orbital_magic_vortex",
            name = "Orbital Magic Vortex",
            description = "Levitating arcane crystal encircled by orbiting mana orbs and swirling magic aura.",
            code = """
// Orbital Magic Vortex — Levitating crystal + orbiting glowing rings & magic aura
const crystal = studio.mesh.addCone({
  name: 'ArcaneCrystal',
  position: [0, 1.5, 0],
  scale: [0.65, 1.35, 0.65],
  color: '#38BDF8'
});
studio.material.setPBR(crystal.id, {
  color: '#38BDF8',
  emissive: '#6366F1',
  emissiveIntensity: 1.6,
  roughness: 0.15,
  metallic: 0.4
});

const ringA = studio.mesh.addTorus({
  name: 'RuneRing_A',
  position: [0, 1.5, 0],
  scale: [1.75, 0.45, 1.75],
  color: '#C084FC'
});
studio.material.setPBR(ringA.id, {
  color: '#C084FC',
  emissive: '#A855F7',
  emissiveIntensity: 1.8,
  roughness: 0.2,
  metallic: 0.8
});

const orbCount = 5;
const orbs = [];
for (let i = 0; i < orbCount; i++) {
  const orb = studio.mesh.addSphere({
    name: `ManaOrb_${'$'}{i + 1}`,
    position: [1.4, 1.5, 0],
    scale: [0.22, 0.22, 0.22],
    color: '#67E8F9'
  });
  studio.material.setPBR(orb.id, {
    color: '#67E8F9',
    emissive: '#38BDF8',
    emissiveIntensity: 2.2
  });
  orbs.push(orb);
}

const aura = studio.particle.fromPreset('magic_aura', {
  name: 'VortexAura',
  position: [0, 0.55, 0],
  shapeRadius: 1.25,
  rate: 95,
  turbulence: { strength: 2.2, frequency: 1.6 }
});

studio.onUpdate((dt, elapsed) => {
  const bob = 1.55 + Math.sin(elapsed * 2.2) * 0.22;
  studio.mesh.transform(crystal.id, {
    position: [0, bob, 0],
    rotation: [0, elapsed * 55, 0]
  });
  studio.mesh.transform(ringA.id, {
    position: [0, bob, 0],
    rotation: [Math.sin(elapsed * 1.4) * 28, elapsed * -85, Math.cos(elapsed * 1.1) * 22]
  });
  for (let i = 0; i < orbs.length; i++) {
    const a = elapsed * 1.7 + (i / orbs.length) * Math.PI * 2;
    studio.mesh.transform(orbs[i].id, {
      position: [Math.cos(a) * 1.55, bob + Math.sin(elapsed * 3 + i) * 0.35, Math.sin(a) * 1.55]
    });
  }
});

studio.log('Orbital Magic Vortex active:', aura.id);
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "procedural_spiral_staircase",
            name = "Procedural Spiral Staircase",
            description = "24-step architectural spiral staircase with a central pillar and glowing crown.",
            code = """
// Procedural Spiral Staircase — Central pillar + 24 cantilevered steps + glowing beacon
const steps = 24;
const radius = 1.65;
const stepRise = 0.24;
const totalHeight = steps * stepRise;

const pillar = studio.mesh.addCylinder({
  name: 'CentralPillar',
  position: [0, totalHeight * 0.5, 0],
  scale: [0.48, totalHeight / 1.2 + 0.5, 0.48],
  color: '#64748B'
});
studio.material.setPBR(pillar.id, { color: '#64748B', roughness: 0.45, metallic: 0.55 });

for (let i = 0; i < steps; i++) {
  const theta = i * 0.36;
  const y = 0.12 + i * stepRise;
  const x = Math.cos(theta) * (radius * 0.58);
  const z = Math.sin(theta) * (radius * 0.58);
  const step = studio.mesh.addCube({
    name: `Step_${'$'}{String(i + 1).padStart(2, '0')}`,
    position: [x, y, z],
    rotation: [0, (-theta * 180) / Math.PI, 0],
    scale: [1.35, 0.1, 0.52],
    color: i % 2 === 0 ? '#D97706' : '#B45309'
  });
  studio.material.setPBR(step.id, {
    color: i % 2 === 0 ? '#C98A4B' : '#A86E38',
    roughness: 0.62,
    metallic: 0.08
  });
}

const beacon = studio.particle.fromPreset('magic_aura', {
  name: 'CrownSparkles',
  position: [0, totalHeight + 0.35, 0],
  shape: 'ring',
  shapeRadius: 0.6,
  rate: 45,
  colorOverLife: ['#fff7cc', '#fbbf24', '#f97316']
});

studio.log(`Generated ${'$'}{steps}-step spiral staircase (height ${'$'}{totalHeight.toFixed(1)}m)`);
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "floating_wave_grid",
            name = "Floating Wave Grid",
            description = "Animated 6x6 kinetic sculpture of cubes rippling in a smooth 3D sine wave.",
            code = """
// Floating Wave Grid — 6x6 kinetic wave cubes animated via studio.onUpdate
const gridSize = 6;
const spacing = 0.85;
const offset = ((gridSize - 1) * spacing) * 0.5;
const tiles = [];

for (let gx = 0; gx < gridSize; gx++) {
  for (let gz = 0; gz < gridSize; gz++) {
    const x = gx * spacing - offset;
    const z = gz * spacing - offset;
    const hueRatio = (gx + gz) / (gridSize * 2);
    const color = hueRatio < 0.33 ? '#38BDF8' : hueRatio < 0.66 ? '#818CF8' : '#F472B6';
    const tile = studio.mesh.addCube({
      name: `WaveTile_${'$'}{gx}_${'$'}{gz}`,
      position: [x, 0.5, z],
      scale: [0.62, 0.38, 0.62],
      color
    });
    studio.material.setPBR(tile.id, { color, roughness: 0.25, metallic: 0.5 });
    tiles.push({ id: tile.id, x, z, dist: Math.hypot(x, z) });
  }
}

studio.onUpdate((dt, elapsed) => {
  for (let i = 0; i < tiles.length; i++) {
    const t = tiles[i];
    const wave = Math.sin(t.dist * 1.65 - elapsed * 3.4);
    const y = 0.65 + wave * 0.48;
    const sy = 0.35 + (wave + 1) * 0.36;
    studio.mesh.transform(t.id, {
      position: [t.x, y, t.z],
      scale: [0.62, sy, 0.62]
    });
  }
});

studio.log('Floating Wave Grid running with', tiles.length, 'tiles');
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "fireworks_launcher",
            name = "Fireworks Launcher",
            description = "Timed fireworks mortar launching colorful radial explosion bursts and sparks.",
            code = """
// Fireworks Launcher — Timed colorful bursts & golden trailing sparks
const mortar = studio.mesh.addCylinder({
  name: 'FireworkMortar',
  position: [0, 0.45, 0],
  scale: [0.36, 0.75, 0.36],
  color: '#334155'
});
studio.material.setPBR(mortar.id, { color: '#334155', roughness: 0.35, metallic: 0.75 });

const palettes = [
  ['#ffffff', '#ffbe0b', '#fb5607', '#ff006e'],
  ['#ffffff', '#67e8f9', '#3b82f6', '#8b5cf6'],
  ['#ffffff', '#a3e635', '#22c55e', '#14b8a6'],
  ['#ffffff', '#f9a8d4', '#ec4899', '#9333ea']
];

const burstEmitter = studio.particle.fromPreset('explosion_burst', {
  name: 'SkyFireworkBurst',
  position: [0, 3.4, 0],
  mode: 'burst',
  loop: false,
  burstCount: 200,
  maxParticles: 600,
  speed: [2.4, 6.2],
  gravity: [0, -3.4, 0],
  drag: 1.45,
  colorOverLife: palettes[0]
});

const launchSpark = studio.particle.fromPreset('sparks', {
  name: 'MortarSparks',
  position: [0, 0.88, 0],
  mode: 'burst',
  loop: false,
  rate: 0,
  burstCount: 35,
  speed: [2.8, 5.2],
  spreadAngle: 18
});

let timer = 0;
let shot = 0;
studio.onUpdate((dt) => {
  timer += dt;
  if (timer >= 1.85) {
    timer = 0;
    shot += 1;
    const x = (Math.random() - 0.5) * 3.6;
    const y = 2.8 + Math.random() * 1.8;
    const z = (Math.random() - 0.5) * 3.6;
    studio.mesh.transform(burstEmitter.id, { position: [x, y, z] });
    burstEmitter.setConfig({ colorOverLife: palettes[shot % palettes.length] });
    burstEmitter.burst(180);
    launchSpark.burst(28);
    studio.log(`Firework #${'$'}{shot} detonated at (${'$'}{x.toFixed(1)}, ${'$'}{y.toFixed(1)}, ${'$'}{z.toFixed(1)})`);
  }
});

studio.log('Fireworks Launcher armed!');
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "pouring_water_into_glass",
            name = "Pouring Water Into Glass",
            description = "Hollow glass cup effector, fluid domain, and inflow faucet pouring real 3D PBF water.",
            code = """
// Pouring Water Into Glass — Real 3D PBF liquid poured into a hollow cup
studio.scene.clear();

const setup = studio.fluid.quickSetup({
  preset: 'water',
  maxParticles: 650,
  renderMode: 'smooth_surface'
});

studio.physics.setGravity([0, -9.81, 0]);
studio.physics.play();
studio.log('Pouring Water Into Glass running!', setup);
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "water_splash_floating_cubes",
            name = "Water Splash & Floating Cubes",
            description = "Pool of 3D liquid inside a basin with buoyant wooden cubes splashing and floating dynamically.",
            code = """
// Water Splash & Floating Cubes — Two-way Rigid Body <-> 3D Fluid buoyancy coupling
studio.scene.clear();

const domain = studio.fluid.createDomain({
  name: 'PoolDomain',
  position: [0, 1.4, 0],
  scale: [3.4, 2.8, 3.4],
  preset: 'water',
  maxParticles: 650,
  renderMode: 'smooth_surface'
});

const walls = [
  { name: 'BasinFloor', pos: [0, 0.08, 0], scale: [2.8, 0.16, 2.8] },
  { name: 'BasinWallN', pos: [0, 0.65, -1.32], scale: [2.8, 1.15, 0.16] },
  { name: 'BasinWallS', pos: [0, 0.65, 1.32], scale: [2.8, 1.15, 0.16] },
  { name: 'BasinWallW', pos: [-1.32, 0.65, 0], scale: [0.16, 1.15, 2.6] },
  { name: 'BasinWallE', pos: [1.32, 0.65, 0], scale: [0.16, 1.15, 2.6] }
];
for (const w of walls) {
  const m = studio.mesh.addCube({ name: w.name, position: w.pos, scale: w.scale, color: '#475569' });
  studio.material.setPBR(m.id, { color: '#64748B', roughness: 0.3, metallic: 0.2, opacity: 0.55, transparent: true });
  studio.physics.addRigidBody(m.id, { bodyType: 'static', materialPreset: 'stone_concrete' });
  studio.fluid.setEffector(m.id, { isHollow: false, friction: 0.08, bounciness: 0.1 });
}

const waterBlock = studio.mesh.addCube({
  name: 'PoolWaterVolume',
  position: [0, 0.58, 0],
  scale: [2.1, 0.72, 2.1],
  color: '#0EA5E9'
});
studio.fluid.addLiquidVolume(waterBlock.id, { domainId: domain.id, spacing: 0.15 });

const dropOffsets = [[-0.42, 1.9, -0.2], [0.45, 2.35, 0.22], [0.0, 2.75, -0.1]];
for (let i = 0; i < dropOffsets.length; i++) {
  const cube = studio.mesh.addCube({
    name: `FloatingWood_${'$'}{i + 1}`,
    position: dropOffsets[i],
    rotation: [15 * i, 28 * i, 10 * i],
    scale: [0.44, 0.44, 0.44],
    color: '#B45309'
  });
  studio.material.setPBR(cube.id, { color: '#C98A4B', roughness: 0.68, metallic: 0.0 });
  studio.physics.addRigidBody(cube.id, {
    bodyType: 'dynamic',
    materialPreset: 'wood',
    mass: 0.65,
    buoyancy: 1.85
  });
}

studio.physics.setGravity([0, -9.81, 0]);
studio.physics.play();
studio.log('Water Splash & Floating Cubes active!');
""".trimIndent()
        ),
        ScriptTemplateInfo(
            id = "destructible_tower_explosion",
            name = "Destructible Tower Explosion",
            description = "Stacked rigid-body wooden tower detonated by an explosion shockwave and sparks.",
            code = """
// Destructible Tower Explosion — Stacked physics blocks + shockwave blast + sparks
studio.scene.clear();

const layers = 6;
const blockH = 0.36;
const blocks = [];
for (let layer = 0; layer < layers; layer++) {
  const even = layer % 2 === 0;
  const y = blockH * 0.5 + layer * blockH + 0.02;
  for (let i = -1; i <= 1; i++) {
    const offset = i * 0.42;
    const pos = even ? [offset, y, 0] : [0, y, offset];
    const scale = even ? [0.36, blockH, 1.24] : [1.24, blockH, 0.36];
    const block = studio.mesh.addCube({
      name: `TowerBlock_${'$'}{layer}_${'$'}{i + 1}`,
      position: pos,
      scale,
      color: even ? '#D97706' : '#B45309'
    });
    studio.material.setPBR(block.id, {
      color: even ? '#D97706' : '#9A6324',
      roughness: 0.72,
      metallic: 0.05
    });
    studio.physics.addRigidBody(block.id, {
      bodyType: 'dynamic',
      colliderShape: 'box',
      materialPreset: 'wood',
      mass: 1.0
    });
    blocks.push(block);
  }
}

const blastSparks = studio.particle.fromPreset('explosion_burst', {
  name: 'BlastSparks',
  position: [0, 0.9, 0],
  mode: 'burst',
  loop: false,
  burstCount: 160,
  rate: 0
});

studio.physics.setGravity([0, -9.81, 0]);
studio.physics.play();

let detonated = false;
studio.onUpdate((dt, elapsed) => {
  if (!detonated && elapsed >= 1.25) {
    detonated = true;
    const hit = studio.physics.explode([0.15, 0.85, 0.1], 4.2, 26.0, 0.85);
    blastSparks.burst(180);
    studio.log('BOOM! Detonated tower:', hit);
  }
});

studio.log(`Tower built (${'$'}{blocks.length} blocks). Detonating in 1.25s...`);
""".trimIndent()
        )
    )

    val MARKDOWN: String = """
# MeshForge In-App Scripting API & Particle System Reference

MeshForge executes JavaScript scripts directly inside its 60 FPS Three.js WebView engine with automatic resource tracking, anti-leak disposal, and full access to procedural modeling and GPU Particle Emitters.

---

## 1. Execution Lifecycle & Anti-Leak Rules
- Every execution is identified by a `scriptId` (default `"mcp_temp_script"` via MCP or `"default_script"` in UI).
- All 3D meshes, `ParticleEmitter` objects, custom `ShaderMaterial`s, and `studio.onUpdate` callbacks created during a run are automatically tracked under that `scriptId`.
- Re-running with `replace_previous: true` (default) or calling `manage_scripts(action="stop" | "stop_all")` automatically cancels previous `onUpdate` loops and removes + `.dispose()`s all objects created by the prior run.
- Any runtime exception inside `studio.onUpdate` automatically halts that script's loop and reports the error + line number to the console.

---

## 2. `studio` SDK Reference

### `studio.THREE`
Direct reference to the local Three.js module (`THREE.Vector3`, `THREE.Color`, `THREE.ShaderMaterial`, `THREE.Group`, etc.).

### `studio.scene`
- `studio.scene.getAll()` → Array of scene object summaries (`id`, `name`, `type`, `position`, `rotation`, `scale`, `parentId`, `visible`, `object3d`).
- `studio.scene.getById(id)` → Scene object summary or `null`.
- `studio.scene.getByName(name)` → First matching scene object summary or `null`.
- `studio.scene.getSelected()` → Array of currently selected objects.
- `studio.scene.addObject(threeObj, name)` → Registers a custom `THREE.Object3D` / `THREE.Mesh` into the scene & Outliner (auto-tracked for cleanup).
- `studio.scene.remove(id)` → Deletes & disposes an object by ID.
- `studio.scene.clear()` → Clears all objects from the scene.

### `studio.mesh`
All primitive helpers accept `{ name, position: [x,y,z], rotation: [degX,degY,degZ], scale: [x,y,z], color, segmentsA, segmentsB }` and return `{ id, name, object3d }`:
- `studio.mesh.addCube(opts)`
- `studio.mesh.addSphere(opts)`
- `studio.mesh.addCylinder(opts)`
- `studio.mesh.addCone(opts)`
- `studio.mesh.addTorus(opts)`
- `studio.mesh.addPlane(opts)`
- `studio.mesh.createCustom({ vertices: [[x,y,z], ...], faces: [[i0,i1,i2,...], ...], name, position, rotation, scale, color })`
- `studio.mesh.transform(id, { position, rotation, scale, mode })` (`mode`: `"absolute"` | `"relative"`)

### `studio.material`
- `studio.material.setPBR(id, { color, roughness, metallic, emissive, emissiveIntensity, opacity, transparent })`
- `studio.material.createShader({ vertexShader, fragmentShader, uniforms, transparent, blending, side })` → Returns a tracked `THREE.ShaderMaterial`.

### `studio.particle` (First-Class GPU Particle Emitters)
- `studio.particle.create(config)` → Creates a `ParticleEmitter` object in the scene (selectable in Outliner & movable with Gizmo) and returns a handle:
  - `emitter.id`, `emitter.name`, `emitter.object3d`
  - `emitter.getConfig()`
  - `emitter.setConfig(partialConfig)`
  - `emitter.burst(count)`
  - `emitter.attachTo(targetObjectId)` (parents emitter to another mesh; pass `null` to unparent)
  - `emitter.play()` / `emitter.pause()` / `emitter.reset()` / `emitter.remove()`
- `studio.particle.fromPreset(presetName, overrides)` → Spawns one of the 7 built-in presets with optional overrides.

#### Built-in Particle Presets
`fire`, `smoke`, `sparks`, `magic_aura`, `explosion_burst`, `snow_rain`, `confetti`

#### Procedural Offline Sprites (`sprite`)
`soft_glow`, `spark`, `smoke_puff`, `ring`, `star`, `square`, `raindrop`

#### Emitter Shapes (`shape`)
`point`, `sphere`, `box`, `cone`, `ring`, `mesh_surface` (emits from triangles of parent mesh!)

#### Full `config` Fields
- **Emission:** `mode` (`"continuous"` | `"burst"`), `rate` (particles/sec), `burstCount`, `loop`, `loopInterval`, `playing`, `maxParticles` (default `300`, max `2000`)
- **Shape:** `shape`, `shapeRadius`, `shapeSize: [x,y,z]`
- **Physics:** `lifetime: [min,max]`, `speed: [min,max]`, `direction: [x,y,z]`, `spreadAngle` (degrees 0–180), `gravity: [x,y,z]`, `drag`, `turbulence: { strength, frequency }`, `worldSpace` (boolean), `floorCollision: { enabled, floorY, bounciness }`
- **Visual Over Life:** `sizeOverLife: [start, mid, end]`, `colorOverLife: ["#hex1", "#hex2", "#hex3"]`, `opacityOverLife: [start, mid, end]`, `rotationSpeed`, `blending` (`"additive"` | `"normal"`)

### `studio.physics` (Unified 3D Physics Engine — cannon-es + Verlet Cloth)
- `studio.physics.setGravity([x, y, z])` — Sets world gravity (e.g. `[0, -9.81, 0]`, `[0, -1.62, 0]`, `[0, 0, 0]`).
- `studio.physics.play()` / `pause()` / `reset()` / `step(frames = 1)`
- `studio.physics.addRigidBody(objectId, { bodyType, colliderShape, materialPreset, mass, friction, restitution, buoyancy, isTrigger, collisionLayer, linearLock, angularLock })`
  - `bodyType`: `"dynamic"` | `"static"` | `"kinematic"`
  - `colliderShape`: `"auto"` | `"box"` | `"sphere"` | `"cylinder"` | `"capsule"` | `"compound_box"` | `"convex_hull"` | `"trimesh"` (static only; auto-falls back safely on dynamic)
  - `materialPreset`: `"wood"` | `"metal"` | `"rubber_ball"` | `"ice"` | `"stone_concrete"`
- `studio.physics.addConstraint({ type, bodyAId, bodyBId, pivotA, pivotB, axisA, axisB, stiffness, damping, restLength, breakForce, motorSpeed })` (`type`: `"hinge"` | `"point_to_point"` | `"spring"` | `"lock"`)
- `studio.physics.applyImpulse(objectId, [x,y,z])` / `applyTorque(objectId, [x,y,z])`
- `studio.physics.explode(position, radius, strength, upwardLift)` — Blasts Rigid Bodies, Cloth, and 3D Fluid simultaneously!
- `studio.physics.raycast(origin, direction, maxDistance)`
- `studio.physics.onCollisionEnter(objectIdOrCb, callback)` / `onTriggerEnter(objectIdOrCb, callback)` (auto-cleaned when script stops/re-runs)
- `studio.physics.diagnose()` — Runs full anti-bug scene diagnostic check.
- `studio.physics.bake({ startFrame, endFrame, bakeRigidBodies, bakeFluid })` — Bakes physics keyframes & fluid particle cache to Timeline.

### `studio.fluid` (Real 3D Position-Based Fluids + Marching Cubes Surface)
- `studio.fluid.createDomain({ name, position, scale, preset, maxParticles, renderMode, viscosity, surfaceTension })`
  - Presets: `"water"`, `"honey_syrup"`, `"molten_lava"`, `"slime_gel"`, `"milk_paint"`, `"blood_oil"`
  - Render Modes: `"smooth_surface"` (Marching Cubes mesh, default), `"metaball_droplets"`, `"debug_particles"`
- `studio.fluid.addInflow({ name, position, scale, flowRate, flowVelocity, startFrame, endFrame, domainId })`
- `studio.fluid.addLiquidVolume(objectId, { domainId, spacing, hideSourceMesh })` — Fills any 3D mesh interior with real fluid particles!
- `studio.fluid.setEffector(objectId, { hollowExact, surfaceThickness, friction, bounciness })` — Exact triangle-mesh collision for hollow cups/bowls!
- `studio.fluid.addOutflow({ name, position, scale, domainId })` — Drain/sink volume.
- `studio.fluid.setPreset(presetName, domainId?)` / `setRenderMode(mode, domainId?)`
- `studio.fluid.freezeToMesh(domainId?, name?)` — Freezes the current 3D liquid surface into an editable, exportable (`glb`/`obj`/`stl`) mesh!
- `studio.fluid.quickSetup({ preset, maxParticles, renderMode })` — 1-click Domain + Hollow Cup Effector + Faucet Inflow.

### `studio.onUpdate(callback)`
Registers a per-frame simulation/animation callback:
```js
studio.onUpdate((dt, elapsedTime) => {
  // dt is clamped delta time in seconds; elapsedTime is total seconds since run
});
```

### `studio.command(cmd, payload)`
Dispatches any internal `SceneCommandBus` command directly (e.g., `studio.command('camera.setPreset', { preset: 'front' })`).

### `studio.log(...args)` / `studio.warn(...args)` / `studio.error(...args)`
Captures structured logs, streams them live to the Android Script Console, and returns them in the MCP `run_script` response. (`console.log`/`warn`/`error` are also captured.)

---

## 3. Complete Example: Torch with Custom Flame & Animated Flicker
```js
const handle = studio.mesh.addCylinder({
  name: 'TorchHandle',
  position: [0, 0.75, 0],
  scale: [0.18, 1.3, 0.18],
  color: '#6B4226'
});
studio.material.setPBR(handle.id, { color: '#6B4226', roughness: 0.85, metallic: 0.05 });

const flame = studio.particle.create({
  name: 'TorchFlame',
  position: [0, 1.55, 0],
  sprite: 'soft_glow',
  mode: 'continuous',
  rate: 90,
  maxParticles: 320,
  shape: 'cone',
  shapeRadius: 0.16,
  lifetime: [0.45, 0.95],
  speed: [1.0, 2.2],
  direction: [0, 1, 0],
  spreadAngle: 18,
  gravity: [0, 1.5, 0],
  turbulence: { strength: 1.2, frequency: 2.2 },
  sizeOverLife: [0.35, 0.65, 0.1],
  colorOverLife: ['#ffffff', '#ffbb33', '#ff2200'],
  opacityOverLife: [0.2, 0.95, 0.0],
  blending: 'additive'
});
flame.attachTo(handle.id);

studio.onUpdate((dt, elapsed) => {
  const sway = Math.sin(elapsed * 2.5) * 6;
  studio.mesh.transform(handle.id, { rotation: [0, 0, sway] });
});

studio.log('Torch ready:', handle.id, flame.id);
```
""".trimIndent()
}
