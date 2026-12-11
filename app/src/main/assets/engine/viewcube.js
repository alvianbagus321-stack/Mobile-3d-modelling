import * as THREE from 'three';

const AXES = [
  { key: 'right', label: 'X', vec: new THREE.Vector3(1, 0, 0), color: '#EF4444', positive: true },
  { key: 'left', label: '-X', vec: new THREE.Vector3(-1, 0, 0), color: '#EF4444', positive: false },
  { key: 'top', label: 'Y', vec: new THREE.Vector3(0, 1, 0), color: '#22C55E', positive: true },
  { key: 'bottom', label: '-Y', vec: new THREE.Vector3(0, -1, 0), color: '#22C55E', positive: false },
  { key: 'front', label: 'Z', vec: new THREE.Vector3(0, 0, 1), color: '#3B82F6', positive: true },
  { key: 'back', label: '-Z', vec: new THREE.Vector3(0, 0, -1), color: '#3B82F6', positive: false }
];

const _invQuat = new THREE.Quaternion();
const _tmpVec = new THREE.Vector3();

/**
 * Interactive Blender-style 3D Navigation Axis Gizmo rendered via HiDPI 2D canvas
 * synchronized with the active Three.js camera orientation at 60fps.
 */
export class AxisNavigationGizmo {
  constructor(canvas, onSelectPreset) {
    this.canvas = canvas;
    this.ctx = canvas.getContext('2d');
    this.onSelectPreset = onSelectPreset;
    this.projectedNodes = [];
    this.size = 92;
    this.resize();
    this.bindInput();
  }

  resize() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const rect = this.canvas.getBoundingClientRect();
    this.size = Math.max(72, rect.width || 92);
    this.canvas.width = Math.round(this.size * dpr);
    this.canvas.height = Math.round(this.size * dpr);
    this.ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  bindInput() {
    let downX = 0;
    let downY = 0;

    this.canvas.addEventListener('pointerdown', (e) => {
      e.stopPropagation();
      const rect = this.canvas.getBoundingClientRect();
      downX = e.clientX - rect.left;
      downY = e.clientY - rect.top;
    });

    this.canvas.addEventListener('pointerup', (e) => {
      e.stopPropagation();
      const rect = this.canvas.getBoundingClientRect();
      const x = e.clientX - rect.left;
      const y = e.clientY - rect.top;
      if (Math.hypot(x - downX, y - downY) > 14) return;

      // Hit-test front-most axis handle first
      let best = null;
      let bestDist = 17;
      for (let i = this.projectedNodes.length - 1; i >= 0; i--) {
        const node = this.projectedNodes[i];
        const dist = Math.hypot(x - node.sx, y - node.sy);
        if (dist <= bestDist) {
          best = node;
          bestDist = dist;
        }
      }
      if (best && this.onSelectPreset) {
        this.onSelectPreset(best.key);
      }
    });
  }

  render(camera) {
    if (!camera || !this.ctx) return;
    const ctx = this.ctx;
    const half = this.size / 2;
    const armLen = this.size * 0.33;

    ctx.clearRect(0, 0, this.size, this.size);

    _invQuat.copy(camera.quaternion).invert();

    const projected = AXES.map((axis) => {
      _tmpVec.copy(axis.vec).applyQuaternion(_invQuat);
      return {
        key: axis.key,
        label: axis.label,
        color: axis.color,
        positive: axis.positive,
        x: _tmpVec.x,
        y: _tmpVec.y,
        z: _tmpVec.z,
        sx: half + _tmpVec.x * armLen,
        sy: half - _tmpVec.y * armLen
      };
    });

    // Painter's algorithm: back to front
    projected.sort((a, b) => a.z - b.z);
    this.projectedNodes = projected;

    // Subtle origin dot
    ctx.beginPath();
    ctx.arc(half, half, 2.5, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(220, 226, 236, 0.35)';
    ctx.fill();

    for (const node of projected) {
      const depthAlpha = node.z < -0.25 ? 0.5 : 1.0;

      if (node.positive) {
        ctx.beginPath();
        ctx.moveTo(half, half);
        ctx.lineTo(node.sx, node.sy);
        ctx.strokeStyle = node.color;
        ctx.globalAlpha = depthAlpha * 0.9;
        ctx.lineWidth = 2.2;
        ctx.stroke();
      }

      const radius = node.positive ? 10.5 : 7.5;
      ctx.beginPath();
      ctx.arc(node.sx, node.sy, radius, 0, Math.PI * 2);
      ctx.globalAlpha = depthAlpha;

      if (node.positive) {
        ctx.fillStyle = node.color;
        ctx.fill();
        ctx.fillStyle = '#0F1115';
        ctx.font = '700 10px sans-serif';
        ctx.textAlign = 'center';
        ctx.textBaseline = 'middle';
        ctx.fillText(node.label, node.sx, node.sy + 0.5);
      } else {
        ctx.fillStyle = 'rgba(22, 24, 29, 0.85)';
        ctx.fill();
        ctx.lineWidth = 1.6;
        ctx.strokeStyle = node.color;
        ctx.stroke();
      }
      ctx.globalAlpha = 1.0;
    }
  }
}
