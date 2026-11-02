"""Geometry the way three.js builds it, and the parts and groups farm.js makes from it (PRD §6.4)."""
import math
from dataclasses import dataclass


@dataclass
class Geometry:
    positions: list  # (x, y, z)
    triangles: list  # (a, b, c), counterclockwise seen from the front


def box(w, h, d):
    """BoxGeometry(w, h, d) with one segment per side."""
    positions, triangles = [], []

    def plane(u, v, w_axis, udir, vdir, width, height, depth):
        start = len(positions)
        for iy in range(2):
            y = iy * height - height / 2
            for ix in range(2):
                x = ix * width - width / 2
                vector = [0.0, 0.0, 0.0]
                vector[u] = x * udir
                vector[v] = y * vdir
                vector[w_axis] = depth / 2
                positions.append(tuple(vector))
        a, b, c, d_ = start, start + 2, start + 3, start + 1
        triangles.append((a, b, d_))
        triangles.append((b, c, d_))

    X, Y, Z = 0, 1, 2
    plane(Z, Y, X, -1, -1, d, h, w)
    plane(Z, Y, X, 1, -1, d, h, -w)
    plane(X, Z, Y, 1, 1, w, d, h)
    plane(X, Z, Y, 1, -1, w, d, -h)
    plane(X, Y, Z, 1, -1, w, h, d)
    plane(X, Y, Z, -1, -1, w, h, -d)
    return Geometry(positions, triangles)


def cyl(rt, rb, h, s=14):
    """CylinderGeometry(rt, rb, h, s) with one height segment and caps."""
    positions, triangles = [], []
    half = h / 2
    grid = []
    for y in range(2):
        radius = y * (rb - rt) + rt
        row = []
        for x in range(s + 1):
            theta = x / s * 2 * math.pi
            row.append(len(positions))
            positions.append((radius * math.sin(theta), -y * h + half, radius * math.cos(theta)))
        grid.append(row)
    for x in range(s):
        a, b, c, d = grid[0][x], grid[1][x], grid[1][x + 1], grid[0][x + 1]
        if rt > 0:
            triangles.append((a, b, d))
        if rb > 0:
            triangles.append((b, c, d))

    def cap(top):
        sign = 1 if top else -1
        radius = rt if top else rb
        center_start = len(positions)
        for _ in range(s):
            positions.append((0.0, half * sign, 0.0))
        center_end = len(positions)
        for x in range(s + 1):
            theta = x / s * 2 * math.pi
            positions.append((radius * math.sin(theta), half * sign, radius * math.cos(theta)))
        for x in range(s):
            c = center_start + x
            i = center_end + x
            triangles.append((i, i + 1, c) if top else (i + 1, i, c))

    if rt > 0:
        cap(True)
    if rb > 0:
        cap(False)
    return Geometry(positions, triangles)


def cone(r, h, s=12):
    """ConeGeometry(r, h, s): a cylinder with top radius 0."""
    return cyl(0, r, h, s)


def sph(r, s=12):
    """SphereGeometry(r, s, max(6, s - 2))."""
    rows = max(6, s - 2)
    positions, triangles = [], []
    grid = []
    for iy in range(rows + 1):
        theta = iy / rows * math.pi
        row = []
        for ix in range(s + 1):
            phi = ix / s * 2 * math.pi
            row.append(len(positions))
            positions.append((-r * math.cos(phi) * math.sin(theta), r * math.cos(theta), r * math.sin(phi) * math.sin(theta)))
        grid.append(row)
    for iy in range(rows):
        for ix in range(s):
            a, b, c, d = grid[iy][ix + 1], grid[iy][ix], grid[iy + 1][ix], grid[iy + 1][ix + 1]
            if iy != 0:
                triangles.append((a, b, d))
            if iy != rows - 1:
                triangles.append((b, c, d))
    return Geometry(positions, triangles)


_T = (1 + math.sqrt(5)) / 2
_ICO_VERTICES = [
    (-1, _T, 0), (1, _T, 0), (-1, -_T, 0), (1, -_T, 0), (0, -1, _T), (0, 1, _T),
    (0, -1, -_T), (0, 1, -_T), (_T, 0, -1), (_T, 0, 1), (-_T, 0, -1), (-_T, 0, 1),
]
_ICO_FACES = [
    (0, 11, 5), (0, 5, 1), (0, 1, 7), (0, 7, 10), (0, 10, 11), (1, 5, 9), (5, 11, 4), (11, 10, 2), (10, 7, 6), (7, 1, 8),
    (3, 9, 4), (3, 4, 2), (3, 2, 6), (3, 6, 8), (3, 8, 9), (4, 9, 5), (2, 4, 11), (6, 2, 10), (8, 6, 7), (9, 8, 1),
]


