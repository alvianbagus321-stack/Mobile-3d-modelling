import { Vector3 } from 'three';

/**
 * Offline Three.js STLExporter (ASCII and Binary STL) with zero external dependencies.
 */
class STLExporter {
  parse(scene, options = {}) {
    options = Object.assign({ binary: false }, options);
    const binary = Boolean(options.binary);

    const objects = [];
    let triangles = 0;

    scene.traverse((object) => {
      if (object.isMesh && object.geometry) {
        const geometry = object.geometry;
        const index = geometry.index;
        const position = geometry.getAttribute('position');
        if (!position) return;

        triangles += index ? index.count / 3 : position.count / 3;
        objects.push({
          object3d: object,
          geometry
        });
      }
    });

    const vA = new Vector3();
    const vB = new Vector3();
    const vC = new Vector3();
    const cb = new Vector3();
    const ab = new Vector3();
    const normal = new Vector3();

    if (binary) {
      const bufferLength = triangles * 50 + 84;
      const arrayBuffer = new ArrayBuffer(bufferLength);
      const output = new DataView(arrayBuffer);
      let offset = 80;

      // Write 80-byte ASCII header
      const headerText = 'MeshForge Binary STL';
      for (let i = 0; i < headerText.length && i < 80; i++) {
        output.setUint8(i, headerText.charCodeAt(i));
      }

      output.setUint32(offset, Math.floor(triangles), true);
      offset += 4;

      for (let i = 0; i < objects.length; i++) {
        const mesh = objects[i].object3d;
        const geometry = objects[i].geometry;
        const index = geometry.index;
        const position = geometry.getAttribute('position');
        const matrixWorld = mesh.matrixWorld;
        const count = index ? index.count : position.count;

        for (let j = 0; j + 2 < count; j += 3) {
          const a = index ? index.getX(j) : j;
          const b = index ? index.getX(j + 1) : j + 1;
          const c = index ? index.getX(j + 2) : j + 2;

          vA.fromBufferAttribute(position, a).applyMatrix4(matrixWorld);
          vB.fromBufferAttribute(position, b).applyMatrix4(matrixWorld);
          vC.fromBufferAttribute(position, c).applyMatrix4(matrixWorld);

          cb.subVectors(vC, vB);
          ab.subVectors(vA, vB);
          cb.cross(ab).normalize();
          normal.copy(cb);

          output.setFloat32(offset, normal.x, true); offset += 4;
          output.setFloat32(offset, normal.y, true); offset += 4;
          output.setFloat32(offset, normal.z, true); offset += 4;

          output.setFloat32(offset, vA.x, true); offset += 4;
          output.setFloat32(offset, vA.y, true); offset += 4;
          output.setFloat32(offset, vA.z, true); offset += 4;

          output.setFloat32(offset, vB.x, true); offset += 4;
          output.setFloat32(offset, vB.y, true); offset += 4;
          output.setFloat32(offset, vB.z, true); offset += 4;

          output.setFloat32(offset, vC.x, true); offset += 4;
          output.setFloat32(offset, vC.y, true); offset += 4;
          output.setFloat32(offset, vC.z, true); offset += 4;

          output.setUint16(offset, 0, true); offset += 2;
        }
      }

      return output;
    }

    let output = 'solid exported\n';

    for (let i = 0; i < objects.length; i++) {
      const mesh = objects[i].object3d;
      const geometry = objects[i].geometry;
      const index = geometry.index;
      const position = geometry.getAttribute('position');
      const matrixWorld = mesh.matrixWorld;
      const count = index ? index.count : position.count;

      for (let j = 0; j + 2 < count; j += 3) {
        const a = index ? index.getX(j) : j;
        const b = index ? index.getX(j + 1) : j + 1;
        const c = index ? index.getX(j + 2) : j + 2;

        vA.fromBufferAttribute(position, a).applyMatrix4(matrixWorld);
        vB.fromBufferAttribute(position, b).applyMatrix4(matrixWorld);
        vC.fromBufferAttribute(position, c).applyMatrix4(matrixWorld);

        cb.subVectors(vC, vB);
        ab.subVectors(vA, vB);
        cb.cross(ab).normalize();
        normal.copy(cb);

        output += `\tfacet normal ${normal.x} ${normal.y} ${normal.z}\n`;
        output += '\t\touter loop\n';
        output += `\t\t\tvertex ${vA.x} ${vA.y} ${vA.z}\n`;
        output += `\t\t\tvertex ${vB.x} ${vB.y} ${vB.z}\n`;
        output += `\t\t\tvertex ${vC.x} ${vC.y} ${vC.z}\n`;
        output += '\t\tendloop\n';
        output += '\tendfacet\n';
      }
    }

    output += 'endsolid exported\n';
    return output;
  }
}

export { STLExporter };
