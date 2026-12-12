import * as THREE from 'three';
import { EditableMesh } from './editableMesh.js';
import { PARTICLE_PRESETS } from './particle_system.js';
import { disposeMaterialDeep } from './mod_runtime.js';

export const SCRIPT_TEMPLATES = [
  {
    id: 'campfire_sparks',
    name: 'Campfire & Sparks',
    description: 'Builds a ringed wooden campfire with fire, rising smoke, and bouncing sparks.',
    code: `// Campfire & Sparks — Procedural logs, glowing embers, fire, smoke & sparks
const logCount = 6;
for (let i = 0; i < logCount; i++) {
  const angle = (i / logCount) * Math.PI * 2;
  const log = studio.mesh.addCylinder({
    name: \`CampfireLog_\${i + 1}\`,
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
    name: \`FireStone_\${i + 1}\`,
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
`
  },
  {
    id: 'orbital_magic_vortex',
    name: 'Orbital Magic Vortex',
    description: 'Levitating arcane crystal encircled by orbiting runes and swirling magic aura.',
    code: `// Orbital Magic Vortex — Levitating crystal + orbiting glowing rings & magic aura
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
    name: \`ManaOrb_\${i + 1}\`,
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
`
  },
  {
    id: 'procedural_spiral_staircase',
    name: 'Procedural Spiral Staircase',
    description: 'Generates a 24-step architectural spiral staircase with a central column and lantern.',
    code: `// Procedural Spiral Staircase — Central pillar + 24 cantilevered steps + glowing beacon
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
    name: \`Step_\${String(i + 1).padStart(2, '0')}\`,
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

studio.log(\`Generated \${steps}-step spiral staircase (height \${totalHeight.toFixed(1)}m)\`);
`
  },
  {
    id: 'floating_wave_grid',
    name: 'Floating Wave Grid',
    description: 'Animated 6x6 kinetic sculpture of cubes rippling in a smooth 3D sine wave.',
    code: `// Floating Wave Grid — 6x6 kinetic wave cubes animated via studio.onUpdate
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
      name: \`WaveTile_\${gx}_\${gz}\`,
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
`
  },
  {
    id: 'fireworks_launcher',
    name: 'Fireworks Launcher',
    description: 'Timed fireworks mortar that launches colorful radial explosion bursts and sparks.',
    code: `// Fireworks Launcher — Timed colorful bursts & golden trailing sparks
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
    studio.log(\`Firework #\${shot} detonated at (\${x.toFixed(1)}, \${y.toFixed(1)}, \${z.toFixed(1)})\`);
  }
});

studio.log('Fireworks Launcher armed!');
`
  },
  {
    id: 'pouring_water_into_glass',
    name: 'Pouring Water Into Glass',
    description: 'Builds a hollow glass cup effector, fluid domain, and inflow faucet pouring real 3D PBF water.',
    code: `// Pouring Water Into Glass — Real 3D PBF liquid poured into a hollow cup
studio.scene.clear();

const setup = studio.fluid.quickSetup({
  preset: 'water',
  maxParticles: 650,
  renderMode: 'smooth_surface'
});

studio.physics.setGravity([0, -9.81, 0]);
studio.physics.play();
studio.log('Pouring Water Into Glass running!', setup);
`
  },
  {
    id: 'water_splash_floating_cubes',
    name: 'Water Splash & Floating Cubes',
    description: 'Pool of 3D liquid inside a basin with buoyant wooden cubes splashing and floating dynamically.',
    code: `// Water Splash & Floating Cubes — Two-way Rigid Body <-> 3D Fluid buoyancy coupling
studio.scene.clear();

const domain = studio.fluid.createDomain({
  name: 'PoolDomain',
  position: [0, 1.4, 0],
  scale: [3.4, 2.8, 3.4],
  preset: 'water',
  maxParticles: 650,
  renderMode: 'smooth_surface'
});

// Basin walls (static fluid effectors + static rigid bodies)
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

// Convert a block of water inside the basin into a liquid volume
const waterBlock = studio.mesh.addCube({
  name: 'PoolWaterVolume',
  position: [0, 0.58, 0],
  scale: [2.1, 0.72, 2.1],
  color: '#0EA5E9'
});
studio.fluid.addLiquidVolume(waterBlock.id, { domainId: domain.id, spacing: 0.15 });

// Drop buoyant wooden cubes into the water
const dropOffsets = [[-0.42, 1.9, -0.2], [0.45, 2.35, 0.22], [0.0, 2.75, -0.1]];
for (let i = 0; i < dropOffsets.length; i++) {
  const cube = studio.mesh.addCube({
    name: \`FloatingWood_\${i + 1}\`,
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
`
  },
  {
    id: 'destructible_tower_explosion',
    name: 'Destructible Tower Explosion',
    description: 'Builds a stacked Jenga-style rigid-body tower and detonates an explosion shockwave with sparks.',
    code: `// Destructible Tower Explosion — Stacked physics blocks + shockwave blast + sparks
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
      name: \`TowerBlock_\${layer}_\${i + 1}\`,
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

studio.log(\`Tower built (\${blocks.length} blocks). Detonating in 1.25s...\`);
`
  }
];

