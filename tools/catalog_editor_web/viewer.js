// Gaia catalog editor: a WebGL2 view of a built model as the app draws it (.gmesh, palette or atlases, glass, see-through),
// with the catalog's box around it: the footprint on the ground and the height above it. No libraries.

const GLASS = [0xbf / 255, 0xe6 / 255, 0xea / 255, 0.26]; // VisualConfig.GLASS_3D at GLASS_ALPHA
const LIGHT = [0.45, 0.85, 0.35];
const PERSON_M = 1.75;
const COLORS = {
  grid: [1, 1, 1, 0.1],
  gridMajor: [1, 1, 1, 0.22],
  footprint: [1.0, 0.81, 0.33, 1],
  height: [0.18, 0.77, 0.84, 0.9],
  surface: [0.44, 0.82, 0.55, 1],
  person: [0.85, 0.85, 0.85, 0.55],
  placeholder: [0.95, 0.55, 0.45, 1],
};

/** Reads a .gmesh (DATA-02): little-endian, positions, normals and uvs as separate blocks, then 16- or 32-bit indices. */
export function parseGmesh(buffer) {
  const view = new DataView(buffer);
  const magic = String.fromCharCode(view.getUint8(0), view.getUint8(1), view.getUint8(2), view.getUint8(3));
  if (magic !== "GMSH") throw new Error("not a .gmesh");
  const flags = view.getUint16(6, true);
  const vertices = view.getUint32(8, true);
  const indexCount = view.getUint32(12, true);
  const count = view.getUint16(16, true);
  let at = 18;
  const submeshes = [];
  for (let i = 0; i < count; i++) {
    submeshes.push({ material: view.getUint8(at), first: view.getUint32(at + 1, true), count: view.getUint32(at + 5, true) });
    at += 9;
  }
  const floats = (n) => {
    const out = new Float32Array(buffer.slice(at, at + n * 4));
    at += n * 4;
    return out;
  };
  const positions = floats(vertices * 3);
  const normals = floats(vertices * 3);
  const uvs = floats(vertices * 2);
  const wide = (flags & 1) !== 0;
  const indices = wide ? new Uint32Array(buffer.slice(at, at + indexCount * 4)) : new Uint16Array(buffer.slice(at, at + indexCount * 2));
  at += indexCount * (wide ? 4 : 2);
  const bounds = floats(6);
  return { positions, normals, uvs, indices, wide, submeshes, bounds, vertices };
}

// Column-major 4×4 matrices.
function perspective(fovY, aspect, near, far) {
  const f = 1 / Math.tan(fovY / 2);
  const nf = 1 / (near - far);
  return new Float32Array([f / aspect, 0, 0, 0, 0, f, 0, 0, 0, 0, (far + near) * nf, -1, 0, 0, 2 * far * near * nf, 0]);
}

function lookAt(eye, target, up) {
  const z = normalize(sub(eye, target));
  const x = normalize(cross(up, z));
  const y = cross(z, x);
  return new Float32Array([x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, -dot(x, eye), -dot(y, eye), -dot(z, eye), 1]);
}

function multiply(a, b) {
  const out = new Float32Array(16);
  for (let c = 0; c < 4; c++) for (let r = 0; r < 4; r++) {
    let s = 0;
    for (let k = 0; k < 4; k++) s += a[k * 4 + r] * b[c * 4 + k];
    out[c * 4 + r] = s;
  }
  return out;
}

const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
const normalize = (a) => {
  const l = Math.hypot(a[0], a[1], a[2]) || 1;
  return [a[0] / l, a[1] / l, a[2] / l];
};

const MESH_VS = `#version 300 es
in vec3 aPos; in vec3 aNormal; in vec2 aUv;
uniform mat4 uViewProj;
out vec3 vNormal; out vec2 vUv;
void main() { vNormal = aNormal; vUv = aUv; gl_Position = uViewProj * vec4(aPos, 1.0); }`;

