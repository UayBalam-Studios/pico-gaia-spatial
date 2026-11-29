#!/usr/bin/env python3
"""Compares the catalog with PRD §6.3 (Phase 8 release checks, docs/maintenance.md): ids and order, names, groups,
kinds, container insets, notes, footprints, heights, model scales, prices per region, swatches, buy-link labels and
terms, and the new items' descriptions. Prints every difference; exits 1 if there is one, unless docs/PROGRESS.md
records a content pass for this exact file (its SHA-256), as the catalog editor writes one. Then the differences print
as INFO and it exits 0. NOTE lines flag imported models with no credit or license, and items whose words are missing in one
of the app's other languages (`text_<language>.json`, next to the catalog). Python stdlib only."""
import argparse
import glob
import hashlib
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
COLUMNS = 13
REGIONS = ("MXN", "USD", "GBP")
CONTENT_PASS = re.compile(r"^- \*\*Content pass (\d{4}-\d{2}-\d{2}):\*\* `catalog\.json` SHA-256 `([0-9a-f]{64})`\.", re.M)


def section_6_3(prd):
    start = prd.index("### 6.3 ")
    end = prd.index("\n### ", start + 1)
    return prd[start:end]


def prd_items(section):
    """§6.3's table: one row per item, in catalog order."""
    items = []
    for line in section.splitlines():
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if len(cells) != COLUMNS or not cells[0].isdigit():
            continue
        _, item_id, name, group, kind, note, footprint, height, scale, mxn, usd, gbp, swatch = cells
        width, depth = (float(v) for v in footprint.split("×"))
        item = {
            "id": item_id,
            "name": name,
            "group": group,
            "kind": kind.split(" ")[0],
            "note": note,
            "footprintW": width,
            "footprintD": depth,
            "heightM": float(height),
            "modelScale": float(scale),
            "price": dict(zip(REGIONS, (int(v.replace(",", "")) for v in (mxn, usd, gbp)))),
            "swatch": swatch.strip("`"),
        }
        inset = re.search(r"insetM ([\d.]+), surfaceY ([\d.]+)", kind)
        if inset:
            item["insetM"], item["surfaceY"] = float(inset.group(1)), float(inset.group(2))
        items.append(item)
    return items


def prd_links(section):
    """The "Links" list: label → termEs, with `termEnGb` where given."""
    block = section.split("Links (", 1)[1].split("\nDescriptions", 1)[0]
    links = {}
    for line in block.splitlines():
        m = re.match(r"^- (\w+): (.+)$", line)
        if not m:
            continue
        entries = []
        for part in m.group(2).split("; "):
            gb = re.search(r'\(`termEnGb` "([^"]+)"\)', part)
            label, term = (s.strip() for s in re.sub(r"\s*\(`termEnGb` [^)]*\)", "", part).split("→"))
            entry = {"label": label, "termEs": term}
            if gb:
                entry["termEnGb"] = gb.group(1)
            entries.append(entry)
        links[m.group(1)] = entries
    return links


def prd_descriptions(section):
    """The new items' descriptions (the other 14 come verbatim from the web planner, not the PRD)."""
    block = section.split("Descriptions for the new items", 1)[1]
    return {m.group(1): m.group(2) for m in re.finditer(r'^- (\w+): "(.+)"$', block, re.M)}


def compare(prd_text, catalog):
    section = section_6_3(prd_text)
    expected = prd_items(section)
    links = prd_links(section)
    descriptions = prd_descriptions(section)
    actual = catalog["items"]
    problems = []
    if [i["id"] for i in expected] != [i["id"] for i in actual]:
        problems.append(f"ids or order differ: PRD {[i['id'] for i in expected]} vs catalog {[i['id'] for i in actual]}")
    by_id = {i["id"]: i for i in actual}
    for want in expected:
        have = by_id.get(want["id"])
        if have is None:
            continue
        for key, value in want.items():
            if have.get(key) != value:
                problems.append(f"{want['id']}.{key}: PRD {value!r}, catalog {have.get(key)!r}")
        for key in ("insetM", "surfaceY"):
            if key in have and key not in want:
                problems.append(f"{want['id']}.{key}: catalog {have[key]!r}, not in the PRD")
        if links.get(want["id"]) != have.get("links"):
            problems.append(f"{want['id']}.links: PRD {links.get(want['id'])!r}, catalog {have.get('links')!r}")
        if want["id"] in descriptions and have.get("desc") != descriptions[want["id"]]:
            problems.append(f"{want['id']}.desc: PRD {descriptions[want['id']]!r}, catalog {have.get('desc')!r}")
    return expected, problems


