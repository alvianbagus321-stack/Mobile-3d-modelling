import * as THREE from 'three';

// ==================== ENVIRONMENT PRESETS (100% OFFLINE PMREM) ====================

export const ENVIRONMENT_PRESETS = Object.freeze({
  studio_softbox: {
    id: 'studio_softbox',
    name: 'Studio Softbox',
    description: 'Balanced 3-point softbox lighting ideal for refractive glass, chrome, and product renders',
    backgroundColor: '#1F242D',
    hemiSky: '#F8FAFC',
    hemiGround: '#2D3442',
    hemiIntensity: 1.0,
    panels: [
      { color: '#FFFFFF', intensity: 4.2, pos: [0, 7.5, 0], rot: [Math.PI / 2, 0, 0], size: [10, 10] },
      { color: '#E0F2FE', intensity: 3.1, pos: [-7.5, 2.5, 3.0], rot: [0, Math.PI / 2.4, 0], size: [7, 6] },
      { color: '#FEF3C7', intensity: 2.8, pos: [7.5, 2.2, -2.5], rot: [0, -Math.PI / 2.3, 0], size: [7, 6] },
      { color: '#CBD5E1', intensity: 1.4, pos: [0, 2.0, -8.0], rot: [0, 0, 0], size: [10, 5] },
      { color: '#334155', intensity: 0.7, pos: [0, -5.0, 0], rot: [-Math.PI / 2, 0, 0], size: [16, 16] }
    ]
  },
  bright_day: {
    id: 'bright_day',
    name: 'Bright Day',
    description: 'High-key daylight sky dome with crisp overhead sun reflection and warm horizon bounce',
    backgroundColor: '#7CB8F5',
    hemiSky: '#E0F2FE',
    hemiGround: '#8A7E6E',
    hemiIntensity: 1.4,
    panels: [
      { color: '#FFFBEB', intensity: 6.5, pos: [4.5, 7.5, 4.5], rot: [Math.PI / 2.6, 0, -Math.PI / 4], size: [4.5, 4.5] },
      { color: '#BAE6FD', intensity: 2.8, pos: [0, 8.0, 0], rot: [Math.PI / 2, 0, 0], size: [16, 16] },
      { color: '#E0F2FE', intensity: 2.0, pos: [-8.0, 2.5, 0], rot: [0, Math.PI / 2, 0], size: [12, 6] },
      { color: '#FDE68A', intensity: 1.7, pos: [8.0, 2.0, 0], rot: [0, -Math.PI / 2, 0], size: [12, 5] },
      { color: '#94A3B8', intensity: 0.9, pos: [0, -5.0, 0], rot: [-Math.PI / 2, 0, 0], size: [18, 18] }
    ]
  },
  dark_rim: {
    id: 'dark_rim',
    name: 'Dark Rim',
    description: 'High-contrast darkroom studio with dramatic sharp rim strips for automotive & metal',
    backgroundColor: '#0A0D12',
    hemiSky: '#334155',
    hemiGround: '#0F172A',
    hemiIntensity: 0.45,
    panels: [
      { color: '#FFFFFF', intensity: 5.5, pos: [0, 7.2, -3.5], rot: [Math.PI / 2.2, 0, 0], size: [11, 1.8] },
      { color: '#60A5FA', intensity: 4.0, pos: [-7.5, 2.5, -2.0], rot: [0, Math.PI / 2, 0], size: [2.2, 7.5] },
      { color: '#FDBA74', intensity: 3.6, pos: [7.5, 2.5, 2.0], rot: [0, -Math.PI / 2, 0], size: [2.2, 7.5] },
      { color: '#1E293B', intensity: 0.35, pos: [0, -5.0, 0], rot: [-Math.PI / 2, 0, 0], size: [16, 16] }
    ]
  },
  neon_cyber: {
    id: 'neon_cyber',
    name: 'Neon Cyber',
    description: 'Vibrant cyan and magenta neon reflections tailored for sci-fi, chrome, and iridescent shaders',
    backgroundColor: '#0B0A1A',
    hemiSky: '#38BDF8',
    hemiGround: '#4C1D95',
    hemiIntensity: 0.65,
    panels: [
      { color: '#22D3EE', intensity: 5.2, pos: [-7.0, 3.0, 2.0], rot: [0, Math.PI / 2.2, 0], size: [8, 3.5] },
      { color: '#F43F5E', intensity: 4.8, pos: [7.0, 3.0, -2.0], rot: [0, -Math.PI / 2.2, 0], size: [8, 3.5] },
      { color: '#A855F7', intensity: 4.2, pos: [0, 7.5, 0], rot: [Math.PI / 2, 0, 0], size: [9, 3.0] },
      { color: '#38BDF8', intensity: 2.5, pos: [0, 2.0, 8.0], rot: [0, Math.PI, 0], size: [10, 2.5] },
      { color: '#1E1B4B', intensity: 0.6, pos: [0, -5.0, 0], rot: [-Math.PI / 2, 0, 0], size: [16, 16] }
    ]
  }
});

export function createProceduralEnvironment(renderer, presetId = 'studio_softbox') {
  const key = ENVIRONMENT_PRESETS[presetId] ? presetId : 'studio_softbox';
  const cfg = ENVIRONMENT_PRESETS[key];

  const pmrem = new THREE.PMREMGenerator(renderer);
  pmrem.compileEquirectangularShader();

  const envScene = new THREE.Scene();
  envScene.background = new THREE.Color(cfg.backgroundColor);

  const hemi = new THREE.HemisphereLight(cfg.hemiSky, cfg.hemiGround, cfg.hemiIntensity);
  envScene.add(hemi);

  const disposables = [];
  for (const p of cfg.panels) {
    const geom = new THREE.PlaneGeometry(p.size[0], p.size[1]);
    const color = new THREE.Color(p.color).multiplyScalar(p.intensity);
    const mat = new THREE.MeshBasicMaterial({ color, side: THREE.DoubleSide });
    const mesh = new THREE.Mesh(geom, mat);
    mesh.position.set(p.pos[0], p.pos[1], p.pos[2]);
    mesh.rotation.set(p.rot[0], p.rot[1], p.rot[2]);
    envScene.add(mesh);
    disposables.push(geom, mat);
  }

  const renderTarget = pmrem.fromScene(envScene, 0.035);
  renderTarget.texture.userData = { ...(renderTarget.texture.userData || {}), __sharedEnv: true };

  for (const d of disposables) {
    if (d && typeof d.dispose === 'function') d.dispose();
  }
  pmrem.dispose();

  return {
    presetId: key,
    renderTarget,
    texture: renderTarget.texture
  };
}

// ==================== 34 BUILT-IN MATERIAL PRESETS ====================

