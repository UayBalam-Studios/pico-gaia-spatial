"""
Where each catalog item's model comes from: `design/models/sources.json` (tracked, never shipped). Python's stdlib only.

A "factory" entry names the seed its procedural factory runs with, pinned when the file was made, so reordering the catalog
never changes a procedural model (TECH-11). A "glb" entry names an imported file in `design/models/` and how to bring it in:
its scale, rotation, texture size and what each of its materials renders as.
"""
import json
import math
import re

SCHEMA = "gaia.modelsources"
VERSION = 1
SEED = 1337
FACTORY = "factory"
GLB = "glb"
RENDERS = ("opaque", "glass", "transparent", "hidden")
TEXTURE_SIZES = (256, 512, 1024, 2048)
DEFAULT_TEXTURE_SIZE = 1024
DEFAULT_JPEG_QUALITY = 88
MIN_JPEG_QUALITY = 50
MAX_JPEG_QUALITY = 95
MAX_SCALE = 1000.0
MAX_SEED = 0xFFFFFFFF
GLB_FILE = re.compile(r"([a-z]{3,16})\.(glb|gltf)")
FACTORY_KEYS = ("source", "seed")
GLB_KEYS = (
    "source", "file", "scale", "rotationDeg", "textureSize", "jpegQuality", "roughness", "metallic", "materials", "credit",
    "license", "sourceUrl",
)
MATERIAL_KEYS = ("name", "render", "doubleSided")


def problem(level, where, message):
    return {"level": level, "where": where, "message": message}


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def factory_entry(seed):
    return {"source": FACTORY, "seed": seed}


def glb_entry(item_id, extension="glb", materials=()):
    """A new import's settings: no scale, no rotation, a 1024-pixel atlas and what the file's materials suggest."""
    return {
        "source": GLB, "file": f"{item_id}.{extension}", "scale": 1.0, "rotationDeg": [0.0, 0.0, 0.0],
        "textureSize": DEFAULT_TEXTURE_SIZE, "jpegQuality": DEFAULT_JPEG_QUALITY, "roughness": None, "metallic": None,
        "materials": [dict(m) for m in materials], "credit": "", "license": "", "sourceUrl": "",
    }


def for_catalog(items, factory_ids):
    """The file for a catalog whose every item still has its procedural factory: seeds 1337 + catalog index (TECH-11)."""
    return {
        "schema": SCHEMA, "version": VERSION,
        "models": {item["id"]: factory_entry(SEED + i) for i, item in enumerate(items) if item["id"] in factory_ids},
    }


def _number(value):
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        return None
    value = float(value)
    return value if math.isfinite(value) else None


