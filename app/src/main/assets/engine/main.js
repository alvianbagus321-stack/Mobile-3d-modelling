import * as THREE from 'three';
import { OrbitControls } from './vendor/OrbitControls.js';
import { TransformControls } from './vendor/TransformControls.js';
import { SceneManager } from './sceneManager.js';
import { EditModeController } from './editModeController.js';
import { SceneIOManager } from './ioManager.js';
import { AxisNavigationGizmo } from './viewcube.js';
import { ModRuntime } from './mod_runtime.js';
import { ViewportVisionInspector } from './visionInspector.js';
import { AnimationEngine } from './animation_engine.js';
import { VfxEngine } from './vfx_engine.js';
import { ParticleSystemManager } from './particle_system.js';
import { ScriptRuntime } from './script_runtime.js';
import { ClothSolver } from './cloth_solver.js';
import { FluidEngine } from './fluid_engine.js';
import { PhysicsEngine } from './physics_engine.js';
import {
  joinObjects,
  csgBoolean,
  bisectMesh,
  separateMesh,
  applyModifierToObject
} from './mesh_ops_cut_merge.js';

const canvas = document.getElementById('webgl-canvas');
const gizmoCanvas = document.getElementById('axis-gizmo-canvas');

const renderer = new THREE.WebGLRenderer({
  canvas,
  antialias: true,
  powerPreference: 'high-performance',
  alpha: true,
  preserveDrawingBuffer: true
});
renderer.setClearColor(0x0b0d11, 1);
renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
renderer.setSize(window.innerWidth, window.innerHeight, false);
renderer.outputColorSpace = THREE.SRGBColorSpace;
renderer.toneMapping = THREE.ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.05;
renderer.shadowMap.enabled = true;
renderer.shadowMap.type = THREE.PCFSoftShadowMap;
if ('transmissionResolutionScale' in renderer) {
  renderer.transmissionResolutionScale = 0.5;
}

const scene = new THREE.Scene();

const aspect = Math.max(window.innerWidth / Math.max(window.innerHeight, 1), 0.1);
const perspCamera = new THREE.PerspectiveCamera(45, aspect, 0.05, 500);
perspCamera.position.set(4.2, 3.2, 4.8);

const orthoFrustum = 6;
const orthoCamera = new THREE.OrthographicCamera(
  (-orthoFrustum * aspect) / 2,
  (orthoFrustum * aspect) / 2,
  orthoFrustum / 2,
  -orthoFrustum / 2,
  -200,
  500
);
orthoCamera.position.copy(perspCamera.position);

let cameraProjection = 'perspective';
let activeCamera = perspCamera;
let activeCameraLabel = 'User Persp';

const orbitControls = new OrbitControls(activeCamera, canvas);
orbitControls.enableDamping = true;
orbitControls.dampingFactor = 0.09;
orbitControls.screenSpacePanning = true;
orbitControls.minDistance = 0.6;
orbitControls.maxDistance = 120;
orbitControls.target.set(0, 0.5, 0);
orbitControls.touches = {
  ONE: THREE.TOUCH.ROTATE,
  TWO: THREE.TOUCH.DOLLY_PAN
};
orbitControls.update();

const transformControls = new TransformControls(activeCamera, canvas);
transformControls.setSize(1.18);
transformControls.visible = false;
scene.add(transformControls);

let cameraAnim = null;

let multiDragAnchorStart = null;
let multiDragFollowers = [];
let pendingDragBeforeSnapshot = null;

let editController = null;

const sceneManager = new SceneManager(scene, renderer, () => {
  syncTransformGizmoAttachment();
});

editController = new EditModeController(sceneManager, scene, transformControls, () => {
  emitSceneStateChanged();
});

const ioManager = new SceneIOManager(sceneManager);

const modRuntime = new ModRuntime({
  scene,
  sceneManager,
  renderer,
  emitEvent: (name, payload) => emitEngineEvent(name, payload),
  executeBusCommand: async (command, payload) => {
    const exec = await executeSingleCommand(command, payload);
    emitSceneStateChanged();
    return exec.result;
  },
  onSceneMutated: () => {
    emitSceneStateChanged();
  }
});

const animationEngine = new AnimationEngine({
  sceneManager,
  getCameraContext: () => ({
    cameraProjection,
    activeCamera,
    perspCamera,
    orthoCamera,
    activeCameraLabel
  }),
  orbitControls,
  applyCameraImmediate: (pos, target, label) => applyCameraImmediate(pos, target, label),
  onCameraFovChanged: () => {
    emitEngineEvent('camera.changed', {
      projection: cameraProjection,
      label: activeCameraLabel
    });
  }
});

const vfxEngine = new VfxEngine({
  scene,
  renderer,
  sceneManager,
  animationEngine
});

const particleSystemManager = new ParticleSystemManager(sceneManager);

const clothSolver = new ClothSolver(sceneManager);
const fluidEngine = new FluidEngine({
  scene,
  sceneManager,
  onSceneMutated: () => emitSceneStateChanged()
});
const physicsEngine = new PhysicsEngine({
  scene,
  sceneManager,
  animationEngine,
  clothSolver,
  fluidEngine,
  emitEvent: (name, payload) => emitEngineEvent(name, payload),
  onSceneMutated: () => emitSceneStateChanged()
});
fluidEngine.attachPhysicsEngine(physicsEngine);

sceneManager.attachEngines(animationEngine, vfxEngine, particleSystemManager, physicsEngine, fluidEngine);

const scriptRuntime = new ScriptRuntime({
  sceneManager,
  particleManager: particleSystemManager,
  physicsEngine,
  fluidEngine,
  clothSolver,
  executeCommand: (cmd, payload) => executeSingleCommand(cmd, payload),
  emitEvent: (name, payload) => emitEngineEvent(name, payload)
});

const visionInspector = new ViewportVisionInspector({
  scene,
  renderer,
  canvas,
  sceneManager,
  editController,
  orbitControls,
  transformControls,
  animationEngine,
  vfxEngine,
  fluidEngine,
  getCameraContext: () => ({
    cameraProjection,
    activeCamera,
    perspCamera,
    orthoCamera,
    activeCameraLabel
  }),
  setCameraProjection: (proj) => setCameraProjection(proj),
  updateOrthoFrustumForDistance: (dist) => updateOrthoFrustumForDistance(dist),
  applyCameraImmediate: (pos, target, label) => applyCameraImmediate(pos, target, label),
  syncTransformGizmoAttachment: () => syncTransformGizmoAttachment()
});

function buildFullUndoSnapshot() {
  return sceneManager.captureFullSnapshot(editController.getEditStateSummary());
}

function captureCameraMeta() {
  return {
    projection: cameraProjection,
    label: activeCameraLabel,
    position: {
      x: Math.round(activeCamera.position.x * 1000) / 1000,
      y: Math.round(activeCamera.position.y * 1000) / 1000,
      z: Math.round(activeCamera.position.z * 1000) / 1000
    },
    target: {
      x: Math.round(orbitControls.target.x * 1000) / 1000,
      y: Math.round(orbitControls.target.y * 1000) / 1000,
      z: Math.round(orbitControls.target.z * 1000) / 1000
    }
  };
}

function restoreCameraMeta(cam) {
  if (!cam) return;
  if (cam.projection === 'orthographic' || cam.projection === 'perspective') {
    setCameraProjection(cam.projection);
  }
  if (cam.position) {
    activeCamera.position.set(
      Number(cam.position.x) || 4.2,
      Number(cam.position.y) || 3.2,
      Number(cam.position.z) || 4.8
    );
  }
  if (cam.target) {
    orbitControls.target.set(
      Number(cam.target.x) || 0,
      Number(cam.target.y) || 0.5,
      Number(cam.target.z) || 0
    );
  }
  if (cam.label) {
    activeCameraLabel = String(cam.label);
  }
  orbitControls.update();
}

