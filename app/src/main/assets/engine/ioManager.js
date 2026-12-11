import * as THREE from 'three';
import { GLTFExporter } from './vendor/GLTFExporter.js';
import { GLTFLoader } from './vendor/GLTFLoader.js';
import { OBJExporter } from './vendor/OBJExporter.js';
import { OBJLoader } from './vendor/OBJLoader.js';
import { STLExporter } from './vendor/STLExporter.js';
import { EditableMesh } from './editableMesh.js';

function arrayBufferToBase64(buffer) {
  const bytes = new Uint8Array(buffer);
  const chunkSize = 0x8000;
  let binary = '';
  for (let i = 0; i < bytes.length; i += chunkSize) {
    const slice = bytes.subarray(i, Math.min(i + chunkSize, bytes.length));
    binary += String.fromCharCode.apply(null, slice);
  }
  return btoa(binary);
}

function base64ToArrayBuffer(base64) {
  const binary = atob(base64);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes.buffer;
}

function sanitizeBaseName(filename, fallback = 'Imported') {
  if (!filename || typeof filename !== 'string') return fallback;
  const justName = filename.split(/[\\/]/).pop() || fallback;
  const stripped = justName.replace(/\.[^.]+$/, '').trim();
  return stripped || fallback;
}

function extractMaterialPbrFromThree(mat) {
  const src = Array.isArray(mat) ? mat[0] : mat;
  if (!src) return null;
  const baseColor = src.color ? `#${src.color.getHexString().toUpperCase()}` : '#9AA4B2';
  const roughness = Number.isFinite(src.roughness) ? src.roughness : 0.45;
  const metallic = Number.isFinite(src.metalness) ? src.metalness : 0.1;
  const emissiveColor = src.emissive ? `#${src.emissive.getHexString().toUpperCase()}` : '#000000';
  const emissiveIntensity = Number.isFinite(src.emissiveIntensity) ? src.emissiveIntensity : 0;
  const opacity = Number.isFinite(src.opacity) ? src.opacity : 1;
  const transparent = Boolean(src.transparent) || opacity < 0.99;

  return {
    baseColor,
    roughness,
    metallic,
    emissiveColor,
    emissiveIntensity,
    opacity,
    transparent
  };
}

/**
 * 100% Offline 3D File I/O Manager backed by local GLTFExporter, GLTFLoader,
 * OBJExporter, OBJLoader, STLExporter, and structured .pblend JSON serialization.
 */
export class SceneIOManager {
  constructor(sceneManager) {
    this.sceneManager = sceneManager;
    this.gltfExporter = new GLTFExporter();
    this.gltfLoader = new GLTFLoader();
    this.objExporter = new OBJExporter();
    this.objLoader = new OBJLoader();
    this.stlExporter = new STLExporter();
  }

  _expandFilterSet(rawIds) {
    if (!Array.isArray(rawIds) || rawIds.length === 0) return null;
    const sm = this.sceneManager;
    const result = new Set();
    const queue = rawIds.map((id) => String(id).trim()).filter(Boolean);
    while (queue.length > 0) {
      const id = queue.shift();
      if (!sm.records.has(id) || result.has(id)) continue;
      result.add(id);
      const rec = sm.records.get(id);
      if (rec && (rec.meta.primitiveType === 'group' || rec.meta.primitiveType === 'joint')) {
        for (const candidateId of sm.orderedIds) {
          const child = sm.records.get(candidateId);
          if (child && child.meta.parentId === id && !result.has(candidateId)) {
            queue.push(candidateId);
          }
        }
      }
    }
    return result;
  }

