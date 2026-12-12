import * as THREE from 'three';

function clampInt(val, min, max, fallback) {
  const n = Number.isFinite(Number(val)) ? Math.round(Number(val)) : fallback;
  return Math.max(min, Math.min(max, n));
}

function edgeKey(a, b) {
  return a < b ? `${a}_${b}` : `${b}_${a}`;
}

/**
 * Indexed Polygon Mesh (supports quads, triangles, and n-gons) that automatically
 * triangulates cleanly into Three.js BufferGeometry with Flat or Smooth normals.
 */
export class EditableMesh {
  constructor(vertices = [], faces = [], shadeSmooth = false) {
    this.vertices = vertices.map((v) => ({
      x: Number(v.x) || 0,
      y: Number(v.y) || 0,
      z: Number(v.z) || 0
    }));
    this.faces = faces.map((f) => [...f]);
    this.shadeSmooth = Boolean(shadeSmooth);
    this._edgeCache = null;
    this._triToFaceMap = [];
  }

  invalidateTopology() {
    this._edgeCache = null;
  }

  clone() {
    return new EditableMesh(this.vertices, this.faces, this.shadeSmooth);
  }

  serialize() {
    const round4 = (n) => Math.round(n * 10000) / 10000;
    return {
      vertices: this.vertices.map((v) => [round4(v.x), round4(v.y), round4(v.z)]),
      faces: this.faces.map((f) => [...f]),
      shadeSmooth: this.shadeSmooth
    };
  }

  static deserialize(data) {
    if (!data || !Array.isArray(data.vertices) || !Array.isArray(data.faces)) {
      return EditableMesh.fromPrimitive('cube', 1, 1);
    }
    const verts = data.vertices.map((v) =>
      Array.isArray(v)
        ? { x: Number(v[0]) || 0, y: Number(v[1]) || 0, z: Number(v[2]) || 0 }
        : { x: Number(v.x) || 0, y: Number(v.y) || 0, z: Number(v.z) || 0 }
    );
    const faces = data.faces.map((f) => f.map((idx) => Number(idx)));
    return new EditableMesh(verts, faces, Boolean(data.shadeSmooth));
  }

  /**
   * Converts any Three.js BufferGeometry (from GLTFLoader / OBJLoader) into an indexed EditableMesh
   * with welded vertices so imported models remain fully transformable and editable.
   */
  static fromBufferGeometry(geometry, shadeSmooth = false) {
    if (!geometry || !geometry.attributes || !geometry.attributes.position) {
      return EditableMesh.fromPrimitive('cube', 1, 1);
    }
    const pos = geometry.attributes.position;
    const index = geometry.index;
    const collector = EditableMesh._weldVertexCollector();
    const faces = [];

    const addTri = (ia, ib, ic) => {
      if (ia >= pos.count || ib >= pos.count || ic >= pos.count) return;
      const a = collector.add(pos.getX(ia), pos.getY(ia), pos.getZ(ia));
      const b = collector.add(pos.getX(ib), pos.getY(ib), pos.getZ(ib));
      const c = collector.add(pos.getX(ic), pos.getY(ic), pos.getZ(ic));
      if (a !== b && b !== c && c !== a) {
        faces.push([a, b, c]);
      }
    };

    if (index) {
      for (let i = 0; i + 2 < index.count; i += 3) {
        addTri(index.getX(i), index.getX(i + 1), index.getX(i + 2));
      }
    } else {
      for (let i = 0; i + 2 < pos.count; i += 3) {
        addTri(i, i + 1, i + 2);
      }
    }

    if (collector.vertices.length === 0 || faces.length === 0) {
      return EditableMesh.fromPrimitive('cube', 1, 1);
    }
    return new EditableMesh(collector.vertices, faces, Boolean(shadeSmooth));
  }

  getEdges() {
    if (this._edgeCache) return this._edgeCache;
    const map = new Map();
    const list = [];

    for (let fi = 0; fi < this.faces.length; fi++) {
      const f = this.faces[fi];
      const len = f.length;
      if (len < 2) continue;
      for (let i = 0; i < len; i++) {
        const a = f[i];
        const b = f[(i + 1) % len];
        if (a === b) continue;
        const key = edgeKey(a, b);
        let entry = map.get(key);
        if (!entry) {
          entry = { index: list.length, a: Math.min(a, b), b: Math.max(a, b), faces: [] };
          map.set(key, entry);
          list.push(entry);
        }
        entry.faces.push(fi);
      }
    }
    this._edgeCache = list;
    return list;
  }