function syncTransformGizmoAttachment() {
  document.body.classList.toggle('edit-mode', Boolean(editController && editController.active));

  const constraint = sceneManager.axisConstraint;
  transformControls.showX = constraint === 'all' || constraint === 'x';
  transformControls.showY = constraint === 'all' || constraint === 'y';
  transformControls.showZ = constraint === 'all' || constraint === 'z';

  if (sceneManager.snapEnabled) {
    transformControls.setTranslationSnap(sceneManager.snapStep);
    transformControls.setRotationSnap(THREE.MathUtils.degToRad(15));
    transformControls.setScaleSnap(0.25);
  } else {
    transformControls.setTranslationSnap(null);
    transformControls.setRotationSnap(null);
    transformControls.setScaleSnap(null);
  }

  if (visionInspector && visionInspector.gizmoForcedHidden) {
    transformControls.detach();
    transformControls.visible = false;
    return;
  }

  if (editController && editController.active) {
    editController.syncSelectionPivotAndGizmo();
    return;
  }

  const activeRec = sceneManager.getActiveRecord();
  const shouldAttach =
    sceneManager.transformTool !== 'select' &&
    activeRec &&
    activeRec.object3d.visible &&
    !activeRec.meta.locked;

  if (shouldAttach) {
    transformControls.setMode(sceneManager.transformTool);
    transformControls.attach(activeRec.object3d);
    transformControls.visible = true;
  } else {
    transformControls.detach();
    transformControls.visible = false;
  }
}

let lastTransformSyncTs = 0;

transformControls.addEventListener('dragging-changed', (event) => {
  const isDragging = Boolean(event.value);
  orbitControls.enabled = !isDragging;

  if (editController.active) {
    if (isDragging) {
      pendingDragBeforeSnapshot = buildFullUndoSnapshot();
      editController.beginGizmoDrag();
    } else {
      editController.endGizmoDrag();
      const afterSnapshot = buildFullUndoSnapshot();
      if (pendingDragBeforeSnapshot) {
        emitEngineEvent('history.commitEntry', {
          command: `edit.gizmo.${sceneManager.transformTool}`,
          beforeSnapshot: pendingDragBeforeSnapshot,
          afterSnapshot
        });
        pendingDragBeforeSnapshot = null;
      }
      emitSceneStateChanged();
    }
    return;
  }

  const activeRec = sceneManager.getActiveRecord();
  if (isDragging && activeRec) {
    physicsEngine.onGizmoDragStart(activeRec.id);
    pendingDragBeforeSnapshot = buildFullUndoSnapshot();
    activeRec.object3d.updateMatrixWorld(true);
    multiDragAnchorStart = {
      pos: activeRec.object3d.position.clone(),
      quat: activeRec.object3d.quaternion.clone(),
      scale: activeRec.object3d.scale.clone()
    };
    multiDragFollowers = sceneManager.selectedIds
      .filter((id) => id !== activeRec.id)
      .map((id) => sceneManager.records.get(id))
      .filter((rec) => rec && !rec.meta.locked && rec.object3d.visible)
      .map((rec) => ({
        rec,
        startPos: rec.object3d.position.clone(),
        startQuat: rec.object3d.quaternion.clone(),
        startScale: rec.object3d.scale.clone()
      }));
  } else {
    if (activeRec) {
      physicsEngine.onGizmoDragEnd(activeRec.id);
      if (sceneManager.transformTool === 'scale') {
        physicsEngine.rebuildCollider(activeRec.id);
      }
      fluidEngine.invalidateEffector(activeRec.id);
      fluidEngine.resyncLiquidSourcesAtRest(activeRec.id);
    }
    for (const f of multiDragFollowers) {
      if (sceneManager.transformTool === 'scale') {
        physicsEngine.rebuildCollider(f.rec.id);
      }
      fluidEngine.invalidateEffector(f.rec.id);
      fluidEngine.resyncLiquidSourcesAtRest(f.rec.id);
    }
    multiDragAnchorStart = null;
    multiDragFollowers = [];
    if (pendingDragBeforeSnapshot) {
      emitEngineEvent('history.commitEntry', {
        command: `object.gizmo.${sceneManager.transformTool}`,
        beforeSnapshot: pendingDragBeforeSnapshot,
        afterSnapshot: buildFullUndoSnapshot()
      });
      pendingDragBeforeSnapshot = null;
    }
    emitSceneStateChanged();
  }
});

transformControls.addEventListener('objectChange', () => {
  if (editController.active) {
    editController.updateGizmoDrag();
    const now = performance.now();
    if (now - lastTransformSyncTs > 70) {
      lastTransformSyncTs = now;
      emitSceneStateChanged();
    }
    return;
  }

  const activeRec = sceneManager.getActiveRecord();
  if (activeRec) {
    physicsEngine.onGizmoDragUpdate(activeRec.id);
  }
  if (activeRec && multiDragAnchorStart && multiDragFollowers.length > 0) {
    const deltaPos = activeRec.object3d.position.clone().sub(multiDragAnchorStart.pos);
    const invStartQuat = multiDragAnchorStart.quat.clone().invert();
    const deltaQuat = activeRec.object3d.quaternion.clone().multiply(invStartQuat);
    const scaleRatio = new THREE.Vector3(
      activeRec.object3d.scale.x / (multiDragAnchorStart.scale.x || 1),
      activeRec.object3d.scale.y / (multiDragAnchorStart.scale.y || 1),
      activeRec.object3d.scale.z / (multiDragAnchorStart.scale.z || 1)
    );

    for (const f of multiDragFollowers) {
      if (sceneManager.transformTool === 'translate') {
        f.rec.object3d.position.copy(f.startPos).add(deltaPos);
      } else if (sceneManager.transformTool === 'rotate') {
        f.rec.object3d.quaternion.copy(deltaQuat).multiply(f.startQuat);
      } else if (sceneManager.transformTool === 'scale') {
        f.rec.object3d.scale.set(
          f.startScale.x * scaleRatio.x,
          f.startScale.y * scaleRatio.y,
          f.startScale.z * scaleRatio.z
        );
      }
    }
  }

  const now = performance.now();
  if (now - lastTransformSyncTs > 60) {
    lastTransformSyncTs = now;
    emitSceneStateChanged();
  }
});

const raycaster = new THREE.Raycaster();
const ndcPointer = new THREE.Vector2();
const activePointers = new Set();
let tapCandidate = null;

canvas.addEventListener('pointerdown', (e) => {
  activePointers.add(e.pointerId);
  if (activePointers.size > 1 || transformControls.dragging || transformControls.axis !== null) {
    tapCandidate = null;
    return;
  }
  tapCandidate = {
    pointerId: e.pointerId,
    x: e.clientX,
    y: e.clientY,
    time: performance.now()
  };
});

canvas.addEventListener('pointerup', (e) => {
  activePointers.delete(e.pointerId);
  if (!tapCandidate || tapCandidate.pointerId !== e.pointerId) return;

  const dist = Math.hypot(e.clientX - tapCandidate.x, e.clientY - tapCandidate.y);
  const elapsed = performance.now() - tapCandidate.time;
  tapCandidate = null;

  if (dist > 11 || elapsed > 380 || transformControls.dragging) return;

  const rect = canvas.getBoundingClientRect();

  if (editController.active) {
    const changed = editController.handleViewportTap(
      e.clientX,
      e.clientY,
      rect,
      activeCamera,
      sceneManager.multiSelectEnabled
    );
    if (changed) {
      emitSceneStateChanged();
    }
    return;
  }

  ndcPointer.x = ((e.clientX - rect.left) / rect.width) * 2 - 1;
  ndcPointer.y = -((e.clientY - rect.top) / rect.height) * 2 + 1;

  raycaster.setFromCamera(ndcPointer, activeCamera);
  const hits = raycaster.intersectObjects(sceneManager.getPickableMeshes(), false);

  if (hits.length > 0) {
    const hitId = hits[0].object.userData.objectId;
    if (hitId) {
      sceneManager.selectObjects([hitId], sceneManager.multiSelectEnabled);
      emitSceneStateChanged();
    }
  } else if (!sceneManager.multiSelectEnabled) {
    sceneManager.selectObjects([], false);
    emitSceneStateChanged();
  }
});

canvas.addEventListener('pointercancel', (e) => {
  activePointers.delete(e.pointerId);
  tapCandidate = null;
});