def content_passes(progress_text):
    """The content passes docs/PROGRESS.md records: catalog SHA-256 → date."""
    return {m.group(2): m.group(1) for m in CONTENT_PASS.finditer(progress_text)}


def notes(sources):
    """What a person should check about the models' origins (docs/store/attribution.md)."""
    models = (sources or {}).get("models") or {}
    imported = [i for i, entry in models.items() if isinstance(entry, dict) and entry.get("source") == "glb"]
    lines = [f"{i}: imported model with no credit or license in design/models/sources.json" for i in imported
             if not (models[i].get("credit") and models[i].get("license"))]
    if imported:
        lines.append(f"{len(imported)} imported models: check docs/store/attribution.md")
    return lines


def text_notes(catalog, folder):
    """Where the catalog's other languages (`text_<language>.json`) don't match it; the app shows English there."""
    lines = []
    links = {item["id"]: len(item.get("links") or []) for item in catalog["items"]}
    for path in sorted(glob.glob(os.path.join(glob.escape(folder), "text_*.json"))):
        name = os.path.basename(path)
        try:
            with open(path, encoding="utf-8") as f:
                items = json.load(f)["items"]
        except (OSError, ValueError, KeyError):
            lines.append(f"{name}: can't be read")
            continue
        for item_id, count in links.items():
            text = items.get(item_id)
            if text is None:
                lines.append(f"{name}: no words for {item_id}")
                continue
            blank = [key for key in ("name", "note", "desc") if not str(text.get(key) or "").strip()]
            if blank:
                lines.append(f"{name}: {item_id} has no {', '.join(blank)}")
            if len(text.get("links") or []) != count:
                lines.append(f"{name}: {item_id} has {len(text.get('links') or [])} link labels, the catalog {count}")
        lines.extend(f"{name}: {item_id} isn't in the catalog" for item_id in items if item_id not in links)
    return lines


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--prd", default=os.path.join(ROOT, "docs", "PRD.md"))
    parser.add_argument("--catalog", default=os.path.join(ROOT, "app", "src", "main", "assets", "catalog", "catalog.json"))
    parser.add_argument("--progress", default=os.path.join(ROOT, "docs", "PROGRESS.md"))
    parser.add_argument("--sources", default=os.path.join(ROOT, "design", "models", "sources.json"))
    args = parser.parse_args()
    with open(args.prd, encoding="utf-8") as f:
        prd_text = f.read()
    with open(args.catalog, "rb") as f:
        raw = f.read()
    catalog = json.loads(raw.decode("utf-8"))
    expected, problems = compare(prd_text, catalog)
    try:
        with open(args.progress, encoding="utf-8") as f:
            recorded = content_passes(f.read())
    except OSError:
        recorded = {}
    try:
        with open(args.sources, encoding="utf-8") as f:
            sources = json.load(f)
    except (OSError, ValueError):
        sources = None
    date = recorded.get(hashlib.sha256(raw).hexdigest())
    accepted = bool(problems) and date is not None
    for problem in problems:
        print("INFO" if accepted else "DIFF", problem)
    for line in notes(sources) + text_notes(catalog, os.path.dirname(os.path.abspath(args.catalog))):
        print("NOTE", line)
    summary = f"{len(expected)} items in §6.3, {len(catalog['items'])} in the catalog, {len(problems)} differences"
    print(summary + (f", accepted by the content pass recorded on {date}" if accepted else ""))
    sys.exit(1 if problems and not accepted else 0)


if __name__ == "__main__":
    main()