function parseVec3Arg(raw, fallback = null) {
  if (raw === undefined || raw === null) return fallback;
  if (typeof raw === 'number' && Number.isFinite(raw)) {
    return { x: raw, y: raw, z: raw };
  }
  if (Array.isArray(raw) && raw.length >= 3) {
    return {
      x: Number(raw[0]) || 0,
      y: Number(raw[1]) || 0,
      z: Number(raw[2]) || 0
    };
  }
  if (typeof raw === 'object') {
    return {
      x: Number(raw.x ?? 0) || 0,
      y: Number(raw.y ?? 0) || 0,
      z: Number(raw.z ?? 0) || 0
    };
  }
  return fallback;
}

function formatLogArg(val) {
  if (val === null) return 'null';
  if (val === undefined) return 'undefined';
  if (typeof val === 'string') return val;
  if (typeof val === 'number' || typeof val === 'boolean') return String(val);
  if (val instanceof Error) return val.message || String(val);
  try {
    return JSON.stringify(val);
  } catch {
    return String(val);
  }
}

function extractErrorLine(err) {
  if (!err) return null;
  const stack = String(err.stack || '');
  // Match anonymous Function stack frames like <anonymous>:7:15
  const match = stack.match(/<anonymous>:(\d+):(\d+)/) || stack.match(/Function:(\d+):(\d+)/);
  if (match) {
    // new Function wraps body with 2 header lines in V8/Chromium WebView
    const rawLine = parseInt(match[1], 10);
    return Math.max(1, rawLine - 2);
  }
  return null;
}

export class ScriptRuntime {
  constructor({
    sceneManager,
    particleManager,
    physicsEngine = null,
    fluidEngine = null,
    clothSolver = null,
    executeCommand,
    emitEvent
  }) {
    this.sceneManager = sceneManager;
    this.particleManager = particleManager;
    this.physicsEngine = physicsEngine;
    this.fluidEngine = fluidEngine;
    this.clothSolver = clothSolver;
    this.executeCommand = executeCommand;
    this.emitEvent = emitEvent || (() => {});

    // Map<scriptId, { scriptId, name, createdObjectIds: Set, createdEmitterIds: Set, createdMaterials: Set, customThreeObjects: Set, updateCallbacks: Array, elapsedTime: number, running: boolean, lastError: string|null }>
    this.sessions = new Map();
    // Saved project scripts embedded in .pblend
    this.projectScripts = new Map();
  }

  _emitLog(scriptId, level, message) {
    this.emitEvent('script.log', {
      scriptId,
      level,
      message,
      timestamp: Date.now()
    });
  }

  _emitStateChanged() {
    this.emitEvent('script.stateChanged', this.getStatusSummary());
  }

  _createSession(scriptId, name) {
    return {
      scriptId,
      name: name || scriptId,
      createdObjectIds: new Set(),
      createdEmitterIds: new Set(),
      createdMaterials: new Set(),
      customThreeObjects: new Set(),
      updateCallbacks: [],
      elapsedTime: 0,
      running: false,
      lastError: null
    };
  }

