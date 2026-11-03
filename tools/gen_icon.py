#!/usr/bin/env python3
"""Draws Gaia's placeholder app icon (PRD Phase 8 task 6): a sprout over a plot outline, in the PicoTheme accent on
dark green. PICO OS 6 wants a layered icon (spatial-design_foundation_icon_app-icon-and-layered-design.md): a
background and a foreground layer, 1024 px each, plus a flat 1:1 icon for the Developer Console. App Identity
Configurator applies the layers to the project; the studio's art replaces them. The output is deterministic."""
import argparse
import io
import math
import os
import sys
import tempfile

from PIL import Image, ImageChops, ImageDraw

SIZE = 1024
CENTER = SIZE / 2
SAFE_RADIUS = 440  # every foreground pixel stays this close to the center, inside the 512 px inscribed circle
LAYER_MAX_BYTES = 4 * 1024 * 1024
STORE_MAX_BYTES = 2 * 1024 * 1024
STORE_MIN_PX = 380
MIN_BG_CHANNEL = 40  # PICO: no pure or deep black behind the layers
MIN_FG_SHARE = 0.03

BG_TOP = (55, 96, 58)
BG_BOTTOM = (34, 64, 40)
ACCENT = (185, 226, 127)  # #B9E27F, VisualConfig.accent
APP_MARK = (95, 154, 60)  # #5F9A3C, the app mark's green
OPAQUE = 255

PLOT = [(256, 646), (696, 606), (768, 772), (250, 796)]
PLOT_STROKE = 30
CORNER_DOT = 26
MOUND = (372, 664, 652, 760)
STEM_TOP = (512, 330)
STEM_BOTTOM = (512, 712)
STEM_WIDTH = 30
LEAVES = [  # base point, length, width, angle in degrees from straight up (negative = left)
    ((512, 470), 230, 112, -52),
    ((512, 400), 250, 120, 50),
]
LEAF_STEPS = 48
PREVIEW_PX = 512
CHECKER_PX = 32
CHECKER = ((214, 214, 214), (244, 244, 244))
PREVIEW_BACKDROP = (128, 128, 128)

FILES = ("PH_icon_bg.png", "PH_icon_fg2.png", "PH_icon_store.png")


def background():
    """A vertical gradient, opaque everywhere."""
    image = Image.new("RGB", (SIZE, SIZE))
    draw = ImageDraw.Draw(image)
    for y in range(SIZE):
        t = y / (SIZE - 1)
        draw.line([(0, y), (SIZE - 1, y)], fill=tuple(round(a + (b - a) * t) for a, b in zip(BG_TOP, BG_BOTTOM)))
    return image


def leaf(base, length, width, angle_deg):
    """A pointed leaf's outline: a lens from base to tip, turned angle_deg from straight up."""
    angle = math.radians(angle_deg)
    axis = (math.sin(angle), -math.cos(angle))
    normal = (-axis[1], axis[0])
    left, right = [], []
    for i in range(LEAF_STEPS + 1):
        t = i / LEAF_STEPS
        half = width / 2 * math.sin(math.pi * t)
        x = base[0] + axis[0] * length * t
        y = base[1] + axis[1] * length * t
        left.append((x + normal[0] * half, y + normal[1] * half))
        right.append((x - normal[0] * half, y - normal[1] * half))
    return left + right[::-1]


def foreground():
    """The plot outline with its corners, a soil mound, and the sprout: solid colors, hard edges, no shadows."""
    image = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    accent = ACCENT + (OPAQUE,)
    draw.line(PLOT + [PLOT[0]], fill=accent, width=PLOT_STROKE, joint="curve")
    for x, y in PLOT:
        draw.ellipse([x - CORNER_DOT, y - CORNER_DOT, x + CORNER_DOT, y + CORNER_DOT], fill=accent)
    draw.chord(MOUND, 180, 360, fill=APP_MARK + (OPAQUE,))
    draw.line([STEM_BOTTOM, STEM_TOP], fill=accent, width=STEM_WIDTH)
    draw.ellipse([STEM_TOP[0] - STEM_WIDTH / 2, STEM_TOP[1] - STEM_WIDTH / 2,
                  STEM_TOP[0] + STEM_WIDTH / 2, STEM_TOP[1] + STEM_WIDTH / 2], fill=accent)
    for base, length, width, angle in LEAVES:
        draw.polygon(leaf(base, length, width, angle), fill=accent)
    return image


def store_icon(bg, fg):
    flat = bg.convert("RGBA")
    flat.alpha_composite(fg)
    return flat.convert("RGB")


def png_bytes(image):
    out = io.BytesIO()
    image.save(out, format="PNG", optimize=True)
    return out.getvalue()


