import * as THREE from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";

const T = THREE;

/* ============================================================
   CONSTANTS
   ============================================================ */
const PLOT = 10;          // 10 x 10 garden squares
const HALF = PLOT / 2;    // 5
const TOP = 0.07;         // y of the soil surface where things sit
const DEG = Math.PI / 180;

/* ============================================================
   MATERIALS  (shared, low-poly flat-shaded)
   ============================================================ */
function M(color, o = {}) {
  return new T.MeshStandardMaterial({
    color,
    roughness: o.roughness ?? 0.92,
    metalness: o.metalness ?? 0,
    flatShading: o.flat ?? true,
    transparent: o.transparent ?? false,
    opacity: o.opacity ?? 1,
    emissive: o.emissive ?? 0x000000,
    side: o.side ?? T.FrontSide,
  });
}
const MAT = {
  lawn:      M(0x8cc154, { roughness: 1 }),
  lawnDk:    M(0x77a943, { roughness: 1 }),
  soil:      M(0x7a5335, { roughness: 1 }),
  soilDk:    M(0x5f3f27, { roughness: 1 }),
  edge:      M(0xa9764a),
  wood:      M(0xb98a58),
  woodDk:    M(0x8c6338),
  woodLt:    M(0xd0a771),
  plank:     M(0xc79463),
  stem:      M(0x5f9a3c),
  vine:      M(0x53853a),
  leaf:      M(0x69ac3f),
  leafLt:    M(0x8cc85c),
  leafDk:    M(0x4d8531),
  tomato:    M(0xe2543a),
  lettuce:   M(0x9ad167),
  lettuceIn: M(0xc4e08a),
  grape:     M(0x7d4f9e),
  cornStalk: M(0x83ad48),
  cornLeaf:  M(0x9cc255),
  cob:       M(0xf1c33d),
  husk:      M(0xd8c064),
  pumpkin:   M(0xe07f34),
  pumpkinDk: M(0xc96a26),
  stone:     M(0xbcb3a2),
  stoneDk:   M(0xa79b86),
  terracotta:M(0xc9744a),
  rosemary:  M(0x4f7c46),
  basil:     M(0x6fbf4a),
  thyme:     M(0x8a9b58),
  bloom:     M(0xb083bd),
  compost:   M(0x4a3524),
  compostBits:M(0x7c6a3a),
  roofRed:   M(0xb35340),
  roofGray:  M(0x8f9497),
  white:     M(0xf1e7d2),
  glass:     M(0xbfe6ea, { transparent: true, opacity: 0.26, roughness: 0.08, flat: false }),
  metal:     M(0xaab0b4, { metalness: 0.55, roughness: 0.42, flat: false }),
  metalDk:   M(0x6f7679, { metalness: 0.5, roughness: 0.5 }),
  water:     M(0x3f86b0, { roughness: 0.35, flat: false }),
  barrel:    M(0x4a7fa0),
  bee:       M(0xf1c33d),
  beeDk:     M(0x3a2f22),
  door:      M(0x77502f),
  dark:      M(0x4a3a2b),
};

/* ============================================================
   GEOMETRY + PART HELPERS
   ============================================================ */
const box = (w, h, d) => new T.BoxGeometry(w, h, d);
const cyl = (rt, rb, h, s = 14) => new T.CylinderGeometry(rt, rb, h, s);
const sph = (r, s = 12) => new T.SphereGeometry(r, s, Math.max(6, s - 2));
const cone = (r, h, s = 12) => new T.ConeGeometry(r, h, s);
const ico = (r, d = 0) => new T.IcosahedronGeometry(r, d);
const torus = (r, t, s = 18) => new T.TorusGeometry(r, t, 8, s);

function P(group, geo, mat, o = {}) {
  const mesh = new T.Mesh(geo, mat);
  mesh.position.set(o.x || 0, o.y || 0, o.z || 0);
  mesh.rotation.set(o.rx || 0, o.ry || 0, o.rz || 0);
  const s = o.s ?? 1;
  mesh.scale.set(o.sx ?? s, o.sy ?? s, o.sz ?? s);
  mesh.castShadow = o.cast ?? true;
  mesh.receiveShadow = o.rec ?? true;
  if (o.name) mesh.name = o.name;
  group.add(mesh);
  return mesh;
}
function G(name) { const g = new T.Group(); g.name = name; return g; }

/* Cluster of small spheres (for berries / foliage blobs) */
function blob(group, mat, cx, cy, cz, r, n, spread, name) {
  for (let i = 0; i < n; i++) {
    const a = (i / n) * Math.PI * 2 + i;
    const rr = spread * (0.4 + Math.random() * 0.6);
    P(group, ico(r * (0.75 + Math.random() * 0.5), 0), mat, {
      x: cx + Math.cos(a) * rr, y: cy + (Math.random() - 0.4) * spread, z: cz + Math.sin(a) * rr, name,
    });
  }
}

/* ============================================================
   MODEL FACTORIES   (base sits at y = 0, centred on origin)
   ============================================================ */
function makeTomato() {
  const g = G("tomato");
  P(g, cyl(0.045, 0.06, 0.14, 8), MAT.soilDk, { y: 0.06, name: "mound" });
  P(g, cyl(0.018, 0.022, 1.0, 6), MAT.woodLt, { x: 0.09, y: 0.52, rz: 0.04, name: "stake" });
  P(g, cyl(0.028, 0.04, 0.85, 6), MAT.stem, { y: 0.45, name: "stem" });
  const clumps = [[0, 0.55, 0.24], [0.12, 0.72, 0.2], [-0.1, 0.78, 0.19], [0.03, 0.92, 0.16], [-0.14, 0.6, 0.17], [0.16, 0.62, 0.16]];
  clumps.forEach((c, i) => P(g, ico(c[2], 0), i % 2 ? MAT.leafLt : MAT.leaf, { x: c[0], y: c[1], z: (i % 3 - 1) * 0.1, name: "foliage" }));
  const toms = [[0.14, 0.58, 0.1], [-0.12, 0.66, -0.08], [0.05, 0.5, 0.14], [-0.02, 0.82, 0.07], [0.1, 0.86, -0.1]];
  toms.forEach(t => P(g, sph(0.062, 10), MAT.tomato, { x: t[0], y: t[1], z: t[2], name: "tomato" }));
  return g;
}

