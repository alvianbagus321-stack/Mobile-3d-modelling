let ringGroup = null;
let ringMesh = null;
let satelliteMesh = null;
let angle = 0;

const config = {
  radius: 1.6,
  speed: 1.2,
  color: '#22D3EE',
  wireframe: false
};

function buildOrRebuildRing(api) {
  const { THREE } = api;
  if (ringGroup) {
    api.scene.removeObject(ringGroup);
    ringGroup = null;
    ringMesh = null;
    satelliteMesh = null;
  }

  ringGroup = new THREE.Group();
  ringGroup.name = 'StarterOrbitRing';

  const selected = api.scene.getSelectedObject();
  if (selected) {
    ringGroup.position.copy(selected.position);
  } else {
    ringGroup.position.set(0, 0.8, 0);
  }

  const ringGeo = new THREE.TorusGeometry(config.radius, 0.045, 12, 48);
  const ringMat = new THREE.MeshStandardMaterial({
    color: new THREE.Color(config.color),
    emissive: new THREE.Color(config.color),
    emissiveIntensity: 0.45,
    roughness: 0.25,
    metalness: 0.75,
    wireframe: config.wireframe
  });
  ringMesh = new THREE.Mesh(ringGeo, ringMat);
  ringMesh.rotation.x = Math.PI / 2;
  ringGroup.add(ringMesh);

  const satGeo = new THREE.OctahedronGeometry(0.16, 0);
  const satMat = new THREE.MeshStandardMaterial({
    color: 0xffffff,
    emissive: new THREE.Color(config.color),
    emissiveIntensity: 0.9,
    roughness: 0.2,
    metalness: 0.5
  });
  satelliteMesh = new THREE.Mesh(satGeo, satMat);
  satelliteMesh.position.set(config.radius, 0, 0);
  ringGroup.add(satelliteMesh);

  api.scene.addObject(ringGroup);
  api.ui.log(`Spawned orbital ring (r=${config.radius.toFixed(2)})`);
  return {
    spawned: true,
    radius: config.radius,
    speed: config.speed,
    color: config.color,
    wireframe: config.wireframe
  };
}

export function onLoad(api) {
  api.simulation.onReset(() => {
    angle = 0;
  });

  api.mcp.registerTool('mod_starter_spawn_ring', async (args) => {
    if (args.radius !== undefined) config.radius = Math.max(0.5, Math.min(4.0, Number(args.radius) || 1.6));
    if (args.speed !== undefined) config.speed = Math.max(0.1, Math.min(5.0, Number(args.speed) || 1.2));
    if (typeof args.color === 'string' && /^#[0-9A-Fa-f]{6}$/.test(args.color)) config.color = args.color;
    if (typeof args.wireframe === 'boolean') config.wireframe = args.wireframe;
    return buildOrRebuildRing(api);
  });

  api.ui.log('Starter Orbit Ring ready. Open Mod Tools to spawn.');
}

export function onUpdate(dt) {
  if (!ringGroup || !satelliteMesh) return;
  angle += dt * config.speed;
  ringGroup.rotation.y = angle * 0.35;
  satelliteMesh.position.set(
    Math.cos(angle) * config.radius,
    Math.sin(angle * 2.0) * 0.14,
    Math.sin(angle) * config.radius
  );
  satelliteMesh.rotation.y = angle * 2.2;
}

export function onAction(actionId, params, api) {
  switch (actionId) {
    case 'spawn_ring':
      api.ui.notify('Spawned Starter Orbit Ring');
      return buildOrRebuildRing(api);
    case 'clear_ring':
      if (ringGroup) {
        api.scene.removeObject(ringGroup);
        ringGroup = null;
        ringMesh = null;
        satelliteMesh = null;
        api.ui.notify('Removed Orbit Ring');
      }
      return { cleared: true };
    case 'set_speed':
      config.speed = Math.max(0.1, Math.min(5.0, Number(params.value) || 1.2));
      return { speed: config.speed };
    case 'set_radius':
      config.radius = Math.max(0.5, Math.min(4.0, Number(params.value) || 1.6));
      if (ringGroup) buildOrRebuildRing(api);
      return { radius: config.radius };
    case 'set_wireframe':
      config.wireframe = Boolean(params.value);
      if (ringMesh && ringMesh.material) ringMesh.material.wireframe = config.wireframe;
      return { wireframe: config.wireframe };
    case 'set_color':
      if (typeof params.value === 'string' && /^#[0-9A-Fa-f]{6}$/.test(params.value)) {
        config.color = params.value;
        if (ringMesh && ringMesh.material) {
          ringMesh.material.color.set(config.color);
          ringMesh.material.emissive.set(config.color);
        }
        if (satelliteMesh && satelliteMesh.material) {
          satelliteMesh.material.emissive.set(config.color);
        }
      }
      return { color: config.color };
    default:
      return { ignored: actionId };
  }
}

export function onUnload(api) {
  api.scene.clearOwnedObjects();
  ringGroup = null;
  ringMesh = null;
  satelliteMesh = null;
}
