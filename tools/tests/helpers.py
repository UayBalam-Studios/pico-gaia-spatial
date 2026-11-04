"""Paths and builders the tools' tests share."""
import copy
import json
import os
import shutil

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
CATALOG = os.path.join(ASSETS, "catalog", "catalog.json")
FROZEN_CATALOG = os.path.join(ROOT, "core", "src", "test", "resources", "catalog", "catalog_6_3.json")
FR01_CASES = os.path.join(ROOT, "core", "src", "test", "resources", "catalog", "fr01_cases.json")
SOURCES = os.path.join(ROOT, "design", "models", "sources.json")
PRD = os.path.join(ROOT, "docs", "PRD.md")


def read_json(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def read_text(path):
    with open(path, encoding="utf-8") as f:
        return f.read()


def patched(base, patch):
    """[base] with [patch]'s keys set; a key whose value is {"$delete": true} is removed (fr01_cases.json)."""
    result = copy.deepcopy(base)
    for key, value in (patch or {}).items():
        if isinstance(value, dict) and "$delete" in value:
            result.pop(key, None)
        else:
            result[key] = copy.deepcopy(value)
    return result


def case_catalog(cases, case):
    """The catalog one case of fr01_cases.json describes."""
    items = case["items"]
    if isinstance(items, str):
        count = int(items.split(" ")[0])
        items = [{"id": "itm" + chr(97 + i // 26) + chr(97 + i % 26)} for i in range(count)]
    result = patched(cases["base"], case.get("file"))
    result["items"] = [patched(cases["item"], patch) for patch in items]
    return result


def copy_assets(target):
    """A copy of the shipped models and thumbnails, for a test to build into."""
    for directory in ("models", "thumbs"):
        shutil.copytree(os.path.join(ASSETS, directory), os.path.join(target, directory))
    return target
