const MAX_DROPLETS = 450;

const state = {
  mode: 'water_surface',
  waveHeight: 0.18,
  waveSpeed: 1.4,
  viscosity: 0.18,
  gravity: 9.8,
  color: '#0EA5E9',
  domainSize: { x: 4.4, y: 2.2, z: 4.4 },
  domainCenter: { x: 0, y: 1.1, z: 0 },
  particleCount: 320,
  domain: null,
  unsubReset: null
};

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function parseVec3(raw, fallback) {
  if (!raw) return { ...fallback };
  if (Array.isArray(raw) && raw.length >= 3) {
    return {
      x: Number(raw[0]) || fallback.x,
      y: Number(raw[1]) || fallback.y,
      z: Number(raw[2]) || fallback.z
    };
  }
  return {
    x: Number(raw.x) || fallback.x,
    y: Number(raw.y) || fallback.y,
    z: Number(raw.z) || fallback.z
  };
}

function clearDomain(api) {
  if (state.domain) {
    api.scene.removeObject(state.domain.group);
    state.domain = null;
  }
}

function createWaterSurfaceDomain(api) {
  const { THREE } = api;
  const group = new THREE.Group();
  group.name = 'LiquidWaterSurfaceDomain';
  group.position.set(state.domainCenter.x, state.domainCenter.y, state.domainCenter.z);

  const sx = state.domainSize.x;
  const sy = state.domainSize.y;
  const sz = state.domainSize.z;

  // Translucent domain bounding wireframe box
  const boxGeom = new THREE.BoxGeometry(sx, sy, sz);
  const edgesGeom = new THREE.EdgesGeometry(boxGeom);
  boxGeom.dispose();
  const boxWire = new THREE.LineSegments(
    edgesGeom,
    new THREE.LineBasicMaterial({ color: '#38BDF8', transparent: true, opacity: 0.35 })
  );
  boxWire.raycast = () => {};
  group.add(boxWire);

  // Subdivided water surface mesh with Gerstner + peak foam + Fresnel reflection shader
  const planeGeom = new THREE.PlaneGeometry(sx * 0.98, sz * 0.98, 44, 44);
  planeGeom.rotateX(-Math.PI / 2);

  const waterMat = new THREE.ShaderMaterial({
    transparent: true,
    side: THREE.DoubleSide,
    uniforms: {
      uTime: { value: 0 },
      uWaveHeight: { value: state.waveHeight },
      uWaveSpeed: { value: state.waveSpeed },
      uDeepColor: { value: new THREE.Color(state.color).multiplyScalar(0.38) },
      uShallowColor: { value: new THREE.Color(state.color) },
      uFoamColor: { value: new THREE.Color('#F0F9FF') }
    },
    vertexShader: `
      uniform float uTime;
      uniform float uWaveHeight;
      uniform float uWaveSpeed;
      varying float vCrest;
      varying vec3 vWorldPos;
      varying vec3 vNormalDir;

      void main() {
        vec3 pos = position;
        float t = uTime * uWaveSpeed;

        // 3 directional Gerstner-inspired waves
        float w1 = sin(pos.x * 2.1 + pos.z * 0.9 + t * 2.1);
        float w2 = cos(pos.z * 2.8 - pos.x * 1.1 + t * 1.7);
        float w3 = sin((pos.x - pos.z) * 3.6 + t * 2.7);
        float h = (w1 * 0.48 + w2 * 0.34 + w3 * 0.18) * uWaveHeight;

        pos.y += h;
        pos.x += cos(pos.x * 2.1 + t * 2.1) * uWaveHeight * 0.16;
        pos.z += sin(pos.z * 2.8 + t * 1.7) * uWaveHeight * 0.16;

        // Analytical approximate slope normal
        float dhdx = (cos(pos.x * 2.1 + pos.z * 0.9 + t * 2.1) * 2.1 * 0.48
                    + sin(pos.z * 2.8 - pos.x * 1.1 + t * 1.7) * 1.1 * 0.34
                    + cos((pos.x - pos.z) * 3.6 + t * 2.7) * 3.6 * 0.18) * uWaveHeight;
        float dhdz = (cos(pos.x * 2.1 + pos.z * 0.9 + t * 2.1) * 0.9 * 0.48
                    - sin(pos.z * 2.8 - pos.x * 1.1 + t * 1.7) * 2.8 * 0.34
                    - cos((pos.x - pos.z) * 3.6 + t * 2.7) * 3.6 * 0.18) * uWaveHeight;

        vec3 localNormal = normalize(vec3(-dhdx, 1.0, -dhdz));
        vNormalDir = normalize(mat3(modelMatrix) * localNormal);
        vCrest = clamp((h / max(uWaveHeight, 0.01)) * 0.5 + 0.5, 0.0, 1.0);

        vec4 worldPosition = modelMatrix * vec4(pos, 1.0);
        vWorldPos = worldPosition.xyz;
        gl_Position = projectionMatrix * viewMatrix * worldPosition;
      }
    `,
    fragmentShader: `
      uniform vec3 uDeepColor;
      uniform vec3 uShallowColor;
      uniform vec3 uFoamColor;
      varying float vCrest;
      varying vec3 vWorldPos;
      varying vec3 vNormalDir;

      void main() {
        vec3 N = normalize(vNormalDir);
        vec3 V = normalize(cameraPosition - vWorldPos);
        vec3 L = normalize(vec3(0.55, 0.82, 0.45));
        vec3 H = normalize(L + V);

        float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
        float diff = max(dot(N, L), 0.0);
        float spec = pow(max(dot(N, H), 0.0), 56.0);

        vec3 baseCol = mix(uDeepColor, uShallowColor, vCrest * 0.85 + diff * 0.25);
        vec3 skyReflect = vec3(0.76, 0.91, 1.0);
        vec3 col = mix(baseCol, skyReflect, fresnel * 0.52);

        // Peak wave foam
        float foam = smoothstep(0.76, 0.96, vCrest);
        col = mix(col, uFoamColor, foam * 0.72);
        col += vec3(1.0) * spec * 0.85;

        gl_FragColor = vec4(col, 0.86);
      }
    `
  });

  const waterMesh = new THREE.Mesh(planeGeom, waterMat);
  waterMesh.position.y = -sy * 0.15;
  waterMesh.raycast = () => {};
  group.add(waterMesh);

  // Subtle translucent water volume sides below surface
  const bodyGeom = new THREE.BoxGeometry(sx * 0.98, sy * 0.35, sz * 0.98);
  const bodyMat = new THREE.MeshStandardMaterial({
    color: new THREE.Color(state.color).multiplyScalar(0.55),
    roughness: 0.18,
    metalness: 0.05,
    transparent: true,
    opacity: 0.28,
    depthWrite: false
  });
  const bodyMesh = new THREE.Mesh(bodyGeom, bodyMat);
  bodyMesh.position.y = -sy * 0.325;
  bodyMesh.raycast = () => {};
  group.add(bodyMesh);

  api.scene.addObject(group);

  return {
    mode: 'water_surface',
    group,
    waterMat,
    bodyMat
  };
}

