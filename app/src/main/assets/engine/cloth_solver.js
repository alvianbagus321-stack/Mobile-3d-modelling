import * as THREE from 'three';

const DEFAULT_CLOTH_CONFIG = {
  enabled: true,
  pinMode: 'top_edge', // 'top_edge' | 'top_corners' | 'left_edge' | 'none' | 'custom'
  customPins: [],
  segmentsX: 16,
  segmentsY: 16,
  stiffness: 0.85,
  damping: 0.03,
  windInfluence: 1.0,
  gravityScale: 1.0,
  floorCollision: true,
  floorY: 0.0,
  collisionMargin: 0.04,
  iterations: 4
};

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

/**
 * Lightweight Verlet Cloth Solver for MeshForge.
 * Operates on segmented Plane meshes (12x12 to 24x24), supporting pinned edges/corners,
 * wind/vortex/attractor force fields, explosion blasts, ground collision, and Rigid Body
 * sphere/box collision with zero per-frame object allocations.
 */
export class ClothSolver {
  constructor(sceneManager) {
    this.sceneManager = sceneManager;
    this.cloths = new Map(); // objectId -> ClothInstance
    this._tmpInvMat = new THREE.Matrix4();
    this._tmpMat = new THREE.Matrix4();
    this._tmpVec = new THREE.Vector3();
    this._tmpForce = new THREE.Vector3();
  }

  getClothConfig(objectId) {
    const inst = this.cloths.get(objectId);
    if (!inst) return null;
    return { ...inst.config, customPins: [...(inst.config.customPins || [])] };
  }

  hasCloth(objectId) {
    return this.cloths.has(objectId);
  }

  getActiveCount() {
    let count = 0;
    for (const inst of this.cloths.values()) {
      if (inst.config.enabled) count++;
    }
    return count;
  }

