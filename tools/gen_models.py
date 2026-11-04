#!/usr/bin/env python3
"""Generates Gaia's item models, palettes, metadata and thumbnails from the catalog and `design/models/sources.json`
(PRD §6.4, DATA-02): each item's procedural factory, or a GLB imported with its own textures."""
import argparse
import json
import math
import os
import shutil
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

from PIL import Image  # noqa: E402

from models import gmesh, homestead_factories, hull, palette, sync, thumbs, web_factories  # noqa: E402
from models import sources as model_sources  # noqa: E402
from models.primitives import Group, mulberry32  # noqa: E402

FACTORIES = {**web_factories.FACTORIES, **homestead_factories.FACTORIES}
SEED = model_sources.SEED
MAX_HEIGHT_M = 4.0
HEIGHT_TOLERANCE_M = 0.10
OVERHANG_Y_M = 0.5
OVERHANG_LIMIT = 1.15
MAX_TEXTURE_PX = 2048
META_SCHEMA = "gaia.models"
META_VERSION = 2
META_VERSIONS = (1, 2)
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
DESIGN_MODELS = os.path.join(ROOT, "design", "models")


def build(type_id, seed):
    """The model's triangles, as its factory makes them with [seed], before normalizing."""
    group = Group()
    FACTORIES[type_id](group, mulberry32(seed))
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


def overhang_points(points, item):
    """How far the parts below 0.5 m reach past the footprint, as a fraction of its half-size on the worse axis."""
    low = [p for p in points if p[1] < OVERHANG_Y_M]
    if not low:
        return 0.0
    return max(
        max(abs(p[0]) for p in low) / (item["footprintW"] / 2),
        max(abs(p[2]) for p in low) / (item["footprintD"] / 2),
    )


def overhang(triangles, item):
    return overhang_points([p for t in triangles for p in t[:3]], item)


def rounded(values):
    return [round(v, 6) for v in values]


def model_files(type_id, entry):
    """The files under the assets folder that one model is made of."""
    files = [f"models/{type_id}.gmesh", f"thumbs/{type_id}.png"]
    files += [f"models/{entry[key]}" for key in ("texture", "alphaTexture") if entry.get(key)]
    return files


def build_factory(item, entry, stage):
    """A procedural model, as Phase 5 made it: flat-shaded, palette-colored, thumbnail without `modelScale`."""
    type_id = item["id"]
    raw = build(type_id, entry["seed"])
    triangles = normalized(raw, item.get("modelScale", 1.0))
    low, high, submeshes = write_model(os.path.join(stage, "models", f"{type_id}.gmesh"), triangles)
    vertices = [p for t in triangles for p in t[:3]]
    height = high[1]
    shadow = hull.shadow_hull(vertices, height)
    # The thumbnail is the web planner's view: no `modelScale`, so a small item fills the frame as it does there.
    thumbs.render(normalized(raw, 1.0)).save(os.path.join(stage, "thumbs", f"{type_id}.png"))
    meta = {
        "triangles": len(triangles),
        "min": rounded(low),
        "max": rounded(high),
        "height": round(height, 6),
        "submeshes": submeshes,
        "hull": [rounded(p) for p in shadow],
    }
    stats = {"source": model_sources.FACTORY, "vertices": len(vertices), "drawCalls": submeshes, "texturePx": 0}
    return {"meta": meta, "reach": overhang(triangles, item), "stats": stats, "warnings": []}


def build_item(item, entry, stage, glb_dir):
    """Builds one item's `.gmesh`, thumbnail and textures into [stage] and returns its `meta.json` entry and report."""
    if entry["source"] == model_sources.FACTORY:
        return build_factory(item, entry, stage)
    from models import imported

    result = imported.build(item, entry, stage, glb_dir)
    result["reach"] = overhang_points(result.pop("points"), item)
    return result


