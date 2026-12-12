import * as THREE from 'three';

const TEXTURE_PROPS = [
  'map',
  'normalMap',
  'roughnessMap',
  'metalnessMap',
  'emissiveMap',
  'alphaMap',
  'bumpMap',
  'aoMap',
  'envMap',
  'clearcoatMap',
  'clearcoatRoughnessMap',
  'transmissionMap',
  'thicknessMap',
  'sheenColorMap',
  'sheenRoughnessMap',
  'iridescenceMap',
  'specularColorMap'
];

/**
 * Thoroughly disposes a Material and any owned Texture / ShaderMaterial texture uniforms.
 */
export function disposeMaterialDeep(material) {
  if (!material) return;
  if (Array.isArray(material)) {
    material.forEach(disposeMaterialDeep);
    return;
  }
  for (const prop of TEXTURE_PROPS) {
    const tex = material[prop];
    if (
      tex &&
      typeof tex.dispose === 'function' &&
      !tex.userData?.__sharedEnv &&
      !tex.userData?.__sharedCache
    ) {
      tex.dispose();
    }
  }
  if (material.uniforms && typeof material.uniforms === 'object') {
    for (const uniform of Object.values(material.uniforms)) {
      const val = uniform && uniform.value;
      if (
        val &&
        val.isTexture &&
        typeof val.dispose === 'function' &&
        !val.userData?.__sharedEnv &&
        !val.userData?.__sharedCache
      ) {
        val.dispose();
      }
    }
  }
  if (typeof material.dispose === 'function') {
    material.dispose();
  }
}

/**
 * Recursively disposes all geometries, materials, and textures in an Object3D subtree.
 */
export function disposeObject3DDeep(root) {
  if (!root) return;
  root.traverse((child) => {
    if (child.geometry && typeof child.geometry.dispose === 'function') {
      child.geometry.dispose();
    }
    if (child.material) {
      disposeMaterialDeep(child.material);
    }
  });
}

/**
 * Dynamic Hot-Load Mod Runtime & ModAPI SDK for MeshForge.
 * Isolates every mod hook in try/catch, tracks all GPU resources for guaranteed .dispose()
 * on unload, bridges Global Simulation Clock, Material Presets, Declarative UI Actions,
 * and Dynamic MCP Tool calls.
 */
export class ModRuntime {
  constructor({ scene, sceneManager, renderer, emitEvent, executeBusCommand, onSceneMutated }) {
    this.scene = scene;
    this.sceneManager = sceneManager;
    this.renderer = renderer;
    this.emitEvent = emitEvent;
    this.executeBusCommand = executeBusCommand;
    this.onSceneMutated = onSceneMutated;

    this.modRoot = new THREE.Group();
    this.modRoot.name = '__mods_runtime_root__';
    this.scene.add(this.modRoot);

    this.loadedMods = new Map(); // modId -> record
    this.materialPresets = new Map(); // presetId -> presetDef
    this.animatedMaterials = new Map(); // objectId -> { modId, presetId, material, onUpdate }
    this.mcpToolHandlers = new Map(); // toolName -> { modId, handler }

    this.simulation = {
      running: true,
      elapsedSec: 0,
      speed: 1.0
    };
  }

  getActiveModCount() {
    return this.loadedMods.size;
  }

  getSimulationState() {
    let activeSimulations = 0;
    for (const rec of this.loadedMods.values()) {
      if (rec.tickCallbacks.size > 0 || typeof rec.hooks.onUpdate === 'function') {
        activeSimulations++;
      }
    }
    activeSimulations += this.animatedMaterials.size;
    return {
      running: this.simulation.running,
      elapsedSec: Math.round(this.simulation.elapsedSec * 100) / 100,
      speed: this.simulation.speed,
      activeSimulations
    };
  }

  controlSimulation(action, payload = {}) {
    switch (action) {
      case 'play':
        this.simulation.running = true;
        break;
      case 'pause':
        this.simulation.running = false;
        break;
      case 'toggle':
        this.simulation.running = !this.simulation.running;
        break;
      case 'speed': {
        const s = Number(payload.speed);
        if (Number.isFinite(s)) {
          this.simulation.speed = Math.max(0.1, Math.min(4.0, s));
        }
        break;
      }
      case 'reset':
        this.simulation.elapsedSec = 0;
        for (const rec of this.loadedMods.values()) {
          for (const resetFn of rec.resetCallbacks) {
            try {
              resetFn();
            } catch (err) {
              this.reportModError(rec.id, `onReset error: ${err?.message || err}`);
            }
          }
        }
        break;
      default:
        break;
    }
    const state = this.getSimulationState();
    this.emitEvent('simulation.stateChanged', state);
    return state;
  }