function createLiquidParticlesDomain(api) {
  const { THREE } = api;
  const group = new THREE.Group();
  group.name = 'LiquidParticlesDomain';
  group.position.set(state.domainCenter.x, state.domainCenter.y, state.domainCenter.z);

  const sx = state.domainSize.x;
  const sy = state.domainSize.y;
  const sz = state.domainSize.z;
  const halfX = sx * 0.5 - 0.12;
  const halfY = sy * 0.5 - 0.12;
  const halfZ = sz * 0.5 - 0.12;

  const boxGeom = new THREE.BoxGeometry(sx, sy, sz);
  const edgesGeom = new THREE.EdgesGeometry(boxGeom);
  boxGeom.dispose();
  const boxWire = new THREE.LineSegments(
    edgesGeom,
    new THREE.LineBasicMaterial({ color: '#38BDF8', transparent: true, opacity: 0.42 })
  );
  boxWire.raycast = () => {};
  group.add(boxWire);

  const count = Math.min(MAX_DROPLETS, Math.max(50, Math.round(state.particleCount)));
  const dropletGeom = new THREE.IcosahedronGeometry(0.11, 1);
  const dropletMat = new THREE.MeshPhysicalMaterial({
    color: new THREE.Color(state.color),
    roughness: 0.08,
    metalness: 0.05,
    clearcoat: 1.0,
    clearcoatRoughness: 0.06,
    transparent: true,
    opacity: 0.88
  });

  const instanced = new THREE.InstancedMesh(dropletGeom, dropletMat, count);
  instanced.instanceMatrix.setUsage(THREE.DynamicDrawUsage);
  instanced.raycast = () => {};
  group.add(instanced);

  const droplets = [];
  const dummy = new THREE.Object3D();

  const initDroplets = () => {
    droplets.length = 0;
    for (let i = 0; i < count; i++) {
      const px = (Math.random() - 0.5) * halfX * 1.1;
      const py = halfY * 0.15 + Math.random() * halfY * 0.8;
      const pz = (Math.random() - 0.5) * halfZ * 1.1;
      droplets.push({
        x: px,
        y: py,
        z: pz,
        vx: (Math.random() - 0.5) * 1.4,
        vy: -Math.random() * 0.8,
        vz: (Math.random() - 0.5) * 1.4,
        r: 0.82 + Math.random() * 0.36
      });
      dummy.position.set(px, py, pz);
      dummy.scale.setScalar(droplets[i].r);
      dummy.updateMatrix();
      instanced.setMatrixAt(i, dummy.matrix);
    }
    instanced.instanceMatrix.needsUpdate = true;
  };

  initDroplets();
  api.scene.addObject(group);

  return {
    mode: 'liquid_particles',
    group,
    instanced,
    dropletMat,
    droplets,
    dummy,
    bounds: { halfX, halfY, halfZ },
    resetFn: initDroplets
  };
}

