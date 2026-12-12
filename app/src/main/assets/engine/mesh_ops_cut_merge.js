import * as THREE from 'three';
import { EditableMesh } from './editableMesh.js';

const RAD_TO_DEG = 180 / Math.PI;
const EPS = 1e-5;

function toVec3(input, fallback = new THREE.Vector3(0, 0, 0)) {
  if (!input) return fallback.clone();
  if (Array.isArray(input) && input.length >= 3) {
    return new THREE.Vector3(Number(input[0]) || 0, Number(input[1]) || 0, Number(input[2]) || 0);
  }
  if (typeof input === 'object') {
    return new THREE.Vector3(
      Number(input.x) || 0,
      Number(input.y) || 0,
      Number(input.z) || 0
    );
  }
  return fallback.clone();
}

function getMeshRecord(sceneManager, objectId) {
  const rec = sceneManager.records.get(objectId);
  if (!rec || !rec.editableMesh) {
    throw new Error(`Object '${objectId || ''}' is not an editable mesh`);
  }
  return rec;
}

function spawnMeshClone(sceneManager, srcRec, newEditableMesh, nameSuffix = 'Part') {
  const baseName = srcRec.meta.name.replace(/\.\d{3}$/, '');
  const cloned = sceneManager.addPrimitive({
    type: srcRec.meta.primitiveType || 'cube',
    name: sceneManager.generateUniqueName(`${baseName}_${nameSuffix}`),
    segmentsA: srcRec.meta.segmentsA,
    segmentsB: srcRec.meta.segmentsB,
    color: srcRec.meta.color,
    material: { ...srcRec.meta.material },
    editableMesh: newEditableMesh,
    position: {
      x: srcRec.object3d.position.x,
      y: srcRec.object3d.position.y,
      z: srcRec.object3d.position.z
    },
    rotationDeg: {
      x: srcRec.object3d.rotation.x * RAD_TO_DEG,
      y: srcRec.object3d.rotation.y * RAD_TO_DEG,
      z: srcRec.object3d.rotation.z * RAD_TO_DEG
    },
    scale: {
      x: srcRec.object3d.scale.x,
      y: srcRec.object3d.scale.y,
      z: srcRec.object3d.scale.z
    },
    visible: srcRec.meta.visible,
    locked: false,
    select: false
  });

  if (srcRec.meta.parentId && sceneManager.records.has(srcRec.meta.parentId)) {
    const parent = sceneManager.records.get(srcRec.meta.parentId);
    parent.object3d.add(cloned.object3d);
    cloned.meta.parentId = srcRec.meta.parentId;
  }
  return cloned;
}

// ==================== MERGE BY DISTANCE ====================

export function mergeByDistance(mesh, threshold = 0.001) {
  if (!mesh || !Array.isArray(mesh.vertices)) {
    return { changed: false, mergedCount: 0, vertexCount: 0, faceCount: 0 };
  }
  const dist = Math.max(1e-6, Number(threshold) || 0.001);
  const distSq = dist * dist;
  const invCell = 1 / dist;

  const newVertices = [];
  const remap = new Int32Array(mesh.vertices.length);
  const buckets = new Map();
  let mergedCount = 0;

  for (let i = 0; i < mesh.vertices.length; i++) {
    const v = mesh.vertices[i];
    const cx = Math.floor(v.x * invCell);
    const cy = Math.floor(v.y * invCell);
    const cz = Math.floor(v.z * invCell);

    let found = -1;
    for (let dx = -1; dx <= 1 && found < 0; dx++) {
      for (let dy = -1; dy <= 1 && found < 0; dy++) {
        for (let dz = -1; dz <= 1 && found < 0; dz++) {
          const key = `${cx + dx},${cy + dy},${cz + dz}`;
          const list = buckets.get(key);
          if (!list) continue;
          for (let j = 0; j < list.length; j++) {
            const candidateIdx = list[j];
            const cv = newVertices[candidateIdx];
            const ex = v.x - cv.x;
            const ey = v.y - cv.y;
            const ez = v.z - cv.z;
            if (ex * ex + ey * ey + ez * ez <= distSq) {
              found = candidateIdx;
              break;
            }
          }
        }
      }
    }

    if (found >= 0) {
      remap[i] = found;
      mergedCount++;
    } else {
      const idx = newVertices.length;
      newVertices.push(v.clone());
      remap[i] = idx;
      const key = `${cx},${cy},${cz}`;
      if (!buckets.has(key)) buckets.set(key, []);
      buckets.get(key).push(idx);
    }
  }

  const newFaces = [];
  for (const face of mesh.faces) {
    const cleaned = [];
    for (let i = 0; i < face.length; i++) {
      const mapped = remap[face[i]];
      if (cleaned.length === 0 || cleaned[cleaned.length - 1] !== mapped) {
        cleaned.push(mapped);
      }
    }
    if (cleaned.length > 1 && cleaned[0] === cleaned[cleaned.length - 1]) {
      cleaned.pop();
    }
    const unique = new Set(cleaned);
    if (cleaned.length >= 3 && unique.size >= 3) {
      newFaces.push(cleaned);
    }
  }

  const changed = mergedCount > 0 || newFaces.length !== mesh.faces.length;
  if (changed) {
    mesh.vertices = newVertices;
    mesh.faces = newFaces;
    mesh.invalidateTopology();
  }

  return {
    changed,
    mergedCount,
    vertexCount: mesh.vertices.length,
    faceCount: mesh.faces.length
  };
}

// ==================== JOIN OBJECTS ====================