export const MATERIAL_PRESETS = Object.freeze([
  // A. Glass, Ice & Transparent (6)
  {
    id: 'clear_glass',
    name: 'Clear Glass',
    category: 'glass',
    type: 'physical',
    description: 'Optically clear refractive glass (IOR 1.5) for windows, goblets, and lenses',
    previewHex: '#DDF4FF',
    defaults: {
      baseColor: '#FFFFFF', roughness: 0.02, metalness: 0.0,
      transmission: 1.0, ior: 1.5, thickness: 0.55,
      attenuationColor: '#E4F8EE', attenuationDistance: 4.5,
      clearcoat: 0.25, clearcoatRoughness: 0.02, envMapIntensity: 1.65, doubleSided: false
    }
  },
  {
    id: 'frosted_glass',
    name: 'Frosted Glass',
    category: 'glass',
    type: 'procedural_pbr',
    description: 'Sandblasted translucent privacy glass with fine micro-grain diffusion',
    previewHex: '#D8E3EC',
    textureGen: 'frosted_noise',
    defaults: {
      baseColor: '#F3F7FB', roughness: 0.36, metalness: 0.0,
      transmission: 0.88, ior: 1.48, thickness: 0.65,
      attenuationColor: '#E2EBF2', attenuationDistance: 2.5,
      bumpScale: 0.015, envMapIntensity: 1.35, uvRepeat: [2, 2]
    }
  },
  {
    id: 'tinted_bottle_glass',
    name: 'Tinted Bottle Glass',
    category: 'glass',
    type: 'physical',
    description: 'Emerald green volumetric glass with deep color attenuation',
    previewHex: '#22A861',
    defaults: {
      baseColor: '#D4FCE3', roughness: 0.05, metalness: 0.0,
      transmission: 0.94, ior: 1.52, thickness: 0.95,
      attenuationColor: '#16804A', attenuationDistance: 1.05,
      clearcoat: 0.3, clearcoatRoughness: 0.05, envMapIntensity: 1.55
    }
  },
  {
    id: 'crystal_diamond',
    name: 'Crystal Diamond',
    category: 'glass',
    type: 'physical',
    description: 'High-IOR faceted crystal (IOR 2.42) with subtle prismatic iridescence',
    previewHex: '#E0F7FF',
    defaults: {
      baseColor: '#FFFFFF', roughness: 0.01, metalness: 0.0,
      transmission: 1.0, ior: 2.42, thickness: 1.4,
      attenuationColor: '#F0FAFF', attenuationDistance: 3.5,
      iridescence: 0.65, iridescenceIOR: 1.85, clearcoat: 1.0, clearcoatRoughness: 0.02, envMapIntensity: 2.2
    }
  },
  {
    id: 'ice_block',
    name: 'Ice Block',
    category: 'glass',
    type: 'procedural_pbr',
    description: 'Refractive frozen ice (IOR 1.31) with procedural frost veins and cracks',
    previewHex: '#93D8FA',
    textureGen: 'ice_cracks',
    defaults: {
      baseColor: '#E3F6FF', roughness: 0.14, metalness: 0.0,
      transmission: 0.82, ior: 1.31, thickness: 1.2,
      attenuationColor: '#7CCDF5', attenuationDistance: 1.4,
      bumpScale: 0.038, clearcoat: 0.5, clearcoatRoughness: 0.12, envMapIntensity: 1.5
    }
  },
  {
    id: 'soap_bubble',
    name: 'Soap Bubble',
    category: 'glass',
    type: 'physical',
    description: 'Ultra-thin double-sided rainbow iridescent film',
    previewHex: '#F0ABFC',
    defaults: {
      baseColor: '#FFFFFF', roughness: 0.02, metalness: 0.0,
      transmission: 0.96, ior: 1.33, thickness: 0.04,
      iridescence: 1.0, iridescenceIOR: 1.36, clearcoat: 1.0, clearcoatRoughness: 0.02,
      envMapIntensity: 2.0, doubleSided: true
    }
  },

  // B. Metals & Automotive (6)
  {
    id: 'chrome_mirror',
    name: 'Chrome Mirror',
    category: 'metal',
    type: 'physical',
    description: 'Flawless mirror-finish plated chrome',
    previewHex: '#E2E8F0',
    defaults: {
      baseColor: '#F6F8FB', roughness: 0.03, metalness: 1.0,
      clearcoat: 0.6, clearcoatRoughness: 0.03, envMapIntensity: 1.85
    }
  },
  {
    id: 'brushed_steel',
    name: 'Brushed Steel',
    category: 'metal',
    type: 'procedural_pbr',
    description: 'Directional brushed stainless steel with micro-grooves',
    previewHex: '#9AA5B4',
    textureGen: 'brushed_metal',
    defaults: {
      baseColor: '#CFD7E2', roughness: 0.34, metalness: 0.96,
      bumpScale: 0.022, envMapIntensity: 1.4, uvRepeat: [2, 2]
    }
  },
  {
    id: 'polished_gold',
    name: 'Polished Gold',
    category: 'metal',
    type: 'physical',
    description: '24K warm reflective gold bullion finish',
    previewHex: '#F5C445',
    defaults: {
      baseColor: '#F5C445', roughness: 0.12, metalness: 1.0,
      clearcoat: 0.35, clearcoatRoughness: 0.08, envMapIntensity: 1.65
    }
  },
  {
    id: 'copper_bronze',
    name: 'Copper Bronze',
    category: 'metal',
    type: 'procedural_pbr',
    description: 'Warm brushed architectural copper & bronze with subtle patina',
    previewHex: '#D0794B',
    textureGen: 'copper_patina',
    defaults: {
      baseColor: '#DE8556', roughness: 0.28, metalness: 0.94,
      bumpScale: 0.02, envMapIntensity: 1.45, uvRepeat: [2, 2]
    }
  },
  {
    id: 'rusted_iron',
    name: 'Rusted Iron',
    category: 'metal',
    type: 'procedural_pbr',
    description: 'Weathered oxidized iron with rough orange-brown corrosion patches',
    previewHex: '#9C4D2D',
    textureGen: 'rust_iron',
    defaults: {
      baseColor: '#B86A4A', roughness: 0.82, metalness: 0.42,
      bumpScale: 0.06, envMapIntensity: 1.0, uvRepeat: [2, 2]
    }
  },
  {
    id: 'car_paint_metallic',
    name: 'Car Paint Metallic',
    category: 'metal',
    type: 'physical',
    description: 'Deep metallic automotive lacquer with glossy clearcoat',
    previewHex: '#C81E32',
    defaults: {
      baseColor: '#C81E32', roughness: 0.22, metalness: 0.64,
      clearcoat: 1.0, clearcoatRoughness: 0.04, envMapIntensity: 1.7
    }
  },

  // C. Wood & Organic (5)
  {
    id: 'oak_wood',
    name: 'Oak Wood',
    category: 'wood',
    type: 'procedural_pbr',
    description: 'Natural warm oak timber with organic growth rings',
    previewHex: '#C99762',
    textureGen: 'oak_wood',
    defaults: {
      baseColor: '#E2BA8B', roughness: 0.62, metalness: 0.0,
      bumpScale: 0.032, envMapIntensity: 0.9, uvRepeat: [2, 2]
    }
  },
  {
    id: 'dark_walnut',
    name: 'Dark Walnut',
    category: 'wood',
    type: 'procedural_pbr',
    description: 'Rich espresso walnut wood with subtle satin varnish',
    previewHex: '#5C3A24',
    textureGen: 'dark_walnut',
    defaults: {
      baseColor: '#7A5138', roughness: 0.48, metalness: 0.0,
      clearcoat: 0.25, clearcoatRoughness: 0.35, bumpScale: 0.028, envMapIntensity: 1.0, uvRepeat: [2, 2]
    }
  },
  {
    id: 'wood_planks',
    name: 'Wood Planks',
    category: 'wood',
    type: 'procedural_pbr',
    description: 'Tiled hardwood flooring planks with seams and alternating grain',
    previewHex: '#A87548',
    textureGen: 'wood_planks',
    defaults: {
      baseColor: '#C9996B', roughness: 0.64, metalness: 0.0,
      bumpScale: 0.055, envMapIntensity: 0.9, uvRepeat: [2, 2]
    }
  },
  {
    id: 'tree_bark',
    name: 'Tree Bark',
    category: 'wood',
    type: 'procedural_pbr',
    description: 'Deeply furrowed organic bark for trunks and nature props',
    previewHex: '#5C4433',
    textureGen: 'tree_bark',
    defaults: {
      baseColor: '#735742', roughness: 0.92, metalness: 0.0,
      bumpScale: 0.085, envMapIntensity: 0.7, uvRepeat: [2, 2]
    }
  },
  {
    id: 'matte_foliage',
    name: 'Matte Foliage',
    category: 'wood',
    type: 'procedural_pbr',
    description: 'Botanical leaf texture with soft translucent-feel velvet sheen',
    previewHex: '#4A8F44',
    textureGen: 'foliage',
    defaults: {
      baseColor: '#569E4E', roughness: 0.76, metalness: 0.0,
      sheen: 0.35, sheenRoughness: 0.65, sheenColor: '#A7E88B',
      bumpScale: 0.03, envMapIntensity: 0.85, uvRepeat: [2, 2]
    }
  },

  // D. Stone, Concrete & Architecture (6)
  {
    id: 'smooth_concrete',
    name: 'Smooth Concrete',
    category: 'stone',
    type: 'procedural_pbr',
    description: 'Architectural poured concrete with mottled mineral grain',
    previewHex: '#9CA3AF',
    textureGen: 'concrete',
    defaults: {
      baseColor: '#B4BBC4', roughness: 0.84, metalness: 0.0,
      bumpScale: 0.036, envMapIntensity: 0.8, uvRepeat: [2, 2]
    }
  },
  {
    id: 'red_brick',
    name: 'Red Brick',
    category: 'stone',
    type: 'procedural_pbr',
    description: 'Staggered clay masonry brick with recessed mortar joints',
    previewHex: '#B64937',
    textureGen: 'red_brick',
    defaults: {
      baseColor: '#CE624E', roughness: 0.86, metalness: 0.0,
      bumpScale: 0.072, envMapIntensity: 0.75, uvRepeat: [2, 2]
    }
  },
  {
    id: 'polished_marble',
    name: 'Polished Marble',
    category: 'stone',
    type: 'procedural_pbr',
    description: 'Carrara white marble with organic gray mineral veins and gloss polish',
    previewHex: '#EEF0F3',
    textureGen: 'marble',
    defaults: {
      baseColor: '#F5F6F8', roughness: 0.14, metalness: 0.0,
      clearcoat: 0.72, clearcoatRoughness: 0.08, bumpScale: 0.014, envMapIntensity: 1.35, uvRepeat: [2, 2]
    }
  },
  {
    id: 'rough_rock',
    name: 'Rough Rock',
    category: 'stone',
    type: 'procedural_pbr',
    description: 'Craggy fractured cliff stone with heavy relief bump',
    previewHex: '#78716C',
    textureGen: 'rough_rock',
    defaults: {
      baseColor: '#8B837C', roughness: 0.93, metalness: 0.0,
      bumpScale: 0.088, envMapIntensity: 0.7, uvRepeat: [2, 2]
    }
  },
  {
    id: 'ceramic_tiles',
    name: 'Ceramic Tiles',
    category: 'stone',
    type: 'procedural_pbr',
    description: 'Glazed architectural grid tiles with crisp recessed grout lines',
    previewHex: '#E5E9F0',
    textureGen: 'ceramic_tiles',
    defaults: {
      baseColor: '#F1F5F9', roughness: 0.18, metalness: 0.0,
      clearcoat: 0.88, clearcoatRoughness: 0.06, bumpScale: 0.048, envMapIntensity: 1.3, uvRepeat: [2, 2]
    }
  },
  {
    id: 'asphalt_road',
    name: 'Asphalt Road',
    category: 'stone',
    type: 'procedural_pbr',
    description: 'Coarse dark tarmac pavement with aggregate stone speckles',
    previewHex: '#374151',
    textureGen: 'asphalt',
    defaults: {
      baseColor: '#4B5563', roughness: 0.91, metalness: 0.0,
      bumpScale: 0.068, envMapIntensity: 0.75, uvRepeat: [3, 3]
    }
  },

  // E. Fabrics, Plastic & Everyday (5)
  {
    id: 'woven_fabric',
    name: 'Woven Fabric',
    category: 'fabric',
    type: 'procedural_pbr',
    description: 'Crisscross woven linen textile with soft grazing sheen',
    previewHex: '#5B7BA6',
    textureGen: 'woven_fabric',
    defaults: {
      baseColor: '#7698C4', roughness: 0.86, metalness: 0.0,
      sheen: 0.65, sheenRoughness: 0.7, sheenColor: '#D6E6FA',
      bumpScale: 0.046, envMapIntensity: 0.8, uvRepeat: [4, 4]
    }
  },
  {
    id: 'velvet_cloth',
    name: 'Velvet Cloth',
    category: 'fabric',
    type: 'procedural_pbr',
    description: 'Plush luxury velvet with strong grazing edge sheen',
    previewHex: '#831843',
    textureGen: 'velvet_micro',
    defaults: {
      baseColor: '#8B1E49', roughness: 0.94, metalness: 0.0,
      sheen: 1.0, sheenRoughness: 0.34, sheenColor: '#F9A8D4',
      bumpScale: 0.018, envMapIntensity: 0.85, uvRepeat: [3, 3]
    }
  },
  {
    id: 'leather',
    name: 'Leather',
    category: 'fabric',
    type: 'procedural_pbr',
    description: 'Pebbled saddle leather with soft semi-gloss pore grain',
    previewHex: '#6E3E24',
    textureGen: 'leather_grain',
    defaults: {
      baseColor: '#824D30', roughness: 0.56, metalness: 0.0,
      clearcoat: 0.2, clearcoatRoughness: 0.42, bumpScale: 0.045, envMapIntensity: 1.0, uvRepeat: [3, 3]
    }
  },
  {
    id: 'matte_rubber',
    name: 'Matte Rubber',
    category: 'fabric',
    type: 'procedural_pbr',
    description: 'Soft-touch vulcanized matte elastomer for tires and grips',
    previewHex: '#27292E',
    textureGen: 'rubber_grain',
    defaults: {
      baseColor: '#32363E', roughness: 0.86, metalness: 0.0,
      bumpScale: 0.022, envMapIntensity: 0.85, uvRepeat: [3, 3]
    }
  },
  {
    id: 'glossy_plastic',
    name: 'Glossy Plastic',
    category: 'fabric',
    type: 'physical',
    description: 'Injection-molded high-gloss ABS polymer with clean specular coat',
    previewHex: '#3B82F6',
    defaults: {
      baseColor: '#3B82F6', roughness: 0.16, metalness: 0.0,
      clearcoat: 0.92, clearcoatRoughness: 0.05, envMapIntensity: 1.35
    }
  },

  // F. Stylized, Sci-Fi & Animated Shaders (6)
  {
    id: 'carbon_fiber',
    name: 'Carbon Fiber',
    category: 'scifi',
    type: 'procedural_pbr',
    description: 'Diagonal 2x2 twill carbon weave sealed under automotive clearcoat',
    previewHex: '#2A3038',
    textureGen: 'carbon_fiber',
    defaults: {
      baseColor: '#434A54', roughness: 0.24, metalness: 0.34,
      clearcoat: 0.95, clearcoatRoughness: 0.07, bumpScale: 0.036, envMapIntensity: 1.5, uvRepeat: [4, 4]
    }
  },
  {
    id: 'anime_toon',
    name: 'Anime Toon',
    category: 'scifi',
    type: 'shader',
    description: 'Quantized 3-step cel shading with crisp stylized rim highlight',
    previewHex: '#60A5FA',
    shaderId: 'anime_toon',
    animated: false,
    defaults: {
      baseColor: '#60A5FA', roughness: 0.85, metalness: 0.0, emissiveColor: '#BAE6FD', emissiveIntensity: 0.35
    }
  },
  {
    id: 'scifi_hologram',
    name: 'Sci-Fi Hologram',
    category: 'scifi',
    type: 'shader',
    description: 'Animated translucent cyan hologram with Fresnel glow and moving scanlines',
    previewHex: '#22D3EE',
    shaderId: 'scifi_hologram',
    animated: true,
    defaults: {
      baseColor: '#22D3EE', emissiveColor: '#38BDF8', emissiveIntensity: 1.6,
      opacity: 0.72, doubleSided: true
    }
  },
  {
    id: 'animated_lava',
    name: 'Animated Lava',
    category: 'scifi',
    type: 'shader',
    description: 'Flowing incandescent volcanic magma fissures beneath cooled basalt crust',
    previewHex: '#F97316',
    shaderId: 'animated_lava',
    animated: true,
    defaults: {
      baseColor: '#FF5500', emissiveColor: '#FFAA00', emissiveIntensity: 1.8, roughness: 0.75
    }
  },
  {
    id: 'neon_emissive',
    name: 'Neon Emissive',
    category: 'scifi',
    type: 'physical',
    description: 'Self-luminous glowing neon tube material for cyberpunk accents',
    previewHex: '#38BDF8',
    defaults: {
      baseColor: '#0EA5E9', emissiveColor: '#38BDF8', emissiveIntensity: 2.2,
      roughness: 0.18, metalness: 0.1, envMapIntensity: 1.2
    }
  },
  {
    id: 'cyber_grid',
    name: 'Cyber Grid',
    category: 'scifi',
    type: 'shader',
    description: 'Animated glowing synthwave pulse grid over dark obsidian alloy',
    previewHex: '#8B5CF6',
    shaderId: 'cyber_grid',
    animated: true,
    defaults: {
      baseColor: '#0F172A', emissiveColor: '#38BDF8', emissiveIntensity: 1.5, uvRepeat: [4, 4]
    }
  }
]);

