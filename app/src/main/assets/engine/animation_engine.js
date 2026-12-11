import * as THREE from 'three';

const DEG_TO_RAD = Math.PI / 180;
const RAD_TO_DEG = 180 / Math.PI;

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function round3(v) {
  return Math.round((Number(v) || 0) * 1000) / 1000;
}

function sanitizeHex(hex, fallback = '#FFFFFF') {
  if (typeof hex !== 'string') return fallback;
  const trimmed = hex.trim();
  const normalized = trimmed.startsWith('#') ? trimmed : `#${trimmed}`;
  return /^#[0-9A-Fa-f]{6}$/.test(normalized) ? normalized.toUpperCase() : fallback;
}

function parseVec3Value(val, fallback = { x: 0, y: 0, z: 0 }) {
  if (Array.isArray(val) && val.length >= 3) {
    return {
      x: Number(val[0]) || 0,
      y: Number(val[1]) || 0,
      z: Number(val[2]) || 0
    };
  }
  if (val && typeof val === 'object') {
    return {
      x: Number(val.x) || 0,
      y: Number(val.y) || 0,
      z: Number(val.z) || 0
    };
  }
  return { ...fallback };
}

function mulberry32(seed) {
  let a = (seed >>> 0) || 1;
  return function () {
    a |= 0;
    a = (a + 0x6D2B79F5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function cubicBezier1D(p1x, p1y, p2x, p2y, t) {
  const u = clamp(t, 0, 1, 0);
  if (u <= 0) return 0;
  if (u >= 1) return 1;
  // Solve x(s) = u via Newton-Raphson then bisect fallback
  let s = u;
  for (let i = 0; i < 6; i++) {
    const inv = 1 - s;
    const x = 3 * inv * inv * s * p1x + 3 * inv * s * s * p2x + s * s * s;
    const dx = 3 * inv * inv * p1x + 6 * inv * s * (p2x - p1x) + 3 * s * s * (1 - p2x);
    if (Math.abs(x - u) < 1e-4) break;
    if (Math.abs(dx) < 1e-5) break;
    s = clamp(s - (x - u) / dx, 0, 1, s);
  }
  const inv = 1 - s;
  return 3 * inv * inv * s * p1y + 3 * inv * s * s * p2y + s * s * s;
}

export function applyEasing(t, easing = 'linear', bezier = null) {
  const x = clamp(t, 0, 1, 0);
  switch (String(easing || 'linear').toLowerCase()) {
    case 'step':
      return x >= 1 ? 1 : 0;
    case 'ease_in':
      return x * x * x;
    case 'ease_out':
      return 1 - Math.pow(1 - x, 3);
    case 'ease_in_out':
      return x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
    case 'bounce': {
      const n1 = 7.5625;
      const d1 = 2.75;
      if (x < 1 / d1) {
        return n1 * x * x;
      } else if (x < 2 / d1) {
        const y = x - 1.5 / d1;
        return n1 * y * y + 0.75;
      } else if (x < 2.5 / d1) {
        const y = x - 2.25 / d1;
        return n1 * y * y + 0.9375;
      } else {
        const y = x - 2.625 / d1;
        return n1 * y * y + 0.984375;
      }
    }
    case 'elastic': {
      if (x === 0 || x === 1) return x;
      const c4 = (2 * Math.PI) / 3;
      return Math.pow(2, -10 * x) * Math.sin((x * 10 - 0.75) * c4) + 1;
    }
    case 'cubic_bezier': {
      const pts = Array.isArray(bezier) && bezier.length >= 4
        ? bezier.map((n, idx) => clamp(n, idx % 2 === 0 ? 0 : -2, idx % 2 === 0 ? 1 : 3, 0.5))
        : [0.42, 0.0, 0.58, 1.0];
      return cubicBezier1D(pts[0], pts[1], pts[2], pts[3], x);
    }
    case 'linear':
    default:
      return x;
  }
}

export const SUPPORTED_PROPERTIES = new Set([
  'position',
  'rotation',
  'scale',
  'visibility',
  'material.color',
  'material.emissiveIntensity',
  'material.opacity',
  'light.intensity',
  'light.color',
  'camera.position',
  'camera.look_at',
  'camera.fov'
]);

const VALID_EASINGS = new Set([
  'linear',
  'ease_in',
  'ease_out',
  'ease_in_out',
  'bounce',
  'elastic',
  'step',
  'cubic_bezier'
]);

function normalizePropertyName(targetId, rawProp) {
  let p = String(rawProp || '').trim();
  if (p === 'material.baseColor') p = 'material.color';
  if (p === 'camera.lookAt') p = 'camera.look_at';
  if (targetId === '__camera__' || targetId === 'camera') {
    if (p === 'position') p = 'camera.position';
    if (p === 'look_at' || p === 'lookAt') p = 'camera.look_at';
    if (p === 'fov') p = 'camera.fov';
  }
  return p;
}

function normalizeTargetId(rawTarget, prop) {
  if (prop.startsWith('camera.')) return '__camera__';
  if (!rawTarget || rawTarget === 'camera') return '__camera__';
  return String(rawTarget);
}

/**
 * Deterministic Keyframe Animation & Lightweight Rigging Engine.
 * Evaluates transforms (with Quaternion SLERP), PBR material colors/emissive/opacity,
 * lights, and camera parameters at any arbitrary frame index.
 */
export class AnimationEngine {
  constructor(deps) {
    this.sceneManager = deps.sceneManager;
    this.getCameraContext = deps.getCameraContext;
    this.orbitControls = deps.orbitControls;
    this.applyCameraImmediate = deps.applyCameraImmediate;
    this.onCameraFovChanged = deps.onCameraFovChanged || (() => {});

    this.fps = 30;
    this.startFrame = 0;
    this.endFrame = 120;
    this.currentFrame = 0;
    this.playbackTimeSec = 0;
    this.loop = true;
    this.playing = false;

    // Map<trackKey, { id, targetId, property, keyframes: Array<{frame, value, easing, bezier, easingExplicit}> }>
    this.tracks = new Map();

    // Reusable scratch objects for GC-free per-frame evaluation
    this._q0 = new THREE.Quaternion();
    this._q1 = new THREE.Quaternion();
    this._qOut = new THREE.Quaternion();
    this._e0 = new THREE.Euler(0, 0, 0, 'XYZ');
    this._e1 = new THREE.Euler(0, 0, 0, 'XYZ');
    this._c0 = new THREE.Color();
    this._c1 = new THREE.Color();
    this._camPosScratch = new THREE.Vector3();
    this._camTargetScratch = new THREE.Vector3();
  }

  _trackKey(targetId, property) {
    return `${targetId}::${property}`;
  }

  configureTimeline(config = {}) {
    if (config.fps !== undefined) {
      const f = Math.round(Number(config.fps));
      if ([24, 30, 60].includes(f)) {
        this.fps = f;
      } else if (Number.isFinite(f) && f >= 12 && f <= 120) {
        this.fps = f;
      }
    }
    if (config.startFrame !== undefined || config.start_frame !== undefined) {
      this.startFrame = Math.max(0, Math.round(Number(config.startFrame ?? config.start_frame) || 0));
    }
    if (config.endFrame !== undefined || config.end_frame !== undefined) {
      this.endFrame = Math.max(
        this.startFrame + 1,
        Math.round(Number(config.endFrame ?? config.end_frame) || 120)
      );
    }
    if (config.loop !== undefined) {
      this.loop = Boolean(config.loop);
    }

    const action = config.action ? String(config.action).toLowerCase() : null;
    if (action === 'play') {
      this.playing = true;
    } else if (action === 'pause') {
      this.playing = false;
    } else if (action === 'stop') {
      this.playing = false;
      this.currentFrame = this.startFrame;
      this.playbackTimeSec = 0;
      this.evaluateAtFrame(this.startFrame);
    } else if (config.playing !== undefined) {
      this.playing = Boolean(config.playing);
    }

    const targetFrame = config.currentFrame ?? config.current_frame ?? config.seek_frame ?? config.seekFrame;
    if (targetFrame !== undefined && targetFrame !== null) {
      this.seekToFrame(targetFrame);
    } else {
      this.currentFrame = clamp(this.currentFrame, this.startFrame, this.endFrame, this.startFrame);
    }

    return this.getTimelineSummary();
  }

  seekToFrame(frame) {
    const clamped = clamp(Number(frame), this.startFrame, this.endFrame, this.startFrame);
    this.currentFrame = clamped;
    this.playbackTimeSec = (clamped - this.startFrame) / Math.max(this.fps, 1);
    this.evaluateAtFrame(clamped);
    return clamped;
  }

  advancePlayback(dtSec) {
    if (!this.playing) return false;
    const span = Math.max(1, this.endFrame - this.startFrame);
    this.playbackTimeSec += Math.max(0, dtSec);
    let nextFrame = this.startFrame + this.playbackTimeSec * this.fps;

    if (nextFrame >= this.endFrame) {
      if (this.loop) {
        const wrapped = ((nextFrame - this.startFrame) % span) + this.startFrame;
        nextFrame = wrapped;
        this.playbackTimeSec = (wrapped - this.startFrame) / Math.max(this.fps, 1);
      } else {
        nextFrame = this.endFrame;
        this.playing = false;
        this.playbackTimeSec = span / Math.max(this.fps, 1);
      }
    }

    this.currentFrame = nextFrame;
    this.evaluateAtFrame(nextFrame);
    return true;
  }

  _normalizeKeyframeValue(property, rawValue) {
    switch (property) {
      case 'position':
      case 'rotation':
      case 'camera.position':
      case 'camera.look_at':
        return parseVec3Value(rawValue, { x: 0, y: 0, z: 0 });
      case 'scale':
        return parseVec3Value(rawValue, { x: 1, y: 1, z: 1 });
      case 'visibility':
        return Boolean(typeof rawValue === 'number' ? rawValue > 0.5 : rawValue);
      case 'material.color':
      case 'light.color':
        return sanitizeHex(String(rawValue || '#FFFFFF'), '#FFFFFF');
      case 'material.emissiveIntensity':
        return clamp(rawValue, 0, 10, 0);
      case 'material.opacity':
        return clamp(rawValue, 0.01, 1, 1);
      case 'light.intensity':
        return clamp(rawValue, 0, 20, 1);
      case 'camera.fov':
        return clamp(rawValue, 15, 110, 50);
      default:
        return rawValue;
    }
  }

  _readCurrentPropertyValue(targetId, property) {
    if (property.startsWith('camera.')) {
      const ctx = this.getCameraContext();
      if (property === 'camera.position') {
        return {
          x: round3(ctx.activeCamera.position.x),
          y: round3(ctx.activeCamera.position.y),
          z: round3(ctx.activeCamera.position.z)
        };
      }
      if (property === 'camera.look_at') {
        return {
          x: round3(this.orbitControls.target.x),
          y: round3(this.orbitControls.target.y),
          z: round3(this.orbitControls.target.z)
        };
      }
      if (property === 'camera.fov') {
        return round3(ctx.perspCamera.fov);
      }
      return null;
    }

    const rec = this.sceneManager.records.get(targetId);
    if (!rec) return null;

    switch (property) {
      case 'position':
        return {
          x: round3(rec.object3d.position.x),
          y: round3(rec.object3d.position.y),
          z: round3(rec.object3d.position.z)
        };
      case 'rotation':
        return {
          x: round3(rec.object3d.rotation.x * RAD_TO_DEG),
          y: round3(rec.object3d.rotation.y * RAD_TO_DEG),
          z: round3(rec.object3d.rotation.z * RAD_TO_DEG)
        };
      case 'scale':
        return {
          x: round3(rec.object3d.scale.x),
          y: round3(rec.object3d.scale.y),
          z: round3(rec.object3d.scale.z)
        };
      case 'visibility':
        return Boolean(rec.object3d.visible);
      case 'material.color':
        return rec.meta.material?.baseColor || '#8FA3B8';
      case 'material.emissiveIntensity':
        return round3(rec.meta.material?.emissiveIntensity ?? 0);
      case 'material.opacity':
        return round3(rec.meta.material?.opacity ?? 1);
      case 'light.intensity':
        return round3(rec.meta.light?.intensity ?? 1);
      case 'light.color':
        return rec.meta.light?.color || '#FFFFFF';
      default:
        return null;
    }
  }

  /**
   * Captures current TRS keyframes on an object at the current frame (UI diamond button).
   */
  captureObjectKeyframesAtCurrentFrame(objectId, properties = ['position', 'rotation', 'scale']) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec) throw new Error(`Object '${objectId || ''}' not found for keyframing`);
    const frame = Math.round(this.currentFrame);
    const items = [];
    for (const prop of properties) {
      const val = this._readCurrentPropertyValue(objectId, prop);
      if (val !== null) {
        items.push({
          targetId: objectId,
          property: prop,
          frame,
          value: val,
          easing: 'ease_in_out'
        });
      }
    }
    return this.setKeyframesBatch(items);
  }

  removeKeyframesAtFrame(objectId, frame = this.currentFrame) {
    const targetFrame = Math.round(Number(frame));
    let removed = 0;
    for (const [key, track] of this.tracks.entries()) {
      if (objectId && track.targetId !== objectId) continue;
      const before = track.keyframes.length;
      track.keyframes = track.keyframes.filter((kf) => Math.abs(kf.frame - targetFrame) > 0.01);
      removed += before - track.keyframes.length;
      if (track.keyframes.length === 0) {
        this.tracks.delete(key);
      }
    }
    return removed;
  }

  setKeyframesBatch(keyframesList = [], opts = {}) {
    if (!Array.isArray(keyframesList) || keyframesList.length === 0) {
      throw new Error('keyframes array must be non-empty');
    }
    const defaultTargetId = opts.target_id || opts.targetId || this.sceneManager.activeObjectId;
    let updatedCount = 0;

    for (let i = 0; i < keyframesList.length; i++) {
      const raw = keyframesList[i];
      if (!raw || typeof raw !== 'object') {
        throw new Error(`Invalid keyframe entry at index ${i}`);
      }
      const rawTarget = raw.target_id || raw.targetId || defaultTargetId;
      const property = normalizePropertyName(rawTarget, raw.property);
      if (!SUPPORTED_PROPERTIES.has(property)) {
        throw new Error(`Unsupported animation property '${raw.property}' at index ${i}`);
      }
      const targetId = normalizeTargetId(rawTarget, property);
      if (targetId !== '__camera__' && !this.sceneManager.records.has(targetId)) {
        throw new Error(`Animation target object '${targetId}' not found (index ${i})`);
      }

      const frame = Math.max(0, Math.round(Number(raw.frame) || 0));
      if (frame > this.endFrame) {
        this.endFrame = frame;
      }

      const easingExplicit = typeof raw.easing === 'string' && VALID_EASINGS.has(raw.easing.toLowerCase());
      const easing = easingExplicit ? raw.easing.toLowerCase() : 'linear';
      const bezier = Array.isArray(raw.bezier) ? raw.bezier.slice(0, 4).map(Number) : null;
      const value = this._normalizeKeyframeValue(property, raw.value);

      const key = this._trackKey(targetId, property);
      let track = this.tracks.get(key);
      if (!track) {
        track = { id: key, targetId, property, keyframes: [] };
        this.tracks.set(key, track);
      }

      const existingIdx = track.keyframes.findIndex((kf) => kf.frame === frame);
      const entry = { frame, value, easing, bezier, easingExplicit };
      if (existingIdx >= 0) {
        track.keyframes[existingIdx] = entry;
      } else {
        track.keyframes.push(entry);
        track.keyframes.sort((a, b) => a.frame - b.frame);
      }
      updatedCount += 1;
    }

    this.evaluateAtFrame(this.currentFrame);
    return { updatedCount, trackCount: this.tracks.size };
  }

  _interpolateTrackValue(track, frame) {
    const kfs = track.keyframes;
    if (!kfs || kfs.length === 0) return null;
    if (kfs.length === 1 || frame <= kfs[0].frame) {
      return kfs[0].value;
    }
    const last = kfs[kfs.length - 1];
    if (frame >= last.frame) {
      return last.value;
    }

    // Binary or linear search for enclosing segment
    let k0 = kfs[0];
    let k1 = kfs[1];
    for (let i = 0; i < kfs.length - 1; i++) {
      if (frame >= kfs[i].frame && frame <= kfs[i + 1].frame) {
        k0 = kfs[i];
        k1 = kfs[i + 1];
        break;
      }
    }

    const span = Math.max(1e-5, k1.frame - k0.frame);
    const rawT = clamp((frame - k0.frame) / span, 0, 1, 0);
    const segEasing = k0.easingExplicit
      ? k0.easing
      : (k1.easingExplicit ? k1.easing : (k0.easing || 'linear'));
    const segBezier = k0.easingExplicit ? k0.bezier : (k1.bezier || k0.bezier);
    const alpha = applyEasing(rawT, segEasing, segBezier);

    const prop = track.property;
    if (prop === 'visibility') {
      return rawT >= 1 ? Boolean(k1.value) : Boolean(k0.value);
    }

    if (prop === 'rotation') {
      this._e0.set(
        k0.value.x * DEG_TO_RAD,
        k0.value.y * DEG_TO_RAD,
        k0.value.z * DEG_TO_RAD,
        'XYZ'
      );
      this._e1.set(
        k1.value.x * DEG_TO_RAD,
        k1.value.y * DEG_TO_RAD,
        k1.value.z * DEG_TO_RAD,
        'XYZ'
      );
      this._q0.setFromEuler(this._e0);
      this._q1.setFromEuler(this._e1);
      this._qOut.slerpQuaternions(this._q0, this._q1, alpha);
      return this._qOut;
    }

    if (prop === 'position' || prop === 'scale' || prop === 'camera.position' || prop === 'camera.look_at') {
      return {
        x: k0.value.x + (k1.value.x - k0.value.x) * alpha,
        y: k0.value.y + (k1.value.y - k0.value.y) * alpha,
        z: k0.value.z + (k1.value.z - k0.value.z) * alpha
      };
    }

    if (prop === 'material.color' || prop === 'light.color') {
      this._c0.set(k0.value);
      this._c1.set(k1.value);
      this._c0.lerp(this._c1, alpha);
      return `#${this._c0.getHexString().toUpperCase()}`;
    }

    // Scalar float (emissiveIntensity, opacity, light.intensity, camera.fov)
    const v0 = Number(k0.value) || 0;
    const v1 = Number(k1.value) || 0;
    return v0 + (v1 - v0) * alpha;
  }

  evaluateAtFrame(frame = this.currentFrame) {
    const f = clamp(Number(frame), 0, Math.max(this.endFrame, 1), 0);
    this.currentFrame = f;

    let camPos = null;
    let camLook = null;
    let camFov = null;

    for (const track of this.tracks.values()) {
      const val = this._interpolateTrackValue(track, f);
      if (val === null || val === undefined) continue;

      if (track.targetId === '__camera__') {
        if (track.property === 'camera.position') camPos = val;
        else if (track.property === 'camera.look_at') camLook = val;
        else if (track.property === 'camera.fov') camFov = val;
        continue;
      }

      const rec = this.sceneManager.records.get(track.targetId);
      if (!rec) continue;

      switch (track.property) {
        case 'position':
          rec.object3d.position.set(val.x, val.y, val.z);
          rec.object3d.updateMatrixWorld(true);
          break;
        case 'rotation':
          rec.object3d.quaternion.copy(val);
          rec.object3d.updateMatrixWorld(true);
          break;
        case 'scale':
          rec.object3d.scale.set(
            Math.abs(val.x) < 0.001 ? 0.001 : val.x,
            Math.abs(val.y) < 0.001 ? 0.001 : val.y,
            Math.abs(val.z) < 0.001 ? 0.001 : val.z
          );
          rec.object3d.updateMatrixWorld(true);
          break;
        case 'visibility':
          rec.meta.visible = Boolean(val);
          rec.object3d.visible = Boolean(val);
          break;
        case 'material.color':
          if (rec.object3d.isMesh && rec.meta.material) {
            rec.meta.material.baseColor = val;
            rec.meta.color = val;
            if (rec.object3d.material && rec.object3d.material.color && this.sceneManager.shadingMode === 'material') {
              rec.object3d.material.color.set(val);
            }
          }
          break;
        case 'material.emissiveIntensity':
          if (rec.object3d.isMesh && rec.meta.material) {
            rec.meta.material.emissiveIntensity = clamp(val, 0, 10, 0);
            if (rec.object3d.material && 'emissiveIntensity' in rec.object3d.material) {
              rec.object3d.material.emissiveIntensity = rec.meta.material.emissiveIntensity;
            }
          }
          break;
        case 'material.opacity':
          if (rec.object3d.isMesh && rec.meta.material) {
            const op = clamp(val, 0.01, 1, 1);
            rec.meta.material.opacity = op;
            rec.meta.material.transparent = op < 0.99 || rec.meta.material.transparent;
            if (rec.object3d.material) {
              rec.object3d.material.opacity = op;
              rec.object3d.material.transparent = rec.meta.material.transparent;
              rec.object3d.material.needsUpdate = true;
            }
          }
          break;
        case 'light.intensity':
          if (rec.lightInstance && rec.meta.light) {
            const inten = clamp(val, 0, 20, 1);
            rec.meta.light.intensity = inten;
            rec.lightInstance.intensity = inten;
          }
          break;
        case 'light.color':
          if (rec.lightInstance && rec.meta.light) {
            rec.meta.light.color = val;
            rec.meta.color = val;
            rec.lightInstance.color.set(val);
            if (rec.lightVisual?.userData?.bulbMesh?.material) {
              rec.lightVisual.userData.bulbMesh.material.color.set(val);
            }
          }
          break;
      }
    }

    if (camFov !== null) {
      const ctx = this.getCameraContext();
      ctx.perspCamera.fov = clamp(camFov, 15, 110, 50);
      ctx.perspCamera.updateProjectionMatrix();
      this.onCameraFovChanged(ctx.perspCamera.fov);
    }

    if (camPos || camLook) {
      const ctx = this.getCameraContext();
      const nextPos = camPos
        ? this._camPosScratch.set(camPos.x, camPos.y, camPos.z)
        : ctx.activeCamera.position;
      const nextLook = camLook
        ? this._camTargetScratch.set(camLook.x, camLook.y, camLook.z)
        : this.orbitControls.target;
      this.applyCameraImmediate(nextPos, nextLook, ctx.activeCameraLabel);
    }
  }

  /**
   * Shifts an object's local origin/pivot without changing the world position of its geometry vertices.
   */
  setPivot(objectId, pivotSpec = 'bottom_center') {
    const targetId = objectId || this.sceneManager.activeObjectId;
    const rec = this.sceneManager.records.get(targetId);
    if (!rec) throw new Error(`Object '${targetId || ''}' not found`);

    if (!rec.editableMesh || !rec.object3d.isMesh) {
      throw new Error('Pivot shifting currently requires a mesh object');
    }

    const verts = rec.editableMesh.vertices;
    if (!verts || verts.length === 0) {
      throw new Error('Object has no vertices to compute pivot');
    }

    const box = new THREE.Box3();
    for (const v of verts) {
      box.expandByPoint(new THREE.Vector3(v.x, v.y, v.z));
    }
    const center = new THREE.Vector3();
    box.getCenter(center);

    let localPivot = new THREE.Vector3();
    if (typeof pivotSpec === 'string') {
      const mode = pivotSpec.trim().toLowerCase();
      if (mode === 'center') {
        localPivot.copy(center);
      } else if (mode === 'top_center') {
        localPivot.set(center.x, box.max.y, center.z);
      } else if (mode === 'bottom_center') {
        localPivot.set(center.x, box.min.y, center.z);
      } else {
        throw new Error(`Unsupported pivot preset '${pivotSpec}'. Use bottom_center, center, top_center, or [x,y,z].`);
      }
    } else {
      const parsed = parseVec3Value(pivotSpec, { x: 0, y: 0, z: 0 });
      localPivot.set(parsed.x, parsed.y, parsed.z);
    }

    // Shift vertices in local space so new local origin sits at localPivot
    for (const v of verts) {
      v.x -= localPivot.x;
      v.y -= localPivot.y;
      v.z -= localPivot.z;
    }

    // Compensate object3d position in parent space (scaled & rotated delta)
    const worldDelta = localPivot.clone()
      .multiply(rec.object3d.scale)
      .applyQuaternion(rec.object3d.quaternion);
    rec.object3d.position.add(worldDelta);
    rec.object3d.updateMatrixWorld(true);

    this.sceneManager.rebuildMeshGeometry(rec);
    this.sceneManager.refreshAllSelectionVisuals();

    return {
      objectId: rec.id,
      pivot: pivotSpec,
      localOffsetApplied: { x: round3(localPivot.x), y: round3(localPivot.y), z: round3(localPivot.z) },
      newPosition: {
        x: round3(rec.object3d.position.x),
        y: round3(rec.object3d.position.y),
        z: round3(rec.object3d.position.z)
      }
    };
  }

  /**
   * Creates a lightweight hierarchical Joint/Bone node and optionally parents child objects under it.
   */
  createJoint(payload = {}) {
    const pos = parseVec3Value(payload.position, { x: 0, y: 0, z: 0 });
    const showHelper = payload.show_helper !== undefined
      ? Boolean(payload.show_helper)
      : (payload.showHelper !== undefined ? Boolean(payload.showHelper) : true);

    const rec = this.sceneManager.addPrimitive({
      type: 'joint',
      name: payload.name || undefined,
      position: pos,
      showHelper,
      select: true
    });

    const parentId = payload.parent_id ?? payload.parentId ?? null;
    if (parentId) {
      this.sceneManager.setParent(rec.id, parentId);
    }

    const childIds = Array.isArray(payload.child_ids)
      ? payload.child_ids
      : (Array.isArray(payload.childIds) ? payload.childIds : []);
    const attachedChildren = [];
    for (const cid of childIds) {
      if (this.sceneManager.setParent(cid, rec.id)) {
        attachedChildren.push(cid);
      }
    }

    this.sceneManager.refreshAllSelectionVisuals();
    return {
      jointId: rec.id,
      name: rec.meta.name,
      parentId: rec.meta.parentId,
      attachedChildren
    };
  }

  /**
   * Bakes high-level procedural motion presets into inspectable keyframes.
   */
  applyMotionPreset(payload = {}) {
    const preset = String(payload.preset || '').trim().toLowerCase();
    const targetId = payload.target_id || payload.targetId || this.sceneManager.activeObjectId;
    const fStart = Math.max(0, Math.round(Number(payload.start_frame ?? payload.startFrame ?? this.startFrame) || 0));
    const fEnd = Math.max(fStart + 2, Math.round(Number(payload.end_frame ?? payload.endFrame ?? this.endFrame) || 120));
    if (fEnd > this.endFrame) this.endFrame = fEnd;

    const params = payload.params && typeof payload.params === 'object' ? payload.params : payload;
    const keyframes = [];

    if (preset === 'turntable') {
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('turntable preset requires a valid target_id');
      }
      const rec = this.sceneManager.records.get(targetId);
      const axis = String(params.axis || 'y').toLowerCase();
      const cycles = clamp(params.cycles, 0.25, 20, 1);
      const dir = params.reverse ? -1 : 1;
      const baseRot = {
        x: rec.object3d.rotation.x * RAD_TO_DEG,
        y: rec.object3d.rotation.y * RAD_TO_DEG,
        z: rec.object3d.rotation.z * RAD_TO_DEG
      };
      // Sample 4 intermediate steps (every 90 deg per cycle) so quaternion SLERP rotates cleanly >180 deg!
      const totalSteps = Math.max(4, Math.ceil(cycles * 4));
      for (let i = 0; i <= totalSteps; i++) {
        const u = i / totalSteps;
        const frame = Math.round(fStart + (fEnd - fStart) * u);
        const angle = 360 * cycles * u * dir;
        const val = { ...baseRot };
        val[axis] = (baseRot[axis] || 0) + angle;
        keyframes.push({ target_id: targetId, property: 'rotation', frame, value: val, easing: 'linear' });
      }
    } else if (preset === 'orbit_around') {
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('orbit_around preset requires a valid target_id');
      }
      const rec = this.sceneManager.records.get(targetId);
      const center = params.center_object_id && this.sceneManager.records.has(params.center_object_id)
        ? parseVec3Value(this.sceneManager.records.get(params.center_object_id).object3d.position)
        : parseVec3Value(params.center, { x: 0, y: rec.object3d.position.y, z: 0 });
      const radius = clamp(
        params.radius,
        0.2,
        50,
        Math.max(1.5, Math.hypot(rec.object3d.position.x - center.x, rec.object3d.position.z - center.z))
      );
      const cycles = clamp(params.cycles, 0.25, 12, 1);
      const faceCenter = Boolean(params.face_center ?? params.faceCenter);
      const steps = Math.max(12, Math.round(cycles * 24));
      for (let i = 0; i <= steps; i++) {
        const u = i / steps;
        const frame = Math.round(fStart + (fEnd - fStart) * u);
        const theta = Math.PI * 2 * cycles * u;
        const px = center.x + Math.cos(theta) * radius;
        const pz = center.z + Math.sin(theta) * radius;
        keyframes.push({
          target_id: targetId,
          property: 'position',
          frame,
          value: { x: round3(px), y: round3(rec.object3d.position.y), z: round3(pz) },
          easing: 'linear'
        });
        if (faceCenter) {
          const yawDeg = Math.atan2(center.x - px, center.z - pz) * RAD_TO_DEG;
          keyframes.push({
            target_id: targetId,
            property: 'rotation',
            frame,
            value: { x: 0, y: round3(yawDeg), z: 0 },
            easing: 'linear'
          });
        }
      }
    } else if (preset === 'bob_float') {
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('bob_float preset requires a valid target_id');
      }
      const rec = this.sceneManager.records.get(targetId);
      const basePos = { x: rec.object3d.position.x, y: rec.object3d.position.y, z: rec.object3d.position.z };
      const amplitude = clamp(params.amplitude, 0.02, 10, 0.35);
      const cycles = clamp(params.cycles, 0.5, 20, 2);
      const axis = String(params.axis || 'y').toLowerCase();
      const halfCycles = Math.max(2, Math.round(cycles * 2));
      for (let i = 0; i <= halfCycles; i++) {
        const u = i / halfCycles;
        const frame = Math.round(fStart + (fEnd - fStart) * u);
        const offset = i === 0 || i === halfCycles ? 0 : (i % 2 === 1 ? amplitude : -amplitude);
        const val = { ...basePos };
        val[axis] = round3(basePos[axis] + offset);
        keyframes.push({ target_id: targetId, property: 'position', frame, value: val, easing: 'ease_in_out' });
      }
    } else if (preset === 'shake_vibrate') {
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('shake_vibrate preset requires a valid target_id');
      }
      const rec = this.sceneManager.records.get(targetId);
      const basePos = { x: rec.object3d.position.x, y: rec.object3d.position.y, z: rec.object3d.position.z };
      const amplitude = clamp(params.amplitude, 0.01, 2, 0.14);
      const decay = params.decay !== undefined ? Boolean(params.decay) : true;
      const rng = mulberry32((Number(params.seed) || 1337) + targetId.length * 31);
      const stepFrames = Math.max(1, Math.round(clamp(params.step_frames, 1, 6, 2)));
      for (let f = fStart; f <= fEnd; f += stepFrames) {
        const u = (f - fStart) / Math.max(1, fEnd - fStart);
        const env = decay ? (1 - u) : 1;
        const isLast = f + stepFrames > fEnd;
        const dx = isLast ? 0 : (rng() * 2 - 1) * amplitude * env;
        const dy = isLast ? 0 : (rng() * 2 - 1) * amplitude * env;
        const dz = isLast ? 0 : (rng() * 2 - 1) * amplitude * env;
        keyframes.push({
          target_id: targetId,
          property: 'position',
          frame: f,
          value: { x: round3(basePos.x + dx), y: round3(basePos.y + dy), z: round3(basePos.z + dz) },
          easing: 'linear'
        });
      }
      keyframes.push({ target_id: targetId, property: 'position', frame: fEnd, value: basePos, easing: 'linear' });
    } else if (preset === 'follow_path_bezier') {
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('follow_path_bezier preset requires a valid target_id');
      }
      const rawPts = Array.isArray(params.control_points) ? params.control_points : [];
      if (rawPts.length < 3) {
        throw new Error('follow_path_bezier requires params.control_points with at least 3 3D points');
      }
      const p0 = new THREE.Vector3(...Object.values(parseVec3Value(rawPts[0])));
      const p1 = new THREE.Vector3(...Object.values(parseVec3Value(rawPts[1])));
      const p2 = new THREE.Vector3(...Object.values(parseVec3Value(rawPts[2])));
      const p3 = rawPts.length >= 4 ? new THREE.Vector3(...Object.values(parseVec3Value(rawPts[3]))) : null;
      const curve = p3
        ? new THREE.CubicBezierCurve3(p0, p1, p2, p3)
        : new THREE.QuadraticBezierCurve3(p0, p1, p2);
      const alignToPath = Boolean(params.align_to_path ?? params.alignToPath);
      const samples = clamp(params.samples, 6, 48, 16);
      const easing = params.easing && VALID_EASINGS.has(params.easing) ? params.easing : 'ease_in_out';

      const lookMat = new THREE.Matrix4();
      const quat = new THREE.Quaternion();
      const euler = new THREE.Euler(0, 0, 0, 'XYZ');
      const upVec = new THREE.Vector3(0, 1, 0);

      for (let i = 0; i <= samples; i++) {
        const u = i / samples;
        const frame = Math.round(fStart + (fEnd - fStart) * u);
        const pt = curve.getPoint(u);
        keyframes.push({
          target_id: targetId,
          property: 'position',
          frame,
          value: { x: round3(pt.x), y: round3(pt.y), z: round3(pt.z) },
          easing: i === 0 ? easing : 'linear'
        });
        if (alignToPath) {
          const tan = curve.getTangent(u).normalize();
          const targetPt = pt.clone().add(tan);
          lookMat.lookAt(targetPt, pt, upVec);
          quat.setFromRotationMatrix(lookMat);
          euler.setFromQuaternion(quat, 'XYZ');
          keyframes.push({
            target_id: targetId,
            property: 'rotation',
            frame,
            value: {
              x: round3(euler.x * RAD_TO_DEG),
              y: round3(euler.y * RAD_TO_DEG),
              z: round3(euler.z * RAD_TO_DEG)
            },
            easing: 'linear'
          });
        }
      }
    } else if (preset === 'recoil_punch') {
      if (!targetId || !this.sceneManager.records.has(targetId)) {
        throw new Error('recoil_punch preset requires a valid target_id');
      }
      const rec = this.sceneManager.records.get(targetId);
      const basePos = { x: rec.object3d.position.x, y: rec.object3d.position.y, z: rec.object3d.position.z };
      const baseScale = { x: rec.object3d.scale.x, y: rec.object3d.scale.y, z: rec.object3d.scale.z };
      const strength = clamp(params.strength, 0.05, 5, 0.6);
      const dirVec = parseVec3Value(params.direction, { x: 0, y: 0, z: -1 });
      const peakFrame = Math.min(fEnd - 1, fStart + Math.max(2, Math.round((fEnd - fStart) * 0.2)));
      const settleFrame = Math.min(fEnd, peakFrame + Math.max(4, Math.round((fEnd - fStart) * 0.6)));

      keyframes.push(
        { target_id: targetId, property: 'position', frame: fStart, value: basePos, easing: 'ease_out' },
        {
          target_id: targetId,
          property: 'position',
          frame: peakFrame,
          value: {
            x: round3(basePos.x + dirVec.x * strength),
            y: round3(basePos.y + dirVec.y * strength),
            z: round3(basePos.z + dirVec.z * strength)
          },
          easing: 'ease_in_out'
        },
        { target_id: targetId, property: 'position', frame: settleFrame, value: basePos, easing: 'ease_in_out' },
        { target_id: targetId, property: 'scale', frame: fStart, value: baseScale, easing: 'ease_out' },
        {
          target_id: targetId,
          property: 'scale',
          frame: peakFrame,
          value: { x: round3(baseScale.x * 1.18), y: round3(baseScale.y * 0.84), z: round3(baseScale.z * 1.18) },
          easing: 'ease_in_out'
        },
        { target_id: targetId, property: 'scale', frame: settleFrame, value: baseScale, easing: 'ease_in_out' }
      );
    } else if (preset === 'camera_dolly_zoom') {
      const ctx = this.getCameraContext();
      const targetLook = params.target_object_id && this.sceneManager.records.has(params.target_object_id)
        ? parseVec3Value(this.sceneManager.records.get(params.target_object_id).object3d.position)
        : parseVec3Value(params.look_at, parseVec3Value(this.orbitControls.target));
      const startPos = ctx.activeCamera.position.clone();
      const lookVec = new THREE.Vector3(targetLook.x, targetLook.y, targetLook.z);
      const dir = startPos.clone().sub(lookVec);
      const startDist = Math.max(1.5, dir.length());
      dir.normalize();

      const startFov = clamp(params.start_fov ?? ctx.perspCamera.fov, 18, 95, 45);
      const endFov = clamp(params.end_fov, 18, 95, startFov > 50 ? 28 : 72);
      // Constant subject half-height H = dist * tan(fov / 2) => newDist = H / tan(newFov / 2)
      const subjectHalfH = startDist * Math.tan((startFov * DEG_TO_RAD) * 0.5);
      const samples = 10;

      for (let i = 0; i <= samples; i++) {
        const u = i / samples;
        const easeU = applyEasing(u, 'ease_in_out');
        const frame = Math.round(fStart + (fEnd - fStart) * u);
        const fov = startFov + (endFov - startFov) * easeU;
        const dist = clamp(subjectHalfH / Math.max(0.08, Math.tan((fov * DEG_TO_RAD) * 0.5)), 1.2, 60, startDist);
        const camP = lookVec.clone().addScaledVector(dir, dist);
        keyframes.push(
          { target_id: '__camera__', property: 'camera.look_at', frame, value: targetLook, easing: 'linear' },
          {
            target_id: '__camera__',
            property: 'camera.position',
            frame,
            value: { x: round3(camP.x), y: round3(camP.y), z: round3(camP.z) },
            easing: 'linear'
          },
          { target_id: '__camera__', property: 'camera.fov', frame, value: round3(fov), easing: 'linear' }
        );
      }
    } else {
      throw new Error(
        `Unsupported motion preset '${preset}'. Valid: turntable, orbit_around, bob_float, shake_vibrate, follow_path_bezier, recoil_punch, camera_dolly_zoom`
      );
    }

    const res = this.setKeyframesBatch(keyframes);
    return {
      preset,
      targetId: targetId || '__camera__',
      startFrame: fStart,
      endFrame: fEnd,
      keyframesBaked: keyframes.length,
      ...res
    };
  }

  /**
   * Builds Three.js AnimationClips for GLTFExporter (uses sampled SLERP quaternions for smooth curves in Blender/glTF viewers).
   */
  buildAnimationClips(clipName = 'MeshForgeAnimation') {
    const objectIds = new Set();
    for (const track of this.tracks.values()) {
      if (track.targetId && track.targetId !== '__camera__') {
        objectIds.add(track.targetId);
      }
    }
    if (objectIds.size === 0) return [];

    const fps = Math.max(1, this.fps);
    const step = 2; // sample every 2 frames for compact yet smooth baked curves (15 samples/sec at 30fps)
    const sampleFrames = [];
    for (let f = this.startFrame; f <= this.endFrame; f += step) {
      sampleFrames.push(f);
    }
    if (sampleFrames[sampleFrames.length - 1] !== this.endFrame) {
      sampleFrames.push(this.endFrame);
    }
    const times = sampleFrames.map((f) => (f - this.startFrame) / fps);
    const threeTracks = [];

    for (const objId of objectIds) {
      const rec = this.sceneManager.records.get(objId);
      if (!rec) continue;
      const nodeName = rec.meta.name;

      const posTrack = this.tracks.get(this._trackKey(objId, 'position'));
      if (posTrack) {
        const vals = [];
        for (const f of sampleFrames) {
          const v = this._interpolateTrackValue(posTrack, f);
          vals.push(v.x, v.y, v.z);
        }
        threeTracks.push(new THREE.VectorKeyframeTrack(`${nodeName}.position`, times, vals));
      }

      const rotTrack = this.tracks.get(this._trackKey(objId, 'rotation'));
      if (rotTrack) {
        const vals = [];
        for (const f of sampleFrames) {
          const q = this._interpolateTrackValue(rotTrack, f);
          vals.push(q.x, q.y, q.z, q.w);
        }
        threeTracks.push(new THREE.QuaternionKeyframeTrack(`${nodeName}.quaternion`, times, vals));
      }

      const scaleTrack = this.tracks.get(this._trackKey(objId, 'scale'));
      if (scaleTrack) {
        const vals = [];
        for (const f of sampleFrames) {
          const s = this._interpolateTrackValue(scaleTrack, f);
          vals.push(s.x, s.y, s.z);
        }
        threeTracks.push(new THREE.VectorKeyframeTrack(`${nodeName}.scale`, times, vals));
      }
    }

    if (threeTracks.length === 0) return [];
    const duration = Math.max(0.05, (this.endFrame - this.startFrame) / fps);
    return [new THREE.AnimationClip(clipName, duration, threeTracks)];
  }

  onObjectsDeleted(deletedIds = []) {
    if (!Array.isArray(deletedIds) || deletedIds.length === 0) return;
    const delSet = new Set(deletedIds);
    for (const [key, track] of this.tracks.entries()) {
      if (delSet.has(track.targetId)) {
        this.tracks.delete(key);
      }
    }
  }

  clearAll() {
    this.tracks.clear();
    this.playing = false;
    this.currentFrame = this.startFrame;
    this.playbackTimeSec = 0;
  }

  serialize() {
    const serializedTracks = [];
    for (const track of this.tracks.values()) {
      serializedTracks.push({
        targetId: track.targetId,
        property: track.property,
        keyframes: track.keyframes.map((kf) => ({
          frame: kf.frame,
          value: typeof kf.value === 'object' && kf.value !== null ? { ...kf.value } : kf.value,
          easing: kf.easing,
          bezier: kf.bezier ? [...kf.bezier] : null,
          easingExplicit: Boolean(kf.easingExplicit)
        }))
      });
    }
    return {
      fps: this.fps,
      startFrame: this.startFrame,
      endFrame: this.endFrame,
      currentFrame: round3(this.currentFrame),
      loop: this.loop,
      tracks: serializedTracks
    };
  }

  deserialize(data) {
    this.tracks.clear();
    this.playing = false;
    if (!data || typeof data !== 'object') {
      this.fps = 30;
      this.startFrame = 0;
      this.endFrame = 120;
      this.currentFrame = 0;
      this.loop = true;
      this.playbackTimeSec = 0;
      return;
    }

    this.fps = clamp(data.fps, 12, 120, 30);
    this.startFrame = Math.max(0, Math.round(Number(data.startFrame) || 0));
    this.endFrame = Math.max(this.startFrame + 1, Math.round(Number(data.endFrame) || 120));
    this.loop = data.loop !== undefined ? Boolean(data.loop) : true;
    this.currentFrame = clamp(data.currentFrame, this.startFrame, this.endFrame, this.startFrame);
    this.playbackTimeSec = (this.currentFrame - this.startFrame) / Math.max(this.fps, 1);

    if (Array.isArray(data.tracks)) {
      for (const t of data.tracks) {
        if (!t || !t.targetId || !t.property || !Array.isArray(t.keyframes)) continue;
        const key = this._trackKey(t.targetId, t.property);
        this.tracks.set(key, {
          id: key,
          targetId: t.targetId,
          property: t.property,
          keyframes: t.keyframes
            .map((kf) => ({
              frame: Math.max(0, Math.round(Number(kf.frame) || 0)),
              value: this._normalizeKeyframeValue(t.property, kf.value),
              easing: VALID_EASINGS.has(kf.easing) ? kf.easing : 'linear',
              bezier: Array.isArray(kf.bezier) ? kf.bezier.slice(0, 4).map(Number) : null,
              easingExplicit: Boolean(kf.easingExplicit)
            }))
            .sort((a, b) => a.frame - b.frame)
        });
      }
    }
    this.evaluateAtFrame(this.currentFrame);
  }

  getTimelineSummary() {
    const activeId = this.sceneManager.activeObjectId;
    const keyframeFramesSet = new Set();
    const activeFramesSet = new Set();
    let totalKeyframes = 0;

    for (const track of this.tracks.values()) {
      for (const kf of track.keyframes) {
        totalKeyframes += 1;
        keyframeFramesSet.add(kf.frame);
        if (activeId && track.targetId === activeId) {
          activeFramesSet.add(kf.frame);
        }
      }
    }

    return {
      fps: this.fps,
      startFrame: this.startFrame,
      endFrame: this.endFrame,
      currentFrame: Math.round(this.currentFrame),
      loop: this.loop,
      playing: this.playing,
      trackCount: this.tracks.size,
      totalKeyframes,
      keyframeFrames: Array.from(keyframeFramesSet).sort((a, b) => a - b),
      activeObjectKeyframeFrames: Array.from(activeFramesSet).sort((a, b) => a - b)
    };
  }
}