function makeLettuce() {
  const g = G("lettuce");
  P(g, cyl(0.28, 0.32, 0.06, 12), MAT.soilDk, { y: 0.03, name: "soil" });
  const outer = [[0.16, 0], [-0.16, 0.05], [0, 0.17], [0.05, -0.17], [-0.13, -0.11], [0.13, 0.12]];
  outer.forEach((o, i) => P(g, ico(0.17, 0), MAT.lettuce, { x: o[0], y: 0.11, z: o[1], sy: 0.6, ry: i, name: "leaf" }));
  P(g, ico(0.13, 0), MAT.lettuceIn, { y: 0.15, sy: 0.7, name: "heart" });
  return g;
}

function makeGrapeVine() {
  const g = G("grape");
  // trellis
  [-0.55, 0.55].forEach(x => P(g, box(0.06, 1.4, 0.06), MAT.woodDk, { x, y: 0.7, name: "post" }));
  P(g, box(1.24, 0.06, 0.06), MAT.woodDk, { y: 1.32, name: "rail" });
  P(g, box(1.24, 0.05, 0.05), MAT.wood, { y: 0.85, name: "rail" });
  for (let i = -1; i <= 1; i++) P(g, box(0.045, 1.0, 0.045), MAT.wood, { x: i * 0.36, y: 0.75, name: "slat" });
  // vine + leaves
  P(g, cyl(0.04, 0.05, 1.2, 6), MAT.vine, { x: -0.5, y: 0.6, rz: -0.05, name: "trunk" });
  blob(g, MAT.leafDk, 0, 1.0, 0, 0.15, 10, 0.55, "leaves");
  blob(g, MAT.leaf, 0.1, 0.75, 0.02, 0.14, 6, 0.5, "leaves");
  // grape clusters (cone of berries)
  const clusterAt = (x, y) => { for (let r = 0; r < 4; r++) { const c = 4 - r; for (let i = 0; i < c; i++) P(g, sph(0.05, 8), MAT.grape, { x: x + (i - (c - 1) / 2) * 0.075, y: y - r * 0.07, z: 0.12, name: "grape" }); } };
  clusterAt(-0.28, 0.7); clusterAt(0.3, 0.62);
  return g;
}

function makeCorn() {
  const g = G("corn");
  const stalk = (x, z, h, lean) => {
    P(g, cyl(0.035, 0.05, h, 6), MAT.cornStalk, { x, z, y: h / 2, rz: lean, name: "stalk" });
    for (let i = 0; i < 4; i++) {
      const a = i * 1.7;
      P(g, box(0.5, 0.02, 0.14), MAT.cornLeaf, { x: x + Math.cos(a) * 0.12, z: z + Math.sin(a) * 0.12, y: 0.35 + i * 0.28, ry: a, rz: 0.5 + Math.random() * 0.3, name: "leaf" });
    }
    P(g, cone(0.06, 0.28, 6), MAT.cornLeaf, { x, z, y: h + 0.05, name: "tassel" });
    P(g, cyl(0.06, 0.05, 0.2, 8), MAT.cob, { x: x + 0.1, z, y: h * 0.62, rz: 0.3, name: "cob" });
  };
  stalk(-0.22, -0.1, 1.5, 0.04); stalk(0.18, 0.14, 1.65, -0.05); stalk(0.02, -0.22, 1.4, 0.02);
  return g;
}

function makePumpkin() {
  const g = G("pumpkin");
  P(g, cyl(0.5, 0.55, 0.05, 14), MAT.soilDk, { y: 0.025, name: "patch" });
  // sprawling leaves
  for (let i = 0; i < 7; i++) { const a = i * 0.9; P(g, ico(0.16, 0), i % 2 ? MAT.leaf : MAT.leafDk, { x: Math.cos(a) * 0.34, z: Math.sin(a) * 0.34, y: 0.09, sy: 0.4, name: "leaf" }); }
  const pk = (x, z, r) => {
    P(g, sph(r, 12), MAT.pumpkin, { x, z, y: r * 0.72 + 0.05, sy: 0.72, name: "pumpkin" });
    P(g, sph(r * 0.72, 12), MAT.pumpkinDk, { x, z, y: r * 0.72 + 0.05, sy: 0.74, sx: 1.02, name: "rib", cast: false });
    P(g, cyl(0.03, 0.04, 0.1, 6), MAT.vine, { x, z, y: r * 1.4 + 0.05, name: "stem" });
  };
  pk(-0.18, 0.06, 0.22); pk(0.2, -0.12, 0.2); pk(0.05, 0.24, 0.16);
  return g;
}

function makeHerbSpiral() {
  const g = G("herbspiral");
  P(g, cyl(0.6, 0.64, 0.06, 20), MAT.soil, { y: 0.03, name: "base" });
  const N = 22;
  for (let i = 0; i < N; i++) {
    const t = i / N, a = t * Math.PI * 4;
    const rad = 0.56 - t * 0.42, h = 0.1 + t * 0.34;
    P(g, box(0.11, h, 0.11), i % 2 ? MAT.stone : MAT.stoneDk, { x: Math.cos(a) * rad, z: Math.sin(a) * rad, y: h / 2 + 0.05, ry: a, name: "stone" });
  }
  P(g, cone(0.07, 0.3, 6), MAT.rosemary, { x: -0.05, y: 0.4, z: -0.05, name: "rosemary" });
  P(g, cone(0.055, 0.24, 6), MAT.rosemary, { x: 0.08, y: 0.36, z: 0.02, name: "rosemary" });
  blob(g, MAT.basil, 0.22, 0.22, 0.12, 0.08, 5, 0.14, "basil");
  blob(g, MAT.thyme, -0.2, 0.18, 0.24, 0.06, 6, 0.16, "thyme");
  P(g, sph(0.04, 6), MAT.bloom, { x: -0.24, y: 0.24, z: 0.2, name: "bloom" });
  P(g, sph(0.035, 6), MAT.bloom, { x: 0.28, y: 0.26, z: 0.05, name: "bloom" });
  return g;
}

function makeCompost() {
  const g = G("compost");
  const s = 0.82, h = 0.62, t = 0.06;
  const walls = [[0, -s / 2 + t / 2, s, t], [0, s / 2 - t / 2, s, t]];
  // slatted walls
  for (let side = 0; side < 4; side++) {
    const horiz = side < 2;
    for (let r = 0; r < 3; r++) {
      const yy = 0.12 + r * 0.2;
      if (horiz) P(g, box(s, 0.14, t), MAT.wood, { z: (side === 0 ? -1 : 1) * (s / 2 - t / 2), y: yy, name: "slat" });
      else P(g, box(t, 0.14, s), MAT.wood, { x: (side === 2 ? -1 : 1) * (s / 2 - t / 2), y: yy, name: "slat" });
    }
  }
  [[-1, -1], [1, -1], [-1, 1], [1, 1]].forEach(c => P(g, box(0.08, h, 0.08), MAT.woodDk, { x: c[0] * (s / 2 - 0.04), z: c[1] * (s / 2 - 0.04), y: h / 2, name: "corner" }));
  P(g, box(s - 0.12, 0.16, s - 0.12), MAT.compost, { y: 0.34, name: "compost" });
  blob(g, MAT.compostBits, 0, 0.42, 0, 0.05, 6, 0.28, "scraps");
  P(g, ico(0.06, 0), MAT.leafLt, { x: 0.1, y: 0.44, z: -0.08, name: "scraps" });
  return g;
}

