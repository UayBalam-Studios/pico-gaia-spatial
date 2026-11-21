#!/usr/bin/env python3
"""Draws Gaia's layered app icon: a small green world at sunrise ("Gaia" is the Earth) with a homestead on its rim
(pines, an apple tree, a fence, a red barn, a water tank, sunflowers), raised beds, contour rows, a pond and a forest
on its face, and broad leaves growing in front of it.

PICO OS 6 wants a layered icon (spatial-design_foundation_icon_app-icon-and-layered-design.md): a background and one
or two foreground layers, 1024 px each, which the launcher lifts apart along Z on hover, plus a flat 1:1 icon for the
Developer Console. Here the sky and the sun are the background, the world is the second layer and the leaves are the
third. Foreground layers keep hard outer edges (no semi-transparent pixels) and add no shadows or highlights, since the
system adds its own. The output is deterministic.

With --launcher <res>, the flat icon also becomes the app's launcher icon, <res>/mipmap-xxxhdpi/ic_spatial_launcher.png,
byte for byte the same as icon_store.png. Gaia ships that flat PNG and no layered icon (2026-11-21): the layered one
needs SDF files whose format isn't documented, and on the headset PICO's icon service, which builds launcher icons at
install, gives up without a network."""
import argparse
import io
import math
import os
import sys
import tempfile

from PIL import Image, ImageChops, ImageDraw

SIZE = 1024
SS = 4  # everything is drawn at 4× and box-filtered down
CENTER = SIZE / 2
SAFE_RADIUS = 440  # every foreground pixel stays this close to the center, inside the 512 px inscribed circle
LAYER_MAX_BYTES = 4 * 1024 * 1024
STORE_MAX_BYTES = 2 * 1024 * 1024
STORE_MIN_PX = 380
MIN_BG_CHANNEL = 40  # PICO: no pure or deep black behind the layers
ALPHA_CUT = 128  # a foreground pixel at least half covered becomes opaque, the rest transparent
OPAQUE = 255
CLEAR = (0, 0, 0, 0)

FILES = ("icon_bg.png", "icon_fg2.png", "icon_fg3.png", "icon_store.png")
LAUNCHER = os.path.join("mipmap-xxxhdpi", "ic_spatial_launcher.png")  # under the app's res, the manifest's android:icon
MIN_FG_SHARE = {"icon_fg2.png": 0.12, "icon_fg3.png": 0.03}
STORE_EDGE_TOL = 8  # the store icon's antialiased edges may differ from the hard layers' composite by more than this
STORE_EDGE_SHARE = 0.02  # on at most this share of its pixels

# The sky (background): a dawn gradient, the sun with its glow, two clouds.
SKY = ((0.00, (58, 138, 188)), (0.40, (132, 196, 214)), (0.70, (244, 228, 186)), (1.00, (250, 208, 152)))
SUN = (742, 246)
SUN_R = 76
SUN_COLOR = (255, 211, 107)  # #FFD36B, the checklist amber
GLOW_R = 300
GLOW_COLOR = (255, 247, 224)
GLOW_STRENGTH = 0.85
GLOW_STEPS = 120
CLOUD_COLOR = (255, 251, 242)
BIRD_COLOR = (52, 86, 108)
BIRDS = ((566, 132, 17), (612, 160, 12))  # center, half-span
BIRD_WIDTH = 3.5
CLOUDS = (  # a flat pill (x0, y0, x1, y1) with round puffs (cx, cy, r) on it
    ((138, 334, 300, 370), ((186, 334, 32), (234, 318, 46), (276, 340, 26))),
    ((792, 662, 900, 688), ((822, 664, 22), (858, 654, 30), (884, 670, 16))),
)

