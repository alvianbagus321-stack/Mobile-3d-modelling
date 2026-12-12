let selectedPresetId = 'animated_lava';

const PRESET_ALIAS_MAP = {
  'clear glass': 'clear_glass',
  'frosted glass': 'frosted_glass',
  'tinted bottle glass': 'tinted_bottle_glass',
  'crystal diamond': 'crystal_diamond',
  'ice block': 'ice_block',
  'soap bubble': 'soap_bubble',
  'chrome mirror': 'chrome_mirror',
  'brushed steel': 'brushed_steel',
  'brushed metal': 'brushed_steel',
  'brushed_metal': 'brushed_steel',
  'polished gold': 'polished_gold',
  'copper bronze': 'copper_bronze',
  'rusted iron': 'rusted_iron',
  'car paint metallic': 'car_paint_metallic',
  'oak wood': 'oak_wood',
  'procedural wood': 'oak_wood',
  'procedural_wood': 'oak_wood',
  'dark walnut': 'dark_walnut',
  'wood planks': 'wood_planks',
  'tree bark': 'tree_bark',
  'matte foliage': 'matte_foliage',
  'smooth concrete': 'smooth_concrete',
  'red brick': 'red_brick',
  'polished marble': 'polished_marble',
  'procedural marble': 'polished_marble',
  'procedural_marble': 'polished_marble',
  'rough rock': 'rough_rock',
  'ceramic tiles': 'ceramic_tiles',
  'asphalt road': 'asphalt_road',
  'woven fabric': 'woven_fabric',
  'velvet cloth': 'velvet_cloth',
  'leather': 'leather',
  'matte rubber': 'matte_rubber',
  'glossy plastic': 'glossy_plastic',
  'carbon fiber': 'carbon_fiber',
  'anime toon': 'anime_toon',
  'toon / cel-shading': 'anime_toon',
  'toon_cel': 'anime_toon',
  'sci-fi hologram': 'scifi_hologram',
  'animated lava': 'animated_lava',
  'neon emissive': 'neon_emissive',
  'cyber grid': 'cyber_grid'
};

function normalizePresetKey(raw) {
  const clean = String(raw || '').trim().toLowerCase();
  return PRESET_ALIAS_MAP[clean] || clean.replace(/\s+/g, '_');
}

function registerBonusOceanPreset(api) {
  // Keep Ocean Water as a unique mod shader without duplicating the 34 core material_library presets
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
}

async function applyUnifiedPreset(api, presetInput, objectId = null, tintHex = null) {
  const key = normalizePresetKey(presetInput);
  if (key === 'ocean_water' || key === 'ocean') {
    const res = api.materials.applyPreset('ocean_water', objectId || null, {
      tint_hex: tintHex || undefined
    });
    api.ui.toast(`Applied ${res.presetName} to ${res.objectName}`);
    return res;
  }

  const payload = { preset: key };
  if (objectId) payload.id = objectId;
  if (tintHex) payload.baseColor = tintHex;

  const execRes = await api.bus.execute('material.update', payload);
  api.ui.toast(`Applied preset '${key}'`);
  return {
    ok: true,
    presetId: key,
    presetName: key,
    objectId: execRes?.objectId || objectId || null,
    objectName: execRes?.objectId || objectId || 'selection'
  };
}

export function onLoad(api) {
  registerBonusOceanPreset(api);

  api.mcp.registerTool('mod_materials_apply_preset', async (args = {}) => {
    if (!args.preset) {
      throw new Error("Missing required argument 'preset' (e.g. 'clear_glass', 'animated_lava', 'scifi_hologram', 'ocean_water').");
    }
    return applyUnifiedPreset(api, args.preset, args.object_id || null, args.tint_hex || null);
  });

  api.ui.log('Synchronized with unified 34-preset Material Engine + Ocean Water shader');
}

export async function onAction(actionId, params = {}, api) {
  switch (actionId) {
    case 'select_preset':
      selectedPresetId = String(params.value || 'animated_lava');
      return { selectedPresetId };
    case 'apply_selected_preset':
      return applyUnifiedPreset(api, selectedPresetId);
    case 'apply_animated_lava':
      return applyUnifiedPreset(api, 'animated_lava');
    case 'apply_clear_glass':
      return applyUnifiedPreset(api, 'clear_glass');
    case 'apply_scifi_hologram':
      return applyUnifiedPreset(api, 'scifi_hologram');
    case 'apply_toon_cel':
      return applyUnifiedPreset(api, 'anime_toon');
    case 'apply_ocean_water':
      return applyUnifiedPreset(api, 'ocean_water');
    default:
      return { ok: true };
  }
}

export function onUnload(api) {
  api.ui.log('More Materials Library unloaded');
}
