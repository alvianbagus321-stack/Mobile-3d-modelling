import * as THREE from 'three';

function round3(n) {
  return Math.round((Number(n) || 0) * 1000) / 1000;
}

function clamp(val, min, max, fallback) {
  const n = Number(val);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function parseVec3(input) {
  if (!input) return null;
  if (Array.isArray(input) && input.length >= 3) {
    return new THREE.Vector3(
      Number(input[0]) || 0,
      Number(input[1]) || 0,
      Number(input[2]) || 0
    );
  }
  if (typeof input === 'object') {
    return new THREE.Vector3(
      Number(input.x) || 0,
      Number(input.y) || 0,
      Number(input.z) || 0
    );
  }
  return null;
}

function vec3ToObj(v) {
  return { x: round3(v.x), y: round3(v.y), z: round3(v.z) };
}

const PRESET_DIRECTIONS = {
  front: new THREE.Vector3(0, 0, 1),
  back: new THREE.Vector3(0, 0, -1),
  right: new THREE.Vector3(1, 0, 0),
  left: new THREE.Vector3(-1, 0, 0),
  top: new THREE.Vector3(0, 1, 0.0005).normalize(),
  bottom: new THREE.Vector3(0, -1, 0.0005).normalize(),
  iso: new THREE.Vector3(1, 0.76, 1.14).normalize(),
  isometric: new THREE.Vector3(1, 0.76, 1.14).normalize()
};

const VALID_MULTIVIEW_PRESETS = ['front', 'back', 'left', 'right', 'top', 'bottom', 'isometric'];

function normalizePresetName(raw) {
  const s = String(raw || '').trim().toLowerCase();
  if (s === 'iso') return 'isometric';
  return s;
}

function presetDisplayTitle(preset, isOrtho) {
  const norm = normalizePresetName(preset);
  const name = norm ? norm.toUpperCase() : 'VIEW';
  if (norm === 'isometric') return isOrtho ? 'ISOMETRIC (ORTHO)' : 'ISOMETRIC';
  return isOrtho ? `${name} (ORTHO)` : `${name} (PERSP)`;
}

function drawPillBadge(ctx, text, x, y, opts = {}) {
  const fontSize = opts.fontSize || 12;
  const padX = opts.padX || 7;
  const padY = opts.padY || 4;
  const bg = opts.bg || 'rgba(15, 23, 42, 0.84)';
  const border = opts.border || 'rgba(148, 163, 184, 0.55)';
  const fg = opts.fg || '#F8FAFC';
  const alignCenter = Boolean(opts.alignCenter);

  ctx.save();
  ctx.font = `600 ${fontSize}px system-ui, -apple-system, sans-serif`;
  const metrics = ctx.measureText(text);
  const w = Math.ceil(metrics.width) + padX * 2;
  const h = fontSize + padY * 2;
  const bx = alignCenter ? Math.round(x - w / 2) : Math.round(x);
  const by = alignCenter ? Math.round(y - h / 2) : Math.round(y);

  ctx.fillStyle = bg;
  ctx.strokeStyle = border;
  ctx.lineWidth = 1;
  ctx.beginPath();
  if (typeof ctx.roundRect === 'function') {
    ctx.roundRect(bx, by, w, h, 4);
  } else {
    ctx.rect(bx, by, w, h);
  }
  ctx.fill();
  ctx.stroke();

  ctx.fillStyle = fg;
  ctx.textBaseline = 'middle';
  ctx.textAlign = 'left';
  ctx.fillText(text, bx + padX, by + h / 2 + 0.5);
  ctx.restore();
}

/**
 * Vision, Camera, Multiview Sheet, Viewport Display, Camera Bookmarks,
 * and Spatial Layout Inspection engine for MeshForge MCP Server.
 */
export class ViewportVisionInspector {
  constructor(deps) {
    this.scene = deps.scene;
    this.renderer = deps.renderer;
    this.canvas = deps.canvas;
    this.sceneManager = deps.sceneManager;
    this.editController = deps.editController;
    this.orbitControls = deps.orbitControls;
    this.transformControls = deps.transformControls;
    this.animationEngine = deps.animationEngine || null;
    this.vfxEngine = deps.vfxEngine || null;
    this.fluidEngine = deps.fluidEngine || null;
    this.getCameraContext = deps.getCameraContext;
    this.setCameraProjection = deps.setCameraProjection;
    this.updateOrthoFrustumForDistance = deps.updateOrthoFrustumForDistance;
    this.applyCameraImmediate = deps.applyCameraImmediate;
    this.syncTransformGizmoAttachment = deps.syncTransformGizmoAttachment;

    // Display state flags
    this.showGrid = true;
    this.showAxes = true;
    this.showGizmo = true;
    this.normalsModeActive = false;
    this.wireframeOverlayActive = false;
    this.isolatedIds = [];
    this._isolationSavedVisibility = null;

    // Disposable diagnostic materials
    this._normalsSavedMaterials = new Map();
    this._sharedNormalMat = null;
    this._sharedWireOverlayMat = null;

    // Camera bookmarks (persisted inside .pblend)
    this.bookmarks = new Map();
  }

  get gizmoForcedHidden() {
    return !this.showGizmo;
  }

  _getAidsGroups() {
    const ud = this.sceneManager.aidsRoot?.userData || {};
    return {
      gridGroup: ud.gridGroup || null,
      axesGroup: ud.axesGroup || null
    };
  }

  _getActiveCameraMeta() {
    const ctx = this.getCameraContext();
    const cam = ctx.activeCamera;
    const width = Math.max(1, this.canvas.clientWidth || window.innerWidth || 1);
    const height = Math.max(1, this.canvas.clientHeight || window.innerHeight || 1);
    return {
      position: vec3ToObj(cam.position),
      look_at: vec3ToObj(this.orbitControls.target),
      projection: ctx.cameraProjection,
      fov: round3(ctx.perspCamera.fov),
      label: ctx.activeCameraLabel,
      viewport: { width, height }
    };
  }

  getCameraState() {
    const ctx = this.getCameraContext();
    const cam = ctx.activeCamera;
    cam.updateMatrixWorld(true);
    cam.updateProjectionMatrix();

    const frustum = new THREE.Frustum();
    const projScreenMatrix = new THREE.Matrix4().multiplyMatrices(
      cam.projectionMatrix,
      cam.matrixWorldInverse
    );
    frustum.setFromProjectionMatrix(projScreenMatrix);

    const visibleObjectIds = [];
    for (const id of this.sceneManager.orderedIds) {
      const rec = this.sceneManager.records.get(id);
      if (!rec || !rec.object3d.visible) continue;
      const box = this.sceneManager.computeRecordWorldBox(rec);
      if (box && frustum.intersectsBox(box)) {
        visibleObjectIds.push(id);
      }
    }

    return {
      ...this._getActiveCameraMeta(),
      visible_object_ids: visibleObjectIds
    };
  }

  /**
   * Computes camera distance & ortho halfHeight to frame a Box3 cleanly
   * along a given unit direction with a padding multiplier (default 1.3).
   */
  _computeFitParamsForBox(box, directionUnit, aspect, padding = 1.3, isOrtho = false) {
    const ctx = this.getCameraContext();
    const center = new THREE.Vector3();
    const size = new THREE.Vector3();
    box.getCenter(center);
    box.getSize(size);

    const safePadding = clamp(padding, 1.0, 4.0, 1.3);
    const sphere = new THREE.Sphere();
    box.getBoundingSphere(sphere);
    const radius = Math.max(sphere.radius, 0.35);

    // Project box extents onto camera right/up basis for tighter framing on non-cubic objects
    const worldUp = Math.abs(directionUnit.y) > 0.96
      ? new THREE.Vector3(0, 0, -1)
      : new THREE.Vector3(0, 1, 0);
    const camRight = new THREE.Vector3().crossVectors(worldUp, directionUnit).normalize();
    const camUp = new THREE.Vector3().crossVectors(directionUnit, camRight).normalize();

    const projWidth =
      Math.abs(camRight.x) * size.x +
      Math.abs(camRight.y) * size.y +
      Math.abs(camRight.z) * size.z;
    const projHeight =
      Math.abs(camUp.x) * size.x +
      Math.abs(camUp.y) * size.y +
      Math.abs(camUp.z) * size.z;
    const projDepth =
      Math.abs(directionUnit.x) * size.x +
      Math.abs(directionUnit.y) * size.y +
      Math.abs(directionUnit.z) * size.z;

    const halfW = Math.max(projWidth * 0.5, 0.35) * safePadding;
    const halfH = Math.max(projHeight * 0.5, 0.35) * safePadding;
    const safeAspect = Math.max(aspect || 1, 0.1);

    if (isOrtho) {
      const orthoHalfH = Math.max(halfH, halfW / safeAspect);
      const dist = Math.max(radius * 3.0, projDepth * 2.0 + 4.0);
      return { center, distance: dist, orthoHalfHeight: orthoHalfH };
    }

    const vFovRad = THREE.MathUtils.degToRad(ctx.perspCamera.fov);
    const hFovRad = 2 * Math.atan(Math.tan(vFovRad / 2) * safeAspect);
    const distV = halfH / Math.max(Math.tan(vFovRad / 2), 0.05);
    const distH = halfW / Math.max(Math.tan(hFovRad / 2), 0.05);
    const distance = Math.max(distV, distH) + projDepth * 0.52;
    return {
      center,
      distance: Math.max(distance, 1.0),
      orthoHalfHeight: Math.max(halfH, halfW / safeAspect)
    };
  }

  _applyOrthoHalfHeight(halfHeight, aspect) {
    const ctx = this.getCameraContext();
    const safeAspect = Math.max(aspect || 1, 0.1);
    const h = Math.max(0.25, halfHeight);
    ctx.orthoCamera.left = -h * safeAspect;
    ctx.orthoCamera.right = h * safeAspect;
    ctx.orthoCamera.top = h;
    ctx.orthoCamera.bottom = -h;
    ctx.orthoCamera.zoom = 1;
    ctx.orthoCamera.updateProjectionMatrix();
  }

  setCameraAdvanced(payload = {}) {
    const ctx = this.getCameraContext();
    const viewportW = Math.max(1, this.canvas.clientWidth || window.innerWidth || 1);
    const viewportH = Math.max(1, this.canvas.clientHeight || window.innerHeight || 1);
    const aspect = viewportW / viewportH;

    // 1. FOV update (15..110)
    if (payload.fov !== undefined && payload.fov !== null) {
      const nextFov = clamp(payload.fov, 15, 110, 50);
      ctx.perspCamera.fov = nextFov;
      ctx.perspCamera.updateProjectionMatrix();
    }

    // 2. Projection update
    if (payload.projection === 'perspective' || payload.projection === 'orthographic') {
      this.setCameraProjection(payload.projection);
    }

    const activeCtx = this.getCameraContext();
    const isOrtho = activeCtx.cameraProjection === 'orthographic';
    const suffix = isOrtho ? 'Ortho' : 'Persp';

    // 3. Focus object IDs OR fit_all preset
    const focusIds = Array.isArray(payload.focus_object_ids)
      ? payload.focus_object_ids.filter((id) => typeof id === 'string' && id.trim().length > 0)
      : (Array.isArray(payload.focusObjectIds) ? payload.focusObjectIds : []);
    const presetRaw = normalizePresetName(payload.preset);
    const anglePresetRaw = normalizePresetName(payload.angle_preset || payload.anglePreset);
    const padding = clamp(payload.padding, 1.0, 4.0, 1.3);

    if (focusIds.length > 0 || presetRaw === 'fit_all') {
      const box = this.sceneManager.computeObjectsBounds(focusIds);
      const chosenAngle = anglePresetRaw || (presetRaw && presetRaw !== 'fit_all' ? presetRaw : null);
      let dir;
      if (chosenAngle && PRESET_DIRECTIONS[chosenAngle]) {
        dir = PRESET_DIRECTIONS[chosenAngle].clone();
      } else {
        dir = activeCtx.activeCamera.position.clone().sub(this.orbitControls.target);
        if (dir.lengthSq() < 0.0001) {
          dir.copy(PRESET_DIRECTIONS.isometric);
        } else {
          dir.normalize();
        }
      }

      const fit = this._computeFitParamsForBox(box, dir, aspect, padding, isOrtho);
      const nextPos = fit.center.clone().addScaledVector(dir, fit.distance);
      const label = chosenAngle
        ? `${chosenAngle[0].toUpperCase()}${chosenAngle.slice(1)} ${suffix}`
        : `Focus ${suffix}`;
      this.applyCameraImmediate(nextPos, fit.center, label);
      if (isOrtho) {
        this._applyOrthoHalfHeight(fit.orthoHalfHeight, aspect);
        this.orbitControls.update();
      }
    } else if (presetRaw && PRESET_DIRECTIONS[presetRaw]) {
      // Standard angle preset around current look_at target
      const target = this.orbitControls.target.clone();
      const dist = Math.max(2.5, activeCtx.activeCamera.position.distanceTo(target));
      const dir = PRESET_DIRECTIONS[presetRaw].clone();
      const nextPos = target.clone().addScaledVector(dir, dist);
      const label = `${presetRaw[0].toUpperCase()}${presetRaw.slice(1)} ${suffix}`;
      this.applyCameraImmediate(nextPos, target, label);
    }

    // 4. Explicit position / look_at
    const posVec = parseVec3(payload.position);
    const lookVec = parseVec3(payload.look_at || payload.lookAt);
    if (posVec || lookVec) {
      const latestCtx = this.getCameraContext();
      const nextPos = posVec || latestCtx.activeCamera.position.clone();
      const nextTarget = lookVec || this.orbitControls.target.clone();
      if (nextPos.distanceToSquared(nextTarget) < 0.0001) {
        nextPos.add(new THREE.Vector3(0, 0, 2));
      }
      this.applyCameraImmediate(nextPos, nextTarget, `Custom ${suffix}`);
    }

    // 5. Relative orbit (yaw_deg, pitch_deg, zoom_factor)
    const orbitRel = payload.orbit_relative || payload.orbitRelative;
    if (orbitRel && typeof orbitRel === 'object') {
      const latestCtx = this.getCameraContext();
      const cam = latestCtx.activeCamera;
      const target = this.orbitControls.target.clone();
      const offset = cam.position.clone().sub(target);
      if (offset.lengthSq() < 0.0001) offset.set(0, 0, 4);

      const spherical = new THREE.Spherical().setFromVector3(offset);
      const yawDeg = Number(orbitRel.yaw_deg ?? orbitRel.yawDeg) || 0;
      const pitchDeg = Number(orbitRel.pitch_deg ?? orbitRel.pitchDeg) || 0;
      const zoomFactor = clamp(orbitRel.zoom_factor ?? orbitRel.zoomFactor, 0.1, 10.0, 1.0);

      spherical.theta += THREE.MathUtils.degToRad(yawDeg);
      spherical.phi = clamp(
        spherical.phi - THREE.MathUtils.degToRad(pitchDeg),
        0.04,
        Math.PI - 0.04,
        spherical.phi
      );
      spherical.radius = clamp(spherical.radius / zoomFactor, 0.4, 250, spherical.radius);

      const nextPos = target.clone().add(new THREE.Vector3().setFromSpherical(spherical));
      this.applyCameraImmediate(nextPos, target, `Orbit ${suffix}`);
      if (latestCtx.cameraProjection === 'orthographic') {
        const curHalfH = Math.abs(latestCtx.orthoCamera.top - latestCtx.orthoCamera.bottom) * 0.5;
        this._applyOrthoHalfHeight(curHalfH / zoomFactor, aspect);
        this.orbitControls.update();
      }
    }

    // 6. Relative pan (dx, dy in world units along camera right & up axes)
    const panRel = payload.pan_relative || payload.panRelative;
    if (panRel && typeof panRel === 'object') {
      const latestCtx = this.getCameraContext();
      const cam = latestCtx.activeCamera;
      cam.updateMatrixWorld(true);
      const dx = Number(panRel.dx) || 0;
      const dy = Number(panRel.dy) || 0;
      const right = new THREE.Vector3().setFromMatrixColumn(cam.matrixWorld, 0).normalize();
      const up = new THREE.Vector3().setFromMatrixColumn(cam.matrixWorld, 1).normalize();
      const shift = new THREE.Vector3()
        .addScaledVector(right, dx)
        .addScaledVector(up, dy);
      const nextPos = cam.position.clone().add(shift);
      const nextTarget = this.orbitControls.target.clone().add(shift);
      this.applyCameraImmediate(nextPos, nextTarget, latestCtx.activeCameraLabel);
    }

    return this._getActiveCameraMeta();
  }

  /**
   * Saves full renderer + camera + aids state so temporary offscreen renders
   * (screenshots & multiview sheets) restore the exact user view with zero side effects.
   */
  _snapshotRenderAndCameraState() {
    const ctx = this.getCameraContext();
    const size = new THREE.Vector2();
    this.renderer.getSize(size);
    const clearColor = new THREE.Color();
    this.renderer.getClearColor(clearColor);
    const clearAlpha = this.renderer.getClearAlpha();

    const { gridGroup, axesGroup } = this._getAidsGroups();

    const recordHelpers = [];
    for (const rec of this.sceneManager.records.values()) {
      recordHelpers.push({
        rec,
        outlineVisible: rec.outlineMesh ? rec.outlineMesh.visible : null,
        groupVisible: rec.groupHelper ? rec.groupHelper.visible : null,
        jointVisible: rec.jointVisual ? rec.jointVisual.visible : null,
        lightVisVisible: rec.lightVisual ? rec.lightVisual.visible : null
      });
    }

    return {
      pixelRatio: this.renderer.getPixelRatio(),
      width: Math.max(1, Math.round(size.x)),
      height: Math.max(1, Math.round(size.y)),
      clearColor,
      clearAlpha,
      sceneBackground: this.scene.background,
      sceneFog: this.scene.fog,
      projection: ctx.cameraProjection,
      label: ctx.activeCameraLabel,
      perspPos: ctx.perspCamera.position.clone(),
      perspQuat: ctx.perspCamera.quaternion.clone(),
      perspUp: ctx.perspCamera.up.clone(),
      perspFov: ctx.perspCamera.fov,
      perspAspect: ctx.perspCamera.aspect,
      orthoPos: ctx.orthoCamera.position.clone(),
      orthoQuat: ctx.orthoCamera.quaternion.clone(),
      orthoUp: ctx.orthoCamera.up.clone(),
      orthoLeft: ctx.orthoCamera.left,
      orthoRight: ctx.orthoCamera.right,
      orthoTop: ctx.orthoCamera.top,
      orthoBottom: ctx.orthoCamera.bottom,
      orthoZoom: ctx.orthoCamera.zoom,
      target: this.orbitControls.target.clone(),
      gizmoVisible: this.transformControls.visible,
      gridVisible: gridGroup ? gridGroup.visible : true,
      axesVisible: axesGroup ? axesGroup.visible : true,
      editOverlayVisible: this.editController?.overlayGroup ? this.editController.overlayGroup.visible : null,
      recordHelpers
    };
  }

  _restoreRenderAndCameraState(saved) {
    const ctx = this.getCameraContext();

    this.scene.background = saved.sceneBackground;
    this.scene.fog = saved.sceneFog;
    this.renderer.setClearColor(saved.clearColor, saved.clearAlpha);
    this.renderer.setPixelRatio(saved.pixelRatio);
    this.renderer.setSize(saved.width, saved.height, false);

    // Restore both cameras accurately
    ctx.perspCamera.position.copy(saved.perspPos);
    ctx.perspCamera.quaternion.copy(saved.perspQuat);
    ctx.perspCamera.up.copy(saved.perspUp);
    ctx.perspCamera.fov = saved.perspFov;
    ctx.perspCamera.aspect = saved.perspAspect;
    ctx.perspCamera.updateProjectionMatrix();

    ctx.orthoCamera.position.copy(saved.orthoPos);
    ctx.orthoCamera.quaternion.copy(saved.orthoQuat);
    ctx.orthoCamera.up.copy(saved.orthoUp);
    ctx.orthoCamera.left = saved.orthoLeft;
    ctx.orthoCamera.right = saved.orthoRight;
    ctx.orthoCamera.top = saved.orthoTop;
    ctx.orthoCamera.bottom = saved.orthoBottom;
    ctx.orthoCamera.zoom = saved.orthoZoom;
    ctx.orthoCamera.updateProjectionMatrix();

    if (this.getCameraContext().cameraProjection !== saved.projection) {
      this.setCameraProjection(saved.projection);
      // Re-apply exact saved camera transforms after projection toggle
      const restoredCtx = this.getCameraContext();
      restoredCtx.perspCamera.position.copy(saved.perspPos);
      restoredCtx.perspCamera.fov = saved.perspFov;
      restoredCtx.perspCamera.aspect = saved.perspAspect;
      restoredCtx.perspCamera.updateProjectionMatrix();
      restoredCtx.orthoCamera.position.copy(saved.orthoPos);
      restoredCtx.orthoCamera.left = saved.orthoLeft;
      restoredCtx.orthoCamera.right = saved.orthoRight;
      restoredCtx.orthoCamera.top = saved.orthoTop;
      restoredCtx.orthoCamera.bottom = saved.orthoBottom;
      restoredCtx.orthoCamera.zoom = saved.orthoZoom;
      restoredCtx.orthoCamera.updateProjectionMatrix();
    }

    this.orbitControls.target.copy(saved.target);
    this.orbitControls.update();

    const { gridGroup, axesGroup } = this._getAidsGroups();
    if (gridGroup) gridGroup.visible = saved.gridVisible;
    if (axesGroup) axesGroup.visible = saved.axesVisible;
    this.transformControls.visible = saved.gizmoVisible;
    if (this.editController?.overlayGroup && saved.editOverlayVisible !== null) {
      this.editController.overlayGroup.visible = saved.editOverlayVisible;
    }

    for (const item of saved.recordHelpers) {
      if (item.rec.outlineMesh && item.outlineVisible !== null) {
        item.rec.outlineMesh.visible = item.outlineVisible;
      }
      if (item.rec.groupHelper && item.groupVisible !== null) {
        item.rec.groupHelper.visible = item.groupVisible;
      }
      if (item.rec.jointVisual && item.jointVisible !== null) {
        item.rec.jointVisual.visible = item.jointVisible;
      }
      if (item.rec.lightVisual && item.lightVisVisible !== null) {
        item.rec.lightVisual.visible = item.lightVisVisible;
      }
    }

    const finalCtx = this.getCameraContext();
    if (this.vfxEngine) {
      this.vfxEngine.renderScene(this.scene, finalCtx.activeCamera, this.orbitControls.target);
    } else {
      this.renderer.render(this.scene, finalCtx.activeCamera);
    }
  }

  _applyCleanRenderVisibility(cleanRender, hideGizmo, transparentBg) {
    const { gridGroup, axesGroup } = this._getAidsGroups();
    if (cleanRender) {
      if (gridGroup) gridGroup.visible = false;
      if (axesGroup) axesGroup.visible = false;
      this.transformControls.visible = false;
      if (this.editController?.overlayGroup) {
        this.editController.overlayGroup.visible = false;
      }
      for (const rec of this.sceneManager.records.values()) {
        if (rec.outlineMesh) rec.outlineMesh.visible = false;
        if (rec.groupHelper) rec.groupHelper.visible = false;
        if (rec.jointVisual) rec.jointVisual.visible = false;
        if (rec.lightVisual) rec.lightVisual.visible = false;
      }
    } else if (hideGizmo) {
      this.transformControls.visible = false;
    }

    if (transparentBg) {
      this.scene.background = null;
      this.scene.fog = null;
      this.renderer.setClearColor(0x000000, 0);
    }
  }

  _projectPointTo2D(worldPoint, camera, width, height) {
    const ndc = worldPoint.clone().project(camera);
    if (!Number.isFinite(ndc.x) || !Number.isFinite(ndc.y) || !Number.isFinite(ndc.z)) {
      return null;
    }
    if (ndc.z < -1 || ndc.z > 1) return null;
    return {
      x: (ndc.x * 0.5 + 0.5) * width,
      y: (-ndc.y * 0.5 + 0.5) * height,
      z: ndc.z
    };
  }

  _drawDiagnosticOverlay(ctx2d, overlayMode, camera, width, height, targetObjectId = null) {
    if (!overlayMode || overlayMode === 'none') return;
    camera.updateMatrixWorld(true);
    camera.updateProjectionMatrix();

    if (overlayMode === 'object_labels') {
      const center = new THREE.Vector3();
      for (const id of this.sceneManager.orderedIds) {
        const rec = this.sceneManager.records.get(id);
        if (!rec || !rec.object3d.visible) continue;
        const box = this.sceneManager.computeRecordWorldBox(rec);
        if (!box) continue;
        box.getCenter(center);
        const pt = this._projectPointTo2D(center, camera, width, height);
        if (!pt || pt.x < 0 || pt.x > width || pt.y < 0 || pt.y > height) continue;

        ctx2d.save();
        ctx2d.fillStyle = '#FF8C2A';
        ctx2d.beginPath();
        ctx2d.arc(pt.x, pt.y, 3.5, 0, Math.PI * 2);
        ctx2d.fill();
        ctx2d.restore();

        const label = `${rec.meta.name} (${rec.id})`;
        drawPillBadge(ctx2d, label, pt.x, Math.max(16, pt.y - 14), {
          alignCenter: true,
          fontSize: 11,
          border: 'rgba(255, 140, 42, 0.85)'
        });
      }
      return;
    }

    if (overlayMode === 'bounding_boxes') {
      const edges = [
        [0, 1], [1, 3], [3, 2], [2, 0],
        [4, 5], [5, 7], [7, 6], [6, 4],
        [0, 4], [1, 5], [2, 6], [3, 7]
      ];
      const size = new THREE.Vector3();
      for (const id of this.sceneManager.orderedIds) {
        const rec = this.sceneManager.records.get(id);
        if (!rec || !rec.object3d.visible || !rec.object3d.isMesh) continue;
        const box = this.sceneManager.computeRecordWorldBox(rec);
        if (!box || box.isEmpty()) continue;
        box.getSize(size);

        const corners = [
          new THREE.Vector3(box.min.x, box.min.y, box.min.z),
          new THREE.Vector3(box.max.x, box.min.y, box.min.z),
          new THREE.Vector3(box.min.x, box.max.y, box.min.z),
          new THREE.Vector3(box.max.x, box.max.y, box.min.z),
          new THREE.Vector3(box.min.x, box.min.y, box.max.z),
          new THREE.Vector3(box.max.x, box.min.y, box.max.z),
          new THREE.Vector3(box.min.x, box.max.y, box.max.z),
          new THREE.Vector3(box.max.x, box.max.y, box.max.z)
        ];
        const pts = corners.map((c) => this._projectPointTo2D(c, camera, width, height));

        ctx2d.save();
        ctx2d.strokeStyle = 'rgba(56, 189, 248, 0.9)';
        ctx2d.lineWidth = 1.5;
        ctx2d.setLineDash([4, 3]);
        ctx2d.beginPath();
        for (const [a, b] of edges) {
          if (pts[a] && pts[b]) {
            ctx2d.moveTo(pts[a].x, pts[a].y);
            ctx2d.lineTo(pts[b].x, pts[b].y);
          }
        }
        ctx2d.stroke();
        ctx2d.restore();

        const topCenter = new THREE.Vector3(
          (box.min.x + box.max.x) * 0.5,
          box.max.y,
          (box.min.z + box.max.z) * 0.5
        );
        const labelPt = this._projectPointTo2D(topCenter, camera, width, height);
        if (labelPt) {
          const dimText = `${rec.meta.name}: ${round3(size.x)}×${round3(size.y)}×${round3(size.z)}`;
          drawPillBadge(ctx2d, dimText, labelPt.x, Math.max(14, labelPt.y - 10), {
            alignCenter: true,
            fontSize: 10,
            border: 'rgba(56, 189, 248, 0.85)'
          });
        }
      }
      return;
    }

    if (overlayMode === 'face_indices') {
      let targetRec = targetObjectId ? this.sceneManager.records.get(targetObjectId) : null;
      if (!targetRec && this.sceneManager.activeObjectId) {
        targetRec = this.sceneManager.records.get(this.sceneManager.activeObjectId);
      }
      if (!targetRec || !targetRec.editableMesh) {
        for (const id of this.sceneManager.orderedIds) {
          const rec = this.sceneManager.records.get(id);
          if (rec && rec.object3d.visible && rec.editableMesh) {
            targetRec = rec;
            break;
          }
        }
      }
      if (!targetRec || !targetRec.editableMesh) return;

      const mesh = targetRec.object3d;
      mesh.updateWorldMatrix(true, false);
      const normalMat = new THREE.Matrix3().getNormalMatrix(mesh.matrixWorld);
      const verts = targetRec.editableMesh.vertices;
      const faces = targetRec.editableMesh.faces;

      const camDir = new THREE.Vector3();
      const placed = [];
      const minSpacingSq = faces.length > 80 ? 18 * 18 : 12 * 12;

      for (let fi = 0; fi < faces.length; fi++) {
        const face = faces[fi];
        if (!face || face.length < 3) continue;

        const centroidLocal = new THREE.Vector3();
        let valid = true;
        for (const vi of face) {
          const v = verts[vi];
          if (!v) {
            valid = false;
            break;
          }
          centroidLocal.x += v.x;
          centroidLocal.y += v.y;
          centroidLocal.z += v.z;
        }
        if (!valid) continue;
        centroidLocal.divideScalar(face.length);

        const va = verts[face[0]];
        const vb = verts[face[1]];
        const vc = verts[face[2]];
        const e1 = new THREE.Vector3(vb.x - va.x, vb.y - va.y, vb.z - va.z);
        const e2 = new THREE.Vector3(vc.x - va.x, vc.y - va.y, vc.z - va.z);
        const faceNormalLocal = new THREE.Vector3().crossVectors(e1, e2);
        if (faceNormalLocal.lengthSq() < 1e-10) continue;
        faceNormalLocal.normalize();

        const centroidWorld = centroidLocal.applyMatrix4(mesh.matrixWorld);
        const faceNormalWorld = faceNormalLocal.applyMatrix3(normalMat).normalize();

        if (camera.isOrthographicCamera) {
          camera.getWorldDirection(camDir).negate();
        } else {
          camDir.copy(camera.position).sub(centroidWorld).normalize();
        }
        if (faceNormalWorld.dot(camDir) <= 0.04) continue;

        const pt = this._projectPointTo2D(centroidWorld, camera, width, height);
        if (!pt || pt.x < 8 || pt.x > width - 8 || pt.y < 8 || pt.y > height - 8) continue;

        // Avoid illegible overlapping badges on high-poly meshes while keeping closest faces visible
        let tooClose = false;
        for (const prev of placed) {
          const dx = prev.x - pt.x;
          const dy = prev.y - pt.y;
          if (dx * dx + dy * dy < minSpacingSq) {
            tooClose = true;
            break;
          }
        }
        if (tooClose) continue;
        placed.push(pt);

        drawPillBadge(ctx2d, String(fi), pt.x, pt.y, {
          alignCenter: true,
          fontSize: 10,
          padX: 4,
          padY: 2,
          bg: 'rgba(234, 88, 12, 0.88)',
          border: 'rgba(255, 237, 213, 0.9)',
          fg: '#FFFFFF'
        });
      }
    }
  }

  captureScreenshot(payload = {}) {
    const saved = this._snapshotRenderAndCameraState();
    const prevFrame = this.animationEngine ? this.animationEngine.currentFrame : 0;
    const prevPlaying = this.animationEngine ? this.animationEngine.playing : false;
    const requestedFrame = payload.frame ?? payload.seek_frame ?? payload.seekFrame;
    const hasRequestedFrame = requestedFrame !== undefined && requestedFrame !== null && this.animationEngine;
    let offscreen = null;

    try {
      if (hasRequestedFrame) {
        this.animationEngine.playing = false;
        const targetF = Math.max(0, Number(requestedFrame) || 0);
        this.animationEngine.evaluateAtFrame(targetF);
        if (this.vfxEngine) {
          this.vfxEngine.evaluateAtFrame(targetF, this.animationEngine.fps);
        }
        if (this.fluidEngine) {
          this.fluidEngine.evaluateAtFrame(targetF);
        }
      }

      const formatRaw = String(payload.format || 'jpeg').trim().toLowerCase();
      const format = formatRaw === 'png' ? 'png' : 'jpeg';
      const mimeType = format === 'png' ? 'image/png' : 'image/jpeg';
      const quality = clamp(payload.quality, 0.1, 1.0, 0.85);
      const cleanRender = Boolean(payload.clean_render ?? payload.cleanRender);
      const hideGizmo = (payload.hide_gizmo ?? payload.hideGizmo) !== false;
      const transparentBg = format === 'png' && Boolean(payload.transparent_bg ?? payload.transparentBg);
      const overlay = String(payload.overlay || 'none').trim().toLowerCase();
      const targetObjectId = payload.target_object_id || payload.targetObjectId || null;

      // Support both explicit width/height and legacy maxWidth / max_width
      const hasExplicitW = payload.width !== undefined && payload.width !== null;
      const hasExplicitH = payload.height !== undefined && payload.height !== null;
      let outW;
      let outH;
      if (!hasExplicitW && !hasExplicitH && (payload.maxWidth || payload.max_width)) {
        const maxW = clamp(payload.maxWidth ?? payload.max_width, 128, 1920, 768);
        const liveAspect = Math.max(saved.width / Math.max(saved.height, 1), 0.1);
        outW = Math.round(maxW);
        outH = Math.max(64, Math.min(1920, Math.round(outW / liveAspect)));
      } else {
        outW = Math.round(clamp(payload.width, 64, 1920, 768));
        outH = Math.round(clamp(payload.height, 64, 1920, 768));
      }

      const outAspect = outW / Math.max(outH, 1);
      const ctx = this.getCameraContext();
      this.renderer.setPixelRatio(1);
      this.renderer.setSize(outW, outH, false);

      if (ctx.cameraProjection === 'perspective') {
        ctx.perspCamera.aspect = outAspect;
        ctx.perspCamera.updateProjectionMatrix();
      } else {
        const halfH = Math.abs(ctx.orthoCamera.top - ctx.orthoCamera.bottom) * 0.5;
        ctx.orthoCamera.left = -halfH * outAspect;
        ctx.orthoCamera.right = halfH * outAspect;
        ctx.orthoCamera.updateProjectionMatrix();
      }

      this._applyCleanRenderVisibility(cleanRender, hideGizmo, transparentBg);
      this.orbitControls.update();
      if (this.vfxEngine) {
        this.vfxEngine.renderScene(this.scene, ctx.activeCamera, this.orbitControls.target);
      } else {
        this.renderer.render(this.scene, ctx.activeCamera);
      }

      offscreen = document.createElement('canvas');
      offscreen.width = outW;
      offscreen.height = outH;
      const ctx2d = offscreen.getContext('2d');
      if (!ctx2d) {
        throw new Error('Failed to create 2D composite canvas for screenshot');
      }

      if (!transparentBg && format === 'jpeg') {
        ctx2d.fillStyle = '#181B21';
        ctx2d.fillRect(0, 0, outW, outH);
      }
      ctx2d.drawImage(this.canvas, 0, 0, outW, outH);

      if (overlay && overlay !== 'none') {
        this._drawDiagnosticOverlay(ctx2d, overlay, ctx.activeCamera, outW, outH, targetObjectId);
      }

      const dataUrl = format === 'jpeg'
        ? offscreen.toDataURL(mimeType, quality)
        : offscreen.toDataURL(mimeType);
      const commaIdx = dataUrl.indexOf(',');
      const base64 = commaIdx >= 0 ? dataUrl.slice(commaIdx + 1) : dataUrl;

      const cameraState = {
        position: vec3ToObj(ctx.activeCamera.position),
        look_at: vec3ToObj(this.orbitControls.target),
        projection: ctx.cameraProjection,
        fov: round3(ctx.perspCamera.fov)
      };

      return {
        base64,
        mimeType,
        width: outW,
        height: outH,
        overlay,
        clean_render: cleanRender,
        transparent_bg: transparentBg,
        camera_state: cameraState
      };
    } finally {
      if (offscreen) {
        offscreen.width = 0;
        offscreen.height = 0;
        offscreen = null;
      }
      if (hasRequestedFrame && this.animationEngine) {
        this.animationEngine.evaluateAtFrame(prevFrame);
        if (this.vfxEngine) {
          this.vfxEngine.evaluateAtFrame(prevFrame, this.animationEngine.fps);
        }
        if (this.fluidEngine) {
          this.fluidEngine.evaluateAtFrame(prevFrame);
        }
        this.animationEngine.playing = prevPlaying;
      }
      this._restoreRenderAndCameraState(saved);
    }
  }

  captureMultiviewSheet(payload = {}) {
    const saved = this._snapshotRenderAndCameraState();
    let sheetCanvas = null;

    try {
      const rawViews = Array.isArray(payload.views) && payload.views.length > 0
        ? payload.views
        : ['front', 'right', 'top', 'isometric'];
      const views = rawViews
        .map((v) => normalizePresetName(v))
        .filter((v) => VALID_MULTIVIEW_PRESETS.includes(v))
        .slice(0, 6);
      if (views.length === 0) {
        views.push('front', 'right', 'top', 'isometric');
      }

      const targetIds = Array.isArray(payload.target_object_ids)
        ? payload.target_object_ids.filter((id) => typeof id === 'string' && id.trim().length > 0)
        : (Array.isArray(payload.targetObjectIds) ? payload.targetObjectIds : []);

      const requestedLayout = String(payload.layout || 'grid_2x2').trim().toLowerCase();
      const use3x2 = requestedLayout === 'grid_3x2' || views.length > 4;
      const cols = use3x2 ? 3 : 2;
      const rows = 2;
      const layout = use3x2 ? 'grid_3x2' : 'grid_2x2';

      const tileSize = Math.round(clamp(payload.tile_size ?? payload.tileSize, 128, 1024, 512));
      const orthoForOrthoViews = (payload.orthographic_for_ortho_views ?? payload.orthographicForOrthoViews) !== false;
      const cleanRender = (payload.clean_render ?? payload.cleanRender) !== false;
      const formatRaw = String(payload.format || 'jpeg').trim().toLowerCase();
      const format = formatRaw === 'png' ? 'png' : 'jpeg';
      const mimeType = format === 'png' ? 'image/png' : 'image/jpeg';
      const quality = clamp(payload.quality, 0.1, 1.0, 0.85);

      const sheetW = cols * tileSize;
      const sheetH = rows * tileSize;

      sheetCanvas = document.createElement('canvas');
      sheetCanvas.width = sheetW;
      sheetCanvas.height = sheetH;
      const ctx2d = sheetCanvas.getContext('2d');
      if (!ctx2d) {
        throw new Error('Failed to create 2D composite canvas for multiview sheet');
      }
      ctx2d.fillStyle = '#12151B';
      ctx2d.fillRect(0, 0, sheetW, sheetH);

      const box = this.sceneManager.computeObjectsBounds(targetIds);

      this.renderer.setPixelRatio(1);
      this.renderer.setSize(tileSize, tileSize, false);
      this._applyCleanRenderVisibility(cleanRender, true, false);

      const ctx = this.getCameraContext();
      ctx.perspCamera.aspect = 1.0;
      ctx.perspCamera.updateProjectionMatrix();

      for (let i = 0; i < views.length; i++) {
        const viewName = views[i];
        const col = i % cols;
        const row = Math.floor(i / cols);
        const dx = col * tileSize;
        const dy = row * tileSize;

        const isOrtho = orthoForOrthoViews && viewName !== 'isometric';
        const cam = isOrtho ? ctx.orthoCamera : ctx.perspCamera;
        const dir = (PRESET_DIRECTIONS[viewName] || PRESET_DIRECTIONS.isometric).clone();
        const fit = this._computeFitParamsForBox(box, dir, 1.0, 1.28, isOrtho);

        cam.position.copy(fit.center).addScaledVector(dir, fit.distance);
        cam.up.set(0, 1, 0);
        cam.lookAt(fit.center);
        if (isOrtho) {
          this._applyOrthoHalfHeight(fit.orthoHalfHeight, 1.0);
        } else {
          cam.aspect = 1.0;
          cam.updateProjectionMatrix();
        }
        cam.updateMatrixWorld(true);

        this.renderer.render(this.scene, cam);
        ctx2d.drawImage(this.canvas, dx, dy, tileSize, tileSize);

        drawPillBadge(ctx2d, presetDisplayTitle(viewName, isOrtho), dx + 10, dy + 10, {
          fontSize: Math.max(11, Math.round(tileSize * 0.025)),
          padX: 8,
          padY: 4,
          bg: 'rgba(15, 23, 42, 0.86)',
          border: 'rgba(148, 163, 184, 0.65)',
          fg: '#F8FAFC'
        });
      }

      // Crisp grid divider lines between tiles
      ctx2d.save();
      ctx2d.strokeStyle = '#334155';
      ctx2d.lineWidth = 2;
      for (let c = 1; c < cols; c++) {
        const x = c * tileSize;
        ctx2d.beginPath();
        ctx2d.moveTo(x, 0);
        ctx2d.lineTo(x, sheetH);
        ctx2d.stroke();
      }
      for (let r = 1; r < rows; r++) {
        const y = r * tileSize;
        ctx2d.beginPath();
        ctx2d.moveTo(0, y);
        ctx2d.lineTo(sheetW, y);
        ctx2d.stroke();
      }
      ctx2d.restore();

      const dataUrl = format === 'jpeg'
        ? sheetCanvas.toDataURL(mimeType, quality)
        : sheetCanvas.toDataURL(mimeType);
      const commaIdx = dataUrl.indexOf(',');
      const base64 = commaIdx >= 0 ? dataUrl.slice(commaIdx + 1) : dataUrl;

      return {
        base64,
        mimeType,
        width: sheetW,
        height: sheetH,
        layout,
        tile_size: tileSize,
        views,
        target_object_ids: targetIds,
        clean_render: cleanRender,
        orthographic_for_ortho_views: orthoForOrthoViews
      };
    } finally {
      if (sheetCanvas) {
        sheetCanvas.width = 0;
        sheetCanvas.height = 0;
        sheetCanvas = null;
      }
      this._restoreRenderAndCameraState(saved);
    }
  }

  captureStoryboard(payload = {}) {
    if (!this.animationEngine) {
      throw new Error('AnimationEngine is not attached');
    }

    const saved = this._snapshotRenderAndCameraState();
    const prevFrame = this.animationEngine.currentFrame;
    const prevPlaying = this.animationEngine.playing;
    let boardCanvas = null;

    try {
      this.animationEngine.playing = false;
      const frameCount = Math.round(clamp(payload.frame_count ?? payload.frameCount, 2, 12, 6));
      const startFrame = Math.max(
        0,
        Math.round(Number(payload.start_frame ?? payload.startFrame ?? this.animationEngine.startFrame) || 0)
      );
      const endFrame = Math.max(
        startFrame + 1,
        Math.round(Number(payload.end_frame ?? payload.endFrame ?? this.animationEngine.endFrame) || 120)
      );
      const fps = Math.max(1, this.animationEngine.fps);

      const requestedLayout = String(payload.layout || 'auto').trim().toLowerCase();
      let cols;
      let rows;
      if (requestedLayout === 'grid_2x2') {
        cols = 2; rows = 2;
      } else if (requestedLayout === 'grid_3x2') {
        cols = 3; rows = 2;
      } else {
        cols = frameCount <= 4 ? 2 : 3;
        rows = Math.ceil(frameCount / cols);
      }
      const layout = `${cols}x${rows}`;
      const maxTiles = cols * rows;
      const count = Math.min(frameCount, maxTiles);

      const tileSize = Math.round(clamp(payload.tile_size ?? payload.tileSize, 160, 768, 440));
      const cleanRender = (payload.clean_render ?? payload.cleanRender) !== false;
      const formatRaw = String(payload.format || 'jpeg').trim().toLowerCase();
      const format = formatRaw === 'png' ? 'png' : 'jpeg';
      const mimeType = format === 'png' ? 'image/png' : 'image/jpeg';
      const quality = clamp(payload.quality, 0.1, 1.0, 0.85);

      const boardW = cols * tileSize;
      const boardH = rows * tileSize;
      boardCanvas = document.createElement('canvas');
      boardCanvas.width = boardW;
      boardCanvas.height = boardH;
      const ctx2d = boardCanvas.getContext('2d');
      if (!ctx2d) {
        throw new Error('Failed to create 2D composite canvas for animation storyboard');
      }
      ctx2d.fillStyle = '#12151B';
      ctx2d.fillRect(0, 0, boardW, boardH);

      this.renderer.setPixelRatio(1);
      this.renderer.setSize(tileSize, tileSize, false);
      const camCtx = this.getCameraContext();
      if (camCtx.cameraProjection === 'perspective') {
        camCtx.perspCamera.aspect = 1.0;
        camCtx.perspCamera.updateProjectionMatrix();
      } else {
        const halfH = Math.abs(camCtx.orthoCamera.top - camCtx.orthoCamera.bottom) * 0.5;
        camCtx.orthoCamera.left = -halfH;
        camCtx.orthoCamera.right = halfH;
        camCtx.orthoCamera.updateProjectionMatrix();
      }
      this._applyCleanRenderVisibility(cleanRender, true, false);

      const sampledFrames = [];
      for (let i = 0; i < count; i++) {
        const u = count === 1 ? 0 : i / (count - 1);
        const f = Math.round(startFrame + (endFrame - startFrame) * u);
        sampledFrames.push(f);

        this.animationEngine.evaluateAtFrame(f);
        if (this.vfxEngine) {
          this.vfxEngine.evaluateAtFrame(f, fps);
        }
        if (this.fluidEngine) {
          this.fluidEngine.evaluateAtFrame(f);
        }

        const latestCam = this.getCameraContext().activeCamera;
        latestCam.updateMatrixWorld(true);
        if (this.vfxEngine) {
          this.vfxEngine.renderScene(this.scene, latestCam, this.orbitControls.target);
        } else {
          this.renderer.render(this.scene, latestCam);
        }

        const col = i % cols;
        const row = Math.floor(i / cols);
        const dx = col * tileSize;
        const dy = row * tileSize;
        ctx2d.drawImage(this.canvas, dx, dy, tileSize, tileSize);

        const sec = (f - startFrame) / fps;
        const label = `F${String(f).padStart(2, '0')} (${sec.toFixed(1)}s)`;
        drawPillBadge(ctx2d, label, dx + 10, dy + 10, {
          fontSize: Math.max(11, Math.round(tileSize * 0.028)),
          padX: 8,
          padY: 4,
          bg: 'rgba(15, 23, 42, 0.88)',
          border: 'rgba(255, 140, 42, 0.78)',
          fg: '#F8FAFC'
        });
      }

      ctx2d.save();
      ctx2d.strokeStyle = '#334155';
      ctx2d.lineWidth = 2;
      for (let c = 1; c < cols; c++) {
        const x = c * tileSize;
        ctx2d.beginPath(); ctx2d.moveTo(x, 0); ctx2d.lineTo(x, boardH); ctx2d.stroke();
      }
      for (let r = 1; r < rows; r++) {
        const y = r * tileSize;
        ctx2d.beginPath(); ctx2d.moveTo(0, y); ctx2d.lineTo(boardW, y); ctx2d.stroke();
      }
      ctx2d.restore();

      const dataUrl = format === 'jpeg'
        ? boardCanvas.toDataURL(mimeType, quality)
        : boardCanvas.toDataURL(mimeType);
      const commaIdx = dataUrl.indexOf(',');
      const base64 = commaIdx >= 0 ? dataUrl.slice(commaIdx + 1) : dataUrl;

      return {
        base64,
        mimeType,
        width: boardW,
        height: boardH,
        layout,
        tile_size: tileSize,
        frame_count: count,
        frames: sampledFrames,
        fps
      };
    } finally {
      if (boardCanvas) {
        boardCanvas.width = 0;
        boardCanvas.height = 0;
        boardCanvas = null;
      }
      this.animationEngine.evaluateAtFrame(prevFrame);
      if (this.vfxEngine) {
        this.vfxEngine.evaluateAtFrame(prevFrame, this.animationEngine.fps);
      }
      if (this.fluidEngine) {
        this.fluidEngine.evaluateAtFrame(prevFrame);
      }
      this.animationEngine.playing = prevPlaying;
      this._restoreRenderAndCameraState(saved);
    }
  }

  _setNormalsMode(enabled) {
    if (enabled === this.normalsModeActive) return;
    if (enabled) {
      if (!this._sharedNormalMat) {
        this._sharedNormalMat = new THREE.MeshNormalMaterial({ flatShading: false });
      }
      this._normalsSavedMaterials.clear();
      for (const rec of this.sceneManager.records.values()) {
        if (rec.object3d.isMesh) {
          this._normalsSavedMaterials.set(rec.id, rec.object3d.material);
          rec.object3d.material = this._sharedNormalMat;
        }
      }
      this.normalsModeActive = true;
    } else {
      for (const [id, origMat] of this._normalsSavedMaterials.entries()) {
        const rec = this.sceneManager.records.get(id);
        if (rec && rec.object3d.isMesh && origMat) {
          rec.object3d.material = origMat;
        }
      }
      this._normalsSavedMaterials.clear();
      if (this._sharedNormalMat) {
        this._sharedNormalMat.dispose();
        this._sharedNormalMat = null;
      }
      this.normalsModeActive = false;
    }
  }

  _setWireframeOverlay(enabled) {
    if (enabled === this.wireframeOverlayActive) {
      if (enabled) this.refreshWireframeOverlays();
      return;
    }
    this.wireframeOverlayActive = enabled;
    if (!enabled) {
      for (const rec of this.sceneManager.records.values()) {
        if (rec.wireOverlayMesh) {
          rec.object3d.remove(rec.wireOverlayMesh);
          if (rec.wireOverlayMesh.geometry) rec.wireOverlayMesh.geometry.dispose();
          rec.wireOverlayMesh = null;
        }
      }
      if (this._sharedWireOverlayMat) {
        this._sharedWireOverlayMat.dispose();
        this._sharedWireOverlayMat = null;
      }
    } else {
      this.refreshWireframeOverlays();
    }
  }

  refreshWireframeOverlays() {
    if (!this.wireframeOverlayActive) return;
    if (!this._sharedWireOverlayMat) {
      this._sharedWireOverlayMat = new THREE.LineBasicMaterial({
        color: '#0F172A',
        transparent: true,
        opacity: 0.72,
        depthTest: true
      });
    }
    for (const rec of this.sceneManager.records.values()) {
      if (!rec.object3d.isMesh || !rec.object3d.geometry) continue;
      if (rec.wireOverlayMesh) {
        rec.object3d.remove(rec.wireOverlayMesh);
        if (rec.wireOverlayMesh.geometry) rec.wireOverlayMesh.geometry.dispose();
        rec.wireOverlayMesh = null;
      }
      const wireGeom = new THREE.WireframeGeometry(rec.object3d.geometry);
      const wireMesh = new THREE.LineSegments(wireGeom, this._sharedWireOverlayMat);
      wireMesh.raycast = () => {};
      wireMesh.userData.__isWireOverlay = true;
      wireMesh.scale.setScalar(1.0015);
      rec.object3d.add(wireMesh);
      rec.wireOverlayMesh = wireMesh;
    }
  }

  _applyIsolation(isolateIds, unisolateFlag = false) {
    const shouldClear = unisolateFlag || (Array.isArray(isolateIds) && isolateIds.length === 0);
    if (shouldClear) {
      if (this._isolationSavedVisibility) {
        for (const [id, wasVisible] of this._isolationSavedVisibility.entries()) {
          const rec = this.sceneManager.records.get(id);
          if (rec) {
            rec.meta.visible = wasVisible;
            rec.object3d.visible = wasVisible;
          }
        }
        this._isolationSavedVisibility = null;
      }
      this.isolatedIds = [];
      this.syncTransformGizmoAttachment();
      return;
    }

    if (!Array.isArray(isolateIds) || isolateIds.length === 0) return;

    // Save pre-isolation visibility only once (so chaining isolations restores true original state)
    if (!this._isolationSavedVisibility) {
      this._isolationSavedVisibility = new Map();
      for (const rec of this.sceneManager.records.values()) {
        this._isolationSavedVisibility.set(rec.id, Boolean(rec.object3d.visible));
      }
    }

    const keepVisible = new Set();
    const validIds = [];
    for (const id of isolateIds) {
      if (!this.sceneManager.records.has(id)) continue;
      validIds.push(id);
      keepVisible.add(id);
      // Ensure ancestors stay visible so Three.js renders isolated child objects
      let cur = this.sceneManager.records.get(id);
      while (cur && cur.meta.parentId && this.sceneManager.records.has(cur.meta.parentId)) {
        keepVisible.add(cur.meta.parentId);
        cur = this.sceneManager.records.get(cur.meta.parentId);
      }
    }

    for (const rec of this.sceneManager.records.values()) {
      const vis = keepVisible.has(rec.id);
      rec.meta.visible = vis;
      rec.object3d.visible = vis;
    }
    this.isolatedIds = validIds;
    this.syncTransformGizmoAttachment();
  }

  setViewportDisplay(payload = {}) {
    const shadingMode = payload.shading_mode ?? payload.shadingMode;
    if (typeof shadingMode === 'string' && shadingMode.trim().length > 0) {
      const mode = shadingMode.trim().toLowerCase();
      if (mode === 'normals') {
        this._setNormalsMode(true);
      } else if (mode === 'wireframe_overlay') {
        this._setNormalsMode(false);
        if (this.sceneManager.shadingMode === 'wireframe') {
          this.sceneManager.setShadingMode('solid');
        }
        this._setWireframeOverlay(true);
      } else if (['wireframe', 'solid', 'material'].includes(mode)) {
        this._setNormalsMode(false);
        this.sceneManager.setShadingMode(mode);
        if (payload.show_wireframe_overlay === undefined && payload.showWireframeOverlay === undefined) {
          this._setWireframeOverlay(false);
        }
      }
    }

    const showWire = payload.show_wireframe_overlay ?? payload.showWireframeOverlay;
    if (typeof showWire === 'boolean') {
      this._setWireframeOverlay(showWire);
    }

    const { gridGroup, axesGroup } = this._getAidsGroups();
    const showGrid = payload.show_grid ?? payload.showGrid;
    if (typeof showGrid === 'boolean') {
      this.showGrid = showGrid;
      if (gridGroup) gridGroup.visible = showGrid;
    }

    const showAxes = payload.show_axes ?? payload.showAxes;
    if (typeof showAxes === 'boolean') {
      this.showAxes = showAxes;
      if (axesGroup) axesGroup.visible = showAxes;
    }

    const showGizmo = payload.show_gizmo ?? payload.showGizmo;
    if (typeof showGizmo === 'boolean') {
      this.showGizmo = showGizmo;
      this.syncTransformGizmoAttachment();
    }

    const unisolate = Boolean(payload.unisolate);
    const isolateIds = payload.isolate_object_ids ?? payload.isolateObjectIds;
    if (unisolate || Array.isArray(isolateIds)) {
      this._applyIsolation(isolateIds || [], unisolate);
    }

    return {
      shading_mode: this.normalsModeActive
        ? 'normals'
        : (this.wireframeOverlayActive ? 'wireframe_overlay' : this.sceneManager.shadingMode),
      base_shading_mode: this.sceneManager.shadingMode,
      show_grid: this.showGrid,
      show_axes: this.showAxes,
      show_gizmo: this.showGizmo,
      show_wireframe_overlay: this.wireframeOverlayActive,
      isolated_object_ids: [...this.isolatedIds]
    };
  }

  manageCameraBookmarks(payload = {}) {
    const action = String(payload.action || 'list').trim().toLowerCase();
    const name = typeof payload.name === 'string' ? payload.name.trim() : '';

    if (action === 'list') {
      const list = [];
      for (const [key, bm] of this.bookmarks.entries()) {
        list.push({ name: key, ...bm });
      }
      return { action: 'list', count: list.length, bookmarks: list };
    }

    if (!name) {
      throw new Error(`Bookmark 'name' is required for action '${action}'`);
    }

    if (action === 'save') {
      const meta = this._getActiveCameraMeta();
      const entry = {
        position: meta.position,
        look_at: meta.look_at,
        projection: meta.projection,
        fov: meta.fov,
        label: meta.label,
        savedAt: new Date().toISOString()
      };
      this.bookmarks.set(name, entry);
      return { action: 'save', name, bookmark: entry, total_bookmarks: this.bookmarks.size };
    }

    if (action === 'load') {
      const entry = this.bookmarks.get(name);
      if (!entry) {
        throw new Error(`Camera bookmark '${name}' not found`);
      }
      const camera = this.setCameraAdvanced({
        projection: entry.projection,
        fov: entry.fov,
        position: entry.position,
        look_at: entry.look_at
      });
      return { action: 'load', name, camera };
    }

    if (action === 'delete') {
      const existed = this.bookmarks.delete(name);
      return { action: 'delete', name, deleted: existed, total_bookmarks: this.bookmarks.size };
    }

    throw new Error(`Unsupported bookmark action '${action}'. Use save, load, list, or delete.`);
  }

  exportBookmarks() {
    const out = {};
    for (const [k, v] of this.bookmarks.entries()) {
      out[k] = { ...v };
    }
    return out;
  }

  importBookmarks(rawObj) {
    this.bookmarks.clear();
    if (!rawObj || typeof rawObj !== 'object') return;
    for (const [k, v] of Object.entries(rawObj)) {
      if (k && v && typeof v === 'object') {
        this.bookmarks.set(k, { ...v });
      }
    }
  }

  analyzeSpatialLayout(payload = {}) {
    const requestedIds = Array.isArray(payload.object_ids)
      ? payload.object_ids.filter((id) => typeof id === 'string' && id.trim().length > 0)
      : (Array.isArray(payload.objectIds) ? payload.objectIds : []);
    const groundY = Number.isFinite(Number(payload.ground_y ?? payload.groundY))
      ? Number(payload.ground_y ?? payload.groundY)
      : 0.0;
    const tolerance = clamp(payload.tolerance, 0.0, 5.0, 0.01);

    const idsToCheck = requestedIds.length > 0 ? requestedIds : this.sceneManager.orderedIds;
    const entries = [];
    const sceneBox = new THREE.Box3();

    for (const id of idsToCheck) {
      const rec = this.sceneManager.records.get(id);
      if (!rec || !rec.object3d.visible) continue;
      if (requestedIds.length === 0 && !rec.object3d.isMesh) continue;
      const box = this.sceneManager.computeRecordWorldBox(rec);
      if (!box || box.isEmpty()) continue;

      const size = new THREE.Vector3();
      const center = new THREE.Vector3();
      box.getSize(size);
      box.getCenter(center);
      sceneBox.union(box);

      entries.push({
        id: rec.id,
        name: rec.meta.name,
        box,
        size,
        center
      });
    }

    const floatingObjects = [];
    const belowGroundObjects = [];
    const objectSummaries = [];

    for (const e of entries) {
      objectSummaries.push({
        id: e.id,
        name: e.name,
        min: vec3ToObj(e.box.min),
        max: vec3ToObj(e.box.max),
        size: vec3ToObj(e.size),
        center: vec3ToObj(e.center)
      });

      if (e.box.min.y > groundY + tolerance) {
        floatingObjects.push({
          id: e.id,
          name: e.name,
          min_y: round3(e.box.min.y),
          float_height: round3(e.box.min.y - groundY)
        });
      } else if (e.box.min.y < groundY - tolerance) {
        belowGroundObjects.push({
          id: e.id,
          name: e.name,
          min_y: round3(e.box.min.y),
          penetration_depth: round3(groundY - e.box.min.y)
        });
      }
    }

    const overlaps = [];
    for (let i = 0; i < entries.length; i++) {
      for (let j = i + 1; j < entries.length; j++) {
        const a = entries[i];
        const b = entries[j];
        const ox = Math.min(a.box.max.x, b.box.max.x) - Math.max(a.box.min.x, b.box.min.x);
        const oy = Math.min(a.box.max.y, b.box.max.y) - Math.max(a.box.min.y, b.box.min.y);
        const oz = Math.min(a.box.max.z, b.box.max.z) - Math.max(a.box.min.z, b.box.min.z);
        if (ox > tolerance && oy > tolerance && oz > tolerance) {
          overlaps.push({
            id_a: a.id,
            name_a: a.name,
            id_b: b.id,
            name_b: b.name,
            intersection_size: { x: round3(ox), y: round3(oy), z: round3(oz) },
            intersection_volume: round3(ox * oy * oz)
          });
        }
      }
    }

    let sceneBounds = null;
    if (!sceneBox.isEmpty()) {
      const sSize = new THREE.Vector3();
      const sCenter = new THREE.Vector3();
      sceneBox.getSize(sSize);
      sceneBox.getCenter(sCenter);
      sceneBounds = {
        min: vec3ToObj(sceneBox.min),
        max: vec3ToObj(sceneBox.max),
        size: vec3ToObj(sSize),
        center: vec3ToObj(sCenter)
      };
    }

    let pairMeasurement = null;
    const measurePair = payload.measure_pair ?? payload.measurePair;
    if (Array.isArray(measurePair) && measurePair.length === 2) {
      const recA = this.sceneManager.records.get(String(measurePair[0]));
      const recB = this.sceneManager.records.get(String(measurePair[1]));
      if (recA && recB) {
        const boxA = this.sceneManager.computeRecordWorldBox(recA);
        const boxB = this.sceneManager.computeRecordWorldBox(recB);
        if (boxA && boxB) {
          const centerA = new THREE.Vector3();
          const centerB = new THREE.Vector3();
          boxA.getCenter(centerA);
          boxB.getCenter(centerB);

          const gx = Math.max(0, boxA.min.x - boxB.max.x, boxB.min.x - boxA.max.x);
          const gy = Math.max(0, boxA.min.y - boxB.max.y, boxB.min.y - boxA.max.y);
          const gz = Math.max(0, boxA.min.z - boxB.max.z, boxB.min.z - boxA.max.z);
          const surfaceGap = Math.sqrt(gx * gx + gy * gy + gz * gz);
          const overlapping = gx === 0 && gy === 0 && gz === 0;

          pairMeasurement = {
            id_a: recA.id,
            name_a: recA.meta.name,
            id_b: recB.id,
            name_b: recB.meta.name,
            center_distance: round3(centerA.distanceTo(centerB)),
            surface_gap: round3(surfaceGap),
            axis_gaps: { x: round3(gx), y: round3(gy), z: round3(gz) },
            overlapping
          };
        }
      }
    }

    return {
      analyzed_count: entries.length,
      ground_y: round3(groundY),
      tolerance: round3(tolerance),
      scene_bounds: sceneBounds,
      floating_objects: floatingObjects,
      below_ground_objects: belowGroundObjects,
      overlaps,
      pair_measurement: pairMeasurement,
      objects: objectSummaries
    };
  }
}
