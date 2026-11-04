import json
import unittest

import gen_models
from models import sources
from tests import helpers


class SourcesTest(unittest.TestCase):
    def setUp(self):
        self.items = helpers.read_json(helpers.CATALOG)["items"]
        self.ids = [item["id"] for item in self.items]
        self.file = helpers.read_json(helpers.SOURCES)

    def test_the_shipped_file_pins_every_factory_seed_at_its_phase_5_index(self):
        self.assertEqual([], sources.validate(self.file, self.ids, gen_models.FACTORIES))
        for index, item_id in enumerate(self.ids):
            self.assertEqual({"source": "factory", "seed": 1337 + index}, self.file["models"][item_id])

    def test_the_file_saves_as_it_reads(self):
        text = helpers.read_text(helpers.SOURCES)
        self.assertEqual(text, sources.format_sources(json.loads(text), self.ids))

    def test_an_import_round_trips_and_validates(self):
        entry = sources.glb_entry("shed", materials=[{"name": "Wood", "render": "opaque", "doubleSided": False}])
        entry["rotationDeg"] = [-90.0, 0.0, 0.0]
        self.file["models"]["shed"] = entry
        text = sources.format_sources(self.file, self.ids)
        self.assertEqual(self.file, json.loads(text))
        self.assertIn('        {"name": "Wood", "render": "opaque", "doubleSided": false}\n', text)
        self.assertEqual([], sources.validate(json.loads(text), self.ids, gen_models.FACTORIES))

    def test_bad_entries_name_their_field(self):
        cases = {
            "file": {"file": "coop.glb"},
            "scale": {"scale": 0},
            "rotationDeg": {"rotationDeg": [0, 0]},
            "textureSize": {"textureSize": 300},
            "jpegQuality": {"jpegQuality": 99},
            "roughness": {"roughness": 2},
            "materials[0].render": {"materials": [{"name": "a", "render": "shiny", "doubleSided": False}]},
        }
        for field, change in cases.items():
            with self.subTest(field):
                entry = sources.glb_entry("shed")
                entry.update(change)
                wheres = [p["where"] for p in sources.validate_entry("shed", entry, gen_models.FACTORIES)]
                self.assertIn(f"shed.{field}", wheres)

    def test_every_item_needs_a_source_and_every_source_an_item(self):
        del self.file["models"]["tomato"]
        self.file["models"]["pond"] = sources.factory_entry(1)
        wheres = {p["where"] for p in sources.validate(self.file, self.ids, gen_models.FACTORIES)}
        self.assertIn("tomato", wheres)
        self.assertIn("pond", wheres)

    def test_a_new_id_has_no_factory(self):
        problems = sources.validate_entry("pond", sources.factory_entry(1), gen_models.FACTORIES)
        self.assertEqual(["pond.source"], [p["where"] for p in problems])


if __name__ == "__main__":
    unittest.main()