export function joinObjects(
  sceneManager,
  targetId,
  operandIds = [],
  deleteOperands = true,
  mergeDistanceThreshold = null
) {
  const target = getMeshRecord(sceneManager, targetId);
  const validOperandIds = (operandIds || []).filter(
    (id) => id && id !== targetId && sceneManager.records.has(id) && sceneManager.records.get(id).editableMesh
  );
  if (validOperandIds.length === 0) {
    throw new Error('At least one valid operand mesh is required for join');
  }

  target.object3d.updateMatrixWorld(true);
  const targetInv = target.object3d.matrixWorld.clone().invert();
  const targetMesh = target.editableMesh;

  for (const opId of validOperandIds) {
    const op = sceneManager.records.get(opId);
    op.object3d.updateMatrixWorld(true);
    const toTargetLocal = targetInv.clone().multiply(op.object3d.matrixWorld);
    const offset = targetMesh.vertices.length;

    for (const v of op.editableMesh.vertices) {
      targetMesh.vertices.push(v.clone().applyMatrix4(toTargetLocal));
    }
    const negScale = toTargetLocal.determinant() < 0;
    for (const f of op.editableMesh.faces) {
      const remapped = f.map((vi) => vi + offset);
      targetMesh.faces.push(negScale ? remapped.reverse() : remapped);
    }
  }

  targetMesh.invalidateTopology();
  if (mergeDistanceThreshold !== null && mergeDistanceThreshold !== undefined && Number(mergeDistanceThreshold) > 0) {
    mergeByDistance(targetMesh, Number(mergeDistanceThreshold));
  }

  sceneManager.rebuildMeshGeometry(target);

  const deletedIds = [];
  if (deleteOperands) {
    sceneManager.deleteObjects(validOperandIds);
    deletedIds.push(...validOperandIds);
  }
  sceneManager.selectObjects([targetId], false);

  return {
    ok: true,
    objectId: targetId,
    vertexCount: targetMesh.vertices.length,
    faceCount: targetMesh.faces.length,
    deletedIds
  };
}

// ==================== BSP CSG BOOLEAN ====================

class CsgPlane {
  constructor(normal, w) {
    this.normal = normal;
    this.w = w;
  }

  clone() {
    return new CsgPlane(this.normal.clone(), this.w);
  }

  flip() {
    this.normal.negate();
    this.w = -this.w;
  }

  static fromPoints(a, b, c) {
    const n = new THREE.Vector3().subVectors(b, a).cross(new THREE.Vector3().subVectors(c, a));
    const len = n.length();
    if (len < 1e-8) return null;
    n.divideScalar(len);
    return new CsgPlane(n, n.dot(a));
  }

  splitPolygon(polygon, coplanarFront, coplanarBack, front, back) {
    const COPLANAR = 0;
    const FRONT = 1;
    const BACK = 2;
    const SPANNING = 3;

    let polygonType = 0;
    const types = [];
    const verts = polygon.vertices;
    for (let i = 0; i < verts.length; i++) {
      const t = this.normal.dot(verts[i]) - this.w;
      const type = t < -EPS ? BACK : t > EPS ? FRONT : COPLANAR;
      polygonType |= type;
      types.push(type);
    }

    switch (polygonType) {
      case COPLANAR:
        (this.normal.dot(polygon.plane.normal) > 0 ? coplanarFront : coplanarBack).push(polygon);
        break;
      case FRONT:
        front.push(polygon);
        break;
      case BACK:
        back.push(polygon);
        break;
      case SPANNING: {
        const f = [];
        const b = [];
        for (let i = 0; i < verts.length; i++) {
          const j = (i + 1) % verts.length;
          const ti = types[i];
          const tj = types[j];
          const vi = verts[i];
          const vj = verts[j];
          if (ti !== BACK) f.push(vi.clone());
          if (ti !== FRONT) b.push(vi.clone());
          if ((ti | tj) === SPANNING) {
            const denom = this.normal.dot(new THREE.Vector3().subVectors(vj, vi));
            const t = Math.abs(denom) > 1e-10 ? (this.w - this.normal.dot(vi)) / denom : 0.5;
            const v = vi.clone().lerp(vj, Math.max(0, Math.min(1, t)));
            f.push(v.clone());
            b.push(v);
          }
        }
        if (f.length >= 3) {
          const p = CsgPolygon.create(f);
          if (p) front.push(p);
        }
        if (b.length >= 3) {
          const p = CsgPolygon.create(b);
          if (p) back.push(p);
        }
        break;
      }
    }
  }
}

class CsgPolygon {
  constructor(vertices, plane) {
    this.vertices = vertices;
    this.plane = plane;
  }

  static create(vertices) {
    if (!vertices || vertices.length < 3) return null;
    for (let i = 1; i < vertices.length - 1; i++) {
      const plane = CsgPlane.fromPoints(vertices[0], vertices[i], vertices[i + 1]);
      if (plane) return new CsgPolygon(vertices, plane);
    }
    return null;
  }

  clone() {
    return new CsgPolygon(this.vertices.map((v) => v.clone()), this.plane.clone());
  }

  flip() {
    this.vertices.reverse();
    this.plane.flip();
  }
}

const MAX_BSP_DEPTH = 48;

class CsgNode {
  constructor(polygons, depth = 0) {
    this.plane = null;
    this.front = null;
    this.back = null;
    this.polygons = [];
    if (polygons && polygons.length > 0) {
      this.build(polygons, depth);
    }
  }

  clone() {
    const node = new CsgNode();
    node.plane = this.plane ? this.plane.clone() : null;
    node.front = this.front ? this.front.clone() : null;
    node.back = this.back ? this.back.clone() : null;
    node.polygons = this.polygons.map((p) => p.clone());
    return node;
  }

  invert() {
    for (let i = 0; i < this.polygons.length; i++) {
      this.polygons[i].flip();
    }
    if (this.plane) this.plane.flip();
    if (this.front) this.front.invert();
    if (this.back) this.back.invert();
    const temp = this.front;
    this.front = this.back;
    this.back = temp;
  }

  clipPolygons(polygons) {
    if (!this.plane) return polygons.slice();
    let front = [];
    let back = [];
    for (let i = 0; i < polygons.length; i++) {
      this.plane.splitPolygon(polygons[i], front, back, front, back);
    }
    if (this.front) front = this.front.clipPolygons(front);
    if (this.back) {
      back = this.back.clipPolygons(back);
    } else {
      back = [];
    }
    return front.concat(back);
  }