  getFaceNormal(faceIndex) {
    const face = this.faces[faceIndex];
    const normal = new THREE.Vector3(0, 1, 0);
    if (!face || face.length < 3) return normal;

    let nx = 0;
    let ny = 0;
    let nz = 0;
    for (let i = 0; i < face.length; i++) {
      const curr = this.vertices[face[i]];
      const next = this.vertices[face[(i + 1) % face.length]];
      if (!curr || !next) continue;
      nx += (curr.y - next.y) * (curr.z + next.z);
      ny += (curr.z - next.z) * (curr.x + next.x);
      nz += (curr.x - next.x) * (curr.y + next.y);
    }
    normal.set(nx, ny, nz);
    if (normal.lengthSq() > 1e-10) {
      normal.normalize();
    } else {
      normal.set(0, 1, 0);
    }
    return normal;
  }

  getFaceCenter(faceIndex) {
    const face = this.faces[faceIndex];
    const center = new THREE.Vector3();
    if (!face || face.length === 0) return center;
    for (const vi of face) {
      const v = this.vertices[vi];
      if (v) {
        center.x += v.x;
        center.y += v.y;
        center.z += v.z;
      }
    }
    center.divideScalar(face.length);
    return center;
  }

  computeVertexNormals() {
    const normals = this.vertices.map(() => new THREE.Vector3());
    for (let fi = 0; fi < this.faces.length; fi++) {
      const face = this.faces[fi];
      if (face.length < 3) continue;
      const fn = this.getFaceNormal(fi);
      for (const vi of face) {
        if (normals[vi]) {
          normals[vi].add(fn);
        }
      }
    }
    for (const n of normals) {
      if (n.lengthSq() > 1e-10) n.normalize();
      else n.set(0, 1, 0);
    }
    return normals;
  }

  getAffectedVertexIndices(selectionMode, selectedIndices = []) {
    const set = new Set();
    if (selectionMode === 'vertex') {
      for (const vi of selectedIndices) {
        if (vi >= 0 && vi < this.vertices.length) set.add(vi);
      }
    } else if (selectionMode === 'edge') {
      const edges = this.getEdges();
      for (const ei of selectedIndices) {
        const e = edges[ei];
        if (e) {
          set.add(e.a);
          set.add(e.b);
        }
      }
    } else if (selectionMode === 'face') {
      for (const fi of selectedIndices) {
        const f = this.faces[fi];
        if (f) {
          for (const vi of f) set.add(vi);
        }
      }
    }
    return Array.from(set);
  }

  getSelectionCentroid(selectionMode, selectedIndices = []) {
    const vIndices = this.getAffectedVertexIndices(selectionMode, selectedIndices);
    if (vIndices.length === 0) return null;
    const center = new THREE.Vector3();
    for (const vi of vIndices) {
      const v = this.vertices[vi];
      center.x += v.x;
      center.y += v.y;
      center.z += v.z;
    }
    center.divideScalar(vIndices.length);
    return center;
  }

  toBufferGeometry() {
    const positions = [];
    const normals = [];
    const uvs = [];
    const triToFace = [];

    const smoothNormals = this.shadeSmooth ? this.computeVertexNormals() : null;

    for (let fi = 0; fi < this.faces.length; fi++) {
      const face = this.faces[fi];
      if (!face || face.length < 3) continue;
      const faceNormal = this.getFaceNormal(fi);
      const ax = Math.abs(faceNormal.x);
      const ay = Math.abs(faceNormal.y);
      const az = Math.abs(faceNormal.z);
      // Triplanar box projection axes based on dominant face normal
      const projAxis = (ay >= ax && ay >= az) ? 'y' : (ax >= az ? 'x' : 'z');

      const v0 = this.vertices[face[0]];
      if (!v0) continue;

      for (let i = 1; i < face.length - 1; i++) {
        const v1 = this.vertices[face[i]];
        const v2 = this.vertices[face[i + 1]];
        if (!v1 || !v2) continue;

        const triVerts = [
          { v: v0, idx: face[0] },
          { v: v1, idx: face[i] },
          { v: v2, idx: face[i + 1] }
        ];

        for (const item of triVerts) {
          positions.push(item.v.x, item.v.y, item.v.z);
          const n = this.shadeSmooth ? smoothNormals[item.idx] : faceNormal;
          normals.push(n.x, n.y, n.z);
          if (projAxis === 'y') {
            uvs.push(item.v.x * 0.5 + 0.5, item.v.z * 0.5 + 0.5);
          } else if (projAxis === 'x') {
            uvs.push(item.v.z * 0.5 + 0.5, item.v.y * 0.5 + 0.5);
          } else {
            uvs.push(item.v.x * 0.5 + 0.5, item.v.y * 0.5 + 0.5);
          }
        }
        triToFace.push(fi);
      }
    }

    const geometry = new THREE.BufferGeometry();
    geometry.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
    geometry.setAttribute('normal', new THREE.Float32BufferAttribute(normals, 3));
    geometry.setAttribute('uv', new THREE.Float32BufferAttribute(uvs, 2));
    geometry.computeBoundingSphere();
    geometry.computeBoundingBox();

    this._triToFaceMap = triToFace;
    return geometry;
  }

