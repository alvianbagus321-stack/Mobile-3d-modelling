import * as THREE from 'three';
import {
  baseDisplayName,
  defaultSpawnHeight,
  nextDefaultColor
} from './primitives.js';
import { EditableMesh } from './editableMesh.js';
import { disposeMaterialDeep } from './mod_runtime.js';

const RAD_TO_DEG = 180 / Math.PI;
const DEG_TO_RAD = Math.PI / 180;

function round3(v) {
  return Math.round(v * 1000) / 1000;
}

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function sanitizeHex(hex, fallback) {
  if (typeof hex !== 'string') return fallback;
  const trimmed = hex.trim();
  const normalized = trimmed.startsWith('#') ? trimmed : `#${trimmed}`;
  return /^#[0-9A-Fa-f]{6}$/.test(normalized) ? normalized.toUpperCase() : fallback;
}

export function normalizeMaterialParams(raw = {}, fallbackColor = '#8FA3B8') {
  const baseColor = sanitizeHex(raw.baseColor || raw.color, sanitizeHex(fallbackColor, '#8FA3B8'));
  const opacity = clamp(raw.opacity, 0.05, 1.0, 1.0);
  const transparent = raw.transparent !== undefined ? Boolean(raw.transparent) : opacity < 0.99;
  return {
    baseColor,
    roughness: clamp(raw.roughness, 0.0, 1.0, 0.38),
    metallic: clamp(raw.metallic, 0.0, 1.0, 0.15),
    emissiveColor: sanitizeHex(raw.emissiveColor, '#000000'),
    emissiveIntensity: clamp(raw.emissiveIntensity, 0.0, 5.0, 0.0),
    opacity,
    transparent
  };
}

export function normalizeLightParams(type, raw = {}) {
  const isDir = type === 'directional_light';
  return {
    color: sanitizeHex(raw.color, isDir ? '#FFF4DC' : '#FFD38A'),
    intensity: clamp(raw.intensity, 0.0, 12.0, isDir ? 2.2 : 3.2),
    castShadow: raw.castShadow !== undefined ? Boolean(raw.castShadow) : true,
    distance: clamp(raw.distance, 0.0, 100.0, isDir ? 0.0 : 25.0),
    decay: clamp(raw.decay, 0.0, 4.0, 1.4)
  };
}

function createProceduralStudioEnv(renderer) {
  if (!renderer) return null;
  const pmrem = new THREE.PMREMGenerator(renderer);
  pmrem.compileEquirectangularShader();

  const envScene = new THREE.Scene();
  envScene.background = new THREE.Color('#232833');

  const topLight = new THREE.Mesh(
    new THREE.PlaneGeometry(16, 16),
    new THREE.MeshBasicMaterial({ color: '#FFF7EA', side: THREE.DoubleSide })
  );
  topLight.position.set(0, 7, 0);
  topLight.rotation.x = Math.PI / 2;
  envScene.add(topLight);

  const keyPanel = new THREE.Mesh(
    new THREE.PlaneGeometry(9, 6),
    new THREE.MeshBasicMaterial({ color: '#FFDAB5', side: THREE.DoubleSide })
  );
  keyPanel.position.set(7, 3.2, 5);
  keyPanel.lookAt(0, 0, 0);
  envScene.add(keyPanel);

  const rimPanel = new THREE.Mesh(
    new THREE.PlaneGeometry(10, 6),
    new THREE.MeshBasicMaterial({ color: '#78B9FF', side: THREE.DoubleSide })
  );
  rimPanel.position.set(-7, 2.8, -5);
  rimPanel.lookAt(0, 0, 0);
  envScene.add(rimPanel);

  const floorPanel = new THREE.Mesh(
    new THREE.PlaneGeometry(22, 22),
    new THREE.MeshBasicMaterial({ color: '#181B22', side: THREE.DoubleSide })
  );
  floorPanel.position.set(0, -5, 0);
  floorPanel.rotation.x = -Math.PI / 2;
  envScene.add(floorPanel);

  const envRT = pmrem.fromScene(envScene, 0.04);
  envRT.texture.userData = { __sharedEnv: true };
  envScene.traverse((child) => {
    if (child.geometry) child.geometry.dispose();
    if (child.material) child.material.dispose();
  });
  pmrem.dispose();
  return envRT.texture;
}

function createWorldGridAndAxes() {
  const root = new THREE.Group();
  root.name = '__viewport_aids__';

  const gridGroup = new THREE.Group();
  gridGroup.name = '__viewport_grid__';

  const minorGrid = new THREE.GridHelper(40, 80, '#2B313D', '#20242D');
  minorGrid.position.y = -0.002;
  minorGrid.material.transparent = true;
  minorGrid.material.opacity = 0.6;
  minorGrid.castShadow = false;
  minorGrid.receiveShadow = false;
  minorGrid.raycast = () => {};
  gridGroup.add(minorGrid);

  const majorGrid = new THREE.GridHelper(40, 40, '#3C4454', '#2B313E');
  majorGrid.position.y = -0.001;
  majorGrid.material.transparent = true;
  majorGrid.material.opacity = 0.85;
  majorGrid.castShadow = false;
  majorGrid.receiveShadow = false;
  majorGrid.raycast = () => {};
  gridGroup.add(majorGrid);

  root.add(gridGroup);

  const axesGroup = new THREE.Group();
  axesGroup.name = '__viewport_axes__';

  const xGeom = new THREE.BufferGeometry().setFromPoints([
    new THREE.Vector3(-20, 0.001, 0),
    new THREE.Vector3(20, 0.001, 0)
  ]);
  const xLine = new THREE.Line(
    xGeom,
    new THREE.LineBasicMaterial({ color: '#D94B4B', transparent: true, opacity: 0.78 })
  );
  xLine.castShadow = false;
  xLine.receiveShadow = false;
  xLine.raycast = () => {};
  axesGroup.add(xLine);

  const zGeom = new THREE.BufferGeometry().setFromPoints([
    new THREE.Vector3(0, 0.001, -20),
    new THREE.Vector3(0, 0.001, 20)
  ]);
  const zLine = new THREE.Line(
    zGeom,
    new THREE.LineBasicMaterial({ color: '#3B82F6', transparent: true, opacity: 0.78 })
  );
  zLine.castShadow = false;
  zLine.receiveShadow = false;
  zLine.raycast = () => {};
  axesGroup.add(zLine);

  const yGeom = new THREE.BufferGeometry().setFromPoints([
    new THREE.Vector3(0, 0, 0),
    new THREE.Vector3(0, 1.8, 0)
  ]);
  const yLine = new THREE.Line(
    yGeom,
    new THREE.LineBasicMaterial({ color: '#22C55E', transparent: true, opacity: 0.55 })
  );
  yLine.castShadow = false;
  yLine.receiveShadow = false;
  yLine.raycast = () => {};
  axesGroup.add(yLine);

  root.add(axesGroup);
  root.userData = { gridGroup, axesGroup };

  return root;
}

