import * as THREE from 'three';

export const PARTICLE_SPRITES = [
  'soft_glow',
  'spark',
  'smoke_puff',
  'ring',
  'star',
  'square',
  'raindrop'
];

export const PARTICLE_SHAPES = [
  'point',
  'sphere',
  'box',
  'cone',
  'ring',
  'mesh_surface'
];

export const DEFAULT_PARTICLE_CONFIG = Object.freeze({
  preset: 'fire',
  sprite: 'soft_glow',
  maxParticles: 300,
  mode: 'continuous',
  rate: 70,
  burstCount: 80,
  loop: true,
  loopInterval: 2.0,
  playing: true,
  shape: 'cone',
  shapeRadius: 0.35,
  shapeSize: [1.0, 1.0, 1.0],
  lifetime: [0.7, 1.4],
  speed: [1.2, 2.6],
  direction: [0, 1, 0],
  spreadAngle: 24,
  gravity: [0, 0.8, 0],
  drag: 0.4,
  turbulence: { strength: 0.8, frequency: 1.5 },
  worldSpace: true,
  floorCollision: { enabled: false, floorY: 0.0, bounciness: 0.5 },
  sizeOverLife: [0.35, 0.75, 0.12],
  colorOverLife: ['#ffffff', '#ffbb33', '#ff3300'],
  opacityOverLife: [0.0, 0.95, 0.0],
  rotationSpeed: 1.2,
  blending: 'additive'
});

export const PARTICLE_PRESETS = Object.freeze({
  fire: {
    preset: 'fire',
    sprite: 'soft_glow',
    maxParticles: 320,
    mode: 'continuous',
    rate: 95,
    burstCount: 60,
    loop: true,
    loopInterval: 1.5,
    playing: true,
    shape: 'cone',
    shapeRadius: 0.28,
    shapeSize: [0.6, 0.2, 0.6],
    lifetime: [0.55, 1.25],
    speed: [1.2, 2.5],
    direction: [0, 1, 0],
    spreadAngle: 22,
    gravity: [0, 1.4, 0],
    drag: 0.35,
    turbulence: { strength: 1.15, frequency: 2.1 },
    worldSpace: true,
    floorCollision: { enabled: false, floorY: 0, bounciness: 0.3 },
    sizeOverLife: [0.42, 0.85, 0.14],
    colorOverLife: ['#fff7cc', '#ffae19', '#ef2d08'],
    opacityOverLife: [0.15, 0.95, 0.0],
    rotationSpeed: 1.6,
    blending: 'additive'
  },
  smoke: {
    preset: 'smoke',
    sprite: 'smoke_puff',
    maxParticles: 240,
    mode: 'continuous',
    rate: 28,
    burstCount: 35,
    loop: true,
    loopInterval: 2.0,
    playing: true,
    shape: 'sphere',
    shapeRadius: 0.3,
    shapeSize: [0.6, 0.4, 0.6],
    lifetime: [2.2, 4.2],
    speed: [0.45, 1.1],
    direction: [0, 1, 0],
    spreadAngle: 26,
    gravity: [0.15, 0.32, 0],
    drag: 0.25,
    turbulence: { strength: 0.65, frequency: 0.85 },
    worldSpace: true,
    floorCollision: { enabled: false, floorY: 0, bounciness: 0.1 },
    sizeOverLife: [0.45, 1.25, 2.0],
    colorOverLife: ['#cbd5e1', '#7c8594', '#2a303a'],
    opacityOverLife: [0.0, 0.55, 0.0],
    rotationSpeed: 0.6,
    blending: 'normal'
  },
  sparks: {
    preset: 'sparks',
    sprite: 'spark',
    maxParticles: 360,
    mode: 'continuous',
    rate: 85,
    burstCount: 90,
    loop: true,
    loopInterval: 1.2,
    playing: true,
    shape: 'point',
    shapeRadius: 0.1,
    shapeSize: [0.2, 0.2, 0.2],
    lifetime: [0.8, 1.9],
    speed: [3.2, 6.4],
    direction: [0, 1, 0],
    spreadAngle: 52,
    gravity: [0, -9.8, 0],
    drag: 0.22,
    turbulence: { strength: 0.45, frequency: 2.4 },
    worldSpace: true,
    floorCollision: { enabled: true, floorY: 0.02, bounciness: 0.62 },
    sizeOverLife: [0.28, 0.24, 0.06],
    colorOverLife: ['#ffffff', '#ffd166', '#ff4d00'],
    opacityOverLife: [1.0, 0.9, 0.0],
    rotationSpeed: 3.5,
    blending: 'additive'
  },
  magic_aura: {
    preset: 'magic_aura',
    sprite: 'star',
    maxParticles: 340,
    mode: 'continuous',
    rate: 75,
    burstCount: 80,
    loop: true,
    loopInterval: 1.5,
    playing: true,
    shape: 'ring',
    shapeRadius: 1.05,
    shapeSize: [2.0, 0.2, 2.0],
    lifetime: [1.2, 2.4],
    speed: [0.6, 1.6],
    direction: [0, 1, 0],
    spreadAngle: 18,
    gravity: [0, 0.45, 0],
    drag: 0.3,
    turbulence: { strength: 1.5, frequency: 1.8 },
    worldSpace: true,
    floorCollision: { enabled: false, floorY: 0, bounciness: 0.4 },
    sizeOverLife: [0.18, 0.56, 0.12],
    colorOverLife: ['#67e8f9', '#818cf8', '#e879f9'],
    opacityOverLife: [0.0, 0.95, 0.0],
    rotationSpeed: 2.8,
    blending: 'additive'
  },
  explosion_burst: {
    preset: 'explosion_burst',
    sprite: 'soft_glow',
    maxParticles: 420,
    mode: 'burst',
    rate: 0,
    burstCount: 220,
    loop: true,
    loopInterval: 2.4,
    playing: true,
    shape: 'sphere',
    shapeRadius: 0.22,
    shapeSize: [0.4, 0.4, 0.4],
    lifetime: [0.55, 1.45],
    speed: [2.8, 7.8],
    direction: [0, 1, 0],
    spreadAngle: 180,
    gravity: [0, -2.6, 0],
    drag: 2.1,
    turbulence: { strength: 1.3, frequency: 2.2 },
    worldSpace: true,
    floorCollision: { enabled: true, floorY: 0.02, bounciness: 0.35 },
    sizeOverLife: [0.65, 1.15, 0.2],
    colorOverLife: ['#ffffff', '#ffbe0b', '#fb5607', '#4a154b'],
    opacityOverLife: [1.0, 0.88, 0.0],
    rotationSpeed: 2.0,
    blending: 'additive'
  },
  snow_rain: {
    preset: 'snow_rain',
    sprite: 'raindrop',
    maxParticles: 450,
    mode: 'continuous',
    rate: 110,
    burstCount: 120,
    loop: true,
    loopInterval: 2.0,
    playing: true,
    shape: 'box',
    shapeRadius: 2.5,
    shapeSize: [6.0, 0.4, 6.0],
    lifetime: [1.6, 2.8],
    speed: [3.2, 4.8],
    direction: [0, -1, 0],
    spreadAngle: 8,
    gravity: [0, -1.8, 0],
    drag: 0.1,
    turbulence: { strength: 0.35, frequency: 0.9 },
    worldSpace: true,
    floorCollision: { enabled: true, floorY: 0.02, bounciness: 0.12 },
    sizeOverLife: [0.24, 0.28, 0.18],
    colorOverLife: ['#e0f2fe', '#bae6fd', '#93c5fd'],
    opacityOverLife: [0.0, 0.82, 0.0],
    rotationSpeed: 0.2,
    blending: 'normal'
  },
  confetti: {
    preset: 'confetti',
    sprite: 'square',
    maxParticles: 360,
    mode: 'burst',
    rate: 45,
    burstCount: 140,
    loop: true,
    loopInterval: 3.2,
    playing: true,
    shape: 'cone',
    shapeRadius: 0.45,
    shapeSize: [1.2, 0.4, 1.2],
    lifetime: [2.0, 3.6],
    speed: [3.4, 6.2],
    direction: [0, 1, 0],
    spreadAngle: 48,
    gravity: [0, -3.2, 0],
    drag: 1.35,
    turbulence: { strength: 1.2, frequency: 1.4 },
    worldSpace: true,
    floorCollision: { enabled: true, floorY: 0.02, bounciness: 0.25 },
    sizeOverLife: [0.28, 0.32, 0.24],
    colorOverLife: ['#ff595e', '#ffca3a', '#8ac926', '#1982c4', '#9b5de5'],
    opacityOverLife: [1.0, 1.0, 0.0],
    rotationSpeed: 6.5,
    blending: 'normal'
  }
});

