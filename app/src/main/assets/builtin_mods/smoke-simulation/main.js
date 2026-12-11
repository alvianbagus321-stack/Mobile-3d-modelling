const MAX_PARTICLES_PER_EMITTER = 220;
const MAX_EMITTERS = 4;

const state = {
  density: 1.0,
  buoyancy: 1.1,
  turbulence: 0.65,
  windX: 0.2,
  windZ: 0.0,
  lifetime: 2.8,
  color: '#CBD5E1',
  emitters: [],
  puffTexture: null,
  unsubReset: null
};

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function parseVec3(raw, fallback = { x: 0, y: 0.5, z: 0 }) {
  if (!raw) return { ...fallback };
  if (Array.isArray(raw) && raw.length >= 3) {
    return {
      x: Number(raw[0]) || 0,
      y: Number(raw[1]) || 0,
      z: Number(raw[2]) || 0
    };
  }
  return {
    x: Number(raw.x) || 0,
    y: Number(raw.y) || 0,
    z: Number(raw.z) || 0
  };
}

function createProceduralPuffTexture(THREE) {
  const size = 128;
  const canvas = document.createElement('canvas');
  canvas.width = size;
  canvas.height = size;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    ctx.clearRect(0, 0, size, size);
    // Layered soft cloud lobes for organic volumetric smoke look
    const puffs = [
      { x: 64, y: 64, r: 58, a: 0.42 },
      { x: 52, y: 56, r: 40, a: 0.34 },
      { x: 76, y: 60, r: 38, a: 0.30 },
      { x: 60, y: 74, r: 36, a: 0.28 },
      { x: 68, y: 48, r: 30, a: 0.24 }
    ];
    for (const p of puffs) {
      const grad = ctx.createRadialGradient(p.x, p.y, 2, p.x, p.y, p.r);
      grad.addColorStop(0.0, `rgba(255, 255, 255, ${p.a})`);
      grad.addColorStop(0.48, `rgba(235, 240, 248, ${p.a * 0.55})`);
      grad.addColorStop(1.0, 'rgba(255, 255, 255, 0.0)');
      ctx.fillStyle = grad;
      ctx.beginPath();
      ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
      ctx.fill();
    }
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.needsUpdate = true;
  return tex;
}

function curlNoise3D(x, y, z, t) {
  const s = 0.85;
  const nx = Math.sin(y * s + t * 1.1) * Math.cos(z * s - t * 0.7);
  const ny = Math.sin(z * s + t * 0.9) * Math.cos(x * s + t * 0.5);
  const nz = Math.cos(x * s - t * 1.2) * Math.sin(y * s + t * 0.8);
  return { x: nx, y: ny * 0.35, z: nz };
}