  getFaceIndexForTriangle(triIndex) {
    if (triIndex < 0 || triIndex >= this._triToFaceMap.length) return -1;
    return this._triToFaceMap[triIndex];
  }

  getTriangleCount() {
    let tris = 0;
    for (const f of this.faces) {
      if (f.length >= 3) tris += f.length - 2;
    }
    return tris;
  }

  // ==================== EDIT MODE MODELING OPERATIONS ====================

  extrude(selectionMode, selectedIndices, distance = 0.5) {
    const d = Number.isFinite(Number(distance)) ? Number(distance) : 0.5;
    if (!selectedIndices || selectedIndices.length === 0) {
      return { changed: false, newSelection: [] };
    }

    if (selectionMode === 'face') {
      return this._extrudeFaces(selectedIndices, d);
    }
    if (selectionMode === 'edge') {
      return this._extrudeEdges(selectedIndices, d);
    }
    if (selectionMode === 'vertex') {
      return this._extrudeVertices(selectedIndices, d);
    }
    return { changed: false, newSelection: [] };
  }

  _extrudeFaces(faceIndices, distance) {
    const validFaces = Array.from(new Set(faceIndices)).filter(
      (fi) => fi >= 0 && fi < this.faces.length && this.faces[fi].length >= 3
    );
    if (validFaces.length === 0) return { changed: false, newSelection: [] };

    const avgNormal = new THREE.Vector3();
    for (const fi of validFaces) {
      avgNormal.add(this.getFaceNormal(fi));
    }
    if (avgNormal.lengthSq() > 1e-8) avgNormal.normalize();
    else avgNormal.set(0, 1, 0);

    const directedEdges = new Set();
    const boundaryEdges = [];
    const oldVertToNewVert = new Map();

    for (const fi of validFaces) {
      const f = this.faces[fi];
      for (let i = 0; i < f.length; i++) {
        const u = f[i];
        const v = f[(i + 1) % f.length];
        directedEdges.add(`${u}->${v}`);
        if (!oldVertToNewVert.has(u)) {
          const orig = this.vertices[u];
          const newIdx = this.vertices.length;
          this.vertices.push({
            x: orig.x + avgNormal.x * distance,
            y: orig.y + avgNormal.y * distance,
            z: orig.z + avgNormal.z * distance
          });
          oldVertToNewVert.set(u, newIdx);
        }
      }
    }

    for (const fi of validFaces) {
      const f = this.faces[fi];
      for (let i = 0; i < f.length; i++) {
        const u = f[i];
        const v = f[(i + 1) % f.length];
        if (!directedEdges.has(`${v}->${u}`)) {
          boundaryEdges.push([u, v]);
        }
      }
    }

    for (const fi of validFaces) {
      this.faces[fi] = this.faces[fi].map((vi) => oldVertToNewVert.get(vi));
    }

    for (const [u, v] of boundaryEdges) {
      const newU = oldVertToNewVert.get(u);
      const newV = oldVertToNewVert.get(v);
      this.faces.push([u, v, newV, newU]);
    }

    this.invalidateTopology();
    return { changed: true, newSelection: validFaces };
  }