function createGroupPivotHelper() {
  const size = 0.35;
  const pts = [
    new THREE.Vector3(-size, 0, 0), new THREE.Vector3(size, 0, 0),
    new THREE.Vector3(0, -size, 0), new THREE.Vector3(0, size, 0),
    new THREE.Vector3(0, 0, -size), new THREE.Vector3(0, 0, size)
  ];
  const geom = new THREE.BufferGeometry().setFromPoints(pts);
  const mat = new THREE.LineBasicMaterial({ color: '#FF8C2A', transparent: true, opacity: 0.9 });
  const helper = new THREE.LineSegments(geom, mat);
  helper.userData.__isHelper = true;
  return helper;
}

function createJointVisualHelper(objectId, visible = true) {
  const holder = new THREE.Group();
  holder.userData.__isHelper = true;
  holder.visible = visible;

  const wireGeom = new THREE.EdgesGeometry(new THREE.OctahedronGeometry(0.18, 0));
  const wireMat = new THREE.LineBasicMaterial({
    color: '#38BDF8',
    transparent: true,
    opacity: 0.92
  });
  const wire = new THREE.LineSegments(wireGeom, wireMat);
  wire.raycast = () => {};
  holder.add(wire);

  const coreGeom = new THREE.OctahedronGeometry(0.09, 0);
  const coreMat = new THREE.MeshBasicMaterial({
    color: '#38BDF8',
    transparent: true,
    opacity: 0.72
  });
  const coreMesh = new THREE.Mesh(coreGeom, coreMat);
  coreMesh.userData.objectId = objectId;
  coreMesh.userData.__isJointPickable = true;
  holder.add(coreMesh);

  holder.userData.wire = wire;
  holder.userData.coreMesh = coreMesh;
  return holder;
}

function createLightViewportVisual(type, colorHex, objectId) {
  const holder = new THREE.Group();
  holder.userData.__isHelper = true;

  const isDir = type === 'directional_light';
  const bulbGeom = isDir
    ? new THREE.OctahedronGeometry(0.22, 0)
    : new THREE.SphereGeometry(0.18, 12, 10);
  const bulbMat = new THREE.MeshBasicMaterial({ color: new THREE.Color(colorHex) });
  const bulbMesh = new THREE.Mesh(bulbGeom, bulbMat);
  bulbMesh.userData.objectId = objectId;
  bulbMesh.userData.__isLightPickable = true;
  holder.add(bulbMesh);

  const ringGeom = new THREE.RingGeometry(0.26, 0.30, 20);
  const ringMat = new THREE.MeshBasicMaterial({
    color: new THREE.Color(colorHex),
    side: THREE.DoubleSide,
    transparent: true,
    opacity: 0.65
  });
  const ringMesh = new THREE.Mesh(ringGeom, ringMat);
  ringMesh.rotation.x = Math.PI / 2;
  ringMesh.raycast = () => {};
  holder.add(ringMesh);

  if (isDir) {
    const rayPts = [
      new THREE.Vector3(0, -0.25, 0), new THREE.Vector3(0, -1.65, 0),
      new THREE.Vector3(-0.14, -1.38, 0), new THREE.Vector3(0, -1.65, 0),
      new THREE.Vector3(0.14, -1.38, 0), new THREE.Vector3(0, -1.65, 0)
    ];
    const rayGeom = new THREE.BufferGeometry().setFromPoints(rayPts);
    const rayMat = new THREE.LineBasicMaterial({
      color: new THREE.Color(colorHex),
      transparent: true,
      opacity: 0.85
    });
    const rayLines = new THREE.LineSegments(rayGeom, rayMat);
    rayLines.raycast = () => {};
    holder.add(rayLines);
  }

  holder.userData.bulbMesh = bulbMesh;
  holder.userData.ringMesh = ringMesh;
  return holder;
}

export class SceneManager {
  constructor(scene, renderer, onGizmoUpdate) {
    this.scene = scene;
    this.renderer = renderer;
    this.onGizmoUpdate = onGizmoUpdate;

    this.sceneRoot = new THREE.Group();
    this.sceneRoot.name = '__user_scene_root__';
    this.scene.add(this.sceneRoot);

    this.records = new Map();
    this.orderedIds = [];
    this.selectedIds = [];
    this.activeObjectId = null;

    this.shadingMode = 'solid';
    this.transformTool = 'select';
    this.axisConstraint = 'all';
    this.snapEnabled = false;
    this.snapStep = 0.5;
    this.multiSelectEnabled = false;
    this.idCounter = 1;

    // Default Studio Light Preset (soft hemisphere + key + fill + rim)
    this.studioLightEnabled = true;
    this.studioLightIntensity = 1.0;
    this.studioLights = {};
    this.animationEngine = null;
    this.vfxEngine = null;

    this.studioEnvTexture = createProceduralStudioEnv(renderer);
    this.setupLightingAndAids();
  }

  attachEngines(animationEngine, vfxEngine) {
    this.animationEngine = animationEngine;
    this.vfxEngine = vfxEngine;
  }

