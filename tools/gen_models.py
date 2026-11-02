#!/usr/bin/env python3
"""Generates Gaia's item models, palettes, metadata and thumbnails from the catalog (PRD §6.4, DATA-02)."""
import argparse
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image  # noqa: E402

from models import gmesh, homestead_factories, hull, palette, thumbs, web_factories  # noqa: E402
from models.primitives import Group, mulberry32  # noqa: E402

FACTORIES = {**web_factories.FACTORIES, **homestead_factories.FACTORIES}
SEED = 1337
MAX_TRIANGLES = 3000
MAX_HEIGHT_M = 4.0
HEIGHT_TOLERANCE_M = 0.10
OVERHANG_Y_M = 0.5
OVERHANG_LIMIT = 1.15


def build(type_id, index):
    """The model's triangles, as its factory makes them, before normalizing."""
    group = Group()
    FACTORIES[type_id](group, mulberry32(SEED + index))
    return group.triangles


def normalized(triangles, scale):
    """Moves the XZ bounding-box center to (0, 0) and min y to 0, then scales."""
    points = [p for t in triangles for p in t[:3]]
    cx = (min(p[0] for p in points) + max(p[0] for p in points)) / 2
    cz = (min(p[2] for p in points) + max(p[2] for p in points)) / 2
    y0 = min(p[1] for p in points)

    def move(p):
        return ((p[0] - cx) * scale, (p[1] - y0) * scale, (p[2] - cz) * scale)

    return [(move(a), move(b), move(c), color) for a, b, c, color in triangles]


def face_normal(a, b, c):
    u = (b[0] - a[0], b[1] - a[1], b[2] - a[2])
    v = (c[0] - a[0], c[1] - a[1], c[2] - a[2])
    n = (u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])
    length = math.sqrt(n[0] ** 2 + n[1] ** 2 + n[2] ** 2)
    return (n[0] / length, n[1] / length, n[2] / length) if length > 0 else (0.0, 1.0, 0.0)


def write_model(path, triangles):
    """Flat shading: every triangle gets its own three vertices. Opaque triangles come first, then the GLASS submesh."""
    solid = [t for t in triangles if t[3] != palette.GLASS]
    glass = [t for t in triangles if t[3] == palette.GLASS]
    positions, normals, uvs = [], [], []
    for a, b, c, color in solid + glass:
        normal = face_normal(a, b, c)
        uv = palette.uv(color, normal)
        for p in (a, b, c):
            positions.append(p)
            normals.append(normal)
            uvs.append(uv)
    submeshes = []
    if solid:
        submeshes.append((gmesh.OPAQUE, 0, len(solid) * 3))
    if glass:
        submeshes.append((gmesh.GLASS, len(solid) * 3, len(glass) * 3))
    low = [min(p[i] for p in positions) for i in range(3)]
    high = [max(p[i] for p in positions) for i in range(3)]
    gmesh.write(path, positions, normals, uvs, list(range(len(positions))), submeshes, low + high)
    return low, high, len(submeshes)


def overhang(triangles, item):
    """How far the parts below 0.5 m reach past the footprint, as a fraction of its half-size on the worse axis."""
    low = [p for t in triangles for p in t[:3] if p[1] < OVERHANG_Y_M]
    if not low:
        return 0.0
    return max(
        max(abs(p[0]) for p in low) / (item["footprintW"] / 2),
        max(abs(p[2]) for p in low) / (item["footprintD"] / 2),
    )


def rounded(values):
    return [round(v, 6) for v in values]