function updateOrthoFrustumForDistance(distance) {
  const currentAspect = Math.max(window.innerWidth / Math.max(window.innerHeight, 1), 0.1);
  const halfHeight = Math.max(0.8, distance * Math.tan(THREE.MathUtils.degToRad(perspCamera.fov / 2)));
  orthoCamera.left = -halfHeight * currentAspect;
  orthoCamera.right = halfHeight * currentAspect;
  orthoCamera.top = halfHeight;
  orthoCamera.bottom = -halfHeight;
  orthoCamera.zoom = 1;
  orthoCamera.updateProjectionMatrix();
}

function setCameraProjection(nextProjection) {
  if (nextProjection !== 'perspective' && nextProjection !== 'orthographic') return;
  if (nextProjection === cameraProjection) return;

  const target = orbitControls.target.clone();
  const prevPos = activeCamera.position.clone();
  const dist = Math.max(1.2, prevPos.distanceTo(target));

  cameraProjection = nextProjection;
  if (cameraProjection === 'orthographic') {
    updateOrthoFrustumForDistance(dist);
    orthoCamera.position.copy(prevPos);
    orthoCamera.up.copy(activeCamera.up);
    orthoCamera.lookAt(target);
    activeCamera = orthoCamera;
    activeCameraLabel = activeCameraLabel.replace('Persp', 'Ortho');
    if (!activeCameraLabel.includes('Ortho')) activeCameraLabel = 'User Ortho';
  } else {
    const effectiveDist = dist / Math.max(orthoCamera.zoom, 0.1);
    const dir = prevPos.clone().sub(target).normalize();
    perspCamera.position.copy(target).addScaledVector(dir, effectiveDist);
    perspCamera.up.copy(activeCamera.up);
    perspCamera.lookAt(target);
    activeCamera = perspCamera;
    activeCameraLabel = activeCameraLabel.replace('Ortho', 'Persp');
    if (!activeCameraLabel.includes('Persp')) activeCameraLabel = 'User Persp';
  }

  orbitControls.object = activeCamera;
  transformControls.camera = activeCamera;
  orbitControls.update();

  emitEngineEvent('camera.changed', {
    projection: cameraProjection,
    label: activeCameraLabel
  });
}

function animateCameraTo(targetPos, targetLookAt, label) {
  cameraAnim = {
    startTime: performance.now(),
    duration: 240,
    fromPos: activeCamera.position.clone(),
    toPos: targetPos.clone(),
    fromTarget: orbitControls.target.clone(),
    toTarget: targetLookAt.clone()
  };
  if (label) {
    activeCameraLabel = label;
    emitEngineEvent('camera.changed', {
      projection: cameraProjection,
      label: activeCameraLabel
    });
  }
}

function applyCameraImmediate(targetPos, targetLookAt, label) {
  cameraAnim = null;
  activeCamera.position.copy(targetPos);
  orbitControls.target.copy(targetLookAt);
  activeCamera.lookAt(targetLookAt);
  if (cameraProjection === 'orthographic') {
    const dist = Math.max(1.2, targetPos.distanceTo(targetLookAt));
    updateOrthoFrustumForDistance(dist);
  }
  orbitControls.update();
  if (label) {
    activeCameraLabel = label;
    emitEngineEvent('camera.changed', {
      projection: cameraProjection,
      label: activeCameraLabel
    });
  }
}

function fitAll(immediate = false) {
  const box = sceneManager.computeAllBounds();
  const center = new THREE.Vector3();
  const size = new THREE.Vector3();
  box.getCenter(center);
  box.getSize(size);

  const maxDim = Math.max(size.x, size.y, size.z, 1.5);
  const dist = maxDim * 2.5;
  const dir = activeCamera.position.clone().sub(orbitControls.target).normalize();
  if (dir.lengthSq() < 0.001) dir.set(1, 0.72, 1.1).normalize();

  const targetPos = center.clone().addScaledVector(dir, dist);
  const suffix = cameraProjection === 'orthographic' ? 'Ortho' : 'Persp';
  const label = `Fit ${suffix}`;
  if (immediate) {
    applyCameraImmediate(targetPos, center, label);
  } else {
    if (cameraProjection === 'orthographic') {
      updateOrthoFrustumForDistance(dist);
    }
    animateCameraTo(targetPos, center, label);
  }
}

function setCameraPreset(preset, immediate = false) {
  if (preset === 'fit_all') {
    fitAll(immediate);
    return;
  }

  const target = orbitControls.target.clone();
  const dist = Math.max(3.5, activeCamera.position.distanceTo(target));
  const suffix = cameraProjection === 'orthographic' ? 'Ortho' : 'Persp';

  let offset = new THREE.Vector3(4.2, 3.2, 4.8);
  let label = `User ${suffix}`;

  switch (preset) {
    case 'front':
      offset = new THREE.Vector3(0, 0, dist);
      label = `Front ${suffix}`;
      break;
    case 'back':
      offset = new THREE.Vector3(0, 0, -dist);
      label = `Back ${suffix}`;
      break;
    case 'right':
      offset = new THREE.Vector3(dist, 0, 0);
      label = `Right ${suffix}`;
      break;
    case 'left':
      offset = new THREE.Vector3(-dist, 0, 0);
      label = `Left ${suffix}`;
      break;
    case 'top':
      offset = new THREE.Vector3(0, dist, 0.001);
      label = `Top ${suffix}`;
      break;
    case 'bottom':
      offset = new THREE.Vector3(0, -dist, 0.001);
      label = `Bottom ${suffix}`;
      break;
    case 'iso':
    case 'isometric':
    default:
      offset = new THREE.Vector3(4.2, 3.2, 4.8);
      label = `Iso ${suffix}`;
      break;
  }

  const nextPos = target.clone().add(offset);
  if (immediate) {
    applyCameraImmediate(nextPos, target, label);
  } else {
    animateCameraTo(nextPos, target, label);
  }
}

function setCameraCustom(payload = {}) {
  const immediate = payload.immediate !== false;
  if (payload.projection === 'perspective' || payload.projection === 'orthographic') {
    setCameraProjection(payload.projection);
  }
  if (payload.preset) {
    setCameraPreset(String(payload.preset).toLowerCase(), immediate);
  }
  if (payload.position || payload.lookAt) {
    const nextPos = payload.position
      ? new THREE.Vector3(
          Number(payload.position.x) || 0,
          Number(payload.position.y) || 0,
          Number(payload.position.z) || 0
        )
      : activeCamera.position.clone();
    const nextLookAt = payload.lookAt
      ? new THREE.Vector3(
          Number(payload.lookAt.x) || 0,
          Number(payload.lookAt.y) || 0,
          Number(payload.lookAt.z) || 0
        )
      : orbitControls.target.clone();
    if (nextPos.distanceToSquared(nextLookAt) < 0.0001) {
      nextPos.add(new THREE.Vector3(0, 0, 2));
    }
    const suffix = cameraProjection === 'orthographic' ? 'Ortho' : 'Persp';
    const label = `Custom ${suffix}`;
    if (immediate) {
      applyCameraImmediate(nextPos, nextLookAt, label);
    } else {
      animateCameraTo(nextPos, nextLookAt, label);
    }
  }
  return captureCameraMeta();
}

function captureViewportScreenshot(payload = {}) {
  const hideGizmo = payload.hideGizmo !== false;
  const prevGizmoVisible = transformControls.visible;
  if (hideGizmo) {
    transformControls.visible = false;
  }

  try {
    orbitControls.update();
    renderer.render(scene, activeCamera);

    const srcW = Math.max(1, canvas.width || window.innerWidth || 1);
    const srcH = Math.max(1, canvas.height || window.innerHeight || 1);
    const requestedMax = Number(payload.maxWidth);
    const maxW = Number.isFinite(requestedMax) && requestedMax >= 256 ? Math.min(1920, requestedMax) : 1024;

    let outW = srcW;
    let outH = srcH;
    let dataUrl;

    if (srcW > maxW) {
      const ratio = maxW / srcW;
      outW = Math.max(1, Math.round(srcW * ratio));
      outH = Math.max(1, Math.round(srcH * ratio));
      const offscreen = document.createElement('canvas');
      offscreen.width = outW;
      offscreen.height = outH;
      const ctx = offscreen.getContext('2d');
      if (ctx) {
        ctx.drawImage(canvas, 0, 0, outW, outH);
        dataUrl = offscreen.toDataURL('image/png');
      } else {
        outW = srcW;
        outH = srcH;
        dataUrl = canvas.toDataURL('image/png');
      }
    } else {
      dataUrl = canvas.toDataURL('image/png');
    }

    const prefix = 'data:image/png;base64,';
    const base64 = dataUrl.startsWith(prefix) ? dataUrl.slice(prefix.length) : dataUrl;
    return {
      base64,
      mimeType: 'image/png',
      width: outW,
      height: outH
    };
  } finally {
    if (hideGizmo) {
      transformControls.visible = prevGizmoVisible;
      renderer.render(scene, activeCamera);
    }
  }
}