const PRESET_BY_ID = new Map(MATERIAL_PRESETS.map((p) => [p.id, p]));

const LEGACY_ALIASES = Object.freeze({
  toon_cel: 'anime_toon',
  toon: 'anime_toon',
  cel: 'anime_toon',
  brushed_metal: 'brushed_steel',
  procedural_wood: 'oak_wood',
  wood: 'oak_wood',
  procedural_marble: 'polished_marble',
  marble: 'polished_marble',
  glass: 'clear_glass',
  gold: 'polished_gold',
  chrome: 'chrome_mirror',
  brick: 'red_brick',
  concrete: 'smooth_concrete',
  hologram: 'scifi_hologram',
  lava: 'animated_lava',
  neon: 'neon_emissive',
  ice: 'ice_block',
  diamond: 'crystal_diamond',
  bubble: 'soap_bubble',
  velvet: 'velvet_cloth',
  fabric: 'woven_fabric',
  carbon: 'carbon_fiber'
});

export function resolveMaterialPreset(idOrAlias) {
  if (!idOrAlias || typeof idOrAlias !== 'string') return null;
  const clean = idOrAlias.trim().toLowerCase();
  if (!clean) return null;
  if (PRESET_BY_ID.has(clean)) return PRESET_BY_ID.get(clean);
  const mapped = LEGACY_ALIASES[clean];
  if (mapped && PRESET_BY_ID.has(mapped)) return PRESET_BY_ID.get(mapped);
  return null;
}