def check(item, entry, reach):
    """The checks every model passes (PRD §6.4). Triangles are only reported: there is no cap (the human's choice)."""
    type_id = item["id"]
    errors, warnings = [], []
    height = entry["height"]
    if height > MAX_HEIGHT_M:
        errors.append(f"{type_id}: {height:.3f} m tall")
    if abs(height - item["heightM"]) > HEIGHT_TOLERANCE_M:
        errors.append(f"{type_id}: height {height:.3f} against the catalog's {item['heightM']:.3f}")
    if len(entry["hull"]) > hull.MAX_POINTS:
        errors.append(f"{type_id}: {len(entry['hull'])} hull points")
    if reach > OVERHANG_LIMIT:
        message = f"{type_id} reaches {reach:.2f} × its footprint below {OVERHANG_Y_M} m"
        (warnings if item["kind"] == "PLANT" else errors).append(message)
    return errors, warnings


def read_meta(out):
    """The models in [out]'s `meta.json`, or nothing if there's none it can read."""
    try:
        with open(os.path.join(out, "models", "meta.json")) as f:
            data = json.load(f)
    except (OSError, ValueError):
        return {}
    if data.get("schema") != META_SCHEMA or data.get("version") not in META_VERSIONS:
        return {}
    return data.get("models") or {}


def meta_text(models):
    return json.dumps({"schema": META_SCHEMA, "version": META_VERSION, "models": models}, separators=(",", ":"))


def gmesh_points(path):
    with open(path, "rb") as f:
        positions = gmesh.decode(f.read(), path)["positions"]
    return [tuple(positions[i:i + 3]) for i in range(0, len(positions), 3)]


def has_outputs(out, type_id, entry):
    return entry is not None and all(os.path.isfile(os.path.join(out, f)) for f in model_files(type_id, entry))


def assemble(items, models, results, stage, out, candidate):
    """The finished tree: rebuilt models from [stage], the others' files from [out], the palettes and the merged meta.json."""
    for directory in sync.DIRS:
        os.makedirs(os.path.join(candidate, directory), exist_ok=True)
    palette.image(baked=False).save(os.path.join(candidate, "models", "palette.png"))
    palette.image(baked=True).save(os.path.join(candidate, "models", "palette_baked.png"))
    for item in items:
        type_id = item["id"]
        root = stage if type_id in results else out
        for relative in model_files(type_id, models[type_id]):
            shutil.copyfile(os.path.join(root, relative), os.path.join(candidate, relative))
    with open(os.path.join(candidate, "models", "meta.json"), "w") as f:
        f.write(meta_text(models))


def report_line(type_id, item, entry, stats, reach):
    width = entry["max"][0] - entry["min"][0]
    depth = entry["max"][2] - entry["min"][2]
    return (
        f"{type_id:11}{stats.get('source', 'kept'):>8}{entry['triangles']:9d}{stats.get('vertices', 0):9d}"
        f"{entry['height']:8.3f}{item['heightM']:8.2f}{width:7.2f}{depth:7.2f}{item['footprintW']:6.2f}{item['footprintD']:6.2f}"
        f"{reach:6.2f}{len(entry['hull']):6d}{entry['submeshes']:5d}{stats.get('texturePx', 0):7d}"
    )


def _stderr(message):
    print(message, file=sys.stderr)