function frameSelected() {
  const box = sceneManager.computeSelectionBounds();
  const center = new THREE.Vector3();
  const size = new THREE.Vector3();
  box.getCenter(center);
  box.getSize(size);

  const maxDim = Math.max(size.x, size.y, size.z, 1.2);
  const dist = maxDim * 2.4;
  const dir = activeCamera.position.clone().sub(orbitControls.target).normalize();
  if (dir.lengthSq() < 0.001) dir.set(1, 0.75, 1).normalize();

  if (cameraProjection === 'orthographic') {
    updateOrthoFrustumForDistance(dist);
  }
  animateCameraTo(center.clone().addScaledVector(dir, dist), center, activeCameraLabel);
}

function resetCamera() {
  if (cameraProjection === 'orthographic') {
    setCameraProjection('perspective');
  }
  animateCameraTo(new THREE.Vector3(4.2, 3.2, 4.8), new THREE.Vector3(0, 0.5, 0), 'User Persp');
}

const axisGizmo = new AxisNavigationGizmo(gizmoCanvas, (presetKey) => {
  setCameraPreset(presetKey);
  emitSceneStateChanged();
});

function emitEngineEvent(eventName, payload = {}) {
  if (window.MeshForgeBridge && typeof window.MeshForgeBridge.postEngineEvent === 'function') {
    window.MeshForgeBridge.postEngineEvent(JSON.stringify({ event: eventName, payload }));
  }
}

function emitSceneStateChanged() {
  emitEngineEvent('scene.stateChanged', {
    state: sceneManager.serializeState(
      cameraProjection,
      activeCameraLabel,
      editController.getEditStateSummary()
    )
  });
}

function postCommandResult(requestId, command, ok, result = {}, error = null) {
  if (window.MeshForgeBridge && typeof window.MeshForgeBridge.postCommandResult === 'function') {
    window.MeshForgeBridge.postCommandResult(
      JSON.stringify({ requestId, command, ok, result, error })
    );
  }
}

const UNDOABLE_COMMANDS = new Set([
  'scene.addPrimitive',
  'scene.addLight',
  'scene.setStudioLight',
  'scene.groupSelection',
  'scene.batchExecute',
  'object.setTransform',
  'object.resetTransform',
  'object.rename',
  'object.setVisibility',
  'object.setLocked',
  'object.setColor',
  'object.setShadeSmooth',
  'object.duplicate',
  'object.delete',
  'object.setParent',
  'material.update',
  'environment.configure',
  'light.update',
  'edit.extrude',
  'edit.inset',
  'edit.subdivide',
  'edit.delete',
  'edit.mergeVertices',
  'edit.setShadeSmooth',
  'edit.transformSelection',
  'edit.loopCut',
  'edit.knifeSplit',
  'edit.mergeByDistance',
  'mesh.join',
  'mesh.boolean',
  'mesh.bisect',
  'mesh.separate',
  'mesh.applyModifier',
  'io.importGltf',
  'io.importObj',
  'io.importNativeModel',
  'animation.configureTimeline',
  'animation.setKeyframes',
  'animation.captureCurrentKeyframes',
  'animation.removeKeyframesAtFrame',
  'animation.applyPreset',
  'rig.setupPivot',
  'vfx.createEmitter',
  'vfx.createBeamOrTrail',
  'vfx.triggerScreenFx',
  'vfx.spawnPreset',
  'vfx.updateLayer',
  'vfx.removeLayer',
  'particle.create',
  'particle.update',
  'particle.delete',
  'script.run',
  'physics.configureWorld',
  'physics.setRigidBody',
  'physics.addConstraint',
  'physics.removeConstraint',
  'cloth.setup',
  'fluid.setup',
  'fluid.setRole'
]);

function resolveBatchPlaceholders(value, lastObjectId, stepObjectIds) {
  if (typeof value === 'string') {
    if (value === '$last') {
      return lastObjectId || sceneManager.activeObjectId || value;
    }
    const match = /^\$step:(\d+)$/.exec(value);
    if (match) {
      const idx = Number(match[1]);
      if (idx >= 0 && idx < stepObjectIds.length && stepObjectIds[idx]) {
        return stepObjectIds[idx];
      }
    }
    return value;
  }
  if (Array.isArray(value)) {
    return value.map((item) => resolveBatchPlaceholders(item, lastObjectId, stepObjectIds));
  }
  if (value && typeof value === 'object') {
    const out = {};
    for (const [k, v] of Object.entries(value)) {
      out[k] = resolveBatchPlaceholders(v, lastObjectId, stepObjectIds);
    }
    return out;
  }
  return value;
}

function restoreFullUndoSnapshot(snapshot) {
  if (editController.active) editController.exit(false);
  physicsEngine.setEditModePaused(false);
  sceneManager.restoreSnapshot(snapshot);
  const editMeta = snapshot && snapshot.editState;
  if (editMeta && editMeta.workspaceMode === 'edit' && editMeta.editObjectId) {
    const entered = editController.enter(editMeta.editObjectId);
    if (entered.ok) {
      physicsEngine.setEditModePaused(true);
      if (editMeta.selectionMode) editController.setSelectionMode(editMeta.selectionMode);
      editController.selectIndices(editMeta.selectedIndices || [], false);
    }
  }
  physicsEngine.resyncAllFromScene();
  syncTransformGizmoAttachment();
}

