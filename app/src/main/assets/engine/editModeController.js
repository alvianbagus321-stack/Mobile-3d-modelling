import * as THREE from 'three';
import {
  buildLoopCutPreviewSegments,
  loopCutMesh,
  knifeSplitFace,
  mergeByDistance
} from './mesh_ops_cut_merge.js';

function createCircleSpriteTexture() {
  const size = 64;
  const c = document.createElement('canvas');
  c.width = size;
  c.height = size;
  const ctx = c.getContext('2d');
  ctx.clearRect(0, 0, size, size);

  ctx.beginPath();
  ctx.arc(size / 2, size / 2, size * 0.42, 0, Math.PI * 2);
  ctx.fillStyle = '#0E1117';
  ctx.fill();

  ctx.beginPath();
  ctx.arc(size / 2, size / 2, size * 0.30, 0, Math.PI * 2);
  ctx.fillStyle = '#FFFFFF';
  ctx.fill();

  const tex = new THREE.CanvasTexture(c);
  tex.needsUpdate = true;
  return tex;
}

function pointToSegmentDistSq2D(px, py, x1, y1, x2, y2) {
  const dx = x2 - x1;
  const dy = y2 - y1;
  const lenSq = dx * dx + dy * dy;
  if (lenSq < 1e-6) {
    const ex = px - x1;
    const ey = py - y1;
    return { distSq: ex * ex + ey * ey, t: 0 };
  }
  const t = Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / lenSq));
  const projX = x1 + t * dx;
  const projY = y1 + t * dy;
  const ex = px - projX;
  const ey = py - projY;
  return { distSq: ex * ex + ey * ey, t };
}

export class EditModeController {
  constructor(sceneManager, scene, transformControls, onStateMutated) {
    this.sceneManager = sceneManager;
    this.scene = scene;
    this.transformControls = transformControls;
    this.onStateMutated = onStateMutated;

    this.active = false;
    this.editObjectId = null;
    this.selectionMode = 'face';
    this.selectedIndices = [];

    this.overlayGroup = new THREE.Group();
    this.overlayGroup.name = '__edit_mode_overlays__';
    this.overlayGroup.userData.__isHelper = true;

    this.vertexSprite = createCircleSpriteTexture();
    this.cageLines = null;
    this.vertexPointsUnselected = null;
    this.vertexPointsSelected = null;
    this.edgeHighlightGroup = null;
    this.faceHighlightMesh = null;
    this.loopCutPreviewLines = null;
    this.knifeMarkerGroup = null;

    this.interactiveTool = null; // null | 'loop_cut' | 'knife'
    this.loopCutState = { edgeIndex: -1, axis: 'y', cuts: 1, slide: 0 };
    this.knifePendingPoint = null;
    this.knifePendingFace = -1;

    this.selectionPivot = new THREE.Object3D();
    this.selectionPivot.name = '__edit_selection_pivot__';
    this.scene.add(this.selectionPivot);

    this._dragActive = false;
    this._dragStartPivotLocalMatrix = new THREE.Matrix4();
    this._dragStartPivotLocalMatrixInv = new THREE.Matrix4();
    this._dragStartVerts = new Map();
  }

  getActiveRecord() {
    if (!this.active || !this.editObjectId) return null;
    return this.sceneManager.records.get(this.editObjectId) || null;
  }

