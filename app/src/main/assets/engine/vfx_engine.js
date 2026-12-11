import * as THREE from 'three';

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function round3(v) {
  return Math.round((Number(v) || 0) * 1000) / 1000;
}

function sanitizeHex(hex, fallback = '#FFFFFF') {
  if (typeof hex !== 'string') return fallback;
  const trimmed = hex.trim();
  const normalized = trimmed.startsWith('#') ? trimmed : `#${trimmed}`;
  return /^#[0-9A-Fa-f]{6}$/.test(normalized) ? normalized.toUpperCase() : fallback;
}

function parseVec3(val, fallback = { x: 0, y: 0, z: 0 }) {
  if (Array.isArray(val) && val.length >= 3) {
    return { x: Number(val[0]) || 0, y: Number(val[1]) || 0, z: Number(val[2]) || 0 };
  }
  if (val && typeof val === 'object') {
    return { x: Number(val.x) || 0, y: Number(val.y) || 0, z: Number(val.z) || 0 };
  }
  return { ...fallback };
}

function mulberry32(seed) {
  let a = (seed >>> 0) || 1;
  return function () {
    a |= 0;
    a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function createProceduralSpriteTexture(kind) {
  const size = 64;
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  const cx = size * 0.5;
  const cy = size * 0.5;

  ctx.clearRect(0, 0, size, size);

  if (kind === 'spark') {
    const grad = ctx.createRadialGradient(cx, cy, 1, cx, cy, 30);
    grad.addColorStop(0, 'rgba(255,255,255,1)');
    grad.addColorStop(0.25, 'rgba(255,255,255,0.92)');
    grad.addColorStop(0.65, 'rgba(255,255,255,0.22)');
    grad.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.ellipse(cx, cy, 28, 10, 0, 0, Math.PI * 2);
    ctx.fill();
    ctx.beginPath();
    ctx.arc(cx, cy, 10, 0, Math.PI * 2);
    ctx.fill();
  } else if (kind === 'smoke_puff') {
    const blobs = [
      [cx, cy, 24, 0.55],
      [cx - 8, cy - 5, 16, 0.38],
      [cx + 9, cy - 4, 17, 0.35],
      [cx - 4, cy + 8, 16, 0.34],
      [cx + 6, cy + 6, 15, 0.32]
    ];
    for (const [bx, by, r, alpha] of blobs) {
      const g = ctx.createRadialGradient(bx, by, 1, bx, by, r);
      g.addColorStop(0, `rgba(255,255,255,${alpha})`);
      g.addColorStop(0.6, `rgba(240,240,245,${alpha * 0.45})`);
      g.addColorStop(1, 'rgba(255,255,255,0)');
      ctx.fillStyle = g;
      ctx.beginPath();
      ctx.arc(bx, by, r, 0, Math.PI * 2);
      ctx.fill();
    }
  } else if (kind === 'shockwave_ring') {
    const g = ctx.createRadialGradient(cx, cy, 14, cx, cy, 30);
    g.addColorStop(0, 'rgba(255,255,255,0)');
    g.addColorStop(0.55, 'rgba(255,255,255,0.2)');
    g.addColorStop(0.8, 'rgba(255,255,255,1)');
    g.addColorStop(0.95, 'rgba(255,255,255,0.35)');
    g.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.arc(cx, cy, 30, 0, Math.PI * 2);
    ctx.fill();
  } else if (kind === 'star') {
    ctx.save();
    ctx.translate(cx, cy);
    ctx.fillStyle = 'rgba(255,255,255,0.98)';
    for (let i = 0; i < 4; i++) {
      ctx.beginPath();
      ctx.ellipse(0, 0, 29, 3.6, (i * Math.PI) / 2, 0, Math.PI * 2);
      ctx.fill();
    }
    const core = ctx.createRadialGradient(0, 0, 1, 0, 0, 16);
    core.addColorStop(0, 'rgba(255,255,255,1)');
    core.addColorStop(0.5, 'rgba(255,255,255,0.65)');
    core.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = core;
    ctx.beginPath();
    ctx.arc(0, 0, 16, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
  } else if (kind === 'debris_chunk') {
    ctx.fillStyle = 'rgba(255,255,255,0.95)';
    ctx.beginPath();
    ctx.moveTo(cx - 16, cy - 10);
    ctx.lineTo(cx + 6, cy - 20);
    ctx.lineTo(cx + 20, cy + 4);
    ctx.lineTo(cx - 4, cy + 19);
    ctx.lineTo(cx - 19, cy + 7);
    ctx.closePath();
    ctx.fill();
  } else {
    // soft_glow default
    const grad = ctx.createRadialGradient(cx, cy, 1, cx, cy, 30);
    grad.addColorStop(0, 'rgba(255,255,255,1)');
    grad.addColorStop(0.3, 'rgba(255,255,255,0.75)');
    grad.addColorStop(0.7, 'rgba(255,255,255,0.18)');
    grad.addColorStop(1, 'rgba(255,255,255,0)');
    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.arc(cx, cy, 30, 0, Math.PI * 2);
    ctx.fill();
  }

  const tex = new THREE.CanvasTexture(canvas);
  tex.needsUpdate = true;
  tex.colorSpace = THREE.SRGBColorSpace;
  return tex;
}

const PARTICLE_VERT_SHADER = `
  attribute float aSize;
  attribute vec3 aColor;
  attribute float aAlpha;
  varying vec3 vColor;
  varying float vAlpha;
  uniform float uPixelScale;

  void main() {
    vColor = aColor;
    vAlpha = aAlpha;
    vec4 mvPosition = modelViewMatrix * vec4(position, 1.0);
    float dist = max(0.35, -mvPosition.z);
    gl_PointSize = clamp(aSize * uPixelScale / dist, 1.0, 220.0);
    gl_Position = projectionMatrix * mvPosition;
  }
`;

const PARTICLE_FRAG_SHADER = `
  uniform sampler2D uSprite;
  varying vec3 vColor;
  varying float vAlpha;

  void main() {
    if (vAlpha <= 0.004) discard;
    vec4 tex = texture2D(uSprite, gl_PointCoord);
    float alpha = tex.a * vAlpha;
    if (alpha <= 0.004) discard;
    gl_FragColor = vec4(vColor * tex.rgb, alpha);
  }
`;

const BEAM_VERT_SHADER = `
  varying vec2 vUv;
  void main() {
    vUv = uv;
    gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
  }
`;

const BEAM_FRAG_SHADER = `
  uniform float uTime;
  uniform float uOpacity;
  uniform vec3 uColor;
  uniform vec3 uCoreColor;
  varying vec2 vUv;

  void main() {
    float edge = sin(vUv.x * 3.14159265);
    float pulse = 0.78 + 0.22 * sin(vUv.y * 28.0 - uTime * 18.0);
    float flow = 0.65 + 0.35 * sin(vUv.y * 12.0 - uTime * 26.0 + sin(vUv.x * 6.283) * 0.8);
    float coreMask = smoothstep(0.55, 0.96, edge);
    vec3 col = mix(uColor * pulse * flow, uCoreColor * 1.4, coreMask);
    float endFade = smoothstep(0.0, 0.06, vUv.y) * smoothstep(1.0, 0.94, vUv.y);
    float alpha = pow(edge, 1.35) * endFade * uOpacity;
    if (alpha <= 0.01) discard;
    gl_FragColor = vec4(col, alpha);
  }
`;

const SLASH_VERT_SHADER = `
  varying vec2 vUv;
  void main() {
    vUv = uv;
    gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
  }
`;

const SLASH_FRAG_SHADER = `
  uniform float uProgress;
  uniform vec3 uColor;
  uniform vec3 uTipColor;
  varying vec2 vUv;

  void main() {
    // vUv.x runs 0..1 along arc sweep, vUv.y runs 0..1 inner..outer radius
    float head = uProgress;
    float tail = max(0.0, head - 0.55);
    float inArc = step(tail, vUv.x) * step(vUv.x, head);
    float arcAlpha = smoothstep(tail, head, vUv.x);
    float radialBlade = smoothstep(0.0, 0.35, vUv.y) * smoothstep(1.0, 0.72, vUv.y);
    float tipBoost = smoothstep(max(0.0, head - 0.14), head, vUv.x);
    vec3 col = mix(uColor, uTipColor * 1.5, tipBoost);
    float alpha = inArc * arcAlpha * radialBlade * (1.0 - smoothstep(0.75, 1.0, uProgress));
    if (alpha <= 0.01) discard;
    gl_FragColor = vec4(col, alpha);
  }
`;

const QUAD_VERT_SHADER = `
  varying vec2 vUv;
  void main() {
    vUv = uv;
    gl_Position = vec4(position.xy, 0.0, 1.0);
  }
`;

const BRIGHT_PASS_FRAG_SHADER = `
  uniform sampler2D tDiffuse;
  uniform float uThreshold;
  varying vec2 vUv;

  void main() {
    vec4 tex = texture2D(tDiffuse, vUv);
    float luma = dot(tex.rgb, vec3(0.2126, 0.7152, 0.0722));
    float contrib = max(0.0, luma - uThreshold) / max(1.0 - uThreshold, 0.05);
    gl_FragColor = vec4(tex.rgb * clamp(contrib * 1.4, 0.0, 2.0), tex.a);
  }
`;

const BLUR_FRAG_SHADER = `
  uniform sampler2D tDiffuse;
  uniform vec2 uTexelStep;
  varying vec2 vUv;

  void main() {
    vec3 sum = vec3(0.0);
    sum += texture2D(tDiffuse, vUv - uTexelStep * 2.0).rgb * 0.12;
    sum += texture2D(tDiffuse, vUv - uTexelStep * 1.0).rgb * 0.22;
    sum += texture2D(tDiffuse, vUv).rgb * 0.32;
    sum += texture2D(tDiffuse, vUv + uTexelStep * 1.0).rgb * 0.22;
    sum += texture2D(tDiffuse, vUv + uTexelStep * 2.0).rgb * 0.12;
    gl_FragColor = vec4(sum, 1.0);
  }
`;

const COMPOSITE_FRAG_SHADER = `
  uniform sampler2D tScene;
  uniform sampler2D tBloom;
  uniform float uBloomEnabled;
  uniform float uBloomStrength;
  uniform float uVignette;
  uniform float uChromatic;
  uniform float uImpactMode; // 0=none, 1=white_flash, 2=bw_high_contrast, 3=color_tint
  uniform vec3 uImpactColor;
  varying vec2 vUv;

  void main() {
    vec2 centerOffset = vUv - vec2(0.5);
    vec3 baseCol;
    if (uChromatic > 0.0005) {
      vec2 caShift = centerOffset * (uChromatic * 0.025);
      float r = texture2D(tScene, vUv + caShift).r;
      float g = texture2D(tScene, vUv).g;
      float b = texture2D(tScene, vUv - caShift).b;
      baseCol = vec3(r, g, b);
    } else {
      baseCol = texture2D(tScene, vUv).rgb;
    }

    if (uBloomEnabled > 0.5) {
      vec3 bloomCol = texture2D(tBloom, vUv).rgb;
      baseCol += bloomCol * uBloomStrength;
    }

    if (uVignette > 0.001) {
      float dist = length(centerOffset) * 1.4142;
      float vig = smoothstep(0.35, 1.15, dist);
      baseCol *= mix(1.0, 1.0 - uVignette * 0.72, vig);
    }

    if (uImpactMode > 0.5 && uImpactMode < 1.5) {
      baseCol = mix(baseCol, vec3(1.0), 0.88);
    } else if (uImpactMode >= 1.5 && uImpactMode < 2.5) {
      float lum = dot(baseCol, vec3(0.299, 0.587, 0.114));
      float bw = step(0.42, lum);
      baseCol = vec3(bw);
    } else if (uImpactMode >= 2.5) {
      baseCol = mix(baseCol, uImpactColor, 0.65);
    }

    gl_FragColor = vec4(clamp(baseCol, 0.0, 1.0), 1.0);
  }
`;

function sampleColorGradient(stops, t, outColor) {
  if (!stops || stops.length === 0) {
    outColor.set('#FFFFFF');
    return;
  }
  if (stops.length === 1 || t <= 0) {
    outColor.set(stops[0]);
    return;
  }
  if (t >= 1) {
    outColor.set(stops[stops.length - 1]);
    return;
  }
  const scaled = t * (stops.length - 1);
  const idx = Math.min(stops.length - 2, Math.floor(scaled));
  const frac = scaled - idx;
  const c0 = new THREE.Color(stops[idx]);
  const c1 = new THREE.Color(stops[idx + 1]);
  outColor.copy(c0).lerp(c1, frac);
}

function sampleScalarStops(stops, t, fallback = 1) {
  if (!Array.isArray(stops) || stops.length === 0) return fallback;
  if (stops.length === 1 || t <= 0) return Number(stops[0]) || 0;
  if (t >= 1) return Number(stops[stops.length - 1]) || 0;
  const scaled = t * (stops.length - 1);
  const idx = Math.min(stops.length - 2, Math.floor(scaled));
  const frac = scaled - idx;
  const v0 = Number(stops[idx]) || 0;
  const v1 = Number(stops[idx + 1]) || 0;
  return v0 + (v1 - v0) * frac;
}

/**
 * Lightweight half-resolution Bloom + Vignette + Chromatic Aberration + Impact Frame compositor.
 */
class PostProcessPipeline {
  constructor(renderer) {
    this.renderer = renderer;
    this.bloomEnabled = false;
    this.bloomStrength = 0.75;
    this.bloomThreshold = 0.72;
    this.vignette = 0.0;
    this.chromaticAberration = 0.0;

    this.width = 0;
    this.height = 0;
    this.sceneRT = null;
    this.brightRT = null;
    this.blurRT = null;

    this.quadCamera = new THREE.OrthographicCamera(-1, 1, 1, -1, 0, 1);
    this.quadGeom = new THREE.PlaneGeometry(2, 2);

    this.brightMat = new THREE.ShaderMaterial({
      vertexShader: QUAD_VERT_SHADER,
      fragmentShader: BRIGHT_PASS_FRAG_SHADER,
      uniforms: {
        tDiffuse: { value: null },
        uThreshold: { value: 0.72 }
      },
      depthTest: false,
      depthWrite: false
    });
    this.blurMat = new THREE.ShaderMaterial({
      vertexShader: QUAD_VERT_SHADER,
      fragmentShader: BLUR_FRAG_SHADER,
      uniforms: {
        tDiffuse: { value: null },
        uTexelStep: { value: new THREE.Vector2(1 / 256, 0) }
      },
      depthTest: false,
      depthWrite: false
    });
    this.compositeMat = new THREE.ShaderMaterial({
      vertexShader: QUAD_VERT_SHADER,
      fragmentShader: COMPOSITE_FRAG_SHADER,
      uniforms: {
        tScene: { value: null },
        tBloom: { value: null },
        uBloomEnabled: { value: 0 },
        uBloomStrength: { value: 0.75 },
        uVignette: { value: 0 },
        uChromatic: { value: 0 },
        uImpactMode: { value: 0 },
        uImpactColor: { value: new THREE.Color('#FFFFFF') }
      },
      depthTest: false,
      depthWrite: false
    });

    this.quadMesh = new THREE.Mesh(this.quadGeom, this.compositeMat);
    this.quadMesh.frustumCulled = false;
    this.quadScene = new THREE.Scene();
    this.quadScene.add(this.quadMesh);
  }

  isActive(activeImpactFrame) {
    return (
      this.bloomEnabled ||
      this.vignette > 0.002 ||
      this.chromaticAberration > 0.002 ||
      Boolean(activeImpactFrame)
    );
  }

  ensureTargets(w, h) {
    const safeW = Math.max(64, Math.round(w));
    const safeH = Math.max(64, Math.round(h));
    if (this.sceneRT && this.width === safeW && this.height === safeH) {
      return;
    }
    this.disposeTargets();
    this.width = safeW;
    this.height = safeH;

    const opts = {
      minFilter: THREE.LinearFilter,
      magFilter: THREE.LinearFilter,
      format: THREE.RGBAFormat,
      type: THREE.UnsignedByteType
    };
    this.sceneRT = new THREE.WebGLRenderTarget(safeW, safeH, { ...opts, depthBuffer: true });
    const halfW = Math.max(32, Math.floor(safeW / 2));
    const halfH = Math.max(32, Math.floor(safeH / 2));
    this.brightRT = new THREE.WebGLRenderTarget(halfW, halfH, { ...opts, depthBuffer: false });
    this.blurRT = new THREE.WebGLRenderTarget(halfW, halfH, { ...opts, depthBuffer: false });
  }

  disposeTargets() {
    if (this.sceneRT) { this.sceneRT.dispose(); this.sceneRT = null; }
    if (this.brightRT) { this.brightRT.dispose(); this.brightRT = null; }
    if (this.blurRT) { this.blurRT.dispose(); this.blurRT = null; }
    this.width = 0;
    this.height = 0;
  }

  render(scene, camera, activeImpactFrame = null) {
    const size = new THREE.Vector2();
    this.renderer.getDrawingBufferSize(size);
    const w = Math.max(64, Math.round(size.x));
    const h = Math.max(64, Math.round(size.y));

    if (!this.isActive(activeImpactFrame)) {
      this.renderer.render(scene, camera);
      return;
    }

    this.ensureTargets(w, h);
    const prevTarget = this.renderer.getRenderTarget();

    // 1. Render scene to offscreen target
    this.renderer.setRenderTarget(this.sceneRT);
    this.renderer.clear(true, true, true);
    this.renderer.render(scene, camera);

    // 2. Half-res Bloom pass if enabled
    if (this.bloomEnabled) {
      this.brightMat.uniforms.tDiffuse.value = this.sceneRT.texture;
      this.brightMat.uniforms.uThreshold.value = this.bloomThreshold;
      this.quadMesh.material = this.brightMat;
      this.renderer.setRenderTarget(this.brightRT);
      this.renderer.render(this.quadScene, this.quadCamera);

      const hw = Math.max(32, this.brightRT.width);
      const hh = Math.max(32, this.brightRT.height);

      // Horizontal blur brightRT -> blurRT
      this.blurMat.uniforms.tDiffuse.value = this.brightRT.texture;
      this.blurMat.uniforms.uTexelStep.value.set(1.35 / hw, 0);
      this.quadMesh.material = this.blurMat;
      this.renderer.setRenderTarget(this.blurRT);
      this.renderer.render(this.quadScene, this.quadCamera);

      // Vertical blur blurRT -> brightRT
      this.blurMat.uniforms.tDiffuse.value = this.blurRT.texture;
      this.blurMat.uniforms.uTexelStep.value.set(0, 1.35 / hh);
      this.quadMesh.material = this.blurMat;
      this.renderer.setRenderTarget(this.brightRT);
      this.renderer.render(this.quadScene, this.quadCamera);
    }

    // 3. Final composite to target (usually screen null)
    let impactCode = 0;
    if (activeImpactFrame) {
      if (activeImpactFrame.mode === 'white_flash') impactCode = 1;
      else if (activeImpactFrame.mode === 'bw_high_contrast') impactCode = 2;
      else impactCode = 3;
      this.compositeMat.uniforms.uImpactColor.value.set(activeImpactFrame.colorHex || '#FF4422');
    }

    this.compositeMat.uniforms.tScene.value = this.sceneRT.texture;
    this.compositeMat.uniforms.tBloom.value = this.brightRT.texture;
    this.compositeMat.uniforms.uBloomEnabled.value = this.bloomEnabled ? 1 : 0;
    this.compositeMat.uniforms.uBloomStrength.value = this.bloomStrength;
    this.compositeMat.uniforms.uVignette.value = this.vignette;
    this.compositeMat.uniforms.uChromatic.value = this.chromaticAberration;
    this.compositeMat.uniforms.uImpactMode.value = impactCode;

    this.quadMesh.material = this.compositeMat;
    this.renderer.setRenderTarget(prevTarget);
    this.renderer.render(this.quadScene, this.quadCamera);
  }

  dispose() {
    this.disposeTargets();
    this.quadGeom.dispose();
    this.brightMat.dispose();
    this.blurMat.dispose();
    this.compositeMat.dispose();
  }
}

/**
 * Deterministic, mobile-optimized VFX Studio Engine.
 * Supports GPU-pooled procedural particles, GLSL beams/trails/slash arcs,
 * camera shake, anime impact frames, half-res Bloom/Vignette/CA, and 7 layered presets.
 */
export class VfxEngine {
  constructor(deps) {
    this.scene = deps.scene;
    this.renderer = deps.renderer;
    this.sceneManager = deps.sceneManager;
    this.animationEngine = deps.animationEngine;

    this.vfxRoot = new THREE.Group();
    this.vfxRoot.name = '__vfx_studio_root__';
    this.scene.add(this.vfxRoot);

    this.spriteTextures = new Map();
    this.emitters = new Map();
    this.meshEffects = new Map(); // beams, trails, slash_arcs
    this.cameraShakes = new Map();
    this.impactFrames = new Map();
    this.idCounter = 1;

    this.postProcess = new PostProcessPipeline(this.renderer);
    this.impactOverlayEl = document.getElementById('vfx-impact-overlay');

    this._shakeActiveOffset = new THREE.Vector3();
    this._savedCamPos = new THREE.Vector3();
    this._savedCamTarget = new THREE.Vector3();
    this._hasShakeApplied = false;
    this._lastEvaluatedFrame = 0;
    this._lastFps = 30;
    this._activeImpactFrame = null;
  }

  _nextId(prefix = 'vfx') {
    let id;
    do {
      id = `${prefix}_${this.idCounter}`;
      this.idCounter += 1;
    } while (
      this.emitters.has(id) ||
      this.meshEffects.has(id) ||
      this.cameraShakes.has(id) ||
      this.impactFrames.has(id)
    );
    return id;
  }

  _getSpriteTexture(spriteKind) {
    const kind = ['soft_glow', 'spark', 'smoke_puff', 'shockwave_ring', 'star', 'debris_chunk'].includes(spriteKind)
      ? spriteKind
      : 'soft_glow';
    if (!this.spriteTextures.has(kind)) {
      this.spriteTextures.set(kind, createProceduralSpriteTexture(kind));
    }
    return this.spriteTextures.get(kind);
  }

  _normalizeEmitterConfig(raw = {}) {
    const count = Math.round(clamp(raw.particle_count ?? raw.particleCount ?? raw.count, 4, 1000, 120));
    const mode = String(raw.mode || 'burst').toLowerCase() === 'stream' ? 'stream' : 'burst';
    const shape = ['point', 'sphere', 'cone', 'ring'].includes(String(raw.shape || '').toLowerCase())
      ? String(raw.shape).toLowerCase()
      : 'sphere';
    const blending = String(raw.blending || 'additive').toLowerCase() === 'normal' ? 'normal' : 'additive';
    const sprite = String(raw.sprite || 'soft_glow').toLowerCase();

    const sizeStops = Array.isArray(raw.size_over_life ?? raw.sizeOverLife)
      ? (raw.size_over_life ?? raw.sizeOverLife).map((n) => clamp(n, 0.01, 20, 0.4))
      : [0.35, 0.65, 0.05];
    const colorStops = Array.isArray(raw.color_over_life ?? raw.colorOverLife) && (raw.color_over_life ?? raw.colorOverLife).length > 0
      ? (raw.color_over_life ?? raw.colorOverLife).map((c) => sanitizeHex(c, '#FF8833'))
      : ['#FFF3B0', '#FF7A18', '#5E1B0C'];
    const opacityStops = Array.isArray(raw.opacity_over_life ?? raw.opacityOverLife)
      ? (raw.opacity_over_life ?? raw.opacityOverLife).map((n) => clamp(n, 0, 1, 0.8))
      : [1.0, 0.7, 0.0];

    return {
      id: raw.id || this._nextId('emit'),
      name: raw.name || 'Particle Emitter',
      presetGroup: raw.presetGroup || raw.preset_group || null,
      mode,
      triggerFrame: Math.max(0, Math.round(Number(raw.trigger_frame ?? raw.triggerFrame ?? 0) || 0)),
      durationFrames: Math.max(1, Math.round(Number(raw.duration_frames ?? raw.durationFrames ?? 60) || 60)),
      lifetimeFrames: Math.max(2, Math.round(Number(raw.lifetime_frames ?? raw.lifetimeFrames ?? 45) || 45)),
      particleCount: count,
      shape,
      shapeRadius: clamp(raw.shape_radius ?? raw.shapeRadius, 0.01, 20, 0.4),
      position: parseVec3(raw.position, { x: 0, y: 0.5, z: 0 }),
      velocity: parseVec3(raw.velocity, { x: 0, y: 2.2, z: 0 }),
      speed: clamp(raw.speed, 0, 40, 2.5),
      spread: clamp(raw.spread, 0, 3.14, 0.85),
      gravity: clamp(raw.gravity, -30, 30, -2.5),
      drag: clamp(raw.drag, 0, 8, 0.6),
      sizeOverLife: sizeStops,
      colorOverLife: colorStops,
      opacityOverLife: opacityStops,
      blending,
      sprite,
      attachToObjectId: raw.attach_to_object_id ?? raw.attachToObjectId ?? null,
      seed: Math.round(Number(raw.seed) || (Math.floor(Math.random() * 900000) + 1000))
    };
  }

  _buildEmitterGpuResources(cfg) {
    const count = cfg.particleCount;
    const positions = new Float32Array(count * 3);
    const sizes = new Float32Array(count);
    const colors = new Float32Array(count * 3);
    const alphas = new Float32Array(count);

    const geom = new THREE.BufferGeometry();
    geom.setAttribute('position', new THREE.BufferAttribute(positions, 3));
    geom.setAttribute('aSize', new THREE.BufferAttribute(sizes, 1));
    geom.setAttribute('aColor', new THREE.BufferAttribute(colors, 3));
    geom.setAttribute('aAlpha', new THREE.BufferAttribute(alphas, 1));
    geom.boundingSphere = new THREE.Sphere(new THREE.Vector3(), 50);

    const mat = new THREE.ShaderMaterial({
      vertexShader: PARTICLE_VERT_SHADER,
      fragmentShader: PARTICLE_FRAG_SHADER,
      uniforms: {
        uSprite: { value: this._getSpriteTexture(cfg.sprite) },
        uPixelScale: { value: 420.0 }
      },
      transparent: true,
      depthWrite: false,
      blending: cfg.blending === 'additive' ? THREE.AdditiveBlending : THREE.NormalBlending
    });

    const points = new THREE.Points(geom, mat);
    points.name = cfg.name;
    points.frustumCulled = false;
    points.raycast = () => {};
    this.vfxRoot.add(points);

    // Precompute immutable per-particle deterministic parameters from fixed seed
    const rng = mulberry32(cfg.seed);
    const seeds = [];
    for (let i = 0; i < count; i++) {
      // Initial local offset from emission shape
      let ox = 0;
      let oy = 0;
      let oz = 0;
      let dirX = cfg.velocity.x;
      let dirY = cfg.velocity.y;
      let dirZ = cfg.velocity.z;

      const u1 = rng();
      const u2 = rng();
      const u3 = rng();

      if (cfg.shape === 'sphere') {
        const theta = u1 * Math.PI * 2;
        const cosPhi = 2 * u2 - 1;
        const sinPhi = Math.sqrt(Math.max(0, 1 - cosPhi * cosPhi));
        const r = Math.cbrt(u3) * cfg.shapeRadius;
        const nx = sinPhi * Math.cos(theta);
        const ny = cosPhi;
        const nz = sinPhi * Math.sin(theta);
        ox = nx * r;
        oy = ny * r;
        oz = nz * r;
        dirX = cfg.velocity.x + nx * cfg.speed * (0.4 + rng() * 0.9);
        dirY = cfg.velocity.y + ny * cfg.speed * (0.4 + rng() * 0.9);
        dirZ = cfg.velocity.z + nz * cfg.speed * (0.4 + rng() * 0.9);
      } else if (cfg.shape === 'ring') {
        const theta = u1 * Math.PI * 2;
        const r = cfg.shapeRadius * (0.88 + 0.24 * u2);
        const nx = Math.cos(theta);
        const nz = Math.sin(theta);
        ox = nx * r;
        oy = (u3 - 0.5) * 0.08;
        oz = nz * r;
        dirX = cfg.velocity.x + nx * cfg.speed * (0.5 + rng() * 0.7);
        dirY = cfg.velocity.y + (rng() - 0.5) * cfg.spread;
        dirZ = cfg.velocity.z + nz * cfg.speed * (0.5 + rng() * 0.7);
      } else if (cfg.shape === 'cone') {
        const theta = u1 * Math.PI * 2;
        const coneR = u2 * cfg.spread * 0.65;
        const baseSpeed = cfg.speed * (0.65 + u3 * 0.6);
        ox = Math.cos(theta) * cfg.shapeRadius * 0.35;
        oz = Math.sin(theta) * cfg.shapeRadius * 0.35;
        dirX = cfg.velocity.x + Math.cos(theta) * coneR * baseSpeed;
        dirY = (cfg.velocity.y || baseSpeed) * (0.75 + rng() * 0.5);
        dirZ = cfg.velocity.z + Math.sin(theta) * coneR * baseSpeed;
      } else {
        // point
        dirX = cfg.velocity.x + (u1 - 0.5) * 2 * cfg.spread * cfg.speed;
        dirY = cfg.velocity.y + (u2 - 0.5) * 2 * cfg.spread * cfg.speed;
        dirZ = cfg.velocity.z + (u3 - 0.5) * 2 * cfg.spread * cfg.speed;
      }

      const spawnFrac = cfg.mode === 'stream' ? (i / Math.max(1, count)) : (rng() * 0.05);
      const lifeJitter = 0.75 + rng() * 0.5;
      seeds.push({
        ox,
        oy,
        oz,
        vx: dirX,
        vy: dirY,
        vz: dirZ,
        spawnFrac,
        lifeJitter
      });
    }

    return { cfg, points, geom, mat, positions, sizes, colors, alphas, seeds };
  }

  createEmitter(raw = {}) {
    const cfg = this._normalizeEmitterConfig(raw);
    if (this.emitters.has(cfg.id)) {
      this.removeVfx(cfg.id);
    }
    const entry = this._buildEmitterGpuResources(cfg);
    this.emitters.set(cfg.id, entry);
    this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
    return {
      id: cfg.id,
      type: 'emitter',
      name: cfg.name,
      triggerFrame: cfg.triggerFrame,
      particleCount: cfg.particleCount
    };
  }

  _evaluateEmitterAtFrame(entry, frame, fps) {
    const { cfg, positions, sizes, colors, alphas, seeds, geom, mat } = entry;
    const size = new THREE.Vector2();
    this.renderer.getSize(size);
    mat.uniforms.uPixelScale.value = Math.max(220, size.y * 0.85);

    const origin = { ...cfg.position };
    if (cfg.attachToObjectId && this.sceneManager.records.has(cfg.attachToObjectId)) {
      const rec = this.sceneManager.records.get(cfg.attachToObjectId);
      const wp = new THREE.Vector3();
      rec.object3d.getWorldPosition(wp);
      origin.x += wp.x;
      origin.y += wp.y;
      origin.z += wp.z;
    }

    const colorScratch = new THREE.Color();
    const safeFps = Math.max(1, fps);
    const drag = cfg.drag;
    const grav = cfg.gravity;
    const durFrames = Math.max(1, cfg.durationFrames);
    const lifeFramesBase = Math.max(2, cfg.lifetimeFrames);

    for (let i = 0; i < cfg.particleCount; i++) {
      const p = seeds[i];
      const spawnFrame = cfg.triggerFrame + p.spawnFrac * durFrames;
      const pLifeFrames = lifeFramesBase * p.lifeJitter;

      let ageFrames = frame - spawnFrame;
      if (cfg.mode === 'stream' && frame >= cfg.triggerFrame && frame <= cfg.triggerFrame + durFrames) {
        if (ageFrames > pLifeFrames) {
          ageFrames = ageFrames % pLifeFrames;
        }
      }

      if (ageFrames < 0 || ageFrames > pLifeFrames || (cfg.mode === 'stream' && frame > cfg.triggerFrame + durFrames + pLifeFrames)) {
        alphas[i] = 0;
        sizes[i] = 0;
        positions[i * 3] = origin.x;
        positions[i * 3 + 1] = origin.y;
        positions[i * 3 + 2] = origin.z;
        continue;
      }

      const ageSec = ageFrames / safeFps;
      const lifeNorm = clamp(ageFrames / pLifeFrames, 0, 1, 0);

      // Analytical trajectory with drag & gravity for 100% deterministic scrubbing
      let px, py, pz;
      if (drag > 0.001) {
        const expTerm = Math.exp(-drag * ageSec);
        const factor = (1 - expTerm) / drag;
        const termVy = (p.vy - grav / drag) * factor + (grav / drag) * ageSec;
        px = origin.x + p.ox + p.vx * factor;
        py = origin.y + p.oy + termVy;
        pz = origin.z + p.oz + p.vz * factor;
      } else {
        px = origin.x + p.ox + p.vx * ageSec;
        py = origin.y + p.oy + p.vy * ageSec + 0.5 * grav * ageSec * ageSec;
        pz = origin.z + p.oz + p.vz * ageSec;
      }

      positions[i * 3] = px;
      positions[i * 3 + 1] = py;
      positions[i * 3 + 2] = pz;

      sizes[i] = sampleScalarStops(cfg.sizeOverLife, lifeNorm, 0.3);
      alphas[i] = clamp(sampleScalarStops(cfg.opacityOverLife, lifeNorm, 0.8), 0, 1, 0);
      sampleColorGradient(cfg.colorOverLife, lifeNorm, colorScratch);
      colors[i * 3] = colorScratch.r;
      colors[i * 3 + 1] = colorScratch.g;
      colors[i * 3 + 2] = colorScratch.b;
    }

    geom.attributes.position.needsUpdate = true;
    geom.attributes.aSize.needsUpdate = true;
    geom.attributes.aColor.needsUpdate = true;
    geom.attributes.aAlpha.needsUpdate = true;
  }

  /**
   * Creates a Beam, Trail, or Anime Slash Arc effect.
   */
  createBeamOrTrail(raw = {}) {
    const kind = String(raw.kind || 'beam').toLowerCase();
    const id = raw.id || this._nextId(kind);
    if (this.meshEffects.has(id)) {
      this.removeVfx(id);
    }

    const triggerFrame = Math.max(0, Math.round(Number(raw.trigger_frame ?? raw.triggerFrame ?? 0) || 0));
    const durationFrames = Math.max(1, Math.round(Number(raw.duration_frames ?? raw.durationFrames ?? 45) || 45));
    const colorHex = sanitizeHex(raw.color, '#38BDF8');
    const coreColorHex = sanitizeHex(raw.core_color ?? raw.coreColor, '#FFFFFF');
    const width = clamp(raw.width, 0.02, 4.0, 0.16);
    const presetGroup = raw.presetGroup || raw.preset_group || null;

    if (kind === 'beam') {
      const geom = new THREE.CylinderGeometry(width * 0.5, width * 0.5, 1, 12, 1, true);
      const mat = new THREE.ShaderMaterial({
        vertexShader: BEAM_VERT_SHADER,
        fragmentShader: BEAM_FRAG_SHADER,
        uniforms: {
          uTime: { value: 0 },
          uOpacity: { value: 1 },
          uColor: { value: new THREE.Color(colorHex) },
          uCoreColor: { value: new THREE.Color(coreColorHex) }
        },
        transparent: true,
        depthWrite: false,
        side: THREE.DoubleSide,
        blending: THREE.AdditiveBlending
      });
      const mesh = new THREE.Mesh(geom, mat);
      mesh.frustumCulled = false;
      mesh.raycast = () => {};
      this.vfxRoot.add(mesh);

      const entry = {
        id,
        type: 'beam',
        name: raw.name || 'Energy Beam',
        presetGroup,
        triggerFrame,
        durationFrames,
        start: parseVec3(raw.start, { x: -1.5, y: 0.8, z: 0 }),
        end: parseVec3(raw.end, { x: 1.5, y: 0.8, z: 0 }),
        startObjectId: raw.start_object_id ?? raw.startObjectId ?? null,
        endObjectId: raw.end_object_id ?? raw.endObjectId ?? null,
        width,
        color: colorHex,
        coreColor: coreColorHex,
        mesh,
        geom,
        mat
      };
      this.meshEffects.set(id, entry);
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return { id, type: 'beam', name: entry.name };
    }

    if (kind === 'slash_arc') {
      const radius = clamp(raw.radius, 0.3, 12.0, 1.45);
      const arcAngle = THREE.MathUtils.degToRad(clamp(raw.arc_deg ?? raw.arcDeg, 30, 340, 175));
      const segments = 28;
      const positions = [];
      const uvs = [];
      const indices = [];
      const innerR = Math.max(0.1, radius - width * 1.6);
      const outerR = radius;

      for (let i = 0; i <= segments; i++) {
        const u = i / segments;
        const a = -arcAngle * 0.5 + arcAngle * u;
        const ca = Math.cos(a);
        const sa = Math.sin(a);
        positions.push(ca * innerR, 0, sa * innerR);
        uvs.push(u, 0);
        positions.push(ca * outerR, 0, sa * outerR);
        uvs.push(u, 1);
        if (i < segments) {
          const base = i * 2;
          indices.push(base, base + 1, base + 2, base + 1, base + 3, base + 2);
        }
      }

      const geom = new THREE.BufferGeometry();
      geom.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
      geom.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
      geom.setIndex(indices);

      const mat = new THREE.ShaderMaterial({
        vertexShader: SLASH_VERT_SHADER,
        fragmentShader: SLASH_FRAG_SHADER,
        uniforms: {
          uProgress: { value: 0.5 },
          uColor: { value: new THREE.Color(colorHex) },
          uTipColor: { value: new THREE.Color(coreColorHex) }
        },
        transparent: true,
        depthWrite: false,
        side: THREE.DoubleSide,
        blending: THREE.AdditiveBlending
      });

      const mesh = new THREE.Mesh(geom, mat);
      const pos = parseVec3(raw.position, { x: 0, y: 0.9, z: 0 });
      const rot = parseVec3(raw.rotation_deg ?? raw.rotationDeg, { x: 22, y: 0, z: -18 });
      mesh.position.set(pos.x, pos.y, pos.z);
      mesh.rotation.set(
        THREE.MathUtils.degToRad(rot.x),
        THREE.MathUtils.degToRad(rot.y),
        THREE.MathUtils.degToRad(rot.z)
      );
      mesh.frustumCulled = false;
      mesh.raycast = () => {};
      this.vfxRoot.add(mesh);

      const entry = {
        id,
        type: 'slash_arc',
        name: raw.name || 'Slash Arc',
        presetGroup,
        triggerFrame,
        durationFrames,
        position: pos,
        rotationDeg: rot,
        radius,
        width,
        color: colorHex,
        coreColor: coreColorHex,
        attachToObjectId: raw.attach_to_object_id ?? raw.attachToObjectId ?? null,
        mesh,
        geom,
        mat
      };
      this.meshEffects.set(id, entry);
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return { id, type: 'slash_arc', name: entry.name };
    }

    if (kind === 'trail') {
      const targetId = raw.target_object_id || raw.targetObjectId || this.sceneManager.activeObjectId;
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('trail VFX requires a valid target_object_id');
      }
      const segments = 18;
      const trailFrames = Math.max(4, Math.round(clamp(raw.trail_frames ?? raw.trailFrames, 4, 60, 14)));
      const vertCount = (segments + 1) * 2;
      const positions = new Float32Array(vertCount * 3);
      const uvs = new Float32Array(vertCount * 2);
      const indices = [];
      for (let i = 0; i <= segments; i++) {
        const u = i / segments;
        uvs[i * 4] = 0;
        uvs[i * 4 + 1] = u;
        uvs[i * 4 + 2] = 1;
        uvs[i * 4 + 3] = u;
        if (i < segments) {
          const b = i * 2;
          indices.push(b, b + 1, b + 2, b + 1, b + 3, b + 2);
        }
      }

      const geom = new THREE.BufferGeometry();
      geom.setAttribute('position', new THREE.BufferAttribute(positions, 3));
      geom.setAttribute('uv', new THREE.BufferAttribute(uvs, 2));
      geom.setIndex(indices);

      const mat = new THREE.ShaderMaterial({
        vertexShader: BEAM_VERT_SHADER,
        fragmentShader: BEAM_FRAG_SHADER,
        uniforms: {
          uTime: { value: 0 },
          uOpacity: { value: 0.9 },
          uColor: { value: new THREE.Color(colorHex) },
          uCoreColor: { value: new THREE.Color(coreColorHex) }
        },
        transparent: true,
        depthWrite: false,
        side: THREE.DoubleSide,
        blending: THREE.AdditiveBlending
      });

      const mesh = new THREE.Mesh(geom, mat);
      mesh.frustumCulled = false;
      mesh.raycast = () => {};
      this.vfxRoot.add(mesh);

      const entry = {
        id,
        type: 'trail',
        name: raw.name || 'Motion Trail',
        presetGroup,
        targetObjectId: targetId,
        triggerFrame,
        durationFrames: Math.max(durationFrames, 120),
        trailFrames,
        segments,
        width,
        color: colorHex,
        coreColor: coreColorHex,
        mesh,
        geom,
        mat
      };
      this.meshEffects.set(id, entry);
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return { id, type: 'trail', name: entry.name };
    }

    throw new Error(`Unsupported beam/trail kind '${kind}'. Use beam, trail, or slash_arc.`);
  }

  _sampleObjectPosForTrail(targetId, sampleFrame) {
    const rec = this.sceneManager.records.get(targetId);
    if (!rec) return new THREE.Vector3();
    const posTrack = this.animationEngine?.tracks?.get(`${targetId}::position`);
    if (posTrack) {
      const val = this.animationEngine._interpolateTrackValue(posTrack, sampleFrame);
      if (val) return new THREE.Vector3(val.x, val.y, val.z);
    }
    const wp = new THREE.Vector3();
    rec.object3d.getWorldPosition(wp);
    return wp;
  }

  _evaluateMeshEffectAtFrame(entry, frame, fps) {
    const endFrame = entry.triggerFrame + entry.durationFrames;
    const isVisible = frame >= entry.triggerFrame && frame <= endFrame;
    entry.mesh.visible = isVisible;
    if (!isVisible) return;

    const timeSec = frame / Math.max(1, fps);

    if (entry.type === 'beam') {
      const p0 = new THREE.Vector3(entry.start.x, entry.start.y, entry.start.z);
      const p1 = new THREE.Vector3(entry.end.x, entry.end.y, entry.end.z);
      if (entry.startObjectId && this.sceneManager.records.has(entry.startObjectId)) {
        this.sceneManager.records.get(entry.startObjectId).object3d.getWorldPosition(p0);
      }
      if (entry.endObjectId && this.sceneManager.records.has(entry.endObjectId)) {
        this.sceneManager.records.get(entry.endObjectId).object3d.getWorldPosition(p1);
      }

      const dir = p1.clone().sub(p0);
      const len = Math.max(0.05, dir.length());
      const mid = p0.clone().addScaledVector(dir, 0.5);
      entry.mesh.position.copy(mid);
      entry.mesh.scale.set(1, len, 1);
      const up = new THREE.Vector3(0, 1, 0);
      entry.mesh.quaternion.setFromUnitVectors(up, dir.normalize());
      entry.mat.uniforms.uTime.value = timeSec;
      const ageNorm = clamp((frame - entry.triggerFrame) / Math.max(1, entry.durationFrames), 0, 1, 0);
      const env = Math.min(1, ageNorm * 8) * Math.min(1, (1 - ageNorm) * 6 + 0.05);
      entry.mat.uniforms.uOpacity.value = clamp(env, 0.05, 1.0, 1.0);
    } else if (entry.type === 'slash_arc') {
      const progress = clamp((frame - entry.triggerFrame) / Math.max(1, entry.durationFrames), 0, 1, 0);
      entry.mat.uniforms.uProgress.value = Math.min(1.0, progress * 1.15);
      if (entry.attachToObjectId && this.sceneManager.records.has(entry.attachToObjectId)) {
        const wp = new THREE.Vector3();
        this.sceneManager.records.get(entry.attachToObjectId).object3d.getWorldPosition(wp);
        entry.mesh.position.set(wp.x + entry.position.x, wp.y + entry.position.y, wp.z + entry.position.z);
      }
    } else if (entry.type === 'trail') {
      const posAttr = entry.geom.attributes.position;
      const arr = posAttr.array;
      const halfW = entry.width * 0.5;
      for (let i = 0; i <= entry.segments; i++) {
        const u = i / entry.segments;
        const sf = Math.max(entry.triggerFrame, frame - (1 - u) * entry.trailFrames);
        const pt = this._sampleObjectPosForTrail(entry.targetObjectId, sf);
        const taper = u;
        arr[i * 6] = pt.x;
        arr[i * 6 + 1] = pt.y + halfW * taper;
        arr[i * 6 + 2] = pt.z;
        arr[i * 6 + 3] = pt.x;
        arr[i * 6 + 4] = pt.y - halfW * taper;
        arr[i * 6 + 5] = pt.z;
      }
      posAttr.needsUpdate = true;
      entry.mat.uniforms.uTime.value = timeSec;
    }
  }

  triggerCameraAndScreenFx(payload = {}) {
    const created = [];

    if (payload.camera_shake || payload.cameraShake) {
      const cs = payload.camera_shake || payload.cameraShake;
      const id = cs.id || this._nextId('shake');
      this.cameraShakes.set(id, {
        id,
        name: cs.name || 'Camera Shake',
        presetGroup: cs.presetGroup || null,
        startFrame: Math.max(0, Math.round(Number(cs.start_frame ?? cs.startFrame ?? this._lastEvaluatedFrame) || 0)),
        durationFrames: Math.max(1, Math.round(clamp(cs.duration_frames ?? cs.durationFrames, 1, 180, 15))),
        intensity: clamp(cs.intensity, 0.01, 2.5, 0.25),
        frequency: clamp(cs.frequency, 1, 60, 24)
      });
      created.push({ type: 'camera_shake', id });
    }

    if (payload.impact_frame || payload.impactFrame) {
      const imp = payload.impact_frame || payload.impactFrame;
      const id = imp.id || this._nextId('impact');
      const modeRaw = String(imp.mode || 'white_flash').toLowerCase();
      const mode = ['white_flash', 'bw_high_contrast', 'color_tint'].includes(modeRaw) ? modeRaw : 'white_flash';
      this.impactFrames.set(id, {
        id,
        name: imp.name || `Impact (${mode})`,
        presetGroup: imp.presetGroup || null,
        frame: Math.max(0, Math.round(Number(imp.frame ?? this._lastEvaluatedFrame) || 0)),
        durationFrames: Math.max(1, Math.round(clamp(imp.duration_frames ?? imp.durationFrames, 1, 8, 2))),
        mode,
        colorHex: sanitizeHex(imp.color_hex ?? imp.colorHex, '#FF4422')
      });
      created.push({ type: 'impact_frame', id });
    }

    if (payload.post_process || payload.postProcess) {
      const pp = payload.post_process || payload.postProcess;
      if (pp.bloom_enabled !== undefined || pp.bloomEnabled !== undefined) {
        this.postProcess.bloomEnabled = Boolean(pp.bloom_enabled ?? pp.bloomEnabled);
      }
      if (pp.bloom_strength !== undefined || pp.bloomStrength !== undefined) {
        this.postProcess.bloomStrength = clamp(pp.bloom_strength ?? pp.bloomStrength, 0, 3.0, this.postProcess.bloomStrength);
      }
      if (pp.bloom_threshold !== undefined || pp.bloomThreshold !== undefined) {
        this.postProcess.bloomThreshold = clamp(pp.bloom_threshold ?? pp.bloomThreshold, 0.05, 0.99, this.postProcess.bloomThreshold);
      }
      if (pp.vignette !== undefined) {
        this.postProcess.vignette = clamp(pp.vignette, 0, 1.0, this.postProcess.vignette);
      }
      if (pp.chromatic_aberration !== undefined || pp.chromaticAberration !== undefined) {
        this.postProcess.chromaticAberration = clamp(
          pp.chromatic_aberration ?? pp.chromaticAberration,
          0,
          1.0,
          this.postProcess.chromaticAberration
        );
      }
    }

    this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
    return {
      created,
      postProcess: this.getPostProcessState()
    };
  }

  /**
   * Spawns 1 of 7 multi-layered mobile VFX presets.
   */
  spawnPreset(payload = {}) {
    const preset = String(payload.preset || '').trim().toLowerCase();
    const pos = parseVec3(payload.position, { x: 0, y: 0.6, z: 0 });
    const targetId = payload.target_object_id ?? payload.targetObjectId ?? null;
    if (targetId && !payload.position && this.sceneManager.records.has(targetId)) {
      const wp = new THREE.Vector3();
      this.sceneManager.records.get(targetId).object3d.getWorldPosition(wp);
      pos.x = wp.x; pos.y = wp.y; pos.z = wp.z;
    }

    const triggerFrame = Math.max(0, Math.round(Number(payload.trigger_frame ?? payload.triggerFrame ?? this._lastEvaluatedFrame) || 0));
    const scale = clamp(payload.scale, 0.2, 5.0, 1.0);
    const tintHex = payload.color ? sanitizeHex(payload.color, null) : null;
    const groupId = `${preset}_${triggerFrame}`;
    const spawnedIds = [];

    if (preset === 'explosion') {
      const c1 = tintHex || '#FFF4B8';
      const c2 = '#FF6A1A';
      const c3 = '#4B1D11';
      spawnedIds.push(this.createEmitter({
        name: 'Explosion Fireball',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame,
        durationFrames: 4,
        lifetimeFrames: 28,
        particleCount: 160,
        shape: 'sphere',
        shapeRadius: 0.35 * scale,
        position: pos,
        velocity: { x: 0, y: 0.9 * scale, z: 0 },
        speed: 4.8 * scale,
        drag: 1.9,
        gravity: -1.0,
        sizeOverLife: [0.55 * scale, 1.25 * scale, 0.1 * scale],
        colorOverLife: [c1, c2, c3],
        opacityOverLife: [1.0, 0.85, 0.0],
        sprite: 'soft_glow',
        blending: 'additive',
        seed: 101 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Explosion Sparks',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame,
        durationFrames: 3,
        lifetimeFrames: 36,
        particleCount: 180,
        shape: 'sphere',
        shapeRadius: 0.2 * scale,
        position: pos,
        velocity: { x: 0, y: 1.5 * scale, z: 0 },
        speed: 7.5 * scale,
        drag: 0.8,
        gravity: -6.5,
        sizeOverLife: [0.22 * scale, 0.16 * scale, 0.02 * scale],
        colorOverLife: ['#FFFFFF', '#FFB703', '#FB5607'],
        opacityOverLife: [1.0, 0.9, 0.0],
        sprite: 'spark',
        blending: 'additive',
        seed: 202 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Explosion Smoke',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame: triggerFrame + 2,
        durationFrames: 8,
        lifetimeFrames: 55,
        particleCount: 90,
        shape: 'sphere',
        shapeRadius: 0.45 * scale,
        position: pos,
        velocity: { x: 0, y: 1.8 * scale, z: 0 },
        speed: 2.2 * scale,
        drag: 1.4,
        gravity: 0.4,
        sizeOverLife: [0.6 * scale, 1.65 * scale, 2.1 * scale],
        colorOverLife: ['#5C5F66', '#3A3D45', '#23252B'],
        opacityOverLife: [0.55, 0.4, 0.0],
        sprite: 'smoke_puff',
        blending: 'normal',
        seed: 303 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Explosion Shockwave',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame,
        durationFrames: 1,
        lifetimeFrames: 18,
        particleCount: 24,
        shape: 'ring',
        shapeRadius: 0.35 * scale,
        position: pos,
        velocity: { x: 0, y: 0.05, z: 0 },
        speed: 6.2 * scale,
        drag: 1.6,
        gravity: 0,
        sizeOverLife: [0.6 * scale, 1.3 * scale, 1.8 * scale],
        colorOverLife: [c1, c2, '#882200'],
        opacityOverLife: [0.95, 0.45, 0.0],
        sprite: 'shockwave_ring',
        blending: 'additive',
        seed: 404 + triggerFrame
      }).id);
      this.triggerCameraAndScreenFx({
        camera_shake: { presetGroup: groupId, name: 'Explosion Shake', start_frame: triggerFrame, duration_frames: 16, intensity: 0.24 * scale, frequency: 28 },
        impact_frame: { presetGroup: groupId, name: 'Explosion Flash', frame: triggerFrame, duration_frames: 1, mode: 'white_flash' }
      });
    } else if (preset === 'energy_aura') {
      const c1 = tintHex || '#38BDF8';
      spawnedIds.push(this.createEmitter({
        name: 'Energy Aura Stream',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 90,
        lifetimeFrames: 26,
        particleCount: 160,
        shape: 'ring',
        shapeRadius: 0.72 * scale,
        position: targetId ? { x: 0, y: -0.35, z: 0 } : pos,
        velocity: { x: 0, y: 2.3 * scale, z: 0 },
        speed: 0.35 * scale,
        drag: 0.4,
        gravity: 0.5,
        sizeOverLife: [0.22 * scale, 0.45 * scale, 0.08 * scale],
        colorOverLife: ['#E0F2FE', c1, '#6366F1'],
        opacityOverLife: [0.0, 0.9, 0.0],
        sprite: 'soft_glow',
        blending: 'additive',
        attachToObjectId: targetId,
        seed: 505 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Energy Aura Stars',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 90,
        lifetimeFrames: 22,
        particleCount: 70,
        shape: 'sphere',
        shapeRadius: 0.65 * scale,
        position: targetId ? { x: 0, y: 0, z: 0 } : pos,
        velocity: { x: 0, y: 1.5 * scale, z: 0 },
        speed: 0.4 * scale,
        drag: 0.2,
        gravity: 0,
        sizeOverLife: [0.12 * scale, 0.32 * scale, 0.02 * scale],
        colorOverLife: ['#FFFFFF', c1],
        opacityOverLife: [0.2, 1.0, 0.0],
        sprite: 'star',
        blending: 'additive',
        attachToObjectId: targetId,
        seed: 506 + triggerFrame
      }).id);
    } else if (preset === 'sword_slash') {
      const c1 = tintHex || '#38BDF8';
      spawnedIds.push(this.createBeamOrTrail({
        kind: 'slash_arc',
        name: 'Sword Slash Arc',
        presetGroup: groupId,
        triggerFrame,
        durationFrames: 14,
        position: pos,
        rotationDeg: { x: 18, y: -15, z: -28 },
        radius: 1.55 * scale,
        width: 0.24 * scale,
        color: c1,
        coreColor: '#FFFFFF',
        attachToObjectId: targetId
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Slash Hit Sparks',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame: triggerFrame + 3,
        durationFrames: 4,
        lifetimeFrames: 24,
        particleCount: 110,
        shape: 'cone',
        shapeRadius: 0.2 * scale,
        position: pos,
        velocity: { x: 2.5 * scale, y: 1.2 * scale, z: 1.5 * scale },
        speed: 5.5 * scale,
        spread: 1.2,
        drag: 1.1,
        gravity: -4.0,
        sizeOverLife: [0.22 * scale, 0.14 * scale, 0.02 * scale],
        colorOverLife: ['#FFFFFF', c1, '#1D4ED8'],
        opacityOverLife: [1.0, 0.8, 0.0],
        sprite: 'spark',
        blending: 'additive',
        seed: 606 + triggerFrame
      }).id);
      this.triggerCameraAndScreenFx({
        impact_frame: { presetGroup: groupId, name: 'Slash Anime Impact', frame: triggerFrame + 2, duration_frames: 1, mode: 'bw_high_contrast' },
        camera_shake: { presetGroup: groupId, name: 'Slash Shake', start_frame: triggerFrame + 2, duration_frames: 8, intensity: 0.14 * scale, frequency: 32 }
      });
    } else if (preset === 'laser_beam') {
      const c1 = tintHex || '#FF2E63';
      const endPos = parseVec3(payload.end, { x: pos.x + 4.5 * scale, y: pos.y, z: pos.z });
      spawnedIds.push(this.createBeamOrTrail({
        kind: 'beam',
        name: 'Laser Beam Core',
        presetGroup: groupId,
        triggerFrame,
        durationFrames: 36,
        start: pos,
        end: endPos,
        width: 0.22 * scale,
        color: c1,
        coreColor: '#FFFFFF'
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Laser Impact Sparks',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 36,
        lifetimeFrames: 18,
        particleCount: 120,
        shape: 'sphere',
        shapeRadius: 0.15 * scale,
        position: endPos,
        velocity: { x: -1.0, y: 1.2, z: 0 },
        speed: 4.5 * scale,
        drag: 1.0,
        gravity: -5.0,
        sizeOverLife: [0.24 * scale, 0.14 * scale, 0.02 * scale],
        colorOverLife: ['#FFFFFF', c1, '#7F1D1D'],
        opacityOverLife: [1.0, 0.8, 0.0],
        sprite: 'spark',
        blending: 'additive',
        seed: 707 + triggerFrame
      }).id);
    } else if (preset === 'shockwave_impact') {
      const c1 = tintHex || '#FACC15';
      spawnedIds.push(this.createEmitter({
        name: 'Impact Ring Wave',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame,
        durationFrames: 2,
        lifetimeFrames: 24,
        particleCount: 48,
        shape: 'ring',
        shapeRadius: 0.25 * scale,
        position: { x: pos.x, y: Math.max(0.08, pos.y), z: pos.z },
        velocity: { x: 0, y: 0.15, z: 0 },
        speed: 6.5 * scale,
        drag: 1.5,
        gravity: 0,
        sizeOverLife: [0.45 * scale, 0.9 * scale, 1.35 * scale],
        colorOverLife: ['#FFFFFF', c1, '#EA580C'],
        opacityOverLife: [1.0, 0.55, 0.0],
        sprite: 'shockwave_ring',
        blending: 'additive',
        seed: 808 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Impact Debris Chunks',
        presetGroup: groupId,
        mode: 'burst',
        triggerFrame,
        durationFrames: 2,
        lifetimeFrames: 38,
        particleCount: 75,
        shape: 'cone',
        shapeRadius: 0.3 * scale,
        position: pos,
        velocity: { x: 0, y: 3.8 * scale, z: 0 },
        speed: 4.4 * scale,
        spread: 1.35,
        drag: 0.3,
        gravity: -9.8,
        sizeOverLife: [0.26 * scale, 0.22 * scale, 0.12 * scale],
        colorOverLife: ['#D6D3D1', '#78716C', '#44403C'],
        opacityOverLife: [1.0, 0.9, 0.0],
        sprite: 'debris_chunk',
        blending: 'normal',
        seed: 809 + triggerFrame
      }).id);
      this.triggerCameraAndScreenFx({
        camera_shake: { presetGroup: groupId, name: 'Impact Shake', start_frame: triggerFrame, duration_frames: 14, intensity: 0.28 * scale, frequency: 26 }
      });
    } else if (preset === 'fire_torch') {
      const c1 = tintHex || '#FB923C';
      spawnedIds.push(this.createEmitter({
        name: 'Torch Flame Cone',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 120,
        lifetimeFrames: 22,
        particleCount: 140,
        shape: 'cone',
        shapeRadius: 0.22 * scale,
        position: pos,
        velocity: { x: 0, y: 2.1 * scale, z: 0 },
        speed: 1.1 * scale,
        spread: 0.45,
        drag: 0.6,
        gravity: 1.2,
        sizeOverLife: [0.42 * scale, 0.52 * scale, 0.12 * scale],
        colorOverLife: ['#FEF08A', c1, '#991B1B'],
        opacityOverLife: [0.95, 0.65, 0.0],
        sprite: 'soft_glow',
        blending: 'additive',
        attachToObjectId: targetId,
        seed: 909 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Torch Embers',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 120,
        lifetimeFrames: 34,
        particleCount: 65,
        shape: 'cone',
        shapeRadius: 0.18 * scale,
        position: pos,
        velocity: { x: 0, y: 2.6 * scale, z: 0 },
        speed: 1.5 * scale,
        spread: 0.75,
        drag: 0.4,
        gravity: 0.6,
        sizeOverLife: [0.14 * scale, 0.1 * scale, 0.02 * scale],
        colorOverLife: ['#FFFBEB', '#F59E0B', '#DC2626'],
        opacityOverLife: [1.0, 0.8, 0.0],
        sprite: 'spark',
        blending: 'additive',
        attachToObjectId: targetId,
        seed: 910 + triggerFrame
      }).id);
    } else if (preset === 'magic_portal') {
      const c1 = tintHex || '#A855F7';
      spawnedIds.push(this.createEmitter({
        name: 'Portal Ring Vortex',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 120,
        lifetimeFrames: 30,
        particleCount: 180,
        shape: 'ring',
        shapeRadius: 1.05 * scale,
        position: pos,
        velocity: { x: 0, y: 0.4 * scale, z: 0 },
        speed: 0.9 * scale,
        drag: 0.9,
        gravity: 0.2,
        sizeOverLife: [0.22 * scale, 0.42 * scale, 0.08 * scale],
        colorOverLife: ['#22D3EE', c1, '#EC4899'],
        opacityOverLife: [0.2, 0.95, 0.0],
        sprite: 'star',
        blending: 'additive',
        seed: 1010 + triggerFrame
      }).id);
      spawnedIds.push(this.createEmitter({
        name: 'Portal Mist Core',
        presetGroup: groupId,
        mode: 'stream',
        triggerFrame,
        durationFrames: 120,
        lifetimeFrames: 36,
        particleCount: 80,
        shape: 'sphere',
        shapeRadius: 0.65 * scale,
        position: pos,
        velocity: { x: 0, y: 0.6 * scale, z: 0 },
        speed: 0.45 * scale,
        drag: 0.7,
        gravity: 0,
        sizeOverLife: [0.45 * scale, 0.85 * scale, 0.2 * scale],
        colorOverLife: ['#67E8F9', c1, '#3B0764'],
        opacityOverLife: [0.15, 0.55, 0.0],
        sprite: 'smoke_puff',
        blending: 'additive',
        seed: 1011 + triggerFrame
      }).id);
    } else {
      throw new Error(
        `Unsupported VFX preset '${preset}'. Valid: explosion, energy_aura, sword_slash, laser_beam, shockwave_impact, fire_torch, magic_portal`
      );
    }

    this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
    return { preset, groupId, spawnedIds, triggerFrame };
  }

  evaluateAtFrame(frame = 0, fps = 30) {
    this._lastEvaluatedFrame = frame;
    this._lastFps = fps;

    for (const entry of this.emitters.values()) {
      this._evaluateEmitterAtFrame(entry, frame, fps);
    }
    for (const entry of this.meshEffects.values()) {
      this._evaluateMeshEffectAtFrame(entry, frame, fps);
    }

    // Evaluate deterministic camera shake vector
    let sx = 0;
    let sy = 0;
    let sz = 0;
    for (const shake of this.cameraShakes.values()) {
      const elapsed = frame - shake.startFrame;
      if (elapsed >= 0 && elapsed < shake.durationFrames) {
        const progress = elapsed / Math.max(1, shake.durationFrames);
        const decay = (1 - progress) * (1 - progress);
        const t = (elapsed / Math.max(1, fps)) * shake.frequency;
        sx += Math.sin(t * 7.3) * Math.cos(t * 3.1) * shake.intensity * decay;
        sy += Math.cos(t * 6.7) * Math.sin(t * 2.9) * shake.intensity * decay;
        sz += Math.sin(t * 5.9 + 1.3) * shake.intensity * decay * 0.5;
      }
    }
    this._shakeActiveOffset.set(sx, sy, sz);

    // Evaluate active impact frame
    let activeImpact = null;
    for (const imp of this.impactFrames.values()) {
      if (frame >= imp.frame && frame < imp.frame + imp.durationFrames) {
        activeImpact = imp;
      }
    }
    this._activeImpactFrame = activeImpact;
    this._syncImpactOverlayDom();
  }

  _syncImpactOverlayDom() {
    if (!this.impactOverlayEl) return;
    const imp = this._activeImpactFrame;
    // Live screen overlay provides subtle DOM assist; primary impact frame renders inside PostProcessPipeline!
    if (!imp || this.postProcess.isActive(imp)) {
      this.impactOverlayEl.style.opacity = '0';
      return;
    }
    this.impactOverlayEl.style.opacity = '0.85';
    this.impactOverlayEl.style.background = imp.mode === 'white_flash' ? '#FFFFFF' : (imp.colorHex || '#FF4422');
  }

  getActiveImpactFrame() {
    return this._activeImpactFrame;
  }

  applyCameraShakePreRender(camera, orbitTarget) {
    if (this._shakeActiveOffset.lengthSq() < 1e-8) {
      this._hasShakeApplied = false;
      return;
    }
    this._savedCamPos.copy(camera.position);
    this._savedCamTarget.copy(orbitTarget);
    camera.position.add(this._shakeActiveOffset);
    orbitTarget.add(this._shakeActiveOffset);
    camera.lookAt(orbitTarget);
    camera.updateMatrixWorld(true);
    this._hasShakeApplied = true;
  }

  restoreCameraShakePostRender(camera, orbitTarget) {
    if (!this._hasShakeApplied) return;
    camera.position.copy(this._savedCamPos);
    orbitTarget.copy(this._savedCamTarget);
    camera.lookAt(orbitTarget);
    camera.updateMatrixWorld(true);
    this._hasShakeApplied = false;
  }

  renderScene(scene, camera, orbitTarget = null) {
    if (orbitTarget) {
      this.applyCameraShakePreRender(camera, orbitTarget);
    }
    try {
      this.postProcess.render(scene, camera, this._activeImpactFrame);
    } finally {
      if (orbitTarget) {
        this.restoreCameraShakePostRender(camera, orbitTarget);
      }
    }
  }

  updateLayer(id, patch = {}) {
    if (this.emitters.has(id)) {
      const entry = this.emitters.get(id);
      const nextCfg = this._normalizeEmitterConfig({ ...entry.cfg, ...patch, id });
      this.removeVfx(id);
      this.emitters.set(id, this._buildEmitterGpuResources(nextCfg));
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return true;
    }
    if (this.meshEffects.has(id)) {
      const entry = this.meshEffects.get(id);
      if (patch.triggerFrame !== undefined || patch.trigger_frame !== undefined) {
        entry.triggerFrame = Math.max(0, Math.round(Number(patch.triggerFrame ?? patch.trigger_frame) || 0));
      }
      if (patch.durationFrames !== undefined || patch.duration_frames !== undefined) {
        entry.durationFrames = Math.max(1, Math.round(Number(patch.durationFrames ?? patch.duration_frames) || 1));
      }
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return true;
    }
    if (this.cameraShakes.has(id)) {
      const s = this.cameraShakes.get(id);
      if (patch.triggerFrame !== undefined || patch.startFrame !== undefined) {
        s.startFrame = Math.max(0, Math.round(Number(patch.triggerFrame ?? patch.startFrame) || 0));
      }
      if (patch.intensity !== undefined) s.intensity = clamp(patch.intensity, 0.01, 2.5, s.intensity);
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return true;
    }
    if (this.impactFrames.has(id)) {
      const imp = this.impactFrames.get(id);
      if (patch.triggerFrame !== undefined || patch.frame !== undefined) {
        imp.frame = Math.max(0, Math.round(Number(patch.triggerFrame ?? patch.frame) || 0));
      }
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return true;
    }
    return false;
  }

  removeVfx(id) {
    if (this.emitters.has(id)) {
      const entry = this.emitters.get(id);
      this.vfxRoot.remove(entry.points);
      entry.geom.dispose();
      entry.mat.dispose();
      this.emitters.delete(id);
      return true;
    }
    if (this.meshEffects.has(id)) {
      const entry = this.meshEffects.get(id);
      this.vfxRoot.remove(entry.mesh);
      entry.geom.dispose();
      entry.mat.dispose();
      this.meshEffects.delete(id);
      return true;
    }
    if (this.cameraShakes.delete(id)) {
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return true;
    }
    if (this.impactFrames.delete(id)) {
      this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
      return true;
    }
    return false;
  }

  clearAll() {
    for (const id of [...this.emitters.keys()]) this.removeVfx(id);
    for (const id of [...this.meshEffects.keys()]) this.removeVfx(id);
    this.cameraShakes.clear();
    this.impactFrames.clear();
    this._shakeActiveOffset.set(0, 0, 0);
    this._activeImpactFrame = null;
    this.postProcess.bloomEnabled = false;
    this.postProcess.bloomStrength = 0.75;
    this.postProcess.bloomThreshold = 0.72;
    this.postProcess.vignette = 0;
    this.postProcess.chromaticAberration = 0;
    this._syncImpactOverlayDom();
  }

  dispose() {
    this.clearAll();
    for (const tex of this.spriteTextures.values()) {
      tex.dispose();
    }
    this.spriteTextures.clear();
    this.postProcess.dispose();
  }

  getPostProcessState() {
    return {
      bloomEnabled: this.postProcess.bloomEnabled,
      bloomStrength: round3(this.postProcess.bloomStrength),
      bloomThreshold: round3(this.postProcess.bloomThreshold),
      vignette: round3(this.postProcess.vignette),
      chromaticAberration: round3(this.postProcess.chromaticAberration)
    };
  }

  serialize() {
    const emitters = [];
    for (const e of this.emitters.values()) {
      emitters.push({ ...e.cfg });
    }
    const meshEffects = [];
    for (const m of this.meshEffects.values()) {
      const base = {
        id: m.id,
        kind: m.type,
        name: m.name,
        presetGroup: m.presetGroup,
        triggerFrame: m.triggerFrame,
        durationFrames: m.durationFrames,
        width: m.width,
        color: m.color,
        coreColor: m.coreColor
      };
      if (m.type === 'beam') {
        Object.assign(base, {
          start: m.start,
          end: m.end,
          startObjectId: m.startObjectId,
          endObjectId: m.endObjectId
        });
      } else if (m.type === 'slash_arc') {
        Object.assign(base, {
          position: m.position,
          rotationDeg: m.rotationDeg,
          radius: m.radius,
          attachToObjectId: m.attachToObjectId
        });
      } else if (m.type === 'trail') {
        Object.assign(base, {
          targetObjectId: m.targetObjectId,
          trailFrames: m.trailFrames
        });
      }
      meshEffects.push(base);
    }
    return {
      emitters,
      meshEffects,
      cameraShakes: Array.from(this.cameraShakes.values()).map((s) => ({ ...s })),
      impactFrames: Array.from(this.impactFrames.values()).map((i) => ({ ...i })),
      postProcess: this.getPostProcessState()
    };
  }

  deserialize(data) {
    this.clearAll();
    if (!data || typeof data !== 'object') return;
    if (Array.isArray(data.emitters)) {
      for (const e of data.emitters) {
        this.createEmitter(e);
      }
    }
    if (Array.isArray(data.meshEffects)) {
      for (const m of data.meshEffects) {
        this.createBeamOrTrail(m);
      }
    }
    if (Array.isArray(data.cameraShakes)) {
      for (const s of data.cameraShakes) {
        this.cameraShakes.set(s.id || this._nextId('shake'), { ...s });
      }
    }
    if (Array.isArray(data.impactFrames)) {
      for (const imp of data.impactFrames) {
        this.impactFrames.set(imp.id || this._nextId('impact'), { ...imp });
      }
    }
    if (data.postProcess) {
      this.triggerCameraAndScreenFx({ postProcess: data.postProcess });
    }
    this.evaluateAtFrame(this._lastEvaluatedFrame, this._lastFps);
  }

  getUiSummary() {
    const layers = [];
    for (const e of this.emitters.values()) {
      layers.push({
        id: e.cfg.id,
        name: e.cfg.name,
        kind: 'emitter',
        triggerFrame: e.cfg.triggerFrame,
        durationFrames: e.cfg.durationFrames,
        color: e.cfg.colorOverLife[0] || '#FF8833',
        detail: `${e.cfg.mode} • ${e.cfg.particleCount}p • ${e.cfg.sprite}`
      });
    }
    for (const m of this.meshEffects.values()) {
      layers.push({
        id: m.id,
        name: m.name,
        kind: m.type,
        triggerFrame: m.triggerFrame,
        durationFrames: m.durationFrames,
        color: m.color || '#38BDF8',
        detail: `${m.type} • F${m.triggerFrame}..F${m.triggerFrame + m.durationFrames}`
      });
    }
    for (const s of this.cameraShakes.values()) {
      layers.push({
        id: s.id,
        name: s.name,
        kind: 'camera_shake',
        triggerFrame: s.startFrame,
        durationFrames: s.durationFrames,
        color: '#F59E0B',
        detail: `Shake ${round3(s.intensity)} • ${s.durationFrames}f`
      });
    }
    for (const imp of this.impactFrames.values()) {
      layers.push({
        id: imp.id,
        name: imp.name,
        kind: 'impact_frame',
        triggerFrame: imp.frame,
        durationFrames: imp.durationFrames,
        color: imp.mode === 'white_flash' ? '#FFFFFF' : (imp.mode === 'bw_high_contrast' ? '#E2E8F0' : imp.colorHex),
        detail: `${imp.mode} • ${imp.durationFrames}f`
      });
    }

    return {
      layers,
      postProcess: this.getPostProcessState()
    };
  }
}
