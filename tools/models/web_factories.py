"""The web planner's models, ported by hand from docs/ui/web-planner/farm.js, part for part (PRD §6.4)."""
import math

from .primitives import Group, blob, box, cone, cyl, ico, sph, torus


# farm.js: makeTomato
def tomato(g, rand):
    g.P(cyl(0.045, 0.06, 0.14, 8), "soilDk", y=0.06)
    g.P(cyl(0.018, 0.022, 1.0, 6), "woodLt", x=0.09, y=0.52, rz=0.04)
    g.P(cyl(0.028, 0.04, 0.85, 6), "stem", y=0.45)
    clumps = [[0, 0.55, 0.24], [0.12, 0.72, 0.2], [-0.1, 0.78, 0.19], [0.03, 0.92, 0.16], [-0.14, 0.6, 0.17], [0.16, 0.62, 0.16]]
    for i, c in enumerate(clumps):
        g.P(ico(c[2]), "leafLt" if i % 2 else "leaf", x=c[0], y=c[1], z=(i % 3 - 1) * 0.1)
    toms = [[0.14, 0.58, 0.1], [-0.12, 0.66, -0.08], [0.05, 0.5, 0.14], [-0.02, 0.82, 0.07], [0.1, 0.86, -0.1]]
    for t in toms:
        g.P(sph(0.062, 10), "tomato", x=t[0], y=t[1], z=t[2])


# farm.js: makeLettuce
def lettuce(g, rand):
    g.P(cyl(0.28, 0.32, 0.06, 12), "soilDk", y=0.03)
    outer = [[0.16, 0], [-0.16, 0.05], [0, 0.17], [0.05, -0.17], [-0.13, -0.11], [0.13, 0.12]]
    for i, o in enumerate(outer):
        g.P(ico(0.17), "lettuce", x=o[0], y=0.11, z=o[1], sy=0.6, ry=i)
    g.P(ico(0.13), "lettuceIn", y=0.15, sy=0.7)


# farm.js: makeGrapeVine
def grape(g, rand):
    for x in (-0.55, 0.55):
        g.P(box(0.06, 1.4, 0.06), "woodDk", x=x, y=0.7)
    g.P(box(1.24, 0.06, 0.06), "woodDk", y=1.32)
    g.P(box(1.24, 0.05, 0.05), "wood", y=0.85)
    for i in range(-1, 2):
        g.P(box(0.045, 1.0, 0.045), "wood", x=i * 0.36, y=0.75)
    g.P(cyl(0.04, 0.05, 1.2, 6), "vine", x=-0.5, y=0.6, rz=-0.05)
    blob(g, rand, "leafDk", 0, 1.0, 0, 0.15, 10, 0.55)
    blob(g, rand, "leaf", 0.1, 0.75, 0.02, 0.14, 6, 0.5)

    def cluster_at(x, y):
        for r in range(4):
            c = 4 - r
            for i in range(c):
                g.P(sph(0.05, 8), "grape", x=x + (i - (c - 1) / 2) * 0.075, y=y - r * 0.07, z=0.12)

    cluster_at(-0.28, 0.7)
    cluster_at(0.3, 0.62)


# farm.js: makeCorn
def corn(g, rand):
    def stalk(x, z, h, lean):
        g.P(cyl(0.035, 0.05, h, 6), "cornStalk", x=x, z=z, y=h / 2, rz=lean)
        for i in range(4):
            a = i * 1.7
            g.P(box(0.5, 0.02, 0.14), "cornLeaf", x=x + math.cos(a) * 0.12, z=z + math.sin(a) * 0.12, y=0.35 + i * 0.28, ry=a, rz=0.5 + rand() * 0.3)
        g.P(cone(0.06, 0.28, 6), "cornLeaf", x=x, z=z, y=h + 0.05)
        g.P(cyl(0.06, 0.05, 0.2, 8), "cob", x=x + 0.1, z=z, y=h * 0.62, rz=0.3)

    stalk(-0.22, -0.1, 1.5, 0.04)
    stalk(0.18, 0.14, 1.65, -0.05)
    stalk(0.02, -0.22, 1.4, 0.02)