def validate_entry(item_id, entry, factory_ids):
    """Problems with one item's entry; `where` names the item."""
    problems = []

    def error(field, message):
        problems.append(problem("error", f"{item_id}.{field}" if field else item_id, message))

    if not isinstance(entry, dict):
        error("", "no model source")
        return problems
    source = entry.get("source")
    if source == FACTORY:
        if item_id not in factory_ids:
            error("source", "no procedural factory has this id: import a GLB for it")
        seed = entry.get("seed")
        if isinstance(seed, bool) or not isinstance(seed, int) or not 0 <= seed <= MAX_SEED:
            error("seed", f"invalid {seed!r}")
        return problems
    if source != GLB:
        error("source", f"invalid {source!r}: factory or glb")
        return problems
    match = GLB_FILE.fullmatch(entry.get("file") or "")
    if not match or match.group(1) != item_id:
        error("file", f"expected {item_id}.glb or {item_id}.gltf, got {entry.get('file')!r}")
    scale = _number(entry.get("scale"))
    if scale is None or not 0 < scale <= MAX_SCALE:
        error("scale", f"out of range: {entry.get('scale')!r} (above 0, up to {MAX_SCALE:g})")
    rotation = entry.get("rotationDeg")
    if not isinstance(rotation, list) or len(rotation) != 3 or any(_number(v) is None for v in rotation):
        error("rotationDeg", "expected three angles in degrees")
    if entry.get("textureSize") not in TEXTURE_SIZES:
        error("textureSize", f"expected one of {', '.join(map(str, TEXTURE_SIZES))}")
    quality = entry.get("jpegQuality")
    if isinstance(quality, bool) or not isinstance(quality, int) or not MIN_JPEG_QUALITY <= quality <= MAX_JPEG_QUALITY:
        error("jpegQuality", f"expected {MIN_JPEG_QUALITY}–{MAX_JPEG_QUALITY}")
    for key in ("roughness", "metallic"):
        value = entry.get(key)
        if value is not None and (_number(value) is None or not 0 <= value <= 1):
            error(key, "expected empty or 0–1")
    materials = entry.get("materials")
    if not isinstance(materials, list):
        error("materials", "expected a list")
        materials = []
    for i, material in enumerate(materials):
        if not isinstance(material, dict):
            error(f"materials[{i}]", "expected an object")
            continue
        if not isinstance(material.get("name"), str):
            error(f"materials[{i}].name", "expected text")
        if material.get("render") not in RENDERS:
            error(f"materials[{i}].render", f"expected one of {', '.join(RENDERS)}")
        if not isinstance(material.get("doubleSided"), bool):
            error(f"materials[{i}].doubleSided", "expected true or false")
    for key in ("credit", "license", "sourceUrl"):
        if not isinstance(entry.get(key, ""), str):
            error(key, "expected text")
    return problems


def validate(sources, item_ids, factory_ids):
    """Problems with the whole file against the catalog's ids."""
    problems = []
    if not isinstance(sources, dict) or sources.get("schema") != SCHEMA or sources.get("version") != VERSION:
        return [problem("error", "sources", f"expected {SCHEMA} version {VERSION}")]
    models = sources.get("models")
    if not isinstance(models, dict):
        return [problem("error", "sources.models", "expected an object")]
    for item_id in item_ids:
        if item_id not in models:
            problems.append(problem("error", item_id, "no model source: import a GLB for it"))
        else:
            problems += validate_entry(item_id, models[item_id], factory_ids)
    for item_id in models:
        if item_id not in item_ids:
            problems.append(problem("error", item_id, "a model source for an id the catalog doesn't have"))
    return problems


def _value(value):
    return json.dumps(value, ensure_ascii=False)


def _ordered(entry, keys):
    return [k for k in keys if k in entry] + [k for k in entry if k not in keys]


def format_sources(sources, item_ids=None):
    """Pretty-printed with the models in catalog order: a factory entry on one line, an import's settings a line each."""
    models = sources["models"]
    order = [i for i in (item_ids or []) if i in models] + [i for i in models if i not in (item_ids or [])]
    lines = ["{", f'  "schema": {_value(sources["schema"])},', f'  "version": {sources["version"]},', '  "models": {']
    for n, item_id in enumerate(order):
        entry = models[item_id]
        comma = "," if n < len(order) - 1 else ""
        if entry.get("source") != GLB:
            body = ", ".join(f"{_value(k)}: {_value(entry[k])}" for k in _ordered(entry, FACTORY_KEYS))
            lines.append(f"    {_value(item_id)}: {{{body}}}{comma}")
            continue
        lines.append(f"    {_value(item_id)}: {{")
        keys = _ordered(entry, GLB_KEYS)
        for i, key in enumerate(keys):
            end = "," if i < len(keys) - 1 else ""
            value = entry[key]
            if key == "materials" and value:
                lines.append(f'      "materials": [')
                for j, material in enumerate(value):
                    body = ", ".join(f"{_value(k)}: {_value(material[k])}" for k in _ordered(material, MATERIAL_KEYS))
                    lines.append(f"        {{{body}}}" + ("," if j < len(value) - 1 else ""))
                lines.append(f"      ]{end}")
            else:
                lines.append(f"      {_value(key)}: {_value(value)}{end}")
        lines.append(f"    }}{comma}")
    lines += ["  }", "}"]
    return "\n".join(lines) + "\n"
