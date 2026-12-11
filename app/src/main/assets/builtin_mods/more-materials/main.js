let selectedPresetId = 'animated_lava';

function createBrushedMetalTexture(THREE) {
  const w = 256;
  const h = 256;
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    ctx.fillStyle = '#9BA3AE';
    ctx.fillRect(0, 0, w, h);
    for (let y = 0; y < h; y++) {
      const shade = 140 + Math.floor(Math.sin(y * 0.45) * 14 + (Math.random() - 0.5) * 26);
      ctx.fillStyle = `rgb(${shade}, ${shade + 2}, ${shade + 6})`;
      ctx.fillRect(0, y, w, 1);
    }
    for (let i = 0; i < 280; i++) {
      const y = Math.random() * h;
      const x = Math.random() * w;
      const len = 30 + Math.random() * 140;
      const bright = Math.random() > 0.5 ? 'rgba(255,255,255,0.14)' : 'rgba(20,24,30,0.14)';
      ctx.fillStyle = bright;
      ctx.fillRect(x, y, len, 1);
    }
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(2, 2);
  tex.colorSpace = THREE.SRGBColorSpace;
  return tex;
}

function createProceduralWoodTexture(THREE) {
  const w = 256;
  const h = 256;
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    const img = ctx.createImageData(w, h);
    const data = img.data;
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const nx = x / w;
        const ny = y / h;
        const grain = Math.sin(
          (nx * 28.0 + Math.sin(ny * 8.0 + Math.cos(nx * 6.0)) * 1.8) * Math.PI * 0.5
        );
        const fine = Math.sin(nx * 140.0 + ny * 6.0) * 0.08;
        const t = Math.max(0, Math.min(1, grain * 0.5 + 0.5 + fine));
        const r = Math.round(92 + t * 84);
        const g = Math.round(54 + t * 56);
        const b = Math.round(28 + t * 30);
        const idx = (y * w + x) * 4;
        data[idx] = r;
        data[idx + 1] = g;
        data[idx + 2] = b;
        data[idx + 3] = 255;
      }
    }
    ctx.putImageData(img, 0, 0);
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(2, 2);
  tex.colorSpace = THREE.SRGBColorSpace;
  return tex;
}

function createProceduralMarbleTexture(THREE) {
  const w = 256;
  const h = 256;
  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  if (ctx) {
    const img = ctx.createImageData(w, h);
    const data = img.data;
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        const u = x / w;
        const v = y / h;
        const turb =
          Math.sin(u * 9.0 + Math.cos(v * 7.0) * 1.4) * 0.5 +
          Math.sin((u + v) * 15.0 + Math.sin(u * 13.0)) * 0.25 +
          Math.cos((u * 2.0 - v) * 21.0) * 0.15;
        const vein = Math.pow(Math.abs(Math.sin((u * 4.5 + v * 3.0 + turb * 0.85) * Math.PI)), 0.35);
        const r = Math.round(135 + vein * 110);
        const g = Math.round(140 + vein * 107);
        const b = Math.round(148 + vein * 102);
        const idx = (y * w + x) * 4;
        data[idx] = r;
        data[idx + 1] = g;
        data[idx + 2] = b;
        data[idx + 3] = 255;
      }
    }
    ctx.putImageData(img, 0, 0);
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(2, 2);
  tex.colorSpace = THREE.SRGBColorSpace;
  return tex;
}