  _extrudeEdges(edgeIndices, distance) {
    const edges = this.getEdges();
    const validEdges = Array.from(new Set(edgeIndices))
      .map((ei) => edges[ei])
      .filter(Boolean);
    if (validEdges.length === 0) return { changed: false, newSelection: [] };

    const avgNormal = new THREE.Vector3();
    for (const e of validEdges) {
      for (const fi of e.faces) {
        avgNormal.add(this.getFaceNormal(fi));
      }
    }
    if (avgNormal.lengthSq() > 1e-8) avgNormal.normalize();
    else avgNormal.set(0, 1, 0);

    const oldToNew = new Map();
    const newEdgeKeys = [];

    for (const e of validEdges) {
      for (const vi of [e.a, e.b]) {
        if (!oldToNew.has(vi)) {
          const orig = this.vertices[vi];
          const newIdx = this.vertices.length;
          this.vertices.push({
            x: orig.x + avgNormal.x * distance,
            y: orig.y + avgNormal.y * distance,
            z: orig.z + avgNormal.z * distance
          });
          oldToNew.set(vi, newIdx);
        }
      }
      const newA = oldToNew.get(e.a);
      const newB = oldToNew.get(e.b);
      this.faces.push([e.a, e.b, newB, newA]);
      newEdgeKeys.push(edgeKey(newA, newB));
    }

    this.invalidateTopology();
    const updatedEdges = this.getEdges();
    const keySet = new Set(newEdgeKeys);
    const newSelection = updatedEdges
      .filter((e) => keySet.has(edgeKey(e.a, e.b)))
      .map((e) => e.index);

    return { changed: true, newSelection };
  }

  _extrudeVertices(vertexIndices, distance) {
    const valid = Array.from(new Set(vertexIndices)).filter(
      (vi) => vi >= 0 && vi < this.vertices.length
    );
    if (valid.length === 0) return { changed: false, newSelection: [] };

    const vNormals = this.computeVertexNormals();
    const avgNormal = new THREE.Vector3();
    for (const vi of valid) avgNormal.add(vNormals[vi]);
    if (avgNormal.lengthSq() > 1e-8) avgNormal.normalize();
    else avgNormal.set(0, 1, 0);

    const newSelection = [];
    for (const vi of valid) {
      const orig = this.vertices[vi];
      const newIdx = this.vertices.length;
      this.vertices.push({
        x: orig.x + avgNormal.x * distance,
        y: orig.y + avgNormal.y * distance,
        z: orig.z + avgNormal.z * distance
      });
      newSelection.push(newIdx);
    }

    if (valid.length >= 2) {
      for (let i = 0; i < valid.length - 1; i++) {
        this.faces.push([valid[i], valid[i + 1], newSelection[i + 1], newSelection[i]]);
      }
    }

    this.invalidateTopology();
    return { changed: true, newSelection };
  }

  insetFaces(faceIndices, thickness = 0.25, depth = 0) {
    const t = Math.max(0.05, Math.min(0.9, Number(thickness) || 0.25));
    const d = Number.isFinite(Number(depth)) ? Number(depth) : 0;
    const validFaces = Array.from(new Set(faceIndices)).filter(
      (fi) => fi >= 0 && fi < this.faces.length && this.faces[fi].length >= 3
    );
    if (validFaces.length === 0) return { changed: false, newSelection: [] };

    for (const fi of validFaces) {
      const origFace = [...this.faces[fi]];
      const center = this.getFaceCenter(fi);
      const normal = this.getFaceNormal(fi);
      const innerVerts = [];

      for (const vi of origFace) {
        const v = this.vertices[vi];
        const newIdx = this.vertices.length;
        this.vertices.push({
          x: v.x + (center.x - v.x) * t + normal.x * d,
          y: v.y + (center.y - v.y) * t + normal.y * d,
          z: v.z + (center.z - v.z) * t + normal.z * d
        });
        innerVerts.push(newIdx);
      }

      this.faces[fi] = innerVerts;

      const n = origFace.length;
      for (let i = 0; i < n; i++) {
        const next = (i + 1) % n;
        this.faces.push([origFace[i], origFace[next], innerVerts[next], innerVerts[i]]);
      }
    }

    this.invalidateTopology();
    return { changed: true, newSelection: validFaces };
  }

