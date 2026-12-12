import * as THREE from 'three';
import { extractMarchingCubes, weldTriangleSoupToEditableData } from './marching_cubes.js';
import { EditableMesh } from './editableMesh.js';

export const FLUID_PRESETS = {
  water: {
    id: 'water',
    label: 'Water',
    color: '#1EA7FF',
    deepColor: '#0A4C8A',
    emissiveColor: '#000000',
    emissiveIntensity: 0.0,
    opacity: 0.78,
    roughness: 0.06,
    viscosity: 0.04,
    surfaceTension: 0.16,
    buoyancyForce: 1.0,
    vorticity: 0.08,
    fresnelPower: 3.0,
    foamEnabled: true,
    density: 1.0
  },
  honey_syrup: {
    id: 'honey_syrup',
    label: 'Honey / Syrup',
    color: '#F59E0B',
    deepColor: '#92400E',
    emissiveColor: '#000000',
    emissiveIntensity: 0.0,
    opacity: 0.90,
    roughness: 0.10,
    viscosity: 0.56,
    surfaceTension: 0.34,
    buoyancyForce: 1.35,
    vorticity: 0.02,
    fresnelPower: 2.6,
    foamEnabled: false,
    density: 1.4
  },
  molten_lava: {
    id: 'molten_lava',
    label: 'Molten Lava',
    color: '#FF4500',
    deepColor: '#7C2D12',
    emissiveColor: '#FF6B1A',
    emissiveIntensity: 1.9,
    opacity: 1.0,
    roughness: 0.35,
    viscosity: 0.44,
    surfaceTension: 0.24,
    buoyancyForce: 1.75,
    vorticity: 0.04,
    fresnelPower: 2.0,
    foamEnabled: false,
    density: 2.2
  },
  slime_gel: {
    id: 'slime_gel',
    label: 'Slime / Gel',
    color: '#4ADE80',
    deepColor: '#15803D',
    emissiveColor: '#16A34A',
    emissiveIntensity: 0.25,
    opacity: 0.86,
    roughness: 0.08,
    viscosity: 0.48,
    surfaceTension: 0.42,
    buoyancyForce: 1.15,
    vorticity: 0.03,
    fresnelPower: 2.8,
    foamEnabled: false,
    density: 1.15
  },
  milk_paint: {
    id: 'milk_paint',
    label: 'Milk / Paint',
    color: '#F8FAFC',
    deepColor: '#CBD5E1',
    emissiveColor: '#000000',
    emissiveIntensity: 0.0,
    opacity: 0.98,
    roughness: 0.22,
    viscosity: 0.20,
    surfaceTension: 0.22,
    buoyancyForce: 1.05,
    vorticity: 0.05,
    fresnelPower: 2.4,
    foamEnabled: false,
    density: 1.05
  },
  blood_oil: {
    id: 'blood_oil',
    label: 'Dark Oil / Crimson',
    color: '#991B1B',
    deepColor: '#2B0606',
    emissiveColor: '#000000',
    emissiveIntensity: 0.0,
    opacity: 0.96,
    roughness: 0.09,
    viscosity: 0.28,
    surfaceTension: 0.20,
    buoyancyForce: 0.9,
    vorticity: 0.04,
    fresnelPower: 3.2,
    foamEnabled: false,
    density: 1.08
  }
};

const VALID_RENDER_MODES = ['smooth_surface', 'metaball_droplets', 'debug_particles'];
const HASH_SIZE = 4096;
const HASH_MASK = HASH_SIZE - 1;
const MAX_MC_VERTICES = 60000;
const MAX_PARTICLE_SPEED = 45.0;

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function hashCell(cx, cy, cz) {
  return ((cx * 73856093) ^ (cy * 19349663) ^ (cz * 83492791)) & HASH_MASK;
}

/**
 * Closest point on triangle ABC to point P (Christer Ericson, Real-Time Collision Detection).
 * Writes result into out[0..2].
 */
function closestPointOnTriangle(px, py, pz, ax, ay, az, bx, by, bz, cx, cy, cz, out) {
  const abx = bx - ax, aby = by - ay, abz = bz - az;
  const acx = cx - ax, acy = cy - ay, acz = cz - az;
  const apx = px - ax, apy = py - ay, apz = pz - az;

  const d1 = abx * apx + aby * apy + abz * apz;
  const d2 = acx * apx + acy * apy + acz * apz;
  if (d1 <= 0 && d2 <= 0) {
    out[0] = ax; out[1] = ay; out[2] = az;
    return;
  }

  const bpx = px - bx, bpy = py - by, bpz = pz - bz;
  const d3 = abx * bpx + aby * bpy + abz * bpz;
  const d4 = acx * bpx + acy * bpy + acz * bpz;
  if (d3 >= 0 && d4 <= d3) {
    out[0] = bx; out[1] = by; out[2] = bz;
    return;
  }

  const vc = d1 * d4 - d3 * d2;
  if (vc <= 0 && d1 >= 0 && d3 <= 0) {
    const v = d1 / (d1 - d3);
    out[0] = ax + v * abx;
    out[1] = ay + v * aby;
    out[2] = az + v * abz;
    return;
  }

  const cpx = px - cx, cpy = py - cy, cpz = pz - cz;
  const d5 = abx * cpx + aby * cpy + abz * cpz;
  const d6 = acx * cpx + acy * cpy + acz * cpz;
  if (d6 >= 0 && d5 <= d6) {
    out[0] = cx; out[1] = cy; out[2] = cz;
    return;
  }

  const vb = d5 * d2 - d1 * d6;
  if (vb <= 0 && d2 >= 0 && d6 <= 0) {
    const w = d2 / (d2 - d6);
    out[0] = ax + w * acx;
    out[1] = ay + w * acy;
    out[2] = az + w * acz;
    return;
  }

  const va = d3 * d6 - d5 * d4;
  if (va <= 0 && (d4 - d3) >= 0 && (d5 - d6) >= 0) {
    const w = (d4 - d3) / ((d4 - d3) + (d5 - d6));
    out[0] = bx + w * (cx - bx);
    out[1] = by + w * (cy - by);
    out[2] = bz + w * (cz - bz);
    return;
  }

  const denom = 1.0 / (va + vb + vc);
  const v = vb * denom;
  const w = vc * denom;
  out[0] = ax + abx * v + acx * w;
  out[1] = ay + aby * v + acy * w;
  out[2] = az + abz * v + acz * w;
}

function createLiquidShaderMaterial(preset) {
  return new THREE.ShaderMaterial({
    uniforms: {
      uColor: { value: new THREE.Color(preset.color) },
      uDeepColor: { value: new THREE.Color(preset.deepColor) },
      uEmissive: { value: new THREE.Color(preset.emissiveColor || '#000000') },
      uEmissiveIntensity: { value: preset.emissiveIntensity || 0.0 },
      uOpacity: { value: preset.opacity },
      uFresnelPower: { value: preset.fresnelPower || 2.8 },
      uRoughness: { value: preset.roughness || 0.08 },
      uLightDir: { value: new THREE.Vector3(0.55, 0.85, 0.45).normalize() }
    },
    vertexShader: `
      varying vec3 vWorldNormal;
      varying vec3 vWorldPos;
      void main() {
        vec4 worldPos = modelMatrix * vec4(position, 1.0);
        vWorldPos = worldPos.xyz;
        vWorldNormal = normalize(mat3(modelMatrix) * normal);
        gl_Position = projectionMatrix * viewMatrix * worldPos;
      }
    `,
    fragmentShader: `
      uniform vec3 uColor;
      uniform vec3 uDeepColor;
      uniform vec3 uEmissive;
      uniform float uEmissiveIntensity;
      uniform float uOpacity;
      uniform float uFresnelPower;
      uniform float uRoughness;
      uniform vec3 uLightDir;
      varying vec3 vWorldNormal;
      varying vec3 vWorldPos;

      void main() {
        vec3 N = normalize(gl_FrontFacing ? vWorldNormal : -vWorldNormal);
        vec3 V = normalize(cameraPosition - vWorldPos);
        vec3 L = normalize(uLightDir);
        vec3 H = normalize(L + V);

        float ndotl = max(dot(N, L), 0.0);
        float ndotv = clamp(dot(N, V), 0.0, 1.0);
        float fresnel = pow(1.0 - ndotv, uFresnelPower);

        // Depth absorption blend + sky reflection
        vec3 baseCol = mix(uDeepColor, uColor, clamp(0.35 + 0.65 * ndotl, 0.0, 1.0));
        vec3 skyTint = vec3(0.86, 0.94, 1.0);
        float specPow = mix(96.0, 14.0, clamp(uRoughness, 0.0, 1.0));
        float spec = pow(max(dot(N, H), 0.0), specPow) * (1.2 - uRoughness * 0.7);
        float rim = fresnel * 0.65;

        // Secondary fill light from below-opposite for studio clarity
        vec3 L2 = normalize(vec3(-0.6, 0.3, -0.5));
        float fill = max(dot(N, L2), 0.0) * 0.25;

        vec3 col = baseCol * (0.45 + 0.65 * ndotl + fill)
                 + skyTint * (spec + rim * 0.55)
                 + uEmissive * uEmissiveIntensity;

        float alpha = clamp(uOpacity + fresnel * (1.0 - uOpacity) * 0.65, 0.15, 1.0);
        gl_FragColor = vec4(col, alpha);
      }
    `,
    transparent: preset.opacity < 0.99,
    depthWrite: true,
    side: THREE.DoubleSide
  });
}

function createDropletMaterial(preset) {
  return new THREE.MeshPhysicalMaterial({
    color: new THREE.Color(preset.color),
    emissive: new THREE.Color(preset.emissiveColor || '#000000'),
    emissiveIntensity: preset.emissiveIntensity || 0.0,
    roughness: clamp(preset.roughness, 0.04, 0.8, 0.08),
    metalness: 0.05,
    clearcoat: 1.0,
    clearcoatRoughness: 0.06,
    transparent: preset.opacity < 0.99,
    opacity: preset.opacity
  });
}

