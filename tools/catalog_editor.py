#!/usr/bin/env python3
"""
Gaia's catalog editor: a local web page to change the catalog and replace its 3D models (docs/maintenance.md).

    tools/.venv/bin/python3 tools/catalog_editor.py --open

It serves http://127.0.0.1:<port>/ to this computer only. Edits stay in a draft (tools/out/editor/, git-ignored) until
Publish, which validates everything (FR-01, the model checks), rebuilds the changed models through gen_models.py, and only
then writes catalog.json, design/models/sources.json, the GLBs and the app's assets. Nothing it does reaches the network.
Stdlib, plus the Pillow in tools/.venv that gen_models.py already uses.
"""
import argparse
import datetime
import hashlib
import json
import os
import re
import secrets
import shutil
import sys
import tempfile
import threading
import traceback
import webbrowser
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import unquote, urlsplit

TOOLS = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, TOOLS)

try:
    import PIL  # noqa: F401
except ImportError:
    print(
        "The catalog editor needs Pillow, as gen_models.py does. On a fresh clone:\n"
        "  python3 -m venv tools/.venv && tools/.venv/bin/pip install -r tools/requirements.txt\n"
        "then run it with tools/.venv/bin/python3 tools/catalog_editor.py",
        file=sys.stderr,
    )
    sys.exit(1)

import check_catalog  # noqa: E402
import gen_models  # noqa: E402
from models import catalog_io, gltf, imported, sources as model_sources, sync  # noqa: E402

DEFAULT_PORT = 8770
MAX_UPLOAD_BYTES = 95 * 1024 * 1024  # GitHub refuses files over 100 MB
WARN_UPLOAD_BYTES = 50 * 1024 * 1024  # GitHub warns over 50 MB
MAX_JSON_BYTES = 2 * 1024 * 1024
KEEP_BUILDS = 5
APK_BUDGET_BYTES = 60 * 1024 * 1024  # PERF-11
PREVIEW_MAX_TRIANGLES = 250_000  # PreviewConfig.MAX_TRIS: past it the 3D preview shows boxes
GARDEN_TRIANGLES = 300_000  # PERF-07: the garden's budget with 200 items
SIZE_STEP_M = 0.05
WEB = os.path.join(TOOLS, "catalog_editor_web")
STATIC = {"app.js": "text/javascript", "viewer.js": "text/javascript", "style.css": "text/css"}
ID = re.compile(r"[a-z]{3,16}")
BUILD_KEY = re.compile(r"[a-z]{3,16}-[0-9a-f]{16}")
BUILD_FILE = re.compile(r"(models/[a-z]{3,16}\.(gmesh|tex\.jpg|tex\.png|alpha\.png)|thumbs/[a-z]{3,16}\.png)")
ASSET_FILE = {"models": re.compile(r"[a-z]{3,16}\.(gmesh|tex\.jpg|tex\.png|alpha\.png)|palette(_baked)?\.png"),
              "thumbs": re.compile(r"[a-z]{3,16}\.png")}
TYPES = {".gmesh": "application/octet-stream", ".png": "image/png", ".jpg": "image/jpeg"}
CONTENT_PASSES = "## Content passes"


class Problem(Exception):
    def __init__(self, status, message, problems=None):
        super().__init__(message)
        self.status = status
        self.problems = problems or [{"level": "error", "where": "", "message": message}]


def _sha(data):
    return hashlib.sha256(data).hexdigest()


def _file_sha(path):
    try:
        with open(path, "rb") as f:
            return _sha(f.read())
    except OSError:
        return None