  reportModLog(modId, level, message) {
    this.emitEvent('mod.log', {
      modId,
      level,
      message: String(message || '')
    });
  }

  reportModError(modId, message) {
    const rec = this.loadedMods.get(modId);
    if (rec) {
      rec.lastError = String(message || 'Unknown mod error');
    }
    this.reportModLog(modId, 'ERROR', message);
    this.emitEvent('mod.runtimeStatus', {
      modId,
      loaded: Boolean(rec),
      error: String(message || 'Unknown mod error')
    });
  }

  emitMaterialPresetsChanged() {
    const presets = [];
    for (const p of this.materialPresets.values()) {
      presets.push({
        id: p.id,
        modId: p.modId,
        name: p.name,
        category: p.category || 'Mod',
        previewHex: p.previewHex || '#8FA3B8',
        animated: Boolean(p.animated)
      });
    }
    this.emitEvent('mods.presetsChanged', { presets });
  }

  createModApi(record) {
    const self = this;

    return {
      THREE,
      modId: record.id,

      scene: {
        get threeScene() {
          return self.scene;
        },
        addObject(object3d, options = {}) {
          if (!object3d || !object3d.isObject3D) {
            throw new Error('api.scene.addObject requires a valid THREE.Object3D');
          }
          object3d.userData = object3d.userData || {};
          object3d.userData.__modId = record.id;
          const parent = options.parent && options.parent.isObject3D ? options.parent : self.modRoot;
          parent.add(object3d);
          record.trackedObjects.add(object3d);
          return object3d;
        },
        removeObject(object3d) {
          if (!object3d) return false;
          if (object3d.parent) {
            object3d.parent.remove(object3d);
          }
          record.trackedObjects.delete(object3d);
          disposeObject3DDeep(object3d);
          return true;
        },
        clearOwnedObjects() {
          for (const obj of [...record.trackedObjects]) {
            if (obj.parent) obj.parent.remove(obj);
            disposeObject3DDeep(obj);
          }
          record.trackedObjects.clear();
        },
        findObjectById(id) {
          return self.sceneManager.records.get(id)?.object3d || null;
        },
        findObjectByName(name) {
          const target = String(name || '').toLowerCase();
          for (const rec of self.sceneManager.records.values()) {
            if (rec.meta.name.toLowerCase() === target) {
              return rec.object3d;
            }
          }
          return null;
        },
        getSelectedObject() {
          return self.sceneManager.getActiveRecord()?.object3d || null;
        },
        getSelectedRecord() {
          const rec = self.sceneManager.getActiveRecord();
          if (!rec) return null;
          return {
            id: rec.id,
            name: rec.meta.name,
            primitiveType: rec.meta.primitiveType,
            object3d: rec.object3d
          };
        },
        listObjects() {
          const out = [];
          for (const id of self.sceneManager.orderedIds) {
            const rec = self.sceneManager.records.get(id);
            if (!rec) continue;
            out.push({
              id: rec.id,
              name: rec.meta.name,
              primitiveType: rec.meta.primitiveType,
              object3d: rec.object3d
            });
          }
          return out;
        },
        trackResource(resource) {
          if (!resource) return resource;
          if (resource.isTexture) record.trackedTextures.add(resource);
          else if (resource.isMaterial) record.trackedMaterials.add(resource);
          else if (resource.isBufferGeometry) record.trackedGeometries.add(resource);
          return resource;
        }
      },

      materials: {
        registerPreset(presetDef) {
          if (!presetDef || !presetDef.id || typeof presetDef.createMaterial !== 'function') {
            throw new Error('registerPreset requires { id, name, createMaterial }');
          }
          const fullDef = {
            id: String(presetDef.id),
            modId: record.id,
            name: String(presetDef.name || presetDef.id),
            category: String(presetDef.category || 'Mod Shader'),
            previewHex: String(presetDef.previewHex || '#8FA3B8'),
            animated: Boolean(presetDef.animated),
            createMaterial: presetDef.createMaterial,
            onUpdate: typeof presetDef.onUpdate === 'function' ? presetDef.onUpdate : null
          };
          self.materialPresets.set(fullDef.id, fullDef);
          record.registeredPresetIds.add(fullDef.id);
          self.emitMaterialPresetsChanged();
          return fullDef.id;
        },
        applyPreset(presetId, targetObjectId = null, overrides = {}) {
          return self.applyMaterialPreset(presetId, targetObjectId, overrides);
        },
        listPresets() {
          return [...self.materialPresets.values()].map((p) => ({
            id: p.id,
            modId: p.modId,
            name: p.name,
            category: p.category,
            previewHex: p.previewHex,
            animated: p.animated
          }));
        }
      },

      simulation: {
        onTick(fn) {
          if (typeof fn === 'function') {
            record.tickCallbacks.add(fn);
          }
          return () => record.tickCallbacks.delete(fn);
        },
        onReset(fn) {
          if (typeof fn === 'function') {
            record.resetCallbacks.add(fn);
          }
          return () => record.resetCallbacks.delete(fn);
        },
        isRunning: () => self.simulation.running,
        getElapsedTime: () => self.simulation.elapsedSec,
        setRunning: (running) => self.controlSimulation(running ? 'play' : 'pause'),
        reset: () => self.controlSimulation('reset')
      },

      commands: {
        async execute(command, payload = {}) {
          return self.executeBusCommand(command, payload);
        }
      },

      ui: {
        toast(message) {
          self.emitEvent('mod.toast', {
            modId: record.id,
            message: String(message || '')
          });
        },
        log(message, level = 'INFO') {
          self.reportModLog(record.id, level, message);
        },
        syncControl(controlId, value) {
          self.emitEvent('mod.uiSync', {
            modId: record.id,
            controlId: String(controlId),
            value
          });
        }
      },

      mcp: {
        registerTool(toolName, handler) {
          if (!toolName || typeof handler !== 'function') {
            throw new Error('api.mcp.registerTool requires (toolName, handlerFn)');
          }
          self.mcpToolHandlers.set(toolName, {
            modId: record.id,
            handler
          });
          record.registeredToolNames.add(toolName);
        }
      }
    };
  }

