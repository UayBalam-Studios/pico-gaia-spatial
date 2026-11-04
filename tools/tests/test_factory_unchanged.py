import json
import os
import tempfile
import unittest

import gen_models
from models import catalog_io, sources
from tests import helpers


def quiet(*_args, **_kwargs):
    pass


class FactoryUnchangedTest(unittest.TestCase):
    """The procedural models come out as Phase 5 made them, whatever else the pipeline learned."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = helpers.copy_assets(os.path.join(self.tmp.name, "assets"))
        self.items = helpers.read_json(helpers.CATALOG)["items"]
        self.sources = helpers.read_json(helpers.SOURCES)

    def tearDown(self):
        self.tmp.cleanup()

    def generate(self, items=None, model_sources=None, only=None):
        lines = []
        errors = gen_models.generate(
            items or self.items, model_sources or self.sources, self.out, helpers.ROOT, only, log=lines.append, warn=quiet
        )
        return errors, lines

    def test_rebuilding_every_model_changes_no_file(self):
        errors, lines = self.generate()
        self.assertEqual([], errors)
        self.assertIn("assets: 0 written, 0 deleted, 43 unchanged", lines[-1])

    def test_reordering_the_catalog_changes_no_model(self):
        items = list(reversed(self.items))
        errors, lines = self.generate(items=items)
        self.assertEqual([], errors)
        self.assertIn("1 written, 0 deleted, 42 unchanged", lines[-1])  # meta.json, in the new order

    def test_a_removed_item_takes_its_files_and_entry_with_it(self):
        items = [item for item in self.items if item["id"] != "hutch"]
        model_sources = json.loads(json.dumps(self.sources))
        del model_sources["models"]["hutch"]
        errors, lines = self.generate(items=items, model_sources=model_sources, only=[])
        self.assertEqual([], errors)
        self.assertIn("1 written, 2 deleted", lines[-1])
        self.assertFalse(os.path.exists(os.path.join(self.out, "models", "hutch.gmesh")))
        self.assertNotIn("hutch", gen_models.read_meta(self.out))

    def test_a_failing_check_leaves_the_assets_alone(self):
        items = json.loads(json.dumps(self.items))
        items[0]["modelScale"] = 2.0  # the tomato becomes 2.1 m tall against its 1.10 m
        before = helpers.read_text(os.path.join(self.out, "models", "meta.json"))
        errors, _ = self.generate(items=items, only=["tomato"])
        self.assertEqual(1, len(errors))
        self.assertIn("tomato: height", errors[0])
        self.assertEqual(before, helpers.read_text(os.path.join(self.out, "models", "meta.json")))

    def test_the_shipped_assets_pass_the_self_test(self):
        self.assertEqual([], gen_models.self_test(self.items, helpers.ASSETS, quiet))

    def test_a_catalog_change_that_breaks_a_kept_model_is_caught(self):
        items = json.loads(json.dumps(self.items))
        next(i for i in items if i["id"] == "coop")["heightM"] = 2.0
        errors, _ = self.generate(items=items, only=[])
        self.assertTrue(any("coop: height" in e for e in errors), errors)


if __name__ == "__main__":
    unittest.main()