const MESH_FS = `#version 300 es
precision highp float;
in vec3 vNormal; in vec2 vUv;
uniform sampler2D uTex; uniform int uFlat; uniform int uLit; uniform int uBlend; uniform vec4 uColor; uniform vec3 uLight;
out vec4 outColor;
void main() {
  vec4 base = uFlat == 1 ? uColor : texture(uTex, vUv);
  float shade = 1.0;
  if (uLit == 1) {
    vec3 n = normalize(vNormal);
    if (!gl_FrontFacing) n = -n;
    shade = 0.5 + 0.6 * max(dot(n, normalize(uLight)), 0.0);
  }
  float alpha = uFlat == 1 ? uColor.a : (uBlend == 1 ? base.a : 1.0);
  if (alpha <= 0.003) discard;
  outColor = vec4(min(base.rgb * shade, vec3(1.0)), alpha);
}`;

const LINE_VS = `#version 300 es
in vec3 aPos; uniform mat4 uViewProj;
void main() { gl_Position = uViewProj * vec4(aPos, 1.0); }`;

const LINE_FS = `#version 300 es
precision mediump float; uniform vec4 uColor; out vec4 outColor;
void main() { outColor = uColor; }`;

export class Viewer {
  constructor(canvas) {
    this.canvas = canvas;
    const gl = canvas.getContext("webgl2", { antialias: true, alpha: false, premultipliedAlpha: false });
    if (!gl) throw new Error("This browser has no WebGL2");
    this.gl = gl;
    this.mesh = this.program(MESH_VS, MESH_FS);
    this.line = this.program(LINE_VS, LINE_FS);
    this.model = null;
    this.textures = {};
    this.lit = true;
    this.show3d = { grid: true, box: true, person: true };
    this.yaw = -0.75;
    this.pitch = 0.42;
    this.distance = 4;
    this.target = [0, 0.6, 0];
    this.item = null;
    this.frame = 0;
    this.lines = [];
    this.bindControls();
    new ResizeObserver(() => this.render()).observe(canvas);
  }