  setupLightingAndAids() {
    this.scene.background = new THREE.Color('#181B21');
    this.scene.fog = new THREE.Fog('#181B21', 28, 72);

    this.studioLightsGroup = new THREE.Group();
    this.studioLightsGroup.name = '__studio_light_preset__';

    const hemi = new THREE.HemisphereLight('#DCE7F7', '#2A303D', 0.92);
    this.studioLightsGroup.add(hemi);

    const key = new THREE.DirectionalLight('#FFF5E8', 1.25);
    key.position.set(6, 10, 7);
    key.castShadow = true;
    key.shadow.mapSize.set(1024, 1024);
    key.shadow.camera.near = 1;
    key.shadow.camera.far = 36;
    key.shadow.camera.left = -9;
    key.shadow.camera.right = 9;
    key.shadow.camera.top = 9;
    key.shadow.camera.bottom = -9;
    key.shadow.bias = -0.0005;
    this.studioLightsGroup.add(key);

    const fill = new THREE.DirectionalLight('#8AB8F0', 0.55);
    fill.position.set(-7, 4, -6);
    this.studioLightsGroup.add(fill);

    const rim = new THREE.DirectionalLight('#FFD2A6', 0.35);
    rim.position.set(-2, 6, 8);
    this.studioLightsGroup.add(rim);

    // Subtle safety ambient light so turning Studio Light off doesn't cause pitch-black silhouette loss
    this.safetyAmbient = new THREE.AmbientLight('#8EA2BF', 0.14);
    this.scene.add(this.safetyAmbient);

    this.studioLights = { hemi, key, fill, rim };
    this.scene.add(this.studioLightsGroup);
    this.applyStudioLightSettings();

    this.aidsRoot = createWorldGridAndAxes();
    this.scene.add(this.aidsRoot);
    this.applySceneEnvironment();
  }

  setStudioLight(enabled, intensity) {
    if (enabled !== undefined) {
      this.studioLightEnabled = Boolean(enabled);
    }
    if (intensity !== undefined) {
      this.studioLightIntensity = clamp(intensity, 0.0, 2.5, this.studioLightIntensity);
    }
    this.applyStudioLightSettings();
    return true;
  }

  applyStudioLightSettings() {
    const scale = this.studioLightEnabled ? this.studioLightIntensity : 0;
    if (this.studioLightsGroup) {
      this.studioLightsGroup.visible = this.studioLightEnabled && scale > 0.001;
    }
    if (this.studioLights.hemi) this.studioLights.hemi.intensity = 0.92 * scale;
    if (this.studioLights.key) this.studioLights.key.intensity = 1.25 * scale;
    if (this.studioLights.fill) this.studioLights.fill.intensity = 0.55 * scale;
    if (this.studioLights.rim) this.studioLights.rim.intensity = 0.35 * scale;
    if (this.safetyAmbient) {
      this.safetyAmbient.intensity = this.studioLightEnabled ? 0.08 : 0.22;
    }
  }

  applySceneEnvironment() {
    this.scene.environment = this.shadingMode === 'material' ? this.studioEnvTexture : null;
  }

  generateUniqueId() {
    let candidate;
    do {
      candidate = `obj_${this.idCounter}`;
      this.idCounter += 1;
    } while (this.records.has(candidate));
    return candidate;
  }

  generateUniqueName(baseName) {
    const existing = new Set(Array.from(this.records.values()).map((r) => r.meta.name));
    if (!existing.has(baseName)) return baseName;
    let idx = 1;
    while (true) {
      const candidate = `${baseName}.${String(idx).padStart(3, '0')}`;
      if (!existing.has(candidate)) return candidate;
      idx += 1;
    }
  }

  createPbrStandardMaterial(materialParams) {
    const mat = normalizeMaterialParams(materialParams);
    const isTransparent = mat.transparent || mat.opacity < 0.99;
    return new THREE.MeshStandardMaterial({
      color: new THREE.Color(mat.baseColor),
      roughness: mat.roughness,
      metalness: mat.metallic,
      emissive: new THREE.Color(mat.emissiveColor),
      emissiveIntensity: mat.emissiveIntensity,
      opacity: mat.opacity,
      transparent: isTransparent,
      depthWrite: !isTransparent || mat.opacity >= 0.99,
      envMapIntensity: 1.15,
      side: THREE.DoubleSide
    });
  }

  createMaterialForMode(materialParams) {
    const mat = normalizeMaterialParams(materialParams);
    if (this.shadingMode === 'wireframe') {
      return new THREE.MeshBasicMaterial({
        color: '#C6D1E2',
        wireframe: true,
        side: THREE.DoubleSide
      });
    }
    if (this.shadingMode === 'material') {
      return this.createPbrStandardMaterial(mat);
    }
    const clay = new THREE.Color('#B5BDC8').lerp(new THREE.Color(mat.baseColor), 0.18);
    return new THREE.MeshStandardMaterial({
      color: clay,
      roughness: 0.62,
      metalness: 0.04,
      flatShading: false,
      side: THREE.DoubleSide
    });
  }

  rebuildMeshGeometry(record) {
    if (!record || !record.object3d.isMesh || !record.editableMesh) return;
    const prevGeom = record.object3d.geometry;
    record.object3d.geometry = record.editableMesh.toBufferGeometry();
    if (prevGeom) prevGeom.dispose();
    record.meta.shadeSmooth = record.editableMesh.shadeSmooth;
    if (record.outlineMesh && record.outlineMesh.visible) {
      this.rebuildSelectionOutline(record);
    }
  }

  rebuildSelectionOutline(record, hideOutline = false) {
    if (record.outlineMesh) {
      record.object3d.remove(record.outlineMesh);
      record.outlineMesh.geometry.dispose();
      record.outlineMesh.material.dispose();
      record.outlineMesh = null;
    }

    const isSelected = this.selectedIds.includes(record.id);
    if (record.groupHelper) {
      record.groupHelper.visible = isSelected;
      record.groupHelper.material.color.set(
        record.id === this.activeObjectId ? '#FF8C2A' : '#D96B16'
      );
    }
    if (record.jointVisual) {
      const show = record.meta.showHelper !== false;
      record.jointVisual.visible = show;
      const jointColor = isSelected ? '#FF8C2A' : '#38BDF8';
      if (record.jointVisual.userData.wire?.material) {
        record.jointVisual.userData.wire.material.color.set(jointColor);
      }
      if (record.jointVisual.userData.coreMesh?.material) {
        record.jointVisual.userData.coreMesh.material.color.set(jointColor);
      }
    }
    if (record.lightVisual) {
      const ring = record.lightVisual.userData.ringMesh;
      if (ring && ring.material) {
        ring.material.color.set(isSelected ? '#FF8C2A' : record.meta.light.color);
        ring.material.opacity = isSelected ? 1.0 : 0.65;
      }
    }

    if (!isSelected || !record.object3d.isMesh) return;

    const edgesGeom = new THREE.EdgesGeometry(record.object3d.geometry, 24);
    const isActive = record.id === this.activeObjectId;
    const outlineMat = new THREE.LineBasicMaterial({
      color: isActive ? '#FF8C2A' : '#D96B16',
      transparent: true,
      opacity: isActive ? 0.96 : 0.72,
      depthTest: true
    });
    const outline = new THREE.LineSegments(edgesGeom, outlineMat);
    outline.scale.setScalar(1.004);
    outline.visible = !hideOutline;
    outline.userData.__isHelper = true;
    outline.raycast = () => {};
    record.object3d.add(outline);
    record.outlineMesh = outline;
  }