  clipTo(bsp) {
    this.polygons = bsp.clipPolygons(this.polygons);
    if (this.front) this.front.clipTo(bsp);
    if (this.back) this.back.clipTo(bsp);
  }

  allPolygons() {
    let polygons = this.polygons.slice();
    if (this.front) polygons = polygons.concat(this.front.allPolygons());
    if (this.back) polygons = polygons.concat(this.back.allPolygons());
    return polygons;
  }

  build(polygons, depth = 0) {
    if (!polygons.length) return;
    if (depth >= MAX_BSP_DEPTH) {
      this.polygons.push(...polygons);
      return;
    }
    if (!this.plane) {
      const midIdx = Math.floor(polygons.length / 2);
      this.plane = polygons[midIdx].plane.clone();
    }
    const front = [];
    const back = [];
    for (let i = 0; i < polygons.length; i++) {
      this.plane.splitPolygon(polygons[i], this.polygons, this.polygons, front, back);
    }
    if (front.length) {
      if (!this.front) this.front = new CsgNode();
      this.front.build(front, depth + 1);
    }
    if (back.length) {
      if (!this.back) this.back = new CsgNode();
      this.back.build(back, depth + 1);
    }
  }
}

function editableMeshToPolygons(editableMesh, matrix = null) {
  const polys = [];
  const flip = matrix ? matrix.determinant() < 0 : false;
  for (const face of editableMesh.faces) {
    if (!face || face.length < 3) continue;
    const v0 = editableMesh.vertices[face[0]];
    if (!v0) continue;
    for (let i = 1; i < face.length - 1; i++) {
      const v1 = editableMesh.vertices[face[i]];
      const v2 = editableMesh.vertices[face[i + 1]];
      if (!v1 || !v2) continue;
      const a = v0.clone();
      const b = v1.clone();
      const c = v2.clone();
      if (matrix) {
        a.applyMatrix4(matrix);
        b.applyMatrix4(matrix);
        c.applyMatrix4(matrix);
      }
      const p = CsgPolygon.create(flip ? [a, c, b] : [a, b, c]);
      if (p) polys.push(p);
    }
  }
  return polys;
}

function polygonsToEditableMesh(polygons, shadeSmooth = false) {
  const vertices = [];
  const faces = [];
  for (const poly of polygons) {
    if (!poly || poly.vertices.length < 3) continue;
    const base = vertices.length;
    const face = [];
    for (const v of poly.vertices) {
      vertices.push(v.clone());
      face.push(base + face.length);
    }
    faces.push(face);
  }
  return new EditableMesh(vertices, faces, shadeSmooth);
}

function csgOp(polysA, polysB, operation) {
  const a = new CsgNode(polysA);
  const b = new CsgNode(polysB);
  const op = String(operation || 'union').toLowerCase();

  if (op === 'subtract' || op === 'difference') {
    a.invert();
    a.clipTo(b);
    b.clipTo(a);
    b.invert();
    b.clipTo(a);
    b.invert();
    a.build(b.allPolygons());
    a.invert();
    return a.allPolygons();
  }
  if (op === 'intersect' || op === 'intersection') {
    a.invert();
    b.clipTo(a);
    b.invert();
    a.clipTo(b);
    b.clipTo(a);
    a.build(b.allPolygons());
    a.invert();
    return a.allPolygons();
  }
  // union
  a.clipTo(b);
  b.clipTo(a);
  b.invert();
  b.clipTo(a);
  b.invert();
  a.build(b.allPolygons());
  return a.allPolygons();
}

export function csgBoolean(
  sceneManager,
  operation,
  targetId,
  operandIds = [],
  deleteOperands = true,
  mergeDistanceThreshold = null
) {
  const target = getMeshRecord(sceneManager, targetId);
  const validOperandIds = (operandIds || []).filter(
    (id) => id && id !== targetId && sceneManager.records.has(id) && sceneManager.records.get(id).editableMesh
  );
  if (validOperandIds.length === 0) {
    throw new Error('At least one operand mesh is required for boolean operation');
  }

  target.object3d.updateMatrixWorld(true);
  const targetInv = target.object3d.matrixWorld.clone().invert();
  let currentPolys = editableMeshToPolygons(target.editableMesh, null);

  for (const opId of validOperandIds) {
    const op = sceneManager.records.get(opId);
    op.object3d.updateMatrixWorld(true);
    const toTargetLocal = targetInv.clone().multiply(op.object3d.matrixWorld);
    const opPolys = editableMeshToPolygons(op.editableMesh, toTargetLocal);
    if (opPolys.length === 0) continue;
    currentPolys = csgOp(currentPolys, opPolys, operation);
  }

  const nextMesh = polygonsToEditableMesh(currentPolys, target.editableMesh.shadeSmooth);
  mergeByDistance(nextMesh, mergeDistanceThreshold ?? 1e-4);

  if (nextMesh.faces.length === 0) {
    throw new Error(`Boolean '${operation}' produced an empty mesh`);
  }

  target.editableMesh = nextMesh;
  sceneManager.rebuildMeshGeometry(target);

  const deletedIds = [];
  if (deleteOperands) {
    sceneManager.deleteObjects(validOperandIds);
    deletedIds.push(...validOperandIds);
  }
  sceneManager.selectObjects([targetId], false);

  return {
    ok: true,
    objectId: targetId,
    operation: String(operation || 'union').toLowerCase(),
    vertexCount: nextMesh.vertices.length,
    faceCount: nextMesh.faces.length,
    face_count: nextMesh.faces.length,
    deletedIds
  };
}

// ==================== BISECT MESH ====================