  subdivideFaces(faceIndices) {
    const validFaces = Array.from(new Set(faceIndices)).filter(
      (fi) => fi >= 0 && fi < this.faces.length && this.faces[fi].length >= 3
    );
    if (validFaces.length === 0) return { changed: false, newSelection: [] };

    const validSet = new Set(validFaces);
    const midpointCache = new Map();

    const getEdgeMidpoint = (a, b) => {
      const key = edgeKey(a, b);
      if (midpointCache.has(key)) return midpointCache.get(key);
      const va = this.vertices[a];
      const vb = this.vertices[b];
      const idx = this.vertices.length;
      this.vertices.push({
        x: (va.x + vb.x) * 0.5,
        y: (va.y + vb.y) * 0.5,
        z: (va.z + vb.z) * 0.5
      });
      midpointCache.set(key, idx);
      return idx;
    };

    const nextFaces = [];
    const newSelectedFaces = [];

    for (let fi = 0; fi < this.faces.length; fi++) {
      const face = this.faces[fi];
      if (!validSet.has(fi)) {
        nextFaces.push([...face]);
        continue;
      }

      const mids = [];
      for (let i = 0; i < face.length; i++) {
        mids.push(getEdgeMidpoint(face[i], face[(i + 1) % face.length]));
      }

      if (face.length === 3) {
        const [a, b, c] = face;
        const [ab, bc, ca] = mids;
        const sub = [
          [a, ab, ca],
          [ab, b, bc],
          [ca, bc, c],
          [ab, bc, ca]
        ];
        for (const sf of sub) {
          newSelectedFaces.push(nextFaces.length);
          nextFaces.push(sf);
        }
      } else {
        const center = this.getFaceCenter(fi);
        const centerIdx = this.vertices.length;
        this.vertices.push({ x: center.x, y: center.y, z: center.z });

        const n = face.length;
        for (let i = 0; i < n; i++) {
          const prevMid = mids[(i - 1 + n) % n];
          const currVert = face[i];
          const nextMid = mids[i];
          newSelectedFaces.push(nextFaces.length);
          nextFaces.push([prevMid, currVert, nextMid, centerIdx]);
        }
      }
    }

    // Patch unselected neighbors sharing split edges to prevent T-junction cracks
    const newSelSet = new Set(newSelectedFaces);
    for (let fi = 0; fi < nextFaces.length; fi++) {
      if (newSelSet.has(fi)) continue;
      const face = nextFaces[fi];
      const patched = [];
      for (let i = 0; i < face.length; i++) {
        const a = face[i];
        const b = face[(i + 1) % face.length];
        patched.push(a);
        const key = edgeKey(a, b);
        if (midpointCache.has(key)) {
          const mid = midpointCache.get(key);
          if (!face.includes(mid)) {
            patched.push(mid);
          }
        }
      }
      nextFaces[fi] = patched;
    }

    this.faces = nextFaces;
    this.invalidateTopology();
    return { changed: true, newSelection: newSelectedFaces };
  }

  deleteElements(selectionMode, selectedIndices) {
    if (!selectedIndices || selectedIndices.length === 0) {
      return { changed: false, newSelection: [] };
    }

    if (selectionMode === 'face') {
      const delSet = new Set(selectedIndices);
      const before = this.faces.length;
      this.faces = this.faces.filter((_, fi) => !delSet.has(fi));
      if (this.faces.length === before) return { changed: false, newSelection: [] };
      this._compactUnusedVertices();
      this.invalidateTopology();
      return { changed: true, newSelection: [] };
    }

    if (selectionMode === 'edge') {
      const edges = this.getEdges();
      const facesToRemove = new Set();
      for (const ei of selectedIndices) {
        const e = edges[ei];
        if (e) {
          for (const fi of e.faces) facesToRemove.add(fi);
        }
      }
      if (facesToRemove.size === 0) return { changed: false, newSelection: [] };
      this.faces = this.faces.filter((_, fi) => !facesToRemove.has(fi));
      this._compactUnusedVertices();
      this.invalidateTopology();
      return { changed: true, newSelection: [] };
    }

    if (selectionMode === 'vertex') {
      const delVerts = new Set(selectedIndices);
      const beforeV = this.vertices.length;
      this.faces = this.faces.filter((f) => !f.some((vi) => delVerts.has(vi)));
      const remap = new Map();
      const nextVerts = [];
      for (let i = 0; i < this.vertices.length; i++) {
        if (!delVerts.has(i)) {
          remap.set(i, nextVerts.length);
          nextVerts.push(this.vertices[i]);
        }
      }
      if (nextVerts.length === beforeV) return { changed: false, newSelection: [] };
      this.vertices = nextVerts;
      this.faces = this.faces.map((f) => f.map((vi) => remap.get(vi)));
      this._compactUnusedVertices();
      this.invalidateTopology();
      return { changed: true, newSelection: [] };
    }

    return { changed: false, newSelection: [] };
  }