export function listMaterialPresets(category = 'all') {
  const cat = String(category || 'all').trim().toLowerCase();
  const list = cat === 'all' || cat === ''
    ? MATERIAL_PRESETS
    : MATERIAL_PRESETS.filter((p) => p.category === cat);
  return list.map((p) => ({
    id: p.id,
    name: p.name,
    category: p.category,
    type: p.type,
    description: p.description,
    preview_hex: p.previewHex,
    previewHex: p.previewHex,
    animated: Boolean(p.animated)
  }));
}

// ==================== DETERMINISTIC PROCEDURAL NOISE & SHARED TEXTURE CACHE ====================

function hash2(x, y, seed = 1337) {
  let n = Math.imul(x, 374761393) + Math.imul(y, 668265263) + Math.imul(seed, 1442695041);
  n = (n ^ (n >>> 13)) >>> 0;
  n = Math.imul(n, 1274126177) >>> 0;
  return ((n ^ (n >>> 16)) >>> 0) / 4294967295;
}

function tileNoise2D(u, v, period, seed = 1337) {
  const x = u * period;
  const y = v * period;
  const x0 = Math.floor(x);
  const y0 = Math.floor(y);
  const fx = x - x0;
  const fy = y - y0;
  const sx = fx * fx * (3 - 2 * fx);
  const sy = fy * fy * (3 - 2 * fy);

  const ix0 = ((x0 % period) + period) % period;
  const iy0 = ((y0 % period) + period) % period;
  const ix1 = (ix0 + 1) % period;
  const iy1 = (iy0 + 1) % period;

  const n00 = hash2(ix0, iy0, seed);
  const n10 = hash2(ix1, iy0, seed);
  const n01 = hash2(ix0, iy1, seed);
  const n11 = hash2(ix1, iy1, seed);

  const nx0 = n00 + (n10 - n00) * sx;
  const nx1 = n01 + (n11 - n01) * sx;
  return nx0 + (nx1 - nx0) * sy;
}

function tileFbm(u, v, basePeriod = 4, octaves = 4, seed = 1337) {
  let val = 0;
  let amp = 0.5;
  let total = 0;
  let p = basePeriod;
  for (let i = 0; i < octaves; i++) {
    val += tileNoise2D(u, v, p, seed + i * 71) * amp;
    total += amp;
    amp *= 0.5;
    p *= 2;
  }
  return val / total;
}

function clampByte(v) {
  return v < 0 ? 0 : (v > 255 ? 255 : (v | 0));
}

function lerp(a, b, t) {
  return a + (b - a) * t;
}

function createCanvas(size) {
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  return c;
}

// Cache generated HTMLCanvasElement triplets per generator ID (pixel math runs ONCE)
const CANVAS_CACHE = new Map();
// Cache GPU CanvasTextures keyed by `${genId}|${u}|${v}` so each repeat variant shares GPU memory
const TEXTURE_SET_CACHE = new Map();

const MAX_TEXTURE_CACHE_ENTRIES = 48;

export function disposeMaterialTextureCache() {
  for (const set of TEXTURE_SET_CACHE.values()) {
    if (set.map) set.map.dispose();
    if (set.bumpMap) set.bumpMap.dispose();
    if (set.roughnessMap) set.roughnessMap.dispose();
  }
  TEXTURE_SET_CACHE.clear();
  CANVAS_CACHE.clear();
}

export function pruneUnusedMaterialTextures(sceneManager = null) {
  if (TEXTURE_SET_CACHE.size <= 16) return 0;
  const inUse = new Set();
  if (sceneManager && sceneManager.records) {
    for (const rec of sceneManager.records.values()) {
      const mat = rec?.object3d?.material;
      if (!mat) continue;
      const mats = Array.isArray(mat) ? mat : [mat];
      for (const m of mats) {
        if (m.map) inUse.add(m.map);
        if (m.bumpMap) inUse.add(m.bumpMap);
        if (m.roughnessMap) inUse.add(m.roughnessMap);
      }
    }
  }
  let evicted = 0;
  for (const [key, set] of TEXTURE_SET_CACHE.entries()) {
    const referenced = inUse.has(set.map) || inUse.has(set.bumpMap) || inUse.has(set.roughnessMap);
    if (!referenced) {
      if (set.map) set.map.dispose();
      if (set.bumpMap) set.bumpMap.dispose();
      if (set.roughnessMap) set.roughnessMap.dispose();
      TEXTURE_SET_CACHE.delete(key);
      evicted++;
      if (TEXTURE_SET_CACHE.size <= 24) break;
    }
  }
  return evicted;
}