function clipPolygonByPlane(verts, planeNormal, planeD) {
  const front = [];
  const back = [];
  const intersections = [];

  for (let i = 0; i < verts.length; i++) {
    const a = verts[i];
    const b = verts[(i + 1) % verts.length];
    const da = planeNormal.dot(a) - planeD;
    const db = planeNormal.dot(b) - planeD;
    const aFront = da >= -EPS;
    const bFront = db >= -EPS;
    const aBack = da <= EPS;
    const bBack = db <= EPS;

    if (aFront) front.push(a.clone());
    if (aBack) back.push(a.clone());

    if ((da > EPS && db < -EPS) || (da < -EPS && db > EPS)) {
      const t = da / (da - db);
      const pt = a.clone().lerp(b, t);
      front.push(pt.clone());
      back.push(pt.clone());
      intersections.push(pt);
    }
  }

  return { front, back, intersections };
}

function buildCapPolygon(points, planeNormal, invertWinding = false) {
  if (points.length < 3) return null;
  // Deduplicate close points
  const unique = [];
  for (const p of points) {
    if (!unique.some((q) => q.distanceToSquared(p) < 1e-6)) {
      unique.push(p.clone());
    }
  }
  if (unique.length < 3) return null;

  const centroid = new THREE.Vector3();
  for (const p of unique) centroid.add(p);
  centroid.divideScalar(unique.length);

  // Build orthonormal basis in plane
  const up = Math.abs(planeNormal.y) < 0.9 ? new THREE.Vector3(0, 1, 0) : new THREE.Vector3(1, 0, 0);
  const tangent = new THREE.Vector3().crossVectors(up, planeNormal).normalize();
  const bitangent = new THREE.Vector3().crossVectors(planeNormal, tangent).normalize();

  unique.sort((a, b) => {
    const da = new THREE.Vector3().subVectors(a, centroid);
    const db = new THREE.Vector3().subVectors(b, centroid);
    const angA = Math.atan2(da.dot(bitangent), da.dot(tangent));
    const angB = Math.atan2(db.dot(bitangent), db.dot(tangent));
    return angA - angB;
  });

  if (invertWinding) unique.reverse();
  return unique;
}

function buildMeshFromPolys(polyVertLists, shadeSmooth) {
  const vertices = [];
  const faces = [];
  for (const verts of polyVertLists) {
    if (verts.length < 3) continue;
    const start = vertices.length;
    const face = [];
    for (const v of verts) {
      vertices.push(v.clone());
      face.push(start + face.length);
    }
    faces.push(face);
  }
  const em = new EditableMesh(vertices, faces, shadeSmooth);
  mergeByDistance(em, 1e-4);
  return em;
}

export function bisectMesh(sceneManager, objectId, options = {}) {
  const rec = getMeshRecord(sceneManager, objectId);
  const mesh = rec.editableMesh;

  const rawOrigin = toVec3(options.planeOrigin || options.plane_origin, new THREE.Vector3(0, 0, 0));
  const rawNormal = toVec3(options.planeNormal || options.plane_normal, new THREE.Vector3(0, 1, 0));
  if (rawNormal.lengthSq() < 1e-8) rawNormal.set(0, 1, 0);
  rawNormal.normalize();

  const space = String(options.space || 'world').toLowerCase();
  let localOrigin = rawOrigin.clone();
  let localNormal = rawNormal.clone();

  if (space !== 'local') {
    rec.object3d.updateMatrixWorld(true);
    const invWorld = rec.object3d.matrixWorld.clone().invert();
    localOrigin = rawOrigin.clone().applyMatrix4(invWorld);
    const normalMatrix = new THREE.Matrix3().getNormalMatrix(invWorld);
    localNormal = rawNormal.clone().applyMatrix3(normalMatrix).normalize();
  }

  const planeD = localNormal.dot(localOrigin);
  const fillCap = Boolean(options.fillCap ?? options.fill_cap ?? true);
  const clearInner = Boolean(options.clearInner ?? options.clear_inner ?? false);
  const clearOuter = Boolean(options.clearOuter ?? options.clear_outer ?? false);
  const splitIntoTwo = Boolean(options.splitIntoTwo ?? options.split_into_two ?? false);

  const frontPolys = [];
  const backPolys = [];
  const cutPoints = [];

  for (const face of mesh.faces) {
    if (!face || face.length < 3) continue;
    const verts = face.map((vi) => mesh.vertices[vi]).filter(Boolean);
    if (verts.length < 3) continue;
    const { front, back, intersections } = clipPolygonByPlane(verts, localNormal, planeD);
    if (front.length >= 3) frontPolys.push(front);
    if (back.length >= 3) backPolys.push(back);
    if (intersections.length > 0) cutPoints.push(...intersections);
  }

  if (fillCap && cutPoints.length >= 3) {
    const frontCap = buildCapPolygon(cutPoints, localNormal, true);
    const backCap = buildCapPolygon(cutPoints, localNormal, false);
    if (frontCap && frontPolys.length > 0) frontPolys.push(frontCap);
    if (backCap && backPolys.length > 0) backPolys.push(backCap);
  }

  let splitObjectId = null;

  if (splitIntoTwo && frontPolys.length > 0 && backPolys.length > 0) {
    rec.editableMesh = buildMeshFromPolys(frontPolys, mesh.shadeSmooth);
    sceneManager.rebuildMeshGeometry(rec);

    const backMesh = buildMeshFromPolys(backPolys, mesh.shadeSmooth);
    const spawned = spawnMeshClone(sceneManager, rec, backMesh, 'Half');
    splitObjectId = spawned.id;
  } else {
    let kept = [];
    if (clearInner && !clearOuter) {
      kept = frontPolys;
    } else if (clearOuter && !clearInner) {
      kept = backPolys;
    } else {
      kept = frontPolys.concat(backPolys);
    }
    if (kept.length === 0) {
      throw new Error('Bisect plane removed all geometry');
    }
    rec.editableMesh = buildMeshFromPolys(kept, mesh.shadeSmooth);
    sceneManager.rebuildMeshGeometry(rec);
  }

  return {
    ok: true,
    objectId,
    splitObjectId,
    split_object_id: splitObjectId,
    vertexCount: rec.editableMesh.vertices.length,
    faceCount: rec.editableMesh.faces.length
  };
}

// ==================== SEPARATE MESH ====================