def _read_json(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def _copy(value):
    return json.loads(json.dumps(value))


class Paths:
    def __init__(self, root):
        self.root = os.path.abspath(root)
        self.assets = os.path.join(self.root, "app", "src", "main", "assets")
        self.catalog = os.path.join(self.assets, "catalog", "catalog.json")
        self.design = os.path.join(self.root, "design", "models")
        self.sources = os.path.join(self.design, "sources.json")
        self.prd = os.path.join(self.root, "docs", "PRD.md")
        self.progress = os.path.join(self.root, "docs", "PROGRESS.md")
        self.work = os.path.join(self.root, "tools", "out", "editor")
        self.uploads = os.path.join(self.work, "uploads")
        self.builds = os.path.join(self.work, "build")
        self.draft = os.path.join(self.work, "draft.json")
        self.fixtures = [os.path.join(self.root, "core", "src", "test", "resources", "plan"),
                         os.path.join(self.root, "app", "src", "debug", "assets", "fixtures")]


class Editor:
    """The draft, the builds and publishing. Every method that changes something runs under [lock]."""

    def __init__(self, root):
        self.paths = Paths(root)
        self.lock = threading.RLock()
        self.scenes = {}
        for directory in (self.paths.uploads, self.paths.builds):
            os.makedirs(directory, exist_ok=True)
        self.draft = self._load_draft()

    # The published files and the draft.

    def published(self):
        return {"catalog": _read_json(self.paths.catalog), "sources": _read_json(self.paths.sources)}

    def disk_shas(self):
        return {"catalog": _file_sha(self.paths.catalog), "sources": _file_sha(self.paths.sources)}

    def _fresh_draft(self):
        published = self.published()
        return {"revision": 1, "base": self.disk_shas(), "catalog": published["catalog"], "sources": published["sources"],
                "uploads": {}}

    def _load_draft(self):
        try:
            draft = _read_json(self.paths.draft)
            if {"revision", "base", "catalog", "sources", "uploads"} <= set(draft):
                return draft
        except (OSError, ValueError):
            pass
        draft = self._fresh_draft()
        self._save_draft(draft)
        return draft

    def _save_draft(self, draft):
        sync.write_file(self.paths.draft, json.dumps(draft, ensure_ascii=False, indent=1).encode("utf-8"))

    def disk_changed(self):
        return self.draft["base"] != self.disk_shas()

    def changed(self):
        """Whether the draft differs from what's published."""
        published = self.published()
        return (self.draft["catalog"] != published["catalog"] or self.draft["sources"] != published["sources"]
                or bool(self.draft["uploads"]))

    def put_draft(self, body):
        with self.lock:
            if body.get("revision") != self.draft["revision"]:
                raise Problem(HTTPStatus.CONFLICT, "The draft changed in another tab: reload the page")
            catalog, model_sources_file = body.get("catalog"), body.get("sources")
            if not isinstance(catalog, dict) or not isinstance(model_sources_file, dict):
                raise Problem(HTTPStatus.BAD_REQUEST, "catalog and sources must be objects")
            ids = [i.get("id") for i in catalog.get("items") or [] if isinstance(i, dict)]
            uploads = {i: u for i, u in self.draft["uploads"].items() if i in ids}
            self.draft = dict(self.draft, revision=self.draft["revision"] + 1, catalog=catalog, sources=model_sources_file,
                              uploads=uploads)
            self._save_draft(self.draft)
            return {"revision": self.draft["revision"], "problems": self.problems(), "differences": self.prd_differences()}

    def discard(self):
        with self.lock:
            revision = self.draft["revision"]
            self.draft = self._fresh_draft()
            self.draft["revision"] = revision + 1
            self._save_draft(self.draft)
            return {"revision": self.draft["revision"]}

    # Model files.

    def _source_path(self, item_id, entry):
        """Where an imported model's file is now: the draft's upload, or the published one in design/models."""
        upload = self.draft["uploads"].get(item_id)
        if upload:
            return os.path.join(self.paths.uploads, f"{upload['sha']}.{upload['ext']}")
        return os.path.join(self.paths.design, entry["file"])

    def _scene(self, path):
        sha = _file_sha(path)
        if sha is None:
            raise Problem(HTTPStatus.NOT_FOUND, f"{os.path.basename(path)} is missing: upload the model again")
        if sha not in self.scenes:
            with open(path, "rb") as f:
                self.scenes[sha] = gltf.load(f.read(), os.path.basename(path))
            while len(self.scenes) > KEEP_BUILDS:
                self.scenes.pop(next(iter(self.scenes)))
        return self.scenes[sha]

    def upload(self, item_id, filename, data):
        with self.lock:
            if not ID.fullmatch(item_id):
                raise Problem(HTTPStatus.BAD_REQUEST, f"invalid id {item_id!r}")
            extension = os.path.splitext(filename or "")[1].lower().lstrip(".")
            if extension not in ("glb", "gltf"):
                raise Problem(HTTPStatus.BAD_REQUEST, "Upload a .glb, or a .gltf with its data embedded: convert other formats in Blender")
            try:
                scene = gltf.load(data, filename)
            except gltf.GltfError as e:
                raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, str(e)) from None
            sha = _sha(data)
            path = os.path.join(self.paths.uploads, f"{sha}.{extension}")
            if not os.path.exists(path):
                sync.write_file(path, data)
            self.scenes[sha] = scene
            info = imported.inspect(scene)
            entry = model_sources.glb_entry(item_id, extension, gltf.material_settings(scene))
            previous = self.draft["sources"]["models"].get(item_id) or {}
            if previous.get("source") == model_sources.GLB:
                # Keep how the last file was turned, scaled, credited and sized: a re-export usually only fixes the mesh.
                for key in ("scale", "rotationDeg", "textureSize", "jpegQuality", "roughness", "metallic", "credit", "license",
                            "sourceUrl"):
                    if key in previous:
                        entry[key] = previous[key]
            warnings = list(info["warnings"])
            if len(data) > WARN_UPLOAD_BYTES:
                warnings.append(f"{len(data) / 1048576:.0f} MB: GitHub warns about files over 50 MB in a repository")
            self.draft["uploads"][item_id] = {"sha": sha, "ext": extension, "name": os.path.basename(filename), "bytes": len(data)}
            self._save_draft(self.draft)
            return {"sha": sha, "bytes": len(data), "inspect": info, "entry": entry, "warnings": warnings}

    def _item(self, item_id):
        for item in self.draft["catalog"].get("items") or []:
            if item.get("id") == item_id:
                return item
        raise Problem(HTTPStatus.NOT_FOUND, f"no item {item_id} in the draft")

    def _build_key(self, item, entry):
        relevant = {"entry": entry, "modelScale": item.get("modelScale"), "id": item.get("id")}
        if entry.get("source") == model_sources.GLB:
            relevant["file"] = _file_sha(self._source_path(item["id"], entry))
        return _sha(json.dumps(relevant, sort_keys=True).encode())[:16]

    def build(self, item_id):
        """Builds one item's model from the draft into the build cache and reports on it, as Publish would build it."""
        with self.lock:
            item = _copy(self._item(item_id))
            entry = _copy((self.draft["sources"].get("models") or {}).get(item_id))
            if not entry:
                raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, f"{item_id} has no model yet: upload a GLB")
            problems = model_sources.validate_entry(item_id, entry, gen_models.FACTORIES)
            if any(p["level"] == "error" for p in problems):
                raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, problems[0]["message"], problems)
            for key in ("footprintW", "footprintD", "heightM", "modelScale"):
                if catalog_io._number(item.get(key)) is None:
                    raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, f"{item_id}.{key} needs a number before the model can build")
            key = f"{item_id}-{self._build_key(item, entry)}"
            folder = os.path.join(self.paths.builds, key)
            info_path = os.path.join(folder, "info.json")
            if os.path.isfile(info_path):
                info = _read_json(info_path)
            else:
                info = self._build_into(item, entry, folder)
                info["key"] = key
                sync.write_file(info_path, json.dumps(info).encode())
                self._prune(item_id)
            info["problems"] = self._model_problems(item, info)
            return info

    def _build_into(self, item, entry, folder):
        stage = tempfile.mkdtemp(prefix=".stage-", dir=self.paths.builds)
        try:
            for directory in sync.DIRS:
                os.makedirs(os.path.join(stage, directory))
            try:
                if entry["source"] == model_sources.FACTORY:
                    result = gen_models.build_factory(item, entry, stage)
                else:
                    scene = self._scene(self._source_path(item["id"], entry))
                    result = imported.build(item, entry, stage, None, scene)
                    result.pop("points")
            except (gltf.GltfError, ValueError, KeyError, OSError) as e:
                raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, f"{item['id']}: {e}") from None
            files = gen_models.model_files(item["id"], result["meta"])
            sizes = {f: os.path.getsize(os.path.join(stage, f)) for f in files}
            # How far the parts below 0.5 m reach from the center, so the footprint check follows later catalog edits.
            low = [p for p in gen_models.gmesh_points(os.path.join(stage, "models", f"{item['id']}.gmesh")) if p[1] < gen_models.OVERHANG_Y_M]
            low_reach = [max(abs(p[0]) for p in low), max(abs(p[2]) for p in low)] if low else None
            if os.path.isdir(folder):
                shutil.rmtree(folder)
            os.replace(stage, folder)
        finally:
            if os.path.isdir(stage):
                shutil.rmtree(stage, ignore_errors=True)
        scale = float(item.get("modelScale", 1.0)) * float(entry.get("scale", 1.0) if entry["source"] == model_sources.GLB else 1.0)
        return {"id": item["id"], "meta": result["meta"], "lowReach": low_reach, "stats": result["stats"],
                "warnings": result["warnings"], "files": files, "sizes": sizes, "scale": scale, "source": entry["source"],
                "builtFor": {k: item.get(k) for k in ("heightM", "footprintW", "footprintD", "kind")}}

    def _model_problems(self, item, info):
        low = info.get("lowReach")
        width, depth = catalog_io._number(item.get("footprintW")), catalog_io._number(item.get("footprintD"))
        reach = 0.0 if not low or not width or not depth else max(low[0] / (width / 2), low[1] / (depth / 2))
        errors, warnings = gen_models.check(item, info["meta"], reach)
        problems = [{"level": "error", "where": item["id"], "message": m} for m in errors]
        problems += [{"level": "warning", "where": item["id"], "message": m} for m in warnings + info["warnings"]]
        return problems

    def _prune(self, item_id):
        builds = sorted(
            (os.path.join(self.paths.builds, n) for n in os.listdir(self.paths.builds) if n.startswith(f"{item_id}-")),
            key=os.path.getmtime,
        )
        for old in builds[:-KEEP_BUILDS]:
            shutil.rmtree(old, ignore_errors=True)

    def build_file(self, key, relative):
        if not BUILD_KEY.fullmatch(key) or not BUILD_FILE.fullmatch(relative):
            raise Problem(HTTPStatus.NOT_FOUND, "no such build file")
        path = os.path.join(self.paths.builds, key, relative)
        if not os.path.isfile(path):
            raise Problem(HTTPStatus.NOT_FOUND, "no such build file")
        return path

    def asset_file(self, directory, name):
        pattern = ASSET_FILE.get(directory)
        if pattern is None or not pattern.fullmatch(name):
            raise Problem(HTTPStatus.NOT_FOUND, "no such asset")
        path = os.path.join(self.paths.assets, directory, name)
        if not os.path.isfile(path):
            raise Problem(HTTPStatus.NOT_FOUND, "no such asset")
        return path

    # Checks.

    def problems(self):
        """Everything that blocks Publish (errors), and what a person should look at (warnings, info)."""
        catalog = self.draft["catalog"]
        items = catalog.get("items") if isinstance(catalog.get("items"), list) else []
        ids = [i.get("id") for i in items if isinstance(i, dict)]
        found = []
        for p in catalog_io.validate(catalog):
            match = re.match(r"items\[(\d+)\]\.?(.*)", p["where"])
            if match and int(match.group(1)) < len(ids):
                p = dict(p, where=f"{ids[int(match.group(1))] or 'items[' + match.group(1) + ']'}.{match.group(2)}".rstrip("."))
            found.append(p)
        if not any(p["level"] == "error" for p in found):
            found += catalog_io.lint(catalog)
        found += model_sources.validate(self.draft["sources"], [i for i in ids if isinstance(i, str)], gen_models.FACTORIES)
        models = self.draft["sources"].get("models") or {}
        for item_id in ids:
            entry = models.get(item_id)
            if isinstance(entry, dict) and entry.get("source") == model_sources.GLB:
                if not os.path.isfile(self._source_path(item_id, entry)):
                    found.append({"level": "error", "where": f"{item_id}.file", "message": "the model file is missing: upload it again"})
                if not (entry.get("credit") and entry.get("license")):
                    found.append({"level": "warning", "where": f"{item_id}.credit",
                                  "message": "no credit or license: docs/store/attribution.md needs them"})
        return found

    def prd_differences(self, catalog=None):
        try:
            with open(self.paths.prd, encoding="utf-8") as f:
                prd = f.read()
            _, differences = check_catalog.compare(prd, catalog or self.draft["catalog"])
            return differences
        except (OSError, ValueError, KeyError, IndexError) as e:
            return [f"PRD §6.3 couldn't be read: {e}"]

    def recorded_passes(self):
        try:
            with open(self.paths.progress, encoding="utf-8") as f:
                return check_catalog.content_passes(f.read())
        except OSError:
            return {}

    def fixture_uses(self):
        """Which fixture plans place each type: deleting a type hides their items."""
        uses = {}
        for folder in self.paths.fixtures:
            if not os.path.isdir(folder):
                continue
            for name in sorted(os.listdir(folder)):
                if name.endswith(".json"):
                    with open(os.path.join(folder, name), encoding="utf-8") as f:
                        text = f.read()
                    for type_id in set(re.findall(r'"type"\s*:\s*"([a-z]{3,16})"', text)):
                        uses.setdefault(type_id, []).append(os.path.relpath(os.path.join(folder, name), self.paths.root))
        return uses

    def asset_bytes(self):
        total = 0
        for directory in ("catalog", "models", "thumbs"):
            folder = os.path.join(self.paths.assets, directory)
            if os.path.isdir(folder):
                total += sum(os.path.getsize(os.path.join(folder, n)) for n in os.listdir(folder))
        return total

    def state(self):
        with self.lock:
            published = self.published()
            catalog_sha = _file_sha(self.paths.catalog)
            return {
                "revision": self.draft["revision"],
                "diskChanged": self.disk_changed(),
                "changed": self.changed(),
                "draft": {k: self.draft[k] for k in ("catalog", "sources", "uploads")},
                "published": published,
                "meta": gen_models.read_meta(self.paths.assets),
                "factories": sorted(gen_models.FACTORIES),
                "problems": self.problems(),
                "prd": {"differences": self.prd_differences(), "publishedSha": catalog_sha,
                        "recorded": self.recorded_passes().get(catalog_sha)},
                "fixtures": self.fixture_uses(),
                "assetBytes": self.asset_bytes(),
                "config": {
                    "groups": catalog_io.GROUPS, "kinds": catalog_io.KINDS, "regions": catalog_io.REGIONS,
                    "fenceId": catalog_io.FENCE_ID, "maxItems": catalog_io.MAX_ITEMS, "maxLinks": catalog_io.MAX_LINKS,
                    "footprint": [catalog_io.MIN_FOOTPRINT_M, catalog_io.MAX_FOOTPRINT_M], "maxHeight": catalog_io.MAX_HEIGHT_M,
                    "maxScale": catalog_io.MAX_SCALE, "maxInset": catalog_io.MAX_INSET_M, "maxSurface": catalog_io.MAX_SURFACE_M,
                    "renders": model_sources.RENDERS, "textureSizes": model_sources.TEXTURE_SIZES,
                    "jpegQuality": [model_sources.MIN_JPEG_QUALITY, model_sources.MAX_JPEG_QUALITY],
                    "maxImportScale": model_sources.MAX_SCALE, "heightTolerance": gen_models.HEIGHT_TOLERANCE_M,
                    "sizeStep": SIZE_STEP_M, "apkBudget": APK_BUDGET_BYTES, "previewTriangles": PREVIEW_MAX_TRIANGLES,
                    "gardenTriangles": GARDEN_TRIANGLES, "maxUpload": MAX_UPLOAD_BYTES, "seed": model_sources.SEED,
                },
            }

    # Publishing.

    def publish(self, force=False):
        with self.lock:
            if self.disk_changed() and not force:
                raise Problem(HTTPStatus.CONFLICT, "catalog.json or sources.json changed on disk since this draft started")
            problems = [p for p in self.problems() if p["level"] == "error"]
            if problems:
                raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, f"{len(problems)} problems to fix first", problems)
            catalog = _copy(self.draft["catalog"])
            items = catalog["items"]
            ids = [i["id"] for i in items]
            draft_sources = _copy(self.draft["sources"])
            draft_sources["models"] = {i: draft_sources["models"][i] for i in ids}
            published = self.published()
            old_items = {i["id"]: i for i in published["catalog"]["items"]}
            old_models = published["sources"]["models"]
            changed = [
                i for i in ids
                if i not in old_items or draft_sources["models"][i] != old_models.get(i) or i in self.draft["uploads"]
                or (draft_sources["models"][i]["source"] == model_sources.FACTORY
                    and old_items[i].get("modelScale") != next(x for x in items if x["id"] == i).get("modelScale"))
            ]
            log = []
            with tempfile.TemporaryDirectory(prefix="gaia-publish-") as tmp:
                glb_dir = os.path.join(tmp, "glb")
                os.makedirs(glb_dir)
                for item_id, entry in draft_sources["models"].items():
                    if entry["source"] == model_sources.GLB:
                        shutil.copyfile(self._source_path(item_id, entry), os.path.join(glb_dir, entry["file"]))
                errors = gen_models.generate(items, draft_sources, self.paths.assets, glb_dir, changed, log=log.append,
                                             warn=log.append)
                if errors:
                    raise Problem(HTTPStatus.UNPROCESSABLE_ENTITY, f"{len(errors)} model problems",
                                  [{"level": "error", "where": e.split(":")[0], "message": e} for e in errors])
                wanted = set()
                for item_id, entry in draft_sources["models"].items():
                    if entry["source"] == model_sources.GLB:
                        wanted.add(entry["file"])
                        target = os.path.join(self.paths.design, entry["file"])
                        source = os.path.join(glb_dir, entry["file"])
                        if _file_sha(target) != _file_sha(source):
                            with open(source, "rb") as f:
                                sync.write_file(target, f.read())
                            log.append(f"design/models/{entry['file']} written")
            for name in sorted(os.listdir(self.paths.design)):
                if model_sources.GLB_FILE.fullmatch(name) and name not in wanted:
                    os.remove(os.path.join(self.paths.design, name))
                    log.append(f"design/models/{name} deleted")
            sync.write_file(self.paths.sources, model_sources.format_sources(draft_sources, ids).encode("utf-8"))
            catalog_text = catalog_io.format_catalog(catalog)
            sync.write_file(self.paths.catalog, catalog_text.encode("utf-8"))
            catalog_sha = catalog_io.sha256(catalog_text)
            stamp = datetime.datetime.now().strftime("%Y-%m-%d %H:%M:%S")
            with open(os.path.join(self.paths.work, "publish.log"), "a", encoding="utf-8") as f:
                f.write(f"\n# {stamp}: rebuilt {', '.join(changed) or 'none'}\n" + "\n".join(log) + "\n")
            revision = self.draft["revision"]
            self.draft = self._fresh_draft()
            self.draft["revision"] = revision + 1
            self._save_draft(self.draft)
            differences = self.prd_differences(catalog)
            return {
                "revision": self.draft["revision"], "rebuilt": changed, "log": log, "catalogSha": catalog_sha,
                "differences": differences,
                "contentPassNeeded": bool(differences) and catalog_sha not in self.recorded_passes(),
            }

    def content_pass(self, note=None, write=False):
        """The line docs/PROGRESS.md records for the published catalog, and, with [write], appends it."""
        with self.lock:
            with open(self.paths.catalog, "rb") as f:
                sha = _sha(f.read())
            differences = self.prd_differences(_read_json(self.paths.catalog))
            imported_ids = [i for i, e in self.published()["sources"]["models"].items() if e.get("source") == model_sources.GLB]
            date = datetime.date.today().isoformat()
            summary = (note or "").strip().rstrip(".")
            parts = [summary] if summary else []
            if differences:
                parts.append(f"{len(differences)} differences from §6.3: " + "; ".join(differences))
            if imported_ids:
                parts.append("imported models: " + ", ".join(imported_ids))
            line = f"- **Content pass {date}:** `catalog.json` SHA-256 `{sha}`. " + (". ".join(parts) or "No differences") + "."
            line = " ".join(line.split())
            recorded = self.recorded_passes().get(sha)
            if write:
                if recorded:
                    raise Problem(HTTPStatus.CONFLICT, f"This catalog's content pass is already recorded ({recorded})")
                with open(self.paths.progress, encoding="utf-8") as f:
                    text = f.read()
                if CONTENT_PASSES not in text:
                    text = text.rstrip("\n") + (
                        f"\n\n{CONTENT_PASSES}\nCatalog content passes, written by the catalog editor. tools/check_catalog.py "
                        "accepts a catalog.json whose SHA-256 one of these lines records (docs/maintenance.md).\n"
                    )
                # At the end of the Content passes section, before whatever heading follows it.
                end = text.find("\n## ", text.index(CONTENT_PASSES) + len(CONTENT_PASSES))
                if end < 0:
                    text = text.rstrip("\n") + "\n" + line + "\n"
                else:
                    text = text[:end].rstrip("\n") + "\n" + line + "\n" + text[end:]
                sync.write_file(self.paths.progress, text.encode("utf-8"))
                recorded = date
            return {"sha": sha, "line": line, "recorded": recorded, "differences": differences}


