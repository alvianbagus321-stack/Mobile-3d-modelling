/**
 * MeshForge Built-In Mod: Real 3D Liquid Simulation (PBF)
 * Upgraded from legacy wave-plane shader to delegate 100% directly to the
 * unified 3D Position-Based Fluids (FluidEngine) + PhysicsEngine via SceneCommandBus.
 */

let currentPreset = 'water';
let currentRenderMode = 'smooth_surface';

export async function onLoad(api) {
  api.ui.log('Real 3D PBF Liquid Simulation mod loaded (delegates to FluidEngine).');

  api.mcp.registerTool('mod_liquid_quick_setup', async (args = {}) => {
    const preset = String(args.preset || currentPreset || 'water').toLowerCase();
    const renderMode = String(args.render_mode || currentRenderMode || 'smooth_surface').toLowerCase();
    currentPreset = preset;
    currentRenderMode = renderMode;
    const res = await api.commands.execute('fluid.setup', {
      action: 'quick_setup',
      preset,
      renderMode
    });
    await api.commands.execute('physics.configureWorld', { action: 'play' });
    return res;
  });
}

export async function onAction(actionId, params = {}, api) {
  switch (actionId) {
    case 'quick_liquid_setup': {
      const res = await api.commands.execute('fluid.setup', {
        action: 'quick_setup',
        preset: currentPreset,
        renderMode: currentRenderMode
      });
      await api.commands.execute('physics.configureWorld', { action: 'play' });
      api.ui.toast(`Quick 3D Liquid ready (${currentPreset})`);
      return res;
    }
    case 'preset': {
      currentPreset = String(params.value || 'water').toLowerCase();
      return api.commands.execute('fluid.setup', {
        action: 'set_preset',
        preset: currentPreset
      });
    }
    case 'render_mode': {
      currentRenderMode = String(params.value || 'smooth_surface').toLowerCase();
      return api.commands.execute('fluid.setup', {
        action: 'set_render_mode',
        renderMode: currentRenderMode
      });
    }
    case 'viscosity': {
      const v = Number(params.value);
      return api.commands.execute('fluid.setup', {
        action: 'update_domain',
        viscosity: Number.isFinite(v) ? v : 0.04
      });
    }
    case 'play_physics': {
      return api.commands.execute('physics.configureWorld', { action: 'toggle' });
    }
    case 'freeze_mesh': {
      const res = await api.commands.execute('fluid.setup', {
        action: 'freeze_to_mesh'
      });
      api.ui.toast(`Frozen liquid to permanent mesh '${res?.name || 'Liquid'}'`);
      return res;
    }
    case 'clear_liquid': {
      await api.commands.execute('physics.configureWorld', { action: 'reset' });
      return api.commands.execute('fluid.setup', { action: 'clear_particles' });
    }
    default:
      return { ok: true, ignored: true };
  }
}

export async function onUnload(api) {
  api.ui.log('Real 3D PBF Liquid Simulation mod unloaded.');
}