function extractSubMesh(mesh, faceIndices) {
  const oldToNew = new Map();
  const vertices = [];
  const faces = [];

  for (const fi of faceIndices) {
    const f = mesh.faces[fi];
    if (!f || f.length < 3) continue;
    const newFace = [];
    for (const vi of f) {
      if (!oldToNew.has(vi)) {
        oldToNew.set(vi, vertices.length);
        vertices.push(mesh.vertices[vi].clone());
      }
      newFace.push(oldToNew.get(vi));
    }
    faces.push(newFace);
  }

  return new EditableMesh(vertices, faces, mesh.shadeSmooth);
}

export function separateMesh(sceneManager, objectId, options = {}, editController = null) {
  const rec = getMeshRecord(sceneManager, objectId);
  const mesh = rec.editableMesh;
  const mode = String(options.mode || 'by_loose_parts').toLowerCase();
  const separatedIds = [];

  if (mode === 'by_selection') {
    let selectedFaces = Array.isArray(options.faceIndices || options.face_indices)
      ? (options.faceIndices || options.face_indices).map((x) => Number(x))
      : null;

    if ((!selectedFaces || selectedFaces.length === 0) && editController?.active && editController.editObjectId === objectId) {
      if (editController.selectionMode === 'face') {
        selectedFaces = [...editController.selectedIndices];
      }
    }

    const validSet = new Set(
      (selectedFaces || []).filter((fi) => Number.isInteger(fi) && fi >= 0 && fi < mesh.faces.length)
    );
    if (validSet.size === 0 || validSet.size >= mesh.faces.length) {
      throw new Error('Select a subset of faces (at least 1, not all) to separate');
    }

    const keptIndices = [];
    const extractedIndices = [];
    for (let fi = 0; fi < mesh.faces.length; fi++) {
      if (validSet.has(fi)) extractedIndices.push(fi);
      else keptIndices.push(fi);
    }

    const extractedMesh = extractSubMesh(mesh, extractedIndices);
    const remainingMesh = extractSubMesh(mesh, keptIndices);

    rec.editableMesh = remainingMesh;
    sceneManager.rebuildMeshGeometry(rec);

    const spawned = spawnMeshClone(sceneManager, rec, extractedMesh, 'Separated');
    separatedIds.push(spawned.id);

    if (editController?.active && editController.editObjectId === objectId) {
      editController.selectedIndices = [];
      editController.rebuildOverlays();
      editController.syncSelectionPivotAndGizmo();
    }
  } else {
    // by_loose_parts: connected components of faces sharing vertices
    const vertToFaces = new Map();
    for (let fi = 0; fi < mesh.faces.length; fi++) {
      for (const vi of mesh.faces[fi]) {
        if (!vertToFaces.has(vi)) vertToFaces.set(vi, []);
        vertToFaces.get(vi).push(fi);
      }
    }

    const visited = new Uint8Array(mesh.faces.length);
    const components = [];

    for (let fi = 0; fi < mesh.faces.length; fi++) {
      if (visited[fi]) continue;
      const queue = [fi];
      visited[fi] = 1;
      const comp = [];
      while (queue.length > 0) {
        const cur = queue.pop();
        comp.push(cur);
        for (const vi of mesh.faces[cur]) {
          const adj = vertToFaces.get(vi) || [];
          for (const nf of adj) {
            if (!visited[nf]) {
              visited[nf] = 1;
              queue.push(nf);
            }
          }
        }
      }
      components.push(comp);
    }

    if (components.length > 1) {
      rec.editableMesh = extractSubMesh(mesh, components[0]);
      sceneManager.rebuildMeshGeometry(rec);
      for (let c = 1; c < components.length; c++) {
        const partMesh = extractSubMesh(mesh, components[c]);
        const spawned = spawnMeshClone(sceneManager, rec, partMesh, `Part${c}`);
        separatedIds.push(spawned.id);
      }
    }
  }

  return {
    ok: true,
    objectId,
    mode,
    separatedIds,
    separated_ids: separatedIds
  };
}

// ==================== LOOP CUT & KNIFE ====================

function resolveAxisNormal(axis) {
  const a = String(axis || 'y').toLowerCase();
  if (a === 'x') return new THREE.Vector3(1, 0, 0);
  if (a === 'z') return new THREE.Vector3(0, 0, 1);
  return new THREE.Vector3(0, 1, 0);
}

function computeLoopCutPlanes(mesh, options = {}) {
  const cuts = Math.max(1, Math.min(12, Math.round(Number(options.cuts) || 1)));
  const slide = Math.max(-0.9, Math.min(0.9, Number(options.slide) || 0));
  const normal = resolveAxisNormal(options.axis);

  let minP = Infinity;
  let maxP = -Infinity;
  for (const v of mesh.vertices) {
    const p = normal.dot(v);
    if (p < minP) minP = p;
    if (p > maxP) maxP = p;
  }
  if (!Number.isFinite(minP) || maxP - minP < 1e-5) {
    return { normal, planes: [] };
  }

  const span = maxP - minP;
  const planes = [];
  for (let i = 1; i <= cuts; i++) {
    const baseT = i / (cuts + 1);
    const shiftedT = Math.max(0.04, Math.min(0.96, baseT + slide * (0.45 / cuts)));
    planes.push(minP + shiftedT * span);
  }
  return { normal, planes };
}

export function buildLoopCutPreviewSegments(mesh, loopCutState = {}) {
  if (!mesh || mesh.faces.length === 0) {
    return { edgeIndex: -1, positions: [] };
  }
  const { normal, planes } = computeLoopCutPlanes(mesh, loopCutState);
  const positions = [];

  for (const d of planes) {
    for (const face of mesh.faces) {
      if (!face || face.length < 3) continue;
      const hits = [];
      for (let i = 0; i < face.length; i++) {
        const va = mesh.vertices[face[i]];
        const vb = mesh.vertices[face[(i + 1) % face.length]];
        if (!va || !vb) continue;
        const da = normal.dot(va) - d;
        const db = normal.dot(vb) - d;
        if ((da >= 0 && db < 0) || (da < 0 && db >= 0)) {
          const t = da / (da - db);
          hits.push(va.clone().lerp(vb, t));
        }
      }
      if (hits.length >= 2) {
        positions.push(
          hits[0].x, hits[0].y, hits[0].z,
          hits[1].x, hits[1].y, hits[1].z
        );
      }
    }
  }

  const edges = mesh.getEdges();
  const edgeIndex = loopCutState.edgeIndex >= 0 && loopCutState.edgeIndex < edges.length
    ? loopCutState.edgeIndex
    : (edges.length > 0 ? 0 : -1);

  return { edgeIndex, positions };
}