async function executeSingleCommand(command, payload = {}) {
  let result = {};
  let mutated = false;

  switch (command) {
    case 'scene.getState':
      result = { camera: captureCameraMeta() };
      break;
    case 'scene.addPrimitive': {
      if (editController.active) editController.exit(true);
      const rec = sceneManager.addPrimitive(payload);
      result = { objectId: rec.id, name: rec.meta.name };
      mutated = true;
      break;
    }
    case 'scene.addLight': {
      if (editController.active) editController.exit(true);
      const rec = sceneManager.addLight(payload);
      result = { objectId: rec.id, name: rec.meta.name };
      mutated = true;
      break;
    }
    case 'scene.setStudioLight': {
      mutated = sceneManager.setStudioLight(payload.enabled, payload.intensity);
      break;
    }
    case 'scene.groupSelection': {
      if (editController.active) editController.exit(true);
      const grp = sceneManager.groupSelection();
      result = { groupId: grp ? grp.id : null, objectId: grp ? grp.id : null };
      mutated = Boolean(grp);
      break;
    }
    case 'scene.restoreSnapshot': {
      restoreFullUndoSnapshot(payload);
      break;
    }
    case 'material.update': {
      const explicitIds = Array.isArray(payload.ids) && payload.ids.length > 0
        ? payload.ids
        : (Array.isArray(payload.object_ids) && payload.object_ids.length > 0
          ? payload.object_ids
          : (payload.id ? [payload.id] : []));
      const updatedIds = sceneManager.updateMaterials(explicitIds, payload);
      if (updatedIds.length === 0) {
        throw new Error('Select a valid mesh object to edit PBR material');
      }
      mutated = true;
      result = {
        objectId: updatedIds[updatedIds.length - 1],
        objectIds: updatedIds,
        updatedCount: updatedIds.length
      };
      break;
    }
    case 'material.listPresets': {
      const presets = sceneManager.listMaterialPresets(payload.category || 'all');
      result = {
        count: presets.length,
        category: payload.category || 'all',
        presets
      };
      break;
    }
    case 'environment.configure': {
      result = sceneManager.configureEnvironment(payload || {});
      mutated = true;
      break;
    }
    case 'light.update': {
      const targetId = payload.id || sceneManager.activeObjectId;
      mutated = sceneManager.updateLight(targetId, payload);
      if (!mutated) throw new Error('Select a light object to edit lighting parameters');
      result = { objectId: targetId };
      break;
    }
    case 'project.exportPblend': {
      result = ioManager.exportPblend(
        captureCameraMeta(),
        visionInspector.exportBookmarks(),
        scriptRuntime.exportProjectScripts()
      );
      break;
    }
    case 'project.loadPblend': {
      if (editController.active) editController.exit(false);
      const loaded = ioManager.loadPblend(payload.projectJson || payload.project);
      if (loaded.camera) {
        restoreCameraMeta(loaded.camera);
      }
      visionInspector.importBookmarks(loaded.cameraBookmarks || {});
      scriptRuntime.importProjectScripts(loaded.scripts || [], true);
      syncTransformGizmoAttachment();
      result = { objectCount: loaded.objectCount, scriptCount: (loaded.scripts || []).length };
      break;
    }
    case 'io.exportGlb': {
      result = await ioManager.exportGlb(payload || {});
      break;
    }
    case 'io.exportGltf': {
      result = await ioManager.exportGltf(payload || {});
      break;
    }
    case 'io.exportAnimatedGlb': {
      result = await ioManager.exportGlb({ ...(payload || {}), includeAnimations: true });
      break;
    }
    case 'io.exportObj': {
      result = ioManager.exportObj(payload || {});
      break;
    }
    case 'io.exportStl': {
      result = ioManager.exportStl(payload || {});
      break;
    }
    case 'io.importGltf': {
      if (editController.active) editController.exit(true);
      result = await ioManager.importGltf(payload);
      frameSelected();
      mutated = true;
      break;
    }
    case 'io.importObj': {
      if (editController.active) editController.exit(true);
      result = ioManager.importObj(payload);
      frameSelected();
      mutated = true;
      break;
    }
    case 'io.importNativeModel': {
      if (editController.active) editController.exit(true);
      result = ioManager.importNativeModel(payload);
      if (payload.autoFocusCamera !== false) {
        frameSelected();
      }
      mutated = true;
      break;
    }
    case 'workspace.setMode': {
      const mode = payload.mode;
      if (mode === 'edit') {
        const targetId = payload.objectId || sceneManager.activeObjectId;
        const res = editController.enter(targetId);
        if (!res.ok) throw new Error(res.error);
        physicsEngine.setEditModePaused(true);
        if (payload.selectionMode) {
          editController.setSelectionMode(payload.selectionMode);
        }
        syncTransformGizmoAttachment();
      } else {
        const prevEditId = editController.editObjectId;
        editController.exit(true);
        physicsEngine.setEditModePaused(false);
        if (prevEditId) {
          physicsEngine.rebuildCollider(prevEditId);
          fluidEngine.invalidateEffector(prevEditId);
        }
        syncTransformGizmoAttachment();
      }
      break;
    }
    case 'edit.setSelectionMode': {
      editController.setSelectionMode(payload.mode);
      syncTransformGizmoAttachment();
      break;
    }
    case 'edit.selectIndices': {
      const okSel = editController.selectIndices(
        payload.indices || [],
        Boolean(payload.additive),
        payload.mode || null
      );
      if (!okSel) throw new Error('Enter Edit Mode to select elements by index');
      result = { selectedIndices: [...editController.selectedIndices] };
      break;
    }
    case 'edit.selectAll': {
      editController.selectAllOrNone();
      result = { selectedIndices: [...editController.selectedIndices] };
      break;
    }
    case 'edit.selectFacesByNormal': {
      if (!editController.active) throw new Error('Enter Edit Mode to select faces by normal');
      const matched = editController.selectFacesByNormal(
        payload.normal,
        payload.angleThresholdDeg ?? 35,
        payload.space || 'world',
        Boolean(payload.additive)
      );
      result = { selectedIndices: matched };
      break;
    }
    case 'edit.extrude': {
      const res = editController.applyExtrude(payload.distance ?? 0.5);
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.inset': {
      const res = editController.applyInset(payload.thickness ?? 0.25, payload.depth ?? 0);
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.subdivide': {
      const res = editController.applySubdivide();
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.delete': {
      const res = editController.applyDelete();
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.mergeVertices': {
      const res = editController.applyMergeVertices();
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.setShadeSmooth': {
      const res = editController.applyShadeSmooth(payload.smooth);
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.transformSelection': {
      const res = editController.applyTransformSelection(
        payload.deltaPosition,
        payload.deltaRotationDeg,
        payload.scale
      );
      if (!res.ok) throw new Error(res.error);
      mutated = true;
      break;
    }
    case 'edit.setInteractiveTool': {
      const res = editController.setInteractiveTool(payload.tool ?? null, payload);
      if (!res.ok) throw new Error(res.error);
      result = res;
      break;
    }
    case 'edit.previewLoopCut': {
      const res = editController.previewLoopCut(payload);
      if (!res.ok) throw new Error(res.error);
      result = res;
      break;
    }
    case 'edit.loopCut': {
      const res = editController.applyLoopCut(payload);
      if (!res.ok) throw new Error(res.error);
      result = res;
      mutated = true;
      break;
    }
    case 'edit.knifeSplit': {
      const res = editController.applyKnifeSplit(payload);
      if (!res.ok) throw new Error(res.error);
      result = res;
      mutated = true;
      break;
    }
    case 'edit.mergeByDistance': {
      const res = editController.applyMergeByDistance(payload.threshold ?? 0.001);
      if (!res.ok) throw new Error(res.error);
      result = res;
      mutated = Boolean(res.changed);
      break;
    }
    case 'mesh.join': {
      if (editController.active) editController.exit(true);
      const tId = payload.targetId || payload.target_id;
      result = joinObjects(
        sceneManager,
        tId,
        payload.operandIds || payload.operand_ids || [],
        payload.deleteOperands ?? payload.delete_operands ?? true,
        payload.mergeDistanceThreshold ?? payload.merge_distance_threshold ?? null
      );
      if (tId) {
        physicsEngine.rebuildCollider(tId);
        fluidEngine.invalidateEffector(tId);
      }
      mutated = true;
      break;
    }
    case 'mesh.boolean': {
      if (editController.active) editController.exit(true);
      const tId = payload.targetId || payload.target_id;
      result = csgBoolean(
        sceneManager,
        payload.operation,
        tId,
        payload.operandIds || payload.operand_ids || [],
        payload.deleteOperands ?? payload.delete_operands ?? true,
        payload.mergeDistanceThreshold ?? payload.merge_distance_threshold ?? null
      );
      if (tId) {
        physicsEngine.rebuildCollider(tId);
        fluidEngine.invalidateEffector(tId);
      }
      mutated = true;
      break;
    }
    case 'mesh.bisect': {
      if (editController.active) editController.exit(true);
      const objId = payload.objectId || payload.object_id;
      result = bisectMesh(
        sceneManager,
        objId,
        payload
      );
      if (objId) {
        physicsEngine.rebuildCollider(objId);
        fluidEngine.invalidateEffector(objId);
      }
      mutated = true;
      break;
    }
    case 'mesh.separate': {
      result = separateMesh(
        sceneManager,
        payload.objectId || payload.object_id,
        payload,
        editController
      );
      syncTransformGizmoAttachment();
      mutated = true;
      break;
    }
    case 'mesh.applyModifier': {
      if (editController.active) editController.exit(true);
      const objId = payload.objectId || payload.object_id || sceneManager.activeObjectId;
      result = applyModifierToObject(sceneManager, objId, payload || {});
      if (objId) {
        physicsEngine.rebuildCollider(objId);
        fluidEngine.invalidateEffector(objId);
      }
      mutated = true;
      break;
    }
    case 'object.select': {
      if (editController.active) editController.exit(true);
      sceneManager.selectObjects(payload.ids || [], Boolean(payload.toggle));
      break;
    }
    case 'object.setTransform': {
      const targetId = payload.id || sceneManager.activeObjectId;
      mutated = sceneManager.setTransform(
        targetId,
        payload.position,
        payload.rotationDeg,
        payload.scale,
        payload.mode || 'absolute'
      );
      if (!mutated) throw new Error(`Object '${targetId || ''}' not found or locked`);
      result = { objectId: targetId };
      break;
    }
    case 'object.resetTransform': {
      const targetId = payload.id || sceneManager.activeObjectId;
      mutated = sceneManager.resetTransform(targetId);
      result = { objectId: targetId };
      break;
    }
    case 'object.rename': {
      const targetId = payload.id || sceneManager.activeObjectId;
      mutated = sceneManager.renameObject(targetId, payload.name);
      if (!mutated) throw new Error('Rename failed: invalid object ID or empty name');
      result = { objectId: targetId };
      break;
    }
    case 'object.setVisibility': {
      const targetId = payload.id || sceneManager.activeObjectId;
      mutated = sceneManager.setVisibility(targetId, payload.visible);
      if (!mutated) throw new Error(`Object '${targetId || ''}' not found`);
      result = { objectId: targetId };
      break;
    }
    case 'object.setLocked': {
      if (editController.active && editController.editObjectId === payload.id && payload.locked) {
        editController.exit(true);
      }
      mutated = sceneManager.setLocked(payload.id, payload.locked);
      break;
    }
    case 'object.setColor': {
      mutated = sceneManager.setColor(payload.id, payload.color);
      break;
    }
    case 'object.setShadeSmooth': {
      const targetId = payload.id || sceneManager.activeObjectId;
      mutated = sceneManager.setObjectShadeSmooth(targetId, payload.smooth);
      if (editController.active && editController.editObjectId === targetId) {
        editController.rebuildOverlays();
      }
      result = { objectId: targetId };
      break;
    }
    case 'object.duplicate': {
      if (editController.active) editController.exit(true);
      const newIds = sceneManager.duplicateObjects(payload.ids || []);
      result = { ids: newIds, objectId: newIds.length > 0 ? newIds[newIds.length - 1] : null };
      mutated = newIds.length > 0;
      if (!mutated) throw new Error('No valid object IDs found to duplicate');
      break;
    }
    case 'object.delete': {
      if (editController.active) editController.exit(true);
      mutated = sceneManager.deleteObjects(payload.ids || []);
      if (!mutated) throw new Error('No valid object IDs found to delete');
      break;
    }
    case 'object.setParent': {
      const targetId = payload.id || sceneManager.activeObjectId;
      const okParent = sceneManager.setParent(targetId, payload.parentId ?? null);
      if (!okParent) throw new Error('Invalid parent relationship');
      mutated = true;
      result = { objectId: targetId };
      break;
    }
    case 'viewport.setShading': {
      sceneManager.setShadingMode(payload.mode);
      break;
    }
    case 'viewport.setTool': {
      if (['select', 'translate', 'rotate', 'scale'].includes(payload.tool)) {
        sceneManager.transformTool = payload.tool;
        syncTransformGizmoAttachment();
      }
      break;
    }
    case 'viewport.setAxisConstraint': {
      if (['all', 'x', 'y', 'z'].includes(payload.axis)) {
        sceneManager.axisConstraint = payload.axis;
        syncTransformGizmoAttachment();
      }
      break;
    }
    case 'viewport.setSnap': {
      sceneManager.snapEnabled = Boolean(payload.enabled);
      if (Number.isFinite(Number(payload.step)) && Number(payload.step) > 0) {
        sceneManager.snapStep = Number(payload.step);
      }
      syncTransformGizmoAttachment();
      break;
    }
    case 'viewport.setMultiSelect': {
      sceneManager.multiSelectEnabled = Boolean(payload.enabled);
      break;
    }
    case 'viewport.setLayout': {
      document.body.classList.toggle('side-inspector-open', Boolean(payload.sideInspectorOpen));
      document.body.classList.toggle('zen-mode', Boolean(payload.zenMode));
      if (Number.isFinite(Number(payload.rightInsetDp))) {
        document.documentElement.style.setProperty('--gizmo-right', `${Math.max(10, Math.round(Number(payload.rightInsetDp)))}px`);
      } else {
        document.documentElement.style.setProperty('--gizmo-right', payload.sideInspectorOpen ? '368px' : '14px');
      }
      if (Number.isFinite(Number(payload.topInsetDp))) {
        document.documentElement.style.setProperty('--gizmo-top', `${Math.max(52, Math.round(Number(payload.topInsetDp)))}px`);
      }
      break;
    }
    case 'viewport.captureScreenshot': {
      result = visionInspector.captureScreenshot(payload);
      break;
    }
    case 'viewport.captureMultiview': {
      result = visionInspector.captureMultiviewSheet(payload);
      break;
    }
    case 'viewport.captureStoryboard': {
      result = visionInspector.captureStoryboard(payload);
      break;
    }
    case 'viewport.setDisplay': {
      result = visionInspector.setViewportDisplay(payload);
      break;
    }
    case 'scene.analyzeSpatial': {
      result = visionInspector.analyzeSpatialLayout(payload);
      break;
    }
    case 'camera.setPreset': {
      setCameraPreset(payload.preset, Boolean(payload.immediate));
      result = { camera: captureCameraMeta() };
      break;
    }
    case 'camera.setCustom': {
      result = { camera: visionInspector.setCameraAdvanced(payload) };
      break;
    }
    case 'camera.getState': {
      result = visionInspector.getCameraState();
      break;
    }
    case 'camera.bookmarks': {
      result = visionInspector.manageCameraBookmarks(payload);
      break;
    }
    case 'camera.setProjection': {
      setCameraProjection(payload.projection);
      result = { camera: captureCameraMeta() };
      break;
    }
    case 'camera.frameSelected': {
      frameSelected();
      result = { camera: captureCameraMeta() };
      break;
    }
    case 'camera.reset': {
      resetCamera();
      result = { camera: captureCameraMeta() };
      break;
    }
    case 'mod.load': {
      result = await modRuntime.loadMod(payload);
      break;
    }
    case 'mod.unload': {
      result = await modRuntime.unloadMod(payload.id);
      break;
    }
    case 'mod.action': {
      result = await modRuntime.dispatchAction(payload.modId, payload.actionId, payload.params || {});
      break;
    }
    case 'mod.invokeMcpTool': {
      const toolOut = await modRuntime.invokeMcpTool(payload.toolName, payload.arguments || {});
      result = { toolResult: toolOut };
      break;
    }
    case 'mod.applyMaterialPreset': {
      result = modRuntime.applyMaterialPreset(payload.presetId, payload.objectId || null, payload.overrides || {});
      mutated = false;
      break;
    }
    case 'simulation.control': {
      result = { simulation: modRuntime.controlSimulation(payload.action, payload) };
      break;
    }
    case 'animation.configureTimeline': {
      result = { timeline: animationEngine.configureTimeline(payload) };
      if (vfxEngine) vfxEngine.evaluateAtFrame(animationEngine.currentFrame, animationEngine.fps);
      if (fluidEngine && !physicsEngine.playing) {
        fluidEngine.evaluateAtFrame(animationEngine.currentFrame);
      }
      mutated = payload.fps !== undefined || payload.startFrame !== undefined || payload.endFrame !== undefined;
      break;
    }
    case 'animation.setKeyframes': {
      const list = Array.isArray(payload.keyframes) ? payload.keyframes : [];
      result = animationEngine.setKeyframesBatch(list, payload);
      if (vfxEngine) vfxEngine.evaluateAtFrame(animationEngine.currentFrame, animationEngine.fps);
      mutated = true;
      break;
    }
    case 'animation.captureCurrentKeyframes': {
      const targetId = payload.targetId || payload.target_id || sceneManager.activeObjectId;
      result = animationEngine.captureObjectKeyframesAtCurrentFrame(targetId);
      mutated = true;
      break;
    }
    case 'animation.removeKeyframesAtFrame': {
      const targetId = payload.targetId || payload.target_id || sceneManager.activeObjectId;
      const frame = payload.frame ?? animationEngine.currentFrame;
      const removed = animationEngine.removeKeyframesAtFrame(targetId, frame);
      result = { removed, frame };
      mutated = removed > 0;
      break;
    }
    case 'animation.applyPreset': {
      result = animationEngine.applyMotionPreset(payload);
      if (vfxEngine) vfxEngine.evaluateAtFrame(animationEngine.currentFrame, animationEngine.fps);
      mutated = true;
      break;
    }
    case 'rig.setupPivot': {
      const mode = String(payload.mode || 'set_pivot').toLowerCase();
      if (mode === 'create_joint') {
        result = animationEngine.createJoint(payload);
      } else {
        const targetId = payload.object_id || payload.objectId || sceneManager.activeObjectId;
        result = animationEngine.setPivot(targetId, payload.pivot ?? 'bottom_center');
        if (targetId && physicsEngine) physicsEngine.rebuildCollider(targetId);
        if (targetId && fluidEngine) fluidEngine.invalidateEffector(targetId);
      }
      mutated = true;
      break;
    }
    case 'vfx.createEmitter': {
      result = vfxEngine.createEmitter(payload);
      mutated = true;
      break;
    }
    case 'vfx.createBeamOrTrail': {
      result = vfxEngine.createBeamOrTrail(payload);
      mutated = true;
      break;
    }
    case 'vfx.triggerScreenFx': {
      result = vfxEngine.triggerCameraAndScreenFx(payload);
      mutated = true;
      break;
    }
    case 'vfx.spawnPreset': {
      result = vfxEngine.spawnPreset(payload);
      mutated = true;
      break;
    }
    case 'vfx.updateLayer': {
      const ok = vfxEngine.updateLayer(payload.id, payload);
      if (!ok) throw new Error(`VFX layer '${payload.id || ''}' not found`);
      result = { id: payload.id };
      mutated = true;
      break;
    }
    case 'vfx.removeLayer': {
      const ok = vfxEngine.removeVfx(payload.id);
      if (!ok) throw new Error(`VFX layer '${payload.id || ''}' not found`);
      result = { removedId: payload.id };
      mutated = true;
      break;
    }
    case 'particle.create': {
      if (editController.active) editController.exit(true);
      const rawCfg = payload.config || payload.particle || {};
      const cfgWithPreset = payload.preset ? { ...rawCfg, preset: payload.preset } : rawCfg;
      const rec = sceneManager.addPrimitive({
        type: 'particle_emitter',
        name: payload.name || undefined,
        position: payload.position || undefined,
        rotationDeg: payload.rotationDeg || payload.rotation || undefined,
        scale: payload.scale || undefined,
        particle: cfgWithPreset,
        select: payload.select !== false
      });
      if (payload.parentId && sceneManager.records.has(payload.parentId)) {
        sceneManager.setParent(rec.id, payload.parentId);
      }
      result = {
        emitterId: rec.id,
        objectId: rec.id,
        name: rec.meta.name,
        config: rec.meta.particle
      };
      mutated = true;
      break;
    }
    case 'particle.update': {
      const targetId = payload.emitterId || payload.id || sceneManager.activeObjectId;
      const patch = payload.config || payload.particle || payload;
      const updated = sceneManager.updateParticleEmitter(targetId, patch);
      if (!updated) throw new Error(`Particle emitter '${targetId || ''}' not found`);
      if (payload.name) {
        sceneManager.renameObject(targetId, payload.name);
      }
      if (payload.position || payload.rotationDeg || payload.scale) {
        sceneManager.setTransform(targetId, payload.position, payload.rotationDeg, payload.scale, 'absolute');
      }
      if (payload.parentId !== undefined) {
        sceneManager.setParent(targetId, payload.parentId || null);
      }
      result = {
        emitterId: targetId,
        objectId: targetId,
        config: updated
      };
      mutated = true;
      break;
    }
    case 'particle.triggerBurst': {
      const targetId = payload.emitterId || payload.id || sceneManager.activeObjectId;
      const spawned = particleSystemManager.triggerBurst(targetId, payload.count);
      if (spawned === 0 && !particleSystemManager.getEmitter(targetId)) {
        throw new Error(`Particle emitter '${targetId || ''}' not found`);
      }
      result = { emitterId: targetId, spawned };
      break;
    }
    case 'particle.reset': {
      const targetId = payload.emitterId || payload.id || sceneManager.activeObjectId;
      const ok = particleSystemManager.resetEmitter(targetId);
      if (!ok) throw new Error(`Particle emitter '${targetId || ''}' not found`);
      result = { emitterId: targetId, reset: true };
      break;
    }
    case 'particle.delete': {
      const targetId = payload.emitterId || payload.id || sceneManager.activeObjectId;
      const ok = sceneManager.deleteObjects([targetId]);
      if (!ok) throw new Error(`Particle emitter '${targetId || ''}' not found`);
      result = { deletedId: targetId };
      mutated = true;
      break;
    }
    case 'script.run': {
      if (editController.active) editController.exit(true);
      result = scriptRuntime.runScript({
        code: payload.code || '',
        scriptId: payload.scriptId || payload.script_id || 'default_script',
        name: payload.name || null,
        replacePrevious: payload.replacePrevious ?? payload.replace_previous ?? true,
        saveToProject: Boolean(payload.saveToProject ?? payload.save_to_project ?? false),
        autoRunOnLoad: Boolean(payload.autoRunOnLoad ?? payload.auto_run_on_load ?? false)
      });
      mutated = result.ok && (result.createdObjectIds.length > 0 || result.createdEmitterIds.length > 0);
      break;
    }
    case 'script.stop': {
      const targetId = payload.scriptId || payload.script_id || 'default_script';
      const removeObjs = payload.removeCreatedObjects ?? payload.remove_objects ?? true;
      result = scriptRuntime.stopScript(targetId, Boolean(removeObjs));
      mutated = result.removedCount > 0;
      break;
    }
    case 'script.stopAll': {
      const removeObjs = payload.removeCreatedObjects ?? payload.remove_objects ?? true;
      result = scriptRuntime.stopAll(Boolean(removeObjs));
      mutated = result.removedCount > 0;
      break;
    }
    case 'script.listActive': {
      result = scriptRuntime.getStatusSummary();
      break;
    }
    case 'script.saveProject': {
      const saved = scriptRuntime.saveProjectScript({
        scriptId: payload.scriptId || payload.script_id,
        name: payload.name,
        code: payload.code,
        autoRunOnLoad: Boolean(payload.autoRunOnLoad ?? payload.auto_run_on_load ?? false)
      });
      result = { saved, projectScripts: scriptRuntime.exportProjectScripts() };
      break;
    }
    case 'script.deleteProject': {
      const removed = scriptRuntime.deleteProjectScript(payload.scriptId || payload.script_id);
      result = { removed, projectScripts: scriptRuntime.exportProjectScripts() };
      break;
    }
    case 'physics.configureWorld': {
      result = physicsEngine.configureWorld(payload || {});
      mutated = !['play', 'pause', 'toggle', 'step', 'reset'].includes(String(payload?.action || '').toLowerCase());
      break;
    }
    case 'physics.setRigidBody': {
      const targetId = payload.objectId || payload.object_id || sceneManager.activeObjectId;
      result = physicsEngine.setRigidBody(targetId, payload || {});
      mutated = true;
      break;
    }
    case 'physics.addConstraint': {
      result = physicsEngine.addConstraint(payload || {});
      mutated = true;
      break;
    }
    case 'physics.removeConstraint': {
      const cid = payload.constraintId || payload.constraint_id || payload.id;
      const removed = physicsEngine.removeConstraint(cid);
      result = { ok: removed, constraint_id: cid };
      mutated = removed;
      break;
    }
    case 'physics.applyForce': {
      result = physicsEngine.applyForceCommand(payload || {});
      mutated = String(payload?.mode || '').toLowerCase() === 'create_force_field';
      break;
    }
    case 'cloth.setup': {
      const targetId = payload.objectId || payload.object_id || sceneManager.activeObjectId;
      result = clothSolver.setupCloth(targetId, payload || {});
      mutated = true;
      break;
    }
    case 'fluid.setup': {
      if (editController.active) editController.exit(true);
      result = fluidEngine.handleSetupCommand(payload || {});
      mutated = true;
      break;
    }
    case 'fluid.setRole': {
      const targetId = payload.objectId || payload.object_id || sceneManager.activeObjectId;
      result = fluidEngine.setObjectFluidRole(targetId, payload.role || 'none', payload || {});
      mutated = true;
      break;
    }
    case 'physics.bakeAndFluid': {
      if (editController.active) editController.exit(true);
      result = physicsEngine.bakePhysicsAndFluid(payload || {});
      mutated = true;
      break;
    }
    case 'physics.query': {
      const qType = String(payload.queryType || payload.query_type || 'diagnose').toLowerCase();
      if (qType === 'raycast') {
        result = physicsEngine.raycast(payload.origin, payload.direction, payload.maxDistance ?? payload.max_distance ?? 100);
      } else if (qType === 'body_telemetry') {
        const targetId = payload.objectId || payload.object_id || sceneManager.activeObjectId;
        result = physicsEngine.getBodyTelemetry(targetId);
      } else if (qType === 'world_status') {
        result = { ok: true, ...physicsEngine.getWorldSummary() };
      } else {
        result = physicsEngine.diagnosePhysicsScene();
      }
      break;
    }
    default:
      throw new Error(`Unsupported command: ${command}`);
  }

  return { result, mutated };
}

