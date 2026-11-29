"""
The catalog file (DATA-01): load, validate, format and the D-19 prices. Python's stdlib only.

[validate] mirrors `CatalogCodec.kt` (FR-01): any error it reports is one the app would fail the whole catalog on. The shared
cases in `core/src/test/resources/catalog/fr01_cases.json` run against both, so the two can't drift. [lint] adds what the codec
doesn't check but the app relies on. [format] writes the file in its hand-made layout, so an unchanged catalog saves
byte for byte.
"""
import hashlib
import json
import math
import re

SCHEMA = "gaia.catalog"
VERSION = 1
MAX_ITEMS = 64
MAX_LINKS = 2
MIN_FOOTPRINT_M = 0.10
MAX_FOOTPRINT_M = 10.0
MAX_HEIGHT_M = 4.0
MAX_SCALE = 2.0
MAX_INSET_M = 0.5
MAX_SURFACE_M = 1.0
MAX_PRICE = 2**31 - 1
ID = re.compile(r"[a-z]{3,16}")
SWATCH = re.compile(r"#[0-9a-f]{6}")
GROUPS = ("PLANTS", "STRUCTURES")
KINDS = ("PLANT", "STRUCTURE", "CONTAINER", "FENCE", "GROUND")
REGIONS = ("MXN", "USD", "GBP")
CONTAINER = "CONTAINER"
FENCE_ID = "fencepanel"  # FenceConfig.TYPE_ID: "Fence this edge" uses this item, and its footprintW is the panel length (FR-19).
FENCE_KIND = "FENCE"

# The keys [format] writes, in its order. Anything else on an item is kept, after the prices.
ITEM_KEYS = (
    "id", "group", "kind", "name", "note", "desc", "footprintW", "footprintD", "heightM", "modelScale", "insetM", "surfaceY",
    "swatch", "price", "links",
)
LINK_KEYS = ("label", "termEs", "termEnGb")