function spawnEmitter(api, options = {}) {
  const { THREE } = api;
  if (state.emitters.length >= MAX_EMITTERS) {
    const oldest = state.emitters.shift();
    if (oldest) {
      api.scene.removeObject(oldest.group);
    }
  }

  const group = new THREE.Group();
  group.name = `SmokeEmitter_${state.emitters.length + 1}`;

  let attachObjectId = options.attachObjectId || null;
  let basePos = parseVec3(options.position, { x: 0, y: 0.5, z: 0 });
  if (attachObjectId) {
    const targetObj = api.scene.findObjectById(attachObjectId);
    if (targetObj) {
      const wp = new THREE.Vector3();
      targetObj.getWorldPosition(wp);
      basePos = { x: wp.x, y: wp.y + 0.5, z: wp.z };
    } else {
      attachObjectId = null;
    }
  }

  // Subtle emitter ring indicator so user can spot emitter origin
  const markerGeom = new THREE.RingGeometry(0.18, 0.24, 20);
  const markerMat = new THREE.MeshBasicMaterial({
    color: '#94A3B8',
    side: THREE.DoubleSide,
    transparent: true,
    opacity: 0.55
  });
  const marker = new THREE.Mesh(markerGeom, markerMat);
  marker.rotation.x = -Math.PI / 2;
  marker.position.set(basePos.x, basePos.y, basePos.z);
  marker.raycast = () => {};
  group.add(marker);

  const count = MAX_PARTICLES_PER_EMITTER;
  const positions = new Float32Array(count * 3);
  const scales = new Float32Array(count);
  const alphas = new Float32Array(count);
  const angles = new Float32Array(count);

  const particles = [];
  for (let i = 0; i < count; i++) {
    particles.push({
      alive: false,
      age: 0,
      maxLife: state.lifetime,
      vx: 0,
      vy: 0,
      vz: 0,
      spin: (Math.random() - 0.5) * 0.9,
      seed: Math.random() * 100
    });
    positions[i * 3 + 1] = -9999;
    scales[i] = 0;
    alphas[i] = 0;
    angles[i] = Math.random() * Math.PI * 2;
  }

  const geometry = new THREE.BufferGeometry();
  geometry.setAttribute('position', new THREE.BufferAttribute(positions, 3));
  geometry.setAttribute('aScale', new THREE.BufferAttribute(scales, 1));
  geometry.setAttribute('aAlpha', new THREE.BufferAttribute(alphas, 1));
  geometry.setAttribute('aAngle', new THREE.BufferAttribute(angles, 1));

  const material = new THREE.ShaderMaterial({
    transparent: true,
    depthWrite: false,
    blending: THREE.NormalBlending,
    uniforms: {
      uMap: { value: state.puffTexture },
      uColor: { value: new THREE.Color(options.color || state.color) }
    },
    vertexShader: `
      attribute float aScale;
      attribute float aAlpha;
      attribute float aAngle;
      varying float vAlpha;
      varying float vAngle;
      void main() {
        vAlpha = aAlpha;
        vAngle = aAngle;
        vec4 mvPosition = modelViewMatrix * vec4(position, 1.0);
        gl_PointSize = aScale * (320.0 / max(-mvPosition.z, 0.5));
        gl_Position = projectionMatrix * mvPosition;
      }
    `,
    fragmentShader: `
      uniform sampler2D uMap;
      uniform vec3 uColor;
      varying float vAlpha;
      varying float vAngle;
      void main() {
        if (vAlpha <= 0.005) discard;
        vec2 uv = gl_PointCoord - vec2(0.5);
        float c = cos(vAngle);
        float s = sin(vAngle);
        vec2 rotUv = vec2(uv.x * c - uv.y * s, uv.x * s + uv.y * c) + vec2(0.5);
        vec4 tex = texture2D(uMap, rotUv);
        float alpha = tex.a * vAlpha;
        if (alpha <= 0.005) discard;
        vec3 lit = uColor * (0.82 + 0.25 * (1.0 - gl_PointCoord.y));
        gl_FragColor = vec4(lit, alpha);
      }
    `
  });

  const points = new THREE.Points(geometry, material);
  points.frustumCulled = false;
  points.raycast = () => {};
  group.add(points);

  api.scene.addObject(group);

  const emitter = {
    id: `smoke_${Date.now()}_${state.emitters.length + 1}`,
    group,
    marker,
    points,
    geometry,
    material,
    positions,
    scales,
    alphas,
    angles,
    particles,
    origin: new THREE.Vector3(basePos.x, basePos.y, basePos.z),
    attachObjectId,
    spawnCarry: 0
  };

  // Pre-warm a few particles so smoke is immediately visible even on first screenshot
  for (let i = 0; i < 24; i++) {
    spawnSingleParticle(emitter, (i / 24) * state.lifetime * 0.75);
  }
  syncEmitterBuffers(emitter);

  state.emitters.push(emitter);
  return emitter;
}

function spawnSingleParticle(emitter, prewarmAge = 0) {
  const idx = emitter.particles.findIndex((p) => !p.alive);
  if (idx < 0) return;

  const p = emitter.particles[idx];
  p.alive = true;
  p.age = prewarmAge;
  p.maxLife = state.lifetime * (0.75 + Math.random() * 0.45);
  const spread = 0.22;
  const x = emitter.origin.x + (Math.random() - 0.5) * spread;
  const y = emitter.origin.y + Math.random() * 0.1 + prewarmAge * state.buoyancy * 0.65;
  const z = emitter.origin.z + (Math.random() - 0.5) * spread;

  emitter.positions[idx * 3] = x + state.windX * prewarmAge * 0.5;
  emitter.positions[idx * 3 + 1] = y;
  emitter.positions[idx * 3 + 2] = z + state.windZ * prewarmAge * 0.5;

  p.vx = (Math.random() - 0.5) * 0.22;
  p.vy = state.buoyancy * (0.7 + Math.random() * 0.5);
  p.vz = (Math.random() - 0.5) * 0.22;
  emitter.angles[idx] = Math.random() * Math.PI * 2;
}