# The world (second layer): an orthographic globe seen from a little above, so its top is a meadow plateau.
WORLD_C = (512, 610)
WORLD_R = 250
TILT = 20  # degrees the north pole leans toward the viewer
MEADOW_CAP = (146, 199, 88)
MEADOW = (111, 176, 74)  # #6FB04A
FOREST = (52, 102, 50)
FOREST_TOP = (74, 134, 60)
SOIL = (139, 94, 58)
ROW_GREEN = (84, 142, 52)
HEDGE = (58, 112, 52)
EDGING = (169, 118, 74)  # #A9764A, the beds' edging
BED_SOIL = (104, 70, 44)
PLANT = (185, 226, 127)  # #B9E27F, the accent
PATH = (228, 210, 162)
WATER = (63, 134, 176)  # #3F86B0
WATER_LIGHT = (128, 188, 216)
CAP_FROM = 30  # latitude where the plateau starts
FIELD_FROM = 2
FIELD_ROWS = 7
FIELD_WEST = -26  # longitude of the hedge; rows to its east, meadow and pond to its west
FIELD_EAST = 88
POND = (14, -56, 9, 21)  # latitude, longitude, half-height, half-width in degrees
BEDS = ((38, 47, -52, -34), (38, 47, -24, -6), (38, 47, 4, 22))  # lat0, lat1, lon0, lon1
BED_RIM_DEG = 1.6
PATH_LON = 34
PATH_HALF_DEG = 3.2
SCALLOP_R = 17
SCALLOP_STEP = 9

# Rim objects stand on the world's outline: theta in degrees from the top, clockwise; local u along the rim, v up.
BARN_RED = (184, 58, 42)
BARN_ROOF = (110, 42, 32)
TRIM = (244, 246, 241)
TANK = (150, 178, 188)
TANK_BAND = (104, 136, 150)
TRUNK = (107, 74, 47)
CANOPY_DARK = (70, 126, 48)
CANOPY = (104, 162, 64)
APPLE = (226, 84, 58)  # #E2543A
PINE = (44, 94, 54)
PINE_LIGHT = (60, 114, 62)
BUSH = (86, 146, 60)
FENCE = (185, 138, 88)  # #B98A58
STEM = (77, 133, 49)
PETAL = (255, 196, 58)
FLOWER_HEART = (122, 78, 40)
SINK = -24  # rim objects reach this far below the outline, where the world covers them

PINES = ((-67, 0.78), (-56, 1.0))
BUSHES = ((-42, 1.0), (45, 1.1))
TREE_THETA = -26
FENCE_FROM, FENCE_TO, FENCE_STEP = -14, 4, 4.5
BARN_THETA = 15
TANK_THETA = 33
SUNFLOWERS = ((53, 84), (61, 70), (69, 58))  # theta, height

# The leaves (third layer): broad leaves cradling the world from below, and a seedling between them.
LEAF_BASE = (512, 896)
LEAVES = (  # angle from straight up, length, width, bend (+ bows toward the leaf's right), color, rib color, veins
    (-58, 300, 116, -0.05, (104, 170, 62), (196, 232, 140), 5),
    (60, 290, 112, 0.05, (122, 186, 74), (206, 238, 156), 5),
)
RIB_WIDTH = 6
VEIN_WIDTH = 3.5
VEIN_FROM, VEIN_TO = 0.22, 0.74
VEIN_REACH = 0.62  # of the half-width at the vein's end
VEIN_RUN = 0.09  # of the length, from the rib toward the tip
SEEDLING_STEM = ((512, 896), (512, 812))
SEEDLING_LEAVES = ((-62, 56, 30), (58, 62, 32))  # angle, length, width, from the stem's top
SEEDLING = (185, 226, 127)  # #B9E27F, the accent
LEAF_STEPS = 64
LEAF_SWELL = 0.75  # under 1 moves a leaf's widest point toward its base
LEAF_FULL = 0.8  # under 1 rounds a leaf's sides out toward its tip

PREVIEW_PX = 512
CHECKER_PX = 32
CHECKER = ((214, 214, 214), (244, 244, 244))
PREVIEW_BACKDROP = (128, 128, 128)
LAUNCHER_BACKDROP = (36, 40, 44)
SIZES = (256, 128, 64)
HOVER_SHIFT = ((0, 0), (10, -6), (22, -14))  # bg, fg2, fg3 offsets in px, a stand-in for the launcher's lift
HOVER_SCALE = (1.0, 1.02, 1.05)


def opaque(color):
    return tuple(color) + (OPAQUE,)


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


