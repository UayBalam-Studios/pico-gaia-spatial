import json
import os
import shutil
import subprocess
import sys
import tempfile
import threading
import unittest
import urllib.error
import urllib.request

import catalog_editor
import gen_models
from models import probe_glb, sync
from models.glb_builder import GlbBuilder, box
from tests import helpers

TOKEN = "test-token"


class EditorApiTest(unittest.TestCase):
    """The catalog editor's server on a copy of the repo's catalog, models and docs, as the page drives it."""

    @classmethod
    def setUpClass(cls):
        os.environ["GAIA_EDITOR_QUIET"] = "1"
        cls.probe = probe_glb.build()

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        root = self.root = self.tmp.name
        shutil.copytree(helpers.ASSETS, os.path.join(root, "app", "src", "main", "assets"))
        shutil.copytree(os.path.dirname(helpers.SOURCES), os.path.join(root, "design", "models"))
        os.makedirs(os.path.join(root, "docs"))
        shutil.copy(helpers.PRD, os.path.join(root, "docs", "PRD.md"))
        with open(os.path.join(root, "docs", "PROGRESS.md"), "w", encoding="utf-8") as f:
            f.write("# Progress\n")
        shutil.copytree(os.path.join(helpers.ROOT, "core", "src", "test", "resources", "plan"),
                        os.path.join(root, "core", "src", "test", "resources", "plan"))
        self.server, self.url = catalog_editor.serve(root, 0, TOKEN)
        self.thread = threading.Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.tmp.cleanup()

    def call(self, method, path, body=None, headers=None, token=TOKEN, raw=None):
        data = raw if raw is not None else (json.dumps(body).encode() if body is not None else None)
        request = urllib.request.Request(self.url.rstrip("/") + path, data=data, method=method)
        if token:
            request.add_header("X-Gaia-Token", token)
        for key, value in (headers or {}).items():
            request.add_header(key, value)
        try:
            with urllib.request.urlopen(request) as response:
                payload = response.read()
                status = response.status
        except urllib.error.HTTPError as e:
            payload = e.read()
            status = e.code
        try:
            return status, json.loads(payload)
        except ValueError:
            return status, payload

    def state(self):
        return self.call("GET", "/api/state")[1]

    def put(self, catalog, sources):
        status, result = self.call("PUT", "/api/draft", {"revision": self.state()["revision"], "catalog": catalog, "sources": sources})
        self.assertEqual(200, status, result)
        return result

    def path(self, *parts):
        return os.path.join(self.root, *parts)

    def import_probe_as_shed(self):
        status, upload = self.call("POST", "/api/items/shed/upload", headers={"X-Gaia-Filename": "shed%20v2.glb"}, raw=self.probe)
        self.assertEqual(200, status, upload)
        draft = self.state()["draft"]
        entry = upload["entry"]
        entry["scale"] = round(1.80 / (upload["inspect"]["max"][1] - upload["inspect"]["min"][1]), 6)
        entry.update(credit="Gaia tests", license="CC0")
        draft["sources"]["models"]["shed"] = entry
        shed = next(i for i in draft["catalog"]["items"] if i["id"] == "shed")
        shed.update(footprintW=2.3, footprintD=1.5)
        self.put(draft["catalog"], draft["sources"])
        return upload

    def test_only_this_page_on_this_computer_gets_in(self):
        status, page = self.call("GET", "/", token=None)
        self.assertEqual(200, status)
        self.assertIn(f'content="{TOKEN}"'.encode(), page)
        self.assertEqual(403, self.call("GET", "/api/state", token=None)[0])
        self.assertEqual(403, self.call("GET", "/api/state", token="wrong")[0])
        self.assertEqual(403, self.call("GET", "/api/state", headers={"Origin": "http://evil.example"})[0])
        self.assertEqual(403, self.call("GET", "/", headers={"Host": f"evil.example:{self.server.server_address[1]}"})[0])
        self.assertEqual(404, self.call("GET", "/static/../catalog_editor.py")[0])
        self.assertEqual(404, self.call("GET", "/api/assets/models/..%2F..%2Fcatalog%2Fcatalog.json")[0])

    def test_the_state_starts_from_the_published_files(self):
        state = self.state()
        self.assertFalse(state["changed"])
        self.assertEqual([], state["problems"])
        self.assertEqual([], state["prd"]["differences"])
        self.assertIn("plan/mockup_homestead.json", " ".join(state["fixtures"]["bed"]))
        self.assertEqual(20, len(state["meta"]))

    def test_an_upload_builds_and_publishes_with_its_textures(self):
        upload = self.import_probe_as_shed()
        self.assertEqual(32, upload["inspect"]["triangles"])
        status, info = self.call("POST", "/api/items/shed/build")
        self.assertEqual(200, status, info)
        self.assertEqual([], [p for p in info["problems"] if p["level"] == "error"])
        self.assertEqual("shed.tex.jpg", info["meta"]["texture"])
        status, gmesh = self.call("GET", f"/api/build/{info['key']}/models/shed.gmesh", token=None)
        self.assertEqual((200, b"GMSH"), (status, gmesh[:4]))
        status, result = self.call("POST", "/api/publish", {})
        self.assertEqual(200, status, result)
        self.assertEqual(["shed"], result["rebuilt"])
        self.assertTrue(result["contentPassNeeded"])
        self.assertTrue(os.path.isfile(self.path("design", "models", "shed.glb")))
        self.assertTrue(os.path.isfile(self.path("app", "src", "main", "assets", "models", "shed.alpha.png")))
        meta = gen_models.read_meta(self.path("app", "src", "main", "assets"))
        self.assertEqual("shed.alpha.png", meta["shed"]["alphaTexture"])
        sources = helpers.read_json(self.path("design", "models", "sources.json"))
        self.assertEqual("glb", sources["models"]["shed"]["source"])
        catalog = helpers.read_json(self.path("app", "src", "main", "assets", "catalog", "catalog.json"))
        self.assertEqual(2.3, next(i for i in catalog["items"] if i["id"] == "shed")["footprintW"])
        self.assertFalse(self.state()["changed"])
        items = catalog["items"]
        self.assertEqual([], gen_models.self_test(items, self.path("app", "src", "main", "assets"), lambda *_: None))

        status, recorded = self.call("POST", "/api/content-pass", {"note": "Probe shed"})
        self.assertEqual(200, status, recorded)
        check = subprocess.run(
            [sys.executable, "-I", os.path.join(helpers.ROOT, "tools", "check_catalog.py"), "--prd", self.path("docs", "PRD.md"),
             "--catalog", self.path("app", "src", "main", "assets", "catalog", "catalog.json"),
             "--progress", self.path("docs", "PROGRESS.md"), "--sources", self.path("design", "models", "sources.json")],
            capture_output=True, text=True,
        )
        self.assertEqual(0, check.returncode, check.stdout)
        self.assertIn("accepted by the content pass", check.stdout)
        self.assertEqual(409, self.call("POST", "/api/content-pass", {"note": "again"})[0])

    def test_switching_back_to_the_built_in_model_removes_the_glb(self):
        self.import_probe_as_shed()
        self.assertEqual(200, self.call("POST", "/api/publish", {})[0])
        draft = self.state()["draft"]
        draft["sources"]["models"]["shed"] = {"source": "factory", "seed": 1349}
        shed = next(i for i in draft["catalog"]["items"] if i["id"] == "shed")
        shed.update(footprintW=1.8, footprintD=1.6)
        self.put(draft["catalog"], draft["sources"])
        status, result = self.call("POST", "/api/publish", {})
        self.assertEqual(200, status, result)
        self.assertFalse(os.path.exists(self.path("design", "models", "shed.glb")))
        self.assertFalse(os.path.exists(self.path("app", "src", "main", "assets", "models", "shed.tex.jpg")))
        # The procedural shed again, as sync compares it: another libm may move a normal by 1e-15.
        self.assertTrue(sync.same(self.path("app", "src", "main", "assets", "models", "shed.gmesh"),
                                  os.path.join(helpers.ASSETS, "models", "shed.gmesh")))
        self.assertFalse(result["contentPassNeeded"])

    def test_deleting_an_item_takes_its_files(self):
        draft = self.state()["draft"]
        draft["catalog"]["items"] = [i for i in draft["catalog"]["items"] if i["id"] != "hutch"]
        del draft["sources"]["models"]["hutch"]
        self.put(draft["catalog"], draft["sources"])
        status, result = self.call("POST", "/api/publish", {})
        self.assertEqual(200, status, result)
        self.assertFalse(os.path.exists(self.path("app", "src", "main", "assets", "thumbs", "hutch.png")))
        self.assertNotIn("hutch", gen_models.read_meta(self.path("app", "src", "main", "assets")))
        self.assertNotIn("hutch", helpers.read_json(self.path("design", "models", "sources.json"))["models"])

    def test_a_new_item_needs_a_model_and_valid_fields(self):
        draft = self.state()["draft"]
        draft["catalog"]["items"].append({
            "id": "pond", "group": "STRUCTURES", "kind": "STRUCTURE", "name": "Pond", "note": "", "desc": "", "footprintW": 2.0,
            "footprintD": 1.5, "heightM": 5.0, "modelScale": 1.0, "swatch": "#3f86b0", "price": {"MXN": 900, "USD": 49, "GBP": 37},
            "links": [{"label": "Pond liners", "termEs": "lona para estanque"}],
        })
        result = self.put(draft["catalog"], draft["sources"])
        wheres = {p["where"] for p in result["problems"] if p["level"] == "error"}
        self.assertIn("pond.heightM", wheres)
        self.assertIn("pond", wheres)  # no model source
        status, refused = self.call("POST", "/api/publish", {})
        self.assertEqual(422, status)
        self.assertTrue(refused["problems"])

    def test_files_changed_on_disk_need_force(self):
        draft = self.state()["draft"]
        next(i for i in draft["catalog"]["items"] if i["id"] == "tomato")["note"] = "Loves sun"
        self.put(draft["catalog"], draft["sources"])
        with open(self.path("design", "models", "sources.json"), "a", encoding="utf-8") as f:
            f.write("\n")
        self.assertTrue(self.state()["diskChanged"])
        self.assertEqual(409, self.call("POST", "/api/publish", {})[0])
        self.assertEqual(200, self.call("POST", "/api/publish", {"force": True})[0])

    def test_unreadable_and_oversized_uploads_are_refused(self):
        g = GlbBuilder()
        positions, normals, uvs, indices = box(1, 1, 1)
        g.node(g.mesh([{"positions": positions, "normals": normals, "uvs": uvs, "indices": indices}]))
        g.json["extensionsRequired"] = ["KHR_draco_mesh_compression"]
        status, result = self.call("POST", "/api/items/shed/upload", headers={"X-Gaia-Filename": "shed.glb"}, raw=g.to_bytes())
        self.assertEqual(422, status)
        self.assertIn("Draco", result["error"])
        status, result = self.call("POST", "/api/items/shed/upload", headers={"X-Gaia-Filename": "shed.fbx"}, raw=b"x")
        self.assertEqual(400, status)
        limit = catalog_editor.MAX_UPLOAD_BYTES
        catalog_editor.MAX_UPLOAD_BYTES = 1000
        try:
            status, _ = self.call("POST", "/api/items/shed/upload", headers={"X-Gaia-Filename": "shed.glb"}, raw=self.probe)
        finally:
            catalog_editor.MAX_UPLOAD_BYTES = limit
        self.assertEqual(413, status)

    def test_a_content_pass_lands_in_its_section(self):
        with open(self.path("docs", "PROGRESS.md"), "w", encoding="utf-8") as f:
            f.write("# Progress\n\n## Content passes\nThe record.\n\n## After that\nMore.\n")
        draft = self.state()["draft"]
        next(i for i in draft["catalog"]["items"] if i["id"] == "tomato")["note"] = "Loves sun"
        self.put(draft["catalog"], draft["sources"])
        self.assertEqual(200, self.call("POST", "/api/publish", {})[0])
        status, result = self.call("POST", "/api/content-pass", {"note": "Notes"})
        self.assertEqual(200, status, result)
        text = helpers.read_text(self.path("docs", "PROGRESS.md"))
        self.assertLess(text.index("- **Content pass"), text.index("## After that"))
        self.assertIn("The record.\n" + result["line"] + "\n\n## After that", text)

    def test_a_stale_revision_is_refused(self):
        state = self.state()
        status, _ = self.call("PUT", "/api/draft", {"revision": state["revision"] - 1, "catalog": state["draft"]["catalog"],
                                                    "sources": state["draft"]["sources"]})
        self.assertEqual(409, status)

    def test_discard_goes_back_to_the_published_files(self):
        self.import_probe_as_shed()
        self.assertTrue(self.state()["changed"])
        self.assertEqual(200, self.call("POST", "/api/discard", {})[0])
        state = self.state()
        self.assertFalse(state["changed"])
        self.assertEqual({}, state["draft"]["uploads"])


if __name__ == "__main__":
    unittest.main()