class Handler(BaseHTTPRequestHandler):
    server_version = "GaiaCatalogEditor"
    editor = None
    token = ""
    port = DEFAULT_PORT

    def log_message(self, fmt, *args):
        if os.environ.get("GAIA_EDITOR_QUIET") != "1":
            sys.stderr.write("editor: " + (fmt % args) + "\n")

    # Responses.

    def _headers(self, status, content_type, length, cache=False):
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(length))
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Referrer-Policy", "no-referrer")
        self.send_header(
            "Content-Security-Policy",
            "default-src 'self'; img-src 'self' blob: data:; style-src 'self'; script-src 'self'; connect-src 'self'; "
            "object-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'",
        )
        self.send_header("Cache-Control", "max-age=3600" if cache else "no-store")
        self.end_headers()

    def _json(self, status, value):
        data = json.dumps(value, ensure_ascii=False).encode("utf-8")
        self._headers(status, "application/json; charset=utf-8", len(data))
        self.wfile.write(data)

    def _file(self, path, content_type, cache=False):
        with open(path, "rb") as f:
            data = f.read()
        self._headers(HTTPStatus.OK, content_type, len(data), cache)
        self.wfile.write(data)

    def _error(self, problem):
        self._json(problem.status, {"error": str(problem), "problems": problem.problems})

    # Requests.

    def _allowed(self, mutating):
        hosts = {f"127.0.0.1:{self.port}", f"localhost:{self.port}"}
        if self.headers.get("Host") not in hosts:
            return False
        origin = self.headers.get("Origin")
        if origin is not None and origin not in {f"http://{h}" for h in hosts}:
            return False
        if mutating and not secrets.compare_digest(self.headers.get("X-Gaia-Token", ""), self.token):
            return False
        return True

    def _body(self, limit):
        length = int(self.headers.get("Content-Length") or 0)
        if length > limit:
            raise Problem(HTTPStatus.REQUEST_ENTITY_TOO_LARGE, f"{length / 1048576:.0f} MB is over the {limit // 1048576} MB limit")
        return self.rfile.read(length)

    def _json_body(self):
        try:
            return json.loads(self._body(MAX_JSON_BYTES).decode("utf-8") or "{}")
        except ValueError:
            raise Problem(HTTPStatus.BAD_REQUEST, "the body isn't JSON") from None

    def _route(self, method):
        path = urlsplit(self.path).path
        api = path.startswith("/api/")
        reads_file = path.startswith("/api/build/") or path.startswith("/api/assets/")
        if not self._allowed(mutating=api and not reads_file):
            self._json(HTTPStatus.FORBIDDEN, {"error": "forbidden"})
            return
        try:
            self._dispatch(method, path)
        except Problem as problem:
            self._error(problem)
        except (BrokenPipeError, ConnectionResetError):
            pass
        except Exception as e:  # noqa: BLE001: answer with the error instead of dropping the connection
            traceback.print_exc()
            self._error(Problem(HTTPStatus.INTERNAL_SERVER_ERROR, f"{type(e).__name__}: {e}"))

    def _dispatch(self, method, path):
        editor = self.editor
        parts = [unquote(p) for p in path.strip("/").split("/")]
        if method == "GET" and path == "/":
            with open(os.path.join(WEB, "index.html"), encoding="utf-8") as f:
                page = f.read().replace("{{TOKEN}}", self.token).encode("utf-8")
            self._headers(HTTPStatus.OK, "text/html; charset=utf-8", len(page))
            self.wfile.write(page)
        elif method == "GET" and len(parts) == 2 and parts[0] == "static" and parts[1] in STATIC:
            self._file(os.path.join(WEB, parts[1]), STATIC[parts[1]] + "; charset=utf-8")
        elif method == "GET" and parts == ["api", "state"]:
            self._json(HTTPStatus.OK, editor.state())
        elif method == "PUT" and parts == ["api", "draft"]:
            self._json(HTTPStatus.OK, editor.put_draft(self._json_body()))
        elif method == "POST" and len(parts) == 4 and parts[:2] == ["api", "items"] and parts[3] == "upload":
            data = self._body(MAX_UPLOAD_BYTES)
            self._json(HTTPStatus.OK, editor.upload(parts[2], unquote(self.headers.get("X-Gaia-Filename", "")), data))
        elif method == "POST" and len(parts) == 4 and parts[:2] == ["api", "items"] and parts[3] == "build":
            self._json(HTTPStatus.OK, editor.build(parts[2]))
        elif method == "GET" and len(parts) >= 4 and parts[:2] == ["api", "build"]:
            path = editor.build_file(parts[2], "/".join(parts[3:]))
            self._file(path, TYPES[os.path.splitext(path)[1]], cache=True)
        elif method == "GET" and len(parts) == 4 and parts[:2] == ["api", "assets"]:
            path = editor.asset_file(parts[2], parts[3])
            self._file(path, TYPES[os.path.splitext(path)[1]])
        elif method == "POST" and parts == ["api", "publish"]:
            self._json(HTTPStatus.OK, editor.publish(bool(self._json_body().get("force"))))
        elif method == "GET" and parts == ["api", "content-pass"]:
            self._json(HTTPStatus.OK, editor.content_pass())
        elif method == "POST" and parts == ["api", "content-pass"]:
            self._json(HTTPStatus.OK, editor.content_pass(self._json_body().get("note"), write=True))
        elif method == "POST" and parts == ["api", "discard"]:
            self._json(HTTPStatus.OK, editor.discard())
        else:
            self._json(HTTPStatus.NOT_FOUND, {"error": "not found"})

    def do_GET(self):  # noqa: N802
        self._route("GET")

    def do_PUT(self):  # noqa: N802
        self._route("PUT")

    def do_POST(self):  # noqa: N802
        self._route("POST")


def serve(root, port=DEFAULT_PORT, token=None):
    """A server for [root]'s repo on 127.0.0.1:[port] (0 picks a free port), not yet running. Returns (server, url)."""
    editor = Editor(root)
    handler = type("EditorHandler", (Handler,), {"editor": editor, "token": token or secrets.token_urlsafe(24)})
    server = ThreadingHTTPServer(("127.0.0.1", port), handler)
    server.daemon_threads = True
    handler.port = server.server_address[1]
    return server, f"http://127.0.0.1:{handler.port}/"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", default=os.path.dirname(TOOLS), help="the repo to edit (default: this one)")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    parser.add_argument("--open", action="store_true", help="open the page in the default browser")
    args = parser.parse_args()
    server, url = serve(args.root, args.port)
    print(f"Gaia catalog editor on {url} (this computer only). Ctrl+C stops it; the draft is kept in tools/out/editor/.")
    if args.open:
        webbrowser.open(url)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