function syncEmitterBuffers(emitter) {
  const count = emitter.particles.length;
  for (let i = 0; i < count; i++) {
    const p = emitter.particles[i];
    if (!p.alive) {
      emitter.alphas[i] = 0;
      emitter.scales[i] = 0;
      continue;
    }
    const lifeT = Math.min(1, p.age / Math.max(p.maxLife, 0.1));
    const fadeIn = Math.min(1, lifeT / 0.18);
    const fadeOut = Math.pow(1 - lifeT, 1.45);
    emitter.alphas[i] = fadeIn * fadeOut * 0.62;
    emitter.scales[i] = 0.55 + lifeT * 2.1;
  }
  emitter.geometry.attributes.position.needsUpdate = true;
  emitter.geometry.attributes.aScale.needsUpdate = true;
  emitter.geometry.attributes.aAlpha.needsUpdate = true;
  emitter.geometry.attributes.aAngle.needsUpdate = true;
}

function resetAllEmitters() {
  for (const emitter of state.emitters) {
    for (let i = 0; i < emitter.particles.length; i++) {
      emitter.particles[i].alive = false;
      emitter.particles[i].age = 0;
      emitter.positions[i * 3 + 1] = -9999;
      emitter.alphas[i] = 0;
      emitter.scales[i] = 0;
    }
    syncEmitterBuffers(emitter);
  }
}

function clearAllEmitters(api) {
  for (const emitter of state.emitters) {
    api.scene.removeObject(emitter.group);
  }
  state.emitters = [];
}

function applyConfig(api, cfg = {}) {
  if (cfg.clear === true) {
    clearAllEmitters(api);
  }
  if (cfg.density !== undefined) {
    state.density = clamp(cfg.density, 0.1, 3.0, state.density);
    api.ui.syncControl('density', state.density);
  }
  if (cfg.buoyancy !== undefined) {
    state.buoyancy = clamp(cfg.buoyancy, 0.1, 3.5, state.buoyancy);
    api.ui.syncControl('buoyancy', state.buoyancy);
  }
  if (cfg.turbulence !== undefined) {
    state.turbulence = clamp(cfg.turbulence, 0.0, 2.5, state.turbulence);
    api.ui.syncControl('turbulence', state.turbulence);
  }
  if (cfg.wind_x !== undefined) {
    state.windX = clamp(cfg.wind_x, -2.5, 2.5, state.windX);
    api.ui.syncControl('wind_x', state.windX);
  }
  if (cfg.wind_z !== undefined) {
    state.windZ = clamp(cfg.wind_z, -2.5, 2.5, state.windZ);
    api.ui.syncControl('wind_z', state.windZ);
  }
  if (cfg.lifetime !== undefined) {
    state.lifetime = clamp(cfg.lifetime, 0.8, 6.0, state.lifetime);
    api.ui.syncControl('lifetime', state.lifetime);
  }
  if (typeof cfg.color === 'string' && /^#?[0-9A-Fa-f]{6}$/.test(cfg.color.trim())) {
    const hex = cfg.color.trim().startsWith('#') ? cfg.color.trim().toUpperCase() : `#${cfg.color.trim().toUpperCase()}`;
    state.color = hex;
    for (const emitter of state.emitters) {
      emitter.material.uniforms.uColor.value.set(hex);
    }
    api.ui.syncControl('color', hex);
  }
}

export function onLoad(api) {
  state.puffTexture = api.scene.trackResource(createProceduralPuffTexture(api.THREE));
  state.unsubReset = api.simulation.onReset(() => resetAllEmitters());

  api.mcp.registerTool('mod_smoke_add_emitter', (args) => {
    if (args.color || args.density !== undefined) {
      applyConfig(api, { color: args.color, density: args.density });
    }
    const emitter = spawnEmitter(api, {
      position: args.position,
      attachObjectId: args.attach_to_object_id || null,
      color: args.color || state.color
    });
    api.ui.toast(`Smoke emitter spawned (${state.emitters.length} active)`);
    return {
      ok: true,
      emitter_id: emitter.id,
      attached_object_id: emitter.attachObjectId,
      position: { x: emitter.origin.x, y: emitter.origin.y, z: emitter.origin.z },
      active_emitters: state.emitters.length
    };
  });

  api.mcp.registerTool('mod_smoke_configure', (args) => {
    applyConfig(api, args || {});
    return {
      ok: true,
      active_emitters: state.emitters.length,
      config: {
        density: state.density,
        buoyancy: state.buoyancy,
        turbulence: state.turbulence,
        wind_x: state.windX,
        wind_z: state.windZ,
        lifetime: state.lifetime,
        color: state.color
      }
    };
  });

  api.ui.log('Smoke Simulation ready (max 220 GPU soft particles/emitter)');
}