function makeCoop() {
  const g = G("coop");
  // legs
  [[-0.5, -0.4], [0.5, -0.4], [-0.5, 0.4], [0.5, 0.4]].forEach(c => P(g, box(0.07, 0.34, 0.07), MAT.woodDk, { x: c[0], z: c[1], y: 0.17, name: "leg" }));
  // body
  P(g, box(1.15, 0.62, 0.92), MAT.plank, { y: 0.66, name: "body" });
  // gable roof
  P(g, box(1.28, 0.09, 1.05), MAT.woodDk, { y: 0.98, name: "eave" });
  P(g, cyl(0, 0.001, 1.1, 4), MAT.roofRed, { y: 1.2, sx: 0, name: "hidden", cast: false, rec: false });
  const roof = box(0.72, 0.07, 1.06);
  P(g, roof, MAT.roofRed, { x: -0.32, y: 1.14, rz: 0.86, name: "roof" });
  P(g, roof, MAT.roofRed, { x: 0.32, y: 1.14, rz: -0.86, name: "roof" });
  // door + window
  P(g, box(0.3, 0.4, 0.04), MAT.door, { z: 0.47, y: 0.6, name: "door" });
  P(g, cyl(0.11, 0.11, 0.05, 10), MAT.dark, { x: 0.34, z: 0.47, y: 0.78, rx: Math.PI / 2, name: "window" });
  // ramp
  P(g, box(0.28, 0.03, 0.7), MAT.wood, { z: 0.68, y: 0.24, rx: -0.5, name: "ramp" });
  for (let i = 0; i < 4; i++) P(g, box(0.28, 0.03, 0.03), MAT.woodDk, { z: 0.5 + i * 0.16, y: 0.36 - i * 0.09, name: "rung" });
  // little chicken
  const ch = G("chicken");
  P(ch, ico(0.1, 0), MAT.white, { y: 0.1, name: "hen" });
  P(ch, sph(0.055, 8), MAT.white, { y: 0.2, z: 0.05, name: "head" });
  P(ch, cone(0.03, 0.06, 6), MAT.cob, { y: 0.2, z: 0.13, rx: Math.PI / 2, name: "beak" });
  P(ch, box(0.04, 0.05, 0.03), MAT.tomato, { y: 0.27, z: 0.03, name: "comb" });
  ch.position.set(-0.15, 0.34, 0.6); ch.rotation.y = -0.5;
  g.add(ch);
  return g;
}

function makeRaisedBed() {
  const g = G("bed");
  const w = 1.8, d = 1.0, h = 0.32, t = 0.08;
  P(g, box(w, h, t), MAT.wood, { z: -d / 2, y: h / 2, name: "board" });
  P(g, box(w, h, t), MAT.wood, { z: d / 2, y: h / 2, name: "board" });
  P(g, box(t, h, d), MAT.wood, { x: -w / 2, y: h / 2, name: "board" });
  P(g, box(t, h, d), MAT.wood, { x: w / 2, y: h / 2, name: "board" });
  [[-1, -1], [1, -1], [-1, 1], [1, 1]].forEach(c => P(g, box(0.11, h + 0.06, 0.11), MAT.woodDk, { x: c[0] * (w / 2 - 0.05), z: c[1] * (d / 2 - 0.05), y: (h + 0.06) / 2, name: "cap" }));
  P(g, box(w - 0.14, 0.12, d - 0.14), MAT.soil, { y: h - 0.08, name: "soil" });
  // rows of sprouts
  for (let r = 0; r < 3; r++) for (let c = 0; c < 5; c++) P(g, cone(0.03, 0.14, 5), MAT.leafLt, { x: -0.6 + c * 0.3, z: -0.28 + r * 0.28, y: h + 0.03, name: "sprout" });
  return g;
}

function makeGreenhouse() {
  const g = G("greenhouse");
  const w = 1.5, d = 1.8, wallH = 1.1;
  P(g, box(w + 0.12, 0.1, d + 0.12), MAT.woodDk, { y: 0.05, name: "base" });
  // glass box
  P(g, box(w, wallH, d), MAT.glass, { y: 0.05 + wallH / 2, name: "glass", cast: false });
  // roof glass (gable)
  const rp = box(w * 0.62, 0.04, d + 0.04);
  P(g, rp, MAT.glass, { x: -w * 0.26, y: 0.05 + wallH + 0.22, rz: 0.7, name: "roofglass", cast: false });
  P(g, rp, MAT.glass, { x: w * 0.26, y: 0.05 + wallH + 0.22, rz: -0.7, name: "roofglass", cast: false });
  P(g, box(0.05, 0.05, d + 0.04), MAT.white, { y: 0.05 + wallH + 0.42, name: "ridge" });
  // frame edges (vertical corners + top rails)
  const fr = 0.05;
  [[-1, -1], [1, -1], [-1, 1], [1, 1]].forEach(c => P(g, box(fr, wallH, fr), MAT.white, { x: c[0] * w / 2, z: c[1] * d / 2, y: 0.05 + wallH / 2, name: "frame" }));
  [[0, -d / 2], [0, d / 2]].forEach(c => P(g, box(w, fr, fr), MAT.white, { x: c[0], z: c[1], y: 0.05 + wallH, name: "frame" }));
  [[-w / 2, 0], [w / 2, 0]].forEach(c => P(g, box(fr, fr, d), MAT.white, { x: c[0], z: c[1], y: 0.05 + wallH, name: "frame" }));
  // door frame
  P(g, box(0.42, 0.9, 0.04), MAT.white, { z: d / 2 + 0.01, y: 0.5, name: "door" });
  P(g, box(0.34, 0.82, 0.02), MAT.glass, { z: d / 2 + 0.03, y: 0.5, name: "doorglass", cast: false });
  // a plant peeking inside
  blob(g, MAT.leaf, 0, 0.3, -0.4, 0.12, 5, 0.3, "plant");
  return g;
}