class Pen:
    """Draws in icon pixels onto an SS× image."""

    def __init__(self, image):
        self.draw = ImageDraw.Draw(image)

    @staticmethod
    def _s(point):
        return (point[0] * SS, point[1] * SS)

    def polygon(self, points, color):
        self.draw.polygon([self._s(p) for p in points], fill=opaque(color))

    def ellipse(self, center, rx, ry, color):
        x, y = center
        self.draw.ellipse([(x - rx) * SS, (y - ry) * SS, (x + rx) * SS, (y + ry) * SS], fill=opaque(color))

    def circle(self, center, r, color):
        self.ellipse(center, r, r, color)

    def line(self, points, width, color):
        self.draw.line([self._s(p) for p in points], fill=opaque(color), width=round(width * SS), joint="curve")
        for p in (points[0], points[-1]):
            self.circle(p, width / 2, color)

    def rounded(self, box, radius, color):
        self.draw.rounded_rectangle([v * SS for v in box], radius=radius * SS, fill=opaque(color))


def canvas():
    return Image.new("RGBA", (SIZE * SS, SIZE * SS), CLEAR)


def shrink(image):
    """Box-filters an SS× image down to SIZE, with premultiplied alpha so edges don't pick up black."""
    return image.convert("RGBa").reduce(SS).convert("RGBA")


def harden(image):
    """Makes every pixel fully opaque or fully transparent, keeping the antialiased colors inside."""
    alpha = image.getchannel("A").point(lambda a: OPAQUE if a >= ALPHA_CUT else 0)
    hard = Image.new("RGBA", image.size, CLEAR)
    hard.paste(image.convert("RGB"), (0, 0), alpha)
    hard.putalpha(alpha)
    return hard


def disc_mask(center, radius):
    mask = Image.new("L", (SIZE * SS, SIZE * SS), 0)
    x, y = center
    ImageDraw.Draw(mask).ellipse([(x - radius) * SS, (y - radius) * SS, (x + radius) * SS, (y + radius) * SS],
                                 fill=OPAQUE)
    return mask


# ---------- the sky ----------

def sky_color(t):
    for (t0, c0), (t1, c1) in zip(SKY, SKY[1:]):
        if t <= t1:
            return lerp(c0, c1, (t - t0) / (t1 - t0))
    return SKY[-1][1]


def background():
    """The dawn sky, opaque everywhere: a gradient, the sun's glow and disc, and two clouds."""
    image = Image.new("RGBA", (SIZE * SS, SIZE * SS))
    draw = ImageDraw.Draw(image)
    for y in range(SIZE * SS):
        draw.line([(0, y), (SIZE * SS - 1, y)], fill=opaque(sky_color(y / (SIZE * SS - 1))))
    glow = Image.new("RGBA", image.size, CLEAR)
    glow_draw = ImageDraw.Draw(glow)
    for i in range(GLOW_STEPS):
        r = GLOW_R * (1 - i / GLOW_STEPS)
        strength = GLOW_STRENGTH * (i / GLOW_STEPS) ** 2
        glow_draw.ellipse([(SUN[0] - r) * SS, (SUN[1] - r) * SS, (SUN[0] + r) * SS, (SUN[1] + r) * SS],
                          fill=GLOW_COLOR + (round(OPAQUE * strength),))
    image.alpha_composite(glow)
    pen = Pen(image)
    pen.circle(SUN, SUN_R, SUN_COLOR)
    for pill, puffs in CLOUDS:
        x0, y0, x1, y1 = pill
        pen.rounded(pill, (y1 - y0) / 2, CLOUD_COLOR)
        for cx, cy, r in puffs:
            pen.circle((cx, cy), r, CLOUD_COLOR)
    for cx, cy, half in BIRDS:
        for side in (-1, 1):
            wing = [(cx + side * half * t, cy - half * 0.55 * math.sin(math.pi * t) + half * 0.15 * t)
                    for t in steps(0, 1, 16)]
            pen.line(wing, BIRD_WIDTH, BIRD_COLOR)
    return shrink(image).convert("RGB")


# ---------- the world ----------

def project(lat, lon):
    """A point on the globe at (lat, lon) degrees, in icon pixels, seen from TILT degrees above the equator."""
    la, lo, tilt = math.radians(lat), math.radians(lon), math.radians(TILT)
    x = WORLD_R * math.cos(la) * math.sin(lo)
    y = WORLD_R * math.sin(la)
    z = WORLD_R * math.cos(la) * math.cos(lo)
    return (WORLD_C[0] + x, WORLD_C[1] - (y * math.cos(tilt) - z * math.sin(tilt)))


def steps(a, b, n):
    return [a + (b - a) * i / n for i in range(n + 1)]