function buildDomain(api) {
  clearDomain(api);
  state.domain = state.mode === 'liquid_particles'
    ? createLiquidParticlesDomain(api)
    : createWaterSurfaceDomain(api);
  return state.domain;
}

function applyConfig(api, cfg = {}) {
  if (cfg.clear === true) {
    clearDomain(api);
    return;
  }
  let rebuildNeeded = false;
  if (cfg.mode === 'water_surface' || cfg.mode === 'liquid_particles') {
    if (state.mode !== cfg.mode) {
      state.mode = cfg.mode;
      rebuildNeeded = true;
    }
    api.ui.syncControl('mode', state.mode);
  }
  if (cfg.wave_height !== undefined) {
    state.waveHeight = clamp(cfg.wave_height, 0.02, 0.65, state.waveHeight);
    api.ui.syncControl('wave_height', state.waveHeight);
  }
  if (cfg.wave_speed !== undefined) {
    state.waveSpeed = clamp(cfg.wave_speed, 0.2, 4.0, state.waveSpeed);
    api.ui.syncControl('wave_speed', state.waveSpeed);
  }
  if (cfg.viscosity !== undefined) {
    state.viscosity = clamp(cfg.viscosity, 0.02, 0.9, state.viscosity);
    api.ui.syncControl('viscosity', state.viscosity);
  }
  if (cfg.gravity !== undefined) {
    state.gravity = clamp(cfg.gravity, 1.0, 18.0, state.gravity);
    api.ui.syncControl('gravity', state.gravity);
  }
  if (typeof cfg.color === 'string' && /^#?[0-9A-Fa-f]{6}$/.test(cfg.color.trim())) {
    const hex = cfg.color.trim().startsWith('#') ? cfg.color.trim().toUpperCase() : `#${cfg.color.trim().toUpperCase()}`;
    state.color = hex;
    api.ui.syncControl('liquid_color', hex);
  }

  if (state.domain) {
    if (rebuildNeeded) {
      buildDomain(api);
    } else if (state.domain.mode === 'water_surface') {
      state.domain.waterMat.uniforms.uWaveHeight.value = state.waveHeight;
      state.domain.waterMat.uniforms.uWaveSpeed.value = state.waveSpeed;
      state.domain.waterMat.uniforms.uShallowColor.value.set(state.color);
      state.domain.waterMat.uniforms.uDeepColor.value.set(state.color).multiplyScalar(0.38);
      state.domain.bodyMat.color.set(state.color).multiplyScalar(0.55);
    } else if (state.domain.mode === 'liquid_particles') {
      state.domain.dropletMat.color.set(state.color);
    }
  }
}

export function onLoad(api) {
  state.unsubReset = api.simulation.onReset(() => {
    if (state.domain && state.domain.mode === 'liquid_particles' && state.domain.resetFn) {
      state.domain.resetFn();
    }
  });

  api.mcp.registerTool('mod_liquid_create_domain', (args = {}) => {
    if (args.mode === 'water_surface' || args.mode === 'liquid_particles') {
      state.mode = args.mode;
      api.ui.syncControl('mode', state.mode);
    }
    if (args.position) {
      state.domainCenter = parseVec3(args.position, state.domainCenter);
    }
    if (args.size) {
      const sz = parseVec3(args.size, state.domainSize);
      state.domainSize = {
        x: clamp(sz.x, 1.0, 14.0, 4.4),
        y: clamp(sz.y, 0.8, 8.0, 2.2),
        z: clamp(sz.z, 1.0, 14.0, 4.4)
      };
    }
    if (args.particle_count !== undefined) {
      state.particleCount = Math.round(clamp(args.particle_count, 50, MAX_DROPLETS, 320));
    }
    if (args.color) {
      applyConfig(api, { color: args.color });
    }
    buildDomain(api);
    api.ui.toast(`Liquid domain created (${state.mode})`);
    return {
      ok: true,
      mode: state.mode,
      position: state.domainCenter,
      size: state.domainSize,
      color: state.color
    };
  });

  api.mcp.registerTool('mod_liquid_configure', (args = {}) => {
    applyConfig(api, args);
    return {
      ok: true,
      has_domain: Boolean(state.domain),
      mode: state.mode,
      wave_height: state.waveHeight,
      wave_speed: state.waveSpeed,
      viscosity: state.viscosity,
      gravity: state.gravity,
      color: state.color
    };
  });

  api.ui.log('Liquid Simulation ready (Water Surface + Instanced Droplets)');
}