# farm.js: makePumpkin
def pumpkin(g, rand):
    g.P(cyl(0.5, 0.55, 0.05, 14), "soilDk", y=0.025)
    for i in range(7):
        a = i * 0.9
        g.P(ico(0.16), "leaf" if i % 2 else "leafDk", x=math.cos(a) * 0.34, z=math.sin(a) * 0.34, y=0.09, sy=0.4)

    def pk(x, z, r):
        g.P(sph(r, 12), "pumpkin", x=x, z=z, y=r * 0.72 + 0.05, sy=0.72)
        g.P(sph(r * 0.72, 12), "pumpkinDk", x=x, z=z, y=r * 0.72 + 0.05, sy=0.74, sx=1.02)
        g.P(cyl(0.03, 0.04, 0.1, 6), "vine", x=x, z=z, y=r * 1.4 + 0.05)

    pk(-0.18, 0.06, 0.22)
    pk(0.2, -0.12, 0.2)
    pk(0.05, 0.24, 0.16)


# farm.js: makeHerbSpiral
def herbspiral(g, rand):
    g.P(cyl(0.6, 0.64, 0.06, 20), "soil", y=0.03)
    n = 22
    for i in range(n):
        t = i / n
        a = t * math.pi * 4
        rad = 0.56 - t * 0.42
        h = 0.1 + t * 0.34
        g.P(box(0.11, h, 0.11), "stone" if i % 2 else "stoneDk", x=math.cos(a) * rad, z=math.sin(a) * rad, y=h / 2 + 0.05, ry=a)
    g.P(cone(0.07, 0.3, 6), "rosemary", x=-0.05, y=0.4, z=-0.05)
    g.P(cone(0.055, 0.24, 6), "rosemary", x=0.08, y=0.36, z=0.02)
    blob(g, rand, "basil", 0.22, 0.22, 0.12, 0.08, 5, 0.14)
    blob(g, rand, "thyme", -0.2, 0.18, 0.24, 0.06, 6, 0.16)
    g.P(sph(0.04, 6), "bloom", x=-0.24, y=0.24, z=0.2)
    g.P(sph(0.035, 6), "bloom", x=0.28, y=0.26, z=0.05)


# farm.js: makeCompost
def compost(g, rand):
    s, h, t = 0.82, 0.62, 0.06
    for side in range(4):
        horiz = side < 2
        for r in range(3):
            yy = 0.12 + r * 0.2
            if horiz:
                g.P(box(s, 0.14, t), "wood", z=(-1 if side == 0 else 1) * (s / 2 - t / 2), y=yy)
            else:
                g.P(box(t, 0.14, s), "wood", x=(-1 if side == 2 else 1) * (s / 2 - t / 2), y=yy)
    for c in [[-1, -1], [1, -1], [-1, 1], [1, 1]]:
        g.P(box(0.08, h, 0.08), "woodDk", x=c[0] * (s / 2 - 0.04), z=c[1] * (s / 2 - 0.04), y=h / 2)
    g.P(box(s - 0.12, 0.16, s - 0.12), "compost", y=0.34)
    blob(g, rand, "compostBits", 0, 0.42, 0, 0.05, 6, 0.28)
    g.P(ico(0.06), "leafLt", x=0.1, y=0.44, z=-0.08)