def generate(items, sources, out, glb_dir, only=None, force=False, log=print, warn=_stderr):
    """
    Builds [only] (default: every item) into a stage, checks every model, self-tests the finished tree, then syncs it
    into [out]. Returns the errors; on any error [out] is left as it was. Items not rebuilt keep their files and entries.
    """
    ids = [item["id"] for item in items]
    errors = [f"{p['where']}: {p['message']}" for p in model_sources.validate(sources, ids, FACTORIES) if p["level"] == "error"]
    if errors:
        return errors
    existing = read_meta(out)
    wanted = list(ids) if only is None else [i for i in ids if i in set(only)]
    unknown = sorted(set(only or ()) - set(ids))
    if unknown:
        return [f"{', '.join(unknown)}: not in the catalog"]
    for type_id in ids:
        if type_id not in wanted and not has_outputs(out, type_id, existing.get(type_id)):
            log(f"note: {type_id} has no model yet, so it's built too")
            wanted.append(type_id)
    by_id = {item["id"]: item for item in items}
    results = {}
    warnings = []
    with tempfile.TemporaryDirectory(prefix="gaia-models-") as tmp:
        stage = os.path.join(tmp, "stage")
        candidate = os.path.join(tmp, "candidate")
        for directory in sync.DIRS:
            os.makedirs(os.path.join(stage, directory))
        for type_id in ids:
            if type_id not in wanted:
                continue
            try:
                results[type_id] = build_item(by_id[type_id], sources["models"][type_id], stage, glb_dir)
            except (OSError, ValueError, KeyError) as e:
                errors.append(f"{type_id}: {e}")
        if errors:
            return errors
        models = {}
        report = [
            f"{'id':11}{'src':>8}{'tris':>9}{'verts':>9}{'height':>8}{'catalog':>8}{'width':>7}{'depth':>7}{'fp W':>6}{'fp D':>6}"
            f"{'over':>6}{'hull':>6}{'subs':>5}{'tex px':>7}"
        ]
        for item in items:
            type_id = item["id"]
            if type_id in results:
                result = results[type_id]
                entry, reach, stats = result["meta"], result["reach"], result["stats"]
                warnings += [f"{type_id}: {w}" for w in result["warnings"]]
            else:
                entry = existing[type_id]
                reach = overhang_points(gmesh_points(os.path.join(out, "models", f"{type_id}.gmesh")), item)
                stats = {}
            models[type_id] = entry
            failed, warned = check(item, entry, reach)
            errors += failed
            warnings += warned
            if type_id in results:
                report.append(report_line(type_id, item, entry, stats, reach))
        if errors:
            return errors
        assemble(items, models, results, stage, out, candidate)
        errors += self_test(items, candidate, log)
        if errors:
            return errors
        size = sum(
            os.path.getsize(os.path.join(candidate, d, name)) for d in sync.DIRS for name in os.listdir(os.path.join(candidate, d))
        )
        steps = sync.sync(candidate, out, force)
    for warning in warnings:
        warn(f"warning: {warning}")
    total = sum(entry["triangles"] for entry in models.values())
    report.append(f"total: {len(items)} models, {total} triangles, {size} bytes; rebuilt {len(results)}")
    report.append(f"assets: {len(steps['write'])} written, {len(steps['delete'])} deleted, {len(steps['same'])} unchanged")
    log("\n".join(report))
    return errors


def _power_of_two(n):
    return n > 0 and n & (n - 1) == 0