  _cleanupSession(session) {
    if (!session) return;
    session.running = false;
    session.updateCallbacks.length = 0;
    if (this.physicsEngine && typeof this.physicsEngine.removeScriptListeners === 'function') {
      this.physicsEngine.removeScriptListeners(session.scriptId);
    }

    const existingIds = Array.from(session.createdObjectIds).filter((id) =>
      this.sceneManager.records.has(id)
    );
    if (existingIds.length > 0) {
      this.sceneManager.deleteObjects(existingIds);
    }
    session.createdObjectIds.clear();
    session.createdEmitterIds.clear();

    for (const obj of session.customThreeObjects) {
      if (obj.parent) obj.parent.remove(obj);
      obj.traverse((child) => {
        if (child.geometry && typeof child.geometry.dispose === 'function') {
          child.geometry.dispose();
        }
        if (child.material) {
          disposeMaterialDeep(child.material);
        }
      });
    }
    session.customThreeObjects.clear();

    for (const mat of session.createdMaterials) {
      if (mat && typeof mat.dispose === 'function') {
        disposeMaterialDeep(mat);
      }
    }
    session.createdMaterials.clear();
  }

  _buildParticleHandle(session, record) {
    const id = record.id;
    const self = this;
    return {
      id,
      name: record.meta.name,
      object3d: record.object3d,
      getConfig() {
        const rec = self.sceneManager.records.get(id);
        return rec?.meta?.particle ? JSON.parse(JSON.stringify(rec.meta.particle)) : null;
      },
      setConfig(patch = {}) {
        return self.sceneManager.updateParticleEmitter(id, patch);
      },
      burst(count) {
        return self.particleManager ? self.particleManager.triggerBurst(id, count) : 0;
      },
      attachTo(targetObjId) {
        const ok = self.sceneManager.setParent(id, targetObjId || null);
        return ok;
      },
      play() {
        return self.sceneManager.updateParticleEmitter(id, { playing: true });
      },
      pause() {
        return self.sceneManager.updateParticleEmitter(id, { playing: false });
      },
      reset() {
        return self.particleManager ? self.particleManager.resetEmitter(id) : false;
      },
      remove() {
        session.createdObjectIds.delete(id);
        session.createdEmitterIds.delete(id);
        return self.sceneManager.deleteObjects([id]);
      }
    };
  }