  /**
   * Builds a clean export-only Three.js hierarchy containing user meshes with full PBR materials
   * and user lights, omitting selection outlines, gizmos, and viewport helpers.
   */
  _buildCleanExportRoot(includeLights = true, objectIds = null) {
    const exportRoot = new THREE.Group();
    exportRoot.name = 'MeshForgeScene';

    const filterSet = this._expandFilterSet(objectIds);
    const clonesById = new Map();
    const sm = this.sceneManager;
    let meshCount = 0;

    if (sm.sceneRoot) {
      sm.sceneRoot.updateMatrixWorld(true);
    }

    for (const id of sm.orderedIds) {
      const rec = sm.records.get(id);
      if (!rec) continue;
      if (filterSet) {
        if (!filterSet.has(id)) continue;
      } else if (!rec.meta.visible) {
        continue;
      }

      let node = null;
      if (rec.editableMesh && rec.object3d.isMesh) {
        const geom = rec.editableMesh.toBufferGeometry();
        const pbrMat = sm.createPbrStandardMaterial(rec.meta.material);
        node = new THREE.Mesh(geom, pbrMat);
        meshCount += 1;
      } else if (rec.meta.primitiveType === 'group' || rec.meta.primitiveType === 'joint') {
        node = new THREE.Group();
      } else if (includeLights && rec.lightInstance) {
        if (rec.meta.primitiveType === 'directional_light') {
          node = new THREE.DirectionalLight(rec.meta.light.color, rec.meta.light.intensity);
        } else if (rec.meta.primitiveType === 'point_light') {
          node = new THREE.PointLight(
            rec.meta.light.color,
            rec.meta.light.intensity,
            rec.meta.light.distance,
            rec.meta.light.decay
          );
        }
      }

      if (!node) continue;
      node.name = rec.meta.name;

      const keepParentInExport = rec.meta.parentId && (!filterSet || filterSet.has(rec.meta.parentId));
      if (keepParentInExport) {
        node.position.copy(rec.object3d.position);
        node.rotation.copy(rec.object3d.rotation);
        node.scale.copy(rec.object3d.scale);
      } else {
        rec.object3d.updateWorldMatrix(true, false);
        const worldPos = new THREE.Vector3();
        const worldQuat = new THREE.Quaternion();
        const worldScale = new THREE.Vector3();
        rec.object3d.matrixWorld.decompose(worldPos, worldQuat, worldScale);
        node.position.copy(worldPos);
        node.quaternion.copy(worldQuat);
        node.scale.copy(worldScale);
      }

      clonesById.set(id, {
        node,
        parentId: keepParentInExport ? rec.meta.parentId : null
      });
    }

    for (const { node, parentId } of clonesById.values()) {
      if (parentId && clonesById.has(parentId)) {
        clonesById.get(parentId).node.add(node);
      } else {
        exportRoot.add(node);
      }
    }

    exportRoot.updateMatrixWorld(true);
    return { exportRoot, meshCount };
  }

  _disposeExportRoot(root) {
    root.traverse((child) => {
      if (child.isMesh) {
        if (child.geometry) child.geometry.dispose();
        if (child.material) {
          if (Array.isArray(child.material)) child.material.forEach((m) => m.dispose());
          else child.material.dispose();
        }
      }
    });
  }

  exportPblend(cameraMeta = null, cameraBookmarks = {}) {
    const snap = this.sceneManager.captureFullSnapshot(null);
    const project = {
      format: 'pblend',
      version: 2,
      app: 'MeshForge',
      savedAt: new Date().toISOString(),
      shadingMode: this.sceneManager.shadingMode,
      studioLight: {
        enabled: this.sceneManager.studioLightEnabled,
        intensity: this.sceneManager.studioLightIntensity
      },
      camera: cameraMeta,
      cameraBookmarks: cameraBookmarks && typeof cameraBookmarks === 'object' ? cameraBookmarks : {},
      objects: snap.objects,
      selectedIds: snap.selectedIds,
      activeObjectId: snap.activeObjectId,
      animation: snap.animation || null,
      vfx: snap.vfx || null
    };
    const json = JSON.stringify(project, null, 2);
    return {
      json,
      objectCount: snap.objects.length,
      byteLength: json.length
    };
  }

  loadPblend(rawProject) {
    const data = typeof rawProject === 'string' ? JSON.parse(rawProject) : rawProject;
    if (!data || !Array.isArray(data.objects)) {
      throw new Error('Invalid .pblend project file (missing objects list)');
    }
    this.sceneManager.restoreSnapshot({
      objects: data.objects,
      selectedIds: data.selectedIds || [],
      activeObjectId: data.activeObjectId || null,
      studioLight: data.studioLight || null,
      animation: data.animation || null,
      vfx: data.vfx || null
    });
    if (data.shadingMode) {
      this.sceneManager.setShadingMode(data.shadingMode);
    }
    return {
      objectCount: this.sceneManager.orderedIds.length,
      camera: data.camera || null,
      cameraBookmarks: data.cameraBookmarks && typeof data.cameraBookmarks === 'object'
        ? data.cameraBookmarks
        : {}
    };
  }