async function handleBusCommand(envelope) {
  const { requestId, command, payload = {} } = envelope;
  const shouldRecordUndo = UNDOABLE_COMMANDS.has(command);
  const beforeSnapshot = shouldRecordUndo ? buildFullUndoSnapshot() : null;

  try {
    let result = {};
    let mutated = false;

    if (command === 'scene.batchExecute') {
      const steps = Array.isArray(payload.commands) ? payload.commands : [];
      if (steps.length === 0) {
        throw new Error('scene.batchExecute requires a non-empty commands array');
      }
      let lastObjectId = sceneManager.activeObjectId || null;
      const stepObjectIds = [];
      const stepSummaries = [];

      try {
        for (let i = 0; i < steps.length; i++) {
          const step = steps[i];
          if (!step || typeof step.command !== 'string') {
            throw new Error(`Invalid command entry at batch index ${i}`);
          }
          if (step.command === 'scene.batchExecute') {
            throw new Error(`Nested scene.batchExecute is not allowed (index ${i})`);
          }
          const resolvedPayload = resolveBatchPlaceholders(
            step.payload || {},
            lastObjectId,
            stepObjectIds
          );
          const exec = await executeSingleCommand(step.command, resolvedPayload);
          if (exec.mutated) mutated = true;

          const producedId =
            (exec.result && exec.result.objectId) ||
            (exec.result && Array.isArray(exec.result.ids) && exec.result.ids.length > 0
              ? exec.result.ids[exec.result.ids.length - 1]
              : null);
          if (producedId) {
            lastObjectId = producedId;
          }
          stepObjectIds.push(producedId || lastObjectId);
          stepSummaries.push({
            index: i,
            command: step.command,
            objectId: producedId || null
          });
        }
      } catch (batchErr) {
        if (beforeSnapshot) {
          restoreFullUndoSnapshot(beforeSnapshot);
        }
        throw new Error(
          `Batch failed and rolled back: ${batchErr && batchErr.message ? batchErr.message : String(batchErr)}`
        );
      }

      result = {
        executedCount: steps.length,
        lastObjectId: lastObjectId || '',
        steps: stepSummaries
      };
    } else {
      const exec = await executeSingleCommand(command, payload);
      result = exec.result;
      mutated = exec.mutated;
    }

    if (shouldRecordUndo && mutated && beforeSnapshot) {
      result.undoEntry = {
        command,
        beforeSnapshot,
        afterSnapshot: buildFullUndoSnapshot()
      };
    }

    result.state = sceneManager.serializeState(
      cameraProjection,
      activeCameraLabel,
      editController.getEditStateSummary()
    );
    postCommandResult(requestId, command, true, result, null);
  } catch (err) {
    postCommandResult(
      requestId,
      command,
      false,
      {
        state: sceneManager.serializeState(
          cameraProjection,
          activeCameraLabel,
          editController.getEditStateSummary()
        )
      },
      err && err.message ? err.message : String(err)
    );
  }
}