function clamp(v, min, max) {
  const n = Number(v);
  if (!Number.isFinite(n)) return min;
  return Math.max(min, Math.min(max, n));
}

function normalizePair(raw, fallback, min, max) {
  if (Array.isArray(raw) && raw.length >= 2) {
    const a = clamp(raw[0], min, max);
    const b = clamp(raw[1], min, max);
    return a <= b ? [a, b] : [b, a];
  }
  if (typeof raw === 'number' && Number.isFinite(raw)) {
    const v = clamp(raw, min, max);
    return [v, v];
  }
  return [fallback[0], fallback[1]];
}

function normalizeTriple(raw, fallback, min, max) {
  if (Array.isArray(raw) && raw.length >= 3) {
    return [
      clamp(raw[0], min, max),
      clamp(raw[1], min, max),
      clamp(raw[2], min, max)
    ];
  }
  if (Array.isArray(raw) && raw.length === 2) {
    const a = clamp(raw[0], min, max);
    const b = clamp(raw[1], min, max);
    return [a, (a + b) * 0.5, b];
  }
  if (raw && typeof raw === 'object' && ('x' in raw || 'y' in raw || 'z' in raw)) {
    return [
      clamp(raw.x ?? fallback[0], min, max),
      clamp(raw.y ?? fallback[1], min, max),
      clamp(raw.z ?? fallback[2], min, max)
    ];
  }
  return [fallback[0], fallback[1], fallback[2]];
}