  mergeVertices(selectionMode, selectedIndices) {
    const vIndices = this.getAffectedVertexIndices(selectionMode, selectedIndices);
    if (vIndices.length < 2) {
      return { changed: false, newSelection: [] };
    }

    const sorted = [...vIndices].sort((a, b) => a - b);
    const targetIdx = sorted[0];
    const mergeSet = new Set(sorted);

    let cx = 0;
    let cy = 0;
    let cz = 0;
    for (const vi of sorted) {
      const v = this.vertices[vi];
      cx += v.x;
      cy += v.y;
      cz += v.z;
    }
    this.vertices[targetIdx] = {
      x: cx / sorted.length,
      y: cy / sorted.length,
      z: cz / sorted.length
    };

    const cleanedFaces = [];
    for (const f of this.faces) {
      const remapped = f.map((vi) => (mergeSet.has(vi) ? targetIdx : vi));
      const deduped = [];
      for (let i = 0; i < remapped.length; i++) {
        const curr = remapped[i];
        const prev = deduped.length > 0 ? deduped[deduped.length - 1] : null;
        if (curr !== prev) deduped.push(curr);
      }
      if (deduped.length > 1 && deduped[0] === deduped[deduped.length - 1]) {
        deduped.pop();
      }
      const uniqueVerts = new Set(deduped);
      if (deduped.length >= 3 && uniqueVerts.size >= 3) {
        cleanedFaces.push(deduped);
      }
    }

    this.faces = cleanedFaces;
    const remap = this._compactUnusedVertices();
    this.invalidateTopology();

    const finalTarget = remap.has(targetIdx) ? remap.get(targetIdx) : -1;
    return {
      changed: true,
      newSelection: finalTarget >= 0 ? [finalTarget] : []
    };
  }

  _compactUnusedVertices() {
    const used = new Set();
    for (const f of this.faces) {
      for (const vi of f) used.add(vi);
    }
    const remap = new Map();
    const nextVerts = [];
    for (let i = 0; i < this.vertices.length; i++) {
      if (used.has(i)) {
        remap.set(i, nextVerts.length);
        nextVerts.push(this.vertices[i]);
      }
    }
    this.vertices = nextVerts;
    this.faces = this.faces.map((f) => f.map((vi) => remap.get(vi)));
    return remap;
  }

  // ==================== PRIMITIVE BUILDERS (CLEAN QUAD TOPOLOGY) ====================

  static fromPrimitive(type, segmentsA, segmentsB) {
    switch (type) {
      case 'cube':
        return EditableMesh._buildBox(1, 1, 1, clampInt(segmentsA, 1, 12, 1), clampInt(segmentsB, 1, 12, 1));
      case 'plane':
        return EditableMesh._buildPlane(1.6, 1.6, clampInt(segmentsA, 1, 20, 1), clampInt(segmentsB, 1, 20, 1));
      case 'uv_sphere':
        return EditableMesh._buildUVSphere(0.62, clampInt(segmentsA, 8, 48, 24), clampInt(segmentsB, 6, 32, 16));
      case 'cylinder':
        return EditableMesh._buildCylinder(0.5, 1.2, clampInt(segmentsA, 6, 48, 24), clampInt(segmentsB, 1, 12, 1));
      case 'cone':
        return EditableMesh._buildCone(0.55, 1.25, clampInt(segmentsA, 4, 48, 24), clampInt(segmentsB, 1, 12, 1));
      case 'torus':
        return EditableMesh._buildTorus(0.55, 0.2, clampInt(segmentsA, 6, 32, 16), clampInt(segmentsB, 12, 64, 32));
      case 'icosphere':
        return EditableMesh._buildIcosphere(0.62, clampInt(segmentsA, 0, 4, 1));
      default:
        return EditableMesh._buildBox(1, 1, 1, 1, 1);
    }
  }

  static _weldVertexCollector() {
    const vertices = [];
    const lookup = new Map();
    const add = (x, y, z) => {
      const kx = Math.round(x * 10000);
      const ky = Math.round(y * 10000);
      const kz = Math.round(z * 10000);
      const key = `${kx}_${ky}_${kz}`;
      if (lookup.has(key)) return lookup.get(key);
      const idx = vertices.length;
      vertices.push({ x, y, z });
      lookup.set(key, idx);
      return idx;
    };
    return { vertices, add };
  }