  applyMaterialPreset(presetIdOrName, targetObjectId = null, overrides = {}) {
    let preset = this.materialPresets.get(presetIdOrName);
    if (!preset) {
      const needle = String(presetIdOrName || '').trim().toLowerCase();
      for (const candidate of this.materialPresets.values()) {
        if (
          candidate.id.toLowerCase() === needle ||
          candidate.name.toLowerCase() === needle ||
          candidate.name.toLowerCase().replace(/[^a-z0-9]/g, '') === needle.replace(/[^a-z0-9]/g, '')
        ) {
          preset = candidate;
          break;
        }
      }
    }
    if (!preset) {
      throw new Error(
        `Material preset '${presetIdOrName}' not found. Available presets: ${[...this.materialPresets.values()]
          .map((p) => p.name)
          .join(', ')}`
      );
    }

    const rec = targetObjectId
      ? this.sceneManager.records.get(targetObjectId)
      : this.sceneManager.getActiveRecord();

    if (!rec || !rec.object3d || !rec.object3d.isMesh) {
      throw new Error('Select a valid 3D mesh object (or provide object_id) before applying a material preset.');
    }

    // Ensure viewport shading shows PBR & custom shaders immediately
    if (this.sceneManager.shadingMode !== 'material') {
      this.sceneManager.setShadingMode('material');
    }

    const createdMaterial = preset.createMaterial(THREE, overrides || {}, this.sceneManager.studioEnvTexture);
    if (!createdMaterial || !createdMaterial.isMaterial) {
      throw new Error(`Preset '${preset.name}' did not return a valid THREE.Material`);
    }

    createdMaterial.userData = createdMaterial.userData || {};
    createdMaterial.userData.__modId = preset.modId;
    createdMaterial.userData.__presetId = preset.id;

    // Cleanly dispose previous material and any custom textures
    this.animatedMaterials.delete(rec.id);
    if (rec.object3d.material) {
      disposeMaterialDeep(rec.object3d.material);
    }

    rec.object3d.material = createdMaterial;
    rec.meta.modMaterialPresetId = preset.id;
    if (preset.previewHex) {
      rec.meta.color = preset.previewHex;
      rec.meta.material.baseColor = preset.previewHex;
    }

    if (preset.animated && typeof preset.onUpdate === 'function') {
      this.animatedMaterials.set(rec.id, {
        modId: preset.modId,
        presetId: preset.id,
        mesh: rec.object3d,
        material: createdMaterial,
        onUpdate: preset.onUpdate
      });
    }

    if (this.onSceneMutated) {
      this.onSceneMutated();
    }

    return {
      ok: true,
      objectId: rec.id,
      objectName: rec.meta.name,
      presetId: preset.id,
      presetName: preset.name,
      animated: preset.animated
    };
  }