def visible_lon(lat):
    """The longitude half-range of a latitude circle on the near side of the globe."""
    limit = -math.tan(math.radians(lat)) * math.tan(math.radians(TILT))
    return 180.0 if limit <= -1 else math.degrees(math.acos(max(-1.0, min(1.0, limit))))


def above(lat):
    """Everything north of a latitude on the near side: its front arc, closed around the top outside the globe."""
    half = visible_lon(lat)
    arc = [project(lat, lon) for lon in steps(-half, half, 120)]
    pad = WORLD_R + 60
    (lx, ly), (rx, ry) = arc[0], arc[-1]
    return arc + [(WORLD_C[0] + pad, ry), (WORLD_C[0] + pad, WORLD_C[1] - pad),
                  (WORLD_C[0] - pad, WORLD_C[1] - pad), (WORLD_C[0] - pad, ly)]


def patch(lat0, lat1, lon0, lon1, n=24):
    """A latitude-longitude patch's outline."""
    return ([project(lat0, lon) for lon in steps(lon0, lon1, n)] +
            [project(lat, lon1) for lat in steps(lat0, lat1, n)] +
            [project(lat1, lon) for lon in steps(lon1, lon0, n)] +
            [project(lat, lon0) for lat in steps(lat1, lat0, n)])


def oval(lat, lon, half_lat, half_lon, n=72):
    return [project(lat + half_lat * math.sin(t), lon + half_lon * math.cos(t))
            for t in steps(0, 2 * math.pi, n)]


def face():
    """The globe's near side: forest below the equator, rows and a pond up to CAP_FROM, a meadow plateau with
    raised beds and a path above it."""
    image = canvas()
    pen = Pen(image)
    pen.circle(WORLD_C, WORLD_R + 2, FOREST)
    for lon in steps(-90 + SCALLOP_STEP / 2, 90 - SCALLOP_STEP / 2, round(180 / SCALLOP_STEP) - 1):
        r = SCALLOP_R * max(0.4, math.cos(math.radians(lon))) ** 0.5
        pen.circle(project(-3, lon), r, FOREST_TOP)
    pen.polygon(above(0), MEADOW)
    row_lats = steps(FIELD_FROM, CAP_FROM, FIELD_ROWS)
    for i, (lat0, lat1) in enumerate(zip(row_lats, row_lats[1:])):
        pen.polygon(patch(lat0, lat1, FIELD_WEST, FIELD_EAST), SOIL if i % 2 == 0 else ROW_GREEN)
    pen.line([project(lat, FIELD_WEST) for lat in steps(0, CAP_FROM, 24)], 7, HEDGE)
    pen.polygon(oval(*POND), WATER)
    lat, lon, half_lat, half_lon = POND
    pen.polygon(oval(lat + half_lat * 0.25, lon + half_lon * 0.18, half_lat * 0.35, half_lon * 0.45), WATER_LIGHT)
    pen.polygon(above(CAP_FROM), MEADOW_CAP)
    pen.polygon(patch(CAP_FROM, 89, PATH_LON - PATH_HALF_DEG, PATH_LON + PATH_HALF_DEG), PATH)
    for lat0, lat1, lon0, lon1 in BEDS:
        pen.polygon(patch(lat0, lat1, lon0, lon1), EDGING)
        pen.polygon(patch(lat0 + BED_RIM_DEG, lat1 - BED_RIM_DEG, lon0 + BED_RIM_DEG, lon1 - BED_RIM_DEG), BED_SOIL)
        mid = (lat0 + lat1) / 2
        for plant_lon in steps(lon0 + 3.5, lon1 - 3.5, 3):
            p = project(mid, plant_lon)
            pen.circle(p, 6.5, PLANT)
    image.putalpha(ImageChops.multiply(image.getchannel("A"), disc_mask(WORLD_C, WORLD_R)))
    return image


def frame(theta):
    """Maps local (u, v) on the rim at theta (u along the rim, v outward) to icon pixels."""
    a = math.radians(theta)
    nx, ny = math.sin(a), -math.cos(a)
    tx, ty = math.cos(a), math.sin(a)
    bx, by = WORLD_C[0] + WORLD_R * nx, WORLD_C[1] + WORLD_R * ny
    return lambda u, v: (bx + u * tx + v * nx, by + u * ty + v * ny)