def problem(level, where, message):
    return {"level": level, "where": where, "message": message}


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def sha256(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def d19(mxn):
    """USD and GBP from MXN (D-19): MXN ÷ 18.4 and ÷ 24.5, rounded half up, in exact integer arithmetic."""
    return (20 * mxn + 184) // 368, (20 * mxn + 245) // 490


def _number(value):
    """[value] as a finite float, or None. JSON booleans aren't numbers to the codec."""
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        return None
    value = float(value)
    return value if math.isfinite(value) else None


def _text(value):
    return value if isinstance(value, str) else None


def validate(catalog):
    """Every error `CatalogCodec.parse` fails on, as problems with the codec's field names (`items[3].heightM`)."""
    problems = []

    def error(where, message):
        problems.append(problem("error", where, message))

    if not isinstance(catalog, dict):
        error("file", "not a JSON object")
        return problems
    if catalog.get("schema") != SCHEMA:
        error("schema", f"expected {SCHEMA}, got {catalog.get('schema')!r}")
    version = catalog.get("version")
    if isinstance(version, bool) or version != VERSION or not isinstance(version, int):
        error("version", f"expected {VERSION}, got {version!r}")
    items = catalog.get("items")
    if items is None:
        items = []
    if not isinstance(items, list):
        error("items", "not a list")
        return problems
    if not 1 <= len(items) <= MAX_ITEMS:
        error("items", f"expected 1–{MAX_ITEMS}, got {len(items)}")
    seen = set()
    for index, item in enumerate(items):
        where = f"items[{index}]"
        if not isinstance(item, dict):
            error(where, "not a JSON object")
            continue
        _validate_item(where, item, error)
        item_id = item.get("id")
        if isinstance(item_id, str):
            if item_id in seen:
                error("id", f"duplicate {item_id}")
            seen.add(item_id)
    return problems


def _validate_item(where, item, error):
    item_id = item.get("id")
    if not isinstance(item_id, str) or not ID.fullmatch(item_id):
        error(f"{where}.id", f"invalid {item_id!r}: 3–16 lowercase letters")
    if item.get("group") not in GROUPS:
        error(f"{where}.group", f"invalid {item.get('group')!r}")
    kind = item.get("kind")
    if kind not in KINDS:
        error(f"{where}.kind", f"invalid {kind!r}")
    for key in ("footprintW", "footprintD"):
        value = _number(item.get(key))
        if value is None or not MIN_FOOTPRINT_M <= value <= MAX_FOOTPRINT_M:
            error(f"{where}.{key}", f"out of range: {item.get(key)!r} (0.10–10 m)")
    height = _number(item.get("heightM"))
    if height is None or not 0 < height <= MAX_HEIGHT_M:
        error(f"{where}.heightM", f"out of range: {item.get('heightM')!r} (above 0, up to 4 m)")
    scale = _number(item.get("modelScale"))
    if scale is None or not 0 < scale <= MAX_SCALE:
        error(f"{where}.modelScale", f"out of range: {item.get('modelScale')!r} (above 0, up to 2)")
    swatch = item.get("swatch")
    if not isinstance(swatch, str) or not SWATCH.fullmatch(swatch):
        error(f"{where}.swatch", f"invalid {swatch!r}: #rrggbb in lowercase")
    for key, limit in (("insetM", MAX_INSET_M), ("surfaceY", MAX_SURFACE_M)):
        raw = item.get(key)
        value = _number(raw)
        if kind == CONTAINER:
            if value is None or not 0 <= value <= limit:
                error(f"{where}.{key}", f"out of range: {raw!r} (0–{limit} m for a container)")
        elif raw is not None and value is None:
            error(f"{where}.{key}", f"not a number: {raw!r}")
    name = item.get("name")
    if not isinstance(name, str) or not name.strip():
        error(f"{where}.name", "missing")
    for key in ("note", "desc"):
        if item.get(key) is not None and _text(item.get(key)) is None:
            error(f"{where}.{key}", "not text")
    price = item.get("price")
    if not isinstance(price, dict):
        price = {}
    for region in REGIONS:
        value = price.get(region)
        if isinstance(value, bool) or not isinstance(value, int) or not 0 <= value <= MAX_PRICE:
            error(f"{where}.price.{region}", f"invalid {value!r}: a whole number, 0 or more")
    links = item.get("links")
    if not isinstance(links, list):
        links = []
    if not 1 <= len(links) <= MAX_LINKS:
        error(f"{where}.links", f"expected 1–{MAX_LINKS}, got {len(links)}")
    for i, link in enumerate(links):
        if not isinstance(link, dict):
            error(f"{where}.links[{i}]", "not a JSON object")
            continue
        for key in ("label", "termEs"):
            value = link.get(key)
            if not isinstance(value, str) or not value.strip():
                error(f"{where}.links[{i}].{key}", "missing")
        british = link.get("termEnGb")
        if british is not None and not isinstance(british, str):
            error(f"{where}.links[{i}].termEnGb", "not text")


def lint(catalog):
    """What the codec accepts but the app or DATA-01 doesn't: run after [validate] finds no errors."""
    problems = []
    items = catalog.get("items") or []
    order = [GROUPS.index(item.get("group")) for item in items if item.get("group") in GROUPS]
    if order != sorted(order):
        problems.append(problem("error", "items", "groups out of order: PLANTS first, then STRUCTURES (DATA-01)"))
    ids = [item.get("id") for item in items]
    if FENCE_ID not in ids:
        problems.append(problem("warning", "items", f"no fence panel: \"Fence this edge\" needs the id {FENCE_ID} (FR-19)"))
    for index, item in enumerate(items):
        where = item.get("id") or f"items[{index}]"
        kind = item.get("kind")
        if item.get("id") == FENCE_ID and kind != FENCE_KIND:
            problems.append(problem("warning", f"{where}.kind", "the fence panel should be kind FENCE (FR-19)"))
        if (kind == "PLANT") != (item.get("group") == "PLANTS"):
            problems.append(problem("warning", f"{where}.group", f"kind {kind} in group {item.get('group')}"))
        if kind == CONTAINER:
            inset = _number(item.get("insetM")) or 0.0
            surface = _number(item.get("surfaceY")) or 0.0
            w = _number(item.get("footprintW")) or 0.0
            d = _number(item.get("footprintD")) or 0.0
            if inset * 2 >= min(w, d):
                problems.append(problem("warning", f"{where}.insetM", "the inset leaves no inner area, so no plant counts as inside"))
            height = _number(item.get("heightM")) or 0.0
            if surface > height:
                problems.append(problem("warning", f"{where}.surfaceY", "the soil surface is above the item's height"))
        price = item.get("price") or {}
        mxn = price.get("MXN")
        if isinstance(mxn, int) and not isinstance(mxn, bool):
            usd, gbp = d19(mxn)
            if (price.get("USD"), price.get("GBP")) != (usd, gbp):
                problems.append(
                    problem("info", f"{where}.price", f"D-19 from MXN {mxn} gives USD {usd} and GBP {gbp}")
                )
    return problems


def _decimal2(value):
    """Footprints, heights, insets and surfaces: two decimals as the file writes them, or every digit they need."""
    value = float(value)
    return f"{value:.2f}" if round(value, 2) == value else repr(value)


def _text_json(value):
    return json.dumps(value, ensure_ascii=False)


def _link_json(link):
    keys = [k for k in LINK_KEYS if k in link and not (k == "termEnGb" and not link[k])]
    keys += [k for k in link if k not in LINK_KEYS]
    return "{" + ",".join(f"{_text_json(k)}:{json.dumps(link[k], ensure_ascii=False)}" for k in keys) + "}"


def format_catalog(catalog):
    """The catalog in its hand-made layout: four or five lines per item, a link per line, characters as they are."""
    lines = [f'{{"schema":{_text_json(catalog["schema"])},"version":{catalog["version"]},"items":[']
    items = catalog["items"]
    for n, item in enumerate(items):
        head = [f'"id":{_text_json(item["id"])}', f'"group":{_text_json(item["group"])}', f'"kind":{_text_json(item["kind"])}',
                f'"name":{_text_json(item["name"])}', f'"note":{_text_json(item.get("note") or "")}']
        lines.append("  {" + ",".join(head) + ",")
        lines.append(f'   "desc":{_text_json(item.get("desc") or "")},')
        sizes = [f'"footprintW":{_decimal2(item["footprintW"])}', f'"footprintD":{_decimal2(item["footprintD"])}',
                 f'"heightM":{_decimal2(item["heightM"])}', f'"modelScale":{repr(float(item["modelScale"]))}']
        if item["kind"] == CONTAINER:
            sizes += [f'"insetM":{_decimal2(item["insetM"])}', f'"surfaceY":{_decimal2(item["surfaceY"])}']
        lines.append("   " + ",".join(sizes) + ",")
        price = item["price"]
        prices = ",".join(f'"{region}":{int(price[region])}' for region in REGIONS)
        lines.append(f'   "swatch":{_text_json(item["swatch"])},"price":{{{prices}}},')
        extra = [k for k in item if k not in ITEM_KEYS]
        if extra:
            lines.append("   " + ",".join(f"{_text_json(k)}:{json.dumps(item[k], ensure_ascii=False)}" for k in extra) + ",")
        links = [_link_json(link) for link in item["links"]]
        end = "]}" + ("," if n < len(items) - 1 else "")
        for i, link in enumerate(links):
            prefix = '   "links":[' if i == 0 else "            "
            lines.append(prefix + link + (end if i == len(links) - 1 else ","))
    lines.append("]}")
    return "\n".join(lines) + "\n"


def blank_item(item_id, group):
    """A new item with every field the file needs, for the editor to fill in."""
    return {
        "id": item_id, "group": group, "kind": "PLANT" if group == "PLANTS" else "STRUCTURE", "name": "", "note": "", "desc": "",
        "footprintW": 1.0, "footprintD": 1.0, "heightM": 1.0, "modelScale": 1.0, "swatch": "#8cc154",
        "price": {"MXN": 0, "USD": 0, "GBP": 0}, "links": [{"label": "", "termEs": ""}],
    }
