import hashlib
import json
import os
import subprocess
import sys
import tempfile
import unittest

import check_catalog
from models import catalog_io
from tests import helpers

SCRIPT = os.path.join(helpers.ROOT, "tools", "check_catalog.py")


class CheckCatalogTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()

    def tearDown(self):
        self.tmp.cleanup()

    def run_check(self, catalog_text, progress_text="", sources=None):
        paths = {}
        for name, text in (("catalog.json", catalog_text), ("PROGRESS.md", progress_text)):
            paths[name] = os.path.join(self.tmp.name, name)
            with open(paths[name], "w", encoding="utf-8") as f:
                f.write(text)
        sources_path = os.path.join(self.tmp.name, "sources.json")
        with open(sources_path, "w", encoding="utf-8") as f:
            json.dump(sources or {}, f)
        result = subprocess.run(
            [sys.executable, "-I", SCRIPT, "--catalog", paths["catalog.json"], "--progress", paths["PROGRESS.md"],
             "--sources", sources_path],
            capture_output=True, text=True,
        )
        return result.returncode, result.stdout.splitlines()

    def renamed(self):
        catalog = helpers.read_json(helpers.FROZEN_CATALOG)
        catalog["items"][0]["name"] = "Tomato plants"
        return catalog_io.format_catalog(catalog)

    def test_the_frozen_catalog_matches_section_6_3(self):
        code, lines = self.run_check(helpers.read_text(helpers.FROZEN_CATALOG))
        self.assertEqual(0, code)
        self.assertEqual("20 items in §6.3, 20 in the catalog, 0 differences", lines[-1])

    def test_a_recorded_content_pass_accepts_exactly_its_file(self):
        text = self.renamed()
        sha = hashlib.sha256(text.encode("utf-8")).hexdigest()
        progress = f"## Content passes\n\n- **Content pass 2026-11-04:** `catalog.json` SHA-256 `{sha}`. tomato renamed.\n"
        code, lines = self.run_check(text, progress)
        self.assertEqual(0, code)
        self.assertEqual("INFO tomato.name: PRD 'Tomato plant', catalog 'Tomato plants'", lines[0])
        self.assertTrue(lines[-1].endswith("1 differences, accepted by the content pass recorded on 2026-11-04"))
        code, lines = self.run_check(text.replace("Tomato plants", "Tomato plantz"), progress)
        self.assertEqual(1, code)
        self.assertTrue(lines[0].startswith("DIFF tomato.name"))

    def test_imported_models_without_credits_get_a_note(self):
        sources = {"models": {"shed": {"source": "glb", "credit": "Ana", "license": ""}, "bed": {"source": "factory"}}}
        _, lines = self.run_check(helpers.read_text(helpers.FROZEN_CATALOG), sources=sources)
        self.assertIn("NOTE shed: imported model with no credit or license in design/models/sources.json", lines)
        self.assertTrue(any(line.startswith("NOTE 1 imported models") for line in lines))

    def test_another_languages_missing_words_get_a_note(self):
        catalog = helpers.read_json(helpers.FROZEN_CATALOG)
        words = {
            item["id"]: {"name": "n", "note": "n", "desc": "d", "links": ["l"] * len(item["links"])} for item in catalog["items"]
        }
        path = os.path.join(self.tmp.name, "text_es.json")
        with open(path, "w", encoding="utf-8") as f:
            json.dump({"items": words}, f)
        self.assertEqual([], check_catalog.text_notes(catalog, self.tmp.name))
        del words["corn"]
        words["bed"]["name"] = " "
        words["coop"]["links"] = []
        words["gone"] = {}
        with open(path, "w", encoding="utf-8") as f:
            json.dump({"items": words}, f)
        _, lines = self.run_check(helpers.read_text(helpers.FROZEN_CATALOG))
        self.assertIn("NOTE text_es.json: no words for corn", lines)
        self.assertIn("NOTE text_es.json: bed has no name", lines)
        self.assertIn("NOTE text_es.json: coop has 0 link labels, the catalog 2", lines)
        self.assertIn("NOTE text_es.json: gone isn't in the catalog", lines)

    def test_the_pattern_reads_the_documented_line(self):
        sha = "a" * 64
        line = f"- **Content pass 2026-12-01:** `catalog.json` SHA-256 `{sha}`. Prices for 2027."
        self.assertEqual({sha: "2026-12-01"}, check_catalog.content_passes("x\n" + line + "\n"))


if __name__ == "__main__":
    unittest.main()