function generateProceduralCanvases(genId) {
  if (CANVAS_CACHE.has(genId)) return CANVAS_CACHE.get(genId);

  const hiResSet = new Set(['red_brick', 'wood_planks', 'marble', 'ceramic_tiles']);
  const size = hiResSet.has(genId) ? 512 : 256;

  const albedoCanvas = createCanvas(size);
  const bumpCanvas = createCanvas(size);
  const roughCanvas = createCanvas(size);

  const aCtx = albedoCanvas.getContext('2d');
  const bCtx = bumpCanvas.getContext('2d');
  const rCtx = roughCanvas.getContext('2d');

  const aImg = aCtx.createImageData(size, size);
  const bImg = bCtx.createImageData(size, size);
  const rImg = rCtx.createImageData(size, size);
  const aData = aImg.data;
  const bData = bImg.data;
  const rData = rImg.data;

  for (let y = 0; y < size; y++) {
    const v = y / size;
    for (let x = 0; x < size; x++) {
      const u = x / size;
      const idx = (y * size + x) * 4;

      let r = 210, g = 210, b = 210;
      let h = 0.5;
      let rough = 0.5;

      switch (genId) {
        case 'frosted_noise': {
          const n = tileFbm(u, v, 24, 3, 101);
          const lum = 235 + (n - 0.5) * 28;
          r = lum; g = lum + 3; b = lum + 6;
          h = n;
          rough = 0.25 + n * 0.3;
          break;
        }
        case 'ice_cracks': {
          const base = tileFbm(u, v, 6, 4, 211);
          const ridge = Math.abs(tileFbm(u + base * 0.12, v - base * 0.08, 8, 3, 229) - 0.5) * 2;
          const crack = Math.pow(Math.max(0, 1 - ridge * 4.5), 2.5);
          r = lerp(210, 255, crack * 0.8 + base * 0.2);
          g = lerp(236, 255, crack * 0.85 + base * 0.15);
          b = 255;
          h = 0.5 + base * 0.3 - crack * 0.45;
          rough = lerp(0.12, 0.65, crack);
          break;
        }
        case 'brushed_metal': {
          const streak = tileNoise2D(u * 0.25, v, 64, 307) * 0.7 + tileNoise2D(u * 0.1, v, 128, 311) * 0.3;
          const sheenVar = tileFbm(u, v, 4, 2, 313);
          const lum = 195 + (streak - 0.5) * 48 + (sheenVar - 0.5) * 18;
          r = lum; g = lum + 2; b = lum + 6;
          h = streak;
          rough = 0.24 + streak * 0.22;
          break;
        }
        case 'copper_patina': {
          const streak = tileNoise2D(u * 0.3, v, 48, 401);
          const ox = tileFbm(u, v, 6, 4, 409);
          const patina = Math.max(0, (ox - 0.64) * 2.8);
          r = lerp(218 + (streak - 0.5) * 30, 88, patina);
          g = lerp(136 + (streak - 0.5) * 22, 165, patina);
          b = lerp(94 + (streak - 0.5) * 16, 142, patina);
          h = streak * 0.6 + ox * 0.4;
          rough = lerp(0.24, 0.78, patina);
          break;
        }
        case 'rust_iron': {
          const n1 = tileFbm(u, v, 6, 4, 503);
          const n2 = tileFbm(u + 0.3, v + 0.2, 16, 3, 509);
          const rust = Math.max(0, Math.min(1, (n1 - 0.32) * 2.2));
          r = lerp(108, 178 + (n2 - 0.5) * 50, rust);
          g = lerp(112, 82 + (n2 - 0.5) * 35, rust);
          b = lerp(118, 44 + (n2 - 0.5) * 20, rust);
          h = n1 * 0.6 + n2 * 0.4;
          rough = lerp(0.42, 0.95, rust);
          break;
        }
        case 'oak_wood':
        case 'dark_walnut': {
          const isDark = genId === 'dark_walnut';
          const warp = tileFbm(u, v, 4, 3, isDark ? 613 : 601) * 0.35;
          const rings = Math.sin((u * 14 + warp * 8) * Math.PI * 2) * 0.5 + 0.5;
          const fine = tileNoise2D(u, v * 0.15, 64, isDark ? 617 : 607);
          const grain = rings * 0.7 + fine * 0.3;
          if (isDark) {
            r = lerp(64, 128, grain);
            g = lerp(40, 86, grain);
            b = lerp(26, 58, grain);
            rough = lerp(0.38, 0.62, 1 - grain);
          } else {
            r = lerp(164, 224, grain);
            g = lerp(120, 178, grain);
            b = lerp(74, 124, grain);
            rough = lerp(0.52, 0.76, 1 - grain);
          }
          h = grain;
          break;
        }
        case 'wood_planks': {
          const rows = 6;
          const row = Math.floor(v * rows);
          const rowV = (v * rows) - row;
          const offsetU = (u + (row % 2) * 0.5 + hash2(row, 3, 701) * 0.25) % 1;
          const cols = 2;
          const col = Math.floor(offsetU * cols);
          const colU = (offsetU * cols) - col;

          const seam = rowV < 0.045 || rowV > 0.955 || colU < 0.02 || colU > 0.98;
          const plankTint = 0.86 + hash2(col, row, 709) * 0.28;
          const warp = tileFbm(offsetU, v, 6, 3, 719) * 0.28;
          const grain = (Math.sin((rowV * 7 + warp * 5) * Math.PI * 2) * 0.5 + 0.5) * 0.65 +
                        tileNoise2D(offsetU * 0.25, v, 64, 727) * 0.35;

          if (seam) {
            r = 52; g = 36; b = 24;
            h = 0.08;
            rough = 0.95;
          } else {
            r = lerp(155, 212, grain) * plankTint;
            g = lerp(108, 158, grain) * plankTint;
            b = lerp(68, 108, grain) * plankTint;
            h = 0.55 + grain * 0.35;
            rough = lerp(0.52, 0.78, 1 - grain);
          }
          break;
        }
        case 'tree_bark': {
          const ridge = tileFbm(u * 2.5, v * 0.5, 8, 4, 809);
          const cracks = Math.pow(Math.abs(Math.sin((u * 12 + ridge * 3.5) * Math.PI)), 0.65);
          const micro = tileFbm(u, v, 24, 2, 811);
          const tone = cracks * 0.72 + micro * 0.28;
          r = lerp(52, 126, tone);
          g = lerp(40, 96, tone);
          b = lerp(30, 72, tone);
          h = tone;
          rough = lerp(0.84, 0.98, 1 - tone);
          break;
        }
        case 'foliage': {
          const leaf = tileFbm(u, v, 10, 4, 907);
          const vein = Math.abs(Math.sin((u * 8 + v * 8 + leaf * 2) * Math.PI));
          r = lerp(58, 118, leaf * 0.75 + vein * 0.25);
          g = lerp(124, 198, leaf * 0.8 + vein * 0.2);
          b = lerp(48, 92, leaf);
          h = leaf * 0.7 + vein * 0.3;
          rough = lerp(0.65, 0.86, 1 - vein);
          break;
        }
        case 'concrete': {
          const base = tileFbm(u, v, 6, 4, 1009);
          const grit = tileFbm(u, v, 24, 2, 1013);
          const pits = grit < 0.28 ? -24 : 0;
          const lum = 166 + (base - 0.5) * 44 + (grit - 0.5) * 26 + pits;
          r = lum; g = lum + 1; b = lum + 3;
          h = base * 0.55 + grit * 0.45;
          rough = 0.76 + (1 - grit) * 0.2;
          break;
        }
        case 'red_brick': {
          const rows = 8;
          const cols = 4;
          const row = Math.floor(v * rows);
          const rowV = (v * rows) - row;
          const shiftU = (u + (row % 2) * (0.5 / cols)) % 1;
          const col = Math.floor(shiftU * cols);
          const colU = (shiftU * cols) - col;

          const mortarH = rowV < 0.11 || rowV > 0.94;
          const mortarV = colU < 0.055 || colU > 0.965;
          const grit = tileFbm(u, v, 16, 3, 1103);

          if (mortarH || mortarV) {
            const m = 188 + (grit - 0.5) * 32;
            r = m; g = m - 4; b = m - 10;
            h = 0.15 + grit * 0.12;
            rough = 0.95;
          } else {
            const varBrick = hash2(col, row, 1109);
            const shade = 0.82 + varBrick * 0.34;
            r = (182 + (grit - 0.5) * 40) * shade;
            g = (78 + (grit - 0.5) * 24) * shade;
            b = (58 + (grit - 0.5) * 18) * shade;
            h = 0.65 + grit * 0.32;
            rough = 0.78 + grit * 0.16;
          }
          break;
        }
        case 'marble': {
          const warp = tileFbm(u, v, 4, 4, 1201);
          const veinRaw = Math.abs(Math.sin((u * 3.5 + v * 2.5 + warp * 2.8) * Math.PI));
          const vein = Math.pow(1 - veinRaw, 4.5);
          const subVein = Math.pow(1 - Math.abs(Math.sin((u * 7 - v * 4 + warp * 3.6) * Math.PI)), 6.0) * 0.45;
          const vAmt = Math.min(1, vein + subVein);
          r = lerp(244, 118, vAmt);
          g = lerp(245, 124, vAmt);
          b = lerp(248, 134, vAmt);
          h = 0.8 - vAmt * 0.35;
          rough = lerp(0.1, 0.36, vAmt);
          break;
        }
        case 'rough_rock': {
          const n1 = tileFbm(u, v, 6, 4, 1301);
          const n2 = tileFbm(u, v, 20, 3, 1307);
          const ridge = Math.abs(n1 - 0.5) * 2;
          const tone = 94 + ridge * 68 + (n2 - 0.5) * 44;
          r = tone + 6; g = tone + 2; b = tone - 4;
          h = ridge * 0.65 + n2 * 0.35;
          rough = 0.85 + (1 - ridge) * 0.14;
          break;
        }
        case 'ceramic_tiles': {
          const grid = 4;
          const gu = (u * grid) % 1;
          const gv = (v * grid) % 1;
          const grout = gu < 0.045 || gu > 0.955 || gv < 0.045 || gv > 0.955;
          const bevel = !grout && (gu < 0.09 || gu > 0.91 || gv < 0.09 || gv > 0.91);
          const subtle = tileFbm(u, v, 8, 2, 1409);

          if (grout) {
            r = 165; g = 172; b = 180;
            h = 0.12;
            rough = 0.92;
          } else {
            const lum = 236 + (subtle - 0.5) * 14 - (bevel ? 10 : 0);
            r = lum; g = lum + 2; b = lum + 4;
            h = bevel ? 0.68 : 0.92;
            rough = bevel ? 0.25 : 0.14;
          }
          break;
        }
        case 'asphalt': {
          const agg = hash2(x, y, 1511);
          const patch = tileFbm(u, v, 8, 4, 1523);
          const speckle = agg > 0.82 ? 38 : (agg < 0.18 ? -16 : 0);
          const lum = 58 + (patch - 0.5) * 28 + speckle;
          r = lum; g = lum + 1; b = lum + 3;
          h = patch * 0.45 + agg * 0.55;
          rough = 0.84 + agg * 0.14;
          break;
        }
        case 'woven_fabric': {
          const freq = 24;
          const cx = Math.floor(u * freq);
          const cy = Math.floor(v * freq);
          const fu = (u * freq) - cx;
          const fv = (v * freq) - cy;
          const over = (cx + cy) % 2 === 0;
          const thread = over
            ? Math.sin(fv * Math.PI) * (0.7 + 0.3 * Math.sin(fu * Math.PI))
            : Math.sin(fu * Math.PI) * (0.7 + 0.3 * Math.sin(fv * Math.PI));
          const shade = 0.65 + thread * 0.42;
          r = 185 * shade; g = 198 * shade; b = 216 * shade;
          h = thread;
          rough = 0.8 + (1 - thread) * 0.18;
          break;
        }
        case 'velvet_micro': {
          const n = tileFbm(u, v, 16, 3, 1601);
          const lum = 215 + (n - 0.5) * 38;
          r = lum; g = lum; b = lum;
          h = n;
          rough = 0.88 + n * 0.1;
          break;
        }
        case 'leather_grain': {
          const cells = 18;
          const gx = u * cells;
          const gy = v * cells;
          const ix = Math.floor(gx);
          const iy = Math.floor(gy);
          let minD = 99;
          for (let dy = -1; dy <= 1; dy++) {
            for (let dx = -1; dx <= 1; dx++) {
              const nx = ((ix + dx) % cells + cells) % cells;
              const ny = ((iy + dy) % cells + cells) % cells;
              const px = ix + dx + 0.2 + hash2(nx, ny, 1709) * 0.6;
              const py = iy + dy + 0.2 + hash2(nx, ny, 1721) * 0.6;
              const d = Math.hypot(gx - px, gy - py);
              if (d < minD) minD = d;
            }
          }
          const pebble = Math.max(0, 1 - minD * 1.45);
          const macro = tileFbm(u, v, 6, 3, 1733);
          const shade = 0.72 + pebble * 0.32 + (macro - 0.5) * 0.18;
          r = 190 * shade; g = 148 * shade; b = 122 * shade;
          h = pebble * 0.75 + macro * 0.25;
          rough = lerp(0.45, 0.76, 1 - pebble);
          break;
        }
        case 'rubber_grain': {
          const micro = hash2(x, y, 1801) * 0.5 + tileFbm(u, v, 16, 2, 1811) * 0.5;
          const lum = 195 + (micro - 0.5) * 28;
          r = lum; g = lum; b = lum;
          h = micro;
          rough = 0.82 + micro * 0.14;
          break;
        }
        case 'carbon_fiber': {
          // 2x2 diagonal twill weave
          const cells = 16;
          const cx = Math.floor(u * cells);
          const cy = Math.floor(v * cells);
          const fu = (u * cells) - cx;
          const fv = (v * cells) - cy;
          const phase = ((cx + cy) % 4 + 4) % 4;
          const isWarp = phase < 2;
          const strand = isWarp
            ? Math.sin(fu * Math.PI) * (0.75 + 0.25 * Math.cos((fv - 0.5) * Math.PI))
            : Math.sin(fv * Math.PI) * (0.75 + 0.25 * Math.cos((fu - 0.5) * Math.PI));
          const baseLum = isWarp ? 82 : 126;
          const lum = baseLum + strand * 72;
          r = lum; g = lum + 3; b = lum + 7;
          h = strand;
          rough = isWarp ? 0.28 : 0.18;
          break;
        }
        default: {
          const n = tileFbm(u, v, 8, 3, 1901);
          const lum = 200 + (n - 0.5) * 40;
          r = lum; g = lum; b = lum;
          h = n;
          rough = 0.5;
          break;
        }
      }

      aData[idx] = clampByte(r);
      aData[idx + 1] = clampByte(g);
      aData[idx + 2] = clampByte(b);
      aData[idx + 3] = 255;

      const bh = clampByte(h * 255);
      bData[idx] = bh;
      bData[idx + 1] = bh;
      bData[idx + 2] = bh;
      bData[idx + 3] = 255;

      const rh = clampByte(rough * 255);
      rData[idx] = rh;
      rData[idx + 1] = rh;
      rData[idx + 2] = rh;
      rData[idx + 3] = 255;
    }
  }

  aCtx.putImageData(aImg, 0, 0);
  bCtx.putImageData(bImg, 0, 0);
  rCtx.putImageData(rImg, 0, 0);

  const entry = { albedoCanvas, bumpCanvas, roughnessCanvas };
  CANVAS_CACHE.set(genId, entry);
  return entry;
}