  program(vs, fs) {
    const gl = this.gl;
    const compile = (type, source) => {
      const shader = gl.createShader(type);
      gl.shaderSource(shader, source);
      gl.compileShader(shader);
      if (!gl.getShaderParameter(shader, gl.COMPILE_STATUS)) throw new Error(gl.getShaderInfoLog(shader));
      return shader;
    };
    const p = gl.createProgram();
    gl.attachShader(p, compile(gl.VERTEX_SHADER, vs));
    gl.attachShader(p, compile(gl.FRAGMENT_SHADER, fs));
    gl.linkProgram(p);
    if (!gl.getProgramParameter(p, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(p));
    const uniforms = {};
    for (let i = 0; i < gl.getProgramParameter(p, gl.ACTIVE_UNIFORMS); i++) {
      const name = gl.getActiveUniform(p, i).name;
      uniforms[name] = gl.getUniformLocation(p, name);
    }
    return { p, uniforms, attributes: { aPos: gl.getAttribLocation(p, "aPos"), aNormal: gl.getAttribLocation(p, "aNormal"), aUv: gl.getAttribLocation(p, "aUv") } };
  }

  bindControls() {
    let drag = null;
    const canvas = this.canvas;
    canvas.addEventListener("pointerdown", (e) => {
      drag = { x: e.clientX, y: e.clientY, pan: e.button === 2 || e.shiftKey };
      canvas.setPointerCapture(e.pointerId);
    });
    canvas.addEventListener("pointermove", (e) => {
      if (!drag) return;
      const dx = e.clientX - drag.x;
      const dy = e.clientY - drag.y;
      drag.x = e.clientX;
      drag.y = e.clientY;
      if (drag.pan) {
        const scale = this.distance / canvas.clientHeight;
        const right = [Math.cos(this.yaw), 0, -Math.sin(this.yaw)];
        this.target = [this.target[0] - right[0] * dx * scale, this.target[1] + dy * scale, this.target[2] - right[2] * dx * scale];
      } else {
        this.yaw -= dx * 0.008;
        this.pitch = Math.min(1.45, Math.max(-0.2, this.pitch + dy * 0.008));
      }
      this.render();
    });
    const end = () => (drag = null);
    canvas.addEventListener("pointerup", end);
    canvas.addEventListener("pointercancel", end);
    canvas.addEventListener("contextmenu", (e) => e.preventDefault());
    canvas.addEventListener("wheel", (e) => {
      e.preventDefault();
      this.distance = Math.min(80, Math.max(0.3, this.distance * Math.exp(e.deltaY * 0.0012)));
      this.render();
    }, { passive: false });
    canvas.addEventListener("dblclick", () => this.frameModel());
    canvas.tabIndex = 0;
    canvas.addEventListener("keydown", (e) => {
      const step = { ArrowLeft: [0.1, 0], ArrowRight: [-0.1, 0], ArrowUp: [0, 0.08], ArrowDown: [0, -0.08] }[e.key];
      if (!step) return;
      e.preventDefault();
      this.yaw += step[0];
      this.pitch = Math.min(1.45, Math.max(-0.2, this.pitch + step[1]));
      this.render();
    });
  }

  /** The catalog item the box overlays show: footprint, height, a container's soil. */
  setItem(item) {
    this.item = item;
    this.buildLines();
    this.render();
  }

  setLit(lit) {
    this.lit = lit;
    this.render();
  }

  setOverlay(name, on) {
    this.show3d[name] = on;
    this.buildLines();
    this.render();
  }

  async texture(url) {
    if (!url) return null;
    if (this.textures[url]) return this.textures[url];
    const response = await fetch(url);
    if (!response.ok) throw new Error(`${url}: ${response.status}`);
    const bitmap = await createImageBitmap(await response.blob(), { premultiplyAlpha: "none", colorSpaceConversion: "none" });
    const gl = this.gl;
    const texture = gl.createTexture();
    gl.bindTexture(gl.TEXTURE_2D, texture);
    gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, bitmap);
    gl.generateMipmap(gl.TEXTURE_2D);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR_MIPMAP_LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
    gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
    const keys = Object.keys(this.textures);
    if (keys.length > 24) {
      gl.deleteTexture(this.textures[keys[0]]);
      delete this.textures[keys[0]];
    }
    this.textures[url] = texture;
    return texture;
  }