def generate(out):
    os.makedirs(out, exist_ok=True)
    bg, fg = background(), foreground()
    for name, image in zip(FILES, (bg, fg, store_icon(bg, fg))):
        with open(os.path.join(out, name), "wb") as f:
            f.write(png_bytes(image))
    print(f"wrote {', '.join(FILES)} to {out}")


def previews(out, previews_dir):
    """Evidence: the three files side by side (the foreground over a checkerboard), and the flat icon in its circle."""
    bg, fg, store = (Image.open(os.path.join(out, name)) for name in FILES)
    checker = Image.new("RGB", (SIZE, SIZE))
    draw = ImageDraw.Draw(checker)
    for y in range(0, SIZE, CHECKER_PX):
        for x in range(0, SIZE, CHECKER_PX):
            draw.rectangle([x, y, x + CHECKER_PX - 1, y + CHECKER_PX - 1], fill=CHECKER[(x // CHECKER_PX + y // CHECKER_PX) % 2])
    over_checker = checker.convert("RGBA")
    over_checker.alpha_composite(fg.convert("RGBA"))
    row = Image.new("RGB", (PREVIEW_PX * 3, PREVIEW_PX), PREVIEW_BACKDROP)
    for i, image in enumerate((bg.convert("RGB"), over_checker.convert("RGB"), store.convert("RGB"))):
        row.paste(image.resize((PREVIEW_PX, PREVIEW_PX), Image.LANCZOS), (i * PREVIEW_PX, 0))
    os.makedirs(previews_dir, exist_ok=True)
    row.save(os.path.join(previews_dir, "04_icon_layers.png"))
    mask = Image.new("L", (SIZE, SIZE), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, SIZE - 1, SIZE - 1], fill=OPAQUE)
    circle = Image.new("RGB", (SIZE, SIZE), PREVIEW_BACKDROP)
    circle.paste(store.convert("RGB"), (0, 0), mask)
    circle.resize((PREVIEW_PX, PREVIEW_PX), Image.LANCZOS).save(os.path.join(previews_dir, "04_icon_circle.png"))
    print(f"wrote 04_icon_layers.png and 04_icon_circle.png to {previews_dir}")


def inside_circle(x, y, radius):
    return (x + 0.5 - CENTER) ** 2 + (y + 0.5 - CENTER) ** 2 <= radius ** 2


def self_test(out):
    """Checks the files in out against PICO's layered-icon and store-icon rules, and that a fresh run matches them."""
    errors = []
    paths = [os.path.join(out, name) for name in FILES]
    if not all(os.path.exists(p) for p in paths):
        return [f"missing files in {out}: run without --self-test first"]
    bg, fg, store = (Image.open(p) for p in paths)
    for name, image in zip(FILES, (bg, fg, store)):
        if image.size != (SIZE, SIZE):
            errors.append(f"{name}: {image.size}, not {SIZE}×{SIZE}")
    for name, path, limit in zip(FILES, paths, (LAYER_MAX_BYTES, LAYER_MAX_BYTES, STORE_MAX_BYTES)):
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
    fg_px = fg.convert("RGBA").load()
    opaque, soft, outside = 0, None, None
    for y in range(SIZE):
        for x in range(SIZE):
            a = fg_px[x, y][3]
            if a not in (0, OPAQUE) and soft is None:
                soft = (x, y, a)
            if a == OPAQUE:
                opaque += 1
                if outside is None and not inside_circle(x, y, SAFE_RADIUS):
                    outside = (x, y)
    if soft:
        errors.append(f"foreground: semi-transparent alpha {soft[2]} at {soft[:2]}")
    if outside:
        errors.append(f"foreground: a pixel at {outside} is outside the {SAFE_RADIUS} px safe circle")
    if opaque < MIN_FG_SHARE * SIZE * SIZE:
        errors.append(f"foreground: only {opaque} opaque pixels")
    if ImageChops.difference(store.convert("RGB"), store_icon(bg.convert("RGB"), fg.convert("RGBA"))).getbbox():
        errors.append("store icon: not the background with the foreground over it")
    with tempfile.TemporaryDirectory() as fresh:
        generate(fresh)
        for name in FILES:
            with open(os.path.join(fresh, name), "rb") as a, open(os.path.join(out, name), "rb") as b:
                if a.read() != b.read():
                    errors.append(f"{name}: a fresh run differs (not deterministic, or out of date)")
    print(f"self-test: {len(FILES)} files, {opaque} foreground pixels, darkest background channel {darkest}, {len(errors)} problems")
    return errors


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", default=os.path.join(root, "design", "icon"))
    parser.add_argument("--previews", help="also write the evidence previews to this folder")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    if args.self_test:
        errors = self_test(args.out)
    else:
        generate(args.out)
        errors = []
        if args.previews:
            previews(args.out, args.previews)
    for error in errors:
        print(f"error: {error}", file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