function registerAllPresets(api) {
  // 1. Clear Glass (Transmission + Fresnel highlight)
  api.materials.registerPreset({
    id: 'clear_glass',
    name: 'Clear Glass',
    category: 'Glass',
    previewHex: '#BAE6FD',
    animated: false,
    createMaterial(THREE, overrides, envTexture) {
      return new THREE.MeshPhysicalMaterial({
        color: new THREE.Color(overrides?.tint_hex || '#E0F2FE'),
        roughness: 0.04,
        metalness: 0.02,
        transmission: 0.86,
        ior: 1.5,
        thickness: 0.6,
        transparent: true,
        opacity: 0.42,
        clearcoat: 1.0,
        clearcoatRoughness: 0.04,
        envMap: envTexture || null,
        envMapIntensity: 1.45
      });
    }
  });

  // 2. Animated Lava (Custom GLSL procedural flowing magma)
  api.materials.registerPreset({
    id: 'animated_lava',
    name: 'Animated Lava',
    category: 'GLSL Shader',
    previewHex: '#FF5719',
    animated: true,
    createMaterial(THREE) {
      return new THREE.ShaderMaterial({
        uniforms: {
          uTime: { value: 0 }
        },
        vertexShader: `
          varying vec3 vPos;
          varying vec3 vNormalDir;
          void main() {
            vPos = position;
            vNormalDir = normalize(normalMatrix * normal);
            gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
          }
        `,
        fragmentShader: `
          uniform float uTime;
          varying vec3 vPos;
          varying vec3 vNormalDir;

          float hash(vec3 p) {
            p = fract(p * 0.3183099 + 0.1);
            p *= 17.0;
            return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
          }

          float noise(vec3 x) {
            vec3 i = floor(x);
            vec3 f = fract(x);
            f = f * f * (3.0 - 2.0 * f);
            return mix(
              mix(mix(hash(i + vec3(0,0,0)), hash(i + vec3(1,0,0)), f.x),
                  mix(hash(i + vec3(0,1,0)), hash(i + vec3(1,1,0)), f.x), f.y),
              mix(mix(hash(i + vec3(0,0,1)), hash(i + vec3(1,0,1)), f.x),
                  mix(hash(i + vec3(0,1,1)), hash(i + vec3(1,1,1)), f.x), f.y),
              f.z
            );
          }

          float fbm(vec3 p) {
            float v = 0.0;
            float a = 0.5;
            for (int i = 0; i < 4; i++) {
              v += a * noise(p);
              p *= 2.05;
              a *= 0.5;
            }
            return v;
          }

          void main() {
            vec3 p = vPos * 2.4 + vec3(0.0, -uTime * 0.45, uTime * 0.25);
            float n = fbm(p + fbm(p * 1.4 + uTime * 0.2));
            float heat = smoothstep(0.28, 0.78, n);

            vec3 crust = vec3(0.11, 0.05, 0.04);
            vec3 magmaRed = vec3(0.92, 0.18, 0.02);
            vec3 magmaOrange = vec3(1.0, 0.58, 0.06);
            vec3 magmaCore = vec3(1.0, 0.96, 0.65);

            vec3 col = mix(crust, magmaRed, smoothstep(0.15, 0.48, heat));
            col = mix(col, magmaOrange, smoothstep(0.45, 0.76, heat));
            col = mix(col, magmaCore, smoothstep(0.76, 0.96, heat));

            float pulse = 0.92 + 0.08 * sin(uTime * 3.0 + n * 6.0);
            gl_FragColor = vec4(col * pulse, 1.0);
          }
        `
      });
    },
    onUpdate(material, _dt, elapsedSec) {
      if (material.uniforms && material.uniforms.uTime) {
        material.uniforms.uTime.value = elapsedSec;
      }
    }
  });

  // 3. Toon / Cel-Shading (Anime stepped lighting + rim)
  api.materials.registerPreset({
    id: 'toon_cel',
    name: 'Toon / Cel-Shading',
    category: 'GLSL Shader',
    previewHex: '#F472B6',
    animated: false,
    createMaterial(THREE, overrides) {
      return new THREE.ShaderMaterial({
        uniforms: {
          uBaseColor: { value: new THREE.Color(overrides?.tint_hex || '#FB7185') },
          uLightDir: { value: new THREE.Vector3(0.55, 0.8, 0.45).normalize() }
        },
        vertexShader: `
          varying vec3 vNormalWorld;
          varying vec3 vWorldPos;
          void main() {
            vNormalWorld = normalize(mat3(modelMatrix) * normal);
            vec4 wp = modelMatrix * vec4(position, 1.0);
            vWorldPos = wp.xyz;
            gl_Position = projectionMatrix * viewMatrix * wp;
          }
        `,
        fragmentShader: `
          uniform vec3 uBaseColor;
          uniform vec3 uLightDir;
          varying vec3 vNormalWorld;
          varying vec3 vWorldPos;
          void main() {
            vec3 N = normalize(vNormalWorld);
            vec3 V = normalize(cameraPosition - vWorldPos);
            float ndl = dot(N, normalize(uLightDir));

            float band = ndl > 0.68 ? 1.05 : (ndl > 0.28 ? 0.76 : (ndl > -0.15 ? 0.48 : 0.28));
            float rim = step(0.66, 1.0 - max(dot(N, V), 0.0));
            float outline = step(0.84, 1.0 - max(dot(N, V), 0.0));

            vec3 col = uBaseColor * band + vec3(0.28, 0.32, 0.38) * rim * 0.45;
            col = mix(col, vec3(0.06, 0.07, 0.1), outline * 0.85);
            gl_FragColor = vec4(col, 1.0);
          }
        `
      });
    }
  });

  // 4. Sci-Fi Hologram (GLSL scanline + Fresnel glow)
  api.materials.registerPreset({
    id: 'scifi_hologram',
    name: 'Sci-Fi Hologram',
    category: 'GLSL Shader',
    previewHex: '#22D3EE',
    animated: true,
    createMaterial(THREE, overrides) {
      return new THREE.ShaderMaterial({
        transparent: true,
        depthWrite: false,
        side: THREE.DoubleSide,
        blending: THREE.AdditiveBlending,
        uniforms: {
          uTime: { value: 0 },
          uColor: { value: new THREE.Color(overrides?.tint_hex || '#22D3EE') }
        },
        vertexShader: `
          varying vec3 vWorldPos;
          varying vec3 vNormalWorld;
          void main() {
            vNormalWorld = normalize(mat3(modelMatrix) * normal);
            vec4 wp = modelMatrix * vec4(position, 1.0);
            vWorldPos = wp.xyz;
            gl_Position = projectionMatrix * viewMatrix * wp;
          }
        `,
        fragmentShader: `
          uniform float uTime;
          uniform vec3 uColor;
          varying vec3 vWorldPos;
          varying vec3 vNormalWorld;
          void main() {
            vec3 N = normalize(vNormalWorld);
            vec3 V = normalize(cameraPosition - vWorldPos);
            float fresnel = pow(1.0 - abs(dot(N, V)), 2.2);
            float scanline = 0.55 + 0.45 * sin(vWorldPos.y * 38.0 - uTime * 7.5);
            float sweep = smoothstep(0.82, 1.0, sin(vWorldPos.y * 2.5 - uTime * 2.2) * 0.5 + 0.5);
            float flicker = 0.90 + 0.10 * sin(uTime * 27.0);
            float alpha = clamp((0.20 + fresnel * 0.85) * scanline + sweep * 0.35, 0.08, 0.95) * flicker;
            vec3 col = uColor * (0.85 + fresnel * 1.15 + sweep * 0.7);
            gl_FragColor = vec4(col, alpha);
          }
        `
      });
    },
    onUpdate(material, _dt, elapsedSec) {
      if (material.uniforms && material.uniforms.uTime) {
        material.uniforms.uTime.value = elapsedSec;
      }
    }
  });

  // 5. Ocean Water (Animated reflective ripple shader)
  api.materials.registerPreset({
    id: 'ocean_water',
    name: 'Ocean Water',
    category: 'GLSL Shader',
    previewHex: '#0284C7',
    animated: true,
    createMaterial(THREE, overrides) {
      return new THREE.ShaderMaterial({
        transparent: true,
        uniforms: {
          uTime: { value: 0 },
          uColor: { value: new THREE.Color(overrides?.tint_hex || '#0284C7') }
        },
        vertexShader: `
          uniform float uTime;
          varying vec3 vWorldPos;
          varying vec3 vNormalWorld;
          void main() {
            vec3 p = position;
            float ripple = sin(p.x * 5.0 + uTime * 2.2) * cos(p.z * 5.0 - uTime * 1.8) * 0.025;
            p += normal * ripple;
            vNormalWorld = normalize(mat3(modelMatrix) * normal);
            vec4 wp = modelMatrix * vec4(p, 1.0);
            vWorldPos = wp.xyz;
            gl_Position = projectionMatrix * viewMatrix * wp;
          }
        `,
        fragmentShader: `
          uniform float uTime;
          uniform vec3 uColor;
          varying vec3 vWorldPos;
          varying vec3 vNormalWorld;
          void main() {
            vec3 N = normalize(vNormalWorld + vec3(
              sin(vWorldPos.x * 11.0 + uTime * 2.5) * 0.09,
              0.0,
              cos(vWorldPos.z * 11.0 - uTime * 2.1) * 0.09
            ));
            vec3 V = normalize(cameraPosition - vWorldPos);
            vec3 L = normalize(vec3(0.5, 0.85, 0.4));
            vec3 H = normalize(L + V);
            float fresnel = pow(1.0 - max(dot(N, V), 0.0), 3.0);
            float spec = pow(max(dot(N, H), 0.0), 64.0);
            vec3 deep = uColor * 0.32;
            vec3 surface = mix(deep, uColor * 1.25, 0.45 + 0.55 * max(dot(N, L), 0.0));
            vec3 col = mix(surface, vec3(0.75, 0.92, 1.0), fresnel * 0.55) + vec3(1.0) * spec * 0.9;
            gl_FragColor = vec4(col, 0.88);
          }
        `
      });
    },
    onUpdate(material, _dt, elapsedSec) {
      if (material.uniforms && material.uniforms.uTime) {
        material.uniforms.uTime.value = elapsedSec;
      }
    }
  });

  // 6. Brushed Metal (Procedural brushed aluminum texture)
  api.materials.registerPreset({
    id: 'brushed_metal',
    name: 'Brushed Metal',
    category: 'Procedural PBR',
    previewHex: '#94A3B8',
    animated: false,
    createMaterial(THREE, overrides, envTexture) {
      const tex = createBrushedMetalTexture(THREE);
      return new THREE.MeshStandardMaterial({
        color: new THREE.Color(overrides?.tint_hex || '#CBD5E1'),
        map: tex,
        bumpMap: tex,
        bumpScale: 0.015,
        roughness: 0.28,
        metalness: 0.94,
        envMap: envTexture || null,
        envMapIntensity: 1.25
      });
    }
  });

  // 7. Procedural Wood (Procedural CanvasTexture grain)
  api.materials.registerPreset({
    id: 'procedural_wood',
    name: 'Procedural Wood',
    category: 'Procedural PBR',
    previewHex: '#A16207',
    animated: false,
    createMaterial(THREE, overrides, envTexture) {
      const tex = createProceduralWoodTexture(THREE);
      return new THREE.MeshStandardMaterial({
        color: new THREE.Color(overrides?.tint_hex || '#FFFFFF'),
        map: tex,
        bumpMap: tex,
        bumpScale: 0.02,
        roughness: 0.62,
        metalness: 0.02,
        envMap: envTexture || null,
        envMapIntensity: 0.7
      });
    }
  });

  // 8. Procedural Marble (Procedural veined stone CanvasTexture)
  api.materials.registerPreset({
    id: 'procedural_marble',
    name: 'Procedural Marble',
    category: 'Procedural PBR',
    previewHex: '#E2E8F0',
    animated: false,
    createMaterial(THREE, overrides, envTexture) {
      const tex = createProceduralMarbleTexture(THREE);
      return new THREE.MeshStandardMaterial({
        color: new THREE.Color(overrides?.tint_hex || '#FFFFFF'),
        map: tex,
        roughness: 0.16,
        metalness: 0.04,
        envMap: envTexture || null,
        envMapIntensity: 1.1
      });
    }
  });
}

