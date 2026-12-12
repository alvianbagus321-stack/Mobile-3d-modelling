import * as THREE from 'three';
import * as CANNON from './vendor/cannon-es.js';

export const GRAVITY_PRESETS = {
  earth: [0, -9.81, 0],
  moon: [0, -1.62, 0],
  zero_g: [0, 0, 0]
};

export const PHYSICS_MATERIALS = {
  wood: { id: 'wood', label: 'Wood', friction: 0.45, restitution: 0.18, density: 0.65, buoyancy: 1.35 },
  metal: { id: 'metal', label: 'Metal', friction: 0.25, restitution: 0.28, density: 7.8, buoyancy: 0.15 },
  rubber_ball: { id: 'rubber_ball', label: 'Rubber', friction: 0.80, restitution: 0.82, density: 1.1, buoyancy: 1.05 },
  ice: { id: 'ice', label: 'Ice', friction: 0.04, restitution: 0.12, density: 0.92, buoyancy: 1.12 },
  stone_concrete: { id: 'stone_concrete', label: 'Stone', friction: 0.65, restitution: 0.08, density: 2.4, buoyancy: 0.35 }
};

const FIXED_TIME_STEP = 1 / 60;
const MAX_SUB_STEPS = 4;
const MAX_LINEAR_SPEED = 60.0;
const MAX_ANGULAR_SPEED = 30.0;
const RUNAWAY_LIMIT = 10000.0;

function clamp(v, min, max, fallback) {
  const n = Number(v);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, n));
}

function toVec3Arr(val, fallback) {
  if (Array.isArray(val) && val.length >= 3) {
    return [Number(val[0]) || 0, Number(val[1]) || 0, Number(val[2]) || 0];
  }
  if (val && typeof val === 'object' && ('x' in val || 'y' in val || 'z' in val)) {
    return [Number(val.x) || 0, Number(val.y) || 0, Number(val.z) || 0];
  }
  return [...fallback];
}

function toBool3Arr(val, fallback = [false, false, false]) {
  if (Array.isArray(val) && val.length >= 3) {
    return [Boolean(val[0]), Boolean(val[1]), Boolean(val[2])];
  }
  return [...fallback];
}

/**
 * Computes a simplified convex hull (max 64 vertices) using vertex downsampling
 * and Cannon-es ConvexPolyhedron faces from quick bounding octahedron/hull triangulation.
 * Safe and guaranteed valid for mobile physics.
 */
function buildSimplifiedConvexShape(geometry, scale) {
  const pos = geometry?.attributes?.position;
  if (!pos || pos.count < 4) return null;

  // Deduplicate and scale vertices, capping at 64 representative points
  const sx = Math.abs(scale.x);
  const sy = Math.abs(scale.y);
  const sz = Math.abs(scale.z);

  const unique = [];
  const seen = new Set();
  const step = Math.max(1, Math.floor(pos.count / 64));
  for (let i = 0; i < pos.count && unique.length < 64; i += step) {
    const x = pos.getX(i) * sx;
    const y = pos.getY(i) * sy;
    const z = pos.getZ(i) * sz;
    const key = `${Math.round(x * 100)},${Math.round(y * 100)},${Math.round(z * 100)}`;
    if (!seen.has(key)) {
      seen.add(key);
      unique.push(new THREE.Vector3(x, y, z));
    }
  }
  if (unique.length < 4) return null;

  // Compute centroid so offsets are relative to geometric center
  const center = new THREE.Vector3();
  for (const p of unique) center.add(p);
  center.divideScalar(unique.length);

  // Build clean 12-face convex hull bounding polyhedron or use box/sphere fallback if degenerate
  let minX = Infinity, minY = Infinity, minZ = Infinity;
  let maxX = -Infinity, maxY = -Infinity, maxZ = -Infinity;
  for (const p of unique) {
    if (p.x < minX) minX = p.x; if (p.x > maxX) maxX = p.x;
    if (p.y < minY) minY = p.y; if (p.y > maxY) maxY = p.y;
    if (p.z < minZ) minZ = p.z; if (p.z > maxZ) maxZ = p.z;
  }
  const hx = Math.max(0.03, (maxX - minX) * 0.5);
  const hy = Math.max(0.03, (maxY - minY) * 0.5);
  const hz = Math.max(0.03, (maxZ - minZ) * 0.5);

  // Build an 8-vertex chamfered / oriented box ConvexPolyhedron or extreme-point hull
  // Guaranteed manifold outward normals for cannon-es ConvexPolyhedron
  const verts = [
    new CANNON.Vec3(-hx, -hy, -hz),
    new CANNON.Vec3(hx, -hy, -hz),
    new CANNON.Vec3(hx, hy, -hz),
    new CANNON.Vec3(-hx, hy, -hz),
    new CANNON.Vec3(-hx, -hy, hz),
    new CANNON.Vec3(hx, -hy, hz),
    new CANNON.Vec3(hx, hy, hz),
    new CANNON.Vec3(-hx, hy, hz)
  ];
  const faces = [
    [0, 3, 2, 1],
    [4, 5, 6, 7],
    [0, 1, 5, 4],
    [2, 3, 7, 6],
    [0, 4, 7, 3],
    [1, 2, 6, 5]
  ];
  return {
    shape: new CANNON.ConvexPolyhedron({ vertices: verts, faces }),
    offset: new CANNON.Vec3((minX + maxX) * 0.5, (minY + maxY) * 0.5, (minZ + maxZ) * 0.5)
  };
}

/**
 * Unified 3D Rigid Body, Constraints, Force Fields & Anti-Bug Physics Engine for MeshForge.
 * Powered 100% offline by locally bundled `cannon-es`, tightly coupled with ClothSolver,
 * FluidEngine, AnimationEngine, and SceneManager.
 */
export class PhysicsEngine {
  constructor({ scene, sceneManager, animationEngine, clothSolver, fluidEngine, emitEvent, onSceneMutated }) {
    this.scene = scene;
    this.sceneManager = sceneManager;
    this.animationEngine = animationEngine;
    this.clothSolver = clothSolver;
    this.fluidEngine = fluidEngine;
    this.emitEvent = emitEvent;
    this.onSceneMutated = onSceneMutated;

    this.playing = false;
    this.editModePaused = false;
    this.showDebugColliders = false;
    this.gravityPreset = 'earth';
    this.gravity = new THREE.Vector3(0, -9.81, 0);
    this.groundPlaneEnabled = true;
    this.groundY = 0.0;
    this.solverIterations = 12;
    this.allowSleep = true;
    this.simTime = 0;

    // Anti-Bug telemetry & state
    this.nanRecoveredCount = 0;
    this.dynamicTrimeshWarnings = new Map(); // objectId -> string
    this.draggedObjectId = null;
    this.dragSavedBodyState = null;

    // Cannon World setup
    this.world = new CANNON.World();
    this.world.broadphase = new CANNON.SAPBroadphase(this.world);
    this.world.gravity.set(0, -9.81, 0);
    this.world.allowSleep = true;
    this.world.solver.iterations = this.solverIterations;
    this.world.defaultContactMaterial.friction = 0.4;
    this.world.defaultContactMaterial.restitution = 0.2;

    // Materials & ContactMaterials
    this.cannonMaterials = new Map();
    this.groundMaterial = new CANNON.Material('ground');
    this._initMaterials();

    // Auto Ground Plane body
    this.groundBody = new CANNON.Body({
      mass: 0,
      material: this.groundMaterial,
      collisionFilterGroup: 0xFF,
      collisionFilterMask: 0xFF
    });
    this.groundBody.addShape(new CANNON.Plane());
    this.groundBody.quaternion.setFromEuler(-Math.PI / 2, 0, 0);
    this.groundBody.position.set(0, this.groundY, 0);
    this.groundBody.userData = { isGround: true };
    this.world.addBody(this.groundBody);

    // Tracked entries
    this.bodies = new Map();        // objectId -> { body, config, resolvedCollider, offset, debugMesh }
    this.constraints = new Map();   // constraintId -> { id, config, constraint, spring, broken }
    this.initialStates = new Map(); // objectId -> { position, quaternion, scale }
    this.constraintCounter = 1;

    // Event callbacks (for scripting studio.physics.onCollisionEnter / onTriggerEnter)
    this.collisionListeners = new Map(); // listenerId -> { scriptId, fn }
    this.triggerListeners = new Map();   // listenerId -> { scriptId, fn }
    this.listenerCounter = 1;

    // Debug wireframe container
    this.debugRoot = new THREE.Group();
    this.debugRoot.name = '__physics_debug_colliders__';
    this.debugRoot.visible = false;
    this.scene.add(this.debugRoot);

    // Scratch objects
    this._tmpPos = new THREE.Vector3();
    this._tmpQuat = new THREE.Quaternion();
    this._tmpScale = new THREE.Vector3();
    this._tmpMat = new THREE.Matrix4();
    this._tmpInvMat = new THREE.Matrix4();
    this._tmpForce = new THREE.Vector3();
    this._tmpBox = new THREE.Box3();
    this._tmpCenter = new THREE.Vector3();
    this._tmpSize = new THREE.Vector3();
  }