  async exportGlb(opts = {}) {
    const objectIds = opts.objectIds || opts.object_ids || null;
    const { exportRoot, meshCount } = this._buildCleanExportRoot(true, objectIds);
    if (meshCount === 0) {
      this._disposeExportRoot(exportRoot);
      throw new Error('No visible mesh objects to export');
    }

    const binary = opts.binary !== false;
    const includeAnimations = opts.includeAnimations !== false;
    const animations = includeAnimations && this.sceneManager.animationEngine
      ? this.sceneManager.animationEngine.buildAnimationClips(opts.clipName || 'MeshForgeAnimation')
      : [];

    try {
      const parsed = await new Promise((resolve, reject) => {
        this.gltfExporter.parse(
          exportRoot,
          (result) => resolve(result),
          (err) => reject(err || new Error('GLTFExporter failed')),
          { binary, onlyVisible: !objectIds, animations }
        );
      });

      if (!binary) {
        const gltfText = typeof parsed === 'string' ? parsed : JSON.stringify(parsed, null, 2);
        const bytes = new TextEncoder().encode(gltfText);
        return {
          gltfText,
          base64: arrayBufferToBase64(bytes.buffer),
          byteLength: bytes.byteLength,
          meshCount,
          animationClipCount: animations.length,
          hasAnimations: animations.length > 0
        };
      }

      const arrayBuffer = parsed instanceof ArrayBuffer
        ? parsed
        : new TextEncoder().encode(JSON.stringify(parsed)).buffer;
      const base64 = arrayBufferToBase64(arrayBuffer);
      return {
        base64,
        byteLength: arrayBuffer.byteLength,
        meshCount,
        animationClipCount: animations.length,
        hasAnimations: animations.length > 0
      };
    } finally {
      this._disposeExportRoot(exportRoot);
    }
  }

  async exportGltf(opts = {}) {
    return this.exportGlb({ ...(opts || {}), binary: false });
  }

  exportObj(opts = {}) {
    const objectIds = opts?.objectIds || opts?.object_ids || null;
    const { exportRoot, meshCount } = this._buildCleanExportRoot(false, objectIds);
    if (meshCount === 0) {
      this._disposeExportRoot(exportRoot);
      throw new Error('No visible mesh objects to export');
    }

    try {
      const objText = this.objExporter.parse(exportRoot);
      return {
        objText,
        byteLength: objText.length,
        meshCount
      };
    } finally {
      this._disposeExportRoot(exportRoot);
    }
  }

  exportStl(opts = {}) {
    const objectIds = opts?.objectIds || opts?.object_ids || null;
    const { exportRoot, meshCount } = this._buildCleanExportRoot(false, objectIds);
    if (meshCount === 0) {
      this._disposeExportRoot(exportRoot);
      throw new Error('No visible mesh objects to export');
    }

    const binary = opts?.binary !== false;
    try {
      const parsed = this.stlExporter.parse(exportRoot, { binary });
      if (binary && parsed && parsed.buffer instanceof ArrayBuffer) {
        const buf = parsed.buffer.slice(parsed.byteOffset, parsed.byteOffset + parsed.byteLength);
        return {
          base64: arrayBufferToBase64(buf),
          byteLength: buf.byteLength,
          meshCount,
          binary: true
        };
      }
      const stlText = String(parsed || '');
      const bytes = new TextEncoder().encode(stlText);
      return {
        stlText,
        base64: arrayBufferToBase64(bytes.buffer),
        byteLength: bytes.byteLength,
        meshCount,
        binary: false
      };
    } finally {
      this._disposeExportRoot(exportRoot);
    }
  }