  refreshAllSelectionVisuals(editObjectId = null) {
    for (const record of this.records.values()) {
      this.rebuildSelectionOutline(record, record.id === editObjectId);
    }
    if (this.onGizmoUpdate) {
      this.onGizmoUpdate();
    }
  }

  addLight(payload = {}) {
    const type = payload.type === 'point_light' ? 'point_light' : 'directional_light';
    const lightParams = normalizeLightParams(type, payload.light || payload);
    const defaultPos = type === 'directional_light'
      ? { x: 3.5, y: 4.5, z: 3.0 }
      : { x: 1.8, y: 2.4, z: 1.6 };

    return this.addPrimitive({
      ...payload,
      type,
      light: lightParams,
      position: payload.position || defaultPos,
      rotationDeg: payload.rotationDeg || (type === 'directional_light' ? { x: -28, y: 0, z: 24 } : { x: 0, y: 0, z: 0 })
    });
  }

  addPrimitive(payload = {}) {
    const type = payload.type || 'cube';
    const segmentsA = payload.segmentsA ?? 1;
    const segmentsB = payload.segmentsB ?? 1;
    const id = payload.id || this.generateUniqueId();
    const name = payload.name || this.generateUniqueName(baseDisplayName(type));

    const isLight = type === 'directional_light' || type === 'point_light';
    const fallbackColor = payload.color || nextDefaultColor();
    const materialParams = normalizeMaterialParams(payload.material || { baseColor: fallbackColor }, fallbackColor);
    const lightParams = isLight ? normalizeLightParams(type, payload.light || payload) : null;

    let object3d;
    let editableMesh = null;
    let groupHelper = null;
    let jointVisual = null;
    let lightInstance = null;
    let lightVisual = null;

    if (type === 'group') {
      object3d = new THREE.Group();
      groupHelper = createGroupPivotHelper();
      object3d.add(groupHelper);
    } else if (type === 'joint') {
      object3d = new THREE.Group();
      const showHelper = payload.showHelper !== undefined ? Boolean(payload.showHelper) : true;
      jointVisual = createJointVisualHelper(id, showHelper);
      object3d.add(jointVisual);
    } else if (isLight) {
      object3d = new THREE.Group();
      if (type === 'directional_light') {
        const dl = new THREE.DirectionalLight(lightParams.color, lightParams.intensity);
        dl.castShadow = lightParams.castShadow;
        dl.shadow.mapSize.set(1024, 1024);
        dl.shadow.camera.near = 0.5;
        dl.shadow.camera.far = 36;
        dl.shadow.camera.left = -8;
        dl.shadow.camera.right = 8;
        dl.shadow.camera.top = 8;
        dl.shadow.camera.bottom = -8;
        dl.shadow.bias = -0.0005;
        const targetObj = new THREE.Object3D();
        targetObj.position.set(0, -2, 0);
        object3d.add(targetObj);
        dl.target = targetObj;
        object3d.add(dl);
        lightInstance = dl;
      } else {
        const pl = new THREE.PointLight(
          lightParams.color,
          lightParams.intensity,
          lightParams.distance,
          lightParams.decay
        );
        pl.castShadow = lightParams.castShadow;
        pl.shadow.mapSize.set(512, 512);
        pl.shadow.bias = -0.0005;
        object3d.add(pl);
        lightInstance = pl;
      }
      lightVisual = createLightViewportVisual(type, lightParams.color, id);
      object3d.add(lightVisual);
    } else {
      editableMesh = payload.editableMesh
        ? payload.editableMesh.clone()
        : payload.meshData
          ? EditableMesh.deserialize(payload.meshData)
          : EditableMesh.fromPrimitive(type, segmentsA, segmentsB);
      if (payload.shadeSmooth !== undefined) {
        editableMesh.shadeSmooth = Boolean(payload.shadeSmooth);
      }
      const geometry = editableMesh.toBufferGeometry();
      const material = this.createMaterialForMode(materialParams);
      object3d = new THREE.Mesh(geometry, material);
      object3d.castShadow = true;
      object3d.receiveShadow = true;
    }

    object3d.name = name;
    object3d.userData.objectId = id;

    if (payload.position) {
      object3d.position.set(payload.position.x || 0, payload.position.y || 0, payload.position.z || 0);
    } else {
      object3d.position.set(0, defaultSpawnHeight(type), 0);
    }

    if (payload.rotationDeg) {
      object3d.rotation.set(
        (payload.rotationDeg.x || 0) * DEG_TO_RAD,
        (payload.rotationDeg.y || 0) * DEG_TO_RAD,
        (payload.rotationDeg.z || 0) * DEG_TO_RAD
      );
    }

    if (payload.scale) {
      object3d.scale.set(
        payload.scale.x ?? 1,
        payload.scale.y ?? 1,
        payload.scale.z ?? 1
      );
    }

    object3d.visible = payload.visible !== undefined ? Boolean(payload.visible) : true;
    this.sceneRoot.add(object3d);

    const record = {
      id,
      object3d,
      editableMesh,
      outlineMesh: null,
      groupHelper,
      jointVisual,
      lightInstance,
      lightVisual,
      meta: {
        id,
        name,
        primitiveType: type,
        parentId: null,
        visible: object3d.visible,
        locked: Boolean(payload.locked),
        showHelper: payload.showHelper !== undefined ? Boolean(payload.showHelper) : true,
        color: isLight ? lightParams.color : materialParams.baseColor,
        material: materialParams,
        light: lightParams,
        shadeSmooth: editableMesh ? editableMesh.shadeSmooth : false,
        segmentsA: Number(segmentsA) || 0,
        segmentsB: Number(segmentsB) || 0
      }
    };

    this.records.set(id, record);
    this.orderedIds.push(id);

    if (payload.select !== false) {
      this.selectedIds = [id];
      this.activeObjectId = id;
    }

    this.refreshAllSelectionVisuals();
    return record;
  }