  onSceneObjectDeleted(objectId) {
    this.animatedMaterials.delete(objectId);
  }

  async loadMod({ id, entryUrl }) {
    if (!id || !entryUrl) {
      throw new Error('mod.load requires id and entryUrl');
    }

    if (this.loadedMods.has(id)) {
      await this.unloadMod(id);
    }

    const record = {
      id,
      entryUrl,
      hooks: {},
      api: null,
      trackedObjects: new Set(),
      trackedTextures: new Set(),
      trackedMaterials: new Set(),
      trackedGeometries: new Set(),
      tickCallbacks: new Set(),
      resetCallbacks: new Set(),
      registeredPresetIds: new Set(),
      registeredToolNames: new Set(),
      lastError: null,
      lastTickErrorTs: 0
    };

    record.api = this.createModApi(record);

    try {
      const separator = entryUrl.includes('?') ? '&' : '?';
      const cacheBustedUrl = `${entryUrl}${separator}t=${Date.now()}`;
      const modModule = await import(cacheBustedUrl);
      const def = modModule.default && typeof modModule.default === 'object' ? modModule.default : modModule;

      record.hooks = {
        onLoad: typeof modModule.onLoad === 'function' ? modModule.onLoad : def.onLoad,
        onUpdate: typeof modModule.onUpdate === 'function' ? modModule.onUpdate : def.onUpdate,
        onAction: typeof modModule.onAction === 'function' ? modModule.onAction : def.onAction,
        onUnload: typeof modModule.onUnload === 'function' ? modModule.onUnload : def.onUnload
      };

      this.loadedMods.set(id, record);

      if (typeof record.hooks.onLoad === 'function') {
        await record.hooks.onLoad(record.api);
      }

      this.reportModLog(id, 'INFO', `Loaded mod '${id}'`);
      this.emitEvent('mod.runtimeStatus', { modId: id, loaded: true, error: null });
      this.emitEvent('simulation.stateChanged', this.getSimulationState());
      return { loaded: true, modId: id, tools: [...record.registeredToolNames] };
    } catch (err) {
      // Partial cleanup if onLoad threw halfway
      await this.forceCleanupRecord(record);
      this.loadedMods.delete(id);
      const errMsg = err && err.message ? err.message : String(err);
      this.reportModLog(id, 'ERROR', `Load failed: ${errMsg}`);
      this.emitEvent('mod.runtimeStatus', { modId: id, loaded: false, error: errMsg });
      throw new Error(`Failed to load mod '${id}': ${errMsg}`);
    }
  }

  async unloadMod(modId) {
    const record = this.loadedMods.get(modId);
    if (!record) {
      this.emitEvent('mod.runtimeStatus', { modId, loaded: false, error: null });
      return { unloaded: true, modId };
    }

    try {
      if (typeof record.hooks.onUnload === 'function') {
        await record.hooks.onUnload(record.api);
      }
    } catch (err) {
      this.reportModLog(modId, 'WARN', `onUnload warning: ${err?.message || err}`);
    } finally {
      await this.forceCleanupRecord(record);
      this.loadedMods.delete(modId);
      this.emitMaterialPresetsChanged();
      this.emitEvent('mod.runtimeStatus', { modId, loaded: false, error: null });
      this.emitEvent('simulation.stateChanged', this.getSimulationState());
      this.reportModLog(modId, 'INFO', `Unloaded mod '${modId}' and disposed GPU resources`);
    }

    return { unloaded: true, modId };
  }