def ico(r):
    """IcosahedronGeometry(r, 0)."""
    length = math.sqrt(1 + _T * _T)
    return Geometry([tuple(c / length * r for c in v) for v in _ICO_VERTICES], list(_ICO_FACES))


def torus(r, tube, s=18):
    """TorusGeometry(r, tube, 8, s)."""
    radial = 8
    positions, triangles = [], []
    for j in range(radial + 1):
        for i in range(s + 1):
            u = i / s * 2 * math.pi
            v = j / radial * 2 * math.pi
            positions.append(((r + tube * math.cos(v)) * math.cos(u), (r + tube * math.cos(v)) * math.sin(u), tube * math.sin(v)))
    for j in range(1, radial + 1):
        for i in range(1, s + 1):
            a = (s + 1) * j + i - 1
            b = (s + 1) * (j - 1) + i - 1
            c = (s + 1) * (j - 1) + i
            d = (s + 1) * j + i
            triangles.append((a, b, d))
            triangles.append((b, c, d))
    return Geometry(positions, triangles)


def transform(point, position, rotation, scale):
    """Scale, then Euler XYZ rotation (Z first, as three.js composes it), then position."""
    x, y, z = point[0] * scale[0], point[1] * scale[1], point[2] * scale[2]
    rx, ry, rz = rotation
    x, y = x * math.cos(rz) - y * math.sin(rz), x * math.sin(rz) + y * math.cos(rz)
    x, z = x * math.cos(ry) + z * math.sin(ry), -x * math.sin(ry) + z * math.cos(ry)
    y, z = y * math.cos(rx) - z * math.sin(rx), y * math.sin(rx) + z * math.cos(rx)
    return (x + position[0], y + position[1], z + position[2])


class Group:
    """farm.js's `G`, and `P` adding a part to it. Triangles come out flat: three world-space points and a color name."""

    def __init__(self, parent=None, position=(0.0, 0.0, 0.0), rotation=(0.0, 0.0, 0.0)):
        self.parent = parent
        self.position = position
        self.rotation = rotation
        self.triangles = parent.triangles if parent else []

    def P(self, geometry, color, x=0.0, y=0.0, z=0.0, rx=0.0, ry=0.0, rz=0.0, s=1.0, sx=None, sy=None, sz=None):
        scale = (s if sx is None else sx, s if sy is None else sy, s if sz is None else sz)
        # A part with any zero scale draws nothing (the coop's "hidden" cone).
        if 0 in scale:
            return
        points = [self._to_world(transform(p, (x, y, z), (rx, ry, rz), scale)) for p in geometry.positions]
        for a, b, c in geometry.triangles:
            self.triangles.append((points[a], points[b], points[c], color))

    def _to_world(self, point):
        point = transform(point, self.position, self.rotation, (1.0, 1.0, 1.0))
        return self.parent._to_world(point) if self.parent else point


def blob(group, rand, color, cx, cy, cz, r, n, spread):
    """farm.js's `blob`: a cluster of small icosahedra, calling the generator in its order."""
    for i in range(n):
        a = (i / n) * math.pi * 2 + i
        rr = spread * (0.4 + rand() * 0.6)
        geometry = ico(r * (0.75 + rand() * 0.5))
        y = cy + (rand() - 0.4) * spread
        group.P(geometry, color, x=cx + math.cos(a) * rr, y=y, z=cz + math.sin(a) * rr)


def mulberry32(seed):
    """The seeded stand-in for `Math.random()` (TECH-11)."""
    state = [seed & 0xFFFFFFFF]

    def imul(a, b):
        return (a * b) & 0xFFFFFFFF

    def next_value():
        state[0] = (state[0] + 0x6D2B79F5) & 0xFFFFFFFF
        t = state[0]
        t = imul(t ^ (t >> 15), t | 1)
        t = (t ^ ((t + imul(t ^ (t >> 7), t | 61)) & 0xFFFFFFFF)) & 0xFFFFFFFF
        return ((t ^ (t >> 14)) & 0xFFFFFFFF) / 4294967296

    return next_value