export function onUpdate(dt, api) {
  if (state.emitters.length === 0) return;
  const elapsed = api.simulation.getElapsedTime();
  const tempWp = new api.THREE.Vector3();

  for (const emitter of state.emitters) {
    if (emitter.attachObjectId) {
      const target = api.scene.findObjectById(emitter.attachObjectId);
      if (target) {
        target.getWorldPosition(tempWp);
        emitter.origin.set(tempWp.x, tempWp.y + 0.45, tempWp.z);
        emitter.marker.position.copy(emitter.origin);
      }
    }

    const spawnRate = 36 * state.density;
    emitter.spawnCarry += spawnRate * dt;
    while (emitter.spawnCarry >= 1.0) {
      emitter.spawnCarry -= 1.0;
      spawnSingleParticle(emitter, 0);
    }

    for (let i = 0; i < emitter.particles.length; i++) {
      const p = emitter.particles[i];
      if (!p.alive) continue;
      p.age += dt;
      if (p.age >= p.maxLife) {
        p.alive = false;
        emitter.positions[i * 3 + 1] = -9999;
        continue;
      }

      const px = emitter.positions[i * 3];
      const py = emitter.positions[i * 3 + 1];
      const pz = emitter.positions[i * 3 + 2];

      const curl = curlNoise3D(px + p.seed * 0.03, py, pz, elapsed);
      const vx = p.vx + state.windX + curl.x * state.turbulence;
      const vy = state.buoyancy + curl.y * state.turbulence;
      const vz = p.vz + state.windZ + curl.z * state.turbulence;

      emitter.positions[i * 3] = px + vx * dt;
      emitter.positions[i * 3 + 1] = py + vy * dt;
      emitter.positions[i * 3 + 2] = pz + vz * dt;
      emitter.angles[i] += p.spin * dt;
    }

    syncEmitterBuffers(emitter);
  }
}

export function onAction(actionId, params = {}, api) {
  switch (actionId) {
    case 'spawn_emitter': {
      const e = spawnEmitter(api, { position: { x: 0, y: 0.25, z: 0 } });
      api.ui.toast(`Spawned ${e.group.name}`);
      return { emitterId: e.id };
    }
    case 'attach_emitter': {
      const sel = api.scene.getSelectedRecord();
      if (!sel) {
        api.ui.toast('Select a 3D object first to attach smoke');
        return { ok: false };
      }
      const e = spawnEmitter(api, { attachObjectId: sel.id });
      api.ui.toast(`Smoke attached to ${sel.name}`);
      return { emitterId: e.id, attachedTo: sel.name };
    }
    case 'clear_emitters':
      clearAllEmitters(api);
      api.ui.toast('Cleared all smoke emitters');
      return { ok: true };
    case 'set_density':
      applyConfig(api, { density: params.value });
      return { density: state.density };
    case 'set_buoyancy':
      applyConfig(api, { buoyancy: params.value });
      return { buoyancy: state.buoyancy };
    case 'set_turbulence':
      applyConfig(api, { turbulence: params.value });
      return { turbulence: state.turbulence };
    case 'set_wind_x':
      applyConfig(api, { wind_x: params.value });
      return { windX: state.windX };
    case 'set_wind_z':
      applyConfig(api, { wind_z: params.value });
      return { windZ: state.windZ };
    case 'set_lifetime':
      applyConfig(api, { lifetime: params.value });
      return { lifetime: state.lifetime };
    case 'set_color':
      applyConfig(api, { color: params.value });
      return { color: state.color };
    case 'toggle_sim':
      api.simulation.setRunning(Boolean(params.value));
      return { running: api.simulation.isRunning() };
    case 'reset_smoke':
      resetAllEmitters();
      api.ui.toast('Smoke particles reset');
      return { ok: true };
    default:
      return { ok: true };
  }
}

export function onUnload(api) {
  clearAllEmitters(api);
  if (state.unsubReset) {
    state.unsubReset();
    state.unsubReset = null;
  }
  if (state.puffTexture) {
    state.puffTexture.dispose();
    state.puffTexture = null;
  }
}