  async forceCleanupRecord(record) {
    // 1. Remove and deep-dispose all Object3Ds spawned by this mod
    for (const obj of [...record.trackedObjects]) {
      if (obj.parent) obj.parent.remove(obj);
      disposeObject3DDeep(obj);
    }
    record.trackedObjects.clear();

    // 2. Restore standard PBR materials on any scene mesh still referencing this mod's shaders
    for (const [objId, animEntry] of [...this.animatedMaterials.entries()]) {
      if (animEntry.modId === record.id) {
        this.animatedMaterials.delete(objId);
      }
    }
    for (const rec of this.sceneManager.records.values()) {
      if (rec.object3d.isMesh && rec.object3d.material?.userData?.__modId === record.id) {
        disposeMaterialDeep(rec.object3d.material);
        rec.object3d.material = this.sceneManager.createMaterialForMode(rec.meta.material);
        rec.meta.modMaterialPresetId = null;
      }
    }

    // 3. Dispose individually tracked textures/materials/geometries
    for (const tex of record.trackedTextures) {
      if (typeof tex.dispose === 'function') tex.dispose();
    }
    record.trackedTextures.clear();

    for (const mat of record.trackedMaterials) {
      disposeMaterialDeep(mat);
    }
    record.trackedMaterials.clear();

    for (const geom of record.trackedGeometries) {
      if (typeof geom.dispose === 'function') geom.dispose();
    }
    record.trackedGeometries.clear();

    // 4. Unregister presets, simulation hooks, and MCP tool handlers
    for (const presetId of record.registeredPresetIds) {
      this.materialPresets.delete(presetId);
    }
    record.registeredPresetIds.clear();

    for (const toolName of record.registeredToolNames) {
      this.mcpToolHandlers.delete(toolName);
    }
    record.registeredToolNames.clear();

    record.tickCallbacks.clear();
    record.resetCallbacks.clear();
  }

  async dispatchAction(modId, actionId, params = {}) {
    const record = this.loadedMods.get(modId);
    if (!record) {
      throw new Error(`Mod '${modId}' is not active. Enable it in the Mods tab first.`);
    }
    if (typeof record.hooks.onAction !== 'function') {
      return { ok: true, ignored: true };
    }
    try {
      const res = await record.hooks.onAction(actionId, params, record.api);
      return { ok: true, data: res !== undefined ? res : null };
    } catch (err) {
      const msg = err && err.message ? err.message : String(err);
      this.reportModError(modId, `Action '${actionId}' failed: ${msg}`);
      throw new Error(`Mod '${modId}' action '${actionId}' error: ${msg}`);
    }
  }

  async invokeMcpTool(toolName, args = {}) {
    const entry = this.mcpToolHandlers.get(toolName);
    if (!entry) {
      throw new Error(
        `Mod MCP tool '${toolName}' is not registered or its parent mod is currently disabled. Call 'list_and_toggle_mods' to verify enabled mods.`
      );
    }
    const record = this.loadedMods.get(entry.modId);
    if (!record) {
      throw new Error(`Mod '${entry.modId}' is not loaded in the 3D engine.`);
    }
    try {
      const result = await entry.handler(args || {}, record.api);
      return result !== undefined ? result : { ok: true };
    } catch (err) {
      const msg = err && err.message ? err.message : String(err);
      this.reportModError(entry.modId, `MCP tool '${toolName}' failed: ${msg}`);
      throw new Error(`Mod tool '${toolName}' failed: ${msg}`);
    }
  }

  tick(rawDt) {
    if (!this.simulation.running) return;
    const dt = Math.min(Math.max(rawDt, 0.001), 0.05) * this.simulation.speed;
    this.simulation.elapsedSec += dt;

    // 1. Update animated shader materials (Lava, Hologram, Ocean Water, etc.)
    for (const [objId, entry] of [...this.animatedMaterials.entries()]) {
      if (!this.sceneManager.records.has(objId) || !entry.mesh.parent) {
        this.animatedMaterials.delete(objId);
        continue;
      }
      try {
        entry.onUpdate(entry.material, dt, this.simulation.elapsedSec);
      } catch (err) {
        this.reportModError(entry.modId, `Shader update error: ${err?.message || err}`);
        this.animatedMaterials.delete(objId);
      }
    }

    // 2. Update each active mod's onUpdate and simulation.onTick callbacks
    const now = performance.now();
    for (const rec of this.loadedMods.values()) {
      try {
        if (typeof rec.hooks.onUpdate === 'function') {
          rec.hooks.onUpdate(dt, rec.api);
        }
        for (const tickFn of rec.tickCallbacks) {
          tickFn(dt, this.simulation.elapsedSec);
        }
      } catch (err) {
        if (now - rec.lastTickErrorTs > 3000) {
          rec.lastTickErrorTs = now;
          this.reportModError(rec.id, `Simulation tick error: ${err?.message || err}`);
        }
      }
    }
  }
}