  static _buildBox(w, h, d, segXZ, segY) {
    const collector = EditableMesh._weldVertexCollector();
    const faces = [];

    const buildSide = (uAxis, vAxis, wAxis, uDir, vDir, width, height, depth, gridX, gridY) => {
      const halfW = width / 2;
      const halfH = height / 2;
      const halfD = depth / 2;
      const grid = [];
      for (let iy = 0; iy <= gridY; iy++) {
        const row = [];
        const y = (iy / gridY) * height - halfH;
        for (let ix = 0; ix <= gridX; ix++) {
          const x = (ix / gridX) * width - halfW;
          const pt = { x: 0, y: 0, z: 0 };
          pt[uAxis] = x * uDir;
          pt[vAxis] = y * vDir;
          pt[wAxis] = halfD;
          row.push(collector.add(pt.x, pt.y, pt.z));
        }
        grid.push(row);
      }
      for (let iy = 0; iy < gridY; iy++) {
        for (let ix = 0; ix < gridX; ix++) {
          const a = grid[iy][ix];
          const b = grid[iy + 1][ix];
          const c = grid[iy + 1][ix + 1];
          const dIdx = grid[iy][ix + 1];
          faces.push([a, b, c, dIdx]);
        }
      }
    };

    buildSide('z', 'y', 'x', -1, -1, d, h, w, segXZ, segY);
    buildSide('z', 'y', 'x', 1, -1, d, h, -w, segXZ, segY);
    buildSide('x', 'z', 'y', 1, 1, w, d, h, segXZ, segXZ);
    buildSide('x', 'z', 'y', 1, -1, w, d, -h, segXZ, segXZ);
    buildSide('x', 'y', 'z', 1, -1, w, h, d, segXZ, segY);
    buildSide('x', 'y', 'z', -1, -1, w, h, -d, segXZ, segY);

    return new EditableMesh(collector.vertices, faces, false);
  }

  static _buildPlane(w, d, segX, segZ) {
    const vertices = [];
    const faces = [];
    for (let iz = 0; iz <= segZ; iz++) {
      const z = (iz / segZ - 0.5) * d;
      for (let ix = 0; ix <= segX; ix++) {
        const x = (ix / segX - 0.5) * w;
        vertices.push({ x, y: 0, z });
      }
    }
    const stride = segX + 1;
    for (let iz = 0; iz < segZ; iz++) {
      for (let ix = 0; ix < segX; ix++) {
        const a = iz * stride + ix;
        const b = (iz + 1) * stride + ix;
        const c = (iz + 1) * stride + (ix + 1);
        const dIdx = iz * stride + (ix + 1);
        faces.push([a, b, c, dIdx]);
      }
    }
    return new EditableMesh(vertices, faces, false);
  }

  static _buildUVSphere(radius, widthSegs, heightSegs) {
    const vertices = [];
    const faces = [];

    const topIdx = 0;
    vertices.push({ x: 0, y: radius, z: 0 });

    const ringStarts = [];
    for (let iy = 1; iy < heightSegs; iy++) {
      const v = iy / heightSegs;
      const phi = v * Math.PI;
      const y = radius * Math.cos(phi);
      const r = radius * Math.sin(phi);
      ringStarts.push(vertices.length);
      for (let ix = 0; ix < widthSegs; ix++) {
        const theta = (ix / widthSegs) * Math.PI * 2;
        vertices.push({
          x: -r * Math.cos(theta),
          y,
          z: r * Math.sin(theta)
        });
      }
    }

    const bottomIdx = vertices.length;
    vertices.push({ x: 0, y: -radius, z: 0 });

    const firstRing = ringStarts[0];
    for (let ix = 0; ix < widthSegs; ix++) {
      const next = (ix + 1) % widthSegs;
      faces.push([topIdx, firstRing + ix, firstRing + next]);
    }

    for (let r = 0; r < ringStarts.length - 1; r++) {
      const r0 = ringStarts[r];
      const r1 = ringStarts[r + 1];
      for (let ix = 0; ix < widthSegs; ix++) {
        const next = (ix + 1) % widthSegs;
        faces.push([r0 + ix, r1 + ix, r1 + next, r0 + next]);
      }
    }

    const lastRing = ringStarts[ringStarts.length - 1];
    for (let ix = 0; ix < widthSegs; ix++) {
      const next = (ix + 1) % widthSegs;
      faces.push([lastRing + next, lastRing + ix, bottomIdx]);
    }

    return new EditableMesh(vertices, faces, true);
  }