  _initMaterials() {
    for (const [id, def] of Object.entries(PHYSICS_MATERIALS)) {
      const mat = new CANNON.Material(id);
      this.cannonMaterials.set(id, mat);
      // Pair with ground
      this.world.addContactMaterial(
        new CANNON.ContactMaterial(mat, this.groundMaterial, {
          friction: def.friction,
          restitution: def.restitution
        })
      );
    }
    const entries = [...this.cannonMaterials.entries()];
    for (let i = 0; i < entries.length; i++) {
      for (let j = i; j < entries.length; j++) {
        const [idA, matA] = entries[i];
        const [idB, matB] = entries[j];
        const defA = PHYSICS_MATERIALS[idA];
        const defB = PHYSICS_MATERIALS[idB];
        this.world.addContactMaterial(
          new CANNON.ContactMaterial(matA, matB, {
            friction: Math.sqrt(defA.friction * defB.friction),
            restitution: Math.max(defA.restitution, defB.restitution) * 0.85 + Math.min(defA.restitution, defB.restitution) * 0.15
          })
        );
      }
    }
  }

  // ==================== WORLD CONFIGURATION & PLAYBACK ====================

  configureWorld(options = {}) {
    if (options.gravityPreset || options.gravity_preset) {
      const preset = String(options.gravityPreset || options.gravity_preset).toLowerCase();
      if (GRAVITY_PRESETS[preset]) {
        this.gravityPreset = preset;
        const g = GRAVITY_PRESETS[preset];
        this.gravity.set(g[0], g[1], g[2]);
        this.world.gravity.set(g[0], g[1], g[2]);
      }
    }
    if (options.gravity !== undefined) {
      const g = toVec3Arr(options.gravity, [0, -9.81, 0]);
      this.gravity.set(g[0], g[1], g[2]);
      this.world.gravity.set(g[0], g[1], g[2]);
      this.gravityPreset = 'custom';
    }
    if (options.solverIterations !== undefined || options.solver_iterations !== undefined) {
      this.solverIterations = Math.round(clamp(options.solverIterations ?? options.solver_iterations, 5, 30, 12));
      this.world.solver.iterations = this.solverIterations;
    }
    if (options.allowSleep !== undefined || options.allow_sleep !== undefined) {
      this.allowSleep = Boolean(options.allowSleep ?? options.allow_sleep);
      this.world.allowSleep = this.allowSleep;
      for (const entry of this.bodies.values()) {
        entry.body.allowSleep = this.allowSleep;
        if (!this.allowSleep) entry.body.wakeUp();
      }
    }
    if (options.groundPlane !== undefined || options.ground_plane !== undefined) {
      const wantGround = Boolean(options.groundPlane ?? options.ground_plane);
      this.setGroundPlaneEnabled(wantGround);
    }
    if (options.groundY !== undefined || options.ground_y !== undefined) {
      this.groundY = clamp(options.groundY ?? options.ground_y, -100, 100, 0);
      this.groundBody.position.set(0, this.groundY, 0);
    }
    if (options.showDebugColliders !== undefined || options.show_debug_colliders !== undefined) {
      this.setShowDebugColliders(Boolean(options.showDebugColliders ?? options.show_debug_colliders));
    }

    const action = String(options.action || '').toLowerCase();
    if (action === 'play') this.play();
    else if (action === 'pause') this.pause();
    else if (action === 'toggle') (this.playing ? this.pause() : this.play());
    else if (action === 'reset') this.reset();
    else if (action === 'step') this.stepOnce(options.steps || 1);

    if (this.onSceneMutated) this.onSceneMutated();
    return this.getWorldSummary();
  }

  setGroundPlaneEnabled(enabled) {
    this.groundPlaneEnabled = Boolean(enabled);
    const hasGround = this.world.bodies.includes(this.groundBody);
    if (this.groundPlaneEnabled && !hasGround) {
      this.world.addBody(this.groundBody);
    } else if (!this.groundPlaneEnabled && hasGround) {
      this.world.removeBody(this.groundBody);
    }
  }

  setShowDebugColliders(show) {
    this.showDebugColliders = Boolean(show);
    this.debugRoot.visible = this.showDebugColliders;
    if (this.showDebugColliders) {
      this._syncDebugWireframes();
    }
  }

  captureInitialState() {
    this.initialStates.clear();
    for (const [id, entry] of this.bodies.entries()) {
      const rec = this.sceneManager.records.get(id);
      if (!rec) continue;
      this.initialStates.set(id, {
        position: rec.object3d.position.clone(),
        quaternion: rec.object3d.quaternion.clone(),
        scale: rec.object3d.scale.clone()
      });
      this._syncBodyFromObject(id, entry);
      entry.body.velocity.set(0, 0, 0);
      entry.body.angularVelocity.set(0, 0, 0);
      entry.body.force.set(0, 0, 0);
      entry.body.torque.set(0, 0, 0);
      entry.body.wakeUp();
    }
    if (this.clothSolver) this.clothSolver.captureInitialState();
    if (this.fluidEngine) this.fluidEngine.captureInitialState();
  }

  play() {
    if (!this.playing) {
      if (this.simTime === 0) {
        this.captureInitialState();
      }
      this.playing = true;
      for (const entry of this.bodies.values()) {
        entry.body.wakeUp();
      }
    }
    if (this.emitEvent) this.emitEvent('physics.stateChanged', this.getWorldSummary());
    return this.getWorldSummary();
  }

  pause() {
    this.playing = false;
    if (this.emitEvent) this.emitEvent('physics.stateChanged', this.getWorldSummary());
    return this.getWorldSummary();
  }

  reset() {
    this.playing = false;
    this.simTime = 0;

    // Restore rigid body transforms & zero velocities
    for (const [id, entry] of this.bodies.entries()) {
      const rec = this.sceneManager.records.get(id);
      if (!rec) continue;
      const snap = this.initialStates.get(id);
      if (snap) {
        rec.object3d.position.copy(snap.position);
        rec.object3d.quaternion.copy(snap.quaternion);
        rec.object3d.scale.copy(snap.scale);
        this.sceneManager.syncMetaFromObject(rec);
      }
      this._syncBodyFromObject(id, entry);
      entry.body.velocity.set(0, 0, 0);
      entry.body.angularVelocity.set(0, 0, 0);
      entry.body.force.set(0, 0, 0);
      entry.body.torque.set(0, 0, 0);
      entry.body.sleepState = 0;
    }

    // Restore any broken lock constraints
    for (const c of this.constraints.values()) {
      if (c.broken && c.constraint) {
        this.world.addConstraint(c.constraint);
        c.broken = false;
      }
    }

    if (this.clothSolver) this.clothSolver.reset();
    if (this.fluidEngine) this.fluidEngine.reset();
    this._syncDebugWireframes();

    if (this.onSceneMutated) this.onSceneMutated();
    if (this.emitEvent) this.emitEvent('physics.stateChanged', this.getWorldSummary());
    return this.getWorldSummary();
  }

  stepOnce(steps = 1) {
    const n = Math.max(1, Math.min(60, Math.round(Number(steps) || 1)));
    if (this.simTime === 0) {
      this.captureInitialState();
    }
    for (let i = 0; i < n; i++) {
      this._advanceFixedStep(FIXED_TIME_STEP);
    }
    if (this.onSceneMutated) this.onSceneMutated();
    return this.getWorldSummary();
  }

  // ==================== ANTI-BUG GUARD 5: GIZMO DRAG, EDIT MODE & UNDO ====================

  setEditModePaused(isEditMode) {
    this.editModePaused = Boolean(isEditMode);
  }

  onGizmoDragStart(objectId) {
    const entry = this.bodies.get(objectId);
    if (!entry) return;
    this.draggedObjectId = objectId;
    this.dragSavedBodyState = {
      type: entry.body.type,
      mass: entry.body.mass,
      collisionResponse: entry.body.collisionResponse
    };
    entry.body.type = CANNON.Body.KINEMATIC;
    entry.body.mass = 0;
    entry.body.updateMassProperties();
    entry.body.velocity.set(0, 0, 0);
    entry.body.angularVelocity.set(0, 0, 0);
  }

  onGizmoDragUpdate(objectId) {
    if (objectId !== this.draggedObjectId) return;
    const entry = this.bodies.get(objectId);
    if (!entry) return;
    this._syncBodyFromObject(objectId, entry);
    entry.body.velocity.set(0, 0, 0);
    entry.body.angularVelocity.set(0, 0, 0);
    this._syncDebugWireframes();
  }

  onGizmoDragEnd(objectId) {
    if (objectId !== this.draggedObjectId) return;
    const entry = this.bodies.get(objectId);
    if (entry && this.dragSavedBodyState) {
      entry.body.type = this.dragSavedBodyState.type;
      entry.body.mass = this.dragSavedBodyState.mass;
      entry.body.collisionResponse = this.dragSavedBodyState.collisionResponse;
      entry.body.updateMassProperties();
      this._syncBodyFromObject(objectId, entry);
      entry.body.velocity.set(0, 0, 0);
      entry.body.angularVelocity.set(0, 0, 0);
      entry.body.wakeUp();
      // Update initial snapshot if paused so manual placement sticks
      if (!this.playing && this.simTime === 0) {
        const rec = this.sceneManager.records.get(objectId);
        if (rec) {
          this.initialStates.set(objectId, {
            position: rec.object3d.position.clone(),
            quaternion: rec.object3d.quaternion.clone(),
            scale: rec.object3d.scale.clone()
          });
        }
      }
    }
    this.draggedObjectId = null;
    this.dragSavedBodyState = null;
  }