def generate(catalog, out):
    models_dir = os.path.join(out, "models")
    thumbs_dir = os.path.join(out, "thumbs")
    os.makedirs(models_dir, exist_ok=True)
    os.makedirs(thumbs_dir, exist_ok=True)
    palette.image(baked=False).save(os.path.join(models_dir, "palette.png"))
    palette.image(baked=True).save(os.path.join(models_dir, "palette_baked.png"))

    meta = {}
    errors = []
    report = [f"{'id':11}{'tris':>6}{'height':>8}{'catalog':>8}{'width':>7}{'depth':>7}{'fp W':>6}{'fp D':>6}{'over':>6}{'hull':>6}{'subs':>5}"]
    total_triangles = 0
    for index, item in enumerate(catalog):
        type_id = item["id"]
        raw = build(type_id, index)
        triangles = normalized(raw, item.get("modelScale", 1.0))
        low, high, submeshes = write_model(os.path.join(models_dir, f"{type_id}.gmesh"), triangles)
        vertices = [p for t in triangles for p in t[:3]]
        height = high[1]
        shadow = hull.shadow_hull(vertices, height)
        reach = overhang(triangles, item)
        meta[type_id] = {
            "triangles": len(triangles),
            "min": rounded(low),
            "max": rounded(high),
            "height": round(height, 6),
            "submeshes": submeshes,
            "hull": [rounded(p) for p in shadow],
        }
        total_triangles += len(triangles)
        if len(triangles) > MAX_TRIANGLES:
            errors.append(f"{type_id}: {len(triangles)} triangles")
        if height > MAX_HEIGHT_M:
            errors.append(f"{type_id}: {height:.3f} m tall")
        if abs(height - item["heightM"]) > HEIGHT_TOLERANCE_M:
            errors.append(f"{type_id}: height {height:.3f} against the catalog's {item['heightM']:.3f}")
        if len(shadow) > hull.MAX_POINTS:
            errors.append(f"{type_id}: {len(shadow)} hull points")
        if reach > OVERHANG_LIMIT:
            if item["kind"] == "PLANT":
                print(f"warning: {type_id} reaches {reach:.2f} × its footprint below {OVERHANG_Y_M} m", file=sys.stderr)
            else:
                errors.append(f"{type_id}: reaches {reach:.2f} × its footprint below {OVERHANG_Y_M} m")
        # The thumbnail is the web planner's view: no `modelScale`, so a small item fills the frame as it does there.
        thumbs.render(normalized(raw, 1.0)).save(os.path.join(thumbs_dir, f"{type_id}.png"))
        report.append(
            f"{type_id:11}{len(triangles):6d}{height:8.3f}{item['heightM']:8.2f}{high[0] - low[0]:7.2f}{high[2] - low[2]:7.2f}"
            f"{item['footprintW']:6.2f}{item['footprintD']:6.2f}{reach:6.2f}{len(shadow):6d}{submeshes:5d}"
        )
    with open(os.path.join(models_dir, "meta.json"), "w") as f:
        json.dump({"schema": "gaia.models", "version": 1, "models": meta}, f, separators=(",", ":"))
    size = sum(os.path.getsize(os.path.join(d, name)) for d in (models_dir, thumbs_dir) for name in os.listdir(d))
    report.append(f"total: {len(catalog)} models, {total_triangles} triangles, {size} bytes")
    print("\n".join(report))
    return errors


def self_test(catalog, out):
    """Re-reads every output: magic, version, counts, bounds against `meta.json`, hull sizes and PNG sizes."""
    models_dir = os.path.join(out, "models")
    errors = []
    with open(os.path.join(models_dir, "meta.json")) as f:
        meta = json.load(f)["models"]
    for name in ("palette.png", "palette_baked.png"):
        with Image.open(os.path.join(models_dir, name)) as image:
            if image.size != (palette.SIZE, palette.SIZE):
                errors.append(f"{name}: {image.size}")
    for item in catalog:
        type_id = item["id"]
        entry = meta.get(type_id)
        if entry is None:
            errors.append(f"{type_id}: not in meta.json")
            continue
        try:
            model = gmesh.read(os.path.join(models_dir, f"{type_id}.gmesh"))
        except (OSError, ValueError) as e:
            errors.append(str(e))
            continue
        if model["indices"] != entry["triangles"] * 3:
            errors.append(f"{type_id}: {model['indices']} indices for {entry['triangles']} triangles")
        if len(model["submeshes"]) != entry["submeshes"]:
            errors.append(f"{type_id}: {len(model['submeshes'])} submeshes")
        expected = entry["min"] + entry["max"]
        if any(abs(a - b) > 1e-5 for a, b in zip(model["bounds"], expected)):
            errors.append(f"{type_id}: bounds {model['bounds']} against meta.json's {expected}")
        if not 4 <= len(entry["hull"]) <= hull.MAX_POINTS:
            errors.append(f"{type_id}: {len(entry['hull'])} hull points")
        with Image.open(os.path.join(out, "thumbs", f"{type_id}.png")) as image:
            if image.size != (thumbs.OUTPUT_PX, thumbs.OUTPUT_PX) or image.mode != "RGBA":
                errors.append(f"{type_id}: thumbnail {image.size} {image.mode}")
    print(f"self-test: {len(catalog)} models read, {len(errors)} problems")
    return errors


def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    assets = os.path.join(root, "app", "src", "main", "assets")
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", default=os.path.join(assets, "catalog", "catalog.json"))
    parser.add_argument("--out", default=assets)
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()
    with open(args.catalog) as f:
        catalog = json.load(f)["items"]
    errors = self_test(catalog, args.out) if args.self_test else generate(catalog, args.out)
    for error in errors:
        print(f"error: {error}", file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