  static _buildCylinder(radius, height, radialSegs, heightSegs) {
    const vertices = [];
    const faces = [];
    const halfH = height / 2;

    const rings = [];
    for (let iy = 0; iy <= heightSegs; iy++) {
      const y = halfH - (iy / heightSegs) * height;
      const ring = [];
      for (let ix = 0; ix < radialSegs; ix++) {
        const theta = (ix / radialSegs) * Math.PI * 2;
        ring.push(vertices.length);
        vertices.push({
          x: radius * Math.sin(theta),
          y,
          z: radius * Math.cos(theta)
        });
      }
      rings.push(ring);
    }

    for (let iy = 0; iy < heightSegs; iy++) {
      for (let ix = 0; ix < radialSegs; ix++) {
        const next = (ix + 1) % radialSegs;
        faces.push([rings[iy][ix], rings[iy + 1][ix], rings[iy + 1][next], rings[iy][next]]);
      }
    }

    faces.push([...rings[0]]);
    faces.push([...rings[heightSegs]].reverse());

    return new EditableMesh(vertices, faces, false);
  }

  static _buildCone(radius, height, radialSegs, heightSegs) {
    const vertices = [];
    const faces = [];
    const halfH = height / 2;

    const apexIdx = 0;
    vertices.push({ x: 0, y: halfH, z: 0 });

    const rings = [];
    for (let iy = 1; iy <= heightSegs; iy++) {
      const frac = iy / heightSegs;
      const y = halfH - frac * height;
      const r = radius * frac;
      const ring = [];
      for (let ix = 0; ix < radialSegs; ix++) {
        const theta = (ix / radialSegs) * Math.PI * 2;
        ring.push(vertices.length);
        vertices.push({ x: r * Math.sin(theta), y, z: r * Math.cos(theta) });
      }
      rings.push(ring);
    }

    for (let ix = 0; ix < radialSegs; ix++) {
      const next = (ix + 1) % radialSegs;
      faces.push([apexIdx, rings[0][ix], rings[0][next]]);
    }

    for (let r = 0; r < rings.length - 1; r++) {
      for (let ix = 0; ix < radialSegs; ix++) {
        const next = (ix + 1) % radialSegs;
        faces.push([rings[r][ix], rings[r + 1][ix], rings[r + 1][next], rings[r][next]]);
      }
    }

    faces.push([...rings[rings.length - 1]].reverse());

    return new EditableMesh(vertices, faces, false);
  }

  static _buildTorus(majorR, minorR, minorSegs, majorSegs) {
    const vertices = [];
    const faces = [];

    for (let j = 0; j < majorSegs; j++) {
      const u = (j / majorSegs) * Math.PI * 2;
      const cosU = Math.cos(u);
      const sinU = Math.sin(u);
      for (let i = 0; i < minorSegs; i++) {
        const v = (i / minorSegs) * Math.PI * 2;
        const cosV = Math.cos(v);
        const sinV = Math.sin(v);
        const x = (majorR + minorR * cosV) * cosU;
        const y = minorR * sinV;
        const z = (majorR + minorR * cosV) * sinU;
        vertices.push({ x, y, z });
      }
    }

    for (let j = 0; j < majorSegs; j++) {
      const jNext = (j + 1) % majorSegs;
      for (let i = 0; i < minorSegs; i++) {
        const iNext = (i + 1) % minorSegs;
        const a = j * minorSegs + i;
        const b = jNext * minorSegs + i;
        const c = jNext * minorSegs + iNext;
        const d = j * minorSegs + iNext;
        faces.push([a, d, c, b]);
      }
    }

    return new EditableMesh(vertices, faces, true);
  }

  static _buildIcosphere(radius, detail) {
    const raw = new THREE.IcosahedronGeometry(radius, detail);
    const pos = raw.attributes.position;
    const collector = EditableMesh._weldVertexCollector();
    const faces = [];

    for (let i = 0; i < pos.count; i += 3) {
      const a = collector.add(pos.getX(i), pos.getY(i), pos.getZ(i));
      const b = collector.add(pos.getX(i + 1), pos.getY(i + 1), pos.getZ(i + 1));
      const c = collector.add(pos.getX(i + 2), pos.getY(i + 2), pos.getZ(i + 2));
      if (a !== b && b !== c && c !== a) {
        faces.push([a, b, c]);
      }
    }
    raw.dispose();
    return new EditableMesh(collector.vertices, faces, false);
  }
}