export function loopCutMesh(mesh, options = {}) {
  if (!mesh || mesh.faces.length === 0) {
    return { changed: false, error: 'Mesh has no faces' };
  }
  const { normal, planes } = computeLoopCutPlanes(mesh, options);
  if (planes.length === 0) {
    return { changed: false, error: 'Mesh bounds too small for loop cut' };
  }

  let polyList = mesh.faces.map((f) => f.map((vi) => mesh.vertices[vi].clone()));
  let splitCount = 0;

  for (const d of planes) {
    const nextPolys = [];
    for (const verts of polyList) {
      const { front, back, intersections } = clipPolygonByPlane(verts, normal, d);
      if (intersections.length >= 2 && front.length >= 3 && back.length >= 3) {
        nextPolys.push(front, back);
        splitCount++;
      } else {
        nextPolys.push(verts);
      }
    }
    polyList = nextPolys;
  }

  if (splitCount === 0) {
    return { changed: false, error: 'Loop cut plane did not intersect any face' };
  }

  const rebuilt = buildMeshFromPolys(polyList, mesh.shadeSmooth);
  mesh.vertices = rebuilt.vertices;
  mesh.faces = rebuilt.faces;
  mesh.invalidateTopology();

  // Select newly created edges lying near cut planes
  const edges = mesh.getEdges();
  const newSelection = [];
  for (const e of edges) {
    const va = mesh.vertices[e.a];
    const vb = mesh.vertices[e.b];
    for (const d of planes) {
      if (Math.abs(normal.dot(va) - d) < 1e-3 && Math.abs(normal.dot(vb) - d) < 1e-3) {
        newSelection.push(e.index);
        break;
      }
    }
  }

  return {
    changed: true,
    newSelection,
    vertexCount: mesh.vertices.length,
    faceCount: mesh.faces.length
  };
}

function dedupeLoopPoints(pts, tolSq = 1e-10) {
  const out = [];
  for (const p of pts) {
    if (out.length === 0 || out[out.length - 1].distanceToSquared(p) > tolSq) {
      out.push(p.clone());
    }
  }
  if (out.length > 1 && out[0].distanceToSquared(out[out.length - 1]) <= tolSq) {
    out.pop();
  }
  return out;
}

function pointToSegmentDistSq3D(p, a, b) {
  const ab = new THREE.Vector3().subVectors(b, a);
  const lenSq = ab.lengthSq();
  if (lenSq < 1e-10) return p.distanceToSquared(a);
  const ap = new THREE.Vector3().subVectors(p, a);
  const t = Math.max(0, Math.min(1, ap.dot(ab) / lenSq));
  const closest = a.clone().addScaledVector(ab, t);
  return p.distanceToSquared(closest);
}

function splitSingleFaceByPlane(mesh, faceIndex, cutNormal, cutOrigin) {
  const face = mesh.faces[faceIndex];
  if (!face || face.length < 3) return null;
  const faceVerts = face.map((vi) => mesh.vertices[vi]?.clone()).filter(Boolean);
  if (faceVerts.length < 3) return null;

  const clipped = clipPolygonByPlane(faceVerts, cutNormal, cutNormal.dot(cutOrigin));
  const front = dedupeLoopPoints(clipped.front);
  const back = dedupeLoopPoints(clipped.back);
  if (front.length < 3 || back.length < 3) return null;

  const addVerts = (pts) => pts.map((p) => {
    const idx = mesh.vertices.length;
    mesh.vertices.push(p.clone());
    return idx;
  });
  return [addVerts(front), addVerts(back)];
}