function getSharedTextureSet(genId, repeatU = 1, repeatV = 1) {
  const ru = Math.max(0.1, Math.min(32, Number(repeatU) || 1));
  const rv = Math.max(0.1, Math.min(32, Number(repeatV) || 1));
  const cacheKey = `${genId}|${ru.toFixed(2)}|${rv.toFixed(2)}`;
  if (TEXTURE_SET_CACHE.has(cacheKey)) {
    return TEXTURE_SET_CACHE.get(cacheKey);
  }

  const canvases = generateProceduralCanvases(genId);

  const configureTex = (canvas, isColor) => {
    const tex = new THREE.CanvasTexture(canvas);
    tex.wrapS = THREE.RepeatWrapping;
    tex.wrapT = THREE.RepeatWrapping;
    tex.repeat.set(ru, rv);
    tex.anisotropy = 4;
    if (isColor) tex.colorSpace = THREE.SRGBColorSpace;
    tex.userData = { ...(tex.userData || {}), __sharedCache: true };
    tex.needsUpdate = true;
    return tex;
  };

  const set = {
    map: configureTex(canvases.albedoCanvas, true),
    bumpMap: configureTex(canvases.bumpCanvas, false),
    roughnessMap: configureTex(canvases.roughnessCanvas, false)
  };
  TEXTURE_SET_CACHE.set(cacheKey, set);
  // Keep GPU cache bounded if many UV tiling variants were created
  if (TEXTURE_SET_CACHE.size > MAX_TEXTURE_CACHE_ENTRIES) {
    // Evict oldest unused entry beyond cap only on explicit prune; keep map order fresh on access
    const oldestKey = TEXTURE_SET_CACHE.keys().next().value;
    if (oldestKey && oldestKey !== cacheKey) {
      const oldest = TEXTURE_SET_CACHE.get(oldestKey);
      // Mark for safe lazy disposal if no material references it later
      if (oldest) {
        oldest.__evictCandidate = true;
      }
    }
  }
  return set;
}