  /**
   * Shows a built model: [source] holds the .gmesh URL and, per slot, the texture URLs: { gmesh, opaque, opaqueUnlit, alpha }.
   * Null shows the catalog box alone.
   */
  async show(source) {
    const frame = ++this.frame;
    if (!source) {
      this.dropModel();
      this.render();
      return;
    }
    const response = await fetch(source.gmesh);
    if (!response.ok) throw new Error(`${source.gmesh}: ${response.status}`);
    const data = parseGmesh(await response.arrayBuffer());
    const [opaque, opaqueUnlit, alpha] = await Promise.all([this.texture(source.opaque), this.texture(source.opaqueUnlit || source.opaque), this.texture(source.alpha)]);
    if (frame !== this.frame) return;
    this.dropModel();
    const gl = this.gl;
    const vao = gl.createVertexArray();
    gl.bindVertexArray(vao);
    const buffers = [];
    const attribute = (location, values, size) => {
      const buffer = gl.createBuffer();
      buffers.push(buffer);
      gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
      gl.bufferData(gl.ARRAY_BUFFER, values, gl.STATIC_DRAW);
      gl.enableVertexAttribArray(location);
      gl.vertexAttribPointer(location, size, gl.FLOAT, false, 0, 0);
    };
    const a = this.mesh.attributes;
    attribute(a.aPos, data.positions, 3);
    attribute(a.aNormal, data.normals, 3);
    attribute(a.aUv, data.uvs, 2);
    const index = gl.createBuffer();
    buffers.push(index);
    gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, index);
    gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, data.indices, gl.STATIC_DRAW);
    gl.bindVertexArray(null);
    const parts = data.submeshes.length ? data.submeshes : [{ material: 0, first: 0, count: data.indices.length }];
    this.model = { vao, buffers, parts, wide: data.wide, bounds: data.bounds, textures: { opaque, opaqueUnlit, alpha } };
    this.render();
  }

  dropModel() {
    if (!this.model) return;
    const gl = this.gl;
    gl.deleteVertexArray(this.model.vao);
    this.model.buffers.forEach((b) => gl.deleteBuffer(b));
    this.model = null;
  }

  /** Puts the whole catalog box and model in view. */
  frameModel() {
    const item = this.item || {};
    const b = this.model ? this.model.bounds : null;
    const w = Math.max(item.footprintW || 1, b ? b[3] - b[0] : 0);
    const d = Math.max(item.footprintD || 1, b ? b[5] - b[2] : 0);
    const h = Math.max(item.heightM || 1, b ? b[4] : 0, this.show3d.person ? PERSON_M : 0);
    const reach = Math.max(w + (this.show3d.person ? 1.2 : 0), d, h);
    this.target = [this.show3d.person ? 0.35 : 0, h * 0.45, 0];
    this.distance = reach * 1.7 + 0.6;
    this.render();
  }

  buildLines() {
    const lines = [];
    const item = this.item;
    const rect = (w, d, y, color) => {
      const x = w / 2;
      const z = d / 2;
      lines.push({ color, points: [[-x, y, -z], [x, y, -z], [x, y, -z], [x, y, z], [x, y, z], [-x, y, z], [-x, y, z], [-x, y, -z]] });
    };
    if (this.show3d.grid) {
      const major = [];
      const minor = [];
      for (let i = -10; i <= 10; i++) {
        const v = i * 0.5;
        (i % 2 === 0 ? major : minor).push([v, 0, -5], [v, 0, 5], [-5, 0, v], [5, 0, v]);
      }
      lines.push({ color: COLORS.grid, points: minor }, { color: COLORS.gridMajor, points: major });
    }
    if (item && this.show3d.box) {
      const w = item.footprintW || 0.1;
      const d = item.footprintD || 0.1;
      const h = item.heightM || 0.1;
      rect(w, d, 0.002, COLORS.footprint);
      rect(w, d, h, COLORS.height);
      const x = w / 2;
      const z = d / 2;
      lines.push({ color: COLORS.height, points: [[-x, 0, -z], [-x, h, -z], [x, 0, -z], [x, h, -z], [x, 0, z], [x, h, z], [-x, 0, z], [-x, h, z]] });
      if (item.kind === "CONTAINER" && typeof item.insetM === "number" && typeof item.surfaceY === "number") {
        rect(Math.max(w - 2 * item.insetM, 0.01), Math.max(d - 2 * item.insetM, 0.01), item.surfaceY, COLORS.surface);
      }
    }
    if (this.show3d.person) {
      const x0 = (item && item.footprintW ? item.footprintW / 2 : 0.5) + 0.6;
      const points = [];
      const s = PERSON_M / 1.75;
      const seg = (a, b) => points.push([x0 + a[0] * s, a[1] * s, a[2] * s], [x0 + b[0] * s, b[1] * s, b[2] * s]);
      seg([-0.12, 0, 0], [0, 0.9, 0]);
      seg([0.12, 0, 0], [0, 0.9, 0]);
      seg([0, 0.9, 0], [0, 1.48, 0]);
      seg([-0.24, 0.95, 0], [0, 1.4, 0]);
      seg([0.24, 0.95, 0], [0, 1.4, 0]);
      for (let i = 0; i < 12; i++) {
        const a0 = (i / 12) * Math.PI * 2;
        const a1 = ((i + 1) / 12) * Math.PI * 2;
        seg([Math.cos(a0) * 0.11, 1.61 + Math.sin(a0) * 0.13, 0], [Math.cos(a1) * 0.11, 1.61 + Math.sin(a1) * 0.13, 0]);
      }
      lines.push({ color: COLORS.person, points });
    }
    const gl = this.gl;
    this.lines.forEach((l) => gl.deleteBuffer(l.buffer));
    this.lines = lines.map((l) => {
      const buffer = gl.createBuffer();
      gl.bindBuffer(gl.ARRAY_BUFFER, buffer);
      gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(l.points.flat()), gl.STATIC_DRAW);
      return { buffer, color: l.color, count: l.points.length };
    });
  }

  render() {
    if (this.pending) return;
    this.pending = requestAnimationFrame(() => {
      this.pending = 0;
      this.draw();
    });
  }

  draw() {
    const gl = this.gl;
    const canvas = this.canvas;
    const ratio = window.devicePixelRatio || 1;
    const width = Math.max(1, Math.round(canvas.clientWidth * ratio));
    const height = Math.max(1, Math.round(canvas.clientHeight * ratio));
    if (canvas.width !== width || canvas.height !== height) {
      canvas.width = width;
      canvas.height = height;
    }
    gl.viewport(0, 0, width, height);
    gl.clearColor(0.11, 0.13, 0.12, 1);
    gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
    const eye = [
      this.target[0] + this.distance * Math.cos(this.pitch) * Math.sin(this.yaw),
      this.target[1] + this.distance * Math.sin(this.pitch),
      this.target[2] + this.distance * Math.cos(this.pitch) * Math.cos(this.yaw),
    ];
    const viewProj = multiply(perspective(0.7, width / height, 0.02, 300), lookAt(eye, this.target, [0, 1, 0]));
    gl.enable(gl.DEPTH_TEST);
    if (this.model) this.drawModel(viewProj);
    gl.useProgram(this.line.p);
    gl.uniformMatrix4fv(this.line.uniforms.uViewProj, false, viewProj);
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
    gl.depthMask(false);
    for (const l of this.lines) {
      gl.bindBuffer(gl.ARRAY_BUFFER, l.buffer);
      gl.enableVertexAttribArray(this.line.attributes.aPos);
      gl.vertexAttribPointer(this.line.attributes.aPos, 3, gl.FLOAT, false, 0, 0);
      gl.uniform4fv(this.line.uniforms.uColor, l.color);
      gl.drawArrays(gl.LINES, 0, l.count);
    }
    gl.depthMask(true);
    gl.disable(gl.BLEND);
  }

  drawModel(viewProj) {
    const gl = this.gl;
    const m = this.model;
    const u = this.mesh.uniforms;
    gl.useProgram(this.mesh.p);
    gl.uniformMatrix4fv(u.uViewProj, false, viewProj);
    gl.uniform3fv(u.uLight, LIGHT);
    gl.uniform1i(u.uLit, this.lit ? 1 : 0);
    gl.uniform1i(u.uTex, 0);
    gl.activeTexture(gl.TEXTURE0);
    gl.bindVertexArray(m.vao);
    gl.enable(gl.CULL_FACE);
    gl.cullFace(gl.BACK);
    gl.frontFace(gl.CCW);
    const type = m.wide ? gl.UNSIGNED_INT : gl.UNSIGNED_SHORT;
    const size = m.wide ? 4 : 2;
    const draw = (part) => gl.drawElements(gl.TRIANGLES, part.count, type, part.first * size);
    // Opaque first, then glass and see-through parts blended over them without writing depth, as the app does.
    for (const part of m.parts.filter((p) => p.material === 0)) {
      gl.uniform1i(u.uFlat, 0);
      gl.uniform1i(u.uBlend, 0);
      gl.bindTexture(gl.TEXTURE_2D, this.lit ? m.textures.opaque : m.textures.opaqueUnlit);
      draw(part);
    }
    gl.enable(gl.BLEND);
    gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);
    gl.depthMask(false);
    for (const part of m.parts.filter((p) => p.material !== 0)) {
      const glass = part.material === 1;
      gl.uniform1i(u.uFlat, glass ? 1 : 0);
      gl.uniform1i(u.uBlend, 1);
      gl.uniform4fv(u.uColor, GLASS);
      gl.bindTexture(gl.TEXTURE_2D, glass ? null : m.textures.alpha);
      draw(part);
    }
    gl.depthMask(true);
    gl.disable(gl.BLEND);
    gl.disable(gl.CULL_FACE);
    gl.bindVertexArray(null);
  }
}