# farm.js: makeCoop
def coop(g, rand):
    for c in [[-0.5, -0.4], [0.5, -0.4], [-0.5, 0.4], [0.5, 0.4]]:
        g.P(box(0.07, 0.34, 0.07), "woodDk", x=c[0], z=c[1], y=0.17)
    g.P(box(1.15, 0.62, 0.92), "plank", y=0.66)
    g.P(box(1.28, 0.09, 1.05), "woodDk", y=0.98)
    g.P(cyl(0, 0.001, 1.1, 4), "roofRed", y=1.2, sx=0)
    roof = box(0.72, 0.07, 1.06)
    g.P(roof, "roofRed", x=-0.32, y=1.14, rz=0.86)
    g.P(roof, "roofRed", x=0.32, y=1.14, rz=-0.86)
    g.P(box(0.3, 0.4, 0.04), "door", z=0.47, y=0.6)
    g.P(cyl(0.11, 0.11, 0.05, 10), "dark", x=0.34, z=0.47, y=0.78, rx=math.pi / 2)
    g.P(box(0.28, 0.03, 0.7), "wood", z=0.68, y=0.24, rx=-0.5)
    for i in range(4):
        g.P(box(0.28, 0.03, 0.03), "woodDk", z=0.5 + i * 0.16, y=0.36 - i * 0.09)
    ch = Group(g, position=(-0.15, 0.34, 0.6), rotation=(0.0, -0.5, 0.0))
    ch.P(ico(0.1), "white", y=0.1)
    ch.P(sph(0.055, 8), "white", y=0.2, z=0.05)
    ch.P(cone(0.03, 0.06, 6), "cob", y=0.2, z=0.13, rx=math.pi / 2)
    ch.P(box(0.04, 0.05, 0.03), "tomato", y=0.27, z=0.03)


# farm.js: makeRaisedBed
def bed(g, rand):
    w, d, h, t = 1.8, 1.0, 0.32, 0.08
    g.P(box(w, h, t), "wood", z=-d / 2, y=h / 2)
    g.P(box(w, h, t), "wood", z=d / 2, y=h / 2)
    g.P(box(t, h, d), "wood", x=-w / 2, y=h / 2)
    g.P(box(t, h, d), "wood", x=w / 2, y=h / 2)
    for c in [[-1, -1], [1, -1], [-1, 1], [1, 1]]:
        g.P(box(0.11, h + 0.06, 0.11), "woodDk", x=c[0] * (w / 2 - 0.05), z=c[1] * (d / 2 - 0.05), y=(h + 0.06) / 2)
    g.P(box(w - 0.14, 0.12, d - 0.14), "soil", y=h - 0.08)
    for r in range(3):
        for c in range(5):
            g.P(cone(0.03, 0.14, 5), "leafLt", x=-0.6 + c * 0.3, z=-0.28 + r * 0.28, y=h + 0.03)


# farm.js: makeGreenhouse
def greenhouse(g, rand):
    w, d, wall_h = 1.5, 1.8, 1.1
    g.P(box(w + 0.12, 0.1, d + 0.12), "woodDk", y=0.05)
    g.P(box(w, wall_h, d), "glass", y=0.05 + wall_h / 2)
    rp = box(w * 0.62, 0.04, d + 0.04)
    g.P(rp, "glass", x=-w * 0.26, y=0.05 + wall_h + 0.22, rz=0.7)
    g.P(rp, "glass", x=w * 0.26, y=0.05 + wall_h + 0.22, rz=-0.7)
    g.P(box(0.05, 0.05, d + 0.04), "white", y=0.05 + wall_h + 0.42)
    fr = 0.05
    for c in [[-1, -1], [1, -1], [-1, 1], [1, 1]]:
        g.P(box(fr, wall_h, fr), "white", x=c[0] * w / 2, z=c[1] * d / 2, y=0.05 + wall_h / 2)
    for c in [[0, -d / 2], [0, d / 2]]:
        g.P(box(w, fr, fr), "white", x=c[0], z=c[1], y=0.05 + wall_h)
    for c in [[-w / 2, 0], [w / 2, 0]]:
        g.P(box(fr, fr, d), "white", x=c[0], z=c[1], y=0.05 + wall_h)
    g.P(box(0.42, 0.9, 0.04), "white", z=d / 2 + 0.01, y=0.5)
    g.P(box(0.34, 0.82, 0.02), "glass", z=d / 2 + 0.03, y=0.5)
    blob(g, rand, "leaf", 0, 0.3, -0.4, 0.12, 5, 0.3)