window.__meshforgeDispatchBase64 = (base64Payload) => {
  try {
    const binary = atob(base64Payload);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i++) {
      bytes[i] = binary.charCodeAt(i);
    }
    const decoded = new TextDecoder('utf-8').decode(bytes);
    const envelope = JSON.parse(decoded);
    handleBusCommand(envelope);
  } catch (err) {
    emitEngineEvent('engine.error', {
      message: err && err.message ? err.message : 'Failed to decode command envelope'
    });
  }
};

function handleResize() {
  const width = Math.max(window.innerWidth, 1);
  const height = Math.max(window.innerHeight, 1);
  const nextAspect = width / height;

  perspCamera.aspect = nextAspect;
  perspCamera.updateProjectionMatrix();

  const currentHalfH = (orthoCamera.top - orthoCamera.bottom) / 2 || 3;
  orthoCamera.left = -currentHalfH * nextAspect;
  orthoCamera.right = currentHalfH * nextAspect;
  orthoCamera.updateProjectionMatrix();

  renderer.setSize(width, height, false);
  axisGizmo.resize();
}

window.addEventListener('resize', handleResize);
window.addEventListener('orientationchange', () => {
  setTimeout(handleResize, 80);
  setTimeout(handleResize, 220);
});
if (typeof ResizeObserver !== 'undefined') {
  const viewportResizeObserver = new ResizeObserver(() => handleResize());
  viewportResizeObserver.observe(document.documentElement);
}