function makeShed() {
  const g = G("shed");
  const w = 1.5, d = 1.3, wallH = 1.15;
  P(g, box(w, wallH, d), MAT.plank, { y: wallH / 2, name: "body" });
  // plank lines
  for (let i = 1; i < 5; i++) P(g, box(w + 0.01, 0.02, 0.02), MAT.woodDk, { z: d / 2 + 0.005, y: i * 0.22, name: "line", cast: false });
  // gable roof
  P(g, box(w + 0.2, 0.1, d + 0.2), MAT.woodDk, { y: wallH + 0.03, name: "eave" });
  const rp = box(w * 0.66, 0.08, d + 0.24);
  P(g, rp, MAT.roofGray, { x: -w * 0.27, y: wallH + 0.26, rz: 0.78, name: "roof" });
  P(g, rp, MAT.roofGray, { x: w * 0.27, y: wallH + 0.26, rz: -0.78, name: "roof" });
  // gable ends
  P(g, cone(0.5, 0.42, 3), MAT.plank, { y: wallH + 0.21, z: d / 2, ry: Math.PI / 2, sx: 1.5, name: "gable" });
  P(g, cone(0.5, 0.42, 3), MAT.plank, { y: wallH + 0.21, z: -d / 2, ry: Math.PI / 2, sx: 1.5, name: "gable" });
  // door + window
  P(g, box(0.44, 0.85, 0.04), MAT.door, { z: d / 2 + 0.01, x: -0.28, y: 0.43, name: "door" });
  P(g, cyl(0.03, 0.03, 0.06, 8), MAT.metal, { z: d / 2 + 0.05, x: -0.1, y: 0.43, rx: Math.PI / 2, name: "handle" });
  P(g, box(0.34, 0.34, 0.04), MAT.white, { z: d / 2 + 0.01, x: 0.34, y: 0.62, name: "win" });
  P(g, box(0.28, 0.28, 0.02), MAT.glass, { z: d / 2 + 0.03, x: 0.34, y: 0.62, name: "winglass", cast: false });
  return g;
}

function makeRainBarrel() {
  const g = G("barrel");
  P(g, cyl(0.36, 0.4, 0.92, 18), MAT.barrel, { y: 0.46, name: "barrel" });
  [0.14, 0.46, 0.78].forEach(y => P(g, torus(0.4, 0.028, 18), MAT.metalDk, { y, rx: Math.PI / 2, name: "hoop" }));
  P(g, cyl(0.34, 0.34, 0.05, 18), MAT.metalDk, { y: 0.93, name: "lid" });
  P(g, cyl(0.05, 0.05, 0.14, 8), MAT.metal, { z: 0.4, y: 0.18, rx: Math.PI / 2, name: "spout" });
  P(g, cyl(0.03, 0.03, 0.08, 6), MAT.metal, { z: 0.47, y: 0.13, name: "tap" });
  // water shimmer at top
  P(g, cyl(0.33, 0.33, 0.02, 18), MAT.water, { y: 0.95, name: "water", cast: false });
  return g;
}

function makeBeehive() {
  const g = G("beehive");
  // stand
  [[-0.28, -0.28], [0.28, -0.28], [-0.28, 0.28], [0.28, 0.28]].forEach(c => P(g, box(0.06, 0.18, 0.06), MAT.woodDk, { x: c[0], z: c[1], y: 0.09, name: "leg" }));
  P(g, box(0.72, 0.06, 0.72), MAT.wood, { y: 0.2, name: "stand" });
  // stacked boxes
  const colors = [MAT.white, MAT.woodLt, MAT.white];
  let y = 0.23;
  colors.forEach((mt, i) => { P(g, box(0.64, 0.26, 0.64), mt, { y: y + 0.13, name: "super" }); y += 0.26; });
  // landing board + entrance
  P(g, box(0.5, 0.03, 0.18), MAT.woodLt, { z: 0.4, y: 0.24, name: "landing" });
  P(g, box(0.4, 0.05, 0.03), MAT.beeDk, { z: 0.33, y: 0.28, name: "entrance", cast: false });
  // telescoping lid
  P(g, box(0.72, 0.1, 0.72), MAT.woodDk, { y: y + 0.05, name: "lid" });
  P(g, box(0.6, 0.06, 0.6), MAT.roofRed, { y: y + 0.13, name: "top" });
  return g;
}

function makeFence() {
  const g = G("fence");
  const w = 1.9;
  [-1, 1].forEach(s => P(g, box(0.1, 0.9, 0.1), MAT.woodDk, { x: s * (w / 2 - 0.05), y: 0.45, name: "post" }));
  P(g, box(w - 0.1, 0.08, 0.05), MAT.wood, { y: 0.62, name: "rail" });
  P(g, box(w - 0.1, 0.08, 0.05), MAT.wood, { y: 0.28, name: "rail" });
  const pickets = 9;
  for (let i = 0; i < pickets; i++) {
    const x = -w / 2 + 0.16 + i * ((w - 0.32) / (pickets - 1));
    P(g, box(0.09, 0.78, 0.035), MAT.plank, { x, y: 0.42, name: "picket" });
    P(g, cone(0.075, 0.12, 4), MAT.plank, { x, y: 0.87, ry: Math.PI / 4, name: "cap" });
  }
  return g;
}

/* ============================================================
   CATALOG
   ============================================================ */
