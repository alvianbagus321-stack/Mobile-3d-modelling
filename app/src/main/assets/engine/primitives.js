import * as THREE from 'three';

const PRIMITIVE_PALETTE = [
  '#8FA3B8',
  '#E08A4B',
  '#5A9BD4',
  '#5FB88A',
  '#B87ED6',
  '#D96B78',
  '#C8B35B'
];

let paletteCursor = 0;

export function nextDefaultColor() {
  const color = PRIMITIVE_PALETTE[paletteCursor % PRIMITIVE_PALETTE.length];
  paletteCursor += 1;
  return color;
}

function clampInt(val, min, max, fallback) {
  const n = Number.isFinite(Number(val)) ? Math.round(Number(val)) : fallback;
  return Math.max(min, Math.min(max, n));
}

export function createPrimitiveGeometry(type, segmentsA, segmentsB) {
  switch (type) {
    case 'cube': {
      const sA = clampInt(segmentsA, 1, 12, 1);
      const sB = clampInt(segmentsB, 1, 12, 1);
      return new THREE.BoxGeometry(1, 1, 1, sA, sB, sA);
    }
    case 'uv_sphere': {
      const w = clampInt(segmentsA, 8, 48, 24);
      const h = clampInt(segmentsB, 6, 32, 16);
      return new THREE.SphereGeometry(0.62, w, h);
    }
    case 'cylinder': {
      const radial = clampInt(segmentsA, 6, 48, 24);
      const height = clampInt(segmentsB, 1, 12, 1);
      return new THREE.CylinderGeometry(0.5, 0.5, 1.2, radial, height);
    }
    case 'cone': {
      const radial = clampInt(segmentsA, 4, 48, 24);
      const height = clampInt(segmentsB, 1, 12, 1);
      return new THREE.ConeGeometry(0.55, 1.25, radial, height);
    }
    case 'plane': {
      const w = clampInt(segmentsA, 1, 20, 1);
      const d = clampInt(segmentsB, 1, 20, 1);
      const geom = new THREE.PlaneGeometry(1.6, 1.6, w, d);
      geom.rotateX(-Math.PI / 2);
      return geom;
    }
    case 'torus': {
      const minor = clampInt(segmentsA, 6, 32, 16);
      const major = clampInt(segmentsB, 12, 64, 32);
      const geom = new THREE.TorusGeometry(0.55, 0.2, minor, major);
      geom.rotateX(Math.PI / 2);
      return geom;
    }
    case 'icosphere': {
      const detail = clampInt(segmentsA, 0, 4, 1);
      return new THREE.IcosahedronGeometry(0.62, detail);
    }
    default: {
      return new THREE.BoxGeometry(1, 1, 1);
    }
  }
}

export function defaultSpawnHeight(type) {
  switch (type) {
    case 'cube':
      return 0.5;
    case 'uv_sphere':
    case 'icosphere':
      return 0.62;
    case 'cylinder':
      return 0.6;
    case 'cone':
      return 0.625;
    case 'plane':
      return 0.01;
    case 'torus':
      return 0.2;
    case 'directional_light':
      return 3.5;
    case 'point_light':
      return 2.4;
    case 'particle_emitter':
      return 0.4;
    case 'fluid_domain':
      return 1.8;
    case 'fluid_inflow':
      return 2.6;
    case 'fluid_outflow':
      return 0.25;
    case 'force_field':
      return 1.5;
    case 'imported':
    case 'group':
    case 'joint':
      return 0;
    default:
      return 0.5;
  }
}

export function baseDisplayName(type) {
  switch (type) {
    case 'cube':
      return 'Cube';
    case 'uv_sphere':
      return 'Sphere';
    case 'cylinder':
      return 'Cylinder';
    case 'cone':
      return 'Cone';
    case 'plane':
      return 'Plane';
    case 'torus':
      return 'Torus';
    case 'icosphere':
      return 'Icosphere';
    case 'imported':
      return 'ImportedMesh';
    case 'directional_light':
      return 'Sun Light';
    case 'point_light':
      return 'Point Light';
    case 'group':
      return 'Group';
    case 'joint':
      return 'Joint';
    case 'particle_emitter':
      return 'Particle Emitter';
    case 'fluid_domain':
      return 'Fluid Domain';
    case 'fluid_inflow':
      return 'Fluid Inflow';
    case 'fluid_outflow':
      return 'Fluid Outflow';
    case 'force_field':
      return 'Force Field';
    default:
      return 'Object';
  }
}

export function countGeometryTriangles(geometry) {
  if (!geometry) return 0;
  if (geometry.index) {
    return Math.floor(geometry.index.count / 3);
  }
  const pos = geometry.attributes && geometry.attributes.position;
  return pos ? Math.floor(pos.count / 3) : 0;
}