let lastFrameTimeMs = performance.now();
let fpsAccumulatorMs = 0;
let fpsFrameCount = 0;
let lastAnimTickEmitMs = 0;

function animate(now) {
  requestAnimationFrame(animate);

  const rawDt = Math.max(0.001, (now - lastFrameTimeMs) / 1000);
  lastFrameTimeMs = now;

  if (cameraAnim) {
    const t = Math.min((now - cameraAnim.startTime) / cameraAnim.duration, 1);
    const ease = 1 - Math.pow(1 - t, 3);
    activeCamera.position.lerpVectors(cameraAnim.fromPos, cameraAnim.toPos, ease);
    orbitControls.target.lerpVectors(cameraAnim.fromTarget, cameraAnim.toTarget, ease);
    if (t >= 1) {
      cameraAnim = null;
    }
  }

  const wasPlaying = animationEngine.playing;
  const animAdvanced = animationEngine.advancePlayback(rawDt);
  vfxEngine.evaluateAtFrame(animationEngine.currentFrame, animationEngine.fps);
  if (animAdvanced && !physicsEngine.playing && fluidEngine.hasBakedCache()) {
    fluidEngine.evaluateAtFrame(animationEngine.currentFrame);
  }

  if (animAdvanced || (wasPlaying && !animationEngine.playing)) {
    if (!animationEngine.playing || now - lastAnimTickEmitMs >= 66) {
      lastAnimTickEmitMs = now;
      emitEngineEvent('animation.tick', animationEngine.getTimelineSummary());
    }
  }

  physicsEngine.tick(rawDt);
  modRuntime.tick(rawDt);
  scriptRuntime.tick(rawDt);
  particleSystemManager.update(rawDt);
  sceneManager.updateAnimatedMaterials(rawDt, now * 0.001);

  orbitControls.update();
  vfxEngine.renderScene(scene, activeCamera, orbitControls.target);
  axisGizmo.render(activeCamera);

  fpsFrameCount++;
  fpsAccumulatorMs += rawDt * 1000;
  if (fpsAccumulatorMs >= 500) {
    const fps = Math.round((fpsFrameCount * 1000) / Math.max(fpsAccumulatorMs, 1));
    fpsFrameCount = 0;
    fpsAccumulatorMs = 0;
    const topo = sceneManager.computeSceneTopologyStats();
    emitEngineEvent('perf.metrics', {
      fps,
      vertices: topo.vertices,
      edges: topo.edges,
      faces: topo.faces,
      drawCalls: renderer.info?.render?.calls || 0,
      activeMods: modRuntime.getActiveModCount(),
      geometries: renderer.info?.memory?.geometries || 0,
      textures: renderer.info?.memory?.textures || 0
    });
  }
}

sceneManager.addPrimitive({
  type: 'cube',
  name: 'Cube',
  segmentsA: 1,
  segmentsB: 1,
  color: '#8FA3B8',
  position: { x: 0, y: 0.5, z: 0 },
  select: true
});

requestAnimationFrame(animate);

emitEngineEvent('engine.ready', {
  state: sceneManager.serializeState(
    cameraProjection,
    activeCameraLabel,
    editController.getEditStateSummary()
  )
});