function createFoamPointsMaterial() {
  const size = 64;
  const canvas = typeof OffscreenCanvas !== 'undefined'
    ? new OffscreenCanvas(size, size)
    : document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const grad = ctx.createRadialGradient(size / 2, size / 2, 2, size / 2, size / 2, size / 2);
  grad.addColorStop(0, 'rgba(255,255,255,0.92)');
  grad.addColorStop(0.5, 'rgba(225,245,255,0.45)');
  grad.addColorStop(1, 'rgba(255,255,255,0.0)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, size, size);
  const texture = new THREE.CanvasTexture(canvas);
  texture.needsUpdate = true;

  return new THREE.PointsMaterial({
    map: texture,
    color: '#F0F9FF',
    size: 0.13,
    transparent: true,
    opacity: 0.72,
    depthWrite: false,
    blending: THREE.NormalBlending,
    sizeAttenuation: true
  });
}

/**
 * Triangle-mesh spatial acceleration grid for exact hollow-object collision (cups, bowls, ramps).
 */
class EffectorTriangleGrid {
  constructor(objectId) {
    this.objectId = objectId;
    this.matrixSignature = '';
    this.triCount = 0;
    this.tris = null;     // Float32Array (triCount * 9): ax,ay,az, bx,by,bz, cx,cy,cz
    this.normals = null;  // Float32Array (triCount * 3): nx,ny,nz
    this.minX = 0; this.minY = 0; this.minZ = 0;
    this.maxX = 0; this.maxY = 0; this.maxZ = 0;
    this.nx = 1; this.ny = 1; this.nz = 1;
    this.cellSize = 0.25;
    this.cells = null; // Array<Array<number>>
    this.lastStamp = 0;
  }

  rebuildIfNeeded(mesh, geomVersion = 0) {
    mesh.updateMatrixWorld(true);
    const e = mesh.matrixWorld.elements;
    const sig = `${geomVersion}|${e[0].toFixed(3)},${e[4].toFixed(3)},${e[8].toFixed(3)},${e[12].toFixed(3)},${e[1].toFixed(3)},${e[5].toFixed(3)},${e[9].toFixed(3)},${e[13].toFixed(3)},${e[2].toFixed(3)},${e[6].toFixed(3)},${e[10].toFixed(3)},${e[14].toFixed(3)}`;
    if (sig === this.matrixSignature && this.tris) {
      return;
    }
    this.matrixSignature = sig;

    const geom = mesh.geometry;
    const pos = geom?.attributes?.position;
    if (!pos || pos.count < 3) {
      this.triCount = 0;
      this.tris = null;
      return;
    }

    const index = geom.index;
    const triCount = index ? Math.floor(index.count / 3) : Math.floor(pos.count / 3);
    const tris = new Float32Array(triCount * 9);
    const normals = new Float32Array(triCount * 3);

    const va = new THREE.Vector3();
    const vb = new THREE.Vector3();
    const vc = new THREE.Vector3();
    const ab = new THREE.Vector3();
    const ac = new THREE.Vector3();
    const nrm = new THREE.Vector3();

    let minX = Infinity, minY = Infinity, minZ = Infinity;
    let maxX = -Infinity, maxY = -Infinity, maxZ = -Infinity;

    let validTris = 0;
    for (let t = 0; t < triCount; t++) {
      const i0 = index ? index.getX(t * 3) : t * 3;
      const i1 = index ? index.getX(t * 3 + 1) : t * 3 + 1;
      const i2 = index ? index.getX(t * 3 + 2) : t * 3 + 2;

      va.fromBufferAttribute(pos, i0).applyMatrix4(mesh.matrixWorld);
      vb.fromBufferAttribute(pos, i1).applyMatrix4(mesh.matrixWorld);
      vc.fromBufferAttribute(pos, i2).applyMatrix4(mesh.matrixWorld);

      ab.subVectors(vb, va);
      ac.subVectors(vc, va);
      nrm.crossVectors(ab, ac);
      const len = nrm.length();
      if (len < 1e-8) continue;
      nrm.divideScalar(len);

      const o = validTris * 9;
      tris[o] = va.x; tris[o + 1] = va.y; tris[o + 2] = va.z;
      tris[o + 3] = vb.x; tris[o + 4] = vb.y; tris[o + 5] = vb.z;
      tris[o + 6] = vc.x; tris[o + 7] = vc.y; tris[o + 8] = vc.z;

      const no = validTris * 3;
      normals[no] = nrm.x; normals[no + 1] = nrm.y; normals[no + 2] = nrm.z;

      if (va.x < minX) minX = va.x; if (vb.x < minX) minX = vb.x; if (vc.x < minX) minX = vc.x;
      if (va.y < minY) minY = va.y; if (vb.y < minY) minY = vb.y; if (vc.y < minY) minY = vc.y;
      if (va.z < minZ) minZ = va.z; if (vb.z < minZ) minZ = vb.z; if (vc.z < minZ) minZ = vc.z;
      if (va.x > maxX) maxX = va.x; if (vb.x > maxX) maxX = vb.x; if (vc.x > maxX) maxX = vc.x;
      if (va.y > maxY) maxY = va.y; if (vb.y > maxY) maxY = vb.y; if (vc.y > maxY) maxY = vc.y;
      if (va.z > maxZ) maxZ = va.z; if (vb.z > maxZ) maxZ = vb.z; if (vc.z > maxZ) maxZ = vc.z;

      validTris++;
    }

    this.triCount = validTris;
    this.tris = tris;
    this.normals = normals;
    this.minX = minX; this.minY = minY; this.minZ = minZ;
    this.maxX = maxX; this.maxY = maxY; this.maxZ = maxZ;

    const span = Math.max(maxX - minX, maxY - minY, maxZ - minZ, 0.25);
    const cellSize = Math.max(0.12, span / 10);
    this.cellSize = cellSize;
    this.nx = Math.max(1, Math.min(16, Math.ceil((maxX - minX) / cellSize) + 1));
    this.ny = Math.max(1, Math.min(16, Math.ceil((maxY - minY) / cellSize) + 1));
    this.nz = Math.max(1, Math.min(16, Math.ceil((maxZ - minZ) / cellSize) + 1));

    const totalCells = this.nx * this.ny * this.nz;
    const cells = new Array(totalCells);
    for (let i = 0; i < totalCells; i++) cells[i] = null;

    const invCell = 1.0 / cellSize;
    for (let t = 0; t < validTris; t++) {
      const o = t * 9;
      const tMinX = Math.min(tris[o], tris[o + 3], tris[o + 6]);
      const tMinY = Math.min(tris[o + 1], tris[o + 4], tris[o + 7]);
      const tMinZ = Math.min(tris[o + 2], tris[o + 5], tris[o + 8]);
      const tMaxX = Math.max(tris[o], tris[o + 3], tris[o + 6]);
      const tMaxY = Math.max(tris[o + 1], tris[o + 4], tris[o + 7]);
      const tMaxZ = Math.max(tris[o + 2], tris[o + 5], tris[o + 8]);

      const x0 = Math.max(0, Math.min(this.nx - 1, Math.floor((tMinX - minX) * invCell)));
      const y0 = Math.max(0, Math.min(this.ny - 1, Math.floor((tMinY - minY) * invCell)));
      const z0 = Math.max(0, Math.min(this.nz - 1, Math.floor((tMinZ - minZ) * invCell)));
      const x1 = Math.max(0, Math.min(this.nx - 1, Math.floor((tMaxX - minX) * invCell)));
      const y1 = Math.max(0, Math.min(this.ny - 1, Math.floor((tMaxY - minY) * invCell)));
      const z1 = Math.max(0, Math.min(this.nz - 1, Math.floor((tMaxZ - minZ) * invCell)));

      for (let cz = z0; cz <= z1; cz++) {
        for (let cy = y0; cy <= y1; cy++) {
          for (let cx = x0; cx <= x1; cx++) {
            const idx = cx + cy * this.nx + cz * this.nx * this.ny;
            if (!cells[idx]) cells[idx] = [];
            cells[idx].push(t);
          }
        }
      }
    }
    this.cells = cells;
  }
}

/**
 * Real-Time 3D Position-Based Fluids (PBF) Simulation Engine for MeshForge.
 * 100% Offline, TypedArray zero-GC hot loop, O(N) spatial hash, Marching Cubes isosurface,
 * exact triangle-mesh hollow effector collisions, two-way rigid-body buoyancy coupling,
 * frame baking cache, and freeze-to-editable-mesh support.
 */
export class FluidEngine {
  constructor({ scene, sceneManager, onSceneMutated }) {
    this.scene = scene;
    this.sceneManager = sceneManager;
    this.onSceneMutated = onSceneMutated;
    this.physicsEngine = null;

    this.fluidRoot = new THREE.Group();
    this.fluidRoot.name = '__fluid_engine_root__';
    this.scene.add(this.fluidRoot);

    this.domains = new Map();       // domainObjectId -> FluidDomainState
    this.effectorGrids = new Map(); // effectorObjectId -> EffectorTriangleGrid
    this.nanRecoveredCount = 0;
    this.currentFrame = 0;

    // Shared scratch buffers for triangle collision & instanced rendering
    this._closestOut = new Float32Array(3);
    this._dummyMatrix = new THREE.Matrix4();
    this._dummyPos = new THREE.Vector3();
    this._dummyQuat = new THREE.Quaternion();
    this._dummyScale = new THREE.Vector3();
    this._upAxis = new THREE.Vector3(0, 1, 0);
    this._velDir = new THREE.Vector3();
    this._tmpForce = new THREE.Vector3();
    this._tmpBox = new THREE.Box3();
    this._tmpCenter = new THREE.Vector3();
    this._tmpSize = new THREE.Vector3();
    this._raycaster = new THREE.Raycaster();
  }

  attachPhysicsEngine(physicsEngine) {
    this.physicsEngine = physicsEngine;
  }

  // ==================== DOMAIN & ROLE SETUP ====================

  getDefaultDomainConfig(presetName = 'water') {
    const preset = FLUID_PRESETS[presetName] || FLUID_PRESETS.water;
    return {
      role: 'domain',
      preset: preset.id,
      renderMode: 'smooth_surface',
      maxParticles: 600,
      gridResolution: 22,
      viscosity: preset.viscosity,
      surfaceTension: preset.surfaceTension,
      buoyancyForce: preset.buoyancyForce ?? 1.0,
      vorticity: preset.vorticity,
      color: preset.color,
      deepColor: preset.deepColor,
      emissiveColor: preset.emissiveColor,
      emissiveIntensity: preset.emissiveIntensity,
      opacity: preset.opacity,
      roughness: preset.roughness,
      openTop: true,
      pbfIterations: 2,
      particleRadius: 0.14,
      foamEnabled: preset.foamEnabled,
      substeps: 2
    };
  }

  getDefaultInflowConfig() {
    return {
      role: 'inflow',
      enabled: true,
      flowRate: 95,
      flowVelocity: [0, -2.2, 0],
      startFrame: 0,
      endFrame: 240,
      domainId: null
    };
  }

  getDefaultOutflowConfig() {
    return {
      role: 'outflow',
      enabled: true,
      domainId: null
    };
  }

  getDefaultEffectorConfig() {
    return {
      role: 'effector',
      enabled: true,
      hollowExact: true,
      surfaceThickness: 0.08,
      friction: 0.05,
      bounciness: 0.15
    };
  }

  getDefaultGeometryConfig() {
    return {
      role: 'geometry',
      enabled: true,
      spacing: 0.22,
      initialVelocity: [0, 0, 0],
      domainId: null
    };
  }

  getDefaultLiquidObjectConfig(presetName = 'water') {
    const preset = FLUID_PRESETS[presetName] || FLUID_PRESETS.water;
    return {
      role: 'liquid',
      enabled: true,
      preset: preset.id,
      renderMode: 'smooth_surface',
      viscosity: preset.viscosity,
      buoyancyForce: preset.buoyancyForce ?? 1.0,
      surfaceTension: preset.surfaceTension,
      particleRadius: 0.14,
      color: preset.color,
      spacing: 0.21,
      initialVelocity: [0, 0, 0],
      domainId: null
    };
  }

  getFirstDomainId() {
    for (const id of this.domains.keys()) {
      if (this.sceneManager.records.has(id)) return id;
    }
    return null;
  }

  getDomainBounds(domainId) {
    const rec = this.sceneManager.records.get(domainId);
    if (!rec || !rec.object3d) return null;
    rec.object3d.updateMatrixWorld(true);
    const box = new THREE.Box3().setFromObject(rec.object3d);
    if (box.isEmpty()) {
      const p = new THREE.Vector3();
      rec.object3d.getWorldPosition(p);
      const s = new THREE.Vector3();
      rec.object3d.getWorldScale(s);
      const hx = Math.max(0.5, Math.abs(s.x) * 2.0);
      const hy = Math.max(0.5, Math.abs(s.y) * 2.0);
      const hz = Math.max(0.5, Math.abs(s.z) * 2.0);
      box.min.set(p.x - hx, p.y - hy, p.z - hz);
      box.max.set(p.x + hx, p.y + hy, p.z + hz);
    }
    return box;
  }

  _allocateDomainState(domainId, config) {
    const maxP = Math.round(clamp(config.maxParticles, 50, 2000, 600));
    const res = Math.round(clamp(config.gridResolution, 14, 34, 22));
    const preset = FLUID_PRESETS[config.preset] || FLUID_PRESETS.water;

    const group = new THREE.Group();
    group.name = `__fluid_domain_vis_${domainId}__`;
    this.fluidRoot.add(group);

    // 1. Marching Cubes smooth surface mesh
    const mcPos = new Float32Array(MAX_MC_VERTICES * 3);
    const mcNorm = new Float32Array(MAX_MC_VERTICES * 3);
    const surfaceGeom = new THREE.BufferGeometry();
    const posAttr = new THREE.BufferAttribute(mcPos, 3);
    posAttr.setUsage(THREE.DynamicDrawUsage);
    const normAttr = new THREE.BufferAttribute(mcNorm, 3);
    normAttr.setUsage(THREE.DynamicDrawUsage);
    surfaceGeom.setAttribute('position', posAttr);
    surfaceGeom.setAttribute('normal', normAttr);
    surfaceGeom.setDrawRange(0, 0);

    const surfaceMat = createLiquidShaderMaterial({
      ...preset,
      color: config.color || preset.color,
      deepColor: config.deepColor || preset.deepColor,
      emissiveColor: config.emissiveColor ?? preset.emissiveColor,
      emissiveIntensity: config.emissiveIntensity ?? preset.emissiveIntensity,
      opacity: config.opacity ?? preset.opacity,
      roughness: config.roughness ?? preset.roughness
    });
    const surfaceMesh = new THREE.Mesh(surfaceGeom, surfaceMat);
    surfaceMesh.frustumCulled = false;
    surfaceMesh.raycast = () => {};
    surfaceMesh.castShadow = false;
    surfaceMesh.receiveShadow = true;
    group.add(surfaceMesh);

    // 2. Metaball Droplets InstancedMesh
    const dropGeom = new THREE.IcosahedronGeometry(1.0, 1);
    const dropMat = createDropletMaterial({
      ...preset,
      color: config.color || preset.color,
      emissiveColor: config.emissiveColor ?? preset.emissiveColor,
      emissiveIntensity: config.emissiveIntensity ?? preset.emissiveIntensity,
      opacity: config.opacity ?? preset.opacity,
      roughness: config.roughness ?? preset.roughness
    });
    const dropletsMesh = new THREE.InstancedMesh(dropGeom, dropMat, maxP);
    dropletsMesh.count = 0;
    dropletsMesh.frustumCulled = false;
    dropletsMesh.raycast = () => {};
    dropletsMesh.visible = config.renderMode === 'metaball_droplets';
    group.add(dropletsMesh);

    // 3. Debug Particles Points
    const dbgPos = new Float32Array(maxP * 3);
    const dbgCol = new Float32Array(maxP * 3);
    const dbgGeom = new THREE.BufferGeometry();
    dbgGeom.setAttribute('position', new THREE.BufferAttribute(dbgPos, 3));
    dbgGeom.setAttribute('color', new THREE.BufferAttribute(dbgCol, 3));
    dbgGeom.setDrawRange(0, 0);
    const dbgMat = new THREE.PointsMaterial({
      size: 0.16,
      vertexColors: true,
      transparent: true,
      opacity: 0.92,
      sizeAttenuation: true
    });
    const debugPoints = new THREE.Points(dbgGeom, dbgMat);
    debugPoints.frustumCulled = false;
    debugPoints.raycast = () => {};
    debugPoints.visible = config.renderMode === 'debug_particles';
    group.add(debugPoints);

    // 4. Spray & Foam Points
    const foamPos = new Float32Array(maxP * 3);
    const foamGeom = new THREE.BufferGeometry();
    foamGeom.setAttribute('position', new THREE.BufferAttribute(foamPos, 3));
    foamGeom.setDrawRange(0, 0);
    const foamMat = createFoamPointsMaterial();
    const foamPoints = new THREE.Points(foamGeom, foamMat);
    foamPoints.frustumCulled = false;
    foamPoints.raycast = () => {};
    group.add(foamPoints);

    return {
      domainId,
      config,
      maxParticles: maxP,
      activeCount: 0,
      // PBF TypedArrays
      posX: new Float32Array(maxP),
      posY: new Float32Array(maxP),
      posZ: new Float32Array(maxP),
      predX: new Float32Array(maxP),
      predY: new Float32Array(maxP),
      predZ: new Float32Array(maxP),
      velX: new Float32Array(maxP),
      velY: new Float32Array(maxP),
      velZ: new Float32Array(maxP),
      dx: new Float32Array(maxP),
      dy: new Float32Array(maxP),
      dz: new Float32Array(maxP),
      lambda: new Float32Array(maxP),
      density: new Float32Array(maxP),
      // Spatial hash
      hashHead: new Int32Array(HASH_SIZE),
      hashNext: new Int32Array(maxP),
      // Marching Cubes scalar field
      gridRes: res,
      scalarField: new Float32Array(res * res * res),
      mcPos,
      mcNorm,
      // Visual objects
      group,
      surfaceMesh,
      dropletsMesh,
      debugPoints,
      foamPoints,
      dbgPos,
      dbgCol,
      foamPos,
      // Emission fractional accumulator per inflow
      inflowAccum: new Map(),
      // Initial geometry snapshot & frame bake cache
      initialSnapshot: null,
      frameCache: new Map(), // frame -> { count, pos: Float32Array, speed: Float32Array }
      dirtyVisual: true
    };
  }

  _disposeDomainState(state) {
    if (!state) return;
    if (state.group && state.group.parent) {
      state.group.parent.remove(state.group);
    }
    const disposeObj = (obj) => {
      if (!obj) return;
      if (obj.geometry && typeof obj.geometry.dispose === 'function') obj.geometry.dispose();
      if (obj.material) {
        if (obj.material.map && typeof obj.material.map.dispose === 'function') obj.material.map.dispose();
        if (typeof obj.material.dispose === 'function') obj.material.dispose();
      }
    };
    disposeObj(state.surfaceMesh);
    disposeObj(state.dropletsMesh);
    disposeObj(state.debugPoints);
    disposeObj(state.foamPoints);
    state.frameCache.clear();
  }

  _syncDomainMaterials(state) {
    const c = state.config;
    const preset = FLUID_PRESETS[c.preset] || FLUID_PRESETS.water;

    const u = state.surfaceMesh.material.uniforms;
    u.uColor.value.set(c.color || preset.color);
    u.uDeepColor.value.set(c.deepColor || preset.deepColor);
    u.uEmissive.value.set(c.emissiveColor || preset.emissiveColor || '#000000');
    u.uEmissiveIntensity.value = Number(c.emissiveIntensity ?? preset.emissiveIntensity ?? 0);
    u.uOpacity.value = clamp(c.opacity, 0.15, 1.0, preset.opacity);
    u.uRoughness.value = clamp(c.roughness, 0.02, 1.0, preset.roughness);
    u.uFresnelPower.value = preset.fresnelPower || 2.8;
    state.surfaceMesh.material.transparent = u.uOpacity.value < 0.99;

    const dm = state.dropletsMesh.material;
    dm.color.set(c.color || preset.color);
    dm.emissive.set(c.emissiveColor || preset.emissiveColor || '#000000');
    dm.emissiveIntensity = Number(c.emissiveIntensity ?? preset.emissiveIntensity ?? 0);
    dm.roughness = clamp(c.roughness, 0.04, 0.8, preset.roughness);
    dm.opacity = clamp(c.opacity, 0.15, 1.0, preset.opacity);
    dm.transparent = dm.opacity < 0.99;

    state.surfaceMesh.visible = c.renderMode === 'smooth_surface';
    state.dropletsMesh.visible = c.renderMode === 'metaball_droplets';
    state.debugPoints.visible = c.renderMode === 'debug_particles';
    state.foamPoints.visible = Boolean(c.foamEnabled) && c.renderMode !== 'debug_particles';
  }

  ensureDomainForObject(objectId, overrides = {}) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec) {
      throw new Error(`Fluid Domain object '${objectId}' not found`);
    }
    const existing = this.domains.get(objectId);
    const presetName = String(overrides.preset || existing?.config?.preset || rec.meta.fluid?.preset || 'water').toLowerCase();
    const presetDefaults = this.getDefaultDomainConfig(presetName);

    const prevCfg = existing ? existing.config : (rec.meta.fluid?.role === 'domain' ? rec.meta.fluid : presetDefaults);
    const merged = {
      ...presetDefaults,
      ...prevCfg,
      ...overrides,
      role: 'domain',
      preset: FLUID_PRESETS[presetName] ? presetName : 'water'
    };

    // If preset explicitly changed and user did not override color/viscosity, adopt preset visuals/physics
    if (overrides.preset && FLUID_PRESETS[presetName]) {
      const p = FLUID_PRESETS[presetName];
      if (overrides.color === undefined) merged.color = p.color;
      if (overrides.deepColor === undefined) merged.deepColor = p.deepColor;
      if (overrides.emissiveColor === undefined) merged.emissiveColor = p.emissiveColor;
      if (overrides.emissiveIntensity === undefined) merged.emissiveIntensity = p.emissiveIntensity;
      if (overrides.opacity === undefined) merged.opacity = p.opacity;
      if (overrides.roughness === undefined) merged.roughness = p.roughness;
      if (overrides.viscosity === undefined) merged.viscosity = p.viscosity;
      if (overrides.surfaceTension === undefined) merged.surfaceTension = p.surfaceTension;
      if (overrides.buoyancyForce === undefined && overrides.buoyancy_force === undefined) merged.buoyancyForce = p.buoyancyForce ?? 1.0;
      if (overrides.vorticity === undefined) merged.vorticity = p.vorticity;
      if (overrides.foamEnabled === undefined) merged.foamEnabled = p.foamEnabled;
    }

    merged.maxParticles = Math.round(clamp(merged.maxParticles ?? merged.max_particles, 50, 2000, 600));
    merged.gridResolution = Math.round(clamp(merged.gridResolution ?? merged.grid_resolution, 14, 34, 22));
    merged.viscosity = clamp(merged.viscosity, 0.005, 0.95, 0.04);
    merged.surfaceTension = clamp(merged.surfaceTension ?? merged.surface_tension, 0.0, 0.95, 0.16);
    merged.buoyancyForce = clamp(merged.buoyancyForce ?? merged.buoyancy_force, 0.0, 5.0, 1.0);
    merged.vorticity = clamp(merged.vorticity, 0.0, 0.5, 0.08);
    merged.openTop = (merged.openTop ?? merged.open_top) !== false;
    merged.pbfIterations = Math.round(clamp(merged.pbfIterations, 1, 5, 2));
    merged.particleRadius = clamp(merged.particleRadius ?? merged.particle_radius, 0.06, 0.4, 0.14);
    const rawRenderMode = String(merged.renderMode ?? merged.render_mode ?? 'smooth_surface').toLowerCase();
    merged.renderMode = VALID_RENDER_MODES.includes(rawRenderMode) ? rawRenderMode : 'smooth_surface';

    const needsRealloc = !existing
      || existing.maxParticles !== merged.maxParticles
      || existing.gridRes !== merged.gridResolution;

    let state = existing;
    if (needsRealloc) {
      let prevParticles = null;
      if (existing && existing.activeCount > 0) {
        const copyN = Math.min(existing.activeCount, merged.maxParticles);
        prevParticles = {
          count: copyN,
          posX: existing.posX.slice(0, copyN),
          posY: existing.posY.slice(0, copyN),
          posZ: existing.posZ.slice(0, copyN),
          velX: existing.velX.slice(0, copyN),
          velY: existing.velY.slice(0, copyN),
          velZ: existing.velZ.slice(0, copyN)
        };
      }
      if (existing) this._disposeDomainState(existing);
      state = this._allocateDomainState(objectId, merged);
      if (prevParticles) {
        state.activeCount = prevParticles.count;
        state.posX.set(prevParticles.posX);
        state.posY.set(prevParticles.posY);
        state.posZ.set(prevParticles.posZ);
        state.velX.set(prevParticles.velX);
        state.velY.set(prevParticles.velY);
        state.velZ.set(prevParticles.velZ);
      }
      this.domains.set(objectId, state);
    } else {
      state.config = merged;
    }

    rec.meta.fluid = { ...merged };
    this._syncDomainMaterials(state);
    state.dirtyVisual = true;
    this._updateDomainVisuals(state);
    return state;
  }

  _setLiquidSourceHidden(rec, hideSource) {
    if (!rec || !rec.object3d) return;
    if (rec.object3d.isMesh && rec.object3d.material) {
      rec.object3d.material.visible = !hideSource;
      rec.object3d.castShadow = !hideSource;
      rec.object3d.receiveShadow = !hideSource;
    }
    rec.meta._liquidHiddenSource = Boolean(hideSource);
  }

  _ensureAutoDomainForObject(rec, liquidCfg) {
    let domainId = liquidCfg.domainId && this.domains.has(liquidCfg.domainId)
      ? liquidCfg.domainId
      : this.getFirstDomainId();

    rec.object3d.updateMatrixWorld(true);
    const objBox = new THREE.Box3().setFromObject(rec.object3d);
    const minY = Math.min(this.physicsEngine?.groundY ?? 0.0, Number.isFinite(objBox.min.y) ? objBox.min.y - 0.5 : -0.2);
    const maxY = Math.max(4.5, Number.isFinite(objBox.max.y) ? objBox.max.y + 2.5 : 4.5);
    const minX = Math.min(-4.2, Number.isFinite(objBox.min.x) ? objBox.min.x - 2.5 : -4.2);
    const maxX = Math.max(4.2, Number.isFinite(objBox.max.x) ? objBox.max.x + 2.5 : 4.2);
    const minZ = Math.min(-4.2, Number.isFinite(objBox.min.z) ? objBox.min.z - 2.5 : -4.2);
    const maxZ = Math.max(4.2, Number.isFinite(objBox.max.z) ? objBox.max.z + 2.5 : 4.2);

    const cx = (minX + maxX) * 0.5;
    const cy = (minY + maxY) * 0.5;
    const cz = (minZ + maxZ) * 0.5;
    const sx = Math.max(6.0, maxX - minX);
    const sy = Math.max(4.5, maxY - minY);
    const sz = Math.max(6.0, maxZ - minZ);

    const preset = FLUID_PRESETS[liquidCfg.preset] || FLUID_PRESETS.water;
    const domainOverrides = {
      preset: preset.id,
      viscosity: liquidCfg.viscosity,
      buoyancyForce: liquidCfg.buoyancyForce,
      surfaceTension: liquidCfg.surfaceTension,
      particleRadius: liquidCfg.particleRadius,
      renderMode: liquidCfg.renderMode,
      color: liquidCfg.color || preset.color,
      deepColor: preset.deepColor,
      emissiveColor: preset.emissiveColor,
      emissiveIntensity: preset.emissiveIntensity,
      opacity: preset.opacity,
      roughness: preset.roughness,
      foamEnabled: preset.foamEnabled
    };

    if (!domainId) {
      const domRec = this.sceneManager.addPrimitive({
        type: 'fluid_domain',
        name: 'Auto Liquid Domain',
        position: { x: cx, y: cy, z: cz },
        scale: { x: sx, y: sy, z: sz },
        _skipAutoFluidRegister: true
      });
      domRec.meta.fluid = { ...this.getDefaultDomainConfig(preset.id), ...domainOverrides, _autoManaged: true };
      domainId = domRec.id;
      this.ensureDomainForObject(domainId, { ...domainOverrides, _autoManaged: true });
    } else {
      const domRec = this.sceneManager.records.get(domainId);
      if (domRec && domRec.meta.fluid?._autoManaged) {
        const curBox = this.getDomainBounds(domainId);
        if (curBox) {
          const uMinX = Math.min(curBox.min.x, minX);
          const uMinY = Math.min(curBox.min.y, minY);
          const uMinZ = Math.min(curBox.min.z, minZ);
          const uMaxX = Math.max(curBox.max.x, maxX);
          const uMaxY = Math.max(curBox.max.y, maxY);
          const uMaxZ = Math.max(curBox.max.z, maxZ);
          domRec.object3d.position.set((uMinX + uMaxX) * 0.5, (uMinY + uMaxY) * 0.5, (uMinZ + uMaxZ) * 0.5);
          domRec.object3d.scale.set(
            Math.max(6.0, uMaxX - uMinX),
            Math.max(4.5, uMaxY - uMinY),
            Math.max(6.0, uMaxZ - uMinZ)
          );
          domRec.object3d.updateMatrixWorld(true);
          this.sceneManager.syncMetaFromObject(domRec);
        }
      }
      this.ensureDomainForObject(domainId, domainOverrides);
    }

    return domainId;
  }

  _rebuildStaticLiquidParticlesForDomain(domainId) {
    const state = this.domains.get(domainId);
    if (!state) return 0;
    state.activeCount = 0;
    state.inflowAccum.clear();

    let totalSpawned = 0;
    for (const rec of this.sceneManager.records.values()) {
      const f = rec.meta.fluid;
      if (!f || f.enabled === false) continue;
      if (f.role !== 'liquid' && f.role !== 'geometry') continue;
      const targetDomain = f.domainId || this.getFirstDomainId();
      if (targetDomain !== domainId) continue;
      totalSpawned += this.spawnParticlesFromGeometry(rec.id, { ...f, domainId });
    }

    state.initialSnapshot = {
      count: state.activeCount,
      posX: state.posX.slice(0, state.activeCount),
      posY: state.posY.slice(0, state.activeCount),
      posZ: state.posZ.slice(0, state.activeCount),
      velX: state.velX.slice(0, state.activeCount),
      velY: state.velY.slice(0, state.activeCount),
      velZ: state.velZ.slice(0, state.activeCount)
    };
    state.dirtyVisual = true;
    this._updateDomainVisuals(state);
    return totalSpawned;
  }

  resyncLiquidSourcesAtRest(objectId = null) {
    if (this.physicsEngine && (this.physicsEngine.playing || this.physicsEngine.simTime > 0)) return;
    const domainIds = new Set();
    for (const rec of this.sceneManager.records.values()) {
      const f = rec.meta.fluid;
      if (!f || (f.role !== 'liquid' && f.role !== 'geometry')) continue;
      if (objectId && rec.id !== objectId) continue;
      const dId = f.domainId || this.getFirstDomainId();
      if (dId) domainIds.add(dId);
    }
    for (const dId of domainIds) {
      this._rebuildStaticLiquidParticlesForDomain(dId);
    }
  }

  setObjectFluidRole(objectId, role, options = {}) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec) {
      throw new Error(`Object '${objectId}' not found`);
    }
    const cleanRole = String(role || 'none').toLowerCase().trim();
    const prevDomainId = rec.meta.fluid?.domainId || null;

    // Clean up previous domain state if role is changing away from domain
    if (cleanRole !== 'domain' && this.domains.has(objectId)) {
      this._disposeDomainState(this.domains.get(objectId));
      this.domains.delete(objectId);
    }
    if (cleanRole !== 'effector') {
      this.effectorGrids.delete(objectId);
    }
    if (cleanRole !== 'liquid' && cleanRole !== 'geometry') {
      this._setLiquidSourceHidden(rec, false);
    }

    if (cleanRole === 'none') {
      delete rec.meta.fluid;
      if (prevDomainId && this.domains.has(prevDomainId) && (!this.physicsEngine || this.physicsEngine.simTime === 0)) {
        this._rebuildStaticLiquidParticlesForDomain(prevDomainId);
      }
      return { ok: true, objectId, role: 'none' };
    }

    if (cleanRole === 'domain') {
      const state = this.ensureDomainForObject(objectId, options);
      return {
        ok: true,
        objectId,
        name: rec.meta.name,
        role: 'domain',
        config: { ...state.config },
        activeParticles: state.activeCount
      };
    }

    if (cleanRole === 'inflow') {
      const prev = rec.meta.fluid?.role === 'inflow' ? rec.meta.fluid : this.getDefaultInflowConfig();
      const velRaw = options.flowVelocity ?? options.flow_velocity ?? prev.flowVelocity ?? [0, -2.2, 0];
      const flowVelocity = Array.isArray(velRaw)
        ? [Number(velRaw[0]) || 0, Number(velRaw[1]) || 0, Number(velRaw[2]) || 0]
        : [Number(velRaw?.x) || 0, Number(velRaw?.y) || 0, Number(velRaw?.z) || 0];

      const cfg = {
        ...prev,
        ...options,
        role: 'inflow',
        enabled: options.enabled !== undefined ? Boolean(options.enabled) : (prev.enabled !== false),
        flowRate: clamp(options.flowRate ?? options.flow_rate ?? prev.flowRate, 1, 600, 95),
        flowVelocity,
        startFrame: Math.max(0, Math.round(Number(options.startFrame ?? options.start_frame ?? prev.startFrame ?? 0))),
        endFrame: Math.max(1, Math.round(Number(options.endFrame ?? options.end_frame ?? prev.endFrame ?? 240))),
        domainId: options.domainId ?? options.domain_id ?? prev.domainId ?? this.getFirstDomainId()
      };
      rec.meta.fluid = cfg;
      return { ok: true, objectId, name: rec.meta.name, role: 'inflow', config: { ...cfg } };
    }

    if (cleanRole === 'outflow') {
      const prev = rec.meta.fluid?.role === 'outflow' ? rec.meta.fluid : this.getDefaultOutflowConfig();
      const cfg = {
        ...prev,
        ...options,
        role: 'outflow',
        enabled: options.enabled !== undefined ? Boolean(options.enabled) : true,
        domainId: options.domainId ?? options.domain_id ?? prev.domainId ?? this.getFirstDomainId()
      };
      rec.meta.fluid = cfg;
      return { ok: true, objectId, name: rec.meta.name, role: 'outflow', config: { ...cfg } };
    }

    if (cleanRole === 'effector') {
      const prev = rec.meta.fluid?.role === 'effector' ? rec.meta.fluid : this.getDefaultEffectorConfig();
      const cfg = {
        ...prev,
        ...options,
        role: 'effector',
        enabled: options.enabled !== undefined ? Boolean(options.enabled) : true,
        hollowExact: (options.hollowExact ?? options.hollow_exact ?? prev.hollowExact) !== false,
        surfaceThickness: clamp(options.surfaceThickness ?? options.surface_thickness ?? prev.surfaceThickness, 0.02, 0.35, 0.08),
        friction: clamp(options.friction ?? prev.friction, 0.0, 0.95, 0.05),
        bounciness: clamp(options.bounciness ?? prev.bounciness, 0.0, 0.9, 0.15)
      };
      rec.meta.fluid = cfg;
      if (rec.object3d?.isMesh) {
        const grid = new EffectorTriangleGrid(objectId);
        grid.rebuildIfNeeded(rec.object3d, rec.meta._geomVersion || 0);
        this.effectorGrids.set(objectId, grid);
      }
      return { ok: true, objectId, name: rec.meta.name, role: 'effector', config: { ...cfg } };
    }

    if (cleanRole === 'liquid' || cleanRole === 'geometry') {
      const targetPreset = String(options.preset || rec.meta.fluid?.preset || 'water').toLowerCase();
      const preset = FLUID_PRESETS[targetPreset] || FLUID_PRESETS.water;
      const prev = (rec.meta.fluid?.role === 'liquid' || rec.meta.fluid?.role === 'geometry')
        ? { ...this.getDefaultLiquidObjectConfig(preset.id), ...rec.meta.fluid }
        : this.getDefaultLiquidObjectConfig(preset.id);

      const velRaw = options.initialVelocity ?? options.initial_velocity ?? prev.initialVelocity ?? [0, 0, 0];
      const initialVelocity = Array.isArray(velRaw)
        ? [Number(velRaw[0]) || 0, Number(velRaw[1]) || 0, Number(velRaw[2]) || 0]
        : [Number(velRaw?.x) || 0, Number(velRaw?.y) || 0, Number(velRaw?.z) || 0];

      const cfg = {
        ...prev,
        ...options,
        role: cleanRole,
        enabled: options.enabled !== undefined ? Boolean(options.enabled) : true,
        preset: preset.id,
        renderMode: VALID_RENDER_MODES.includes(String(options.renderMode ?? options.render_mode ?? prev.renderMode ?? 'smooth_surface').toLowerCase())
          ? String(options.renderMode ?? options.render_mode ?? prev.renderMode ?? 'smooth_surface').toLowerCase()
          : 'smooth_surface',
        viscosity: clamp(
          options.viscosity ?? (options.preset ? preset.viscosity : prev.viscosity),
          0.005, 0.95, preset.viscosity
        ),
        buoyancyForce: clamp(
          options.buoyancyForce ?? options.buoyancy_force ?? (options.preset ? preset.buoyancyForce : prev.buoyancyForce),
          0.0, 5.0, preset.buoyancyForce ?? 1.0
        ),
        surfaceTension: clamp(
          options.surfaceTension ?? options.surface_tension ?? (options.preset ? preset.surfaceTension : prev.surfaceTension),
          0.0, 0.95, preset.surfaceTension
        ),
        particleRadius: clamp(options.particleRadius ?? options.particle_radius ?? prev.particleRadius, 0.06, 0.35, 0.14),
        color: options.color ?? (options.preset ? preset.color : prev.color),
        spacing: clamp(options.spacing ?? prev.spacing, 0.10, 0.50, 0.21),
        initialVelocity,
        domainId: options.domainId ?? options.domain_id ?? prev.domainId ?? null
      };

      // Liquid objects should not block themselves as solid Rigid Bodies
      if (this.physicsEngine && this.physicsEngine.bodies.has(objectId)) {
        this.physicsEngine.removeRigidBody(objectId);
      }

      const domainId = this._ensureAutoDomainForObject(rec, cfg);
      cfg.domainId = domainId;
      rec.meta.fluid = cfg;

      if (cleanRole === 'liquid' && options.hideSourceMesh !== false) {
        this._setLiquidSourceHidden(rec, true);
      }

      const spawned = (!this.physicsEngine || !this.physicsEngine.playing)
        ? this._rebuildStaticLiquidParticlesForDomain(domainId)
        : this.spawnParticlesFromGeometry(objectId, cfg);

      return {
        ok: true,
        objectId,
        name: rec.meta.name,
        role: cleanRole,
        domainId,
        spawnedParticles: spawned,
        config: { ...cfg }
      };
    }

    throw new Error(`Unsupported fluid role '${role}'. Expected domain, liquid, geometry, inflow, outflow, effector, or none.`);
  }

  /**
   * Samples particles inside any 3D mesh volume using point-in-mesh ray parity test.
   */
  spawnParticlesFromGeometry(objectId, cfg = {}) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec || !rec.object3d || !rec.object3d.isMesh) return 0;

    const domainId = cfg.domainId || this.getFirstDomainId();
    const state = domainId ? this.domains.get(domainId) : null;
    if (!state) return 0;

    const mesh = rec.object3d;
    mesh.updateMatrixWorld(true);
    const box = new THREE.Box3().setFromObject(mesh);
    if (box.isEmpty()) return 0;

    const spacing = clamp(cfg.spacing, 0.10, 0.55, Math.max(0.16, state.config.particleRadius * 1.55));
    const vx = Number(cfg.initialVelocity?.[0]) || 0;
    const vy = Number(cfg.initialVelocity?.[1]) || 0;
    const vz = Number(cfg.initialVelocity?.[2]) || 0;

    // Ensure raycaster hits both sides for parity check
    const origSide = mesh.material?.side;
    const origMatVis = mesh.material?.visible;
    if (mesh.material) {
      mesh.material.side = THREE.DoubleSide;
      mesh.material.visible = true;
    }

    const rayDir = new THREE.Vector3(0.57735, 0.57735, 0.57735);
    const origin = new THREE.Vector3();
    let spawned = 0;

    try {
      for (let z = box.min.z + spacing * 0.45; z <= box.max.z - spacing * 0.2; z += spacing) {
        for (let y = box.min.y + spacing * 0.45; y <= box.max.y - spacing * 0.2; y += spacing) {
          for (let x = box.min.x + spacing * 0.45; x <= box.max.x - spacing * 0.2; x += spacing) {
            if (state.activeCount >= state.maxParticles) break;
            origin.set(x, y, z);
            this._raycaster.set(origin, rayDir);
            const hits = this._raycaster.intersectObject(mesh, false);
            if (hits.length % 2 === 1) {
              const i = state.activeCount++;
              // Slight jitter prevents lattice artifacts
              state.posX[i] = x + (Math.random() - 0.5) * spacing * 0.15;
              state.posY[i] = y + (Math.random() - 0.5) * spacing * 0.15;
              state.posZ[i] = z + (Math.random() - 0.5) * spacing * 0.15;
              state.velX[i] = vx;
              state.velY[i] = vy;
              state.velZ[i] = vz;
              spawned++;
            }
          }
        }
      }
    } finally {
      if (mesh.material) {
        if (origSide !== undefined) mesh.material.side = origSide;
        if (origMatVis !== undefined) mesh.material.visible = origMatVis;
      }
    }

    state.dirtyVisual = true;
    this._updateDomainVisuals(state);
    return spawned;
  }

  /**
   * High-level unified MCP / UI command router for `setup_liquid_simulation` & `fluid.setup`.
   */
  handleSetupCommand(payload = {}) {
    const action = String(payload.action || '').toLowerCase().trim();
    const targetId = payload.objectId || payload.object_id || payload.domainId || payload.domain_id || null;

    switch (action) {
      case 'create_domain': {
        const pos = payload.position || { x: 0, y: 2.0, z: 0 };
        const scale = payload.scale || payload.size || { x: 4.5, y: 4.0, z: 4.5 };
        const created = this.sceneManager.addPrimitive({
          type: 'fluid_domain',
          name: payload.name || 'Fluid Domain',
          position: Array.isArray(pos) ? { x: pos[0], y: pos[1], z: pos[2] } : pos,
          scale: Array.isArray(scale) ? { x: scale[0], y: scale[1], z: scale[2] } : scale
        });
        const state = this.ensureDomainForObject(created.id, payload);
        if (this.onSceneMutated) this.onSceneMutated();
        return {
          ok: true,
          action,
          domain_id: created.id,
          object_id: created.id,
          name: created.meta.name,
          config: { ...state.config }
        };
      }

      case 'add_inflow': {
        let objId = targetId;
        if (!objId) {
          const pos = payload.position || { x: 0, y: 3.1, z: 0 };
          const scale = payload.scale || { x: 0.35, y: 0.35, z: 0.35 };
          const created = this.sceneManager.addPrimitive({
            type: 'fluid_inflow',
            name: payload.name || 'Fluid Inflow',
            position: Array.isArray(pos) ? { x: pos[0], y: pos[1], z: pos[2] } : pos,
            scale: Array.isArray(scale) ? { x: scale[0], y: scale[1], z: scale[2] } : scale
          });
          objId = created.id;
        }
        const res = this.setObjectFluidRole(objId, 'inflow', payload);
        if (this.onSceneMutated) this.onSceneMutated();
        return { ...res, action, inflow_id: objId, object_id: objId };
      }

      case 'add_outflow': {
        let objId = targetId;
        if (!objId) {
          const pos = payload.position || { x: 0, y: 0.25, z: 0 };
          const scale = payload.scale || { x: 0.6, y: 0.25, z: 0.6 };
          const created = this.sceneManager.addPrimitive({
            type: 'fluid_outflow',
            name: payload.name || 'Fluid Outflow',
            position: Array.isArray(pos) ? { x: pos[0], y: pos[1], z: pos[2] } : pos,
            scale: Array.isArray(scale) ? { x: scale[0], y: scale[1], z: scale[2] } : scale
          });
          objId = created.id;
        }
        const res = this.setObjectFluidRole(objId, 'outflow', payload);
        if (this.onSceneMutated) this.onSceneMutated();
        return { ...res, action, outflow_id: objId, object_id: objId };
      }

      case 'make_liquid':
      case 'update_liquid': {
        if (!targetId) {
          throw new Error(`${action} requires 'object_id' of an existing 3D mesh`);
        }
        const res = this.setObjectFluidRole(targetId, 'liquid', payload);
        if (this.onSceneMutated) this.onSceneMutated();
        return { ...res, action };
      }

      case 'add_geometry_volume': {
        if (!targetId) {
          throw new Error("add_geometry_volume requires 'object_id' of an existing 3D mesh");
        }
        const res = this.setObjectFluidRole(targetId, 'liquid', {
          ...payload,
          hideSourceMesh: payload.hideSourceMesh !== false
        });
        if (this.onSceneMutated) this.onSceneMutated();
        return { ...res, action };
      }

      case 'set_effector': {
        if (!targetId) {
          throw new Error("set_effector requires 'object_id' of an existing 3D mesh");
        }
        const res = this.setObjectFluidRole(targetId, 'effector', payload);
        if (this.onSceneMutated) this.onSceneMutated();
        return { ...res, action };
      }

      case 'set_preset':
      case 'set_render_mode':
      case 'update_domain': {
        const dId = targetId || this.getFirstDomainId();
        if (!dId) {
          throw new Error('No Fluid Domain exists in the scene. Create a Fluid Domain or enable Liquid on an object first.');
        }
        const state = this.ensureDomainForObject(dId, payload);
        if (this.onSceneMutated) this.onSceneMutated();
        return {
          ok: true,
          action,
          domain_id: dId,
          config: { ...state.config },
          active_particles: state.activeCount
        };
      }

      case 'freeze_to_mesh': {
        const dId = targetId || this.getFirstDomainId();
        if (!dId) {
          throw new Error('No Fluid Domain exists to freeze into a 3D mesh.');
        }
        return this.freezeToMesh(dId, payload);
      }

      case 'quick_setup': {
        return this.createQuickLiquidSetup(payload);
      }

      case 'clear_particles': {
        const dId = targetId || this.getFirstDomainId();
        if (dId && this.domains.has(dId)) {
          const st = this.domains.get(dId);
          st.activeCount = 0;
          st.frameCache.clear();
          st.dirtyVisual = true;
          this._updateDomainVisuals(st);
        }
        return { ok: true, action, domain_id: dId };
      }

      default:
        throw new Error(`Unsupported fluid action '${action}'`);
    }
  }

  /**
   * 1-Click Quick Liquid Setup: spawns Fluid Domain + Inflow Faucet + Hollow Bowl Effector.
   */
  createQuickLiquidSetup(options = {}) {
    const preset = String(options.preset || 'water').toLowerCase();
    const domainRec = this.sceneManager.addPrimitive({
      type: 'fluid_domain',
      name: 'Liquid Domain',
      position: { x: 0, y: 1.8, z: 0 },
      scale: { x: 4.2, y: 3.6, z: 4.2 }
    });
    this.ensureDomainForObject(domainRec.id, {
      preset,
      maxParticles: clamp(options.maxParticles, 150, 2000, 600),
      renderMode: options.renderMode || 'smooth_surface',
      gridResolution: 22
    });

    // Build an open hollow basin/bowl using a hollow cylinder (open top, thick walls & floor)
    const bowlRec = this.sceneManager.addPrimitive({
      type: 'cylinder',
      name: 'Liquid Basin',
      position: { x: 0, y: 0.65, z: 0 },
      radiusTop: 1.25,
      radiusBottom: 0.95,
      height: 1.15,
      radialSegments: 20,
      color: '#475569'
    });
    // Carve top face downward to form a real hollow basin
    const em = bowlRec.editableMesh;
    if (em && em.faces.length > 0) {
      let topFaceIdx = -1;
      let maxY = -Infinity;
      for (let fi = 0; fi < em.faces.length; fi++) {
        const face = em.faces[fi];
        let cy = 0;
        for (const vi of face) cy += em.vertices[vi].y;
        cy /= face.length;
        if (cy > maxY) {
          maxY = cy;
          topFaceIdx = fi;
        }
      }
      if (topFaceIdx >= 0) {
        const insetResult = em.insetFaces([topFaceIdx], 0.16);
        const innerFaces = insetResult?.newSelection?.length ? insetResult.newSelection : [topFaceIdx];
        em._extrudeFaces(innerFaces, -0.88);
        this.sceneManager.rebuildMeshGeometry(bowlRec);
      }
    }
    this.setObjectFluidRole(bowlRec.id, 'effector', {
      hollowExact: true,
      surfaceThickness: 0.08,
      friction: 0.04,
      bounciness: 0.12
    });

    const inflowRec = this.sceneManager.addPrimitive({
      type: 'fluid_inflow',
      name: 'Liquid Faucet',
      position: { x: 0, y: 2.55, z: 0 },
      scale: { x: 0.3, y: 0.3, z: 0.3 }
    });
    this.setObjectFluidRole(inflowRec.id, 'inflow', {
      flowRate: 110,
      flowVelocity: [0, -2.5, 0],
      startFrame: 0,
      endFrame: 240,
      domainId: domainRec.id
    });

    if (this.physicsEngine) {
      this.physicsEngine.setRigidBody(bowlRec.id, {
        bodyType: 'static',
        colliderShape: 'trimesh',
        materialPreset: 'stone_concrete'
      });
    }

    if (this.onSceneMutated) this.onSceneMutated();
    return {
      ok: true,
      action: 'quick_setup',
      domain_id: domainRec.id,
      inflow_id: inflowRec.id,
      effector_id: bowlRec.id,
      preset
    };
  }

  // ==================== PBF 3D SIMULATION CORE ====================

  captureInitialState() {
    for (const state of this.domains.values()) {
      const n = state.activeCount;
      state.initialSnapshot = {
        count: n,
        posX: state.posX.slice(0, n),
        posY: state.posY.slice(0, n),
        posZ: state.posZ.slice(0, n),
        velX: state.velX.slice(0, n),
        velY: state.velY.slice(0, n),
        velZ: state.velZ.slice(0, n)
      };
      state.inflowAccum.clear();
    }
  }

  reset() {
    this.currentFrame = 0;
    const rebuiltDomains = new Set();
    for (const rec of this.sceneManager.records.values()) {
      const f = rec.meta.fluid;
      if (!f || f.enabled === false) continue;
      if (f.role === 'liquid' || f.role === 'geometry') {
        if (f.role === 'liquid') {
          this._setLiquidSourceHidden(rec, true);
        }
        const dId = f.domainId || this.getFirstDomainId();
        if (dId && this.domains.has(dId) && !rebuiltDomains.has(dId)) {
          rebuiltDomains.add(dId);
          this._rebuildStaticLiquidParticlesForDomain(dId);
        }
      }
    }

    for (const [domainId, state] of this.domains.entries()) {
      state.inflowAccum.clear();
      if (rebuiltDomains.has(domainId)) continue;
      if (state.initialSnapshot) {
        const n = Math.min(state.initialSnapshot.count, state.maxParticles);
        state.activeCount = n;
        state.posX.set(state.initialSnapshot.posX.subarray(0, n));
        state.posY.set(state.initialSnapshot.posY.subarray(0, n));
        state.posZ.set(state.initialSnapshot.posZ.subarray(0, n));
        state.velX.set(state.initialSnapshot.velX.subarray(0, n));
        state.velY.set(state.initialSnapshot.velY.subarray(0, n));
        state.velZ.set(state.initialSnapshot.velZ.subarray(0, n));
      } else {
        state.activeCount = 0;
      }
      state.dirtyVisual = true;
      this._updateDomainVisuals(state);
    }
  }

  applyExplosionBlast(origin, radius, strength, upwardLift = 0.45) {
    const r2 = radius * radius;
    for (const state of this.domains.values()) {
      const n = state.activeCount;
      for (let i = 0; i < n; i++) {
        const dx = state.posX[i] - origin.x;
        const dy = state.posY[i] - origin.y;
        const dz = state.posZ[i] - origin.z;
        const dSq = dx * dx + dy * dy + dz * dz;
        if (dSq > r2) continue;
        const dist = Math.sqrt(dSq) + 1e-4;
        const falloff = 1.0 - dist / radius;
        const impulse = Math.min(26.0, strength * 0.9 * falloff);
        state.velX[i] += (dx / dist) * impulse;
        state.velY[i] += ((dy / dist) + upwardLift) * impulse;
        state.velZ[i] += (dz / dist) * impulse;
      }
      state.dirtyVisual = true;
    }
  }

  step(dt, gravity, forceFieldEvaluator = null, frameNumber = null) {
    if (this.domains.size === 0) return;
    if (frameNumber !== null && Number.isFinite(frameNumber)) {
      this.currentFrame = frameNumber;
    } else {
      this.currentFrame += dt * 60;
    }

    // Gather active inflows, outflows, explicit effectors, and solid scene obstacle meshes
    const inflows = [];
    const outflows = [];
    const effectors = [];
    for (const rec of this.sceneManager.records.values()) {
      const f = rec.meta.fluid;
      if (f && f.enabled !== false) {
        if (f.role === 'inflow') {
          inflows.push(rec);
          continue;
        }
        if (f.role === 'outflow') {
          outflows.push(rec);
          continue;
        }
        if (f.role === 'domain' || f.role === 'liquid' || f.role === 'geometry') {
          continue;
        }
      }

      if (!rec.object3d?.isMesh || !rec.object3d.visible) continue;
      const rbEntry = this.physicsEngine?.bodies?.get(rec.id);
      if (rbEntry) {
        // Dynamic & kinematic rigid bodies are resolved with OBB/sphere two-way coupling below; triggers never block
        if (rbEntry.config.isTrigger || rbEntry.config.bodyType === 'dynamic') continue;
      }

      const isExplicitEffector = f && f.enabled !== false && f.role === 'effector';
      if (isExplicitEffector || !f || !f.role || f.role === 'none') {
        let grid = this.effectorGrids.get(rec.id);
        if (!grid) {
          grid = new EffectorTriangleGrid(rec.id);
          this.effectorGrids.set(rec.id, grid);
        }
        grid.rebuildIfNeeded(rec.object3d, rec.meta._geomVersion || 0);
        if (grid.triCount > 0) {
          effectors.push({
            rec,
            cfg: isExplicitEffector
              ? f
              : { surfaceThickness: 0.06, friction: 0.06, bounciness: 0.12 },
            grid
          });
        }
      }
    }

    const dynamicBodies = this.physicsEngine ? this.physicsEngine.getDynamicFluidCouplingBodies() : [];

    for (const [domainId, state] of this.domains.entries()) {
      const domRec = this.sceneManager.records.get(domainId);
      if (!domRec) {
        this._disposeDomainState(state);
        this.domains.delete(domainId);
        continue;
      }
      const bounds = this.getDomainBounds(domainId);
      if (!bounds) continue;

      // 1. Emit new particles from active Inflows
      this._emitFromInflows(state, bounds, inflows, dt);

      if (state.activeCount === 0) {
        if (state.dirtyVisual) this._updateDomainVisuals(state);
        continue;
      }

      const substeps = Math.max(1, Math.min(3, state.config.substeps || 2));
      const subDt = Math.min(dt, 1 / 30) / substeps;

      for (let s = 0; s < substeps; s++) {
        this._stepDomainPBF(state, bounds, subDt, gravity, forceFieldEvaluator, effectors, dynamicBodies);
      }

      // 2. Remove particles entering Outflow drains
      if (outflows.length > 0) {
        this._processOutflows(state, outflows);
      }

      state.dirtyVisual = true;
      this._updateDomainVisuals(state);
    }
  }

  _emitFromInflows(state, domainBounds, inflows, dt) {
    const frame = this.currentFrame;
    for (const rec of inflows) {
      const cfg = rec.meta.fluid;
      if (cfg.domainId && cfg.domainId !== state.domainId) continue;
      if (frame < (cfg.startFrame ?? 0) || frame > (cfg.endFrame ?? 999999)) continue;
      if (state.activeCount >= state.maxParticles) break;

      const rate = clamp(cfg.flowRate, 1, 600, 95);
      const prevAcc = state.inflowAccum.get(rec.id) || 0;
      const total = prevAcc + rate * dt;
      const toSpawn = Math.min(Math.floor(total), state.maxParticles - state.activeCount, 24);
      state.inflowAccum.set(rec.id, total - toSpawn);
      if (toSpawn <= 0) continue;

      rec.object3d.updateMatrixWorld(true);
      this._tmpBox.setFromObject(rec.object3d);
      this._tmpBox.getCenter(this._tmpCenter);
      this._tmpBox.getSize(this._tmpSize);
      const rx = Math.max(0.06, this._tmpSize.x * 0.42);
      const ry = Math.max(0.04, this._tmpSize.y * 0.35);
      const rz = Math.max(0.06, this._tmpSize.z * 0.42);

      const fv = cfg.flowVelocity || [0, -2.2, 0];
      const vx = Number(fv[0]) || 0;
      const vy = Number(fv[1]) || -2.0;
      const vz = Number(fv[2]) || 0;

      for (let k = 0; k < toSpawn; k++) {
        // Uniform disk/ellipsoid emission
        const angle = Math.random() * Math.PI * 2;
        const rad = Math.sqrt(Math.random());
        const px = this._tmpCenter.x + Math.cos(angle) * rad * rx;
        const py = this._tmpCenter.y + (Math.random() - 0.5) * 2 * ry;
        const pz = this._tmpCenter.z + Math.sin(angle) * rad * rz;

        // Only spawn inside domain (or slightly clamped if touching top edge)
        if (
          px < domainBounds.min.x || px > domainBounds.max.x ||
          py < domainBounds.min.y || py > domainBounds.max.y ||
          pz < domainBounds.min.z || pz > domainBounds.max.z
        ) {
          continue;
        }
        const i = state.activeCount++;
        state.posX[i] = px;
        state.posY[i] = py;
        state.posZ[i] = pz;
        state.velX[i] = vx + (Math.random() - 0.5) * 0.18;
        state.velY[i] = vy + (Math.random() - 0.5) * 0.18;
        state.velZ[i] = vz + (Math.random() - 0.5) * 0.18;
      }
    }
  }

  _processOutflows(state, outflows) {
    const boxes = [];
    for (const rec of outflows) {
      const cfg = rec.meta.fluid;
      if (cfg.domainId && cfg.domainId !== state.domainId) continue;
      rec.object3d.updateMatrixWorld(true);
      boxes.push(new THREE.Box3().setFromObject(rec.object3d));
    }
    if (boxes.length === 0) return;

    let i = 0;
    while (i < state.activeCount) {
      const px = state.posX[i], py = state.posY[i], pz = state.posZ[i];
      let drain = false;
      for (let b = 0; b < boxes.length; b++) {
        const bb = boxes[b];
        if (px >= bb.min.x && px <= bb.max.x && py >= bb.min.y && py <= bb.max.y && pz >= bb.min.z && pz <= bb.max.z) {
          drain = true;
          break;
        }
      }
      if (drain) {
        const last = state.activeCount - 1;
        if (i !== last) {
          state.posX[i] = state.posX[last];
          state.posY[i] = state.posY[last];
          state.posZ[i] = state.posZ[last];
          state.velX[i] = state.velX[last];
          state.velY[i] = state.velY[last];
          state.velZ[i] = state.velZ[last];
        }
        state.activeCount--;
      } else {
        i++;
      }
    }
  }

  _stepDomainPBF(state, bounds, dt, gravity, forceFieldEvaluator, effectors, dynamicBodies) {
    const n = state.activeCount;
    const {
      posX, posY, posZ,
      predX, predY, predZ,
      velX, velY, velZ,
      dx, dy, dz,
      lambda, density,
      hashHead, hashNext,
      config
    } = state;

    const h = Math.max(0.18, config.particleRadius * 2.55);
    const h2 = h * h;
    const invH = 1.0 / h;
    const poly6Coeff = 315.0 / (64.0 * Math.PI * Math.pow(h, 9));
    const spikyGradCoeff = -45.0 / (Math.PI * Math.pow(h, 6));

    // Rest density calibrated ABOVE self-density (1.0 * poly6Coeff * h^6) so isolated particles do NOT explode
    const restDensity = 2.65 * poly6Coeff * Math.pow(h, 6);
    const invRestDensity = 1.0 / Math.max(restDensity, 1e-4);
    const epsRelax = 220.0;

    // Tensile instability s_corr parameters
    const dq = 0.25 * h;
    const wDq = poly6Coeff * Math.pow(h2 - dq * dq, 3);
    const invWDq = wDq > 1e-8 ? 1.0 / wDq : 0;
    const kCorr = -0.0008 * (0.4 + config.surfaceTension * 1.8);

    const gx = gravity.x;
    const gy = gravity.y;
    const gz = gravity.z;

    // 1. Apply external forces & predict positions
    for (let i = 0; i < n; i++) {
      let ax = gx;
      let ay = gy;
      let az = gz;
      if (forceFieldEvaluator) {
        this._tmpForce.set(0, 0, 0);
        forceFieldEvaluator(posX[i], posY[i], posZ[i], this._tmpForce);
        ax += this._tmpForce.x;
        ay += this._tmpForce.y;
        az += this._tmpForce.z;
      }
      velX[i] += ax * dt;
      velY[i] += ay * dt;
      velZ[i] += az * dt;

      predX[i] = posX[i] + velX[i] * dt;
      predY[i] = posY[i] + velY[i] * dt;
      predZ[i] = posZ[i] + velZ[i] * dt;
    }

    // 2. Build O(N) 3D Spatial Hash Grid
    hashHead.fill(-1);
    for (let i = 0; i < n; i++) {
      const cx = Math.floor(predX[i] * invH);
      const cy = Math.floor(predY[i] * invH);
      const cz = Math.floor(predZ[i] * invH);
      const bucket = hashCell(cx, cy, cz);
      hashNext[i] = hashHead[bucket];
      hashHead[bucket] = i;
    }

    // 3. PBF Constraint Iterations
    const iters = config.pbfIterations || 2;
    const margin = Math.max(0.05, config.particleRadius * 0.45);
    const groundActive = !this.physicsEngine || this.physicsEngine.groundPlaneEnabled !== false;
    const worldFloorY = (this.physicsEngine?.groundY ?? 0.0) + margin;
    const bMinX = bounds.min.x + margin;
    const bMaxX = bounds.max.x - margin;
    const bMinY = groundActive ? Math.max(bounds.min.y + margin, worldFloorY) : (bounds.min.y + margin);
    const bMaxY = bounds.max.y - margin;
    const bMinZ = bounds.min.z + margin;
    const bMaxZ = bounds.max.z - margin;
    const openTop = config.openTop !== false;

    for (let iter = 0; iter < iters; iter++) {
      // 3a. Compute density & lambda_i
      for (let i = 0; i < n; i++) {
        const px = predX[i], py = predY[i], pz = predZ[i];
        const cx = Math.floor(px * invH);
        const cy = Math.floor(py * invH);
        const cz = Math.floor(pz * invH);

        let rho = poly6Coeff * h2 * h2 * h2; // self contribution
        let sumGradSq = 0;
        let gradIx = 0, gradIy = 0, gradIz = 0;

        for (let ox = -1; ox <= 1; ox++) {
          for (let oy = -1; oy <= 1; oy++) {
            for (let oz = -1; oz <= 1; oz++) {
              let j = hashHead[hashCell(cx + ox, cy + oy, cz + oz)];
              while (j !== -1) {
                if (j !== i) {
                  const rx = px - predX[j];
                  const ry = py - predY[j];
                  const rz = pz - predZ[j];
                  const r2 = rx * rx + ry * ry + rz * rz;
                  if (r2 < h2 && r2 > 1e-10) {
                    const diff = h2 - r2;
                    rho += poly6Coeff * diff * diff * diff;
                    const r = Math.sqrt(r2);
                    const gScale = spikyGradCoeff * (h - r) * (h - r) * invRestDensity / r;
                    const gxJ = rx * gScale;
                    const gyJ = ry * gScale;
                    const gzJ = rz * gScale;
                    sumGradSq += gxJ * gxJ + gyJ * gyJ + gzJ * gzJ;
                    gradIx += gxJ;
                    gradIy += gyJ;
                    gradIz += gzJ;
                  }
                }
                j = hashNext[j];
              }
            }
          }
        }

        density[i] = rho;
        const Ci = rho * invRestDensity - 1.0;
        if (Ci > 0) {
          sumGradSq += gradIx * gradIx + gradIy * gradIy + gradIz * gradIz;
          lambda[i] = -Ci / (sumGradSq + epsRelax);
        } else {
          lambda[i] = 0;
        }
      }

      // 3b. Compute delta_p with tensile instability s_corr
      for (let i = 0; i < n; i++) {
        const px = predX[i], py = predY[i], pz = predZ[i];
        const cx = Math.floor(px * invH);
        const cy = Math.floor(py * invH);
        const cz = Math.floor(pz * invH);
        const lamI = lambda[i];

        let dpx = 0, dpy = 0, dpz = 0;
        for (let ox = -1; ox <= 1; ox++) {
          for (let oy = -1; oy <= 1; oy++) {
            for (let oz = -1; oz <= 1; oz++) {
              let j = hashHead[hashCell(cx + ox, cy + oy, cz + oz)];
              while (j !== -1) {
                if (j !== i) {
                  const rx = px - predX[j];
                  const ry = py - predY[j];
                  const rz = pz - predZ[j];
                  const r2 = rx * rx + ry * ry + rz * rz;
                  if (r2 < h2 && r2 > 1e-10) {
                    const r = Math.sqrt(r2);
                    const diff = h2 - r2;
                    const w = poly6Coeff * diff * diff * diff;
                    const ratio = w * invWDq;
                    const r2Ratio = ratio * ratio;
                    const sCorr = kCorr * r2Ratio * r2Ratio;
                    const weight = (lamI + lambda[j] + sCorr) * spikyGradCoeff * (h - r) * (h - r) / r;
                    dpx += rx * weight;
                    dpy += ry * weight;
                    dpz += rz * weight;
                  }
                }
                j = hashNext[j];
              }
            }
          }
        }
        // Clamp per-iteration displacement for rock-solid mobile stability
        const maxDp = h * 0.35;
        dpx *= invRestDensity;
        dpy *= invRestDensity;
        dpz *= invRestDensity;
        const dpLen = Math.hypot(dpx, dpy, dpz);
        if (dpLen > maxDp) {
          const s = maxDp / dpLen;
          dpx *= s; dpy *= s; dpz *= s;
        }
        dx[i] = dpx;
        dy[i] = dpy;
        dz[i] = dpz;
      }

      // 3c. Apply delta_p + resolve Domain Walls, Exact Hollow Effectors, and Dynamic Rigid Bodies
      for (let i = 0; i < n; i++) {
        let px = predX[i] + dx[i];
        let py = predY[i] + dy[i];
        let pz = predZ[i] + dz[i];

        // Exact Triangle-Mesh Hollow Effectors (cups, bowls, funnels, ramps)
        for (let e = 0; e < effectors.length; e++) {
          const eff = effectors[e];
          const g = eff.grid;
          const thick = eff.cfg.surfaceThickness || 0.08;
          if (
            px < g.minX - thick || px > g.maxX + thick ||
            py < g.minY - thick || py > g.maxY + thick ||
            pz < g.minZ - thick || pz > g.maxZ + thick
          ) {
            continue;
          }
          const invC = 1.0 / g.cellSize;
          const x0 = Math.max(0, Math.min(g.nx - 1, Math.floor((px - thick - g.minX) * invC)));
          const y0 = Math.max(0, Math.min(g.ny - 1, Math.floor((py - thick - g.minY) * invC)));
          const z0 = Math.max(0, Math.min(g.nz - 1, Math.floor((pz - thick - g.minZ) * invC)));
          const x1 = Math.max(0, Math.min(g.nx - 1, Math.floor((px + thick - g.minX) * invC)));
          const y1 = Math.max(0, Math.min(g.ny - 1, Math.floor((py + thick - g.minY) * invC)));
          const z1 = Math.max(0, Math.min(g.nz - 1, Math.floor((pz + thick - g.minZ) * invC)));

          const tris = g.tris;
          const normals = g.normals;
          const thickSq = thick * thick;
          const out = this._closestOut;

          for (let cz = z0; cz <= z1; cz++) {
            for (let cy = y0; cy <= y1; cy++) {
              for (let cx = x0; cx <= x1; cx++) {
                const cell = g.cells[cx + cy * g.nx + cz * g.nx * g.ny];
                if (!cell) continue;
                for (let k = 0; k < cell.length; k++) {
                  const t = cell[k];
                  const o = t * 9;
                  closestPointOnTriangle(
                    px, py, pz,
                    tris[o], tris[o + 1], tris[o + 2],
                    tris[o + 3], tris[o + 4], tris[o + 5],
                    tris[o + 6], tris[o + 7], tris[o + 8],
                    out
                  );
                  const ddx = px - out[0];
                  const ddy = py - out[1];
                  const ddz = pz - out[2];
                  const distSq = ddx * ddx + ddy * ddy + ddz * ddz;
                  if (distSq < thickSq) {
                    let nxv, nyv, nzv;
                    if (distSq > 1e-10) {
                      const dist = Math.sqrt(distSq);
                      nxv = ddx / dist;
                      nyv = ddy / dist;
                      nzv = ddz / dist;
                    } else {
                      const no = t * 3;
                      nxv = normals[no];
                      nyv = normals[no + 1];
                      nzv = normals[no + 2];
                    }
                    px = out[0] + nxv * thick;
                    py = out[1] + nyv * thick;
                    pz = out[2] + nzv * thick;
                  }
                }
              }
            }
          }
        }

        // Two-way coupling with Dynamic & Kinematic Rigid Bodies (rotated OBB + Sphere buoyancy & splash)
        for (let b = 0; b < dynamicBodies.length; b++) {
          const rb = dynamicBodies[b];
          const pad = config.particleRadius * 0.6;
          const dxW = px - rb.cx;
          const dyW = py - rb.cy;
          const dzW = pz - rb.cz;
          const maxExtent = Math.max(rb.hx, rb.hy, rb.hz) + pad;
          if (Math.abs(dxW) > maxExtent * 1.8 || Math.abs(dyW) > maxExtent * 1.8 || Math.abs(dzW) > maxExtent * 1.8) {
            continue;
          }

          if (rb.isSphere) {
            const rad = (rb.radius || rb.hx) + pad;
            const dSq = dxW * dxW + dyW * dyW + dzW * dzW;
            if (dSq < rad * rad) {
              let nx = 0, ny = 1, nz = 0;
              let dist = Math.sqrt(dSq);
              if (dist > 1e-5) {
                nx = dxW / dist; ny = dyW / dist; nz = dzW / dist;
              } else {
                dist = 0;
              }
              const pen = rad - dist;
              const pushX = nx * pen;
              const pushY = ny * pen;
              const pushZ = nz * pen;
              px += pushX;
              py += pushY;
              pz += pushZ;
              if (iter === iters - 1 && rb.isDynamic) {
                rb.submergedCount++;
                rb.forceX -= pushX * 3.5;
                rb.forceY -= pushY * 3.5;
                rb.forceZ -= pushZ * 3.5;
              }
            }
            continue;
          }

          // Transform world offset into Rigid Body's local space using conjugate quaternion
          const qx = rb.qx || 0, qy = rb.qy || 0, qz = rb.qz || 0, qw = rb.qw ?? 1;
          const ix = -qx, iy = -qy, iz = -qz, iw = qw;
          const tx = 2 * (iy * dzW - iz * dyW);
          const ty = 2 * (iz * dxW - ix * dzW);
          const tz = 2 * (ix * dyW - iy * dxW);
          const rx = dxW + iw * tx + (iy * tz - iz * ty);
          const ry = dyW + iw * ty + (iz * tx - ix * tz);
          const rz = dzW + iw * tz + (ix * ty - iy * tx);

          const hx = rb.hx + pad;
          const hy = rb.hy + pad;
          const hz = rb.hz + pad;
          if (Math.abs(rx) < hx && Math.abs(ry) < hy && Math.abs(rz) < hz) {
            const penX = hx - Math.abs(rx);
            const penY = hy - Math.abs(ry);
            const penZ = hz - Math.abs(rz);
            let lPushX = 0, lPushY = 0, lPushZ = 0;
            if (penX <= penY && penX <= penZ) {
              lPushX = rx >= 0 ? penX : -penX;
            } else if (penY <= penX && penY <= penZ) {
              lPushY = ry >= 0 ? penY : -penY;
            } else {
              lPushZ = rz >= 0 ? penZ : -penZ;
            }
            // Rotate local push back into world space using q
            const wtx = 2 * (qy * lPushZ - qz * lPushY);
            const wty = 2 * (qz * lPushX - qx * lPushZ);
            const wtz = 2 * (qx * lPushY - qy * lPushX);
            const pushX = lPushX + qw * wtx + (qy * wtz - qz * wty);
            const pushY = lPushY + qw * wty + (qz * wtx - qx * wtz);
            const pushZ = lPushZ + qw * wtz + (qx * wty - qy * wtx);
            px += pushX;
            py += pushY;
            pz += pushZ;

            // Accumulate buoyant & splash feedback onto dynamic Rigid Body
            if (iter === iters - 1 && rb.isDynamic) {
              rb.submergedCount++;
              rb.forceX -= pushX * 3.5;
              rb.forceY -= pushY * 3.5;
              rb.forceZ -= pushZ * 3.5;
            }
          }
        }

        // Domain bounding box & world floor constraints
        if (px < bMinX) px = bMinX;
        else if (px > bMaxX) px = bMaxX;
        if (py < bMinY) py = bMinY;
        else if (!openTop && py > bMaxY) py = bMaxY;
        if (pz < bMinZ) pz = bMinZ;
        else if (pz > bMaxZ) pz = bMaxZ;

        predX[i] = px;
        predY[i] = py;
        predZ[i] = pz;
      }
    }

    // 4. Update velocities, apply XSPH Viscosity, Velocity Clamp, and NaN/Infinity Guard
    const invDt = 1.0 / dt;
    const xsphC = clamp(config.viscosity, 0.005, 0.9, 0.04) * 0.45;

    for (let i = 0; i < n; i++) {
      let vx = (predX[i] - posX[i]) * invDt;
      let vy = (predY[i] - posY[i]) * invDt;
      let vz = (predZ[i] - posZ[i]) * invDt;

      // NaN / Infinity / runaway guard
      if (
        !Number.isFinite(predX[i]) || !Number.isFinite(predY[i]) || !Number.isFinite(predZ[i]) ||
        !Number.isFinite(vx) || !Number.isFinite(vy) || !Number.isFinite(vz) ||
        Math.abs(predX[i]) > 10000 || Math.abs(predY[i]) > 10000 || Math.abs(predZ[i]) > 10000
      ) {
        this.nanRecoveredCount++;
        posX[i] = (bMinX + bMaxX) * 0.5;
        posY[i] = bMinY + 0.25;
        posZ[i] = (bMinZ + bMaxZ) * 0.5;
        velX[i] = 0; velY[i] = 0; velZ[i] = 0;
        continue;
      }

      // Clamp max linear speed
      const speed = Math.hypot(vx, vy, vz);
      if (speed > MAX_PARTICLE_SPEED) {
        const s = MAX_PARTICLE_SPEED / speed;
        vx *= s; vy *= s; vz *= s;
      }

      velX[i] = vx;
      velY[i] = vy;
      velZ[i] = vz;
      posX[i] = predX[i];
      posY[i] = predY[i];
      posZ[i] = predZ[i];
    }

    // XSPH Viscosity smoothing pass (uses dx/dy/dz as velocity delta scratch)
    if (xsphC > 0.001) {
      for (let i = 0; i < n; i++) {
        const px = posX[i], py = posY[i], pz = posZ[i];
        const cx = Math.floor(px * invH);
        const cy = Math.floor(py * invH);
        const cz = Math.floor(pz * invH);
        let dvx = 0, dvy = 0, dvz = 0;
        for (let ox = -1; ox <= 1; ox++) {
          for (let oy = -1; oy <= 1; oy++) {
            for (let oz = -1; oz <= 1; oz++) {
              let j = hashHead[hashCell(cx + ox, cy + oy, cz + oz)];
              while (j !== -1) {
                if (j !== i) {
                  const rx = px - posX[j];
                  const ry = py - posY[j];
                  const rz = pz - posZ[j];
                  const r2 = rx * rx + ry * ry + rz * rz;
                  if (r2 < h2) {
                    const diff = h2 - r2;
                    const w = poly6Coeff * diff * diff * diff * invRestDensity;
                    dvx += (velX[j] - velX[i]) * w;
                    dvy += (velY[j] - velY[i]) * w;
                    dvz += (velZ[j] - velZ[i]) * w;
                  }
                }
                j = hashNext[j];
              }
            }
          }
        }
        dx[i] = dvx * xsphC;
        dy[i] = dvy * xsphC;
        dz[i] = dvz * xsphC;
      }
      for (let i = 0; i < n; i++) {
        velX[i] += Math.max(-4.0, Math.min(4.0, dx[i]));
        velY[i] += Math.max(-4.0, Math.min(4.0, dy[i]));
        velZ[i] += Math.max(-4.0, Math.min(4.0, dz[i]));
      }
    }

    // 5. Commit two-way buoyancy & fluid drag feedback back to Cannon-es dynamic bodies
    if (this.physicsEngine && dynamicBodies.length > 0) {
      const fluidDensity = (FLUID_PRESETS[config.preset]?.density) || 1.0;
      const domainBuoyancy = clamp(config.buoyancyForce, 0.0, 5.0, 1.0);
      for (let b = 0; b < dynamicBodies.length; b++) {
        const rb = dynamicBodies[b];
        if (!rb.isDynamic || rb.submergedCount <= 0) continue;
        // Buoyancy upward lift scaled by submerged particle contact, liquid buoyancyForce & body.buoyancy setting
        const buoyancyStrength = Math.max(0, rb.buoyancy ?? 1.0);
        const submergedFrac = Math.min(1.0, rb.submergedCount / 14.0);
        const buoyantForceY = rb.mass * Math.abs(gy) * fluidDensity * buoyancyStrength * domainBuoyancy * submergedFrac * 1.45;
        this.physicsEngine.applyFluidCouplingForce(
          rb.objectId,
          rb.forceX,
          rb.forceY + buoyantForceY,
          rb.forceZ,
          submergedFrac
        );
      }
    }
  }

  // ==================== VISUAL RENDERING (3 MODES) ====================

  _updateDomainVisuals(state) {
    const mode = state.config.renderMode || 'smooth_surface';
    const n = state.activeCount;
    const bounds = this.getDomainBounds(state.domainId);
    state.dirtyVisual = false;

    state.surfaceMesh.visible = mode === 'smooth_surface';
    state.dropletsMesh.visible = mode === 'metaball_droplets';
    state.debugPoints.visible = mode === 'debug_particles';
    state.foamPoints.visible = Boolean(state.config.foamEnabled) && mode !== 'debug_particles';

    if (n === 0 || !bounds) {
      state.surfaceMesh.geometry.setDrawRange(0, 0);
      state.dropletsMesh.count = 0;
      state.debugPoints.geometry.setDrawRange(0, 0);
      state.foamPoints.geometry.setDrawRange(0, 0);
      return;
    }

    // Update Foam / Spray particles on fast surface droplets
    if (state.foamPoints.visible) {
      let foamCount = 0;
      for (let i = 0; i < n; i++) {
        const spd = Math.hypot(state.velX[i], state.velY[i], state.velZ[i]);
        if (spd > 2.2) {
          const o = foamCount * 3;
          state.foamPos[o] = state.posX[i];
          state.foamPos[o + 1] = state.posY[i] + 0.05;
          state.foamPos[o + 2] = state.posZ[i];
          foamCount++;
        }
      }
      state.foamPoints.geometry.attributes.position.needsUpdate = true;
      state.foamPoints.geometry.setDrawRange(0, foamCount);
    }

    if (mode === 'debug_particles') {
      for (let i = 0; i < n; i++) {
        const o = i * 3;
        state.dbgPos[o] = state.posX[i];
        state.dbgPos[o + 1] = state.posY[i];
        state.dbgPos[o + 2] = state.posZ[i];
        const spd = Math.min(1.0, Math.hypot(state.velX[i], state.velY[i], state.velZ[i]) / 8.0);
        // Blue -> Cyan -> White velocity ramp
        state.dbgCol[o] = 0.10 + spd * 0.88;
        state.dbgCol[o + 1] = 0.42 + spd * 0.56;
        state.dbgCol[o + 2] = 0.95 + spd * 0.05;
      }
      state.debugPoints.geometry.attributes.position.needsUpdate = true;
      state.debugPoints.geometry.attributes.color.needsUpdate = true;
      state.debugPoints.geometry.setDrawRange(0, n);
      return;
    }

    if (mode === 'metaball_droplets') {
      const baseR = Math.max(0.08, state.config.particleRadius * 1.15);
      for (let i = 0; i < n; i++) {
        const vx = state.velX[i], vy = state.velY[i], vz = state.velZ[i];
        const spd = Math.hypot(vx, vy, vz);
        this._dummyPos.set(state.posX[i], state.posY[i], state.posZ[i]);
        if (spd > 0.35) {
          this._velDir.set(vx / spd, vy / spd, vz / spd);
          this._dummyQuat.setFromUnitVectors(this._upAxis, this._velDir);
          const stretch = Math.min(2.1, 1.0 + spd * 0.14);
          const squash = 1.0 / Math.sqrt(stretch);
          this._dummyScale.set(baseR * squash, baseR * stretch, baseR * squash);
        } else {
          this._dummyQuat.identity();
          this._dummyScale.set(baseR, baseR, baseR);
        }
        this._dummyMatrix.compose(this._dummyPos, this._dummyQuat, this._dummyScale);
        state.dropletsMesh.setMatrixAt(i, this._dummyMatrix);
      }
      state.dropletsMesh.count = n;
      state.dropletsMesh.instanceMatrix.needsUpdate = true;
      return;
    }

    // Mode 1 (Default): Smooth Marching Cubes Isosurface
    this._rebuildMarchingCubesSurface(state, bounds);
  }

  _splatScalarField(posX, posY, posZ, n, field, res, minX, minY, minZ, stepX, stepY, stepZ, radius) {
    field.fill(0);
    const invSX = 1.0 / stepX;
    const invSY = 1.0 / stepY;
    const invSZ = 1.0 / stepZ;
    const r2 = radius * radius;
    const invR2 = 1.0 / r2;
    const radCellsX = Math.ceil(radius * invSX);
    const radCellsY = Math.ceil(radius * invSY);
    const radCellsZ = Math.ceil(radius * invSZ);
    const strideY = res;
    const strideZ = res * res;

    for (let i = 0; i < n; i++) {
      const px = posX[i], py = posY[i], pz = posZ[i];
      const gx = Math.floor((px - minX) * invSX);
      const gy = Math.floor((py - minY) * invSY);
      const gz = Math.floor((pz - minZ) * invSZ);

      const x0 = Math.max(1, gx - radCellsX);
      const x1 = Math.min(res - 2, gx + radCellsX);
      const y0 = Math.max(1, gy - radCellsY);
      const y1 = Math.min(res - 2, gy + radCellsY);
      const z0 = Math.max(1, gz - radCellsZ);
      const z1 = Math.min(res - 2, gz + radCellsZ);

      for (let z = z0; z <= z1; z++) {
        const dz = (minZ + z * stepZ) - pz;
        const dz2 = dz * dz;
        const zOff = z * strideZ;
        for (let y = y0; y <= y1; y++) {
          const dy = (minY + y * stepY) - py;
          const dyz2 = dy * dy + dz2;
          if (dyz2 >= r2) continue;
          const yzOff = y * strideY + zOff;
          for (let x = x0; x <= x1; x++) {
            const dx = (minX + x * stepX) - px;
            const d2 = dx * dx + dyz2;
            if (d2 < r2) {
              const t = 1.0 - d2 * invR2;
              field[x + yzOff] += t * t;
            }
          }
        }
      }
    }
  }

  _rebuildMarchingCubesSurface(state, bounds) {
    const n = state.activeCount;
    const res = state.gridRes;
    const inflRadius = Math.max(0.24, state.config.particleRadius * 2.45);

    // Tight AABB around active particles (much sharper surface resolution than full domain!)
    let minX = Infinity, minY = Infinity, minZ = Infinity;
    let maxX = -Infinity, maxY = -Infinity, maxZ = -Infinity;
    for (let i = 0; i < n; i++) {
      const x = state.posX[i], y = state.posY[i], z = state.posZ[i];
      if (x < minX) minX = x; if (x > maxX) maxX = x;
      if (y < minY) minY = y; if (y > maxY) maxY = y;
      if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
    }

    const pad = inflRadius * 1.4;
    minX -= pad; minY -= pad; minZ -= pad;
    maxX += pad; maxY += pad; maxZ += pad;

    const spanX = Math.max(0.4, maxX - minX);
    const spanY = Math.max(0.4, maxY - minY);
    const spanZ = Math.max(0.4, maxZ - minZ);
    const stepX = spanX / (res - 1);
    const stepY = spanY / (res - 1);
    const stepZ = spanZ / (res - 1);

    this._splatScalarField(
      state.posX, state.posY, state.posZ, n,
      state.scalarField, res,
      minX, minY, minZ, stepX, stepY, stepZ, inflRadius
    );

    const vertCount = extractMarchingCubes(
      state.scalarField, res, res, res,
      minX, minY, minZ, stepX, stepY, stepZ,
      0.42,
      state.mcPos, state.mcNorm, MAX_MC_VERTICES
    );

    const geom = state.surfaceMesh.geometry;
    geom.attributes.position.needsUpdate = true;
    geom.attributes.normal.needsUpdate = true;
    geom.setDrawRange(0, vertCount);
  }

  // ==================== FREEZE FLUID TO PERMANENT 3D MESH ====================

  freezeToMesh(domainId, options = {}) {
    const state = this.domains.get(domainId);
    if (!state) {
      throw new Error(`Fluid Domain '${domainId}' not found`);
    }
    const n = state.activeCount;
    if (n === 0) {
      throw new Error('Fluid Domain has 0 active particles. Run simulation or bake frames before freezing to mesh.');
    }

    const res = Math.round(clamp(options.resolution ?? options.grid_resolution, 20, 44, 34));
    const inflRadius = Math.max(0.24, state.config.particleRadius * 2.45);

    let minX = Infinity, minY = Infinity, minZ = Infinity;
    let maxX = -Infinity, maxY = -Infinity, maxZ = -Infinity;
    for (let i = 0; i < n; i++) {
      const x = state.posX[i], y = state.posY[i], z = state.posZ[i];
      if (x < minX) minX = x; if (x > maxX) maxX = x;
      if (y < minY) minY = y; if (y > maxY) maxY = y;
      if (z < minZ) minZ = z; if (z > maxZ) maxZ = z;
    }
    const pad = inflRadius * 1.4;
    minX -= pad; minY -= pad; minZ -= pad;
    maxX += pad; maxY += pad; maxZ += pad;

    const stepX = Math.max(0.4, maxX - minX) / (res - 1);
    const stepY = Math.max(0.4, maxY - minY) / (res - 1);
    const stepZ = Math.max(0.4, maxZ - minZ) / (res - 1);

    const field = new Float32Array(res * res * res);
    this._splatScalarField(
      state.posX, state.posY, state.posZ, n,
      field, res, minX, minY, minZ, stepX, stepY, stepZ, inflRadius
    );

    const maxVerts = 120000;
    const outPos = new Float32Array(maxVerts * 3);
    const outNorm = new Float32Array(maxVerts * 3);
    const vertCount = extractMarchingCubes(
      field, res, res, res,
      minX, minY, minZ, stepX, stepY, stepZ,
      0.42, outPos, outNorm, maxVerts
    );

    if (vertCount < 3) {
      throw new Error('Could not extract valid liquid surface triangles at current density.');
    }

    const welded = weldTriangleSoupToEditableData(outPos, vertCount, 500);
    if (!welded || welded.faces.length === 0) {
      throw new Error('Welding liquid mesh produced zero faces.');
    }

    const editable = EditableMesh.deserialize({
      vertices: welded.vertices,
      faces: welded.faces,
      shadeSmooth: true
    });
    const meshName = options.name || options.mesh_name || `Frozen ${FLUID_PRESETS[state.config.preset]?.label || 'Liquid'} Mesh`;
    const color = state.config.color || '#1EA7FF';

    const rec = this.sceneManager.addPrimitive({
      type: 'imported',
      name: meshName,
      editableMesh: editable,
      shadeSmooth: true,
      position: welded.center,
      color,
      material: {
        baseColor: color,
        roughness: clamp(state.config.roughness, 0.04, 0.9, 0.08),
        metallic: 0.05,
        opacity: clamp(state.config.opacity, 0.2, 1.0, 0.85),
        transparent: (state.config.opacity ?? 0.85) < 0.99,
        emissiveColor: state.config.emissiveColor || '#000000',
        emissiveIntensity: state.config.emissiveIntensity || 0.0
      }
    });

    if (this.onSceneMutated) this.onSceneMutated();
    return {
      ok: true,
      action: 'freeze_to_mesh',
      domain_id: domainId,
      mesh_id: rec.id,
      object_id: rec.id,
      name: rec.meta.name,
      vertices: welded.vertices.length,
      triangles: welded.faces.length,
      resolution: res
    };
  }

  // ==================== TIMELINE BAKE CACHE & SCRUB ====================

  clearFrameCache() {
    for (const state of this.domains.values()) {
      state.frameCache.clear();
    }
  }

  captureFrameSnapshot(frame) {
    const f = Math.round(frame);
    for (const state of this.domains.values()) {
      const n = state.activeCount;
      const pos = new Float32Array(n * 3);
      const vel = new Float32Array(n * 3);
      for (let i = 0; i < n; i++) {
        const o = i * 3;
        pos[o] = state.posX[i];
        pos[o + 1] = state.posY[i];
        pos[o + 2] = state.posZ[i];
        vel[o] = state.velX[i];
        vel[o + 1] = state.velY[i];
        vel[o + 2] = state.velZ[i];
      }
      state.frameCache.set(f, { count: n, pos, vel });
    }
  }

  hasBakedCache() {
    for (const state of this.domains.values()) {
      if (state.frameCache.size > 0) return true;
    }
    return false;
  }

  evaluateAtFrame(frame) {
    const f = Math.round(frame);
    let applied = false;
    for (const state of this.domains.values()) {
      if (state.frameCache.size === 0) continue;
      let snap = state.frameCache.get(f);
      if (!snap) {
        // Fallback to nearest cached frame <= f
        let bestF = -1;
        for (const cachedF of state.frameCache.keys()) {
          if (cachedF <= f && cachedF > bestF) bestF = cachedF;
        }
        if (bestF >= 0) snap = state.frameCache.get(bestF);
      }
      if (!snap) continue;
      const n = Math.min(snap.count, state.maxParticles);
      state.activeCount = n;
      for (let i = 0; i < n; i++) {
        const o = i * 3;
        state.posX[i] = snap.pos[o];
        state.posY[i] = snap.pos[o + 1];
        state.posZ[i] = snap.pos[o + 2];
        state.velX[i] = snap.vel[o];
        state.velY[i] = snap.vel[o + 1];
        state.velZ[i] = snap.vel[o + 2];
      }
      state.dirtyVisual = true;
      this._updateDomainVisuals(state);
      applied = true;
    }
    return applied;
  }

  // ==================== DIAGNOSTICS, SERIALIZATION & MEMORY SAFETY ====================

  diagnose() {
    const inflowOutsideDomain = [];
    for (const rec of this.sceneManager.records.values()) {
      const f = rec.meta.fluid;
      if (!f || f.role !== 'inflow' || f.enabled === false) continue;
      const dId = f.domainId || this.getFirstDomainId();
      if (!dId) {
        inflowOutsideDomain.push({
          inflow_id: rec.id,
          name: rec.meta.name,
          reason: 'No Fluid Domain exists in the scene'
        });
        continue;
      }
      const domBounds = this.getDomainBounds(dId);
      if (!domBounds) continue;
      rec.object3d.updateMatrixWorld(true);
      const pos = new THREE.Vector3();
      rec.object3d.getWorldPosition(pos);
      if (!domBounds.containsPoint(pos)) {
        inflowOutsideDomain.push({
          inflow_id: rec.id,
          name: rec.meta.name,
          domain_id: dId,
          reason: `Inflow '${rec.meta.name}' is outside Fluid Domain bounds`
        });
      }
    }

    let totalParticles = 0;
    let totalCachedFrames = 0;
    for (const st of this.domains.values()) {
      totalParticles += st.activeCount;
      totalCachedFrames = Math.max(totalCachedFrames, st.frameCache.size);
    }

    return {
      domainCount: this.domains.size,
      totalParticles,
      cachedFrames: totalCachedFrames,
      inflowOutsideDomain,
      nanRecoveredCount: this.nanRecoveredCount
    };
  }

  getSummary() {
    let totalParticles = 0;
    let bakedFrames = 0;
    let activePreset = 'water';
    let renderMode = 'smooth_surface';
    for (const st of this.domains.values()) {
      totalParticles += st.activeCount;
      bakedFrames = Math.max(bakedFrames, st.frameCache.size);
      activePreset = st.config.preset;
      renderMode = st.config.renderMode;
    }
    return {
      domainCount: this.domains.size,
      totalParticles,
      bakedFrames,
      preset: activePreset,
      renderMode
    };
  }

  onObjectDeleted(objectId) {
    if (this.domains.has(objectId)) {
      this._disposeDomainState(this.domains.get(objectId));
      this.domains.delete(objectId);
    }
    this.effectorGrids.delete(objectId);
  }

  invalidateEffector(objectId) {
    const grid = this.effectorGrids.get(objectId);
    if (grid) {
      grid.matrixSignature = '';
    }
  }

  serialize() {
    const domains = [];
    for (const [id, st] of this.domains.entries()) {
      domains.push({
        domainId: id,
        config: { ...st.config }
      });
    }
    return { domains };
  }

  deserialize(data) {
    this.clearAllDomains();
    if (!data || !Array.isArray(data.domains)) {
      // Also inspect scene objects for meta.fluid roles (e.g. from older/partial snapshot)
      this.syncRolesFromSceneObjects();
      return;
    }
    for (const item of data.domains) {
      if (!item || !item.domainId || !this.sceneManager.records.has(item.domainId)) continue;
      this.ensureDomainForObject(item.domainId, item.config || {});
    }
    this.syncRolesFromSceneObjects();
  }

  syncRolesFromSceneObjects() {
    const liquidDomainIds = new Set();
    for (const rec of this.sceneManager.records.values()) {
      const f = rec.meta.fluid;
      if (!f || !f.role || f.role === 'none') continue;
      if (f.role === 'domain' && !this.domains.has(rec.id)) {
        this.ensureDomainForObject(rec.id, f);
      } else if (f.role === 'effector' && rec.object3d?.isMesh && !this.effectorGrids.has(rec.id)) {
        const grid = new EffectorTriangleGrid(rec.id);
        grid.rebuildIfNeeded(rec.object3d, rec.meta._geomVersion || 0);
        this.effectorGrids.set(rec.id, grid);
      } else if (f.role === 'liquid' || f.role === 'geometry') {
        if (f.role === 'liquid') {
          this._setLiquidSourceHidden(rec, true);
        }
        const dId = f.domainId || this.getFirstDomainId();
        if (dId && this.domains.has(dId)) {
          liquidDomainIds.add(dId);
        }
      }
    }
    for (const dId of liquidDomainIds) {
      this._rebuildStaticLiquidParticlesForDomain(dId);
    }
  }

  clearAllDomains() {
    for (const state of this.domains.values()) {
      this._disposeDomainState(state);
    }
    this.domains.clear();
    this.effectorGrids.clear();
    this.nanRecoveredCount = 0;
  }

  dispose() {
    this.clearAllDomains();
    if (this.fluidRoot && this.fluidRoot.parent) {
      this.fluidRoot.parent.remove(this.fluidRoot);
    }
  }
}