  updateMaterial(id, patch = {}) {
    const rec = this.records.get(id);
    if (!rec || !rec.object3d.isMesh) return false;
    const merged = normalizeMaterialParams(
      { ...rec.meta.material, ...patch },
      rec.meta.material.baseColor
    );
    rec.meta.material = merged;
    rec.meta.color = merged.baseColor;
    rec.object3d.material.dispose();
    rec.object3d.material = this.createMaterialForMode(merged);
    return true;
  }

  updateLight(id, patch = {}) {
    const rec = this.records.get(id);
    if (!rec || !rec.lightInstance || !rec.meta.light) return false;
    const merged = normalizeLightParams(rec.meta.primitiveType, { ...rec.meta.light, ...patch });
    rec.meta.light = merged;
    rec.meta.color = merged.color;

    rec.lightInstance.color.set(merged.color);
    rec.lightInstance.intensity = merged.intensity;
    rec.lightInstance.castShadow = merged.castShadow;
    if (rec.meta.primitiveType === 'point_light') {
      rec.lightInstance.distance = merged.distance;
      rec.lightInstance.decay = merged.decay;
    }

    if (rec.lightVisual) {
      const bulb = rec.lightVisual.userData.bulbMesh;
      if (bulb && bulb.material) bulb.material.color.set(merged.color);
      rec.lightVisual.traverse((child) => {
        if (child.isLineSegments && child.material) {
          child.material.color.set(merged.color);
        }
      });
      this.rebuildSelectionOutline(rec);
    }
    return true;
  }

  selectObjects(ids = [], toggle = false) {
    const validIds = ids.filter((id) => this.records.has(id));
    if (toggle) {
      for (const id of validIds) {
        const idx = this.selectedIds.indexOf(id);
        if (idx >= 0) {
          this.selectedIds.splice(idx, 1);
          if (this.activeObjectId === id) {
            this.activeObjectId = this.selectedIds.length > 0
              ? this.selectedIds[this.selectedIds.length - 1]
              : null;
          }
        } else {
          this.selectedIds.push(id);
          this.activeObjectId = id;
        }
      }
    } else {
      this.selectedIds = [...validIds];
      this.activeObjectId = validIds.length > 0 ? validIds[validIds.length - 1] : null;
    }
    this.refreshAllSelectionVisuals();
  }

  setTransform(id, position, rotationDeg, scale, mode = 'absolute') {
    const targetId = id || this.activeObjectId;
    const rec = this.records.get(targetId);
    if (!rec || rec.meta.locked) return false;
    const isRelative = mode === 'relative';
    const safeScale = (v) => {
      const n = Number(v);
      if (!Number.isFinite(n)) return 1;
      return Math.abs(n) < 0.001 ? (n < 0 ? -0.001 : 0.001) : n;
    };

    if (position) {
      const px = Number(position.x) || 0;
      const py = Number(position.y) || 0;
      const pz = Number(position.z) || 0;
      if (isRelative) {
        rec.object3d.position.set(
          rec.object3d.position.x + px,
          rec.object3d.position.y + py,
          rec.object3d.position.z + pz
        );
      } else {
        rec.object3d.position.set(px, py, pz);
      }
    }
    if (rotationDeg) {
      const rx = (Number(rotationDeg.x) || 0) * DEG_TO_RAD;
      const ry = (Number(rotationDeg.y) || 0) * DEG_TO_RAD;
      const rz = (Number(rotationDeg.z) || 0) * DEG_TO_RAD;
      if (isRelative) {
        rec.object3d.rotation.set(
          rec.object3d.rotation.x + rx,
          rec.object3d.rotation.y + ry,
          rec.object3d.rotation.z + rz
        );
      } else {
        rec.object3d.rotation.set(rx, ry, rz);
      }
    }
    if (scale) {
      if (isRelative) {
        rec.object3d.scale.set(
          safeScale(rec.object3d.scale.x * safeScale(scale.x)),
          safeScale(rec.object3d.scale.y * safeScale(scale.y)),
          safeScale(rec.object3d.scale.z * safeScale(scale.z))
        );
      } else {
        rec.object3d.scale.set(safeScale(scale.x), safeScale(scale.y), safeScale(scale.z));
      }
    }
    rec.object3d.updateMatrixWorld(true);
    return true;
  }

  resetTransform(id) {
    const rec = this.records.get(id);
    if (!rec || rec.meta.locked) return false;
    rec.object3d.position.set(0, defaultSpawnHeight(rec.meta.primitiveType), 0);
    rec.object3d.rotation.set(0, 0, 0);
    rec.object3d.scale.set(1, 1, 1);
    rec.object3d.updateMatrixWorld(true);
    return true;
  }

  renameObject(id, newName) {
    const rec = this.records.get(id);
    if (!rec || !newName || !newName.trim()) return false;
    const trimmed = newName.trim();
    rec.meta.name = trimmed;
    rec.object3d.name = trimmed;
    return true;
  }

  setVisibility(id, visible) {
    const rec = this.records.get(id);
    if (!rec) return false;
    rec.meta.visible = Boolean(visible);
    rec.object3d.visible = Boolean(visible);
    if (this.onGizmoUpdate) this.onGizmoUpdate();
    return true;
  }

  setLocked(id, locked) {
    const rec = this.records.get(id);
    if (!rec) return false;
    rec.meta.locked = Boolean(locked);
    if (this.onGizmoUpdate) this.onGizmoUpdate();
    return true;
  }

  setColor(id, colorHex) {
    const rec = this.records.get(id);
    if (!rec || !colorHex) return false;
    if (rec.lightInstance) {
      return this.updateLight(id, { color: colorHex });
    }
    return this.updateMaterial(id, { baseColor: colorHex });
  }

  setObjectShadeSmooth(id, smooth) {
    const rec = this.records.get(id);
    if (!rec || !rec.editableMesh) return false;
    rec.editableMesh.shadeSmooth = Boolean(smooth);
    this.rebuildMeshGeometry(rec);
    return true;
  }

  isDescendant(potentialChildId, ancestorId) {
    let cursor = this.records.get(potentialChildId)?.meta.parentId || null;
    while (cursor) {
      if (cursor === ancestorId) return true;
      cursor = this.records.get(cursor)?.meta.parentId || null;
    }
    return false;
  }