  _buildStudioApi(session, runLogs) {
    const self = this;

    const pushLog = (level, args) => {
      const text = args.map(formatLogArg).join(' ');
      runLogs.push({ level, message: text });
      self._emitLog(session.scriptId, level, text);
    };

    const addTrackedPrimitive = (type, opts = {}) => {
      const payload = {
        type,
        name: opts.name || undefined,
        position: parseVec3Arg(opts.position),
        rotationDeg: parseVec3Arg(opts.rotation ?? opts.rotationDeg),
        scale: parseVec3Arg(opts.scale),
        color: opts.color || opts.colorHex || undefined,
        segmentsA: opts.segmentsA ?? opts.segments,
        segmentsB: opts.segmentsB,
        shadeSmooth: opts.shadeSmooth,
        select: Boolean(opts.select)
      };
      const rec = self.sceneManager.addPrimitive(payload);
      session.createdObjectIds.add(rec.id);
      return { id: rec.id, name: rec.meta.name, object3d: rec.object3d };
    };

    const serializeRecSummary = (rec) => {
      if (!rec) return null;
      return {
        id: rec.id,
        name: rec.meta.name,
        type: rec.meta.primitiveType,
        parentId: rec.meta.parentId,
        visible: rec.meta.visible,
        position: [rec.object3d.position.x, rec.object3d.position.y, rec.object3d.position.z],
        rotation: [
          (rec.object3d.rotation.x * 180) / Math.PI,
          (rec.object3d.rotation.y * 180) / Math.PI,
          (rec.object3d.rotation.z * 180) / Math.PI
        ],
        scale: [rec.object3d.scale.x, rec.object3d.scale.y, rec.object3d.scale.z],
        object3d: rec.object3d
      };
    };

    const studio = {
      THREE,
      scene: {
        getAll() {
          return self.sceneManager.orderedIds
            .map((id) => serializeRecSummary(self.sceneManager.records.get(id)))
            .filter(Boolean);
        },
        getById(id) {
          return serializeRecSummary(self.sceneManager.records.get(id));
        },
        getByName(name) {
          const target = String(name || '').trim();
          for (const rec of self.sceneManager.records.values()) {
            if (rec.meta.name === target) return serializeRecSummary(rec);
          }
          return null;
        },
        getSelected() {
          return self.sceneManager.selectedIds
            .map((id) => serializeRecSummary(self.sceneManager.records.get(id)))
            .filter(Boolean);
        },
        addObject(threeObj, name) {
          if (!threeObj || !threeObj.isObject3D) {
            throw new Error('studio.scene.addObject requires a valid THREE.Object3D');
          }
          const id = self.sceneManager.generateUniqueId();
          const finalName = self.sceneManager.generateUniqueName(name || threeObj.name || 'ScriptObject');
          threeObj.name = finalName;
          threeObj.userData.objectId = id;
          threeObj.userData.__scriptId = session.scriptId;

          if (threeObj.isMesh && threeObj.geometry) {
            if (threeObj.material) {
              threeObj.material.userData = {
                ...(threeObj.material.userData || {}),
                __modId: `script:${session.scriptId}`
              };
            }
            let editableMesh = null;
            try {
              editableMesh = EditableMesh.fromBufferGeometry(threeObj.geometry);
            } catch {
              editableMesh = null;
            }
            self.sceneManager.sceneRoot.add(threeObj);
            const rec = {
              id,
              object3d: threeObj,
              editableMesh,
              outlineMesh: null,
              groupHelper: null,
              jointVisual: null,
              lightInstance: null,
              lightVisual: null,
              particleVisual: null,
              particleInstance: null,
              meta: {
                id,
                name: finalName,
                primitiveType: 'imported',
                parentId: null,
                visible: threeObj.visible,
                locked: false,
                showHelper: true,
                color: '#8FA3B8',
                material: {
                  baseColor: '#8FA3B8',
                  roughness: 0.4,
                  metallic: 0.15,
                  emissiveColor: '#000000',
                  emissiveIntensity: 0,
                  opacity: 1,
                  transparent: false
                },
                light: null,
                particle: null,
                shadeSmooth: false,
                segmentsA: 0,
                segmentsB: 0
              }
            };
            self.sceneManager.records.set(id, rec);
            self.sceneManager.orderedIds.push(id);
            session.createdObjectIds.add(id);
            return { id, name: finalName, object3d: threeObj };
          }

          self.sceneManager.sceneRoot.add(threeObj);
          session.customThreeObjects.add(threeObj);
          return { id, name: finalName, object3d: threeObj };
        },
        remove(id) {
          session.createdObjectIds.delete(id);
          session.createdEmitterIds.delete(id);
          return self.sceneManager.deleteObjects([id]);
        },
        clear() {
          const allIds = [...self.sceneManager.orderedIds];
          if (allIds.length > 0) {
            self.sceneManager.deleteObjects(allIds);
          }
          return true;
        }
      },
      mesh: {
        addCube(opts = {}) {
          return addTrackedPrimitive('cube', opts);
        },
        addSphere(opts = {}) {
          return addTrackedPrimitive('uv_sphere', opts);
        },
        addCylinder(opts = {}) {
          return addTrackedPrimitive('cylinder', opts);
        },
        addCone(opts = {}) {
          return addTrackedPrimitive('cone', opts);
        },
        addTorus(opts = {}) {
          return addTrackedPrimitive('torus', opts);
        },
        addPlane(opts = {}) {
          return addTrackedPrimitive('plane', opts);
        },
        createCustom({ vertices = [], faces = [], name = 'CustomMesh', position, rotation, scale, color } = {}) {
          if (!Array.isArray(vertices) || vertices.length < 3 || !Array.isArray(faces) || faces.length < 1) {
            throw new Error('studio.mesh.createCustom requires vertices (min 3) and faces (min 1)');
          }
          const normVerts = vertices.map((v) =>
            Array.isArray(v)
              ? { x: Number(v[0]) || 0, y: Number(v[1]) || 0, z: Number(v[2]) || 0 }
              : { x: Number(v.x) || 0, y: Number(v.y) || 0, z: Number(v.z) || 0 }
          );
          const normFaces = faces
            .map((f) => (Array.isArray(f) ? f.map((idx) => Math.floor(Number(idx))) : []))
            .filter((f) => f.length >= 3);
          const editable = new EditableMesh(normVerts, normFaces, false);
          const rec = self.sceneManager.addPrimitive({
            type: 'imported',
            name,
            editableMesh: editable,
            position: parseVec3Arg(position),
            rotationDeg: parseVec3Arg(rotation),
            scale: parseVec3Arg(scale),
            color: color || '#8FA3B8',
            select: false
          });
          session.createdObjectIds.add(rec.id);
          return { id: rec.id, name: rec.meta.name, object3d: rec.object3d };
        },
        transform(id, { position, rotation, scale, mode = 'absolute' } = {}) {
          return self.sceneManager.setTransform(
            id,
            parseVec3Arg(position),
            parseVec3Arg(rotation),
            parseVec3Arg(scale),
            mode
          );
        }
      },
      material: {
        setPBR(id, opts = {}) {
          const patch = { ...(opts || {}) };
          if (patch.color !== undefined && patch.baseColor === undefined) patch.baseColor = patch.color;
          if (patch.emissive !== undefined && patch.emissiveColor === undefined) {
            patch.emissiveColor = patch.emissive;
            if (patch.emissiveIntensity === undefined) {
              patch.emissiveIntensity = String(patch.emissive).toLowerCase() === '#000000' ? 0.0 : 1.2;
            }
          }
          return self.sceneManager.updateMaterial(id, patch);
        },
        applyPreset(id, preset, overrides = {}) {
          return self.sceneManager.updateMaterial(id, { ...(overrides || {}), preset });
        },
        listPresets(category = 'all') {
          return self.sceneManager.listMaterialPresets(category);
        },
        configureEnvironment(options = {}) {
          return self.sceneManager.configureEnvironment(options || {});
        },
        createShader({ vertexShader, fragmentShader, uniforms = {}, transparent = false, blending = 'normal', side = 'double' } = {}) {
          const mat = new THREE.ShaderMaterial({
            vertexShader:
              vertexShader ||
              `varying vec2 vUv; void main() { vUv = uv; gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0); }`,
            fragmentShader:
              fragmentShader ||
              `varying vec2 vUv; void main() { gl_FragColor = vec4(vUv.x, vUv.y, 0.8, 1.0); }`,
            uniforms,
            transparent: Boolean(transparent),
            blending: blending === 'additive' ? THREE.AdditiveBlending : THREE.NormalBlending,
            side: side === 'front' ? THREE.FrontSide : THREE.DoubleSide
          });
          mat.userData.__modId = `script:${session.scriptId}`;
          session.createdMaterials.add(mat);
          return mat;
        }
      },
      particle: {
        create(config = {}) {
          const pos = parseVec3Arg(config.position);
          const rot = parseVec3Arg(config.rotation ?? config.rotationDeg);
          const scale = parseVec3Arg(config.scale);
          const name = config.name || undefined;
          const attachToId = config.attachTo || config.parentId || null;

          const rec = self.sceneManager.addPrimitive({
            type: 'particle_emitter',
            name,
            position: pos,
            rotationDeg: rot,
            scale,
            particle: config,
            select: Boolean(config.select)
          });
          session.createdObjectIds.add(rec.id);
          session.createdEmitterIds.add(rec.id);
          if (attachToId && self.sceneManager.records.has(attachToId)) {
            self.sceneManager.setParent(rec.id, attachToId);
          }
          return self._buildParticleHandle(session, rec);
        },
        fromPreset(presetName, overrides = {}) {
          const key = String(presetName || 'fire').trim().toLowerCase();
          const preset = PARTICLE_PRESETS[key] || PARTICLE_PRESETS.fire;
          return studio.particle.create({
            ...preset,
            ...(overrides || {}),
            preset: PARTICLE_PRESETS[key] ? key : 'fire'
          });
        }
      },
      physics: {
        setGravity(vec) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          const g = Array.isArray(vec)
            ? vec
            : vec && typeof vec === 'object'
              ? [vec.x ?? 0, vec.y ?? -9.81, vec.z ?? 0]
              : [0, -9.81, 0];
          return self.physicsEngine.configureWorld({ gravity: g });
        },
        play() {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.play();
        },
        pause() {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.pause();
        },
        reset() {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.reset();
        },
        step(frames = 1) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.stepOnce(frames);
        },
        addRigidBody(objectId, opts = {}) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.setRigidBody(objectId, {
            enabled: true,
            ...(opts || {})
          });
        },
        addConstraint(opts = {}) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.addConstraint(opts || {});
        },
        applyImpulse(objectId, vector, worldPoint = null) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.applyForceCommand({
            action: 'apply_impulse',
            objectId,
            vector,
            worldPoint
          });
        },
        applyTorque(objectId, vector) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.applyForceCommand({
            action: 'apply_torque',
            objectId,
            vector
          });
        },
        explode(position = [0, 0, 0], radius = 4.0, strength = 20.0, upwardLift = 0.65) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.applyForceCommand({
            action: 'explosion_blast',
            position,
            radius,
            strength,
            upwardLift
          });
        },
        raycast(origin, direction, maxDistance = 100) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.raycast(origin, direction, maxDistance);
        },
        onCollisionEnter(objectIdOrCb, maybeCb) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          const filterId = typeof objectIdOrCb === 'string' ? objectIdOrCb : null;
          const callback = typeof objectIdOrCb === 'function' ? objectIdOrCb : maybeCb;
          if (typeof callback !== 'function') {
            throw new Error('studio.physics.onCollisionEnter requires a callback function');
          }
          return self.physicsEngine.onCollisionEnter((evt) => {
            if (filterId && evt?.objectA !== filterId && evt?.objectB !== filterId) return;
            try {
              callback(evt);
            } catch (err) {
              pushLog('error', [`onCollisionEnter error: ${err?.message || err}`]);
            }
          }, session.scriptId);
        },
        onTriggerEnter(objectIdOrCb, maybeCb) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          const filterId = typeof objectIdOrCb === 'string' ? objectIdOrCb : null;
          const callback = typeof objectIdOrCb === 'function' ? objectIdOrCb : maybeCb;
          if (typeof callback !== 'function') {
            throw new Error('studio.physics.onTriggerEnter requires a callback function');
          }
          return self.physicsEngine.onTriggerEnter((evt) => {
            if (filterId && evt?.objectA !== filterId && evt?.objectB !== filterId) return;
            try {
              callback(evt);
            } catch (err) {
              pushLog('error', [`onTriggerEnter error: ${err?.message || err}`]);
            }
          }, session.scriptId);
        },
        diagnose() {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.diagnosePhysicsScene();
        },
        bake(opts = {}) {
          if (!self.physicsEngine) throw new Error('Physics engine unavailable');
          return self.physicsEngine.bakePhysicsAndFluid(opts || {});
        }
      },
      fluid: {
        createDomain(opts = {}) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          const res = self.fluidEngine.handleSetupCommand({
            action: 'create_domain',
            ...(opts || {})
          });
          const objId = res?.domain_id || res?.object_id;
          if (objId) session.createdObjectIds.add(objId);
          return { id: objId, name: res?.name, ...res };
        },
        addInflow(opts = {}) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          const res = self.fluidEngine.handleSetupCommand({
            action: 'add_inflow',
            ...(opts || {})
          });
          const objId = res?.inflow_id || res?.object_id;
          if (objId) session.createdObjectIds.add(objId);
          return { id: objId, ...res };
        },
        addLiquidVolume(objectId, opts = {}) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          return self.fluidEngine.handleSetupCommand({
            action: 'add_geometry_volume',
            objectId,
            ...(opts || {})
          });
        },
        setEffector(objectId, opts = {}) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          return self.fluidEngine.handleSetupCommand({
            action: 'set_effector',
            objectId,
            ...(opts || {})
          });
        },
        addOutflow(opts = {}) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          const res = self.fluidEngine.handleSetupCommand({
            action: 'add_outflow',
            ...(opts || {})
          });
          const objId = res?.outflow_id || res?.object_id;
          if (objId) session.createdObjectIds.add(objId);
          return { id: objId, ...res };
        },
        setPreset(presetName, domainId = null) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          return self.fluidEngine.handleSetupCommand({
            action: 'set_preset',
            preset: presetName,
            domainId
          });
        },
        setRenderMode(renderMode, domainId = null) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          return self.fluidEngine.handleSetupCommand({
            action: 'set_render_mode',
            renderMode,
            domainId
          });
        },
        freezeToMesh(domainId = null, name = null) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          const res = self.fluidEngine.handleSetupCommand({
            action: 'freeze_to_mesh',
            domainId,
            name
          });
          const objId = res?.mesh_id || res?.object_id;
          if (objId) session.createdObjectIds.add(objId);
          return res;
        },
        quickSetup(opts = {}) {
          if (!self.fluidEngine) throw new Error('Fluid engine unavailable');
          const res = self.fluidEngine.createQuickLiquidSetup(opts || {});
          if (res?.domain_id) session.createdObjectIds.add(res.domain_id);
          if (res?.effector_id) session.createdObjectIds.add(res.effector_id);
          if (res?.inflow_id) session.createdObjectIds.add(res.inflow_id);
          return res;
        }
      },
      onUpdate(callback) {
        if (typeof callback !== 'function') {
          throw new Error('studio.onUpdate expects a function (dt, elapsedTime) => {}');
        }
        session.updateCallbacks.push(callback);
        session.running = true;
      },
      command(cmd, payload = {}) {
        if (typeof self.executeCommand !== 'function') {
          throw new Error('Command bus is unavailable');
        }
        return self.executeCommand(cmd, payload);
      },
      log(...args) {
        pushLog('log', args);
      },
      warn(...args) {
        pushLog('warn', args);
      },
      error(...args) {
        pushLog('error', args);
      }
    };

    const capturedConsole = {
      log: (...args) => pushLog('log', args),
      info: (...args) => pushLog('log', args),
      warn: (...args) => pushLog('warn', args),
      error: (...args) => pushLog('error', args)
    };

    return { studio, capturedConsole };
  }

  runScript({
    code,
    scriptId = 'default_script',
    name = null,
    replacePrevious = true,
    saveToProject = false,
    autoRunOnLoad = false
  } = {}) {
    const startMs = performance.now();
    const id = String(scriptId || 'default_script').trim() || 'default_script';
    const scriptName = name || id;
    const source = String(code || '');

    if (!source.trim()) {
      return {
        ok: false,
        scriptId: id,
        error: 'Script code is empty',
        errorLine: null,
        logs: [],
        createdObjectIds: [],
        createdEmitterIds: [],
        hasActiveUpdateLoop: false,
        executionTimeMs: 0
      };
    }

    const existing = this.sessions.get(id);
    if (existing) {
      if (replacePrevious !== false) {
        this._cleanupSession(existing);
      } else {
        // Still cancel old update callbacks to prevent stacked loops for same scriptId
        existing.updateCallbacks.length = 0;
        existing.running = false;
      }
    }

    const session = existing && replacePrevious === false
      ? existing
      : this._createSession(id, scriptName);
    session.name = scriptName;
    session.elapsedTime = 0;
    session.lastError = null;
    this.sessions.set(id, session);

    if (saveToProject) {
      this.projectScripts.set(id, {
        id,
        name: scriptName,
        code: source,
        autoRunOnLoad: Boolean(autoRunOnLoad),
        updatedAt: Date.now()
      });
    }

    const runLogs = [];
    const { studio, capturedConsole } = this._buildStudioApi(session, runLogs);

    let ok = true;
    let errorMsg = null;
    let errorLine = null;

    try {
      const runner = new Function('studio', 'THREE', 'console', `"use strict";\n${source}`);
      runner(studio, THREE, capturedConsole);
    } catch (err) {
      ok = false;
      errorLine = extractErrorLine(err);
      const rawMsg = err?.message || String(err);
      errorMsg = errorLine ? `Line ${errorLine}: ${rawMsg}` : rawMsg;
      session.lastError = errorMsg;
      session.running = false;
      session.updateCallbacks.length = 0;
      runLogs.push({ level: 'error', message: errorMsg });
      this._emitLog(id, 'error', errorMsg);
    }

    const executionTimeMs = Math.round((performance.now() - startMs) * 100) / 100;
    this.sceneManager.refreshAllSelectionVisuals();
    this._emitStateChanged();

    return {
      ok,
      scriptId: id,
      name: scriptName,
      error: errorMsg,
      errorLine,
      logs: runLogs,
      createdObjectIds: Array.from(session.createdObjectIds),
      createdEmitterIds: Array.from(session.createdEmitterIds),
      hasActiveUpdateLoop: session.running && session.updateCallbacks.length > 0,
      executionTimeMs
    };
  }

  stopScript(scriptId, removeCreatedObjects = true) {
    const id = String(scriptId || '').trim();
    const session = this.sessions.get(id);
    if (!session) {
      return { stopped: false, scriptId: id, removedCount: 0 };
    }
    const removedCount = removeCreatedObjects ? session.createdObjectIds.size : 0;
    if (removeCreatedObjects) {
      this._cleanupSession(session);
      this.sessions.delete(id);
    } else {
      session.running = false;
      session.updateCallbacks.length = 0;
      if (this.physicsEngine && typeof this.physicsEngine.removeScriptListeners === 'function') {
        this.physicsEngine.removeScriptListeners(session.scriptId);
      }
    }
    this._emitStateChanged();
    return { stopped: true, scriptId: id, removedCount };
  }

  stopAll(removeCreatedObjects = true) {
    const ids = Array.from(this.sessions.keys());
    let totalRemoved = 0;
    for (const id of ids) {
      const res = this.stopScript(id, removeCreatedObjects);
      totalRemoved += res.removedCount;
    }
    this._emitStateChanged();
    return { stoppedIds: ids, stoppedCount: ids.length, removedCount: totalRemoved };
  }

  tick(dt) {
    if (this.sessions.size === 0) return;
    const step = Math.min(Math.max(dt, 0), 0.05);
    if (step <= 0) return;

    for (const session of this.sessions.values()) {
      if (!session.running || session.updateCallbacks.length === 0) continue;
      session.elapsedTime += step;
      for (let i = 0; i < session.updateCallbacks.length; i++) {
        try {
          session.updateCallbacks[i](step, session.elapsedTime);
        } catch (err) {
          const line = extractErrorLine(err);
          const rawMsg = err?.message || String(err);
          const msg = line
            ? `onUpdate Error (Line ${line}): ${rawMsg}`
            : `onUpdate Error: ${rawMsg}`;
          session.lastError = msg;
          session.running = false;
          session.updateCallbacks.length = 0;
          this._emitLog(session.scriptId, 'error', `${msg} — loop auto-stopped`);
          this._emitStateChanged();
          break;
        }
      }
    }
  }

  saveProjectScript({ scriptId, name, code, autoRunOnLoad = false } = {}) {
    const id = String(scriptId || '').trim() || `script_${Date.now()}`;
    const entry = {
      id,
      name: String(name || id).trim() || id,
      code: String(code || ''),
      autoRunOnLoad: Boolean(autoRunOnLoad),
      updatedAt: Date.now()
    };
    this.projectScripts.set(id, entry);
    this._emitStateChanged();
    return entry;
  }

  deleteProjectScript(scriptId) {
    const removed = this.projectScripts.delete(String(scriptId || '').trim());
    this._emitStateChanged();
    return removed;
  }

  getProjectScript(scriptId) {
    return this.projectScripts.get(String(scriptId || '').trim()) || null;
  }

  exportProjectScripts() {
    return Array.from(this.projectScripts.values()).map((s) => ({ ...s }));
  }

  importProjectScripts(list = [], runAutoScripts = true) {
    this.stopAll(false);
    this.projectScripts.clear();
    if (!Array.isArray(list)) return [];
    const autoResults = [];
    for (const item of list) {
      if (!item || typeof item.code !== 'string') continue;
      const entry = {
        id: String(item.id || `script_${Date.now()}`),
        name: String(item.name || item.id || 'Script'),
        code: item.code,
        autoRunOnLoad: Boolean(item.autoRunOnLoad),
        updatedAt: Number(item.updatedAt) || Date.now()
      };
      this.projectScripts.set(entry.id, entry);
      if (runAutoScripts && entry.autoRunOnLoad) {
        autoResults.push(
          this.runScript({
            code: entry.code,
            scriptId: entry.id,
            name: entry.name,
            replacePrevious: true,
            saveToProject: false
          })
        );
      }
    }
    this._emitStateChanged();
    return autoResults;
  }

  getStatusSummary() {
    const activeScripts = [];
    for (const s of this.sessions.values()) {
      activeScripts.push({
        scriptId: s.scriptId,
        name: s.name,
        running: s.running && s.updateCallbacks.length > 0,
        createdObjectCount: s.createdObjectIds.size,
        createdEmitterCount: s.createdEmitterIds.size,
        lastError: s.lastError
      });
    }
    return {
      activeScripts,
      projectScripts: this.exportProjectScripts()
    };
  }
}