const CATALOG = {
  Plants: [
    { id: "tomato", name: "Tomato plant", note: "Needs full sun", build: makeTomato, sw: "#e2543a", price: 45,
      desc: "A sun-loving classic — stake it up for a whole summer of ripe fruit.",
      links: [{ label: "Tomato seedlings", term: "planta de tomate" }, { label: "Tomato seeds", term: "semillas de jitomate" }] },
    { id: "lettuce", name: "Lettuce", note: "Quick to harvest", build: makeLettuce, sw: "#9ad167", price: 35,
      desc: "Fast, forgiving greens you can harvest leaf by leaf in weeks.",
      links: [{ label: "Lettuce seedlings", term: "plántula de lechuga" }, { label: "Lettuce seeds", term: "semillas de lechuga" }] },
    { id: "grape", name: "Grape vine", note: "Trellis included", build: makeGrapeVine, sw: "#7d4f9e", price: 350,
      desc: "A climbing vine on its own trellis — sweet clusters by late summer.",
      links: [{ label: "Grape vines", term: "planta de vid uva" }, { label: "Garden trellis", term: "enrejado para plantas" }] },
    { id: "corn", name: "Corn stalks", note: "Plant in blocks", build: makeCorn, sw: "#f1c33d", price: 60,
      desc: "Plant in tight blocks so the tall stalks pollinate each other.",
      links: [{ label: "Corn seeds", term: "semillas de maíz" }, { label: "Sweet corn seeds", term: "semillas de elote dulce" }] },
    { id: "pumpkin", name: "Pumpkin patch", note: "Sprawling vines", build: makePumpkin, sw: "#e07f34", price: 55,
      desc: "Sprawling vines that reward you with big squash come autumn.",
      links: [{ label: "Pumpkin seeds", term: "semillas de calabaza" }] },
    { id: "herbspiral", name: "Herb spiral", note: "Rosemary · basil · thyme", build: makeHerbSpiral, sw: "#6fbf4a", price: 180,
      desc: "A stone spiral mixing rosemary, basil and thyme in one small footprint.",
      links: [{ label: "Aromatic herb plants", term: "plantas aromáticas" }, { label: "Kitchen herb kit", term: "kit de hierbas de cocina" }] },
  ],
  "Structures & Infrastructure": [
    { id: "compost", name: "Compost box", note: "Feeds your soil", build: makeCompost, sw: "#7a5335", price: 1200,
      desc: "Turns kitchen scraps and clippings into rich, free garden soil.",
      links: [{ label: "Compost bins", term: "compostador" }, { label: "Compost tumblers", term: "compostador giratorio" }] },
    { id: "coop", name: "Chicken coop", note: "Fresh eggs daily", build: makeCoop, sw: "#b35340", price: 2800,
      desc: "A cozy home for a few hens — and a daily supply of fresh eggs.",
      links: [{ label: "Chicken coops", term: "gallinero" }, { label: "Coop supplies", term: "accesorios para gallinas" }] },
    { id: "bed", name: "Raised garden bed", note: "Great for roots", build: makeRaisedBed, sw: "#b98a58", price: 1100,
      desc: "Deep, tidy soil that's kinder on your back and your root crops.",
      links: [{ label: "Raised garden beds", term: "cama de cultivo elevada" }, { label: "Elevated planters", term: "huerto urbano elevado" }] },
    { id: "greenhouse", name: "Small greenhouse", note: "Extends the season", build: makeGreenhouse, sw: "#bfe6ea", price: 3500,
      desc: "A little glass house to start seedlings and stretch the growing season.",
      links: [{ label: "Small greenhouses", term: "invernadero pequeño" }, { label: "Garden greenhouses", term: "invernadero de jardín" }] },
    { id: "shed", name: "Garden shed", note: "Tool storage", build: makeShed, sw: "#c79463", price: 12000,
      desc: "Keep tools, pots and bags of soil dry and out of the weather.",
      links: [{ label: "Garden sheds", term: "cobertizo de jardín" }, { label: "Storage cabins", term: "caseta de jardín" }] },
    { id: "barrel", name: "Rain barrel", note: "Harvests rainwater", build: makeRainBarrel, sw: "#4a7fa0", price: 1400,
      desc: "Catch roof runoff and water the whole garden for free.",
      links: [{ label: "Rain barrels", term: "barril para agua de lluvia" }, { label: "Water tanks", term: "tanque de agua" }] },
    { id: "beehive", name: "Beehive", note: "Attracts pollinators", build: makeBeehive, sw: "#f1c33d", price: 2200,
      desc: "Invite pollinators and, in time, harvest your own honey.",
      links: [{ label: "Beehives", term: "colmena para abejas" }, { label: "Beekeeping supplies", term: "equipo de apicultura" }] },
    { id: "fence", name: "Fence panel / gate", note: "Keeps critters out", build: makeFence, sw: "#8c6338", price: 600,
      desc: "A picket panel to frame your beds and keep hungry critters out.",
      links: [{ label: "Fence panels", term: "panel de cerca de madera" }, { label: "Garden fencing", term: "cerca de jardín" }] },
  ],
};
const BUILD = {}; const META = {}; const THUMBS = {};
Object.values(CATALOG).flat().forEach(it => { BUILD[it.id] = it.build; META[it.id] = it; });
const PLANT_IDS = new Set(CATALOG.Plants.map(i => i.id));
const fmt = n => "$" + Math.round(n).toLocaleString("en-US") + " MXN";
const amazonURL = term => "https://www.amazon.com.mx/s?k=" + encodeURIComponent(term);

/* ============================================================
   SCENE SETUP
   ============================================================ */
const stageEl = document.getElementById("stage");
const renderer = new T.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true });
renderer.setSize(innerWidth, innerHeight);
renderer.setPixelRatio(Math.min(devicePixelRatio, 2));
renderer.shadowMap.enabled = true;
renderer.shadowMap.type = T.PCFShadowMap;
renderer.outputColorSpace = T.SRGBColorSpace;
renderer.toneMapping = T.ACESFilmicToneMapping;
renderer.toneMappingExposure = 1.05;
stageEl.appendChild(renderer.domElement);

const scene = new T.Scene();
// gradient sky
(function () {
  const c = document.createElement("canvas"); c.width = 4; c.height = 256;
  const x = c.getContext("2d"); const grad = x.createLinearGradient(0, 0, 0, 256);
  grad.addColorStop(0, "#a9d8ee"); grad.addColorStop(0.5, "#cfe9e6"); grad.addColorStop(1, "#f5ead2");
  x.fillStyle = grad; x.fillRect(0, 0, 4, 256);
  const tex = new T.CanvasTexture(c); tex.colorSpace = T.SRGBColorSpace;
  scene.background = tex;
})();
scene.fog = new T.Fog(0xe9ecd8, 26, 62);

const CAM0 = new T.Vector3(11, 9.5, 13);
const camera = new T.PerspectiveCamera(42, innerWidth / innerHeight, 0.1, 200);
camera.position.copy(CAM0);

const controls = new OrbitControls(camera, renderer.domElement);
controls.enableDamping = true;
controls.dampingFactor = 0.08;
controls.minDistance = 4;
controls.maxDistance = 30;
controls.maxPolarAngle = 84 * DEG;      // never dip below the ground
controls.minPolarAngle = 12 * DEG;
controls.enablePan = true;
controls.screenSpacePanning = false;    // pan across the ground
controls.target.set(0, 0.4, 0);
controls.mouseButtons = { LEFT: T.MOUSE.ROTATE, MIDDLE: T.MOUSE.DOLLY, RIGHT: T.MOUSE.PAN };
controls.touches = { ONE: T.TOUCH.ROTATE, TWO: T.TOUCH.DOLLY_PAN };
controls.update();

