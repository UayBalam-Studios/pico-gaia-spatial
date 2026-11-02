"""The six models the web planner doesn't have, in its style (PRD §6.4)."""
import math

from .primitives import blob, box, cyl, ico, sph, torus


def fruittree(g, rand):
    g.P(cyl(0.45, 0.50, 0.05, 12), "soilDk", y=0.025)
    g.P(cyl(0.09, 0.12, 1.3, 7), "woodDk", y=0.65)
    g.P(ico(0.9), "leafDk", y=2.0)
    g.P(ico(0.75), "leaf", x=0.55, y=1.75, z=0.3)
    g.P(ico(0.7), "leaf", x=-0.5, y=1.8, z=-0.35)
    blob(g, rand, "leafLt", 0, 2.2, 0, 0.3, 8, 0.6)
    for _ in range(10):
        a = 2 * math.pi * rand()
        e = 0.6 * rand() - 0.2
        g.P(sph(0.07, 8), "fruit", x=0.95 * math.cos(e) * math.cos(a), y=1.9 + 0.95 * math.sin(e), z=0.95 * math.cos(e) * math.sin(a))


def berry(g, rand):
    g.P(cyl(0.42, 0.46, 0.05, 12), "soilDk", y=0.025)
    for k in range(5):
        a = 2 * math.pi * k / 5
        g.P(cyl(0.02, 0.03, 0.9, 5), "vine", x=0.15 * math.cos(a), y=0.45, z=0.15 * math.sin(a), rx=0.2 * math.sin(a), rz=-0.2 * math.cos(a))
    blob(g, rand, "leafDk", 0, 0.75, 0, 0.16, 12, 0.38)
    blob(g, rand, "leaf", 0, 0.9, 0, 0.12, 8, 0.25)
    for _ in range(18):
        a = 2 * math.pi * rand()
        e = rand() - 0.3
        g.P(sph(0.035, 6), "berry", x=0.4 * math.cos(e) * math.cos(a), y=0.8 + 0.4 * math.sin(e), z=0.4 * math.cos(e) * math.sin(a))


def tank(g, rand):
    g.P(box(1.2, 0.05, 1.2), "stone", y=0.025)
    g.P(cyl(0.55, 0.55, 1.25, 20), "tankBlack", y=0.675)
    g.P(sph(0.55, 20), "tankBlack", y=1.30, sy=0.25)
    g.P(cyl(0.2, 0.2, 0.06, 16), "tankBlack", y=1.42)
    for y in (0.40, 0.75, 1.10):
        g.P(torus(0.555, 0.02, 20), "metalDk", y=y, rx=math.pi / 2)
    g.P(cyl(0.04, 0.04, 0.15, 8), "metal", z=0.6, y=0.15, rx=math.pi / 2)


def solar(g, rand):
    for x in (-0.9, 0.9):
        g.P(box(0.06, 0.48, 0.06), "metal", x=x, y=0.48 / 2, z=0.45)
        g.P(box(0.06, 1.0, 0.06), "metal", x=x, y=1.0 / 2, z=-0.45)
    g.P(box(2.04, 0.03, 1.19), "metal", y=0.75, rx=0.52)
    g.P(box(2.0, 0.04, 1.15), "panelBlue", y=0.75, rx=0.52)


def path(g, rand):
    g.P(box(1.0, 0.02, 0.6), "gravel", y=0.01)
    g.P(box(0.28, 0.05, 0.5), "stone", x=-0.33, y=0.035, ry=-0.05)
    g.P(box(0.28, 0.05, 0.5), "stoneDk", x=0.0, y=0.035, ry=0.04)
    g.P(box(0.28, 0.05, 0.5), "stone", x=0.33, y=0.035, ry=-0.03)


def hutch(g, rand):
    for sx in (-1, 1):
        for sz in (-1, 1):
            g.P(box(0.06, 0.45, 0.06), "woodDk", x=sx * 0.55, y=0.225, z=sz * 0.3)
    g.P(box(1.2, 0.5, 0.7), "plank", y=0.70)
    g.P(box(0.7, 0.4, 0.02), "wire", x=0.2, y=0.70, z=0.36)
    g.P(box(0.35, 0.4, 0.03), "door", x=-0.35, y=0.70, z=0.36)
    g.P(box(1.32, 0.07, 0.84), "roofRed", y=0.985)


FACTORIES = {
    "fruittree": fruittree,
    "berry": berry,
    "tank": tank,
    "solar": solar,
    "path": path,
    "hutch": hutch,
}