export function onUpdate(dt, api) {
  const dom = state.domain;
  if (!dom) return;

  if (dom.mode === 'water_surface') {
    dom.waterMat.uniforms.uTime.value = api.simulation.getElapsedTime();
    return;
  }

  // Lightweight 60 FPS particle physics inside bounding domain
  const { droplets, dummy, instanced, bounds } = dom;
  const damping = Math.max(0.84, 1.0 - state.viscosity * dt * 2.2);
  const restitution = Math.max(0.12, 0.45 - state.viscosity * 0.35);
  const t = api.simulation.getElapsedTime();
  const count = droplets.length;

  for (let i = 0; i < count; i++) {
    const d = droplets[i];
    d.vy -= state.gravity * dt;

    // Gentle slosh wave impulse near floor so fluid stays lively
    if (d.y < -bounds.halfY + 0.35) {
      d.vx += Math.sin(t * state.waveSpeed * 1.6 + d.z * 1.4) * state.waveHeight * 2.4 * dt;
      d.vz += Math.cos(t * state.waveSpeed * 1.3 + d.x * 1.4) * state.waveHeight * 2.4 * dt;
    }

    d.vx *= damping;
    d.vy *= damping;
    d.vz *= damping;

    d.x += d.vx * dt;
    d.y += d.vy * dt;
    d.z += d.vz * dt;

    if (d.y < -bounds.halfY) {
      d.y = -bounds.halfY;
      d.vy = Math.abs(d.vy) * restitution;
      // Lateral spread on impact
      const angle = (i * 2.39996 + t) % 6.283;
      d.vx += Math.cos(angle) * 0.08 * (1 - state.viscosity);
      d.vz += Math.sin(angle) * 0.08 * (1 - state.viscosity);
    } else if (d.y > bounds.halfY) {
      d.y = bounds.halfY;
      d.vy = -Math.abs(d.vy) * restitution;
    }

    if (d.x < -bounds.halfX) {
      d.x = -bounds.halfX;
      d.vx = Math.abs(d.vx) * restitution;
    } else if (d.x > bounds.halfX) {
      d.x = bounds.halfX;
      d.vx = -Math.abs(d.vx) * restitution;
    }

    if (d.z < -bounds.halfZ) {
      d.z = -bounds.halfZ;
      d.vz = Math.abs(d.vz) * restitution;
    } else if (d.z > bounds.halfZ) {
      d.z = bounds.halfZ;
      d.vz = -Math.abs(d.vz) * restitution;
    }

    dummy.position.set(d.x, d.y, d.z);
    const speedStretch = Math.min(1.45, 1.0 + Math.abs(d.vy) * 0.06);
    dummy.scale.set(d.r, d.r * speedStretch, d.r);
    dummy.updateMatrix();
    instanced.setMatrixAt(i, dummy.matrix);
  }
  instanced.instanceMatrix.needsUpdate = true;
}

export function onAction(actionId, params = {}, api) {
  switch (actionId) {
    case 'set_mode':
      applyConfig(api, { mode: params.value });
      if (state.domain) api.ui.toast(`Switched to ${state.mode}`);
      return { mode: state.mode };
    case 'create_domain':
      buildDomain(api);
      api.ui.toast(`Spawned ${state.mode === 'water_surface' ? 'Water Surface' : 'Liquid Particles'} domain`);
      return { ok: true, mode: state.mode };
    case 'clear_domain':
      clearDomain(api);
      api.ui.toast('Cleared liquid domain');
      return { ok: true };
    case 'set_wave_height':
      applyConfig(api, { wave_height: params.value });
      return { waveHeight: state.waveHeight };
    case 'set_wave_speed':
      applyConfig(api, { wave_speed: params.value });
      return { waveSpeed: state.waveSpeed };
    case 'set_viscosity':
      applyConfig(api, { viscosity: params.value });
      return { viscosity: state.viscosity };
    case 'set_gravity':
      applyConfig(api, { gravity: params.value });
      return { gravity: state.gravity };
    case 'set_color':
      applyConfig(api, { color: params.value });
      return { color: state.color };
    case 'reset_liquid':
      if (state.domain && state.domain.mode === 'liquid_particles' && state.domain.resetFn) {
        state.domain.resetFn();
        api.ui.toast('Reset liquid particles');
      } else {
        api.simulation.reset();
        api.ui.toast('Reset fluid clock');
      }
      return { ok: true };
    default:
      return { ok: true };
  }
}

export function onUnload(api) {
  clearDomain(api);
  if (state.unsubReset) {
    state.unsubReset();
    state.unsubReset = null;
  }
}
