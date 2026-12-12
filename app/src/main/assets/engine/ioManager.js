import * as THREE from 'three';
import { GLTFExporter } from './vendor/GLTFExporter.js';
import { GLTFLoader } from './vendor/GLTFLoader.js';
import { OBJExporter } from './vendor/OBJExporter.js';
import { OBJLoader } from './vendor/OBJLoader.js';
import { STLExporter } from './vendor/STLExporter.js';
import { EditableMesh } from './editableMesh.js';
import { disposeMaterialDeep } from './mod_runtime.js';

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
  const transmission = Number.isFinite(src.transmission) ? src.transmission : 0;
  const ior = Number.isFinite(src.ior) ? src.ior : 1.5;
  const thickness = Number.isFinite(src.thickness) ? src.thickness : 0;
  const attenuationColor = src.attenuationColor ? `#${src.attenuationColor.getHexString().toUpperCase()}` : '#FFFFFF';
  const attenuationDistance = Number.isFinite(src.attenuationDistance) && src.attenuationDistance < 1000
    ? src.attenuationDistance
    : 5.0;
  const clearcoat = Number.isFinite(src.clearcoat) ? src.clearcoat : 0;
  const clearcoatRoughness = Number.isFinite(src.clearcoatRoughness) ? src.clearcoatRoughness : 0.1;
  const sheen = Number.isFinite(src.sheen) ? src.sheen : 0;
  const sheenRoughness = Number.isFinite(src.sheenRoughness) ? src.sheenRoughness : 0.5;
  const sheenColor = src.sheenColor ? `#${src.sheenColor.getHexString().toUpperCase()}` : '#FFFFFF';
  const iridescence = Number.isFinite(src.iridescence) ? src.iridescence : 0;
  const iridescenceIOR = Number.isFinite(src.iridescenceIOR) ? src.iridescenceIOR : 1.3;
  const envMapIntensity = Number.isFinite(src.envMapIntensity) ? src.envMapIntensity : 1.15;
  const doubleSided = src.side === THREE.DoubleSide;

  return {
    baseColor,
    roughness,
    metallic,
    emissiveColor,
    emissiveIntensity,
    opacity,
    transparent,
    transmission,
    ior,
    thickness,
    attenuationColor,
    attenuationDistance,
    clearcoat,
    clearcoatRoughness,
    sheen,
    sheenRoughness,
    sheenColor,
    iridescence,
    iridescenceIOR,
    envMapIntensity,
    doubleSided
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
        const pbrMat = sm.createPhysicalMaterial(rec.meta.material, { forExport: true }).material;
        node = new THREE.Mesh(geom, pbrMat);
        meshCount += 1;
      } else if (rec.object3d.isMesh && rec.object3d.geometry) {
        const geom = rec.object3d.geometry.clone();
        const pbrMat = sm.createPhysicalMaterial(rec.meta.material, { forExport: true }).material;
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
          disposeMaterialDeep(child.material);
        }
      }
    });
  }

  exportPblend(cameraMeta = null, cameraBookmarks = {}, projectScripts = []) {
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
      environment: snap.environment || {
        preset: this.sceneManager.environmentPreset || 'studio_softbox',
        intensity: this.sceneManager.environmentIntensity ?? 1.0
      },
      camera: cameraMeta,
      cameraBookmarks: cameraBookmarks && typeof cameraBookmarks === 'object' ? cameraBookmarks : {},
      objects: snap.objects,
      selectedIds: snap.selectedIds,
      activeObjectId: snap.activeObjectId,
      animation: snap.animation || null,
      vfx: snap.vfx || null,
      physics: snap.physics || null,
      fluid: snap.fluid || null,
      scripts: Array.isArray(projectScripts) ? projectScripts : []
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
      environment: data.environment || null,
      animation: data.animation || null,
      vfx: data.vfx || null,
      physics: data.physics || null,
      fluid: data.fluid || null
    });
    if (data.shadingMode) {
      this.sceneManager.setShadingMode(data.shadingMode);
    }
    return {
      objectCount: this.sceneManager.orderedIds.length,
      camera: data.camera || null,
      cameraBookmarks: data.cameraBookmarks && typeof data.cameraBookmarks === 'object'
        ? data.cameraBookmarks
        : {},
      scripts: Array.isArray(data.scripts) ? data.scripts : []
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

  /**
   * Ingests a pre-parsed, pre-sanitized ImportedScenePackage produced by the
   * Native Kotlin UniversalModelImporter (GLB, glTF, OBJ+MTL, STL, FBX, PLY, DAE, ZIP).
   */
  importNativeModel(pkg = {}) {
    const nodes = Array.isArray(pkg.nodes) ? pkg.nodes : [];
    if (nodes.length === 0) {
      throw new Error('Native model package contains no nodes');
    }

    const texturesMap = (pkg.textures && typeof pkg.textures === 'object') ? pkg.textures : {};
    const sourceBaseName = sanitizeBaseName(pkg.sourceName, 'ImportedModel');
    const sm = this.sceneManager;
    const RAD_TO_DEG = 180 / Math.PI;

    const rootNodes = nodes.filter((n) => !n.parentNodeId);
    const createdIds = [];
    const nodeIdToSceneId = new Map();
    let wrapperGroupId = null;

    // Wrap multi-root imports in a clean parent group for convenient transform gizmo control
    if (rootNodes.length > 1) {
      const grp = sm.addPrimitive({
        type: 'group',
        name: sm.generateUniqueName(sourceBaseName),
        position: { x: 0, y: 0, z: 0 },
        select: false
      });
      wrapperGroupId = grp.id;
      createdIds.push(grp.id);
    }

    let meshCount = 0;
    let highPolyCount = 0;

    for (const node of nodes) {
      const posArr = Array.isArray(node.position) ? node.position : [0, 0, 0];
      const rotArr = Array.isArray(node.rotation) ? node.rotation : [0, 0, 0];
      const sclArr = Array.isArray(node.scale) ? node.scale : [1, 1, 1];
      const transformOpts = {
        position: { x: Number(posArr[0]) || 0, y: Number(posArr[1]) || 0, z: Number(posArr[2]) || 0 },
        rotationDeg: {
          x: (Number(rotArr[0]) || 0) * RAD_TO_DEG,
          y: (Number(rotArr[1]) || 0) * RAD_TO_DEG,
          z: (Number(rotArr[2]) || 0) * RAD_TO_DEG
        },
        scale: { x: Number(sclArr[0]) || 1, y: Number(sclArr[1]) || 1, z: Number(sclArr[2]) || 1 }
      };

      const displayName = sm.generateUniqueName(node.name || sourceBaseName);

      if (!node.mesh) {
        const grp = sm.addPrimitive({
          type: 'group',
          name: displayName,
          ...transformOpts,
          select: false
        });
        nodeIdToSceneId.set(node.nodeId, grp.id);
        createdIds.push(grp.id);
        continue;
      }

      const m = node.mesh;
      const matRaw = m.material || {};
      const resolveTexUri = (texId) => (texId && texturesMap[texId] ? texturesMap[texId].dataUri : null);

      const hasVertexColors = Array.isArray(m.colors) && m.colors.length >= 9;
      const materialParams = {
        baseColor: matRaw.color || '#CCCCCC',
        metallic: matRaw.metalness ?? 0.0,
        roughness: matRaw.roughness ?? 0.55,
        opacity: matRaw.opacity ?? 1.0,
        transparent: Boolean(matRaw.transparent),
        alphaTest: matRaw.alphaTest ?? 0.0,
        doubleSided: Boolean(matRaw.doubleSided),
        unlit: Boolean(matRaw.unlit),
        emissiveColor: matRaw.emissive || '#000000',
        emissiveIntensity: matRaw.emissiveIntensity ?? 0.0,
        transmission: matRaw.transmission ?? 0.0,
        ior: matRaw.ior ?? 1.5,
        thickness: matRaw.thickness ?? 0.0,
        attenuationColor: matRaw.attenuationColor || '#FFFFFF',
        attenuationDistance: matRaw.attenuationDistance > 0 ? matRaw.attenuationDistance : 5.0,
        clearcoat: matRaw.clearcoat ?? 0.0,
        clearcoatRoughness: matRaw.clearcoatRoughness ?? 0.0,
        sheen: matRaw.sheen ?? 0.0,
        sheenRoughness: matRaw.sheenRoughness ?? 0.5,
        sheenColor: matRaw.sheenColor || '#FFFFFF',
        iridescence: matRaw.iridescence ?? 0.0,
        uvRepeat: Array.isArray(matRaw.uvScale) ? matRaw.uvScale : [1, 1],
        uvOffset: Array.isArray(matRaw.uvOffset) ? matRaw.uvOffset : [0, 0],
        uvRotation: Number(matRaw.uvRotation) || 0,
        vertexColors: hasVertexColors,
        mapDataUri: resolveTexUri(matRaw.baseColorTextureId),
        normalMapDataUri: resolveTexUri(matRaw.normalTextureId),
        roughnessMapDataUri: resolveTexUri(matRaw.roughnessTextureId),
        metalnessMapDataUri: resolveTexUri(matRaw.metallicTextureId),
        emissiveMapDataUri: resolveTexUri(matRaw.emissiveTextureId),
        aoMapDataUri: resolveTexUri(matRaw.occlusionTextureId)
      };

      const geom = new THREE.BufferGeometry();
      geom.setAttribute('position', new THREE.Float32BufferAttribute(m.positions || [], 3));
      if (Array.isArray(m.normals) && m.normals.length === (m.positions?.length || 0)) {
        geom.setAttribute('normal', new THREE.Float32BufferAttribute(m.normals, 3));
      }
      if (Array.isArray(m.uvs) && m.uvs.length > 0) {
        geom.setAttribute('uv', new THREE.Float32BufferAttribute(m.uvs, 2));
      }
      if (hasVertexColors) {
        geom.setAttribute('color', new THREE.Float32BufferAttribute(m.colors, 3));
      }
      if (Array.isArray(m.indices) && m.indices.length >= 3) {
        geom.setIndex(m.indices);
      }
      if (!geom.attributes.normal) {
        geom.computeVertexNormals();
      }

      const isReadOnly = Boolean(m.readOnlyRenderMesh) || hasVertexColors;
      let rec;
      if (isReadOnly) {
        if (m.readOnlyRenderMesh) highPolyCount += 1;
        rec = sm.addPrimitive({
          type: 'imported',
          name: displayName,
          readOnlyBufferGeometry: geom,
          readOnlyRenderMesh: Boolean(m.readOnlyRenderMesh),
          material: materialParams,
          shadeSmooth: true,
          ...transformOpts,
          select: false
        });
      } else {
        const editableMesh = EditableMesh.fromBufferGeometry(geom, true);
        geom.dispose();
        rec = sm.addPrimitive({
          type: 'imported',
          name: displayName,
          editableMesh,
          material: materialParams,
          shadeSmooth: true,
          ...transformOpts,
          select: false
        });
      }

      nodeIdToSceneId.set(node.nodeId, rec.id);
      createdIds.push(rec.id);
      meshCount += 1;
    }

    // Wire parent-child hierarchy while preserving local transforms
    for (const node of nodes) {
      const childSceneId = nodeIdToSceneId.get(node.nodeId);
      if (!childSceneId) continue;
      const targetParentId = node.parentNodeId
        ? nodeIdToSceneId.get(node.parentNodeId)
        : wrapperGroupId;
      if (targetParentId && sm.records.has(targetParentId) && sm.records.has(childSceneId)) {
        const childRec = sm.records.get(childSceneId);
        const parentRec = sm.records.get(targetParentId);
        parentRec.object3d.add(childRec.object3d);
        childRec.meta.parentId = targetParentId;
      }
    }

    // Import TRS animation clips into Timeline if present
    let animationTracksImported = 0;
    const animations = Array.isArray(pkg.animations) ? pkg.animations : [];
    if (animations.length > 0 && sm.animationEngine) {
      const fps = sm.animationEngine.fps || 24;
      for (const track of animations) {
        const targetSceneId = nodeIdToSceneId.get(track.targetNodeId);
        if (!targetSceneId || !Array.isArray(track.keyframes)) continue;
        for (const kf of track.keyframes) {
          const frame = Math.max(0, Math.round((Number(kf.time) || 0) * fps));
          const vals = Array.isArray(kf.values) ? kf.values : [];
          if (vals.length < 3) continue;
          const propKey = track.property === 'rotation'
            ? 'rotationDeg'
            : (track.property === 'scale' ? 'scale' : 'position');
          const valueObj = propKey === 'rotationDeg'
            ? { x: vals[0] * RAD_TO_DEG, y: vals[1] * RAD_TO_DEG, z: vals[2] * RAD_TO_DEG }
            : { x: vals[0], y: vals[1], z: vals[2] };
          try {
            sm.animationEngine.setKeyframes(targetSceneId, frame, { [propKey]: valueObj }, 'linear');
          } catch (_) {
            // Skip invalid keyframe gracefully
          }
        }
        animationTracksImported += 1;
      }
    }

    const selectTarget = wrapperGroupId
      ? [wrapperGroupId]
      : (rootNodes.map((n) => nodeIdToSceneId.get(n.nodeId)).filter(Boolean));
    sm.selectObjects(selectTarget.length > 0 ? selectTarget : createdIds.slice(0, 1), false);

    return {
      importedIds: createdIds,
      rootIds: selectTarget,
      meshCount,
      highPolyCount,
      animationTracksImported
    };
  }
}