  setParent(id, parentId) {
    const child = this.records.get(id);
    if (!child) return false;
    if (parentId === id) return false;
    if (parentId && (!this.records.has(parentId) || this.isDescendant(parentId, id))) {
      return false;
    }

    child.object3d.updateMatrixWorld(true);
    if (parentId) {
      const parent = this.records.get(parentId);
      parent.object3d.updateMatrixWorld(true);
      parent.object3d.attach(child.object3d);
      child.meta.parentId = parentId;
    } else {
      this.sceneRoot.attach(child.object3d);
      child.meta.parentId = null;
    }
    return true;
  }

  groupSelection() {
    if (this.selectedIds.length === 0) return null;

    const selectedSet = new Set(this.selectedIds);
    const topLevelIds = this.selectedIds.filter((id) => {
      let p = this.records.get(id)?.meta.parentId || null;
      while (p) {
        if (selectedSet.has(p)) return false;
        p = this.records.get(p)?.meta.parentId || null;
      }
      return true;
    });

    if (topLevelIds.length === 0) return null;

    const centroid = new THREE.Vector3();
    const wp = new THREE.Vector3();
    for (const id of topLevelIds) {
      const rec = this.records.get(id);
      if (rec) {
        rec.object3d.getWorldPosition(wp);
        centroid.add(wp);
      }
    }
    centroid.divideScalar(topLevelIds.length);

    const groupRecord = this.addPrimitive({
      type: 'group',
      position: { x: centroid.x, y: centroid.y, z: centroid.z },
      select: false
    });

    for (const id of topLevelIds) {
      this.setParent(id, groupRecord.id);
    }

    this.selectedIds = [groupRecord.id];
    this.activeObjectId = groupRecord.id;
    this.refreshAllSelectionVisuals();
    return groupRecord;
  }

  duplicateObjects(ids = []) {
    const targetIds = ids.length > 0 ? ids : [...this.selectedIds];
    const valid = targetIds.filter((id) => this.records.has(id));
    if (valid.length === 0) return [];

    const newIds = [];
    for (const id of valid) {
      const src = this.records.get(id);
      if (!src) continue;
      const cloned = this.addPrimitive({
        type: src.meta.primitiveType,
        name: this.generateUniqueName(src.meta.name.replace(/\.\d{3}$/, '')),
        segmentsA: src.meta.segmentsA,
        segmentsB: src.meta.segmentsB,
        color: src.meta.color,
        material: { ...src.meta.material },
        light: src.meta.light ? { ...src.meta.light } : undefined,
        editableMesh: src.editableMesh ? src.editableMesh.clone() : null,
        position: {
          x: src.object3d.position.x + 0.65,
          y: src.object3d.position.y,
          z: src.object3d.position.z
        },
        rotationDeg: {
          x: src.object3d.rotation.x * RAD_TO_DEG,
          y: src.object3d.rotation.y * RAD_TO_DEG,
          z: src.object3d.rotation.z * RAD_TO_DEG
        },
        scale: {
          x: src.object3d.scale.x,
          y: src.object3d.scale.y,
          z: src.object3d.scale.z
        },
        visible: src.meta.visible,
        locked: false,
        select: false
      });

      if (src.meta.parentId && this.records.has(src.meta.parentId)) {
        const parent = this.records.get(src.meta.parentId);
        parent.object3d.add(cloned.object3d);
        cloned.meta.parentId = src.meta.parentId;
      }
      newIds.push(cloned.id);
    }

    if (newIds.length > 0) {
      this.selectedIds = newIds;
      this.activeObjectId = newIds[newIds.length - 1];
      this.refreshAllSelectionVisuals();
    }
    return newIds;
  }

  deleteObjects(ids = []) {
    const targetIds = ids.length > 0 ? ids : [...this.selectedIds];
    const toDelete = new Set();

    const collectWithChildren = (id) => {
      if (!this.records.has(id) || toDelete.has(id)) return;
      toDelete.add(id);
      for (const rec of this.records.values()) {
        if (rec.meta.parentId === id) {
          collectWithChildren(rec.id);
        }
      }
    };

    targetIds.forEach(collectWithChildren);
    if (toDelete.size === 0) return false;

    for (const id of toDelete) {
      const rec = this.records.get(id);
      if (!rec) continue;
      if (rec.outlineMesh) {
        rec.object3d.remove(rec.outlineMesh);
        rec.outlineMesh.geometry.dispose();
        rec.outlineMesh.material.dispose();
      }
      if (rec.groupHelper) {
        rec.object3d.remove(rec.groupHelper);
        rec.groupHelper.geometry.dispose();
        rec.groupHelper.material.dispose();
      }
      if (rec.jointVisual) {
        rec.jointVisual.traverse((child) => {
          if (child.geometry) child.geometry.dispose();
          if (child.material) child.material.dispose();
        });
      }
      if (rec.lightVisual) {
        rec.lightVisual.traverse((child) => {
          if (child.geometry) child.geometry.dispose();
          if (child.material) child.material.dispose();
        });
      }
      if (rec.lightInstance && rec.lightInstance.dispose) {
        rec.lightInstance.dispose();
      }
      if (rec.wireOverlayMesh) {
        rec.object3d.remove(rec.wireOverlayMesh);
        if (rec.wireOverlayMesh.geometry) rec.wireOverlayMesh.geometry.dispose();
        rec.wireOverlayMesh = null;
      }
      if (rec.object3d.parent) {
        rec.object3d.parent.remove(rec.object3d);
      }
      if (rec.object3d.isMesh) {
        rec.object3d.geometry.dispose();
        disposeMaterialDeep(rec.object3d.material);
      }
      this.records.delete(id);
    }

    if (this.animationEngine) {
      this.animationEngine.onObjectsDeleted(Array.from(toDelete));
    }

    this.orderedIds = this.orderedIds.filter((id) => !toDelete.has(id));
    this.selectedIds = this.selectedIds.filter((id) => !toDelete.has(id));
    if (this.activeObjectId && toDelete.has(this.activeObjectId)) {
      this.activeObjectId = this.selectedIds.length > 0
        ? this.selectedIds[this.selectedIds.length - 1]
        : null;
    }

    this.refreshAllSelectionVisuals();
    return true;
  }