# farm.js: makeShed
def shed(g, rand):
    w, d, wall_h = 1.5, 1.3, 1.15
    g.P(box(w, wall_h, d), "plank", y=wall_h / 2)
    for i in range(1, 5):
        g.P(box(w + 0.01, 0.02, 0.02), "woodDk", z=d / 2 + 0.005, y=i * 0.22)
    g.P(box(w + 0.2, 0.1, d + 0.2), "woodDk", y=wall_h + 0.03)
    rp = box(w * 0.66, 0.08, d + 0.24)
    g.P(rp, "roofGray", x=-w * 0.27, y=wall_h + 0.26, rz=0.78)
    g.P(rp, "roofGray", x=w * 0.27, y=wall_h + 0.26, rz=-0.78)
    g.P(cone(0.5, 0.42, 3), "plank", y=wall_h + 0.21, z=d / 2, ry=math.pi / 2, sx=1.5)
    g.P(cone(0.5, 0.42, 3), "plank", y=wall_h + 0.21, z=-d / 2, ry=math.pi / 2, sx=1.5)
    g.P(box(0.44, 0.85, 0.04), "door", z=d / 2 + 0.01, x=-0.28, y=0.43)
    g.P(cyl(0.03, 0.03, 0.06, 8), "metal", z=d / 2 + 0.05, x=-0.1, y=0.43, rx=math.pi / 2)
    g.P(box(0.34, 0.34, 0.04), "white", z=d / 2 + 0.01, x=0.34, y=0.62)
    g.P(box(0.28, 0.28, 0.02), "glass", z=d / 2 + 0.03, x=0.34, y=0.62)


# farm.js: makeRainBarrel
def barrel(g, rand):
    g.P(cyl(0.36, 0.4, 0.92, 18), "barrel", y=0.46)
    for y in (0.14, 0.46, 0.78):
        g.P(torus(0.4, 0.028, 18), "metalDk", y=y, rx=math.pi / 2)
    g.P(cyl(0.34, 0.34, 0.05, 18), "metalDk", y=0.93)
    g.P(cyl(0.05, 0.05, 0.14, 8), "metal", z=0.4, y=0.18, rx=math.pi / 2)
    g.P(cyl(0.03, 0.03, 0.08, 6), "metal", z=0.47, y=0.13)
    g.P(cyl(0.33, 0.33, 0.02, 18), "water", y=0.95)


# farm.js: makeBeehive
def beehive(g, rand):
    for c in [[-0.28, -0.28], [0.28, -0.28], [-0.28, 0.28], [0.28, 0.28]]:
        g.P(box(0.06, 0.18, 0.06), "woodDk", x=c[0], z=c[1], y=0.09)
    g.P(box(0.72, 0.06, 0.72), "wood", y=0.2)
    y = 0.23
    for color in ("white", "woodLt", "white"):
        g.P(box(0.64, 0.26, 0.64), color, y=y + 0.13)
        y += 0.26
    g.P(box(0.5, 0.03, 0.18), "woodLt", z=0.4, y=0.24)
    g.P(box(0.4, 0.05, 0.03), "beeDk", z=0.33, y=0.28)
    g.P(box(0.72, 0.1, 0.72), "woodDk", y=y + 0.05)
    g.P(box(0.6, 0.06, 0.6), "roofRed", y=y + 0.13)


# farm.js: makeFence
def fence(g, rand):
    w = 1.9
    for s in (-1, 1):
        g.P(box(0.1, 0.9, 0.1), "woodDk", x=s * (w / 2 - 0.05), y=0.45)
    g.P(box(w - 0.1, 0.08, 0.05), "wood", y=0.62)
    g.P(box(w - 0.1, 0.08, 0.05), "wood", y=0.28)
    pickets = 9
    for i in range(pickets):
        x = -w / 2 + 0.16 + i * ((w - 0.32) / (pickets - 1))
        g.P(box(0.09, 0.78, 0.035), "plank", x=x, y=0.42)
        g.P(cone(0.075, 0.12, 4), "plank", x=x, y=0.87, ry=math.pi / 4)


FACTORIES = {
    "tomato": tomato,
    "lettuce": lettuce,
    "grape": grape,
    "corn": corn,
    "pumpkin": pumpkin,
    "herbspiral": herbspiral,
    "compost": compost,
    "coop": coop,
    "bed": bed,
    "greenhouse": greenhouse,
    "shed": shed,
    "barrel": barrel,
    "beehive": beehive,
    "fence": fence,
}