export function knifeSplitFace(mesh, rec, options = {}) {
  let ptA = options.pointA || options.point_a ? toVec3(options.pointA || options.point_a) : null;
  let ptB = options.pointB || options.point_b ? toVec3(options.pointB || options.point_b) : null;

  if (ptA && ptB && String(options.space || 'local').toLowerCase() === 'world' && rec?.object3d) {
    rec.object3d.updateMatrixWorld(true);
    const inv = rec.object3d.matrixWorld.clone().invert();
    ptA.applyMatrix4(inv);
    ptB.applyMatrix4(inv);
  }

  // Vertex-pair split: find face(s) containing 2 selected non-adjacent vertices
  const vertexIndices = Array.isArray(options.vertexIndices || options.vertex_indices)
    ? (options.vertexIndices || options.vertex_indices).map((x) => Number(x)).filter((x) => Number.isInteger(x) && x >= 0 && x < mesh.vertices.length)
    : [];

  let faceIndex = options.faceIndex !== undefined || options.face_index !== undefined
    ? Number(options.faceIndex ?? options.face_index)
    : -1;
  const faceIndexB = options.faceIndexB !== undefined || options.face_index_b !== undefined
    ? Number(options.faceIndexB ?? options.face_index_b)
    : -1;

  if (vertexIndices.length >= 2) {
    const vA = vertexIndices[vertexIndices.length - 2];
    const vB = vertexIndices[vertexIndices.length - 1];
    if (vA === vB) {
      return { changed: false, error: 'Select 2 different vertices to split between them' };
    }
    let sharedFaceIdx = -1;
    let sharedAreAdjacent = false;
    for (let fi = 0; fi < mesh.faces.length; fi++) {
      const f = mesh.faces[fi];
      const ia = f.indexOf(vA);
      const ib = f.indexOf(vB);
      if (ia >= 0 && ib >= 0) {
        const diff = Math.abs(ia - ib);
        if (diff > 1 && diff < f.length - 1) {
          sharedFaceIdx = fi;
          break;
        }
        sharedAreAdjacent = true;
      }
    }
    if (sharedFaceIdx < 0) {
      return {
        changed: false,
        error: sharedAreAdjacent
          ? 'Selected vertices already share an edge; pick 2 diagonal vertices or tap 2 points on a face'
          : 'Selected vertices do not share a face; tap 2 points directly on the mesh instead'
      };
    }
    faceIndex = sharedFaceIdx;
    ptA = mesh.vertices[vA].clone();
    ptB = mesh.vertices[vB].clone();
  }

  // Multi-face split (e.g. multiple faces selected without 2 explicit points)
  const faceIndices = Array.isArray(options.faceIndices)
    ? options.faceIndices.filter((fi) => Number.isInteger(fi) && fi >= 0 && fi < mesh.faces.length)
    : [];
  if ((!ptA || !ptB) && faceIndices.length > 1) {
    const sorted = [...new Set(faceIndices)].sort((a, b) => b - a);
    let splitCount = 0;
    const newFacesSelection = [];
    for (const fi of sorted) {
      const face = mesh.faces[fi];
      if (!face || face.length < 3) continue;
      const faceVerts = face.map((vi) => mesh.vertices[vi].clone());
      const faceNormal = mesh.getFaceNormal(fi);
      const mid0 = faceVerts[0].clone().lerp(faceVerts[1], 0.5);
      const oppIdx = Math.floor(faceVerts.length / 2);
      const mid1 = faceVerts[oppIdx].clone().lerp(faceVerts[(oppIdx + 1) % faceVerts.length], 0.5);
      const dir = new THREE.Vector3().subVectors(mid1, mid0);
      if (dir.lengthSq() < 1e-8) continue;
      const cutNormal = new THREE.Vector3().crossVectors(faceNormal, dir.normalize()).normalize();
      if (cutNormal.lengthSq() < 1e-8) continue;
      const pair = splitSingleFaceByPlane(mesh, fi, cutNormal, mid0);
      if (pair) {
        mesh.faces.splice(fi, 1, pair[0], pair[1]);
        splitCount++;
      }
    }
    if (splitCount === 0) {
      return { changed: false, error: 'Could not split selected faces' };
    }
    mesh.invalidateTopology();
    mergeByDistance(mesh, 1e-4);
    const totalFaces = mesh.faces.length;
    for (let i = Math.max(0, totalFaces - splitCount * 2); i < totalFaces; i++) {
      newFacesSelection.push(i);
    }
    return {
      changed: true,
      newSelection: newFacesSelection,
      vertexCount: mesh.vertices.length,
      faceCount: mesh.faces.length
    };
  }

  // Cross-face 2-point slice when pointA and pointB land on different faces
  if (ptA && ptB && faceIndex >= 0 && faceIndexB >= 0 && faceIndexB !== faceIndex && ptA.distanceToSquared(ptB) > 1e-6) {
    const nA = mesh.getFaceNormal(faceIndex);
    const nB = mesh.getFaceNormal(faceIndexB);
    const avgNormal = new THREE.Vector3().addVectors(nA, nB);
    if (avgNormal.lengthSq() < 1e-6) avgNormal.copy(nA);
    avgNormal.normalize();
    const dir = new THREE.Vector3().subVectors(ptB, ptA).normalize();
    const cutNormal = new THREE.Vector3().crossVectors(avgNormal, dir).normalize();
    if (cutNormal.lengthSq() < 1e-8) {
      return { changed: false, error: 'Knife cut direction is degenerate' };
    }

    const segLen = ptA.distanceTo(ptB);
    const candidates = [];
    for (let fi = 0; fi < mesh.faces.length; fi++) {
      const f = mesh.faces[fi];
      if (!f || f.length < 3) continue;
      const centroid = new THREE.Vector3();
      let maxR = 0;
      for (const vi of f) centroid.add(mesh.vertices[vi]);
      centroid.divideScalar(f.length);
      for (const vi of f) {
        maxR = Math.max(maxR, centroid.distanceTo(mesh.vertices[vi]));
      }
      const distToSeg = Math.sqrt(pointToSegmentDistSq3D(centroid, ptA, ptB));
      if (fi === faceIndex || fi === faceIndexB || distToSeg <= maxR + segLen * 0.25) {
        const pair = splitSingleFaceByPlane(mesh, fi, cutNormal, ptA);
        if (pair) candidates.push({ fi, pair });
      }
    }

    if (candidates.length > 0) {
      candidates.sort((a, b) => b.fi - a.fi);
      for (const item of candidates) {
        mesh.faces.splice(item.fi, 1, item.pair[0], item.pair[1]);
      }
      mesh.invalidateTopology();
      mergeByDistance(mesh, 1e-4);
      return {
        changed: true,
        newSelection: [Math.min(faceIndex, mesh.faces.length - 1)],
        vertexCount: mesh.vertices.length,
        faceCount: mesh.faces.length
      };
    }
  }

  if (!Number.isInteger(faceIndex) || faceIndex < 0 || faceIndex >= mesh.faces.length) {
    faceIndex = 0;
  }
  const face = mesh.faces[faceIndex];
  if (!face || face.length < 3) {
    return { changed: false, error: 'Face has fewer than 3 vertices' };
  }

  const faceVerts = face.map((vi) => mesh.vertices[vi].clone());
  const faceNormal = mesh.getFaceNormal(faceIndex);
  let cutNormal;
  let cutOrigin;

  if (ptA && ptB && ptA.distanceToSquared(ptB) > 1e-6) {
    const dir = new THREE.Vector3().subVectors(ptB, ptA).normalize();
    cutNormal = new THREE.Vector3().crossVectors(faceNormal, dir).normalize();
    cutOrigin = ptA.clone();
  } else {
    const mid0 = faceVerts[0].clone().lerp(faceVerts[1], 0.5);
    const oppIdx = Math.floor(faceVerts.length / 2);
    const mid1 = faceVerts[oppIdx].clone().lerp(faceVerts[(oppIdx + 1) % faceVerts.length], 0.5);
    const dir = new THREE.Vector3().subVectors(mid1, mid0).normalize();
    cutNormal = new THREE.Vector3().crossVectors(faceNormal, dir).normalize();
    cutOrigin = mid0;
  }

  if (cutNormal.lengthSq() < 1e-8) {
    return { changed: false, error: 'Knife cut direction is degenerate' };
  }

  const pair = splitSingleFaceByPlane(mesh, faceIndex, cutNormal, cutOrigin);
  if (!pair) {
    return { changed: false, error: 'Knife cut did not divide the face into two polygons' };
  }

  mesh.faces.splice(faceIndex, 1, pair[0], pair[1]);
  mesh.invalidateTopology();
  mergeByDistance(mesh, 1e-4);

  return {
    changed: true,
    newSelection: [Math.min(faceIndex, mesh.faces.length - 1), Math.min(faceIndex + 1, mesh.faces.length - 1)],
    vertexCount: mesh.vertices.length,
    faceCount: mesh.faces.length
  };
}