  setShadingMode(mode) {
    if (!['wireframe', 'solid', 'material'].includes(mode)) return;
    this.shadingMode = mode;
    this.applySceneEnvironment();

    for (const rec of this.records.values()) {
      if (rec.object3d.isMesh) {
        // Keep active mod custom ShaderMaterial / procedural preset intact in Material Preview mode
        const isModMat = Boolean(rec.object3d.material?.userData?.__modId);
        if (isModMat && mode === 'material') {
          if ('wireframe' in rec.object3d.material) {
            rec.object3d.material.wireframe = false;
          }
          continue;
        }
        if (isModMat && mode === 'wireframe' && 'wireframe' in rec.object3d.material) {
          rec.object3d.material.wireframe = true;
          continue;
        }
        if (!isModMat) {
          disposeMaterialDeep(rec.object3d.material);
          rec.object3d.material = this.createMaterialForMode(rec.meta.material);
        }
      }
    }
  }

  captureFullSnapshot(editSummary = null) {
    const objects = [];
    for (const id of this.orderedIds) {
      const rec = this.records.get(id);
      if (!rec) continue;
      objects.push({
        id: rec.id,
        name: rec.meta.name,
        primitiveType: rec.meta.primitiveType,
        parentId: rec.meta.parentId,
        position: {
          x: round3(rec.object3d.position.x),
          y: round3(rec.object3d.position.y),
          z: round3(rec.object3d.position.z)
        },
        rotationDeg: {
          x: round3(rec.object3d.rotation.x * RAD_TO_DEG),
          y: round3(rec.object3d.rotation.y * RAD_TO_DEG),
          z: round3(rec.object3d.rotation.z * RAD_TO_DEG)
        },
        scale: {
          x: round3(rec.object3d.scale.x),
          y: round3(rec.object3d.scale.y),
          z: round3(rec.object3d.scale.z)
        },
        visible: rec.meta.visible,
        locked: rec.meta.locked,
        showHelper: rec.meta.showHelper !== false,
        color: rec.meta.color,
        material: { ...rec.meta.material },
        light: rec.meta.light ? { ...rec.meta.light } : null,
        shadeSmooth: rec.meta.shadeSmooth,
        segmentsA: rec.meta.segmentsA,
        segmentsB: rec.meta.segmentsB,
        meshData: rec.editableMesh ? rec.editableMesh.serialize() : null
      });
    }

    return {
      objects,
      selectedIds: [...this.selectedIds],
      activeObjectId: this.activeObjectId,
      studioLight: {
        enabled: this.studioLightEnabled,
        intensity: round3(this.studioLightIntensity)
      },
      animation: this.animationEngine ? this.animationEngine.serialize() : null,
      vfx: this.vfxEngine ? this.vfxEngine.serialize() : null,
      editState: editSummary
        ? {
            workspaceMode: editSummary.workspaceMode,
            editObjectId: editSummary.editObjectId,
            selectionMode: editSummary.selectionMode,
            selectedIndices: [...editSummary.selectedIndices]
          }
        : null
    };
  }

  restoreSnapshot(snapshot = {}) {
    const allIds = [...this.orderedIds];
    if (allIds.length > 0) {
      this.deleteObjects(allIds);
    }
    if (this.animationEngine) this.animationEngine.clearAll();
    if (this.vfxEngine) this.vfxEngine.clearAll();

    if (snapshot.studioLight) {
      this.setStudioLight(snapshot.studioLight.enabled, snapshot.studioLight.intensity);
    }

    const list = Array.isArray(snapshot.objects) ? snapshot.objects : [];
    for (const item of list) {
      this.addPrimitive({
        id: item.id,
        name: item.name,
        type: item.primitiveType || 'cube',
        segmentsA: item.segmentsA,
        segmentsB: item.segmentsB,
        color: item.color,
        material: item.material || { baseColor: item.color || '#8FA3B8' },
        light: item.light || undefined,
        shadeSmooth: item.shadeSmooth,
        meshData: item.meshData || null,
        position: item.position,
        rotationDeg: item.rotationDeg,
        scale: item.scale,
        visible: item.visible,
        locked: item.locked,
        showHelper: item.showHelper,
        select: false
      });
    }

    for (const item of list) {
      if (item.parentId && this.records.has(item.id) && this.records.has(item.parentId)) {
        const child = this.records.get(item.id);
        const parent = this.records.get(item.parentId);
        parent.object3d.add(child.object3d);
        child.meta.parentId = item.parentId;
        if (item.position) {
          child.object3d.position.set(item.position.x || 0, item.position.y || 0, item.position.z || 0);
        }
        if (item.rotationDeg) {
          child.object3d.rotation.set(
            (item.rotationDeg.x || 0) * DEG_TO_RAD,
            (item.rotationDeg.y || 0) * DEG_TO_RAD,
            (item.rotationDeg.z || 0) * DEG_TO_RAD
          );
        }
        if (item.scale) {
          child.object3d.scale.set(item.scale.x ?? 1, item.scale.y ?? 1, item.scale.z ?? 1);
        }
      }
    }

    const validSelected = (snapshot.selectedIds || []).filter((id) => this.records.has(id));
    this.selectedIds = validSelected;
    this.activeObjectId = snapshot.activeObjectId && this.records.has(snapshot.activeObjectId)
      ? snapshot.activeObjectId
      : (validSelected[validSelected.length - 1] || null);

    if (this.animationEngine && snapshot.animation) {
      this.animationEngine.deserialize(snapshot.animation);
    }
    if (this.vfxEngine && snapshot.vfx) {
      this.vfxEngine.deserialize(snapshot.vfx);
    }

    this.refreshAllSelectionVisuals();
  }

  getPickableMeshes() {
    const pickables = [];
    for (const rec of this.records.values()) {
      if (!rec.object3d.visible || rec.meta.locked) continue;
      if (rec.object3d.isMesh) {
        pickables.push(rec.object3d);
      } else if (rec.lightVisual && rec.lightVisual.userData.bulbMesh) {
        pickables.push(rec.lightVisual.userData.bulbMesh);
      } else if (rec.jointVisual && rec.jointVisual.visible && rec.jointVisual.userData.coreMesh) {
        pickables.push(rec.jointVisual.userData.coreMesh);
      }
    }
    return pickables;
  }

  getActiveRecord() {
    if (!this.activeObjectId) return null;
    return this.records.get(this.activeObjectId) || null;
  }