  async importGltf({ base64 = null, text = null, filename = 'Model.glb' }) {
    let parseInput;
    if (base64) {
      parseInput = base64ToArrayBuffer(base64);
    } else if (text) {
      parseInput = text;
    } else {
      throw new Error('Empty glTF/GLB payload');
    }

    const gltf = await new Promise((resolve, reject) => {
      this.gltfLoader.parse(
        parseInput,
        '',
        (result) => resolve(result),
        (err) => reject(err || new Error('Failed to parse GLB/glTF file'))
      );
    });

    const root = gltf.scene || (gltf.scenes && gltf.scenes[0]);
    if (!root) {
      throw new Error('GLB/glTF contains no scene data');
    }
    return this._ingestLoadedObject(root, sanitizeBaseName(filename, 'ImportedGLTF'));
  }

  importObj({ text = '', filename = 'Model.obj' }) {
    if (!text || !text.trim()) {
      throw new Error('Empty OBJ file');
    }
    const objGroup = this.objLoader.parse(text);
    return this._ingestLoadedObject(objGroup, sanitizeBaseName(filename, 'ImportedOBJ'));
  }

  _ingestLoadedObject(loadedRoot, baseName) {
    loadedRoot.updateMatrixWorld(true);

    const extracted = [];
    loadedRoot.traverse((child) => {
      if (child.isMesh && child.geometry && child.geometry.attributes?.position) {
        const clonedGeom = child.geometry.clone();
        clonedGeom.applyMatrix4(child.matrixWorld);
        extracted.push({
          name: child.name && child.name.trim() ? child.name.trim() : baseName,
          geometry: clonedGeom,
          material: extractMaterialPbrFromThree(child.material)
        });
      }
    });

    if (extracted.length === 0) {
      throw new Error('Imported file contains no polygon meshes');
    }

    // Compute combined bounding box to normalize resting height onto floor grid
    const combinedBox = new THREE.Box3();
    for (const item of extracted) {
      item.geometry.computeBoundingBox();
      if (item.geometry.boundingBox) {
        combinedBox.union(item.geometry.boundingBox);
      }
    }

    const size = new THREE.Vector3();
    const center = new THREE.Vector3();
    combinedBox.getSize(size);
    combinedBox.getCenter(center);

    const maxDim = Math.max(size.x, size.y, size.z, 0.001);
    const scaleFactor = maxDim > 8 ? 3.0 / maxDim : (maxDim < 0.05 ? 1.5 / maxDim : 1.0);

    const createdIds = [];
    let parentGroupId = null;

    if (extracted.length > 1) {
      const grp = this.sceneManager.addPrimitive({
        type: 'group',
        name: this.sceneManager.generateUniqueName(baseName),
        position: { x: 0, y: 0, z: 0 },
        select: false
      });
      parentGroupId = grp.id;
      createdIds.push(grp.id);
    }

    for (const item of extracted) {
      const geom = item.geometry;
      // Re-center geometry horizontally and place bottom at local Y = 0 if single mesh, or centered around group origin
      geom.translate(-center.x, -combinedBox.min.y, -center.z);
      if (Math.abs(scaleFactor - 1.0) > 1e-4) {
        geom.scale(scaleFactor, scaleFactor, scaleFactor);
      }

      // Compute individual part centroid so gizmo pivot sits cleanly in the middle of the mesh
      geom.computeBoundingBox();
      const partCenter = new THREE.Vector3();
      geom.boundingBox.getCenter(partCenter);
      geom.translate(-partCenter.x, -partCenter.y, -partCenter.z);

      const editableMesh = EditableMesh.fromBufferGeometry(geom, false);
      geom.dispose();

      const rec = this.sceneManager.addPrimitive({
        type: 'imported',
        name: this.sceneManager.generateUniqueName(item.name || baseName),
        editableMesh,
        material: item.material || undefined,
        position: { x: partCenter.x, y: partCenter.y, z: partCenter.z },
        select: false
      });

      if (parentGroupId) {
        this.sceneManager.setParent(rec.id, parentGroupId);
      }
      createdIds.push(rec.id);
    }

    const selectTarget = parentGroupId ? [parentGroupId] : createdIds;
    this.sceneManager.selectObjects(selectTarget, false);

    return {
      importedIds: createdIds,
      meshCount: extracted.length
    };
  }
}