/* ---- lighting ---- */
scene.add(new T.HemisphereLight(0xcfe6ff, 0x9a7b52, 0.85));
const amb = new T.AmbientLight(0xffffff, 0.18); scene.add(amb);
const sun = new T.DirectionalLight(0xfff2d0, 2.1);
sun.position.set(9, 15, 7);
sun.castShadow = true;
sun.shadow.mapSize.set(2048, 2048);
sun.shadow.camera.near = 1; sun.shadow.camera.far = 50;
const sc = sun.shadow.camera; sc.left = -12; sc.right = 12; sc.top = 12; sc.bottom = -12; sc.updateProjectionMatrix();
sun.shadow.bias = -0.0004; sun.shadow.normalBias = 0.03; sun.shadow.radius = 4;
scene.add(sun);
const fill = new T.DirectionalLight(0xbcd8ff, 0.35); fill.position.set(-8, 6, -6); scene.add(fill);

/* ---- ground: lawn + soil plot ---- */
const groundGroup = G("ground");
const lawn = new T.Mesh(new T.CircleGeometry(60, 8), MAT.lawn);
lawn.rotation.x = -Math.PI / 2; lawn.position.y = -0.02; lawn.receiveShadow = true;
groundGroup.add(lawn);
// soil plot (the 10x10 planting area)
const plot = new T.Mesh(box(PLOT, TOP, PLOT), MAT.soil);
plot.position.y = TOP / 2; plot.receiveShadow = true; plot.name = "plot";
groundGroup.add(plot);
// tidy border edging
[[0, -HALF], [0, HALF]].forEach(c => { const m = new T.Mesh(box(PLOT + 0.24, 0.14, 0.12), MAT.edge); m.position.set(c[0], 0.07, c[1]); m.castShadow = m.receiveShadow = true; groundGroup.add(m); });
[[-HALF, 0], [HALF, 0]].forEach(c => { const m = new T.Mesh(box(0.12, 0.14, PLOT + 0.24), MAT.edge); m.position.set(c[0], 0.07, c[1]); m.castShadow = m.receiveShadow = true; groundGroup.add(m); });
// subtle tilled rows on the soil
for (let i = 0; i < PLOT; i++) { const r = new T.Mesh(box(PLOT - 0.4, 0.012, 0.04), MAT.soilDk); r.position.set(0, TOP + 0.002, -HALF + 0.5 + i); r.receiveShadow = false; groundGroup.add(r); }
scene.add(groundGroup);

// ground raycast plane (invisible, at soil top)
const ray = new T.Raycaster();
const groundPlane = new T.Plane(new T.Vector3(0, 1, 0), -TOP);

/* ---- grid overlay (only while placing) ---- */
const grid = new T.GridHelper(PLOT, PLOT, 0xffffff, 0xffffff);
grid.position.y = TOP + 0.015;
grid.material.transparent = true; grid.material.opacity = 0.5; grid.material.depthWrite = false;
grid.visible = false;
scene.add(grid);
// cell highlighter
const cellHi = new T.Mesh(new T.PlaneGeometry(0.94, 0.94), new T.MeshBasicMaterial({ color: 0xfff4c9, transparent: true, opacity: 0.55, depthWrite: false }));
cellHi.rotation.x = -Math.PI / 2; cellHi.position.y = TOP + 0.02; cellHi.visible = false;
scene.add(cellHi);
const cellBad = 0xe2543a, cellOk = 0xfff4c9;

/* ---- selection ring ---- */
const ringMat = new T.MeshBasicMaterial({ color: 0xffce54, transparent: true, opacity: 0.9, depthWrite: false });
const selRing = new T.Mesh(new T.RingGeometry(0.62, 0.78, 40), ringMat);
selRing.rotation.x = -Math.PI / 2; selRing.position.y = TOP + 0.025; selRing.visible = false;
scene.add(selRing);

/* ============================================================
   PLACEMENT STATE
   ============================================================ */
const placed = [];       // { id, group }
let selected = null;
let ghost = null, ghostType = null, ghostValid = false, ghostCell = null;
let mode = "idle";       // idle | dragging | armed
let downPt = null, movedFar = false, activePointer = null;

function snap(x, z) {
  let cx = Math.floor(x + HALF), cz = Math.floor(z + HALF);
  const inside = cx >= 0 && cx < PLOT && cz >= 0 && cz < PLOT;
  cx = Math.max(0, Math.min(PLOT - 1, cx));
  cz = Math.max(0, Math.min(PLOT - 1, cz));
  return { cx, cz, x: cx - HALF + 0.5, z: cz - HALF + 0.5, inside };
}
function pointerToGround(clientX, clientY) {
  const r = renderer.domElement.getBoundingClientRect();
  const nx = ((clientX - r.left) / r.width) * 2 - 1;
  const ny = -((clientY - r.top) / r.height) * 2 + 1;
  ray.setFromCamera({ x: nx, y: ny }, camera);
  const hit = new T.Vector3();
  return ray.ray.intersectPlane(groundPlane, hit) ? hit : null;
}
function makeGhost(id) {
  const gg = BUILD[id]();
  gg.traverse(o => {
    if (o.isMesh) {
      o.castShadow = o.receiveShadow = false;
      o.material = o.material.clone();
      o.material.transparent = true; o.material.opacity = 0.6; o.material.depthWrite = false;
    }
  });
  return gg;
}
function setGhostValid(v) {
  if (ghostValid === v) return; ghostValid = v;
  ghost.traverse(o => { if (o.isMesh) o.material.emissive.setHex(v ? 0x000000 : 0x8a1f0f); });
  cellHi.material.color.setHex(v ? cellOk : cellBad);
}

function startPlacing(id, fromPointer) {
  cancelPlacing();
  ghostType = id;
  ghost = makeGhost(id);
  ghost.visible = false;
  scene.add(ghost);
  grid.visible = true;
  ghostValid = true;
  if (fromPointer) { mode = "dragging"; controls.enabled = false; }
  else { mode = "armed"; }
  deselect();
  hideHint();
}
function updateGhostAt(clientX, clientY) {
  if (!ghost) return;
  const p = pointerToGround(clientX, clientY);
  const overCanvas = document.elementFromPoint(clientX, clientY) === renderer.domElement;
  if (!p || !overCanvas) { ghost.visible = false; cellHi.visible = false; return; }
  const c = snap(p.x, p.z);
  ghostCell = c;
  ghost.position.set(c.x, TOP, c.z);
  ghost.visible = true;
  cellHi.position.set(c.x, TOP + 0.02, c.z); cellHi.visible = true;
  setGhostValid(c.inside);
}
function commitPlacing() {
  if (!ghost || !ghostValid || !ghostCell) return false;
  const g = BUILD[ghostType]();
  g.position.set(ghostCell.x, TOP, ghostCell.z);
  g.traverse(o => { if (o.isMesh) { o.castShadow = true; o.receiveShadow = true; } });
  scene.add(g);
  const rec = { id: ghostType, group: g, rot: 0 };
  g.userData.rec = rec;
  placed.push(rec);
  updateSummary();
  select(rec);
  return true;
}
function cancelPlacing() {
  if (ghost) { scene.remove(ghost); disposeTree(ghost); ghost = null; }
  ghostType = null; ghostCell = null;
  grid.visible = false; cellHi.visible = false;
  if (mode === "dragging") controls.enabled = true;
  mode = "idle";
}