def self_test(items, out, log=print):
    """
    Re-reads every output: magic, version, counts, index ranges, submeshes and bounds against `meta.json`, hull sizes,
    thumbnails, palettes, and each imported model's textures.
    """
    models_dir = os.path.join(out, "models")
    errors = []
    try:
        with open(os.path.join(models_dir, "meta.json")) as f:
            data = json.load(f)
    except (OSError, ValueError) as e:
        return [f"meta.json: {e}"]
    if data.get("schema") != META_SCHEMA or data.get("version") not in META_VERSIONS:
        return [f"meta.json: schema {data.get('schema')!r} version {data.get('version')!r}"]
    meta = data["models"]
    for name in ("palette.png", "palette_baked.png"):
        with Image.open(os.path.join(models_dir, name)) as image:
            if image.size != (palette.SIZE, palette.SIZE):
                errors.append(f"{name}: {image.size}")
    ids = [item["id"] for item in items]
    for type_id in meta:
        if type_id not in ids:
            errors.append(f"{type_id}: in meta.json but not in the catalog")
    for type_id in ids:
        entry = meta.get(type_id)
        if entry is None:
            errors.append(f"{type_id}: not in meta.json")
            continue
        path = os.path.join(models_dir, f"{type_id}.gmesh")
        try:
            with open(path, "rb") as f:
                model = gmesh.decode(f.read(), path)
        except (OSError, ValueError) as e:
            errors.append(str(e))
            continue
        if model["index_count"] != entry["triangles"] * 3:
            errors.append(f"{type_id}: {model['index_count']} indices for {entry['triangles']} triangles")
        if model["indices"] and max(model["indices"]) >= model["vertices"]:
            errors.append(f"{type_id}: an index past its {model['vertices']} vertices")
        if len(model["submeshes"]) != entry["submeshes"]:
            errors.append(f"{type_id}: {len(model['submeshes'])} submeshes")
        slots = {material for material, _, _ in model["submeshes"]}
        if not slots <= set(gmesh.MATERIALS):
            errors.append(f"{type_id}: material slots {sorted(slots)}")
        if (gmesh.TRANSPARENT in slots) != bool(entry.get("alphaTexture")):
            errors.append(f"{type_id}: a see-through part needs an alphaTexture, and an alphaTexture needs the part")
        if entry.get("texture") and gmesh.OPAQUE not in slots:
            errors.append(f"{type_id}: a texture with no opaque part")
        expected = entry["min"] + entry["max"]
        if any(abs(a - b) > 1e-5 for a, b in zip(model["bounds"], expected)):
            errors.append(f"{type_id}: bounds {model['bounds']} against meta.json's {expected}")
        if not 4 <= len(entry["hull"]) <= hull.MAX_POINTS:
            errors.append(f"{type_id}: {len(entry['hull'])} hull points")
        for key, prefix, modes in (("texture", f"{type_id}.tex.", ("RGB",)), ("alphaTexture", f"{type_id}.alpha.", ("RGBA",))):
            name = entry.get(key)
            if not name:
                continue
            if not name.startswith(prefix) or not sync.PATTERNS["models"].fullmatch(name):
                errors.append(f"{type_id}: {key} {name!r}")
                continue
            try:
                with Image.open(os.path.join(models_dir, name)) as image:
                    width, height = image.size
                    mode = image.mode
            except OSError as e:
                errors.append(f"{type_id}: {name}: {e}")
                continue
            if width != height or not _power_of_two(width) or width > MAX_TEXTURE_PX or mode not in modes:
                errors.append(f"{type_id}: {name} is {width}×{height} {mode}")
        try:
            with Image.open(os.path.join(out, "thumbs", f"{type_id}.png")) as image:
                if image.size != (thumbs.OUTPUT_PX, thumbs.OUTPUT_PX) or image.mode != "RGBA":
                    errors.append(f"{type_id}: thumbnail {image.size} {image.mode}")
        except OSError as e:
            errors.append(f"{type_id}: thumbnail: {e}")
    log(f"self-test: {len(ids)} models read, {len(errors)} problems")
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", default=os.path.join(ASSETS, "catalog", "catalog.json"))
    parser.add_argument("--sources", default=os.path.join(DESIGN_MODELS, "sources.json"))
    parser.add_argument("--glb-dir", default=DESIGN_MODELS, help="where the imported GLBs are")
    parser.add_argument("--out", default=ASSETS)
    parser.add_argument("--only", help="ids to rebuild, comma-separated; every other model keeps its files")
    parser.add_argument("--force", action="store_true", help="write every file, even one that only differs in bytes")
    parser.add_argument("--self-test", action="store_true", help="re-read what's in --out instead of building")
    args = parser.parse_args()
    with open(args.catalog, encoding="utf-8") as f:
        items = json.load(f)["items"]
    if args.self_test:
        errors = self_test(items, args.out)
    else:
        with open(args.sources, encoding="utf-8") as f:
            sources = json.load(f)
        only = [i.strip() for i in args.only.split(",") if i.strip()] if args.only else None
        errors = generate(items, sources, args.out, args.glb_dir, only, args.force)
    for error in errors:
        print(f"error: {error}", file=sys.stderr)
    return 1 if errors else 0


if __name__ == "__main__":
    sys.exit(main())