// ==================== SOLIDIFY MODIFIER ====================

export function solidifyMesh(mesh, options = {}) {
  if (!mesh || mesh.vertices.length === 0 || mesh.faces.length === 0) {
    return { changed: false, error: 'Mesh is empty' };
  }

  const thickness = Math.max(0.002, Math.min(5.0, Number(options.thickness) || 0.08));
  const offset = Math.max(-1.0, Math.min(1.0, options.offset !== undefined ? Number(options.offset) : -1.0));
  const fillRim = options.fillRim !== undefined
    ? Boolean(options.fillRim)
    : (options.fill_rim !== undefined ? Boolean(options.fill_rim) : true);

  const origVertCount = mesh.vertices.length;
  const origFaces = mesh.faces.map((f) => [...f]);
  const vertexNormals = mesh.computeVertexNormals();

  // offset = -1 -> outer stays in place (0), inner goes inward (-thickness)
  // offset =  0 -> symmetric (+thickness/2, -thickness/2)
  // offset = +1 -> outer goes outward (+thickness), inner stays in place (0)
  const outerShift = thickness * (offset + 1) * 0.5;
  const innerShift = thickness * (offset - 1) * 0.5;

  const newVertices = [];
  for (let i = 0; i < origVertCount; i++) {
    const v = mesh.vertices[i];
    const n = vertexNormals[i] || new THREE.Vector3(0, 1, 0);
    newVertices.push(
      new THREE.Vector3(
        v.x + n.x * outerShift,
        v.y + n.y * outerShift,
        v.z + n.z * outerShift
      )
    );
  }
  for (let i = 0; i < origVertCount; i++) {
    const v = mesh.vertices[i];
    const n = vertexNormals[i] || new THREE.Vector3(0, 1, 0);
    newVertices.push(
      new THREE.Vector3(
        v.x + n.x * innerShift,
        v.y + n.y * innerShift,
        v.z + n.z * innerShift
      )
    );
  }

  const newFaces = [];
  const directedEdges = new Set();

  // Outer shell faces (unchanged winding)
  for (const f of origFaces) {
    newFaces.push([...f]);
    for (let i = 0; i < f.length; i++) {
      const a = f[i];
      const b = f[(i + 1) % f.length];
      directedEdges.add(`${a}_${b}`);
    }
  }

  // Inner shell faces (reversed winding so normals point opposite)
  for (const f of origFaces) {
    const innerFace = [];
    for (let i = f.length - 1; i >= 0; i--) {
      innerFace.push(f[i] + origVertCount);
    }
    newFaces.push(innerFace);
  }

  // Stitch boundary rim quads if fillRim is enabled
  let rimQuads = 0;
  if (fillRim) {
    for (const f of origFaces) {
      for (let i = 0; i < f.length; i++) {
        const a = f[i];
        const b = f[(i + 1) % f.length];
        if (!directedEdges.has(`${b}_${a}`)) {
          // Boundary edge: stitch outer (a -> b) to inner (bInner -> aInner)
          newFaces.push([a, b, b + origVertCount, a + origVertCount]);
          rimQuads++;
        }
      }
    }
  }

  mesh.vertices = newVertices;
  mesh.faces = newFaces;
  mesh.invalidateTopology();

  return {
    changed: true,
    thickness,
    offset,
    fillRim,
    rimQuads,
    vertexCount: mesh.vertices.length,
    faceCount: mesh.faces.length
  };
}

export function applyModifierToObject(sceneManager, objectId, options = {}) {
  const rec = getMeshRecord(sceneManager, objectId);
  const modifier = String(options.modifier || 'solidify').toLowerCase();

  if (modifier === 'solidify') {
    const res = solidifyMesh(rec.editableMesh, options);
    if (!res.changed) throw new Error(res.error || 'Solidify modifier failed');
    sceneManager.rebuildMeshGeometry(rec);
    return {
      ok: true,
      objectId,
      modifier: 'solidify',
      thickness: res.thickness,
      offset: res.offset,
      fillRim: res.fillRim,
      rimQuads: res.rimQuads,
      vertexCount: res.vertexCount,
      faceCount: res.faceCount
    };
  }

  if (modifier === 'subdivide') {
    const allFaces = rec.editableMesh.faces.map((_, idx) => idx);
    const res = rec.editableMesh.subdivideFaces(allFaces);
    if (!res.changed) throw new Error('Subdivide modifier failed');
    sceneManager.rebuildMeshGeometry(rec);
    return {
      ok: true,
      objectId,
      modifier: 'subdivide',
      vertexCount: rec.editableMesh.vertices.length,
      faceCount: rec.editableMesh.faces.length
    };
  }

  throw new Error(`Unsupported modifier '${modifier}'. Supported: solidify, subdivide`);
}