function normalizeHex(hex, fallback = '#ffffff') {
  if (typeof hex !== 'string') return fallback;
  const s = hex.trim();
  if (/^#[0-9a-fA-F]{6}$/.test(s)) return s.toLowerCase();
  if (/^#[0-9a-fA-F]{3}$/.test(s)) {
    return `#${s[1]}${s[1]}${s[2]}${s[2]}${s[3]}${s[3]}`.toLowerCase();
  }
  return fallback;
}

export function normalizeParticleConfig(raw = {}, baseConfig = null) {
  const presetKey = typeof raw?.preset === 'string' ? raw.preset.trim().toLowerCase() : null;
  const presetBase =
    presetKey && PARTICLE_PRESETS[presetKey]
      ? PARTICLE_PRESETS[presetKey]
      : baseConfig || DEFAULT_PARTICLE_CONFIG;

  const merged = {
    ...DEFAULT_PARTICLE_CONFIG,
    ...presetBase,
    ...(raw && typeof raw === 'object' ? raw : {})
  };

  const rawSprite = String(merged.sprite || 'soft_glow').trim().toLowerCase();
  const sprite = PARTICLE_SPRITES.includes(rawSprite) ? rawSprite : 'soft_glow';
  const rawShape = String(merged.shape || 'point').trim().toLowerCase();
  const shape = PARTICLE_SHAPES.includes(rawShape) ? rawShape : 'point';
  const rawMode = String(merged.mode || 'continuous').trim().toLowerCase();
  const mode = rawMode === 'burst' ? 'burst' : 'continuous';
  const rawBlend = String(merged.blending || 'additive').trim().toLowerCase();
  const blending = rawBlend === 'normal' ? 'normal' : 'additive';

  const maxParticles = Math.round(clamp(merged.maxParticles ?? 300, 1, 2000));
  const rate = clamp(merged.rate ?? 60, 0, 1000);
  const burstCount = Math.round(clamp(merged.burstCount ?? 80, 1, maxParticles));
  const loopInterval = clamp(merged.loopInterval ?? 2.0, 0.15, 30.0);
  const shapeRadius = clamp(merged.shapeRadius ?? 0.35, 0.01, 25.0);
  const shapeSize = normalizeTriple(merged.shapeSize, [1, 1, 1], 0.02, 40.0);
  const lifetime = normalizePair(merged.lifetime, [0.8, 1.6], 0.05, 25.0);
  const speed = normalizePair(merged.speed, [1.0, 2.5], 0.0, 60.0);
  const direction = normalizeTriple(merged.direction, [0, 1, 0], -100, 100);
  const spreadAngle = clamp(merged.spreadAngle ?? 25, 0, 180);
  const gravity = normalizeTriple(merged.gravity, [0, 0, 0], -60, 60);
  const drag = clamp(merged.drag ?? 0.2, 0.0, 12.0);

  const turbSrc =
    raw?.turbulence && typeof raw.turbulence === 'object'
      ? { ...(presetBase.turbulence || DEFAULT_PARTICLE_CONFIG.turbulence), ...raw.turbulence }
      : merged.turbulence || DEFAULT_PARTICLE_CONFIG.turbulence;
  const turbulence = {
    strength: clamp(turbSrc.strength ?? 0.5, 0.0, 20.0),
    frequency: clamp(turbSrc.frequency ?? 1.2, 0.05, 10.0)
  };

  const floorSrc =
    raw?.floorCollision && typeof raw.floorCollision === 'object'
      ? {
          ...(presetBase.floorCollision || DEFAULT_PARTICLE_CONFIG.floorCollision),
          ...raw.floorCollision
        }
      : merged.floorCollision || DEFAULT_PARTICLE_CONFIG.floorCollision;
  const floorCollision = {
    enabled: Boolean(floorSrc.enabled),
    floorY: clamp(floorSrc.floorY ?? 0.0, -100.0, 100.0),
    bounciness: clamp(floorSrc.bounciness ?? 0.5, 0.0, 1.0)
  };

  const sizeOverLife = normalizeTriple(merged.sizeOverLife, [0.4, 0.6, 0.1], 0.01, 10.0);
  const opacityOverLife = normalizeTriple(merged.opacityOverLife, [0.0, 0.9, 0.0], 0.0, 1.0);

  let colorOverLife = Array.isArray(merged.colorOverLife)
    ? merged.colorOverLife.map((c) => normalizeHex(c)).filter(Boolean)
    : [];
  if (colorOverLife.length === 0) {
    colorOverLife = ['#ffffff', '#ffaa00', '#ff2200'];
  } else if (colorOverLife.length === 1) {
    colorOverLife = [colorOverLife[0], colorOverLife[0]];
  }

  return {
    preset: presetKey && PARTICLE_PRESETS[presetKey] ? presetKey : String(merged.preset || 'custom'),
    sprite,
    maxParticles,
    mode,
    rate,
    burstCount,
    loop: merged.loop !== undefined ? Boolean(merged.loop) : true,
    loopInterval,
    playing: merged.playing !== undefined ? Boolean(merged.playing) : true,
    shape,
    shapeRadius,
    shapeSize,
    lifetime,
    speed,
    direction,
    spreadAngle,
    gravity,
    drag,
    turbulence,
    worldSpace: merged.worldSpace !== undefined ? Boolean(merged.worldSpace) : true,
    floorCollision,
    sizeOverLife,
    colorOverLife,
    opacityOverLife,
    rotationSpeed: clamp(merged.rotationSpeed ?? 1.0, -25.0, 25.0),
    blending
  };
}

class ParticleSpriteFactory {
  constructor() {
    this.cache = new Map();
  }

  getTexture(spriteName) {
    const key = PARTICLE_SPRITES.includes(spriteName) ? spriteName : 'soft_glow';
    if (this.cache.has(key)) return this.cache.get(key);
    const tex = this._createSpriteTexture(key);
    this.cache.set(key, tex);
    return tex;
  }

  _makeCanvas(size) {
    if (typeof OffscreenCanvas !== 'undefined') {
      return new OffscreenCanvas(size, size);
    }
    const c = document.createElement('canvas');
    c.width = size;
    c.height = size;
    return c;
  }

  _createSpriteTexture(name) {
    const size = 128;
    const canvas = this._makeCanvas(size);
    const ctx = canvas.getContext('2d');
    const half = size * 0.5;
    ctx.clearRect(0, 0, size, size);

    if (name === 'soft_glow') {
      const grad = ctx.createRadialGradient(half, half, 2, half, half, half);
      grad.addColorStop(0.0, 'rgba(255,255,255,1.0)');
      grad.addColorStop(0.28, 'rgba(255,255,255,0.82)');
      grad.addColorStop(0.62, 'rgba(255,255,255,0.24)');
      grad.addColorStop(1.0, 'rgba(255,255,255,0.0)');
      ctx.fillStyle = grad;
      ctx.fillRect(0, 0, size, size);
    } else if (name === 'spark') {
      ctx.save();
      ctx.translate(half, half);
      const outer = ctx.createRadialGradient(0, 0, 1, 0, 0, half * 0.85);
      outer.addColorStop(0, 'rgba(255,255,255,0.95)');
      outer.addColorStop(0.3, 'rgba(255,255,255,0.35)');
      outer.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = outer;
      ctx.scale(0.32, 1.0);
      ctx.beginPath();
      ctx.arc(0, 0, half * 0.9, 0, Math.PI * 2);
      ctx.fill();
      ctx.restore();

      ctx.save();
      ctx.translate(half, half);
      ctx.fillStyle = 'rgba(255,255,255,1.0)';
      ctx.beginPath();
      ctx.moveTo(0, -half * 0.88);
      ctx.quadraticCurveTo(half * 0.16, 0, 0, half * 0.88);
      ctx.quadraticCurveTo(-half * 0.16, 0, 0, -half * 0.88);
      ctx.fill();
      ctx.restore();
    } else if (name === 'smoke_puff') {
      const puffs = [
        [0, 0, 0.62, 0.65],
        [-0.22, -0.14, 0.42, 0.48],
        [0.24, -0.1, 0.4, 0.46],
        [-0.14, 0.22, 0.44, 0.44],
        [0.18, 0.2, 0.38, 0.42]
      ];
      for (const [ox, oy, rad, alpha] of puffs) {
        const cx = half + ox * half;
        const cy = half + oy * half;
        const r = rad * half;
        const g = ctx.createRadialGradient(cx, cy, r * 0.1, cx, cy, r);
        g.addColorStop(0, `rgba(255,255,255,${alpha})`);
        g.addColorStop(0.55, `rgba(255,255,255,${alpha * 0.42})`);
        g.addColorStop(1, 'rgba(255,255,255,0)');
        ctx.fillStyle = g;
        ctx.beginPath();
        ctx.arc(cx, cy, r, 0, Math.PI * 2);
        ctx.fill();
      }
    } else if (name === 'ring') {
      const g = ctx.createRadialGradient(half, half, half * 0.35, half, half, half * 0.96);
      g.addColorStop(0.0, 'rgba(255,255,255,0)');
      g.addColorStop(0.45, 'rgba(255,255,255,0.25)');
      g.addColorStop(0.68, 'rgba(255,255,255,1.0)');
      g.addColorStop(0.84, 'rgba(255,255,255,0.3)');
      g.addColorStop(1.0, 'rgba(255,255,255,0)');
      ctx.fillStyle = g;
      ctx.fillRect(0, 0, size, size);
    } else if (name === 'star') {
      const glow = ctx.createRadialGradient(half, half, 2, half, half, half * 0.6);
      glow.addColorStop(0, 'rgba(255,255,255,1)');
      glow.addColorStop(0.4, 'rgba(255,255,255,0.45)');
      glow.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = glow;
      ctx.fillRect(0, 0, size, size);

      ctx.save();
      ctx.translate(half, half);
      ctx.fillStyle = 'rgba(255,255,255,0.96)';
      ctx.beginPath();
      const spikes = 4;
      const outerR = half * 0.92;
      const innerR = half * 0.16;
      for (let i = 0; i < spikes * 2; i++) {
        const r = i % 2 === 0 ? outerR : innerR;
        const a = (i * Math.PI) / spikes - Math.PI * 0.5;
        const x = Math.cos(a) * r;
        const y = Math.sin(a) * r;
        if (i === 0) ctx.moveTo(x, y);
        else ctx.lineTo(x, y);
      }
      ctx.closePath();
      ctx.fill();
      ctx.restore();
    } else if (name === 'square') {
      const pad = 18;
      const r = 14;
      const w = size - pad * 2;
      ctx.fillStyle = 'rgba(255,255,255,0.98)';
      ctx.beginPath();
      ctx.moveTo(pad + r, pad);
      ctx.lineTo(pad + w - r, pad);
      ctx.quadraticCurveTo(pad + w, pad, pad + w, pad + r);
      ctx.lineTo(pad + w, pad + w - r);
      ctx.quadraticCurveTo(pad + w, pad + w, pad + w - r, pad + w);
      ctx.lineTo(pad + r, pad + w);
      ctx.quadraticCurveTo(pad, pad + w, pad, pad + w - r);
      ctx.lineTo(pad, pad + r);
      ctx.quadraticCurveTo(pad, pad, pad + r, pad);
      ctx.closePath();
      ctx.fill();
    } else if (name === 'raindrop') {
      const g = ctx.createLinearGradient(half, 14, half, size - 14);
      g.addColorStop(0.0, 'rgba(255,255,255,0.12)');
      g.addColorStop(0.45, 'rgba(255,255,255,0.75)');
      g.addColorStop(1.0, 'rgba(255,255,255,1.0)');
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.moveTo(half, 14);
      ctx.quadraticCurveTo(half + 26, size * 0.68, half, size - 14);
      ctx.quadraticCurveTo(half - 26, size * 0.68, half, 14);
      ctx.closePath();
      ctx.fill();
    }

    const texture = new THREE.CanvasTexture(canvas);
    texture.needsUpdate = true;
    texture.colorSpace = THREE.SRGBColorSpace;
    return texture;
  }

  disposeAll() {
    for (const tex of this.cache.values()) {
      tex.dispose();
    }
    this.cache.clear();
  }
}

const VERTEX_SHADER = `
  attribute float aSize;
  attribute vec3 aColor;
  attribute float aAlpha;
  attribute float aRotation;

  uniform float uPixelRatio;

  varying vec3 vColor;
  varying float vAlpha;
  varying float vRotation;

  void main() {
    vColor = aColor;
    vAlpha = aAlpha;
    vRotation = aRotation;

    vec4 mvPosition = modelViewMatrix * vec4(position, 1.0);
    gl_Position = projectionMatrix * mvPosition;

    if (aAlpha <= 0.002) {
      gl_PointSize = 0.0;
    } else {
      float depth = max(0.35, -mvPosition.z);
      gl_PointSize = clamp(aSize * uPixelRatio * (270.0 / depth), 2.0, 240.0);
    }
  }
`;

const FRAGMENT_SHADER = `
  uniform sampler2D uMap;

  varying vec3 vColor;
  varying float vAlpha;
  varying float vRotation;

  void main() {
    if (vAlpha <= 0.002) discard;
    vec2 centered = gl_PointCoord - vec2(0.5);
    float s = sin(vRotation);
    float c = cos(vRotation);
    vec2 uv = vec2(
      centered.x * c - centered.y * s,
      centered.x * s + centered.y * c
    ) + vec2(0.5);

    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) discard;
    vec4 tex = texture2D(uMap, uv);
    float outAlpha = tex.a * vAlpha;
    if (outAlpha < 0.01) discard;
    gl_FragColor = vec4(tex.rgb * vColor, outAlpha);
  }
`;

// Smooth divergence-free 3D curl-like turbulence without per-particle allocations
function sampleCurlNoise(x, y, z, t, freq, out) {
  const fx = x * freq + t * 0.7;
  const fy = y * freq - t * 0.55;
  const fz = z * freq + t * 0.63;
  out.x = Math.sin(fy * 1.7 + Math.cos(fz * 1.3)) - Math.cos(fz * 1.5 - Math.sin(fx * 1.1));
  out.y = Math.sin(fz * 1.6 + Math.cos(fx * 1.4)) - Math.cos(fx * 1.3 + Math.sin(fy * 1.2));
  out.z = Math.sin(fx * 1.8 - Math.cos(fy * 1.2)) - Math.cos(fy * 1.6 + Math.sin(fz * 1.3));
}

function evalThreeStop(stops, t) {
  if (t <= 0.5) {
    const u = t * 2.0;
    return stops[0] + (stops[1] - stops[0]) * u;
  }
  const u = (t - 0.5) * 2.0;
  return stops[1] + (stops[2] - stops[1]) * u;
}

const _tmpVecA = new THREE.Vector3();
const _tmpVecB = new THREE.Vector3();
const _tmpVecC = new THREE.Vector3();
const _tmpDir = new THREE.Vector3();
const _tmpAxis = new THREE.Vector3();
const _tmpQuat = new THREE.Quaternion();
const _tmpWorldPos = new THREE.Vector3();
const _tmpWorldQuat = new THREE.Quaternion();
const _tmpWorldScale = new THREE.Vector3();
const _tmpNoise = { x: 0, y: 0, z: 0 };
const _upAxis = new THREE.Vector3(0, 1, 0);
const _altAxis = new THREE.Vector3(1, 0, 0);

export class ParticleEmitterInstance {
  constructor(id, anchorGroup, worldContainer, spriteFactory, rawConfig = {}, resolveParentMesh = null) {
    this.id = id;
    this.anchorGroup = anchorGroup;
    this.worldContainer = worldContainer;
    this.spriteFactory = spriteFactory;
    this.resolveParentMesh = resolveParentMesh;
    this.config = normalizeParticleConfig(rawConfig);
    this.disposed = false;

    this.elapsedTime = 0;
    this.emitAccumulator = 0;
    this.burstCooldown = 0;
    this.hasBurstOnce = false;
    this.activeCount = 0;

    this.parsedColors = [];
    this._rebuildColorStops();
    this._allocatePool(this.config.maxParticles);
    this._mountPoints();

    if (this.config.playing && this.config.mode === 'burst') {
      this.triggerBurst(this.config.burstCount);
      this.hasBurstOnce = true;
      this.burstCooldown = this.config.loopInterval;
    }
  }

  _rebuildColorStops() {
    this.parsedColors = this.config.colorOverLife.map((hex) => new THREE.Color(hex));
    if (this.parsedColors.length === 0) {
      this.parsedColors.push(new THREE.Color('#ffffff'));
    }
  }

  _allocatePool(capacity) {
    if (this.geometry) {
      this.geometry.dispose();
    }
    if (this.material) {
      this.material.dispose();
    }
    if (this.points && this.points.parent) {
      this.points.parent.remove(this.points);
    }

    this.capacity = capacity;
    this.posArr = new Float32Array(capacity * 3);
    this.velArr = new Float32Array(capacity * 3);
    this.colorArr = new Float32Array(capacity * 3);
    this.sizeArr = new Float32Array(capacity);
    this.alphaArr = new Float32Array(capacity);
    this.rotArr = new Float32Array(capacity);
    this.rotVelArr = new Float32Array(capacity);
    this.ageArr = new Float32Array(capacity);
    this.lifeArr = new Float32Array(capacity);
    this.aliveArr = new Uint8Array(capacity);
    this.colorSeedArr = new Float32Array(capacity);
    this.cursor = 0;

    this.geometry = new THREE.BufferGeometry();
    this.posAttr = new THREE.BufferAttribute(this.posArr, 3);
    this.posAttr.setUsage(THREE.DynamicDrawUsage);
    this.colorAttr = new THREE.BufferAttribute(this.colorArr, 3);
    this.colorAttr.setUsage(THREE.DynamicDrawUsage);
    this.sizeAttr = new THREE.BufferAttribute(this.sizeArr, 1);
    this.sizeAttr.setUsage(THREE.DynamicDrawUsage);
    this.alphaAttr = new THREE.BufferAttribute(this.alphaArr, 1);
    this.alphaAttr.setUsage(THREE.DynamicDrawUsage);
    this.rotAttr = new THREE.BufferAttribute(this.rotArr, 1);
    this.rotAttr.setUsage(THREE.DynamicDrawUsage);

    this.geometry.setAttribute('position', this.posAttr);
    this.geometry.setAttribute('aColor', this.colorAttr);
    this.geometry.setAttribute('aSize', this.sizeAttr);
    this.geometry.setAttribute('aAlpha', this.alphaAttr);
    this.geometry.setAttribute('aRotation', this.rotAttr);

    const texture = this.spriteFactory.getTexture(this.config.sprite);
    this.material = new THREE.ShaderMaterial({
      uniforms: {
        uMap: { value: texture },
        uPixelRatio: { value: Math.min(window.devicePixelRatio || 1, 2) }
      },
      vertexShader: VERTEX_SHADER,
      fragmentShader: FRAGMENT_SHADER,
      transparent: true,
      depthWrite: false,
      blending: this.config.blending === 'additive' ? THREE.AdditiveBlending : THREE.NormalBlending
    });

    this.points = new THREE.Points(this.geometry, this.material);
    this.points.name = `ParticlePoints_${this.id}`;
    this.points.frustumCulled = false;
    this.points.renderOrder = 4;
    this.points.userData.isParticlePoints = true;
    this.points.userData.emitterId = this.id;
  }

  _mountPoints() {
    if (!this.points) return;
    if (this.points.parent) {
      this.points.parent.remove(this.points);
    }
    if (this.config.worldSpace) {
      this.worldContainer.add(this.points);
    } else {
      this.anchorGroup.add(this.points);
    }
    this.points.visible = this.anchorGroup.visible;
  }

  updateConfig(partial = {}) {
    if (this.disposed) return this.config;
    const prevCapacity = this.capacity;
    const prevWorldSpace = this.config.worldSpace;
    const prevSprite = this.config.sprite;
    const prevBlend = this.config.blending;
    const prevMode = this.config.mode;

    // If switching preset without explicit overrides, load the full preset first
    const base =
      partial && typeof partial.preset === 'string' && PARTICLE_PRESETS[partial.preset.trim().toLowerCase()]
        ? PARTICLE_PRESETS[partial.preset.trim().toLowerCase()]
        : this.config;

    this.config = normalizeParticleConfig(partial, base);
    this._rebuildColorStops();

    if (this.config.maxParticles !== prevCapacity) {
      this._allocatePool(this.config.maxParticles);
      this._mountPoints();
    } else {
      if (this.config.sprite !== prevSprite && this.material) {
        this.material.uniforms.uMap.value = this.spriteFactory.getTexture(this.config.sprite);
      }
      if (this.config.blending !== prevBlend && this.material) {
        this.material.blending =
          this.config.blending === 'additive' ? THREE.AdditiveBlending : THREE.NormalBlending;
        this.material.needsUpdate = true;
      }
      if (this.config.worldSpace !== prevWorldSpace) {
        this._mountPoints();
      }
    }

    if (this.config.mode === 'burst' && prevMode !== 'burst' && this.config.playing) {
      this.triggerBurst(this.config.burstCount);
      this.hasBurstOnce = true;
      this.burstCooldown = this.config.loopInterval;
    }

    return this.config;
  }

  setVisible(visible) {
    if (this.points) {
      this.points.visible = Boolean(visible);
    }
  }

  reset() {
    if (this.disposed) return;
    this.aliveArr.fill(0);
    this.alphaArr.fill(0);
    this.sizeArr.fill(0);
    this.activeCount = 0;
    this.emitAccumulator = 0;
    this.burstCooldown = 0;
    this.hasBurstOnce = false;
    this.alphaAttr.needsUpdate = true;
    this.sizeAttr.needsUpdate = true;
    if (this.config.playing && this.config.mode === 'burst') {
      this.triggerBurst(this.config.burstCount);
      this.hasBurstOnce = true;
      this.burstCooldown = this.config.loopInterval;
    }
  }

  triggerBurst(count = this.config.burstCount) {
    if (this.disposed) return 0;
    const n = Math.max(1, Math.min(this.capacity, Math.round(Number(count) || this.config.burstCount)));
    this.anchorGroup.updateMatrixWorld(true);
    let spawned = 0;
    for (let i = 0; i < n; i++) {
      if (this._spawnOne()) spawned++;
    }
    this._markDirty();
    return spawned;
  }

  _findFreeSlot() {
    for (let i = 0; i < this.capacity; i++) {
      const idx = (this.cursor + i) % this.capacity;
      if (this.aliveArr[idx] === 0) {
        this.cursor = (idx + 1) % this.capacity;
        return idx;
      }
    }
    // Pool full: recycle oldest/next slot for smooth continuous flow
    const idx = this.cursor;
    this.cursor = (this.cursor + 1) % this.capacity;
    return idx;
  }

  _sampleShapePosition(outPos, outNormal) {
    const cfg = this.config;
    outPos.set(0, 0, 0);
    outNormal.set(cfg.direction[0], cfg.direction[1], cfg.direction[2]);
    if (outNormal.lengthSq() < 1e-6) outNormal.set(0, 1, 0);
    else outNormal.normalize();

    if (cfg.shape === 'sphere') {
      const u = Math.random();
      const v = Math.random();
      const theta = 2 * Math.PI * u;
      const phi = Math.acos(2 * v - 1);
      const r = cfg.shapeRadius * Math.cbrt(Math.random());
      const sinPhi = Math.sin(phi);
      outPos.set(r * sinPhi * Math.cos(theta), r * Math.cos(phi), r * sinPhi * Math.sin(theta));
      if (cfg.spreadAngle >= 170 && outPos.lengthSq() > 1e-6) {
        outNormal.copy(outPos).normalize();
      }
    } else if (cfg.shape === 'box') {
      outPos.set(
        (Math.random() - 0.5) * cfg.shapeSize[0],
        (Math.random() - 0.5) * cfg.shapeSize[1],
        (Math.random() - 0.5) * cfg.shapeSize[2]
      );
    } else if (cfg.shape === 'cone') {
      const angle = Math.random() * Math.PI * 2;
      const r = cfg.shapeRadius * Math.sqrt(Math.random());
      outPos.set(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    } else if (cfg.shape === 'ring') {
      const angle = Math.random() * Math.PI * 2;
      const r = cfg.shapeRadius * (0.9 + Math.random() * 0.2);
      outPos.set(Math.cos(angle) * r, 0, Math.sin(angle) * r);
    } else if (cfg.shape === 'mesh_surface') {
      const parentMesh = typeof this.resolveParentMesh === 'function' ? this.resolveParentMesh() : null;
      const posAttr = parentMesh?.geometry?.attributes?.position;
      if (posAttr && posAttr.count >= 3) {
        const indexAttr = parentMesh.geometry.index;
        const triCount = indexAttr ? Math.floor(indexAttr.count / 3) : Math.floor(posAttr.count / 3);
        if (triCount > 0) {
          const tIdx = Math.floor(Math.random() * triCount) * 3;
          const i0 = indexAttr ? indexAttr.getX(tIdx) : tIdx;
          const i1 = indexAttr ? indexAttr.getX(tIdx + 1) : tIdx + 1;
          const i2 = indexAttr ? indexAttr.getX(tIdx + 2) : tIdx + 2;
          _tmpVecA.fromBufferAttribute(posAttr, i0);
          _tmpVecB.fromBufferAttribute(posAttr, i1);
          _tmpVecC.fromBufferAttribute(posAttr, i2);

          let r1 = Math.random();
          let r2 = Math.random();
          if (r1 + r2 > 1) {
            r1 = 1 - r1;
            r2 = 1 - r2;
          }
          const r0 = 1 - r1 - r2;
          outPos.set(
            _tmpVecA.x * r0 + _tmpVecB.x * r1 + _tmpVecC.x * r2,
            _tmpVecA.y * r0 + _tmpVecB.y * r1 + _tmpVecC.y * r2,
            _tmpVecA.z * r0 + _tmpVecB.z * r1 + _tmpVecC.z * r2
          );
          _tmpVecB.sub(_tmpVecA);
          _tmpVecC.sub(_tmpVecA);
          outNormal.crossVectors(_tmpVecB, _tmpVecC);
          if (outNormal.lengthSq() > 1e-6) outNormal.normalize();
          else outNormal.set(0, 1, 0);

          parentMesh.updateMatrixWorld(true);
          if (cfg.worldSpace) {
            outPos.applyMatrix4(parentMesh.matrixWorld);
            outNormal.transformDirection(parentMesh.matrixWorld);
            return true; // already in world space
          }
          return false;
        }
      }
      // Fallback to sphere if no parent mesh is attached
      const angle = Math.random() * Math.PI * 2;
      const phi = Math.acos(2 * Math.random() - 1);
      const r = cfg.shapeRadius;
      outPos.set(r * Math.sin(phi) * Math.cos(angle), r * Math.cos(phi), r * Math.sin(phi) * Math.sin(angle));
    }
    return false;
  }

  _spawnOne() {
    const idx = this._findFreeSlot();
    const cfg = this.config;

    const alreadyWorld = this._sampleShapePosition(_tmpVecA, _tmpDir);

    // Apply spread cone around base direction
    const spreadRad = (cfg.spreadAngle * Math.PI) / 180;
    if (spreadRad >= Math.PI - 0.01) {
      const u = Math.random();
      const v = Math.random();
      const theta = 2 * Math.PI * u;
      const phi = Math.acos(2 * v - 1);
      _tmpDir.set(Math.sin(phi) * Math.cos(theta), Math.cos(phi), Math.sin(phi) * Math.sin(theta));
    } else if (spreadRad > 0.001) {
      const phi = Math.random() * spreadRad;
      const theta = Math.random() * Math.PI * 2;
      const refAxis = Math.abs(_tmpDir.y) < 0.95 ? _upAxis : _altAxis;
      _tmpAxis.crossVectors(_tmpDir, refAxis).normalize();
      _tmpQuat.setFromAxisAngle(_tmpAxis, phi);
      _tmpDir.applyQuaternion(_tmpQuat);
      _tmpQuat.setFromAxisAngle(_tmpAxis.crossVectors(_tmpDir, _tmpAxis).normalize(), 0);
      // Spin randomly around original axis using Rodrigues via a fresh perp twist
      _tmpVecB.set(cfg.direction[0], cfg.direction[1], cfg.direction[2]);
      if (_tmpVecB.lengthSq() < 1e-6) _tmpVecB.set(0, 1, 0);
      else _tmpVecB.normalize();
      _tmpQuat.setFromAxisAngle(_tmpVecB, theta);
      _tmpDir.applyQuaternion(_tmpQuat).normalize();
    }

    const spd = cfg.speed[0] + Math.random() * Math.max(0, cfg.speed[1] - cfg.speed[0]);
    _tmpDir.multiplyScalar(spd);

    if (cfg.worldSpace && !alreadyWorld) {
      this.anchorGroup.matrixWorld.decompose(_tmpWorldPos, _tmpWorldQuat, _tmpWorldScale);
      _tmpVecA.multiply(_tmpWorldScale).applyQuaternion(_tmpWorldQuat).add(_tmpWorldPos);
      _tmpDir.applyQuaternion(_tmpWorldQuat);
    }

    const i3 = idx * 3;
    this.posArr[i3] = _tmpVecA.x;
    this.posArr[i3 + 1] = _tmpVecA.y;
    this.posArr[i3 + 2] = _tmpVecA.z;

    this.velArr[i3] = _tmpDir.x;
    this.velArr[i3 + 1] = _tmpDir.y;
    this.velArr[i3 + 2] = _tmpDir.z;

    const life = cfg.lifetime[0] + Math.random() * Math.max(0.01, cfg.lifetime[1] - cfg.lifetime[0]);
    this.ageArr[idx] = 0;
    this.lifeArr[idx] = life;
    this.aliveArr[idx] = 1;
    this.rotArr[idx] = Math.random() * Math.PI * 2;
    this.rotVelArr[idx] = cfg.rotationSpeed * (0.5 + Math.random());
    this.colorSeedArr[idx] = Math.random();

    this._applyVisuals(idx, 0);
    return true;
  }

  _applyVisuals(idx, t) {
    const cfg = this.config;
    this.sizeArr[idx] = Math.max(0.01, evalThreeStop(cfg.sizeOverLife, t));
    this.alphaArr[idx] = clamp(evalThreeStop(cfg.opacityOverLife, t), 0, 1);

    const stops = this.parsedColors;
    const i3 = idx * 3;
    if (cfg.preset === 'confetti' && stops.length > 2) {
      // Confetti keeps a vibrant per-particle color picked from the palette
      const cIdx = Math.min(stops.length - 1, Math.floor(this.colorSeedArr[idx] * stops.length));
      const c = stops[cIdx];
      this.colorArr[i3] = c.r;
      this.colorArr[i3 + 1] = c.g;
      this.colorArr[i3 + 2] = c.b;
      return;
    }

    if (stops.length === 1) {
      const c = stops[0];
      this.colorArr[i3] = c.r;
      this.colorArr[i3 + 1] = c.g;
      this.colorArr[i3 + 2] = c.b;
      return;
    }

    const scaled = t * (stops.length - 1);
    const seg = Math.min(stops.length - 2, Math.floor(scaled));
    const localT = scaled - seg;
    const cA = stops[seg];
    const cB = stops[seg + 1];
    this.colorArr[i3] = cA.r + (cB.r - cA.r) * localT;
    this.colorArr[i3 + 1] = cA.g + (cB.g - cA.g) * localT;
    this.colorArr[i3 + 2] = cA.b + (cB.b - cA.b) * localT;
  }

  update(dt) {
    if (this.disposed) return;
    if (this.points) {
      this.points.visible = this.anchorGroup.visible;
    }
    if (!this.anchorGroup.visible) return;

    const cfg = this.config;
    const step = Math.min(Math.max(dt, 0), 0.05);
    if (step <= 0) return;

    this.elapsedTime += step;

    if (cfg.playing) {
      this.anchorGroup.updateMatrixWorld(true);
      if (cfg.mode === 'continuous' && cfg.rate > 0) {
        this.emitAccumulator += cfg.rate * step;
        const toSpawn = Math.min(Math.floor(this.emitAccumulator), 40);
        if (toSpawn > 0) {
          this.emitAccumulator -= toSpawn;
          for (let i = 0; i < toSpawn; i++) {
            this._spawnOne();
          }
        }
      } else if (cfg.mode === 'burst') {
        if (!this.hasBurstOnce) {
          this.triggerBurst(cfg.burstCount);
          this.hasBurstOnce = true;
          this.burstCooldown = cfg.loopInterval;
        } else if (cfg.loop) {
          this.burstCooldown -= step;
          if (this.burstCooldown <= 0) {
            this.triggerBurst(cfg.burstCount);
            this.burstCooldown = cfg.loopInterval;
          }
        }
      }
    }

    const gx = cfg.gravity[0];
    const gy = cfg.gravity[1];
    const gz = cfg.gravity[2];
    const dragFactor = Math.max(0, 1 - cfg.drag * step);
    const turbStrength = cfg.turbulence.strength;
    const turbFreq = cfg.turbulence.frequency;
    const useFloor = cfg.floorCollision.enabled;
    const floorY = cfg.floorCollision.floorY;
    const bounce = cfg.floorCollision.bounciness;

    let alive = 0;
    for (let i = 0; i < this.capacity; i++) {
      if (this.aliveArr[i] === 0) continue;

      const age = this.ageArr[i] + step;
      const life = this.lifeArr[i];
      if (age >= life) {
        this.aliveArr[i] = 0;
        this.alphaArr[i] = 0;
        this.sizeArr[i] = 0;
        continue;
      }

      alive++;
      this.ageArr[i] = age;
      const t = clamp(age / life, 0, 1);
      const i3 = i * 3;

      let vx = this.velArr[i3] + gx * step;
      let vy = this.velArr[i3 + 1] + gy * step;
      let vz = this.velArr[i3 + 2] + gz * step;

      if (turbStrength > 0.001) {
        sampleCurlNoise(
          this.posArr[i3],
          this.posArr[i3 + 1],
          this.posArr[i3 + 2],
          this.elapsedTime,
          turbFreq,
          _tmpNoise
        );
        vx += _tmpNoise.x * turbStrength * step;
        vy += _tmpNoise.y * turbStrength * step;
        vz += _tmpNoise.z * turbStrength * step;
      }

      vx *= dragFactor;
      vy *= dragFactor;
      vz *= dragFactor;

      let px = this.posArr[i3] + vx * step;
      let py = this.posArr[i3 + 1] + vy * step;
      let pz = this.posArr[i3 + 2] + vz * step;

      if (useFloor && py < floorY) {
        py = floorY;
        if (vy < 0) {
          vy = -vy * bounce;
          vx *= 0.82;
          vz *= 0.82;
        }
      }

      this.posArr[i3] = px;
      this.posArr[i3 + 1] = py;
      this.posArr[i3 + 2] = pz;

      this.velArr[i3] = vx;
      this.velArr[i3 + 1] = vy;
      this.velArr[i3 + 2] = vz;

      this.rotArr[i] += this.rotVelArr[i] * step;
      this._applyVisuals(i, t);
    }

    this.activeCount = alive;
    this._markDirty();
  }

  _markDirty() {
    this.posAttr.needsUpdate = true;
    this.colorAttr.needsUpdate = true;
    this.sizeAttr.needsUpdate = true;
    this.alphaAttr.needsUpdate = true;
    this.rotAttr.needsUpdate = true;
  }

  getSerializedConfig() {
    return JSON.parse(JSON.stringify(this.config));
  }

  dispose() {
    if (this.disposed) return;
    this.disposed = true;
    if (this.points && this.points.parent) {
      this.points.parent.remove(this.points);
    }
    if (this.geometry) {
      this.geometry.dispose();
      this.geometry = null;
    }
    if (this.material) {
      this.material.dispose();
      this.material = null;
    }
    this.points = null;
  }
}

export class ParticleSystemManager {
  constructor(sceneManager) {
    this.sceneManager = sceneManager;
    this.spriteFactory = new ParticleSpriteFactory();
    this.worldContainer = new THREE.Group();
    this.worldContainer.name = 'ParticleWorldContainer';
    this.sceneManager.scene.add(this.worldContainer);
    this.emitters = new Map();
  }

  registerEmitter(id, anchorGroup, rawConfig = {}) {
    if (this.emitters.has(id)) {
      this.unregisterEmitter(id);
    }
    const resolveParentMesh = () => {
      const rec = this.sceneManager.records.get(id);
      if (!rec || !rec.meta.parentId) return null;
      const parentRec = this.sceneManager.records.get(rec.meta.parentId);
      if (parentRec && parentRec.object3d && parentRec.object3d.isMesh) {
        return parentRec.object3d;
      }
      return null;
    };
    const instance = new ParticleEmitterInstance(
      id,
      anchorGroup,
      this.worldContainer,
      this.spriteFactory,
      rawConfig,
      resolveParentMesh
    );
    this.emitters.set(id, instance);
    return instance;
  }

  getEmitter(id) {
    return this.emitters.get(id) || null;
  }

  updateEmitterConfig(id, partialConfig = {}) {
    const inst = this.emitters.get(id);
    if (!inst) return null;
    return inst.updateConfig(partialConfig);
  }

  triggerBurst(id, count) {
    const inst = this.emitters.get(id);
    if (!inst) return 0;
    return inst.triggerBurst(count);
  }

  resetEmitter(id) {
    const inst = this.emitters.get(id);
    if (!inst) return false;
    inst.reset();
    return true;
  }

  setEmitterVisibility(id, visible) {
    const inst = this.emitters.get(id);
    if (inst) inst.setVisible(visible);
  }

  unregisterEmitter(id) {
    const inst = this.emitters.get(id);
    if (!inst) return;
    inst.dispose();
    this.emitters.delete(id);
  }

  clearAll() {
    for (const inst of this.emitters.values()) {
      inst.dispose();
    }
    this.emitters.clear();
  }

  update(dt) {
    if (this.emitters.size === 0) return;
    for (const inst of this.emitters.values()) {
      inst.update(dt);
    }
  }

  getStats() {
    let totalActive = 0;
    for (const inst of this.emitters.values()) {
      totalActive += inst.activeCount;
    }
    return {
      emitterCount: this.emitters.size,
      activeParticles: totalActive
    };
  }

  dispose() {
    this.clearAll();
    this.spriteFactory.disposeAll();
    if (this.worldContainer.parent) {
      this.worldContainer.parent.remove(this.worldContainer);
    }
  }
}