// ==================== CUSTOM GLSL SHADER PRESETS ====================

function createCustomShaderPreset(shaderId, params) {
  const baseColor = new THREE.Color(params.baseColor || '#60A5FA');
  const emissiveColor = new THREE.Color(params.emissiveColor || '#38BDF8');
  const side = params.doubleSided ? THREE.DoubleSide : THREE.FrontSide;
  const repeat = Array.isArray(params.uvRepeat) ? params.uvRepeat : [2, 2];

  if (shaderId === 'anime_toon') {
    const mat = new THREE.ShaderMaterial({
      uniforms: {
        uBaseColor: { value: baseColor },
        uRimColor: { value: emissiveColor },
        uLightDir: { value: new THREE.Vector3(0.55, 0.85, 0.45).normalize() }
      },
      vertexShader: `
        varying vec3 vNormalW;
        varying vec3 vViewPos;
        void main() {
          vNormalW = normalize(mat3(modelMatrix) * normal);
          vec4 mvPos = modelViewMatrix * vec4(position, 1.0);
          vViewPos = -mvPos.xyz;
          gl_Position = projectionMatrix * mvPos;
        }
      `,
      fragmentShader: `
        uniform vec3 uBaseColor;
        uniform vec3 uRimColor;
        uniform vec3 uLightDir;
        varying vec3 vNormalW;
        varying vec3 vViewPos;
        void main() {
          vec3 N = normalize(vNormalW);
          vec3 V = normalize(vViewPos);
          float ndl = dot(N, normalize(uLightDir));
          float band = ndl > 0.48 ? 1.08 : (ndl > 0.06 ? 0.78 : (ndl > -0.25 ? 0.48 : 0.30));
          float rim = smoothstep(0.62, 0.92, 1.0 - max(dot(N, V), 0.0));
          vec3 col = uBaseColor * band + mix(uBaseColor, uRimColor, 0.65) * rim * 0.55;
          gl_FragColor = vec4(col, 1.0);
        }
      `,
      side
    });
    return { material: mat, animated: false, onUpdate: null };
  }

  if (shaderId === 'scifi_hologram') {
    const mat = new THREE.ShaderMaterial({
      uniforms: {
        uTime: { value: 0 },
        uColor: { value: baseColor },
        uGlowColor: { value: emissiveColor },
        uOpacity: { value: Math.max(0.2, Math.min(1.0, params.opacity ?? 0.75)) }
      },
      vertexShader: `
        varying vec3 vNormal;
        varying vec3 vViewDir;
        varying vec3 vWorldPos;
        void main() {
          vec4 wp = modelMatrix * vec4(position, 1.0);
          vWorldPos = wp.xyz;
          vNormal = normalize(mat3(modelMatrix) * normal);
          vViewDir = normalize(cameraPosition - wp.xyz);
          gl_Position = projectionMatrix * viewMatrix * wp;
        }
      `,
      fragmentShader: `
        uniform float uTime;
        uniform vec3 uColor;
        uniform vec3 uGlowColor;
        uniform float uOpacity;
        varying vec3 vNormal;
        varying vec3 vViewDir;
        varying vec3 vWorldPos;
        void main() {
          float fresnel = pow(1.0 - abs(dot(normalize(vNormal), normalize(vViewDir))), 2.2);
          float scan = 0.68 + 0.32 * sin(vWorldPos.y * 34.0 - uTime * 5.2);
          float pulse = 0.9 + 0.1 * sin(uTime * 11.0 + vWorldPos.y * 4.0);
          vec3 col = mix(uColor, uGlowColor, fresnel) * (0.55 + fresnel * 1.45) * scan * pulse;
          float alpha = clamp((0.22 + fresnel * 0.78) * scan * uOpacity, 0.12, 0.96);
          gl_FragColor = vec4(col, alpha);
        }
      `,
      transparent: true,
      depthWrite: false,
      blending: THREE.AdditiveBlending,
      side: THREE.DoubleSide
    });
    return {
      material: mat,
      animated: true,
      onUpdate: (_dt, elapsed) => {
        mat.uniforms.uTime.value = elapsed;
      }
    };
  }

  if (shaderId === 'animated_lava') {
    const mat = new THREE.ShaderMaterial({
      uniforms: {
        uTime: { value: 0 },
        uHotColor: { value: emissiveColor },
        uMidColor: { value: baseColor },
        uScale: { value: new THREE.Vector2(repeat[0] || 2, repeat[1] || 2) }
      },
      vertexShader: `
        varying vec2 vUv;
        varying vec3 vNormal;
        void main() {
          vUv = uv;
          vNormal = normalize(normalMatrix * normal);
          gl_Position = projectionMatrix * modelViewMatrix * vec4(position, 1.0);
        }
      `,
      fragmentShader: `
        uniform float uTime;
        uniform vec3 uHotColor;
        uniform vec3 uMidColor;
        uniform vec2 uScale;
        varying vec2 vUv;
        varying vec3 vNormal;

        float hash(vec2 p) {
          return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
        }
        float noise(vec2 p) {
          vec2 i = floor(p);
          vec2 f = fract(p);
          f = f * f * (3.0 - 2.0 * f);
          return mix(
            mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x),
            mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x),
            f.y
          );
        }
        float fbm(vec2 p) {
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
          vec2 uv = vUv * uScale * 2.5;
          float flow = fbm(uv + vec2(uTime * 0.14, -uTime * 0.18));
          float veins = fbm(uv * 1.8 + vec2(flow * 2.4, uTime * 0.1));
          float heat = smoothstep(0.36, 0.78, veins);
          vec3 crust = vec3(0.09, 0.07, 0.07) * (0.7 + 0.3 * max(vNormal.y, 0.0));
          vec3 magma = mix(uMidColor, uHotColor, smoothstep(0.55, 0.92, veins));
          vec3 col = mix(crust, magma * 1.55, heat);
          gl_FragColor = vec4(col, 1.0);
        }
      `,
      side
    });
    return {
      material: mat,
      animated: true,
      onUpdate: (_dt, elapsed) => {
        mat.uniforms.uTime.value = elapsed;
      }
    };
  }

  // cyber_grid
  const mat = new THREE.ShaderMaterial({
    uniforms: {
      uTime: { value: 0 },
      uBaseColor: { value: baseColor },
      uGridColor: { value: emissiveColor },
      uRepeat: { value: new THREE.Vector2(repeat[0] || 4, repeat[1] || 4) }
    },
    vertexShader: `
      varying vec2 vUv;
      varying vec3 vNormal;
      varying vec3 vViewDir;
      void main() {
        vUv = uv;
        vec4 wp = modelMatrix * vec4(position, 1.0);
        vNormal = normalize(mat3(modelMatrix) * normal);
        vViewDir = normalize(cameraPosition - wp.xyz);
        gl_Position = projectionMatrix * viewMatrix * wp;
      }
    `,
    fragmentShader: `
      uniform float uTime;
      uniform vec3 uBaseColor;
      uniform vec3 uGridColor;
      uniform vec2 uRepeat;
      varying vec2 vUv;
      varying vec3 vNormal;
      varying vec3 vViewDir;
      void main() {
        vec2 g = fract(vUv * uRepeat * 2.0);
        float lineX = smoothstep(0.07, 0.0, min(g.x, 1.0 - g.x));
        float lineY = smoothstep(0.07, 0.0, min(g.y, 1.0 - g.y));
        float grid = max(lineX, lineY);
        float wave = 0.65 + 0.35 * sin((vUv.x + vUv.y) * 12.0 - uTime * 3.8);
        float fresnel = pow(1.0 - abs(dot(normalize(vNormal), normalize(vViewDir))), 2.5);
        vec3 col = uBaseColor + uGridColor * (grid * (0.9 + 0.8 * wave) + fresnel * 0.45);
        gl_FragColor = vec4(col, 1.0);
      }
    `,
    side
  });
  return {
    material: mat,
    animated: true,
    onUpdate: (_dt, elapsed) => {
      mat.uniforms.uTime.value = elapsed;
    }
  };
}