def leaf_outline(base, angle_deg, length, width, bend):
    """A pointed leaf from base to tip, turned angle_deg from straight up, its axis bowed sideways by bend."""
    angle = math.radians(angle_deg)
    axis = (math.sin(angle), -math.cos(angle))
    normal = (-axis[1], axis[0])
    left, right, rib = [], [], []
    for t in steps(0, 1, LEAF_STEPS):
        half = width / 2 * math.sin(math.pi * t ** LEAF_SWELL) ** LEAF_FULL
        offset = bend * length * math.sin(math.pi * t)
        x = base[0] + axis[0] * length * t + normal[0] * offset
        y = base[1] + axis[1] * length * t + normal[1] * offset
        left.append((x + normal[0] * half, y + normal[1] * half))
        right.append((x - normal[0] * half, y - normal[1] * half))
        rib.append((x, y))
    return left + right[::-1], rib


def pine(pen, theta, scale):
    at = frame(theta)
    s = scale
    pen.polygon([at(-7 * s, SINK), at(7 * s, SINK), at(7 * s, 16 * s), at(-7 * s, 16 * s)], TRUNK)
    for half, v0, v1 in ((40, 8, 70), (33, 36, 100), (25, 64, 128)):
        pen.polygon([at(-half * s, v0 * s), at(0, v0 * s), at(0, v1 * s)], PINE)
        pen.polygon([at(0, v0 * s), at(half * s, v0 * s), at(0, v1 * s)], PINE_LIGHT)


def bush(pen, theta, scale):
    at = frame(theta)
    for u, v, r, color in ((-16, 8, 22, BUSH), (14, 6, 20, BUSH), (0, 20, 22, CANOPY)):
        pen.circle(at(u * scale, v * scale), r * scale, color)


def apple_tree(pen):
    at = frame(TREE_THETA)
    pen.polygon([at(-12, SINK), at(12, SINK), at(8, 96), at(-8, 96)], TRUNK)
    pen.line([at(0, 70), at(-34, 112)], 9, TRUNK)
    pen.line([at(2, 80), at(36, 116)], 9, TRUNK)
    for u, v, r in ((0, 150, 74), (-60, 122, 50), (60, 120, 52), (-30, 198, 52), (34, 194, 54)):
        pen.circle(at(u, v), r, CANOPY_DARK)
    for u, v, r in ((12, 162, 56), (-44, 136, 30), (54, 136, 32), (-18, 202, 36), (38, 200, 34)):
        pen.circle(at(u, v), r, CANOPY)
    for u, v in ((-44, 112), (20, 116), (58, 150), (-10, 176), (-58, 160), (26, 214), (-30, 222), (4, 140)):
        pen.circle(at(u, v), 8.5, APPLE)


def fence(pen):
    for radius_off in (12, 27):
        pen.line([frame(theta)(0, radius_off) for theta in steps(FENCE_FROM - 1, FENCE_TO + 1, 40)], 5.5, FENCE)
    theta = FENCE_FROM
    while theta <= FENCE_TO + 1e-6:
        at = frame(theta)
        pen.polygon([at(-4.5, SINK), at(4.5, SINK), at(4.5, 34), at(0, 39), at(-4.5, 34)], FENCE)
        theta += FENCE_STEP


def barn(pen):
    at = frame(BARN_THETA)
    pen.polygon([at(u, v) for u, v in ((-50, SINK), (50, SINK), (50, 58), (40, 92), (0, 112), (-40, 92), (-50, 58))],
                BARN_RED)
    pen.line([at(-56, 53), at(-45, 95), at(0, 118), at(45, 95), at(56, 53)], 11, BARN_ROOF)
    pen.polygon([at(-23, SINK), at(23, SINK), at(23, 44), at(-23, 44)], TRIM)
    pen.polygon([at(-17, SINK), at(17, SINK), at(17, 38), at(-17, 38)], BARN_RED)
    pen.line([at(-17, 0), at(17, 38)], 5, TRIM)
    pen.line([at(-17, 38), at(17, 0)], 5, TRIM)
    pen.polygon([at(-11, 66), at(11, 66), at(11, 86), at(-11, 86)], TRIM)
    pen.polygon([at(-7, 70), at(7, 70), at(7, 82), at(-7, 82)], BARN_ROOF)