  enter(objectId) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec || !rec.editableMesh || !rec.object3d.isMesh) {
      return { ok: false, error: 'Select a mesh object to enter Edit Mode' };
    }
    if (rec.meta.locked) {
      return { ok: false, error: 'Unlock this object before entering Edit Mode' };
    }

    this.exit(false);
    this.active = true;
    this.editObjectId = objectId;
    this.selectedIndices = [];
    this.interactiveTool = null;
    this.loopCutState = { edgeIndex: -1, axis: 'y', cuts: 1, slide: 0 };
    this.knifePendingPoint = null;
    this.knifePendingFace = -1;

    if (rec.outlineMesh) {
      rec.outlineMesh.visible = false;
    }
    rec.object3d.add(this.overlayGroup);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  exit(restoreObjectOutline = true) {
    if (!this.active) return;
    const prevRec = this.editObjectId ? this.sceneManager.records.get(this.editObjectId) : null;
    if (prevRec) {
      prevRec.object3d.remove(this.overlayGroup);
      if (restoreObjectOutline) {
        this.sceneManager.rebuildSelectionOutline(prevRec, false);
      }
    }
    this.clearOverlayMeshes();
    this.active = false;
    this.editObjectId = null;
    this.selectedIndices = [];
    this.interactiveTool = null;
    this.loopCutState = { edgeIndex: -1, axis: 'y', cuts: 1, slide: 0 };
    this.knifePendingPoint = null;
    this.knifePendingFace = -1;
    this._dragActive = false;
    this._dragStartVerts.clear();
  }

  setInteractiveTool(tool = null, options = {}) {
    if (!this.active) return { ok: false, error: 'Not in Edit Mode' };
    const normalized = tool === 'loop_cut' || tool === 'knife' ? tool : null;
    this.interactiveTool = normalized;
    this.knifePendingPoint = null;
    this.knifePendingFace = -1;
    if (normalized === 'loop_cut') {
      this.loopCutState = {
        edgeIndex: options.edgeIndex !== undefined ? Number(options.edgeIndex) : this.loopCutState.edgeIndex,
        axis: options.axis || this.loopCutState.axis || 'y',
        cuts: Math.max(1, Math.min(10, Math.round(Number(options.cuts ?? this.loopCutState.cuts) || 1))),
        slide: Math.max(-0.9, Math.min(0.9, Number(options.slide ?? this.loopCutState.slide) || 0))
      };
    } else {
      this.loopCutState.edgeIndex = -1;
    }
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true, tool: this.interactiveTool };
  }

  previewLoopCut(options = {}) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    this.interactiveTool = 'loop_cut';
    this.loopCutState = {
      edgeIndex: options.edgeIndex !== undefined ? Number(options.edgeIndex) : this.loopCutState.edgeIndex,
      axis: options.axis || this.loopCutState.axis || 'y',
      cuts: Math.max(1, Math.min(10, Math.round(Number(options.cuts ?? this.loopCutState.cuts) || 1))),
      slide: Math.max(-0.9, Math.min(0.9, Number(options.slide ?? this.loopCutState.slide) || 0))
    };
    this.rebuildOverlays();
    return {
      ok: true,
      edgeIndex: this.loopCutState.edgeIndex,
      cuts: this.loopCutState.cuts,
      slide: this.loopCutState.slide
    };
  }

  setSelectionMode(mode) {
    if (!['vertex', 'edge', 'face'].includes(mode)) return;
    if (this.selectionMode === mode) return;
    this.selectionMode = mode;
    this.selectedIndices = [];
    if (this.active) {
      this.rebuildOverlays();
      this.syncSelectionPivotAndGizmo();
    }
  }

  selectIndices(indices = [], additive = false, explicitMode = null) {
    const rec = this.getActiveRecord();
    if (!rec) return false;
    if (explicitMode && ['vertex', 'edge', 'face'].includes(explicitMode)) {
      this.selectionMode = explicitMode;
    }

    const mesh = rec.editableMesh;
    const maxCount =
      this.selectionMode === 'vertex'
        ? mesh.vertices.length
        : this.selectionMode === 'edge'
          ? mesh.getEdges().length
          : mesh.faces.length;

    const valid = indices
      .map((n) => Number(n))
      .filter((n) => Number.isInteger(n) && n >= 0 && n < maxCount);

    if (additive) {
      const set = new Set(this.selectedIndices);
      for (const idx of valid) {
        if (set.has(idx)) set.delete(idx);
        else set.add(idx);
      }
      this.selectedIndices = Array.from(set).sort((a, b) => a - b);
    } else {
      this.selectedIndices = Array.from(new Set(valid)).sort((a, b) => a - b);
    }

    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return true;
  }

  selectAllOrNone() {
    const rec = this.getActiveRecord();
    if (!rec) return;
    const mesh = rec.editableMesh;
    const count =
      this.selectionMode === 'vertex'
        ? mesh.vertices.length
        : this.selectionMode === 'edge'
          ? mesh.getEdges().length
          : mesh.faces.length;

    if (this.selectedIndices.length === count) {
      this.selectedIndices = [];
    } else {
      this.selectedIndices = Array.from({ length: count }, (_, i) => i);
    }
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
  }

  selectFacesByNormal(normalVec, angleThresholdDeg = 35, space = 'world', additive = false) {
    const rec = this.getActiveRecord();
    if (!rec) return [];
    const target = new THREE.Vector3(
      Number(normalVec?.x) || 0,
      Number(normalVec?.y) || 0,
      Number(normalVec?.z) || 0
    );
    if (target.lengthSq() < 1e-8) return [];
    target.normalize();

    this.selectionMode = 'face';
    const mesh = rec.editableMesh;
    const cosThreshold = Math.cos(THREE.MathUtils.degToRad(Math.max(1, Math.min(180, angleThresholdDeg))));

    rec.object3d.updateMatrixWorld(true);
    const normalMatrix = new THREE.Matrix3().getNormalMatrix(rec.object3d.matrixWorld);
    const matched = [];

    for (let fi = 0; fi < mesh.faces.length; fi++) {
      const n = mesh.getFaceNormal(fi).clone();
      if (space === 'world') {
        n.applyMatrix3(normalMatrix).normalize();
      }
      if (n.dot(target) >= cosThreshold) {
        matched.push(fi);
      }
    }

    if (additive) {
      const merged = new Set([...this.selectedIndices, ...matched]);
      this.selectedIndices = Array.from(merged).sort((a, b) => a - b);
    } else {
      this.selectedIndices = matched;
    }

    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return this.selectedIndices;
  }

  handleViewportTap(clientX, clientY, canvasRect, camera, multiSelect) {
    const rec = this.getActiveRecord();
    if (!rec) return false;

    const mesh = rec.editableMesh;
    rec.object3d.updateMatrixWorld(true);
    const worldMat = rec.object3d.matrixWorld;
    const width = Math.max(canvasRect.width, 1);
    const height = Math.max(canvasRect.height, 1);
    const px = clientX - canvasRect.left;
    const py = clientY - canvasRect.top;

    let hitIndex = -1;

    if (this.interactiveTool === 'loop_cut') {
      const edges = mesh.getEdges();
      const thresholdSq = 32 * 32;
      let bestScore = Infinity;
      const pA = new THREE.Vector3();
      const pB = new THREE.Vector3();

      for (const e of edges) {
        const va = mesh.vertices[e.a];
        const vb = mesh.vertices[e.b];
        if (!va || !vb) continue;
        pA.set(va.x, va.y, va.z).applyMatrix4(worldMat).project(camera);
        pB.set(vb.x, vb.y, vb.z).applyMatrix4(worldMat).project(camera);
        if ((pA.z < -1 && pB.z < -1) || (pA.z > 1 && pB.z > 1)) continue;

        const sx1 = (pA.x * 0.5 + 0.5) * width;
        const sy1 = (-pA.y * 0.5 + 0.5) * height;
        const sx2 = (pB.x * 0.5 + 0.5) * width;
        const sy2 = (-pB.y * 0.5 + 0.5) * height;

        const { distSq, t } = pointToSegmentDistSq2D(px, py, sx1, sy1, sx2, sy2);
        if (distSq <= thresholdSq) {
          const depth = pA.z + (pB.z - pA.z) * t;
          const score = distSq + (depth + 1) * 40;
          if (score < bestScore) {
            bestScore = score;
            hitIndex = e.index;
          }
        }
      }

      if (hitIndex >= 0) {
        this.loopCutState.edgeIndex = hitIndex;
        this.rebuildOverlays();
        return true;
      }
      return false;
    }

    if (this.interactiveTool === 'knife') {
      const ndc = new THREE.Vector2(
        (px / width) * 2 - 1,
        -(py / height) * 2 + 1
      );
      const raycaster = new THREE.Raycaster();
      raycaster.setFromCamera(ndc, camera);
      const hits = raycaster.intersectObject(rec.object3d, false);
      if (hits.length > 0 && hits[0].faceIndex !== undefined) {
        const faceIdx = mesh.getFaceIndexForTriangle(hits[0].faceIndex);
        if (faceIdx >= 0) {
          const invWorld = worldMat.clone().invert();
          const localPt = hits[0].point.clone().applyMatrix4(invWorld);
          if (this.knifePendingPoint && this.knifePendingFace >= 0 && this.knifePendingPoint.distanceToSquared(localPt) > 1e-5) {
            const firstPt = this.knifePendingPoint;
            const firstFace = this.knifePendingFace;
            this.knifePendingPoint = null;
            this.knifePendingFace = -1;
            const splitRes = knifeSplitFace(mesh, rec, {
              faceIndex: firstFace,
              faceIndexB: faceIdx,
              pointA: { x: firstPt.x, y: firstPt.y, z: firstPt.z },
              pointB: { x: localPt.x, y: localPt.y, z: localPt.z },
              space: 'local'
            });
            if (splitRes.changed) {
              this.selectionMode = 'face';
              this.selectedIndices = splitRes.newSelection || [faceIdx];
              this.sceneManager.rebuildMeshGeometry(rec);
              this.rebuildOverlays();
              this.syncSelectionPivotAndGizmo();
              return true;
            }
          }
          this.knifePendingFace = faceIdx;
          this.knifePendingPoint = localPt;
          this.selectionMode = 'face';
          this.selectIndices([faceIdx], false);
          return true;
        }
      }
      return false;
    }

    if (this.selectionMode === 'vertex') {
      const thresholdSq = 34 * 34;
      let bestScore = Infinity;
      const tmp = new THREE.Vector3();

      for (let i = 0; i < mesh.vertices.length; i++) {
        const v = mesh.vertices[i];
        tmp.set(v.x, v.y, v.z).applyMatrix4(worldMat).project(camera);
        if (tmp.z < -1 || tmp.z > 1) continue;
        const sx = (tmp.x * 0.5 + 0.5) * width;
        const sy = (-tmp.y * 0.5 + 0.5) * height;
        const distSq = (sx - px) * (sx - px) + (sy - py) * (sy - py);
        if (distSq <= thresholdSq) {
          const score = distSq + (tmp.z + 1) * 45;
          if (score < bestScore) {
            bestScore = score;
            hitIndex = i;
          }
        }
      }
    } else if (this.selectionMode === 'edge') {
      const edges = mesh.getEdges();
      const thresholdSq = 30 * 30;
      let bestScore = Infinity;
      const pA = new THREE.Vector3();
      const pB = new THREE.Vector3();

      for (const e of edges) {
        const va = mesh.vertices[e.a];
        const vb = mesh.vertices[e.b];
        if (!va || !vb) continue;
        pA.set(va.x, va.y, va.z).applyMatrix4(worldMat).project(camera);
        pB.set(vb.x, vb.y, vb.z).applyMatrix4(worldMat).project(camera);
        if ((pA.z < -1 && pB.z < -1) || (pA.z > 1 && pB.z > 1)) continue;

        const sx1 = (pA.x * 0.5 + 0.5) * width;
        const sy1 = (-pA.y * 0.5 + 0.5) * height;
        const sx2 = (pB.x * 0.5 + 0.5) * width;
        const sy2 = (-pB.y * 0.5 + 0.5) * height;

        const { distSq, t } = pointToSegmentDistSq2D(px, py, sx1, sy1, sx2, sy2);
        if (distSq <= thresholdSq) {
          const depth = pA.z + (pB.z - pA.z) * t;
          const score = distSq + (depth + 1) * 40;
          if (score < bestScore) {
            bestScore = score;
            hitIndex = e.index;
          }
        }
      }
    } else if (this.selectionMode === 'face') {
      const ndc = new THREE.Vector2(
        (px / width) * 2 - 1,
        -(py / height) * 2 + 1
      );
      const raycaster = new THREE.Raycaster();
      raycaster.setFromCamera(ndc, camera);
      const hits = raycaster.intersectObject(rec.object3d, false);
      if (hits.length > 0 && hits[0].faceIndex !== undefined) {
        hitIndex = mesh.getFaceIndexForTriangle(hits[0].faceIndex);
      }
    }

    if (hitIndex >= 0) {
      this.selectIndices([hitIndex], multiSelect);
      return true;
    } else if (!multiSelect) {
      this.selectIndices([], false);
      return true;
    }
    return false;
  }

  applyExtrude(distance = 0.5) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    if (this.selectedIndices.length === 0) {
      return { ok: false, error: 'Select a face, edge, or vertex first' };
    }
    const res = rec.editableMesh.extrude(this.selectionMode, this.selectedIndices, distance);
    if (!res.changed) return { ok: false, error: 'Nothing extruded' };

    this.selectedIndices = res.newSelection;
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  applyInset(thickness = 0.25, depth = 0) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    if (this.selectionMode !== 'face' || this.selectedIndices.length === 0) {
      return { ok: false, error: 'Select one or more faces to Inset' };
    }
    const res = rec.editableMesh.insetFaces(this.selectedIndices, thickness, depth);
    if (!res.changed) return { ok: false, error: 'Inset failed on current selection' };

    this.selectedIndices = res.newSelection;
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  applySubdivide() {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    let targetFaces = [];
    if (this.selectionMode === 'face') {
      targetFaces = [...this.selectedIndices];
    } else {
      const verts = new Set(rec.editableMesh.getAffectedVertexIndices(this.selectionMode, this.selectedIndices));
      if (verts.size > 0) {
        rec.editableMesh.faces.forEach((f, fi) => {
          if (f.every((v) => verts.has(v))) targetFaces.push(fi);
        });
      }
    }
    if (targetFaces.length === 0) {
      return { ok: false, error: 'Select one or more faces to Subdivide' };
    }
    const res = rec.editableMesh.subdivideFaces(targetFaces);
    if (!res.changed) return { ok: false, error: 'Subdivide failed' };

    this.selectionMode = 'face';
    this.selectedIndices = res.newSelection;
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  applyDelete() {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    if (this.selectedIndices.length === 0) {
      return { ok: false, error: 'Select elements to delete first' };
    }
    const res = rec.editableMesh.deleteElements(this.selectionMode, this.selectedIndices);
    if (!res.changed) return { ok: false, error: 'Nothing deleted' };

    this.selectedIndices = res.newSelection;
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  applyMergeVertices() {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    const affected = rec.editableMesh.getAffectedVertexIndices(this.selectionMode, this.selectedIndices);
    if (affected.length < 2) {
      return { ok: false, error: 'Select at least 2 vertices (or an edge/face) to Merge' };
    }
    const res = rec.editableMesh.mergeVertices(this.selectionMode, this.selectedIndices);
    if (!res.changed) return { ok: false, error: 'Merge did not change geometry' };

    this.selectionMode = 'vertex';
    this.selectedIndices = res.newSelection;
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  applyShadeSmooth(smooth) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    rec.editableMesh.shadeSmooth = Boolean(smooth);
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    return { ok: true };
  }

  applyLoopCut(options = {}) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    const mergedOpts = {
      edgeIndex: options.edgeIndex !== undefined ? options.edgeIndex : this.loopCutState.edgeIndex,
      axis: options.axis || this.loopCutState.axis || 'y',
      cuts: options.cuts ?? this.loopCutState.cuts ?? 1,
      slide: options.slide ?? this.loopCutState.slide ?? 0
    };
    const res = loopCutMesh(rec.editableMesh, mergedOpts);
    if (!res.changed) {
      return { ok: false, error: res.error || 'Loop Cut failed' };
    }

    this.interactiveTool = null;
    this.loopCutState.edgeIndex = -1;
    this.selectionMode = 'edge';
    this.selectedIndices = res.newSelection || [];
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true, ...res };
  }

  applyKnifeSplit(options = {}) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    const splitOpts = { ...options };
    if (!splitOpts.pointA && !splitOpts.point_a && !splitOpts.vertexIndices && !splitOpts.vertex_indices) {
      if (this.selectionMode === 'vertex' && this.selectedIndices.length >= 2) {
        splitOpts.vertexIndices = [
          this.selectedIndices[this.selectedIndices.length - 2],
          this.selectedIndices[this.selectedIndices.length - 1]
        ];
      } else if (this.selectionMode === 'face' && this.selectedIndices.length > 1) {
        splitOpts.faceIndices = [...this.selectedIndices];
      }
    }
    let faceIndex = Number(splitOpts.faceIndex ?? splitOpts.face_index);
    if (!Number.isInteger(faceIndex) || faceIndex < 0) {
      if (this.selectionMode === 'face' && this.selectedIndices.length > 0) {
        faceIndex = this.selectedIndices[0];
      } else if (this.knifePendingFace >= 0) {
        faceIndex = this.knifePendingFace;
      } else {
        faceIndex = 0;
      }
    }
    const res = knifeSplitFace(rec.editableMesh, rec, { ...splitOpts, faceIndex });
    if (!res.changed) {
      return { ok: false, error: res.error || 'Knife Split failed' };
    }

    this.interactiveTool = null;
    this.knifePendingPoint = null;
    this.knifePendingFace = -1;
    this.selectionMode = 'face';
    this.selectedIndices = res.newSelection || [];
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true, ...res };
  }

  applyMergeByDistance(threshold = 0.001) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    const res = mergeByDistance(rec.editableMesh, threshold);
    this.selectedIndices = [];
    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true, ...res };
  }

  applyTransformSelection(deltaPos, deltaRotDeg, scaleVec) {
    const rec = this.getActiveRecord();
    if (!rec) return { ok: false, error: 'Not in Edit Mode' };
    const mesh = rec.editableMesh;
    const vIndices = mesh.getAffectedVertexIndices(this.selectionMode, this.selectedIndices);
    if (vIndices.length === 0) return { ok: false, error: 'No elements selected' };

    const centroid = mesh.getSelectionCentroid(this.selectionMode, this.selectedIndices);
    const euler = new THREE.Euler(
      THREE.MathUtils.degToRad(Number(deltaRotDeg?.x) || 0),
      THREE.MathUtils.degToRad(Number(deltaRotDeg?.y) || 0),
      THREE.MathUtils.degToRad(Number(deltaRotDeg?.z) || 0)
    );
    const quat = new THREE.Quaternion().setFromEuler(euler);
    const scale = new THREE.Vector3(
      scaleVec?.x ?? 1,
      scaleVec?.y ?? 1,
      scaleVec?.z ?? 1
    );
    const translate = new THREE.Vector3(
      Number(deltaPos?.x) || 0,
      Number(deltaPos?.y) || 0,
      Number(deltaPos?.z) || 0
    );

    const tmp = new THREE.Vector3();
    for (const vi of vIndices) {
      const v = mesh.vertices[vi];
      tmp.set(v.x - centroid.x, v.y - centroid.y, v.z - centroid.z);
      tmp.multiply(scale).applyQuaternion(quat).add(centroid).add(translate);
      v.x = tmp.x;
      v.y = tmp.y;
      v.z = tmp.z;
    }

    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
    this.syncSelectionPivotAndGizmo();
    return { ok: true };
  }

  syncSelectionPivotAndGizmo() {
    if (!this.active) return;
    const rec = this.getActiveRecord();
    const shouldAttach =
      rec &&
      this.sceneManager.transformTool !== 'select' &&
      this.selectedIndices.length > 0;

    if (!shouldAttach) {
      this.transformControls.detach();
      this.transformControls.visible = false;
      return;
    }

    const centroidLocal = rec.editableMesh.getSelectionCentroid(this.selectionMode, this.selectedIndices);
    if (!centroidLocal) {
      this.transformControls.detach();
      this.transformControls.visible = false;
      return;
    }

    rec.object3d.updateMatrixWorld(true);
    const centroidWorld = centroidLocal.clone().applyMatrix4(rec.object3d.matrixWorld);
    const worldQuat = new THREE.Quaternion();
    rec.object3d.getWorldQuaternion(worldQuat);

    this.selectionPivot.position.copy(centroidWorld);
    this.selectionPivot.quaternion.copy(worldQuat);
    this.selectionPivot.scale.set(1, 1, 1);
    this.selectionPivot.updateMatrixWorld(true);

    this.transformControls.setMode(this.sceneManager.transformTool);
    this.transformControls.attach(this.selectionPivot);
    this.transformControls.visible = true;
  }

  beginGizmoDrag() {
    const rec = this.getActiveRecord();
    if (!rec || this.selectedIndices.length === 0) return;

    rec.object3d.updateMatrixWorld(true);
    this.selectionPivot.updateMatrixWorld(true);
    const invObjWorld = rec.object3d.matrixWorld.clone().invert();
    this._dragStartPivotLocalMatrix.copy(invObjWorld).multiply(this.selectionPivot.matrixWorld);
    this._dragStartPivotLocalMatrixInv.copy(this._dragStartPivotLocalMatrix).invert();

    this._dragStartVerts.clear();
    const vIndices = rec.editableMesh.getAffectedVertexIndices(this.selectionMode, this.selectedIndices);
    for (const vi of vIndices) {
      const v = rec.editableMesh.vertices[vi];
      this._dragStartVerts.set(vi, new THREE.Vector3(v.x, v.y, v.z));
    }
    this._dragActive = true;
  }

  updateGizmoDrag() {
    if (!this._dragActive) return;
    const rec = this.getActiveRecord();
    if (!rec) return;

    rec.object3d.updateMatrixWorld(true);
    this.selectionPivot.updateMatrixWorld(true);

    const invObjWorld = rec.object3d.matrixWorld.clone().invert();
    const currentPivotLocal = invObjWorld.multiply(this.selectionPivot.matrixWorld);
    const deltaLocal = currentPivotLocal.multiply(this._dragStartPivotLocalMatrixInv);

    const mesh = rec.editableMesh;
    const tmp = new THREE.Vector3();
    for (const [vi, startVec] of this._dragStartVerts.entries()) {
      tmp.copy(startVec).applyMatrix4(deltaLocal);
      mesh.vertices[vi].x = tmp.x;
      mesh.vertices[vi].y = tmp.y;
      mesh.vertices[vi].z = tmp.z;
    }

    this.sceneManager.rebuildMeshGeometry(rec);
    this.rebuildOverlays();
  }

  endGizmoDrag() {
    if (!this._dragActive) return;
    this._dragActive = false;
    this._dragStartVerts.clear();
    this.syncSelectionPivotAndGizmo();
  }

  clearOverlayMeshes() {
    const disposeObj = (obj) => {
      if (!obj) return;
      this.overlayGroup.remove(obj);
      obj.traverse((child) => {
        if (child.geometry) child.geometry.dispose();
        if (child.material) {
          if (Array.isArray(child.material)) child.material.forEach((m) => m.dispose());
          else child.material.dispose();
        }
      });
    };
    disposeObj(this.cageLines);
    disposeObj(this.vertexPointsUnselected);
    disposeObj(this.vertexPointsSelected);
    disposeObj(this.edgeHighlightGroup);
    disposeObj(this.faceHighlightMesh);
    disposeObj(this.loopCutPreviewLines);
    disposeObj(this.knifeMarkerGroup);

    this.cageLines = null;
    this.vertexPointsUnselected = null;
    this.vertexPointsSelected = null;
    this.edgeHighlightGroup = null;
    this.faceHighlightMesh = null;
    this.loopCutPreviewLines = null;
    this.knifeMarkerGroup = null;
  }

  rebuildOverlays() {
    this.clearOverlayMeshes();
    const rec = this.getActiveRecord();
    if (!rec || !rec.editableMesh) return;

    const mesh = rec.editableMesh;
    const edges = mesh.getEdges();

    const cagePositions = [];
    for (const e of edges) {
      const va = mesh.vertices[e.a];
      const vb = mesh.vertices[e.b];
      if (!va || !vb) continue;
      cagePositions.push(va.x, va.y, va.z, vb.x, vb.y, vb.z);
    }
    if (cagePositions.length > 0) {
      const cageGeom = new THREE.BufferGeometry();
      cageGeom.setAttribute('position', new THREE.Float32BufferAttribute(cagePositions, 3));
      const cageMat = new THREE.LineBasicMaterial({
        color: '#22D3EE',
        transparent: true,
        opacity: 0.48,
        depthTest: true
      });
      this.cageLines = new THREE.LineSegments(cageGeom, cageMat);
      this.cageLines.scale.setScalar(1.002);
      this.cageLines.raycast = () => {};
      this.overlayGroup.add(this.cageLines);
    }

    if (this.selectionMode === 'vertex') {
      const selSet = new Set(this.selectedIndices);
      const unselPos = [];
      const selPos = [];
      for (let i = 0; i < mesh.vertices.length; i++) {
        const v = mesh.vertices[i];
        if (selSet.has(i)) selPos.push(v.x, v.y, v.z);
        else unselPos.push(v.x, v.y, v.z);
      }

      if (unselPos.length > 0) {
        const g = new THREE.BufferGeometry();
        g.setAttribute('position', new THREE.Float32BufferAttribute(unselPos, 3));
        const m = new THREE.PointsMaterial({
          color: '#CBD5E1',
          map: this.vertexSprite,
          size: 13,
          sizeAttenuation: false,
          transparent: true,
          alphaTest: 0.25,
          depthTest: false
        });
        this.vertexPointsUnselected = new THREE.Points(g, m);
        this.vertexPointsUnselected.renderOrder = 20;
        this.vertexPointsUnselected.raycast = () => {};
        this.overlayGroup.add(this.vertexPointsUnselected);
      }

      if (selPos.length > 0) {
        const g = new THREE.BufferGeometry();
        g.setAttribute('position', new THREE.Float32BufferAttribute(selPos, 3));
        const m = new THREE.PointsMaterial({
          color: '#FF8C2A',
          map: this.vertexSprite,
          size: 18,
          sizeAttenuation: false,
          transparent: true,
          alphaTest: 0.25,
          depthTest: false
        });
        this.vertexPointsSelected = new THREE.Points(g, m);
        this.vertexPointsSelected.renderOrder = 25;
        this.vertexPointsSelected.raycast = () => {};
        this.overlayGroup.add(this.vertexPointsSelected);
      }
    }

    if (this.selectionMode === 'edge' && this.selectedIndices.length > 0) {
      const group = new THREE.Group();
      const edgeMat = new THREE.MeshBasicMaterial({
        color: '#FF8C2A',
        depthTest: false,
        transparent: true,
        opacity: 0.95
      });
      const up = new THREE.Vector3(0, 1, 0);
      const aVec = new THREE.Vector3();
      const bVec = new THREE.Vector3();
      const dir = new THREE.Vector3();
      const mid = new THREE.Vector3();

      for (const ei of this.selectedIndices) {
        const e = edges[ei];
        if (!e) continue;
        const va = mesh.vertices[e.a];
        const vb = mesh.vertices[e.b];
        if (!va || !vb) continue;
        aVec.set(va.x, va.y, va.z);
        bVec.set(vb.x, vb.y, vb.z);
        dir.subVectors(bVec, aVec);
        const len = dir.length();
        if (len < 1e-5) continue;

        const cyl = new THREE.Mesh(new THREE.CylinderGeometry(0.015, 0.015, len, 6), edgeMat);
        mid.addVectors(aVec, bVec).multiplyScalar(0.5);
        cyl.position.copy(mid);
        cyl.quaternion.setFromUnitVectors(up, dir.normalize());
        cyl.renderOrder = 22;
        cyl.raycast = () => {};
        group.add(cyl);
      }
      this.edgeHighlightGroup = group;
      this.overlayGroup.add(group);
    }

    if (this.selectionMode === 'face' && this.selectedIndices.length > 0) {
      const triPos = [];
      for (const fi of this.selectedIndices) {
        const f = mesh.faces[fi];
        if (!f || f.length < 3) continue;
        const n = mesh.getFaceNormal(fi);
        const eps = 0.003;
        const v0 = mesh.vertices[f[0]];
        if (!v0) continue;
        for (let i = 1; i < f.length - 1; i++) {
          const v1 = mesh.vertices[f[i]];
          const v2 = mesh.vertices[f[i + 1]];
          if (!v1 || !v2) continue;
          triPos.push(
            v0.x + n.x * eps, v0.y + n.y * eps, v0.z + n.z * eps,
            v1.x + n.x * eps, v1.y + n.y * eps, v1.z + n.z * eps,
            v2.x + n.x * eps, v2.y + n.y * eps, v2.z + n.z * eps
          );
        }
      }
      if (triPos.length > 0) {
        const fg = new THREE.BufferGeometry();
        fg.setAttribute('position', new THREE.Float32BufferAttribute(triPos, 3));
        const fm = new THREE.MeshBasicMaterial({
          color: '#FF8C2A',
          transparent: true,
          opacity: 0.44,
          side: THREE.DoubleSide,
          depthWrite: false,
          polygonOffset: true,
          polygonOffsetFactor: -2,
          polygonOffsetUnits: -2
        });
        this.faceHighlightMesh = new THREE.Mesh(fg, fm);
        this.faceHighlightMesh.renderOrder = 18;
        this.faceHighlightMesh.raycast = () => {};
        this.overlayGroup.add(this.faceHighlightMesh);
      }
    }

    if (this.interactiveTool === 'loop_cut') {
      const preview = buildLoopCutPreviewSegments(mesh, this.loopCutState);
      if (preview.edgeIndex >= 0 && preview.positions.length > 0) {
        this.loopCutState.edgeIndex = preview.edgeIndex;
        const pg = new THREE.BufferGeometry();
        pg.setAttribute('position', new THREE.Float32BufferAttribute(preview.positions, 3));
        const pm = new THREE.LineBasicMaterial({
          color: '#FACC15',
          transparent: true,
          opacity: 0.96,
          depthTest: false
        });
        this.loopCutPreviewLines = new THREE.LineSegments(pg, pm);
        this.loopCutPreviewLines.scale.setScalar(1.005);
        this.loopCutPreviewLines.renderOrder = 26;
        this.loopCutPreviewLines.raycast = () => {};
        this.overlayGroup.add(this.loopCutPreviewLines);
      }
    }

    if (this.interactiveTool === 'knife' && this.knifePendingPoint) {
      const markerGroup = new THREE.Group();
      const ptGeom = new THREE.BufferGeometry();
      ptGeom.setAttribute(
        'position',
        new THREE.Float32BufferAttribute([
          this.knifePendingPoint.x,
          this.knifePendingPoint.y,
          this.knifePendingPoint.z
        ], 3)
      );
      const ptMat = new THREE.PointsMaterial({
        color: '#22D3EE',
        map: this.vertexSprite,
        size: 22,
        sizeAttenuation: false,
        transparent: true,
        alphaTest: 0.2,
        depthTest: false
      });
      const ptObj = new THREE.Points(ptGeom, ptMat);
      ptObj.renderOrder = 29;
      ptObj.raycast = () => {};
      markerGroup.add(ptObj);
      this.knifeMarkerGroup = markerGroup;
      this.overlayGroup.add(markerGroup);
    }
  }

  getEditStateSummary() {
    const rec = this.getActiveRecord();
    if (!this.active || !rec || !rec.editableMesh) {
      return {
        workspaceMode: 'object',
        editObjectId: null,
        selectionMode: this.selectionMode,
        selectedIndices: [],
        vertexCount: 0,
        edgeCount: 0,
        faceCount: 0,
        shadeSmooth: false,
        selectionCentroid: null,
        interactiveTool: null,
        knifePendingCount: 0
      };
    }

    const mesh = rec.editableMesh;
    const centroid = mesh.getSelectionCentroid(this.selectionMode, this.selectedIndices);
    const round3 = (n) => Math.round(n * 1000) / 1000;

    return {
      workspaceMode: 'edit',
      editObjectId: this.editObjectId,
      selectionMode: this.selectionMode,
      selectedIndices: [...this.selectedIndices],
      vertexCount: mesh.vertices.length,
      edgeCount: mesh.getEdges().length,
      faceCount: mesh.faces.length,
      shadeSmooth: mesh.shadeSmooth,
      selectionCentroid: centroid
        ? { x: round3(centroid.x), y: round3(centroid.y), z: round3(centroid.z) }
        : null,
      interactiveTool: this.interactiveTool,
      knifePendingCount: this.knifePendingPoint ? 1 : 0
    };
  }
}