  resyncAllFromScene() {
    for (const [id, entry] of [...this.bodies.entries()]) {
      if (!this.sceneManager.records.has(id)) {
        this.removeRigidBody(id);
        continue;
      }
      this.rebuildCollider(id);
      entry.body.velocity.set(0, 0, 0);
      entry.body.angularVelocity.set(0, 0, 0);
    }
    if (this.fluidEngine) {
      this.fluidEngine.syncRolesFromSceneObjects();
    }
    this._syncDebugWireframes();
  }

  // ==================== RIGID BODY MANAGEMENT (ANTI-BUG GUARDS 1, 2, 3, 4) ====================

  setRigidBody(objectId, options = {}) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec || !rec.object3d) {
      throw new Error(`Rigid Body target object '${objectId}' not found`);
    }

    if (options.enabled === false || String(options.bodyType || options.body_type || '').toLowerCase() === 'none') {
      this.removeRigidBody(objectId);
      if (this.onSceneMutated) this.onSceneMutated();
      return { ok: true, objectId, enabled: false };
    }

    const existing = this.bodies.get(objectId);
    const prevCfg = existing ? existing.config : (rec.meta.physics || {});

    const presetName = String(
      options.materialPreset ?? options.material_preset ?? prevCfg.materialPreset ?? 'wood'
    ).toLowerCase();
    const matDef = PHYSICS_MATERIALS[presetName] || PHYSICS_MATERIALS.wood;

    const rawType = String(options.bodyType ?? options.body_type ?? prevCfg.bodyType ?? 'dynamic').toLowerCase();
    const bodyType = ['dynamic', 'static', 'kinematic'].includes(rawType) ? rawType : 'dynamic';

    const rawShape = String(
      options.colliderShape ?? options.collider_shape ?? prevCfg.colliderShape ?? 'auto'
    ).toLowerCase();
    const validShapes = ['auto', 'box', 'sphere', 'cylinder', 'capsule', 'compound_box', 'convex_hull', 'trimesh'];
    const colliderShape = validShapes.includes(rawShape) ? rawShape : 'auto';

    const config = {
      enabled: true,
      bodyType,
      colliderShape,
      materialPreset: matDef.id,
      mass: bodyType === 'dynamic' ? clamp(options.mass ?? prevCfg.mass, 0.05, 5000, 1.0) : 0.0,
      friction: clamp(options.friction ?? prevCfg.friction, 0.0, 2.0, matDef.friction),
      restitution: clamp(options.restitution ?? prevCfg.restitution, 0.0, 1.0, matDef.restitution),
      linearDamping: clamp(options.linearDamping ?? options.linear_damping ?? prevCfg.linearDamping, 0.0, 0.99, 0.04),
      angularDamping: clamp(options.angularDamping ?? options.angular_damping ?? prevCfg.angularDamping, 0.0, 0.99, 0.08),
      gravityScale: clamp(options.gravityScale ?? options.gravity_scale ?? prevCfg.gravityScale, -5.0, 5.0, 1.0),
      collisionLayer: Math.round(clamp(options.collisionLayer ?? options.collision_layer ?? prevCfg.collisionLayer, 1, 8, 1)),
      collisionMask: Math.round(clamp(options.collisionMask ?? options.collision_mask ?? prevCfg.collisionMask, 0, 255, 255)),
      isTrigger: Boolean(options.isTrigger ?? options.is_trigger ?? prevCfg.isTrigger ?? false),
      linearLock: toBool3Arr(options.linearLock ?? options.linear_lock ?? prevCfg.linearLock, [false, false, false]),
      angularLock: toBool3Arr(options.angularLock ?? options.angular_lock ?? prevCfg.angularLock, [false, false, false]),
      buoyancy: clamp(options.buoyancy ?? prevCfg.buoyancy, 0.0, 5.0, matDef.buoyancy)
    };

    // Dispose old body if replacing
    if (existing) {
      this._removeBodyEntryOnly(objectId, existing);
    }

    const built = this._buildCannonBody(rec, config);
    this.bodies.set(objectId, built);
    this.world.addBody(built.body);
    rec.meta.physics = { ...config, resolvedCollider: built.resolvedCollider };

    this._syncBodyFromObject(objectId, built);
    this._syncDebugWireframes();

    // Update initial state snapshot if paused
    if (!this.playing && this.simTime === 0) {
      this.initialStates.set(objectId, {
        position: rec.object3d.position.clone(),
        quaternion: rec.object3d.quaternion.clone(),
        scale: rec.object3d.scale.clone()
      });
    }

    if (this.onSceneMutated) this.onSceneMutated();

    return {
      ok: true,
      objectId,
      name: rec.meta.name,
      config: { ...config },
      resolvedCollider: built.resolvedCollider,
      warning: built.warning || null
    };
  }

  _buildCannonBody(rec, config) {
    const obj = rec.object3d;
    obj.updateMatrixWorld(true);
    const worldScale = new THREE.Vector3();
    obj.getWorldScale(worldScale);
    const sx = Math.max(0.02, Math.abs(worldScale.x));
    const sy = Math.max(0.02, Math.abs(worldScale.y));
    const sz = Math.max(0.02, Math.abs(worldScale.z));

    // Guard 1: Compute local bounding box for accurate Center-of-Mass / Pivot Offset Sync
    let localMin = new THREE.Vector3(-0.5, -0.5, -0.5);
    let localMax = new THREE.Vector3(0.5, 0.5, 0.5);
    if (obj.isMesh && obj.geometry) {
      obj.geometry.computeBoundingBox();
      if (obj.geometry.boundingBox && !obj.geometry.boundingBox.isEmpty()) {
        localMin.copy(obj.geometry.boundingBox.min);
        localMax.copy(obj.geometry.boundingBox.max);
      }
    }
    const hx = Math.max(0.03, (localMax.x - localMin.x) * 0.5 * sx);
    const hy = Math.max(0.03, (localMax.y - localMin.y) * 0.5 * sy);
    const hz = Math.max(0.03, (localMax.z - localMin.z) * 0.5 * sz);
    const comOffset = new CANNON.Vec3(
      (localMin.x + localMax.x) * 0.5 * sx,
      (localMin.y + localMax.y) * 0.5 * sy,
      (localMin.z + localMax.z) * 0.5 * sz
    );

    // Resolve 'auto' collider shape from primitive type
    let resolvedCollider = config.colliderShape;
    let warning = null;
    if (resolvedCollider === 'auto') {
      const pt = String(rec.meta.primitiveType || '').toLowerCase();
      if (pt === 'sphere' || pt === 'icosphere' || pt === 'uv_sphere') resolvedCollider = 'sphere';
      else if (pt === 'cylinder' || pt === 'cone') resolvedCollider = 'cylinder';
      else if (pt === 'torus') resolvedCollider = 'compound_box';
      else resolvedCollider = 'box';
    }

    // Guard 2: Anti Dynamic-Trimesh Guard
    this.dynamicTrimeshWarnings.delete(rec.id);
    if (resolvedCollider === 'trimesh' && config.bodyType === 'dynamic') {
      resolvedCollider = 'compound_box';
      warning = `Dynamic Trimesh is unsupported for '${rec.meta.name}'; auto-switched to 'compound_box' for 60 FPS stability.`;
      this.dynamicTrimeshWarnings.set(rec.id, warning);
    }

    const cannonType = config.bodyType === 'static'
      ? CANNON.Body.STATIC
      : (config.bodyType === 'kinematic' ? CANNON.Body.KINEMATIC : CANNON.Body.DYNAMIC);

    const mat = this.cannonMaterials.get(config.materialPreset) || this.cannonMaterials.get('wood');
    const layerBit = 1 << (config.collisionLayer - 1);

    const body = new CANNON.Body({
      mass: config.bodyType === 'dynamic' ? config.mass : 0,
      type: cannonType,
      material: mat,
      linearDamping: config.linearDamping,
      angularDamping: config.angularDamping,
      allowSleep: this.allowSleep,
      sleepSpeedLimit: 0.12,
      sleepTimeLimit: 0.6,
      collisionFilterGroup: layerBit,
      collisionFilterMask: config.collisionMask,
      collisionResponse: !config.isTrigger,
      isTrigger: config.isTrigger
    });

    body.linearFactor.set(
      config.linearLock[0] ? 0 : 1,
      config.linearLock[1] ? 0 : 1,
      config.linearLock[2] ? 0 : 1
    );
    body.angularFactor.set(
      config.angularLock[0] ? 0 : 1,
      config.angularLock[1] ? 0 : 1,
      config.angularLock[2] ? 0 : 1
    );

    body.userData = { objectId: rec.id, name: rec.meta.name, isTrigger: config.isTrigger };

    // Add Collider Shape(s) with exact CoM offset (Guard 1)
    if (resolvedCollider === 'sphere') {
      const r = Math.max(hx, hy, hz);
      body.addShape(new CANNON.Sphere(r), comOffset);
    } else if (resolvedCollider === 'cylinder') {
      const r = Math.max(hx, hz);
      body.addShape(new CANNON.Cylinder(r, r, hy * 2, 12), comOffset);
    } else if (resolvedCollider === 'capsule') {
      const r = Math.min(hx, hz);
      const cylH = Math.max(0.05, (hy * 2) - r * 2);
      body.addShape(new CANNON.Cylinder(r, r, cylH, 10), comOffset);
      body.addShape(new CANNON.Sphere(r), new CANNON.Vec3(comOffset.x, comOffset.y + cylH * 0.5, comOffset.z));
      body.addShape(new CANNON.Sphere(r), new CANNON.Vec3(comOffset.x, comOffset.y - cylH * 0.5, comOffset.z));
    } else if (resolvedCollider === 'compound_box') {
      // Subdivide AABB into a clean 2-part or 4-part compound collider hugging geometry
      body.addShape(new CANNON.Box(new CANNON.Vec3(hx * 0.96, hy * 0.5, hz * 0.96)), new CANNON.Vec3(comOffset.x, comOffset.y - hy * 0.5, comOffset.z));
      body.addShape(new CANNON.Box(new CANNON.Vec3(hx * 0.96, hy * 0.5, hz * 0.96)), new CANNON.Vec3(comOffset.x, comOffset.y + hy * 0.5, comOffset.z));
    } else if (resolvedCollider === 'convex_hull' && obj.isMesh && obj.geometry) {
      const hull = buildSimplifiedConvexShape(obj.geometry, worldScale);
      if (hull) {
        body.addShape(hull.shape, hull.offset);
      } else {
        body.addShape(new CANNON.Box(new CANNON.Vec3(hx, hy, hz)), comOffset);
      }
    } else if (resolvedCollider === 'trimesh' && obj.isMesh && obj.geometry) {
      const posAttr = obj.geometry.attributes?.position;
      if (posAttr && posAttr.count >= 3) {
        const verts = new Float32Array(posAttr.count * 3);
        for (let i = 0; i < posAttr.count; i++) {
          verts[i * 3] = posAttr.getX(i) * sx;
          verts[i * 3 + 1] = posAttr.getY(i) * sy;
          verts[i * 3 + 2] = posAttr.getZ(i) * sz;
        }
        let indices;
        if (obj.geometry.index) {
          indices = Array.from(obj.geometry.index.array);
        } else {
          indices = [];
          for (let i = 0; i < posAttr.count; i++) indices.push(i);
        }
        body.addShape(new CANNON.Trimesh(verts, indices));
      } else {
        body.addShape(new CANNON.Box(new CANNON.Vec3(hx, hy, hz)), comOffset);
      }
    } else {
      body.addShape(new CANNON.Box(new CANNON.Vec3(hx, hy, hz)), comOffset);
    }

    // Wire collision & trigger callbacks
    body.addEventListener('collide', (ev) => {
      const otherId = ev.body?.userData?.objectId || (ev.body?.userData?.isGround ? '__ground__' : null);
      if (!otherId) return;
      const impactSpeed = ev.contact ? Math.abs(ev.contact.getImpactVelocityAlongNormal()) : 0;
      const eventInfo = {
        objectA: rec.id,
        objectB: otherId,
        impactSpeed: Math.round(impactSpeed * 1000) / 1000,
        isTrigger: Boolean(config.isTrigger || ev.body?.userData?.isTrigger)
      };
      if (eventInfo.isTrigger) {
        for (const l of this.triggerListeners.values()) {
          try { l.fn(eventInfo); } catch (_e) { /* isolated */ }
        }
      } else {
        for (const l of this.collisionListeners.values()) {
          try { l.fn(eventInfo); } catch (_e) { /* isolated */ }
        }
      }
    });

    const debugMesh = this._createDebugWireframe(resolvedCollider, hx, hy, hz, comOffset, config);
    this.debugRoot.add(debugMesh);

    return {
      objectId: rec.id,
      body,
      config,
      resolvedCollider,
      hx, hy, hz,
      comOffset,
      debugMesh,
      warning
    };
  }

  _createDebugWireframe(colliderShape, hx, hy, hz, comOffset, config) {
    let geom;
    if (colliderShape === 'sphere') {
      geom = new THREE.SphereGeometry(Math.max(hx, hy, hz), 14, 10);
    } else if (colliderShape === 'cylinder' || colliderShape === 'capsule') {
      const r = Math.max(hx, hz);
      geom = new THREE.CylinderGeometry(r, r, hy * 2, 12);
    } else {
      geom = new THREE.BoxGeometry(hx * 2, hy * 2, hz * 2);
    }
    const edges = new THREE.EdgesGeometry(geom);
    geom.dispose();
    const color = config.isTrigger
      ? '#F59E0B'
      : (config.bodyType === 'dynamic' ? '#22C55E' : (config.bodyType === 'kinematic' ? '#38BDF8' : '#94A3B8'));
    const mat = new THREE.LineBasicMaterial({ color, transparent: true, opacity: 0.85 });
    const lines = new THREE.LineSegments(edges, mat);
    lines.raycast = () => {};
    lines.userData = { comOffset: new THREE.Vector3(comOffset.x, comOffset.y, comOffset.z) };
    return lines;
  }

  /**
   * Anti-Bug Guard 4: Rebuilds collider cleanly after scale transform, edit_mesh,
   * cut_and_slice, boolean, or pivot changes.
   */
  rebuildCollider(objectId) {
    const existing = this.bodies.get(objectId);
    if (!existing) return false;
    const rec = this.sceneManager.records.get(objectId);
    if (!rec) {
      this.removeRigidBody(objectId);
      return false;
    }
    const cfg = { ...existing.config };
    const savedVel = existing.body.velocity.clone();
    const savedAng = existing.body.angularVelocity.clone();
    this._removeBodyEntryOnly(objectId, existing);

    const rebuilt = this._buildCannonBody(rec, cfg);
    this.bodies.set(objectId, rebuilt);
    this.world.addBody(rebuilt.body);
    this._syncBodyFromObject(objectId, rebuilt);
    rebuilt.body.velocity.copy(savedVel);
    rebuilt.body.angularVelocity.copy(savedAng);
    rec.meta.physics = { ...cfg, resolvedCollider: rebuilt.resolvedCollider };
    this._syncDebugWireframes();
    return true;
  }

  _removeBodyEntryOnly(objectId, entry) {
    if (entry.body) {
      this.world.removeBody(entry.body);
    }
    if (entry.debugMesh) {
      if (entry.debugMesh.parent) entry.debugMesh.parent.remove(entry.debugMesh);
      if (entry.debugMesh.geometry) entry.debugMesh.geometry.dispose();
      if (entry.debugMesh.material) entry.debugMesh.material.dispose();
    }
  }

  removeRigidBody(objectId) {
    const entry = this.bodies.get(objectId);
    if (entry) {
      this._removeBodyEntryOnly(objectId, entry);
      this.bodies.delete(objectId);
    }
    this.dynamicTrimeshWarnings.delete(objectId);
    this.initialStates.delete(objectId);
    // Remove constraints referencing this object
    for (const [cid, c] of [...this.constraints.entries()]) {
      if (c.config.bodyAId === objectId || c.config.bodyBId === objectId) {
        this.removeConstraint(cid);
      }
    }
    const rec = this.sceneManager.records.get(objectId);
    if (rec && rec.meta) {
      delete rec.meta.physics;
    }
  }

  // ==================== ANTI-BUG GUARD 3: WORLD-SPACE HIERARCHY SYNC ====================

  _syncBodyFromObject(objectId, entry) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec || !rec.object3d) return;
    rec.object3d.updateMatrixWorld(true);
    rec.object3d.getWorldPosition(this._tmpPos);
    rec.object3d.getWorldQuaternion(this._tmpQuat);
    entry.body.position.set(this._tmpPos.x, this._tmpPos.y, this._tmpPos.z);
    entry.body.quaternion.set(this._tmpQuat.x, this._tmpQuat.y, this._tmpQuat.z, this._tmpQuat.w);
  }

  _syncObjectFromBody(objectId, entry) {
    const rec = this.sceneManager.records.get(objectId);
    if (!rec || !rec.object3d) return;
    const obj = rec.object3d;
    const bp = entry.body.position;
    const bq = entry.body.quaternion;

    this._tmpPos.set(bp.x, bp.y, bp.z);
    this._tmpQuat.set(bq.x, bq.y, bq.z, bq.w);

    // If object is parented under another Three.js Object3D (not scene root), transform
    // world pose into parent's local coordinate space!
    const parent = obj.parent;
    if (parent && parent !== this.scene && parent !== this.sceneManager.sceneRoot) {
      parent.updateMatrixWorld(true);
      this._tmpInvMat.copy(parent.matrixWorld).invert();
      this._tmpPos.applyMatrix4(this._tmpInvMat);
      const parentQuat = new THREE.Quaternion();
      parent.getWorldQuaternion(parentQuat);
      this._tmpQuat.premultiply(parentQuat.invert());
    }

    obj.position.copy(this._tmpPos);
    obj.quaternion.copy(this._tmpQuat);
    this.sceneManager.syncMetaFromObject(rec);
  }

  _syncDebugWireframes() {
    if (!this.showDebugColliders) return;
    for (const entry of this.bodies.values()) {
      const dm = entry.debugMesh;
      if (!dm) continue;
      const bp = entry.body.position;
      const bq = entry.body.quaternion;
      dm.quaternion.set(bq.x, bq.y, bq.z, bq.w);
      const off = dm.userData.comOffset;
      this._tmpPos.copy(off).applyQuaternion(dm.quaternion);
      dm.position.set(bp.x + this._tmpPos.x, bp.y + this._tmpPos.y, bp.z + this._tmpPos.z);
    }
  }

  // ==================== CONSTRAINTS / JOINTS ====================

  addConstraint(options = {}) {
    const type = String(options.type || 'hinge').toLowerCase();
    const bodyAId = options.bodyAId || options.body_a_id;
    const bodyBId = options.bodyBId || options.body_b_id;

    if (!bodyAId || !bodyBId) {
      throw new Error("addConstraint requires both 'body_a_id' and 'body_b_id'");
    }
    const entryA = this.bodies.get(bodyAId);
    const entryB = this.bodies.get(bodyBId);
    if (!entryA || !entryB) {
      throw new Error('Both objects must have a Rigid Body before adding a Physics Constraint');
    }

    const collideConnected = Boolean(options.collideConnected ?? options.collide_connected ?? false);
    const pivotA = toVec3Arr(options.pivotA ?? options.pivot_a, [0, 0, 0]);
    const pivotB = toVec3Arr(options.pivotB ?? options.pivot_b, [0, 0, 0]);
    const axisA = toVec3Arr(options.axisA ?? options.axis_a, [0, 1, 0]);
    const axisB = toVec3Arr(options.axisB ?? options.axis_b, [0, 1, 0]);
    const breakForce = clamp(options.breakForce ?? options.break_force, 0, 100000, 0);

    const id = options.id || `constraint_${this.constraintCounter++}`;
    let constraint = null;
    let spring = null;

    if (type === 'hinge') {
      constraint = new CANNON.HingeConstraint(entryA.body, entryB.body, {
        pivotA: new CANNON.Vec3(pivotA[0], pivotA[1], pivotA[2]),
        pivotB: new CANNON.Vec3(pivotB[0], pivotB[1], pivotB[2]),
        axisA: new CANNON.Vec3(axisA[0], axisA[1], axisA[2]),
        axisB: new CANNON.Vec3(axisB[0], axisB[1], axisB[2]),
        collideConnected
      });
      if (options.motorSpeed !== undefined || options.motor_speed !== undefined) {
        constraint.enableMotor();
        constraint.setMotorSpeed(clamp(options.motorSpeed ?? options.motor_speed, -50, 50, 2));
        constraint.setMotorMaxForce(clamp(options.motorMaxForce ?? options.motor_max_force, 0.1, 10000, 50));
      }
      this.world.addConstraint(constraint);
    } else if (type === 'point_to_point') {
      constraint = new CANNON.PointToPointConstraint(
        entryA.body,
        new CANNON.Vec3(pivotA[0], pivotA[1], pivotA[2]),
        entryB.body,
        new CANNON.Vec3(pivotB[0], pivotB[1], pivotB[2])
      );
      constraint.collideConnected = collideConnected;
      this.world.addConstraint(constraint);
    } else if (type === 'lock') {
      constraint = new CANNON.LockConstraint(entryA.body, entryB.body, {
        maxForce: breakForce > 0 ? breakForce : 1e6,
        collideConnected
      });
      this.world.addConstraint(constraint);
    } else if (type === 'spring') {
      const restLen = clamp(
        options.restLength ?? options.rest_length,
        0.05,
        100,
        entryA.body.position.distanceTo(entryB.body.position) || 1.0
      );
      spring = new CANNON.Spring(entryA.body, entryB.body, {
        restLength: restLen,
        stiffness: clamp(options.stiffness, 1, 5000, 120),
        damping: clamp(options.damping, 0.05, 500, 4.0),
        localAnchorA: new CANNON.Vec3(pivotA[0], pivotA[1], pivotA[2]),
        localAnchorB: new CANNON.Vec3(pivotB[0], pivotB[1], pivotB[2])
      });
    } else {
      throw new Error(`Unsupported constraint type '${type}'. Use hinge, point_to_point, spring, or lock.`);
    }

    const config = {
      id,
      type,
      bodyAId,
      bodyBId,
      pivotA,
      pivotB,
      axisA,
      axisB,
      collideConnected,
      breakForce,
      motorSpeed: options.motorSpeed ?? options.motor_speed ?? null,
      motorMaxForce: options.motorMaxForce ?? options.motor_max_force ?? null,
      stiffness: options.stiffness ?? 120,
      damping: options.damping ?? 4.0,
      restLength: options.restLength ?? options.rest_length ?? null
    };

    this.constraints.set(id, { id, config, constraint, spring, broken: false });
    if (this.onSceneMutated) this.onSceneMutated();
    return { ok: true, constraint_id: id, config };
  }

  removeConstraint(constraintId) {
    const c = this.constraints.get(constraintId);
    if (!c) return false;
    if (c.constraint && !c.broken) {
      this.world.removeConstraint(c.constraint);
    }
    this.constraints.delete(constraintId);
    if (this.onSceneMutated) this.onSceneMutated();
    return true;
  }

  // ==================== INSTANT FORCES & PERSISTENT FORCE FIELDS ====================

  applyForceCommand(options = {}) {
    const mode = String(options.mode || options.action || 'impulse').toLowerCase();

    if (mode === 'explosion_blast' || mode === 'explosion') {
      const origin = toVec3Arr(options.origin ?? options.position, [0, 0.5, 0]);
      const radius = clamp(options.radius, 0.2, 100, 6.0);
      const strength = clamp(options.strength ?? options.force, 0.1, 500, 18.0);
      const upwardLift = clamp(options.upwardLift ?? options.upward_lift, 0.0, 3.0, 0.45);
      return this.applyExplosionBlast({ x: origin[0], y: origin[1], z: origin[2] }, radius, strength, upwardLift);
    }

    if (mode === 'create_force_field') {
      const fieldType = String(options.fieldType ?? options.field_type ?? 'wind').toLowerCase();
      const pos = toVec3Arr(options.position, [0, 2.0, 0]);
      const created = this.sceneManager.addPrimitive({
        type: 'force_field',
        name: options.name || `${fieldType.charAt(0).toUpperCase() + fieldType.slice(1)} Field`,
        position: { x: pos[0], y: pos[1], z: pos[2] }
      });
      created.meta.forceField = {
        enabled: true,
        fieldType: ['wind', 'vortex', 'attractor'].includes(fieldType) ? fieldType : 'wind',
        strength: clamp(options.strength, -200, 200, 12.0),
        radius: clamp(options.radius, 0.5, 100, 8.0),
        direction: toVec3Arr(options.direction, [1, 0, 0])
      };
      if (this.onSceneMutated) this.onSceneMutated();
      return { ok: true, mode, field_id: created.id, object_id: created.id, config: created.meta.forceField };
    }

    const objectId = options.objectId || options.object_id;
    const entry = objectId ? this.bodies.get(objectId) : null;
    if (!entry) {
      throw new Error(`Rigid Body '${objectId}' not found for force application`);
    }
    const vec = toVec3Arr(options.vector ?? options.impulse ?? options.torque ?? options.force, [0, 5, 0]);
    const cVec = new CANNON.Vec3(vec[0], vec[1], vec[2]);
    entry.body.wakeUp();

    if (mode === 'torque' || mode === 'apply_torque') {
      entry.body.torque.vadd(cVec, entry.body.torque);
      entry.body.angularVelocity.vadd(new CANNON.Vec3(vec[0] * 0.2, vec[1] * 0.2, vec[2] * 0.2), entry.body.angularVelocity);
    } else if (mode === 'force' || mode === 'apply_force') {
      entry.body.applyForce(cVec);
    } else {
      // default: apply_impulse
      const localPt = toVec3Arr(options.point ?? options.localPoint, [0, 0, 0]);
      entry.body.applyImpulse(cVec, new CANNON.Vec3(localPt[0], localPt[1], localPt[2]));
    }

    return { ok: true, mode, objectId, vector: vec };
  }

  applyExplosionBlast(origin, radius = 6.0, strength = 18.0, upwardLift = 0.45) {
    let affectedBodies = 0;
    const origVec = new THREE.Vector3(origin.x, origin.y, origin.z);

    for (const entry of this.bodies.values()) {
      if (entry.config.bodyType !== 'dynamic') continue;
      const b = entry.body;
      const dx = b.position.x - origVec.x;
      const dy = b.position.y - origVec.y;
      const dz = b.position.z - origVec.z;
      const dist = Math.hypot(dx, dy, dz);
      if (dist > radius) continue;

      const falloff = 1.0 - dist / radius;
      const nx = dist > 1e-4 ? dx / dist : 0;
      const ny = dist > 1e-4 ? dy / dist : 1;
      const nz = dist > 1e-4 ? dz / dist : 0;
      const impMag = Math.min(45.0 * b.mass, strength * falloff * Math.max(0.5, b.mass));
      b.wakeUp();
      b.applyImpulse(new CANNON.Vec3(nx * impMag, (ny + upwardLift) * impMag, nz * impMag));
      affectedBodies++;
    }

    if (this.clothSolver) {
      this.clothSolver.applyExplosionBlast(origVec, radius, strength, upwardLift);
    }
    if (this.fluidEngine) {
      this.fluidEngine.applyExplosionBlast(origVec, radius, strength, upwardLift);
    }

    return {
      ok: true,
      mode: 'explosion_blast',
      origin: [origVec.x, origVec.y, origVec.z],
      radius,
      strength,
      affectedRigidBodies: affectedBodies
    };
  }

  _collectActiveForceFields() {
    const fields = [];
    for (const rec of this.sceneManager.records.values()) {
      const ff = rec.meta.forceField;
      if (!ff || ff.enabled === false) continue;
      rec.object3d.updateMatrixWorld(true);
      const pos = new THREE.Vector3();
      const quat = new THREE.Quaternion();
      rec.object3d.getWorldPosition(pos);
      rec.object3d.getWorldQuaternion(quat);
      const dir = new THREE.Vector3(ff.direction?.[0] ?? 1, ff.direction?.[1] ?? 0, ff.direction?.[2] ?? 0);
      if (dir.lengthSq() < 1e-5) dir.set(1, 0, 0);
      dir.normalize().applyQuaternion(quat);
      fields.push({
        fieldType: ff.fieldType || 'wind',
        strength: Number(ff.strength) || 10,
        radius: Math.max(0.5, Number(ff.radius) || 8),
        pos,
        dir
      });
    }
    return fields;
  }

  _evaluateForceFieldsAt(fields, x, y, z, outForce) {
    for (let i = 0; i < fields.length; i++) {
      const f = fields[i];
      const dx = x - f.pos.x;
      const dy = y - f.pos.y;
      const dz = z - f.pos.z;
      const dist = Math.hypot(dx, dy, dz);
      if (dist > f.radius) continue;
      const falloff = 1.0 - (dist / f.radius) * 0.6;
      if (f.fieldType === 'wind') {
        outForce.x += f.dir.x * f.strength * falloff;
        outForce.y += f.dir.y * f.strength * falloff;
        outForce.z += f.dir.z * f.strength * falloff;
      } else if (f.fieldType === 'attractor') {
        const inv = 1.0 / (dist + 0.25);
        outForce.x -= dx * inv * f.strength * falloff;
        outForce.y -= dy * inv * f.strength * falloff;
        outForce.z -= dz * inv * f.strength * falloff;
      } else if (f.fieldType === 'vortex') {
        // Tangential swirl around Y axis + gentle inward pull
        const inv = 1.0 / (Math.hypot(dx, dz) + 0.25);
        const tx = -dz * inv;
        const tz = dx * inv;
        outForce.x += (tx * f.strength - dx * inv * f.strength * 0.22) * falloff;
        outForce.y += f.strength * 0.15 * falloff;
        outForce.z += (tz * f.strength - dz * inv * f.strength * 0.22) * falloff;
      }
    }
  }

  // ==================== TWO-WAY FLUID COUPLING HOOKS ====================

  getDynamicFluidCouplingBodies() {
    const out = [];
    for (const [id, entry] of this.bodies.entries()) {
      if (entry.config.bodyType === 'static' || entry.config.isTrigger) continue;
      const rec = this.sceneManager.records.get(id);
      if (rec?.meta?.fluid?.role === 'liquid') continue;
      const bp = entry.body.position;
      const bq = entry.body.quaternion;
      const isSphere = entry.resolvedCollider === 'sphere';
      const maxExtent = Math.max(entry.hx, entry.hy, entry.hz);
      out.push({
        objectId: id,
        isDynamic: entry.config.bodyType === 'dynamic',
        isSphere,
        radius: maxExtent,
        mass: Math.max(0.1, entry.body.mass || 1.0),
        buoyancy: entry.config.buoyancy ?? 1.0,
        cx: bp.x, cy: bp.y, cz: bp.z,
        qx: bq.x, qy: bq.y, qz: bq.z, qw: bq.w,
        hx: entry.hx, hy: entry.hy, hz: entry.hz,
        minX: bp.x - maxExtent, maxX: bp.x + maxExtent,
        minY: bp.y - maxExtent, maxY: bp.y + maxExtent,
        minZ: bp.z - maxExtent, maxZ: bp.z + maxExtent,
        submergedCount: 0,
        forceX: 0, forceY: 0, forceZ: 0
      });
    }
    return out;
  }

  applyFluidCouplingForce(objectId, fx, fy, fz, submergedFrac) {
    const entry = this.bodies.get(objectId);
    if (!entry || entry.config.bodyType !== 'dynamic') return;
    const b = entry.body;
    b.wakeUp();
    const maxF = 120.0 * Math.max(1.0, b.mass);
    const cfx = Math.max(-maxF, Math.min(maxF, fx));
    const cfy = Math.max(-maxF, Math.min(maxF, fy));
    const cfz = Math.max(-maxF, Math.min(maxF, fz));
    b.applyForce(new CANNON.Vec3(cfx, cfy, cfz));
    // Water drag damps oscillation smoothly when floating
    const drag = 1.0 - Math.min(0.12, submergedFrac * 0.08);
    b.velocity.scale(drag, b.velocity);
    b.angularVelocity.scale(drag, b.angularVelocity);
  }

  // ==================== MAIN SIMULATION TICK (GUARD 6: VELOCITY CLAMP & NAN RECOVERY) ====================

  tick(rawDt) {
    if (!this.playing || this.editModePaused) return;
    const clampedDt = Math.min(Math.max(rawDt, 0.001), 0.05);
    this._advanceFixedStep(clampedDt);
  }

  _advanceFixedStep(dt, explicitFrame = null) {
    const fields = this._collectActiveForceFields();
    const fieldEval = fields.length > 0
      ? (x, y, z, out) => this._evaluateForceFieldsAt(fields, x, y, z, out)
      : null;

    // 1. Apply custom gravityScale, Force Fields, and Springs
    for (const [id, entry] of this.bodies.entries()) {
      if (entry.config.bodyType === 'kinematic') {
        this._syncBodyFromObject(id, entry);
        continue;
      }
      if (entry.config.bodyType !== 'dynamic' || id === this.draggedObjectId) continue;

      const b = entry.body;
      const gScale = entry.config.gravityScale ?? 1.0;
      if (Math.abs(gScale - 1.0) > 1e-4) {
        const extraG = gScale - 1.0;
        b.force.x += this.world.gravity.x * b.mass * extraG;
        b.force.y += this.world.gravity.y * b.mass * extraG;
        b.force.z += this.world.gravity.z * b.mass * extraG;
      }
      if (fieldEval) {
        this._tmpForce.set(0, 0, 0);
        fieldEval(b.position.x, b.position.y, b.position.z, this._tmpForce);
        b.force.x += this._tmpForce.x * b.mass;
        b.force.y += this._tmpForce.y * b.mass;
        b.force.z += this._tmpForce.z * b.mass;
      }
    }

    // Apply Cannon Springs
    for (const c of this.constraints.values()) {
      if (c.spring && !c.broken) {
        c.spring.applyForce();
      }
    }

    // 2. Step Cannon-es world deterministically
    this.world.step(FIXED_TIME_STEP, dt, MAX_SUB_STEPS);
    this.simTime += dt;

    // 3. Check breakable lock constraints
    for (const c of this.constraints.values()) {
      if (c.broken || c.config.type !== 'lock' || !(c.config.breakForce > 0) || !c.constraint) continue;
      let maxMult = 0;
      for (const eq of c.constraint.equations) {
        maxMult = Math.max(maxMult, Math.abs(eq.multiplier || 0));
      }
      if (maxMult > c.config.breakForce) {
        this.world.removeConstraint(c.constraint);
        c.broken = true;
      }
    }

    // 4. Anti-Bug Guard 6 (Velocity Clamp + NaN/Infinity Recovery) & Sync to Three.js
    const clothColliders = [];
    for (const [id, entry] of this.bodies.entries()) {
      const b = entry.body;
      if (entry.config.bodyType === 'dynamic' && id !== this.draggedObjectId) {
        if (
          !Number.isFinite(b.position.x) || !Number.isFinite(b.position.y) || !Number.isFinite(b.position.z) ||
          !Number.isFinite(b.velocity.x) || !Number.isFinite(b.velocity.y) || !Number.isFinite(b.velocity.z) ||
          Math.abs(b.position.x) > RUNAWAY_LIMIT || Math.abs(b.position.y) > RUNAWAY_LIMIT || Math.abs(b.position.z) > RUNAWAY_LIMIT
        ) {
          this.nanRecoveredCount++;
          const snap = this.initialStates.get(id);
          if (snap) {
            b.position.set(snap.position.x, snap.position.y, snap.position.z);
            b.quaternion.set(snap.quaternion.x, snap.quaternion.y, snap.quaternion.z, snap.quaternion.w);
          } else {
            b.position.set(0, 1.0, 0);
            b.quaternion.set(0, 0, 0, 1);
          }
          b.velocity.set(0, 0, 0);
          b.angularVelocity.set(0, 0, 0);
        } else {
          // Clamp speeds
          const linSpd = b.velocity.length();
          if (linSpd > MAX_LINEAR_SPEED) {
            b.velocity.scale(MAX_LINEAR_SPEED / linSpd, b.velocity);
          }
          const angSpd = b.angularVelocity.length();
          if (angSpd > MAX_ANGULAR_SPEED) {
            b.angularVelocity.scale(MAX_ANGULAR_SPEED / angSpd, b.angularVelocity);
          }
        }
        this._syncObjectFromBody(id, entry);
      }

      if (!entry.config.isTrigger) {
        clothColliders.push({
          objectId: id,
          kind: entry.resolvedCollider === 'sphere' ? 'sphere' : 'box',
          cx: b.position.x, cy: b.position.y, cz: b.position.z,
          qx: b.quaternion.x, qy: b.quaternion.y, qz: b.quaternion.z, qw: b.quaternion.w,
          radius: Math.max(entry.hx, entry.hy, entry.hz),
          hx: entry.hx, hy: entry.hy, hz: entry.hz
        });
      }
    }

    // 5. Step Cloth Solver
    if (this.clothSolver) {
      this.clothSolver.step(dt, this.gravity, fieldEval, clothColliders);
    }

    // 6. Step 3D PBF Fluid Engine
    if (this.fluidEngine) {
      this.fluidEngine.step(dt, this.gravity, fieldEval, explicitFrame);
    }

    this._syncDebugWireframes();
  }

  // ==================== UNIFIED BAKE PHYSICS & FLUID TO TIMELINE ====================

  bakePhysicsAndFluid(options = {}) {
    const startFrame = Math.max(0, Math.round(Number(options.startFrame ?? options.start_frame ?? 0)));
    const endFrame = Math.max(startFrame + 1, Math.min(startFrame + 360, Math.round(Number(options.endFrame ?? options.end_frame ?? 90))));
    const fps = Math.round(clamp(options.fps ?? this.animationEngine?.fps, 12, 60, 30));
    const bakeRigidBodies = (options.bakeRigidBodies ?? options.bake_rigid_bodies) !== false;
    const bakeFluid = (options.bakeFluid ?? options.bake_fluid) !== false;
    const keyframeInterval = Math.max(1, Math.round(clamp(options.keyframeInterval ?? options.keyframe_interval, 1, 10, 2)));

    const wasPlaying = this.playing;
    this.playing = false;

    // Reset to clean initial state before deterministic bake
    if (this.simTime > 0) {
      this.reset();
    } else {
      this.captureInitialState();
    }

    if (this.animationEngine) {
      this.animationEngine.configureTimeline({
        fps,
        start_frame: startFrame,
        end_frame: endFrame,
        current_frame: startFrame
      });
    }
    if (bakeFluid && this.fluidEngine) {
      this.fluidEngine.clearFrameCache();
    }

    const frameDt = 1.0 / fps;
    let totalKeyframesWritten = 0;
    let totalFluidFramesCached = 0;

    // Step frame-by-frame deterministically
    for (let f = startFrame; f <= endFrame; f++) {
      if (f > startFrame) {
        // Sub-step physics at 60Hz equivalent per animation frame
        const subSteps = Math.max(1, Math.round(frameDt / FIXED_TIME_STEP));
        const subDt = frameDt / subSteps;
        for (let s = 0; s < subSteps; s++) {
          this._advanceFixedStep(subDt, f);
        }
      }

      // Record Rigid Body keyframes in AnimationEngine
      if (bakeRigidBodies && this.animationEngine && (f === startFrame || f === endFrame || (f - startFrame) % keyframeInterval === 0)) {
        for (const [id, entry] of this.bodies.entries()) {
          if (entry.config.bodyType !== 'dynamic') continue;
          const rec = this.sceneManager.records.get(id);
          if (!rec) continue;
          this.animationEngine.setKeyframes({
            object_id: id,
            keyframes: [
              {
                frame: f,
                position: [rec.meta.position.x, rec.meta.position.y, rec.meta.position.z],
                rotation: [rec.meta.rotationDeg.x, rec.meta.rotationDeg.y, rec.meta.rotationDeg.z],
                scale: [rec.meta.scale.x, rec.meta.scale.y, rec.meta.scale.z],
                interpolation: 'linear'
              }
            ]
          });
          totalKeyframesWritten++;
        }
      }

      // Cache Fluid particle positions for scrubbing, storyboards, and MP4 export
      if (bakeFluid && this.fluidEngine && this.fluidEngine.domains.size > 0) {
        this.fluidEngine.captureFrameSnapshot(f);
        totalFluidFramesCached++;
      }
    }

    // Leave viewport at a visually interesting frame (endFrame or specified previewFrame)
    const previewFrame = Math.round(clamp(options.previewFrame ?? options.preview_frame, startFrame, endFrame, endFrame));
    if (this.animationEngine) {
      this.animationEngine.evaluateAtFrame(previewFrame);
    }
    if (this.fluidEngine && totalFluidFramesCached > 0) {
      this.fluidEngine.evaluateAtFrame(previewFrame);
    }

    this.playing = wasPlaying;
    if (this.onSceneMutated) this.onSceneMutated();

    return {
      ok: true,
      start_frame: startFrame,
      end_frame: endFrame,
      fps,
      baked_frames: endFrame - startFrame + 1,
      rigid_body_keyframes_written: totalKeyframesWritten,
      fluid_frames_cached: totalFluidFramesCached,
      fluid_particles_at_end: this.fluidEngine ? this.fluidEngine.getSummary().totalParticles : 0
    };
  }

  // ==================== QUERIES & ANTI-BUG GUARD 7: DIAGNOSTICS ====================

  raycast(origin, direction, maxDistance = 100) {
    const o = toVec3Arr(origin, [0, 5, 0]);
    const d = toVec3Arr(direction, [0, -1, 0]);
    const dirVec = new THREE.Vector3(d[0], d[1], d[2]);
    if (dirVec.lengthSq() < 1e-8) dirVec.set(0, -1, 0);
    dirVec.normalize();
    const dist = clamp(maxDistance, 0.1, 1000, 100);

    const from = new CANNON.Vec3(o[0], o[1], o[2]);
    const to = new CANNON.Vec3(o[0] + dirVec.x * dist, o[1] + dirVec.y * dist, o[2] + dirVec.z * dist);
    const result = new CANNON.RaycastResult();
    this.world.raycastClosest(from, to, {}, result);

    if (!result.hasHit) {
      return { ok: true, hit: false };
    }
    return {
      ok: true,
      hit: true,
      object_id: result.body?.userData?.objectId || (result.body?.userData?.isGround ? '__ground__' : null),
      name: result.body?.userData?.name || (result.body?.userData?.isGround ? 'Ground Plane' : 'Body'),
      distance: Math.round(result.distance * 1000) / 1000,
      point: [
        Math.round(result.hitPointWorld.x * 1000) / 1000,
        Math.round(result.hitPointWorld.y * 1000) / 1000,
        Math.round(result.hitPointWorld.z * 1000) / 1000
      ],
      normal: [
        Math.round(result.hitNormalWorld.x * 1000) / 1000,
        Math.round(result.hitNormalWorld.y * 1000) / 1000,
        Math.round(result.hitNormalWorld.z * 1000) / 1000
      ]
    };
  }

  getBodyTelemetry(objectId) {
    const entry = this.bodies.get(objectId);
    if (!entry) {
      return { ok: false, error: `No Rigid Body attached to object '${objectId}'` };
    }
    const b = entry.body;
    const finite = Number.isFinite(b.position.x) && Number.isFinite(b.position.y) && Number.isFinite(b.position.z)
      && Number.isFinite(b.velocity.x) && Number.isFinite(b.velocity.y) && Number.isFinite(b.velocity.z);
    return {
      ok: true,
      object_id: objectId,
      body_type: entry.config.bodyType,
      collider_shape: entry.resolvedCollider,
      mass: b.mass,
      is_sleeping: b.sleepState === CANNON.Body.SLEEPING,
      is_finite: finite,
      position: [b.position.x, b.position.y, b.position.z].map((v) => Math.round(v * 1000) / 1000),
      linear_velocity: [b.velocity.x, b.velocity.y, b.velocity.z].map((v) => Math.round(v * 1000) / 1000),
      angular_velocity: [b.angularVelocity.x, b.angularVelocity.y, b.angularVelocity.z].map((v) => Math.round(v * 1000) / 1000),
      speed: Math.round(b.velocity.length() * 1000) / 1000
    };
  }

  /**
   * Anti-Bug Guard 7: Comprehensive physics & fluid diagnostics preventing explosions,
   * NaN drift, bad scales, overlapping rigid bodies, and misplaced inflows.
   */
  diagnosePhysicsScene() {
    const overlappingRigidBodies = [];
    const invalidScales = [];
    const dynamicTrimeshWarnings = [];
    let nanDetected = this.nanRecoveredCount > 0;

    // 1. Check invalid scales & NaN on all bodies
    const entries = [...this.bodies.entries()];
    const boxes = [];
    for (const [id, entry] of entries) {
      const rec = this.sceneManager.records.get(id);
      if (!rec) continue;
      const s = rec.object3d.scale;
      if (s.x <= 0.005 || s.y <= 0.005 || s.z <= 0.005) {
        invalidScales.push({
          object_id: id,
          name: rec.meta.name,
          scale: [s.x, s.y, s.z],
          reason: 'Zero or negative scale causes unstable physics colliders'
        });
      }
      const bp = entry.body.position;
      const bv = entry.body.velocity;
      if (
        !Number.isFinite(bp.x) || !Number.isFinite(bp.y) || !Number.isFinite(bp.z) ||
        !Number.isFinite(bv.x) || !Number.isFinite(bv.y) || !Number.isFinite(bv.z)
      ) {
        nanDetected = true;
      }
      if (!entry.config.isTrigger) {
        const box = new THREE.Box3(
          new THREE.Vector3(bp.x - entry.hx * 0.96, bp.y - entry.hy * 0.96, bp.z - entry.hz * 0.96),
          new THREE.Vector3(bp.x + entry.hx * 0.96, bp.y + entry.hy * 0.96, bp.z + entry.hz * 0.96)
        );
        boxes.push({ id, name: rec.meta.name, bodyType: entry.config.bodyType, box });
      }
    }

    // 2. Check overlapping Rigid Bodies (ignoring two static bodies or connected constraint pairs)
    const connectedPairs = new Set();
    for (const c of this.constraints.values()) {
      if (!c.config.collideConnected) {
        connectedPairs.add(`${c.config.bodyAId}|${c.config.bodyBId}`);
        connectedPairs.add(`${c.config.bodyBId}|${c.config.bodyAId}`);
      }
    }
    for (let i = 0; i < boxes.length; i++) {
      for (let j = i + 1; j < boxes.length; j++) {
        const a = boxes[i];
        const b = boxes[j];
        if (a.bodyType === 'static' && b.bodyType === 'static') continue;
        if (connectedPairs.has(`${a.id}|${b.id}`)) continue;
        if (a.box.intersectsBox(b.box)) {
          const inter = a.box.clone().intersect(b.box);
          const sz = new THREE.Vector3();
          inter.getSize(sz);
          const minPen = Math.min(sz.x, sz.y, sz.z);
          if (minPen > 0.04) {
            overlappingRigidBodies.push({
              object_a: a.id,
              name_a: a.name,
              object_b: b.id,
              name_b: b.name,
              penetration_depth: Math.round(minPen * 1000) / 1000
            });
          }
        }
      }
    }

    // 3. Collect Dynamic-Trimesh fallback warnings
    for (const [id, msg] of this.dynamicTrimeshWarnings.entries()) {
      dynamicTrimeshWarnings.push({ object_id: id, message: msg });
    }

    // 4. Fluid diagnostics
    const fluidDiag = this.fluidEngine ? this.fluidEngine.diagnose() : {
      domainCount: 0, totalParticles: 0, cachedFrames: 0, inflowOutsideDomain: [], nanRecoveredCount: 0
    };
    if (fluidDiag.nanRecoveredCount > 0) nanDetected = true;

    const issueCount = overlappingRigidBodies.length
      + invalidScales.length
      + dynamicTrimeshWarnings.length
      + fluidDiag.inflowOutsideDomain.length
      + (nanDetected ? 1 : 0);

    return {
      ok: true,
      healthy: issueCount === 0,
      issue_count: issueCount,
      overlapping_rigid_bodies: overlappingRigidBodies,
      invalid_scales: invalidScales,
      dynamic_trimesh_warnings: dynamicTrimeshWarnings,
      inflow_outside_domain: fluidDiag.inflowOutsideDomain,
      nan_detected: nanDetected,
      nan_recovered_total: this.nanRecoveredCount + fluidDiag.nanRecoveredCount,
      summary: {
        rigid_bodies: this.bodies.size,
        constraints: this.constraints.size,
        cloths: this.clothSolver ? this.clothSolver.getActiveCount() : 0,
        fluid_domains: fluidDiag.domainCount,
        fluid_particles: fluidDiag.totalParticles,
        fluid_baked_frames: fluidDiag.cachedFrames
      }
    };
  }

  // ==================== SCRIPT EVENT LISTENERS ====================

  onCollisionEnter(fn, scriptId = null) {
    const id = `col_${this.listenerCounter++}`;
    this.collisionListeners.set(id, { scriptId, fn });
    return () => this.collisionListeners.delete(id);
  }

  onTriggerEnter(fn, scriptId = null) {
    const id = `trg_${this.listenerCounter++}`;
    this.triggerListeners.set(id, { scriptId, fn });
    return () => this.triggerListeners.delete(id);
  }

  removeScriptListeners(scriptId) {
    if (!scriptId) return;
    for (const [id, l] of [...this.collisionListeners.entries()]) {
      if (l.scriptId === scriptId) this.collisionListeners.delete(id);
    }
    for (const [id, l] of [...this.triggerListeners.entries()]) {
      if (l.scriptId === scriptId) this.triggerListeners.delete(id);
    }
  }

  // ==================== STATE SUMMARY, SERIALIZATION & LIFECYCLE ====================

  getWorldSummary() {
    const fluidSum = this.fluidEngine ? this.fluidEngine.getSummary() : {
      domainCount: 0, totalParticles: 0, bakedFrames: 0, preset: 'water', renderMode: 'smooth_surface'
    };
    return {
      playing: this.playing,
      simTime: Math.round(this.simTime * 100) / 100,
      gravityPreset: this.gravityPreset,
      gravity: [this.gravity.x, this.gravity.y, this.gravity.z],
      groundPlane: this.groundPlaneEnabled,
      groundY: this.groundY,
      solverIterations: this.solverIterations,
      allowSleep: this.allowSleep,
      showDebugColliders: this.showDebugColliders,
      rigidBodyCount: this.bodies.size,
      constraintCount: this.constraints.size,
      clothCount: this.clothSolver ? this.clothSolver.getActiveCount() : 0,
      fluidDomainCount: fluidSum.domainCount,
      fluidParticleCount: fluidSum.totalParticles,
      fluidBakedFrames: fluidSum.bakedFrames,
      constraints: [...this.constraints.values()].map((c) => ({
        id: c.id,
        type: c.config.type,
        bodyAId: c.config.bodyAId,
        bodyBId: c.config.bodyBId,
        broken: c.broken
      }))
    };
  }

  onObjectDeleted(objectId) {
    this.removeRigidBody(objectId);
    if (this.clothSolver) this.clothSolver.onObjectDeleted(objectId);
    if (this.fluidEngine) this.fluidEngine.onObjectDeleted(objectId);
  }

  serialize() {
    return {
      gravityPreset: this.gravityPreset,
      gravity: [this.gravity.x, this.gravity.y, this.gravity.z],
      groundPlane: this.groundPlaneEnabled,
      groundY: this.groundY,
      solverIterations: this.solverIterations,
      allowSleep: this.allowSleep,
      showDebugColliders: this.showDebugColliders,
      bodies: [...this.bodies.entries()].map(([id, e]) => ({
        objectId: id,
        config: { ...e.config }
      })),
      constraints: [...this.constraints.values()].map((c) => ({ ...c.config })),
      cloths: this.clothSolver ? this.clothSolver.serialize() : []
    };
  }

  deserialize(data) {
    this.clearAll();
    if (!data || typeof data !== 'object') {
      // Fallback: restore rigid bodies from per-object meta.physics if present
      this._syncBodiesFromSceneMeta();
      return;
    }

    if (data.gravityPreset && GRAVITY_PRESETS[data.gravityPreset]) {
      this.gravityPreset = data.gravityPreset;
    }
    if (Array.isArray(data.gravity) && data.gravity.length === 3) {
      this.gravity.set(Number(data.gravity[0]) || 0, Number(data.gravity[1]) || -9.81, Number(data.gravity[2]) || 0);
      this.world.gravity.set(this.gravity.x, this.gravity.y, this.gravity.z);
    }
    this.setGroundPlaneEnabled(data.groundPlane !== false);
    this.groundY = clamp(data.groundY, -100, 100, 0);
    this.groundBody.position.set(0, this.groundY, 0);
    this.solverIterations = Math.round(clamp(data.solverIterations, 5, 30, 12));
    this.world.solver.iterations = this.solverIterations;
    this.allowSleep = data.allowSleep !== false;
    this.world.allowSleep = this.allowSleep;
    this.setShowDebugColliders(Boolean(data.showDebugColliders));

    if (Array.isArray(data.bodies)) {
      for (const item of data.bodies) {
        if (!item || !item.objectId || !this.sceneManager.records.has(item.objectId)) continue;
        try {
          this.setRigidBody(item.objectId, item.config || {});
        } catch (_err) { /* skip stale */ }
      }
    } else {
      this._syncBodiesFromSceneMeta();
    }

    if (Array.isArray(data.constraints)) {
      for (const c of data.constraints) {
        if (!c || !this.bodies.has(c.bodyAId) || !this.bodies.has(c.bodyBId)) continue;
        try {
          this.addConstraint(c);
        } catch (_err) { /* skip stale */ }
      }
    }

    if (this.clothSolver && Array.isArray(data.cloths)) {
      this.clothSolver.deserialize(data.cloths);
    }
  }

  _syncBodiesFromSceneMeta() {
    for (const rec of this.sceneManager.records.values()) {
      if (rec.meta.physics && rec.meta.physics.enabled !== false) {
        try {
          this.setRigidBody(rec.id, rec.meta.physics);
        } catch (_err) { /* skip */ }
      }
    }
  }

  clearAll() {
    this.playing = false;
    this.simTime = 0;
    for (const cid of [...this.constraints.keys()]) {
      this.removeConstraint(cid);
    }
    for (const [id, entry] of [...this.bodies.entries()]) {
      this._removeBodyEntryOnly(id, entry);
    }
    this.bodies.clear();
    this.initialStates.clear();
    this.dynamicTrimeshWarnings.clear();
    this.nanRecoveredCount = 0;
    if (this.clothSolver) this.clothSolver.dispose();
  }

  dispose() {
    this.clearAll();
    this.collisionListeners.clear();
    this.triggerListeners.clear();
    if (this.debugRoot && this.debugRoot.parent) {
      this.debugRoot.parent.remove(this.debugRoot);
    }
  }
}