  setupCloth(objectId, options = {}) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec || !rec.object3d || !rec.object3d.isMesh) {
      throw new Error(`Cloth requires a valid mesh object (not found: '${objectId}')`);
    }

    if (options.enabled === false) {
      this.removeCloth(objectId);
      return { ok: true, objectId, enabled: false };
    }

    const existing = this.cloths.get(objectId);
    const merged = {
      ...DEFAULT_CLOTH_CONFIG,
      ...(existing ? existing.config : {}),
      ...(options || {})
    };
    merged.enabled = true;
    merged.segmentsX = Math.round(clamp(merged.segmentsX ?? merged.segments, 12, 24, 16));
    merged.segmentsY = Math.round(clamp(merged.segmentsY ?? merged.segments, 12, 24, 16));
    merged.stiffness = clamp(merged.stiffness, 0.1, 1.0, 0.85);
    merged.damping = clamp(merged.damping, 0.002, 0.25, 0.03);
    merged.windInfluence = clamp(merged.windInfluence ?? merged.wind_influence, 0.0, 4.0, 1.0);
    merged.gravityScale = clamp(merged.gravityScale, -2.0, 4.0, 1.0);
    merged.floorCollision = merged.floorCollision !== false;
    merged.floorY = clamp(merged.floorY, -50.0, 50.0, 0.0);
    merged.collisionMargin = clamp(merged.collisionMargin, 0.01, 0.25, 0.04);
    merged.iterations = Math.round(clamp(merged.iterations, 2, 8, 4));
    const validPinModes = ['top_edge', 'top_corners', 'left_edge', 'none', 'custom'];
    const rawPin = String(merged.pinMode ?? merged.pin_mode ?? 'top_edge').toLowerCase();
    merged.pinMode = validPinModes.includes(rawPin) ? rawPin : 'top_edge';
    merged.customPins = Array.isArray(merged.customPins)
      ? merged.customPins.map((i) => Math.max(0, Math.round(Number(i) || 0)))
      : [];

    // Ensure mesh has a clean segmented PlaneGeometry (12..24 segments) if it's a plane or low-res
    const mesh = rec.object3d;
    const currentPos = mesh.geometry?.attributes?.position;
    const expectedVerts = (merged.segmentsX + 1) * (merged.segmentsY + 1);
    const needsRebuildGeom = !currentPos || currentPos.count !== expectedVerts || !existing;

    if (needsRebuildGeom) {
      // Preserve current bounding dimensions in local space
      mesh.geometry.computeBoundingBox();
      const bb = mesh.geometry.boundingBox;
      const width = bb ? Math.max(0.2, bb.max.x - bb.min.x) : 2.0;
      const height = bb ? Math.max(0.2, bb.max.y - bb.min.y || bb.max.z - bb.min.z) : 2.0;
      const isHorizontal = bb && (bb.max.y - bb.min.y) < 0.05 && (bb.max.z - bb.min.z) > 0.1;

      const planeGeom = new THREE.PlaneGeometry(width, height, merged.segmentsX, merged.segmentsY);
      if (isHorizontal) {
        planeGeom.rotateX(-Math.PI / 2);
      }
      planeGeom.computeVertexNormals();
      if (mesh.geometry && typeof mesh.geometry.dispose === 'function') {
        mesh.geometry.dispose();
      }
      mesh.geometry = planeGeom;
      if (mesh.material) {
        mesh.material.side = THREE.DoubleSide;
      }
      rec.editableMesh = null; // Cloth owns dynamic vertex simulation
    }

    const inst = this._buildClothInstance(rec, merged);
    this.cloths.set(objectId, inst);
    rec.meta.cloth = { ...merged };

    return {
      ok: true,
      objectId,
      name: rec.meta.name,
      vertexCount: inst.count,
      constraintCount: inst.constraintsA.length,
      config: { ...merged }
    };
  }

  _buildClothInstance(rec, config) {
    const mesh = rec.object3d;
    mesh.updateMatrixWorld(true);
    const posAttr = mesh.geometry.attributes.position;
    const count = posAttr.count;
    const cols = config.segmentsX + 1;
    const rows = config.segmentsY + 1;

    const restLocal = new Float32Array(count * 3);
    const pos = new Float32Array(count * 3);
    const prev = new Float32Array(count * 3);
    const pinned = new Uint8Array(count);

    const v = new THREE.Vector3();
    for (let i = 0; i < count; i++) {
      const lx = posAttr.getX(i);
      const ly = posAttr.getY(i);
      const lz = posAttr.getZ(i);
      restLocal[i * 3] = lx;
      restLocal[i * 3 + 1] = ly;
      restLocal[i * 3 + 2] = lz;

      v.set(lx, ly, lz).applyMatrix4(mesh.matrixWorld);
      pos[i * 3] = v.x;
      pos[i * 3 + 1] = v.y;
      pos[i * 3 + 2] = v.z;
      prev[i * 3] = v.x;
      prev[i * 3 + 1] = v.y;
      prev[i * 3 + 2] = v.z;
    }

    // Apply pin mask
    if (config.pinMode === 'top_edge') {
      for (let c = 0; c < cols; c++) pinned[c] = 1;
    } else if (config.pinMode === 'top_corners') {
      pinned[0] = 1;
      pinned[cols - 1] = 1;
    } else if (config.pinMode === 'left_edge') {
      for (let r = 0; r < rows; r++) pinned[r * cols] = 1;
    } else if (config.pinMode === 'custom') {
      for (const idx of config.customPins) {
        if (idx >= 0 && idx < count) pinned[idx] = 1;
      }
    }

    // Build structural, shear, and bending distance constraints
    const aList = [];
    const bList = [];
    const restList = [];
    const pushConstraint = (i1, i2) => {
      const dx = pos[i2 * 3] - pos[i1 * 3];
      const dy = pos[i2 * 3 + 1] - pos[i1 * 3 + 1];
      const dz = pos[i2 * 3 + 2] - pos[i1 * 3 + 2];
      const d = Math.hypot(dx, dy, dz);
      if (d > 1e-5) {
        aList.push(i1);
        bList.push(i2);
        restList.push(d);
      }
    };

    for (let r = 0; r < rows; r++) {
      for (let c = 0; c < cols; c++) {
        const idx = r * cols + c;
        // Structural
        if (c + 1 < cols) pushConstraint(idx, idx + 1);
        if (r + 1 < rows) pushConstraint(idx, idx + cols);
        // Shear
        if (c + 1 < cols && r + 1 < rows) {
          pushConstraint(idx, idx + cols + 1);
          pushConstraint(idx + 1, idx + cols);
        }
        // Bending (skip 2)
        if (c + 2 < cols) pushConstraint(idx, idx + 2);
        if (r + 2 < rows) pushConstraint(idx, idx + cols * 2);
      }
    }

    return {
      objectId: rec.id,
      config,
      count,
      cols,
      rows,
      restLocal,
      pos,
      prev,
      pinned,
      constraintsA: new Int32Array(aList),
      constraintsB: new Int32Array(bList),
      constraintsRest: new Float32Array(restList)
    };
  }

  captureInitialState() {
    for (const [id, inst] of this.cloths.entries()) {
      const rec = this.sceneManager.records.get(id);
      if (!rec) continue;
      rec.object3d.updateMatrixWorld(true);
      const v = this._tmpVec;
      for (let i = 0; i < inst.count; i++) {
        v.set(inst.restLocal[i * 3], inst.restLocal[i * 3 + 1], inst.restLocal[i * 3 + 2])
          .applyMatrix4(rec.object3d.matrixWorld);
        inst.pos[i * 3] = v.x;
        inst.pos[i * 3 + 1] = v.y;
        inst.pos[i * 3 + 2] = v.z;
        inst.prev[i * 3] = v.x;
        inst.prev[i * 3 + 1] = v.y;
        inst.prev[i * 3 + 2] = v.z;
      }
      // Recalculate rest lengths in case object scale changed
      for (let k = 0; k < inst.constraintsA.length; k++) {
        const a = inst.constraintsA[k] * 3;
        const b = inst.constraintsB[k] * 3;
        inst.constraintsRest[k] = Math.hypot(
          inst.pos[b] - inst.pos[a],
          inst.pos[b + 1] - inst.pos[a + 1],
          inst.pos[b + 2] - inst.pos[a + 2]
        );
      }
    }
  }

  reset() {
    for (const [id, inst] of this.cloths.entries()) {
      const rec = this.sceneManager.records.get(id);
      if (!rec || !rec.object3d || !rec.object3d.geometry) continue;
      const posAttr = rec.object3d.geometry.attributes.position;
      if (!posAttr || posAttr.count !== inst.count) continue;
      rec.object3d.updateMatrixWorld(true);
      const v = this._tmpVec;
      for (let i = 0; i < inst.count; i++) {
        const lx = inst.restLocal[i * 3];
        const ly = inst.restLocal[i * 3 + 1];
        const lz = inst.restLocal[i * 3 + 2];
        posAttr.setXYZ(i, lx, ly, lz);
        v.set(lx, ly, lz).applyMatrix4(rec.object3d.matrixWorld);
        inst.pos[i * 3] = v.x;
        inst.pos[i * 3 + 1] = v.y;
        inst.pos[i * 3 + 2] = v.z;
        inst.prev[i * 3] = v.x;
        inst.prev[i * 3 + 1] = v.y;
        inst.prev[i * 3 + 2] = v.z;
      }
      posAttr.needsUpdate = true;
      rec.object3d.geometry.computeVertexNormals();
      rec.object3d.geometry.computeBoundingSphere();
    }
  }

  applyExplosionBlast(origin, radius, strength, upwardLift = 0.35) {
    const r2 = radius * radius;
    for (const inst of this.cloths.values()) {
      if (!inst.config.enabled) continue;
      for (let i = 0; i < inst.count; i++) {
        if (inst.pinned[i]) continue;
        const idx = i * 3;
        const dx = inst.pos[idx] - origin.x;
        const dy = inst.pos[idx + 1] - origin.y;
        const dz = inst.pos[idx + 2] - origin.z;
        const distSq = dx * dx + dy * dy + dz * dz;
        if (distSq > r2) continue;
        const dist = Math.sqrt(distSq) + 1e-4;
        const falloff = 1.0 - dist / radius;
        const mag = Math.min(0.45, strength * 0.025 * falloff);
        inst.prev[idx] -= (dx / dist) * mag;
        inst.prev[idx + 1] -= ((dy / dist) + upwardLift) * mag;
        inst.prev[idx + 2] -= (dz / dist) * mag;
      }
    }
  }

  step(dt, gravity, forceFieldEvaluator = null, rigidColliders = []) {
    if (this.cloths.size === 0) return;
    const clampedDt = Math.min(Math.max(dt, 0.001), 1 / 30);
    const dtSq = clampedDt * clampedDt;

    for (const [id, inst] of this.cloths.entries()) {
      if (!inst.config.enabled) continue;
      const rec = this.sceneManager.records.get(id);
      if (!rec || !rec.object3d || !rec.object3d.geometry) {
        this.cloths.delete(id);
        continue;
      }
      const mesh = rec.object3d;
      mesh.updateMatrixWorld(true);

      const { pos, prev, pinned, count, config } = inst;
      const dampingMul = 1.0 - config.damping;
      const gx = gravity.x * config.gravityScale;
      const gy = gravity.y * config.gravityScale;
      const gz = gravity.z * config.gravityScale;

      // 1. Verlet Integration
      for (let i = 0; i < count; i++) {
        const idx = i * 3;
        if (pinned[i]) {
          // Follow mesh world transform for pinned anchors
          this._tmpVec
            .set(inst.restLocal[idx], inst.restLocal[idx + 1], inst.restLocal[idx + 2])
            .applyMatrix4(mesh.matrixWorld);
          pos[idx] = this._tmpVec.x;
          pos[idx + 1] = this._tmpVec.y;
          pos[idx + 2] = this._tmpVec.z;
          prev[idx] = pos[idx];
          prev[idx + 1] = pos[idx + 1];
          prev[idx + 2] = pos[idx + 2];
          continue;
        }

        let ax = gx;
        let ay = gy;
        let az = gz;

        if (forceFieldEvaluator && config.windInfluence > 0) {
          this._tmpForce.set(0, 0, 0);
          forceFieldEvaluator(pos[idx], pos[idx + 1], pos[idx + 2], this._tmpForce);
          ax += this._tmpForce.x * config.windInfluence;
          ay += this._tmpForce.y * config.windInfluence;
          az += this._tmpForce.z * config.windInfluence;
        }

        const vx = Math.max(-1.0, Math.min(1.0, (pos[idx] - prev[idx]) * dampingMul));
        const vy = Math.max(-1.0, Math.min(1.0, (pos[idx + 1] - prev[idx + 1]) * dampingMul));
        const vz = Math.max(-1.0, Math.min(1.0, (pos[idx + 2] - prev[idx + 2]) * dampingMul));

        prev[idx] = pos[idx];
        prev[idx + 1] = pos[idx + 1];
        prev[idx + 2] = pos[idx + 2];

        const nx = pos[idx] + vx + ax * dtSq;
        const ny = pos[idx + 1] + vy + ay * dtSq;
        const nz = pos[idx + 2] + vz + az * dtSq;

        if (Number.isFinite(nx) && Number.isFinite(ny) && Number.isFinite(nz) && Math.abs(nx) < 5000 && Math.abs(ny) < 5000 && Math.abs(nz) < 5000) {
          pos[idx] = nx;
          pos[idx + 1] = ny;
          pos[idx + 2] = nz;
        }
      }

      // 2. Distance Constraints
      const cA = inst.constraintsA;
      const cB = inst.constraintsB;
      const cRest = inst.constraintsRest;
      const cLen = cA.length;
      const stiff = config.stiffness;

      for (let iter = 0; iter < config.iterations; iter++) {
        for (let k = 0; k < cLen; k++) {
          const ia = cA[k];
          const ib = cB[k];
          const a = ia * 3;
          const b = ib * 3;
          const dx = pos[b] - pos[a];
          const dy = pos[b + 1] - pos[a + 1];
          const dz = pos[b + 2] - pos[a + 2];
          const dist = Math.hypot(dx, dy, dz);
          if (dist < 1e-6) continue;
          const diff = ((dist - cRest[k]) / dist) * stiff;
          const pinA = pinned[ia];
          const pinB = pinned[ib];
          if (pinA && pinB) continue;
          if (pinA) {
            pos[b] -= dx * diff;
            pos[b + 1] -= dy * diff;
            pos[b + 2] -= dz * diff;
          } else if (pinB) {
            pos[a] += dx * diff;
            pos[a + 1] += dy * diff;
            pos[a + 2] += dz * diff;
          } else {
            const half = diff * 0.5;
            pos[a] += dx * half;
            pos[a + 1] += dy * half;
            pos[a + 2] += dz * half;
            pos[b] -= dx * half;
            pos[b + 1] -= dy * half;
            pos[b + 2] -= dz * half;
          }
        }
      }

      // 3. Floor & Rigid Body Collisions
      const floorLimit = config.floorY + config.collisionMargin;
      for (let i = 0; i < count; i++) {
        if (pinned[i]) continue;
        const idx = i * 3;
        if (config.floorCollision && pos[idx + 1] < floorLimit) {
          pos[idx + 1] = floorLimit;
        }
        for (let j = 0; j < rigidColliders.length; j++) {
          const col = rigidColliders[j];
          if (col.objectId === id) continue;
          if (col.kind === 'sphere') {
            const dx = pos[idx] - col.cx;
            const dy = pos[idx + 1] - col.cy;
            const dz = pos[idx + 2] - col.cz;
            const r = col.radius + config.collisionMargin;
            const dSq = dx * dx + dy * dy + dz * dz;
            if (dSq < r * r && dSq > 1e-8) {
              const d = Math.sqrt(dSq);
              const inv = r / d;
              pos[idx] = col.cx + dx * inv;
              pos[idx + 1] = col.cy + dy * inv;
              pos[idx + 2] = col.cz + dz * inv;
            }
          } else if (col.kind === 'box') {
            const margin = config.collisionMargin;
            const hx = col.hx + margin;
            const hy = col.hy + margin;
            const hz = col.hz + margin;
            const dx = pos[idx] - col.cx;
            const dy = pos[idx + 1] - col.cy;
            const dz = pos[idx + 2] - col.cz;
            const qx = col.qx || 0, qy = col.qy || 0, qz = col.qz || 0, qw = col.qw !== undefined ? col.qw : 1;
            const hasRot = (qx * qx + qy * qy + qz * qz) > 1e-6;
            let lx = dx, ly = dy, lz = dz;
            if (hasRot) {
              // Rotate by conjugate quaternion (-qx, -qy, -qz, qw) into box local space
              const tx = 2 * (-qy * dz + qz * dy);
              const ty = 2 * (-qz * dx + qx * dz);
              const tz = 2 * (-qx * dy + qy * dx);
              lx = dx + qw * tx + (-qy * tz + qz * ty);
              ly = dy + qw * ty + (-qz * tx + qx * tz);
              lz = dz + qw * tz + (-qx * ty + qy * tx);
            }
            if (Math.abs(lx) < hx && Math.abs(ly) < hy && Math.abs(lz) < hz) {
              const px = hx - Math.abs(lx);
              const py = hy - Math.abs(ly);
              const pz = hz - Math.abs(lz);
              if (px <= py && px <= pz) {
                lx = lx >= 0 ? hx : -hx;
              } else if (py <= px && py <= pz) {
                ly = ly >= 0 ? hy : -hy;
              } else {
                lz = lz >= 0 ? hz : -hz;
              }
              if (hasRot) {
                // Rotate local point back by quaternion (qx, qy, qz, qw)
                const tx = 2 * (qy * lz - qz * ly);
                const ty = 2 * (qz * lx - qx * lz);
                const tz = 2 * (qx * ly - qy * lx);
                pos[idx] = col.cx + lx + qw * tx + (qy * tz - qz * ty);
                pos[idx + 1] = col.cy + ly + qw * ty + (qz * tx - qx * tz);
                pos[idx + 2] = col.cz + lz + qw * tz + (qx * ty - qy * tx);
              } else {
                pos[idx] = col.cx + lx;
                pos[idx + 1] = col.cy + ly;
                pos[idx + 2] = col.cz + lz;
              }
            }
          }
        }
      }

      // 4. Write world positions back to local BufferGeometry
      this._tmpInvMat.copy(mesh.matrixWorld).invert();
      const posAttr = mesh.geometry.attributes.position;
      for (let i = 0; i < count; i++) {
        const idx = i * 3;
        this._tmpVec.set(pos[idx], pos[idx + 1], pos[idx + 2]).applyMatrix4(this._tmpInvMat);
        posAttr.setXYZ(i, this._tmpVec.x, this._tmpVec.y, this._tmpVec.z);
      }
      posAttr.needsUpdate = true;
      mesh.geometry.computeVertexNormals();
      mesh.geometry.computeBoundingSphere();
    }
  }

  removeCloth(objectId) {
    const rec = this.sceneManager.records.get(objectId);
    if (rec && rec.meta) {
      delete rec.meta.cloth;
    }
    return this.cloths.delete(objectId);
  }

  onObjectDeleted(objectId) {
    this.cloths.delete(objectId);
  }

  serialize() {
    const items = [];
    for (const [id, inst] of this.cloths.entries()) {
      items.push({
        objectId: id,
        config: { ...inst.config, customPins: [...(inst.config.customPins || [])] }
      });
    }
    return items;
  }

  deserialize(list) {
    this.cloths.clear();
    if (!Array.isArray(list)) return;
    for (const item of list) {
      if (!item || !item.objectId || !this.sceneManager.records.has(item.objectId)) continue;
      try {
        this.setupCloth(item.objectId, item.config || {});
      } catch (_err) {
        // Ignore stale object references on snapshot restore
      }
    }
  }

  dispose() {
    this.cloths.clear();
  }
}
