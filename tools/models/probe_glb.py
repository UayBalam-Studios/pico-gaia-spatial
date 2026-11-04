#!/usr/bin/env python3
"""
Writes the import probe: a small GLB holding one of everything the importer and the app's textured materials must get right.
- A crate with UP on top and FRONT on +Z, so a wrong turn, a flipped V or mirrored faces show at once.
- A ground plate whose checker texture repeats 3 × 3 (REPEAT), so tiles must be baked into the atlas.
- A BLEND window whose alpha fades from left to right, for texture alpha.
- A double-sided MASK leaf card with a hard cutout, for face culling and cutouts.
- A KHR_materials_transmission pane, which should come in as Gaia's flat glass.
- A pole with only a color factor, under a turned parent node, for the node hierarchy.
- With --dense, a ball of more than 65,535 vertices, for 32-bit indices.
Stdlib plus Pillow. Usage: python3 tools/models/probe_glb.py --out tools/out/probe.glb [--dense]
"""
import argparse
import math
import os
import sys

if __package__ in (None, ""):
    sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    from models.glb_builder import GlbBuilder, box, quad  # noqa: E402
    from models.gltf import CLAMP, REPEAT  # noqa: E402
else:
    from .glb_builder import GlbBuilder, box, quad
    from .gltf import CLAMP, REPEAT

from PIL import Image, ImageDraw, ImageFont  # noqa: E402

FACE_LABELS = ("FRONT", "BACK", "RIGHT", "LEFT", "UP", "DOWN")  # glb_builder.box's face order: +Z, -Z, +X, -X, +Y, -Y
FACE_COLORS = ((214, 76, 60), (90, 90, 90), (76, 160, 90), (70, 110, 200), (240, 200, 60), (120, 120, 120))
CELL_PX = 128
DENSE_SEGMENTS = (264, 266)


def _font(size):
    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def crate_texture():
    """Six labeled cells in a 3 × 2 grid, with an arrow pointing up on each."""
    image = Image.new("RGBA", (CELL_PX * 3, CELL_PX * 2), (0, 0, 0, 255))
    draw = ImageDraw.Draw(image)
    font = _font(26)
    for n, (label, color) in enumerate(zip(FACE_LABELS, FACE_COLORS)):
        x, y = (n % 3) * CELL_PX, (n // 3) * CELL_PX
        draw.rectangle((x, y, x + CELL_PX - 1, y + CELL_PX - 1), fill=color + (255,), outline=(255, 255, 255, 255), width=4)
        mid = x + CELL_PX // 2
        draw.polygon([(mid, y + 14), (mid - 18, y + 40), (mid + 18, y + 40)], fill=(255, 255, 255, 255))
        draw.text((mid, y + CELL_PX * 0.68), label, fill=(255, 255, 255, 255), font=font, anchor="mm")
    return image


def checker_texture():
    image = Image.new("RGBA", (64, 64), (236, 230, 216, 255))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 31, 31), fill=(120, 150, 90, 255))
    draw.rectangle((32, 32, 63, 63), fill=(120, 150, 90, 255))
    return image


def window_texture():
    """Blue glass that fades from nearly opaque on the left to faint on the right, with a frame."""
    image = Image.new("RGBA", (64, 64))
    for x in range(64):
        alpha = round(230 - 190 * x / 63)
        for y in range(64):
            image.putpixel((x, y), (80, 150, 220, alpha))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, 63, 63), outline=(250, 250, 250, 255), width=4)
    return image


def leaf_texture():
    image = Image.new("RGBA", (128, 128), (60, 140, 50, 0))
    draw = ImageDraw.Draw(image)
    draw.ellipse((24, 4, 104, 124), fill=(70, 150, 55, 255))
    draw.line((64, 8, 64, 120), fill=(40, 100, 35, 255), width=4)
    return image