  computeSelectionBounds() {
    const box = new THREE.Box3();
    const targetIds = this.selectedIds.length > 0 ? this.selectedIds : this.orderedIds;
    let hasContent = false;
    for (const id of targetIds) {
      const rec = this.records.get(id);
      if (!rec || !rec.object3d.visible) continue;
      box.expandByObject(rec.object3d);
      hasContent = true;
    }
    if (!hasContent || box.isEmpty()) {
      box.setFromCenterAndSize(new THREE.Vector3(0, 0.5, 0), new THREE.Vector3(2, 2, 2));
    }
    return box;
  }

  computeRecordWorldBox(rec) {
    if (!rec || !rec.object3d) return null;
    rec.object3d.updateWorldMatrix(true, false);
    if (rec.object3d.isMesh && rec.object3d.geometry) {
      const geom = rec.object3d.geometry;
      if (!geom.boundingBox) geom.computeBoundingBox();
      if (geom.boundingBox && !geom.boundingBox.isEmpty()) {
        return geom.boundingBox.clone().applyMatrix4(rec.object3d.matrixWorld);
      }
    }
    const pos = new THREE.Vector3();
    rec.object3d.getWorldPosition(pos);
    return new THREE.Box3().setFromCenterAndSize(pos, new THREE.Vector3(0.4, 0.4, 0.4));
  }

  computeObjectsBounds(objectIds = []) {
    const box = new THREE.Box3();
    const targetIds = Array.isArray(objectIds) && objectIds.length > 0 ? objectIds : this.orderedIds;
    let hasContent = false;
    for (const id of targetIds) {
      const rec = this.records.get(id);
      if (!rec || !rec.object3d.visible) continue;
      if (rec.object3d.isMesh) {
        const recBox = this.computeRecordWorldBox(rec);
        if (recBox && !recBox.isEmpty()) {
          box.union(recBox);
          hasContent = true;
        }
      } else if (Array.isArray(objectIds) && objectIds.length > 0) {
        const recBox = this.computeRecordWorldBox(rec);
        if (recBox && !recBox.isEmpty()) {
          box.union(recBox);
          hasContent = true;
        }
      }
    }
    if (!hasContent || box.isEmpty()) {
      box.setFromCenterAndSize(new THREE.Vector3(0, 0.5, 0), new THREE.Vector3(2, 2, 2));
    }
    return box;
  }

  computeAllBounds() {
    return this.computeObjectsBounds([]);
  }

  computeSceneTopologyStats() {
    let vertices = 0;
    let edges = 0;
    let faces = 0;
    for (const id of this.orderedIds) {
      const rec = this.records.get(id);
      if (!rec || !rec.object3d.visible || !rec.editableMesh) continue;
      vertices += rec.editableMesh.vertices.length;
      faces += rec.editableMesh.faces.length;
      if (typeof rec.editableMesh.getEdges === 'function') {
        edges += rec.editableMesh.getEdges().length;
      } else {
        edges += Math.round(rec.editableMesh.faces.length * 2);
      }
    }
    return { vertices, edges, faces };
  }

  serializeState(cameraProjection, activeCameraLabel, editSummary = null) {
    let totalTriangles = 0;
    const objects = [];

    for (const id of this.orderedIds) {
      const rec = this.records.get(id);
      if (!rec) continue;
      const objVertexCount = rec.editableMesh ? rec.editableMesh.vertices.length : 0;
      const objFaceCount = rec.editableMesh ? rec.editableMesh.faces.length : 0;
      const objTriangleCount = rec.editableMesh ? rec.editableMesh.getTriangleCount() : 0;
      if (rec.editableMesh && rec.object3d.visible) {
        totalTriangles += objTriangleCount;
      }
      objects.push({
        id: rec.id,
        name: rec.meta.name,
        primitiveType: rec.meta.primitiveType,
        parentId: rec.meta.parentId,
        position: {
          x: round3(rec.object3d.position.x),
          y: round3(rec.object3d.position.y),
          z: round3(rec.object3d.position.z)
        },
        rotationDeg: {
          x: round3(rec.object3d.rotation.x * RAD_TO_DEG),
          y: round3(rec.object3d.rotation.y * RAD_TO_DEG),
          z: round3(rec.object3d.rotation.z * RAD_TO_DEG)
        },
        scale: {
          x: round3(rec.object3d.scale.x),
          y: round3(rec.object3d.scale.y),
          z: round3(rec.object3d.scale.z)
        },
        visible: rec.meta.visible,
        locked: rec.meta.locked,
        color: rec.meta.color,
        material: {
          baseColor: rec.meta.material.baseColor,
          roughness: round3(rec.meta.material.roughness),
          metallic: round3(rec.meta.material.metallic),
          emissiveColor: rec.meta.material.emissiveColor,
          emissiveIntensity: round3(rec.meta.material.emissiveIntensity),
          opacity: round3(rec.meta.material.opacity),
          transparent: rec.meta.material.transparent
        },
        light: rec.meta.light
          ? {
              color: rec.meta.light.color,
              intensity: round3(rec.meta.light.intensity),
              castShadow: rec.meta.light.castShadow,
              distance: round3(rec.meta.light.distance),
              decay: round3(rec.meta.light.decay)
            }
          : null,
        shadeSmooth: rec.meta.shadeSmooth,
        segmentsA: rec.meta.segmentsA,
        segmentsB: rec.meta.segmentsB,
        vertexCount: objVertexCount,
        faceCount: objFaceCount,
        triangleCount: objTriangleCount
      });
    }

    return {
      objects,
      selectedIds: [...this.selectedIds],
      activeObjectId: this.activeObjectId,
      shadingMode: this.shadingMode,
      transformTool: this.transformTool,
      axisConstraint: this.axisConstraint,
      snapEnabled: this.snapEnabled,
      snapStep: this.snapStep,
      multiSelectEnabled: this.multiSelectEnabled,
      studioLightEnabled: this.studioLightEnabled,
      studioLightIntensity: round3(this.studioLightIntensity),
      cameraProjection,
      activeCameraLabel,
      triangleCount: totalTriangles,
      animation: this.animationEngine ? this.animationEngine.getTimelineSummary() : null,
      vfx: this.vfxEngine ? this.vfxEngine.getUiSummary() : null,
      editState: editSummary || {
        workspaceMode: 'object',
        editObjectId: null,
        selectionMode: 'face',
        selectedIndices: [],
        vertexCount: 0,
        edgeCount: 0,
        faceCount: 0,
        shadeSmooth: false,
        selectionCentroid: null
      }
    };
  }
}