/* ============================================================
   SELECTION
   ============================================================ */
function rootOf(obj) {
  let o = obj;
  while (o && !o.userData.rec) o = o.parent;
  return o;
}
function select(rec) {
  selected = rec;
  const bb = new T.Box3().setFromObject(rec.group);
  const size = new T.Vector3(); bb.getSize(size);
  const rad = Math.max(size.x, size.z) * 0.62 + 0.12;
  selRing.scale.setScalar(rad / 0.78);
  selRing.position.set(rec.group.position.x, TOP + 0.025, rec.group.position.z);
  selRing.visible = true;
  const el = document.getElementById("seltool");
  document.getElementById("sel-name").textContent = META[rec.id].name;
  el.classList.add("show");
  openDetails(rec.id);
}
function deselect() {
  selected = null; selRing.visible = false;
  document.getElementById("seltool").classList.remove("show");
  closeDetails();
}

/* ---- item details / purchase panel ---- */
let detailsId = null;
function openDetails(id) {
  const m = META[id];
  detailsId = id;
  document.getElementById("det-cat").textContent = PLANT_IDS.has(id) ? "Plant" : "Structure";
  document.getElementById("det-name").textContent = m.name;
  document.getElementById("det-price").textContent = fmt(m.price);
  document.getElementById("det-desc").textContent = m.desc;
  const th = document.getElementById("det-thumb");
  th.innerHTML = THUMBS[id] ? `<img src="${THUMBS[id]}" alt="${m.name}" />` : "";
  const arrow = `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M7 17 17 7"/><path d="M8 7h9v9"/></svg>`;
  document.getElementById("det-links").innerHTML = m.links.map(l =>
    `<a class="buy-link" href="${amazonURL(l.term)}" target="_blank" rel="noopener noreferrer"><span>${l.label}</span><span class="az">Amazon MX ${arrow}</span></a>`
  ).join("");
  document.getElementById("details").classList.add("open");
  document.getElementById("summary").classList.add("push");
}
function closeDetails() {
  detailsId = null;
  document.getElementById("details").classList.remove("open");
  document.getElementById("summary").classList.remove("push");
}
function selectAt(clientX, clientY) {
  const r = renderer.domElement.getBoundingClientRect();
  const nx = ((clientX - r.left) / r.width) * 2 - 1;
  const ny = -((clientY - r.top) / r.height) * 2 + 1;
  ray.setFromCamera({ x: nx, y: ny }, camera);
  const hits = ray.intersectObjects(placed.map(p => p.group), true);
  if (hits.length) { const root = rootOf(hits[0].object); if (root && root.userData.rec) { select(root.userData.rec); return; } }
  deselect();
}
function rotateSel(dir) { if (!selected) return; selected.group.rotation.y += dir * 45 * DEG; }
function deleteSel() {
  if (!selected) return;
  scene.remove(selected.group); disposeTree(selected.group);
  const i = placed.indexOf(selected); if (i >= 0) placed.splice(i, 1);
  deselect(); updateSummary();
}
function duplicateSel() {
  if (!selected) return;
  const src = selected;
  const g = BUILD[src.id]();
  g.rotation.y = src.group.rotation.y;
  let nx = src.group.position.x + 1, nz = src.group.position.z;
  if (nx > HALF - 0.5) { nx = src.group.position.x - 1; }
  if (nz > HALF - 0.5) nz = HALF - 0.5;
  const c = snap(nx, nz);
  g.position.set(c.x, TOP, c.z);
  g.traverse(o => { if (o.isMesh) { o.castShadow = true; o.receiveShadow = true; } });
  scene.add(g);
  const rec = { id: src.id, group: g, rot: 0 }; g.userData.rec = rec;
  placed.push(rec); updateSummary(); select(rec);
}

function disposeTree(obj) {
  obj.traverse(o => { if (o.isMesh) { o.geometry.dispose?.(); } });
}

/* ============================================================
   SUMMARY PANEL
   ============================================================ */
function updateSummary() {
  const counts = {};
  placed.forEach(p => counts[p.id] = (counts[p.id] || 0) + 1);
  const body = document.getElementById("sum-body");
  const total = placed.length;
  document.getElementById("sum-total").textContent = total + (total === 1 ? " item" : " items");
  const cost = placed.reduce((s, p) => s + META[p.id].price, 0);
  document.getElementById("cost-total").textContent = fmt(cost);
  if (total === 0) {
    body.innerHTML = '<div class="sum-empty">Nothing planted yet.<br />Drag items from the left onto the plot.</div>';
    return;
  }
  const order = Object.values(CATALOG).flat().map(i => i.id).filter(id => counts[id]);
  body.innerHTML = order.map(id => {
    const m = META[id];
    return `<div class="sum-row"><span class="sw" style="background:${m.sw}"></span><span class="nm">${m.name}</span><span class="ct">${counts[id]}</span></div>`;
  }).join("");
}

/* ============================================================
   INPUT WIRING
   ============================================================ */
const canvas = renderer.domElement;

// catalog cards begin a drag
function onCardDown(e, id, card) {
  e.preventDefault();
  try { card.setPointerCapture(e.pointerId); } catch (_) {}
  activePointer = e.pointerId;
  downPt = { x: e.clientX, y: e.clientY }; movedFar = false;
  startPlacing(id, true);
  updateGhostAt(e.clientX, e.clientY);
  card.classList.add("dragging");
  const move = ev => { if (Math.hypot(ev.clientX - downPt.x, ev.clientY - downPt.y) > 6) movedFar = true; updateGhostAt(ev.clientX, ev.clientY); };
  const up = ev => {
    card.removeEventListener("pointermove", move);
    card.removeEventListener("pointerup", up);
    card.classList.remove("dragging");
    const overCanvas = document.elementFromPoint(ev.clientX, ev.clientY) === canvas;
    if (overCanvas && ghostValid && ghost && ghost.visible) {
      commitPlacing();
      if (ev.shiftKey) { const t = ghostType; cancelPlacing(); startPlacing(t, false); }
      else cancelPlacing();
    } else if (!movedFar) {
      // treated as a tap: arm it so the next click on the plot drops it
      mode = "armed"; controls.enabled = true;
    } else {
      cancelPlacing();
    }
  };
  card.addEventListener("pointermove", move);
  card.addEventListener("pointerup", up);
}