// ==================== UNIFIED PHYSICAL MATERIAL FACTORY ====================

export function createMaterialFromParams(rawParams = {}, envTexture = null, options = {}) {
  const preset = resolveMaterialPreset(rawParams.presetId || rawParams.preset);
  const forExport = Boolean(options.forExport);

  // If this is a custom shader preset and we are rendering in viewport (not GLB export):
  if (preset && preset.type === 'shader' && !forExport) {
    const built = createCustomShaderPreset(preset.shaderId, rawParams);
    built.material.userData = {
      ...(built.material.userData || {}),
      __presetId: preset.id,
      __isShaderPreset: true
    };
    return built;
  }

  const transmission = Math.max(0, Math.min(1, Number(rawParams.transmission) || 0));
  const opacity = Math.max(0.05, Math.min(1, rawParams.opacity !== undefined ? Number(rawParams.opacity) : 1.0));
  const isTransparent = opacity < 0.999 || (preset?.shaderId === 'scifi_hologram');
  const repeat = Array.isArray(rawParams.uvRepeat) && rawParams.uvRepeat.length >= 2
    ? [Number(rawParams.uvRepeat[0]) || 1, Number(rawParams.uvRepeat[1]) || 1]
    : [1, 1];

  const matOpts = {
    color: new THREE.Color(rawParams.baseColor || '#9AA5B4'),
    roughness: Math.max(0, Math.min(1, rawParams.roughness !== undefined ? Number(rawParams.roughness) : 0.48)),
    metalness: Math.max(0, Math.min(1, rawParams.metalness !== undefined ? Number(rawParams.metalness) : 0.08)),
    emissive: new THREE.Color(rawParams.emissiveColor || '#000000'),
    emissiveIntensity: Math.max(0, Math.min(10, Number(rawParams.emissiveIntensity) || 0)),
    opacity,
    transparent: isTransparent,
    depthWrite: !isTransparent || transmission > 0.01,
    transmission,
    ior: Math.max(1.0, Math.min(2.5, rawParams.ior !== undefined ? Number(rawParams.ior) : 1.5)),
    thickness: Math.max(0, Math.min(5.0, rawParams.thickness !== undefined ? Number(rawParams.thickness) : 0.0)),
    attenuationColor: new THREE.Color(rawParams.attenuationColor || '#FFFFFF'),
    attenuationDistance: Math.max(0.05, Math.min(100, rawParams.attenuationDistance !== undefined ? Number(rawParams.attenuationDistance) : 5.0)),
    clearcoat: Math.max(0, Math.min(1, Number(rawParams.clearcoat) || 0)),
    clearcoatRoughness: Math.max(0, Math.min(1, rawParams.clearcoatRoughness !== undefined ? Number(rawParams.clearcoatRoughness) : 0.1)),
    sheen: Math.max(0, Math.min(1, Number(rawParams.sheen) || 0)),
    sheenRoughness: Math.max(0, Math.min(1, rawParams.sheenRoughness !== undefined ? Number(rawParams.sheenRoughness) : 0.5)),
    sheenColor: new THREE.Color(rawParams.sheenColor || '#FFFFFF'),
    iridescence: Math.max(0, Math.min(1, Number(rawParams.iridescence) || 0)),
    iridescenceIOR: Math.max(1.0, Math.min(2.5, rawParams.iridescenceIOR !== undefined ? Number(rawParams.iridescenceIOR) : 1.3)),
    envMapIntensity: Math.max(0, Math.min(3.0, rawParams.envMapIntensity !== undefined ? Number(rawParams.envMapIntensity) : 1.15)),
    side: rawParams.doubleSided ? THREE.DoubleSide : THREE.FrontSide
  };

  if (envTexture && !forExport) {
    matOpts.envMap = envTexture;
  }

  // Attach procedural PBR multi-channel textures if preset has a texture generator
  if (preset && preset.textureGen) {
    const texSet = getSharedTextureSet(preset.textureGen, repeat[0], repeat[1]);
    matOpts.map = texSet.map;
    matOpts.bumpMap = texSet.bumpMap;
    matOpts.bumpScale = Math.max(0, Math.min(0.5, rawParams.bumpScale !== undefined ? Number(rawParams.bumpScale) : 0.035));
    matOpts.roughnessMap = texSet.roughnessMap;
  }

  // For GLB export of shader presets, ensure clean emissive look
  if (forExport && preset && preset.type === 'shader') {
    if (preset.shaderId === 'scifi_hologram') {
      matOpts.transparent = true;
      matOpts.opacity = 0.65;
      matOpts.emissiveIntensity = Math.max(1.2, matOpts.emissiveIntensity);
    } else if (preset.shaderId === 'animated_lava' || preset.shaderId === 'cyber_grid') {
      matOpts.emissiveIntensity = Math.max(1.2, matOpts.emissiveIntensity);
    }
  }

  const material = new THREE.MeshPhysicalMaterial(matOpts);
  material.userData = {
    ...(material.userData || {}),
    __presetId: preset ? preset.id : null
  };

  return { material, animated: false, onUpdate: null };
}