export function onLoad(api) {
  registerAllPresets(api);

  api.mcp.registerTool('mod_materials_apply_preset', (args = {}) => {
    if (!args.preset) {
      throw new Error("Missing required argument 'preset' (e.g. 'Animated Lava', 'Clear Glass', 'Sci-Fi Hologram').");
    }
    const res = api.materials.applyPreset(args.preset, args.object_id || null, {
      tint_hex: args.tint_hex
    });
    api.ui.toast(`Applied ${res.presetName} to ${res.objectName}`);
    return res;
  });

  api.ui.log('Registered 8 PBR & custom GLSL shader material presets');
}

export function onAction(actionId, params = {}, api) {
  switch (actionId) {
    case 'select_preset':
      selectedPresetId = String(params.value || 'animated_lava');
      return { selectedPresetId };
    case 'apply_selected_preset': {
      const res = api.materials.applyPreset(selectedPresetId);
      api.ui.toast(`Applied ${res.presetName} to ${res.objectName}`);
      return res;
    }
    case 'apply_animated_lava': {
      const res = api.materials.applyPreset('animated_lava');
      api.ui.toast(`Applied ${res.presetName}`);
      return res;
    }
    case 'apply_clear_glass': {
      const res = api.materials.applyPreset('clear_glass');
      api.ui.toast(`Applied ${res.presetName}`);
      return res;
    }
    case 'apply_scifi_hologram': {
      const res = api.materials.applyPreset('scifi_hologram');
      api.ui.toast(`Applied ${res.presetName}`);
      return res;
    }
    case 'apply_toon_cel': {
      const res = api.materials.applyPreset('toon_cel');
      api.ui.toast(`Applied ${res.presetName}`);
      return res;
    }
    default:
      return { ok: true };
  }
}

export function onUnload(api) {
  api.ui.log('More Materials Library unloaded');
}