// armed mode: ghost follows the cursor over the canvas
window.addEventListener("pointermove", e => { if (mode === "armed") updateGhostAt(e.clientX, e.clientY); });

// canvas: distinguish click (select / drop) from orbit drag
canvas.addEventListener("pointerdown", e => {
  if (mode === "dragging") return;
  downPt = { x: e.clientX, y: e.clientY }; movedFar = false;
});
canvas.addEventListener("pointermove", e => {
  if (downPt && Math.hypot(e.clientX - downPt.x, e.clientY - downPt.y) > 6) movedFar = true;
});
canvas.addEventListener("pointerup", e => {
  if (mode === "dragging") return;
  const wasClick = downPt && !movedFar;
  downPt = null;
  if (!wasClick) return;
  if (mode === "armed") {
    updateGhostAt(e.clientX, e.clientY);
    if (ghostValid && ghost && ghost.visible) {
      commitPlacing();
      if (e.shiftKey) { const t = ghostType; cancelPlacing(); startPlacing(t, false); updateGhostAt(e.clientX, e.clientY); }
      else cancelPlacing();
    }
    return;
  }
  selectAt(e.clientX, e.clientY);
});

// keyboard
window.addEventListener("keydown", e => {
  if (e.key === "Escape") { if (mode !== "idle") cancelPlacing(); else deselect(); }
  else if (selected && (e.key === "Delete" || e.key === "Backspace")) { e.preventDefault(); deleteSel(); }
  else if (selected && (e.key === "r" || e.key === "R")) rotateSel(e.shiftKey ? -1 : 1);
});

// selection toolbar buttons
document.getElementById("sel-rotl").onclick = () => rotateSel(-1);
document.getElementById("sel-rotr").onclick = () => rotateSel(1);
document.getElementById("sel-dup").onclick = duplicateSel;
document.getElementById("sel-del").onclick = deleteSel;
document.getElementById("det-close").onclick = deselect;

// top bar
document.getElementById("btn-reset").onclick = () => {
  controls.target.set(0, 0.4, 0);
  camera.position.copy(CAM0);
  controls.update();
};
document.getElementById("btn-clear").onclick = () => {
  if (!placed.length) return;
  placed.slice().forEach(p => { scene.remove(p.group); disposeTree(p.group); });
  placed.length = 0; deselect(); updateSummary();
};

// keep the camera target from wandering off the plot
controls.addEventListener("change", () => {
  controls.target.x = Math.max(-7, Math.min(7, controls.target.x));
  controls.target.z = Math.max(-7, Math.min(7, controls.target.z));
  controls.target.y = Math.max(0, Math.min(2, controls.target.y));
});

function hideHint() { document.getElementById("hint").classList.add("hide"); }

/* ============================================================
   CATALOG UI + THUMBNAILS
   ============================================================ */
function buildCatalog() {
  const wrap = document.getElementById("catalog");
  wrap.innerHTML = "";
  for (const [group, items] of Object.entries(CATALOG)) {
    const sec = document.createElement("div"); sec.className = "cat-group";
    const lbl = document.createElement("div"); lbl.className = "cat-label"; lbl.textContent = group;
    sec.appendChild(lbl);
    items.forEach(it => {
      const card = document.createElement("div"); card.className = "card"; card.dataset.id = it.id;
      card.innerHTML = `<div class="thumb"><span class="spin"></span></div>
        <div class="card-txt"><div class="nm">${it.name}</div><div class="row"><span class="nt">${it.note}</span><span class="price">${fmt(it.price)}</span></div></div>`;
      card.addEventListener("pointerdown", e => onCardDown(e, it.id, card));
      sec.appendChild(card);
    });
    wrap.appendChild(sec);
  }
}

function renderThumbnails() {
  const tR = new T.WebGLRenderer({ antialias: true, alpha: true, preserveDrawingBuffer: true });
  tR.setSize(150, 150); tR.setPixelRatio(2);
  tR.outputColorSpace = T.SRGBColorSpace; tR.toneMapping = T.ACESFilmicToneMapping; tR.toneMappingExposure = 1.1;
  const tS = new T.Scene();
  tS.add(new T.HemisphereLight(0xdfeeff, 0x9a7b52, 1.0));
  const d = new T.DirectionalLight(0xfff2d0, 2.0); d.position.set(3, 5, 4); tS.add(d);
  const tC = new T.PerspectiveCamera(38, 1, 0.1, 100);

  Object.values(CATALOG).flat().forEach(it => {
    const m = it.build();
    tS.add(m);
    const bb = new T.Box3().setFromObject(m);
    const c = new T.Vector3(), size = new T.Vector3();
    bb.getCenter(c); bb.getSize(size);
    const rad = Math.max(size.x, size.y, size.z);
    const dist = rad * 1.85 + 0.5;
    tC.position.set(c.x + dist * 0.75, c.y + dist * 0.62, c.z + dist * 0.95);
    tC.lookAt(c.x, c.y - size.y * 0.05, c.z);
    tR.render(tS, tC);
    const url = tR.domElement.toDataURL("image/png");
    THUMBS[it.id] = url;
    if (detailsId === it.id) { const dt = document.getElementById("det-thumb"); if (dt) dt.innerHTML = `<img src="${url}" alt="${it.name}" />`; }
    const thumb = document.querySelector(`.card[data-id="${it.id}"] .thumb`);
    if (thumb) thumb.innerHTML = `<img src="${url}" alt="${it.name}" />`;
    tS.remove(m); disposeTree(m);
  });
  tR.dispose();
}

/* ============================================================
   RENDER LOOP
   ============================================================ */
addEventListener("resize", () => {
  camera.aspect = innerWidth / innerHeight; camera.updateProjectionMatrix();
  renderer.setSize(innerWidth, innerHeight);
});
const t0 = performance.now();
function animate() {
  requestAnimationFrame(animate);
  const t = (performance.now() - t0) / 1000;
  controls.update();
  if (selRing.visible) { const p = 0.86 + Math.sin(t * 3) * 0.14; selRing.material.opacity = p; }
  if (cellHi.visible) cellHi.material.opacity = 0.4 + Math.sin(t * 5) * 0.12;
  renderer.render(scene, camera);
}

/* ============================================================
   INIT
   ============================================================ */
buildCatalog();
animate();
requestAnimationFrame(() => {
  renderThumbnails();
  updateSummary();
  setTimeout(() => document.getElementById("loader").classList.add("gone"), 350);
});