def tank(pen):
    at = frame(TANK_THETA)
    pen.polygon([at(-22, SINK), at(22, SINK), at(22, 62), at(-22, 62)], TANK)
    for v in (18, 40):
        pen.polygon([at(-22, v - 2.5), at(22, v - 2.5), at(22, v + 2.5), at(-22, v + 2.5)], TANK_BAND)
    pen.polygon([at(-26, 60), at(26, 60), at(0, 82)], TANK_BAND)
    pen.polygon([at(-3, 80), at(3, 80), at(3, 88), at(-3, 88)], TANK_BAND)


def sunflower(pen, theta, height):
    at = frame(theta)
    pen.line([at(0, SINK), at(0, height)], 6, STEM)
    outline, _ = leaf_outline(at(0, height * 0.42), theta + 55, 30, 14, 0.0)
    pen.polygon(outline, STEM)
    outline, _ = leaf_outline(at(0, height * 0.28), theta - 55, 26, 12, 0.0)
    pen.polygon(outline, STEM)
    center = at(0, height)
    star = []
    for i in range(24):
        a = math.radians(theta + i * 15)
        r = 21 if i % 2 == 0 else 15
        star.append((center[0] + r * math.sin(a), center[1] - r * math.cos(a)))
    pen.polygon(star, PETAL)
    pen.circle(center, 8.5, FLOWER_HEART)


def world():
    """The second layer, antialiased: the rim objects, then the globe over their feet."""
    image = canvas()
    pen = Pen(image)
    for theta, scale in PINES:
        pine(pen, theta, scale)
    for theta, scale in BUSHES:
        bush(pen, theta, scale)
    fence(pen)
    apple_tree(pen)
    tank(pen)
    barn(pen)
    for theta, height in SUNFLOWERS:
        sunflower(pen, theta, height)
    image.alpha_composite(face())
    return shrink(image)


# ---------- the leaves ----------

def leaves():
    """The third layer, antialiased: two broad leaves with midribs and veins, and a seedling between them."""
    image = canvas()
    pen = Pen(image)
    for angle, length, width, bend, color, rib_color, veins in LEAVES:
        outline, rib = leaf_outline(LEAF_BASE, angle, length, width, bend)
        pen.polygon(outline, color)
        pen.line(rib[4:round(LEAF_STEPS * 0.84)], RIB_WIDTH, rib_color)
        a = math.radians(angle)
        axis, normal = (math.sin(a), -math.cos(a)), (math.cos(a), math.sin(a))
        for t in steps(VEIN_FROM, VEIN_TO, veins - 1):
            start = rib[round(t * LEAF_STEPS)]
            end_t = t + VEIN_RUN
            reach = width / 2 * math.sin(math.pi * end_t ** LEAF_SWELL) ** LEAF_FULL * VEIN_REACH
            mid = rib[round(end_t * LEAF_STEPS)]
            for side in (1, -1):
                pen.line([start, (mid[0] + normal[0] * reach * side, mid[1] + normal[1] * reach * side)],
                         VEIN_WIDTH, rib_color)
    pen.line(list(SEEDLING_STEM), 9, SEEDLING)
    for angle, length, width in SEEDLING_LEAVES:
        outline, _ = leaf_outline(SEEDLING_STEM[-1], angle, length, width, 0.0)
        pen.polygon(outline, SEEDLING)
    return shrink(image)


# ---------- files ----------

def store_icon(bg, fg2, fg3):
    """The flat console icon: the layers composited. generate() passes the antialiased layers, since the console
    shows it flat and the hard edges are only for the launcher's lift."""
    flat = bg.convert("RGBA")
    flat.alpha_composite(fg2)
    flat.alpha_composite(fg3)
    return flat.convert("RGB")


def png_bytes(image):
    out = io.BytesIO()
    image.save(out, format="PNG", optimize=True)
    return out.getvalue()


def generate(out, quiet=False, launcher_res=None):
    os.makedirs(out, exist_ok=True)
    bg, soft2, soft3 = background(), world(), leaves()
    fg2, fg3 = harden(soft2), harden(soft3)
    data = {name: png_bytes(image) for name, image in zip(FILES, (bg, fg2, fg3, store_icon(bg, soft2, soft3)))}
    for name, content in data.items():
        with open(os.path.join(out, name), "wb") as f:
            f.write(content)
    if not quiet:
        print(f"wrote {', '.join(FILES)} to {out}")
    if launcher_res:
        path = os.path.join(launcher_res, LAUNCHER)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(data[FILES[-1]])
        if not quiet:
            print(f"wrote the launcher icon {path}")