def ball(radius, center, segments):
    """A UV sphere with (segments[0] + 1) × (segments[1] + 1) vertices."""
    across, down = segments
    positions, normals, uvs, indices = [], [], [], []
    for j in range(down + 1):
        theta = math.pi * j / down
        for i in range(across + 1):
            phi = 2 * math.pi * i / across
            n = (math.sin(theta) * math.cos(phi), math.cos(theta), -math.sin(theta) * math.sin(phi))
            positions.append(tuple(center[k] + radius * n[k] for k in range(3)))
            normals.append(n)
            uvs.append((i / across * 4, j / down * 2))
    for j in range(down):
        for i in range(across):
            a = j * (across + 1) + i
            b = a + across + 1
            indices += [a, b, a + 1, a + 1, b, b + 1]
    return positions, normals, uvs, indices


def build(dense=False):
    """The probe's GLB bytes."""
    g = GlbBuilder("Gaia probe_glb")
    crate_image = g.image(crate_texture())
    crate = g.material("Crate", texture=g.texture(crate_image, (CLAMP, CLAMP)))
    checker = g.texture(g.image(checker_texture()), (REPEAT, REPEAT))
    ground = g.material("Ground tiles", texture=checker)
    window = g.material("Window", texture=g.texture(g.image(window_texture())), alpha_mode="BLEND")
    leaf = g.material("Leaf", texture=g.texture(g.image(leaf_texture()), (CLAMP, CLAMP)), alpha_mode="MASK", cutoff=0.5,
                      double_sided=True)
    glass = g.material("Pane", color=(0.75, 0.9, 0.92, 0.3), alpha_mode="BLEND", transmission=1.0)
    paint = g.material("Pole paint", color=(0.8, 0.3, 0.05, 1.0))

    positions, normals, uvs, indices = box(0.6, 0.6, 0.6, (-0.3, 0.3, 0.0))
    # Each face's 0–1 square onto its cell of the 3 × 2 crate texture.
    uvs = [((n // 4 % 3 + u) / 3, (n // 4 // 3 + v) / 2) for n, (u, v) in enumerate(uvs)]
    g.node(g.mesh([{"positions": positions, "normals": normals, "uvs": uvs, "indices": indices, "material": crate}]))

    p, n, t, i = quad(1.4, 0.9, (0.0, 0.0, 0.0), facing="y", uv_scale=3.0)
    g.node(g.mesh([{"positions": p, "normals": n, "uvs": t, "indices": i, "material": ground}]), translation=(0.0, 0.001, 0.0))

    p, n, t, i = quad(0.45, 0.45, (0.0, 0.0, 0.0))
    g.node(g.mesh([{"positions": p, "normals": n, "uvs": t, "indices": i, "material": window}]), translation=(0.35, 0.4, 0.25))

    p, n, t, i = quad(0.35, 0.5, (0.0, 0.0, 0.0))
    g.node(g.mesh([{"positions": p, "normals": n, "uvs": t, "indices": i, "material": leaf}]), translation=(0.35, 0.3, -0.2))

    p, n, t, i = quad(0.5, 0.5, (0.0, 0.0, 0.0))
    turn = (0.0, math.sin(math.pi / 4), 0.0, math.cos(math.pi / 4))  # 90° about Y: the pane faces +X
    g.node(g.mesh([{"positions": p, "normals": n, "uvs": t, "indices": i, "material": glass}]), translation=(-0.3, 0.85, 0.0),
           rotation=turn)

    p, n, t, i = box(0.05, 0.9, 0.05, (0.0, 0.45, 0.0))
    pole = g.node(g.mesh([{"positions": p, "normals": n, "uvs": t, "indices": i, "material": paint}]), root=False,
                  rotation=(0.0, math.sin(math.pi / 8), 0.0, math.cos(math.pi / 8)))
    g.node(children=[pole], translation=(0.6, 0.0, -0.38))

    if dense:
        p, n, t, i = ball(0.12, (0.25, 1.0, 0.0), DENSE_SEGMENTS)
        g.node(g.mesh([{"positions": p, "normals": n, "uvs": t, "indices": i, "material": ground}]))
    return g.to_bytes()


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", required=True)
    parser.add_argument("--dense", action="store_true", help="add a ball of more than 65,535 vertices")
    args = parser.parse_args()
    os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
    data = build(args.dense)
    with open(args.out, "wb") as f:
        f.write(data)
    print(f"{args.out}: {len(data)} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