def in_circle(image, backdrop, px):
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, SIZE - 1, SIZE - 1], fill=OPAQUE)
    circle = Image.new("RGB", (SIZE, SIZE), backdrop)
    circle.paste(image.convert("RGB"), (0, 0), mask)
    return circle.resize((px, px), Image.LANCZOS)


def previews(out, previews_dir):
    """Evidence: the layers side by side (foregrounds over a checkerboard), the flat icon in its circle, the icon at
    launcher sizes, and a stand-in for the hover lift."""
    bg, fg2, fg3, store = (Image.open(os.path.join(out, name)) for name in FILES)
    checker = Image.new("RGB", (SIZE, SIZE))
    draw = ImageDraw.Draw(checker)
    for y in range(0, SIZE, CHECKER_PX):
        for x in range(0, SIZE, CHECKER_PX):
            draw.rectangle([x, y, x + CHECKER_PX - 1, y + CHECKER_PX - 1],
                           fill=CHECKER[(x // CHECKER_PX + y // CHECKER_PX) % 2])
    panels = [bg.convert("RGB")]
    for fg in (fg2, fg3):
        over = checker.convert("RGBA")
        over.alpha_composite(fg.convert("RGBA"))
        panels.append(over.convert("RGB"))
    panels.append(store.convert("RGB"))
    row = Image.new("RGB", (PREVIEW_PX * len(panels), PREVIEW_PX), PREVIEW_BACKDROP)
    for i, image in enumerate(panels):
        row.paste(image.resize((PREVIEW_PX, PREVIEW_PX), Image.LANCZOS), (i * PREVIEW_PX, 0))
    os.makedirs(previews_dir, exist_ok=True)
    row.save(os.path.join(previews_dir, "01_icon_layers.png"))
    in_circle(store, PREVIEW_BACKDROP, PREVIEW_PX).save(os.path.join(previews_dir, "02_icon_circle.png"))
    gap = SIZES[-1] // 2
    strip = Image.new("RGB", (sum(SIZES) + gap * (len(SIZES) + 1), SIZES[0] + 2 * gap), LAUNCHER_BACKDROP)
    x = gap
    for px in SIZES:
        strip.paste(in_circle(store, LAUNCHER_BACKDROP, px), (x, gap + (SIZES[0] - px) // 2))
        x += px + gap
    strip.save(os.path.join(previews_dir, "03_icon_sizes.png"))
    lifted = Image.new("RGBA", (SIZE, SIZE), CLEAR)
    for image, (dx, dy), scale in zip((bg.convert("RGBA"), fg2.convert("RGBA"), fg3.convert("RGBA")),
                                      HOVER_SHIFT, HOVER_SCALE):
        px = round(SIZE * scale)
        layer = image.resize((px, px), Image.NEAREST if image is not bg else Image.LANCZOS)
        lifted.alpha_composite(layer, (round((SIZE - px) / 2 + dx), round((SIZE - px) / 2 + dy)))
    in_circle(lifted, PREVIEW_BACKDROP, PREVIEW_PX).save(os.path.join(previews_dir, "04_icon_hover.png"))
    print(f"wrote 01_icon_layers.png, 02_icon_circle.png, 03_icon_sizes.png and 04_icon_hover.png to {previews_dir}")


def inside_circle(x, y, radius):
    return (x + 0.5 - CENTER) ** 2 + (y + 0.5 - CENTER) ** 2 <= radius ** 2


def check_foreground(name, image, errors):
    px = image.convert("RGBA").load()
    opaque_count, soft, outside = 0, None, None
    for y in range(SIZE):
        for x in range(SIZE):
            a = px[x, y][3]
            if a not in (0, OPAQUE) and soft is None:
                soft = (x, y, a)
            if a == OPAQUE:
                opaque_count += 1
                if outside is None and not inside_circle(x, y, SAFE_RADIUS):
                    outside = (x, y)
    if soft:
        errors.append(f"{name}: semi-transparent alpha {soft[2]} at {soft[:2]}")
    if outside:
        errors.append(f"{name}: a pixel at {outside} is outside the {SAFE_RADIUS} px safe circle")
    if opaque_count < MIN_FG_SHARE[name] * SIZE * SIZE:
        errors.append(f"{name}: only {opaque_count} opaque pixels")
    return opaque_count


def self_test(out, launcher_res=None):
    """Checks the files in out against PICO's layered-icon and store-icon rules, that a fresh run matches them, and
    with launcher_res that the app's launcher icon is the flat icon."""
    errors = []
    paths = [os.path.join(out, name) for name in FILES]
    if not all(os.path.exists(p) for p in paths):
        return [f"missing files in {out}: run without --self-test first"]
    bg, fg2, fg3, store = (Image.open(p) for p in paths)
    for name, image in zip(FILES, (bg, fg2, fg3, store)):
        if image.size != (SIZE, SIZE):
            errors.append(f"{name}: {image.size}, not {SIZE}×{SIZE}")
    for name, path in zip(FILES, paths):
        limit = STORE_MAX_BYTES if name == FILES[-1] else LAYER_MAX_BYTES
        if os.path.getsize(path) > limit:
            errors.append(f"{name}: {os.path.getsize(path)} bytes, over {limit}")
    if store.size[0] < STORE_MIN_PX or store.size[0] != store.size[1]:
        errors.append(f"store icon {store.size}: not 1:1 at {STORE_MIN_PX} px or more")
    bg_px = bg.convert("RGBA").load()
    darkest = 255
    see_through = None
    for y in range(SIZE):
        for x in range(SIZE):
            if inside_circle(x, y, SIZE / 2):
                r, g, b, a = bg_px[x, y]
                if a != OPAQUE and see_through is None:
                    see_through = (x, y, a)
                darkest = min(darkest, max(r, g, b))
    if see_through:
        errors.append(f"background: alpha {see_through[2]} at {see_through[:2]}, inside the circle")
    if darkest < MIN_BG_CHANNEL:
        errors.append(f"background: too close to black (darkest brightest-channel {darkest})")
    counts = [check_foreground(name, image, errors) for name, image in zip(FILES[1:3], (fg2, fg3))]
    hard = store_icon(bg.convert("RGB"), fg2.convert("RGBA"), fg3.convert("RGBA"))
    diff = ImageChops.difference(store.convert("RGB"), hard).convert("L")
    differ = diff.point(lambda d: OPAQUE if d > STORE_EDGE_TOL else 0).histogram()[OPAQUE]
    if differ > STORE_EDGE_SHARE * SIZE * SIZE:
        errors.append(f"store icon: {differ} pixels differ from the layers composited, more than their edges")
    with tempfile.TemporaryDirectory() as fresh:
        generate(fresh, quiet=True)
        for name in FILES:
            with open(os.path.join(fresh, name), "rb") as a, open(os.path.join(out, name), "rb") as b:
                if a.read() != b.read():
                    errors.append(f"{name}: a fresh run differs (not deterministic, or out of date)")
    launcher = "not checked"
    if launcher_res:
        path = os.path.join(launcher_res, LAUNCHER)
        if not os.path.exists(path):
            errors.append(f"launcher icon {path} is missing: run with --launcher")
        else:
            with open(path, "rb") as a, open(paths[-1], "rb") as b:
                same = a.read() == b.read()
            launcher = "same as the flat icon" if same else "differs"
            if not same:
                errors.append(f"launcher icon {path} isn't {FILES[-1]}: run with --launcher")
    print(f"self-test: {len(FILES)} files, foreground pixels {counts[0]} and {counts[1]}, "
          f"darkest background channel {darkest}, launcher icon {launcher}, {len(errors)} problems")
    return errors


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", default=os.path.join(root, "design", "icon"))
    parser.add_argument("--previews", help="also write the evidence previews to this folder")
    parser.add_argument("--launcher", metavar="RES", help="also write the flat icon as the app's launcher icon "
                        f"(RES/{LAUNCHER.replace(os.sep, '/')}), or with --self-test check it, e.g. app/src/main/res")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        errors = self_test(args.out, args.launcher)
    else:
        generate(args.out, launcher_res=args.launcher)
        errors = []
        if args.previews:
            previews(args.out, args.previews)
    for error in errors:
        print(f"error: {error}", file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
