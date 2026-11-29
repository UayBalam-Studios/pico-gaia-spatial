import json
import math
import unittest

from models import catalog_io
from tests import helpers


class FormatTest(unittest.TestCase):
    def test_the_shipped_and_frozen_catalogs_save_byte_for_byte(self):
        for path in (helpers.CATALOG, helpers.FROZEN_CATALOG):
            text = helpers.read_text(path)
            self.assertEqual(text, catalog_io.format_catalog(json.loads(text)), path)

    def test_a_new_item_writes_every_field_and_leaves_out_what_it_lacks(self):
        catalog = helpers.read_json(helpers.FROZEN_CATALOG)
        item = catalog_io.blank_item("pond", "STRUCTURES")
        item.update(name="Pond", footprintW=2.125, links=[{"label": "Pond liners", "termEs": "lona para estanque", "termEnGb": ""}])
        catalog["items"].append(item)
        text = catalog_io.format_catalog(catalog)
        expected = json.loads(json.dumps(catalog))
        del expected["items"][-1]["links"][0]["termEnGb"]
        self.assertEqual(expected, json.loads(text))
        last = text.splitlines()[-6:]
        self.assertIn('"footprintW":2.125,"footprintD":1.00,"heightM":1.00,"modelScale":1.0,', last[2])
        self.assertNotIn("termEnGb", text.split('"id":"pond"')[1])
        self.assertNotIn("insetM", text.split('"id":"pond"')[1])
        self.assertTrue(text.endswith('"termEs":"lona para estanque"}]}\n]}\n'))

    def test_a_container_writes_its_inset_and_surface(self):
        catalog = helpers.read_json(helpers.FROZEN_CATALOG)
        self.assertIn('"modelScale":1.0,"insetM":0.08,"surfaceY":0.30,', catalog_io.format_catalog(catalog))


class ValidateTest(unittest.TestCase):
    def test_the_shared_fr01_cases_give_their_verdicts(self):
        cases = helpers.read_json(helpers.FR01_CASES)
        for case in cases["cases"]:
            with self.subTest(case["name"]):
                problems = catalog_io.validate(helpers.case_catalog(cases, case))
                if case["expect"] == "ok":
                    self.assertEqual([], problems)
                else:
                    self.assertTrue(problems)
                    if "field" in case:
                        self.assertTrue(any(case["field"] in p["where"] for p in problems), problems)

    def test_the_shipped_catalog_is_clean(self):
        catalog = helpers.read_json(helpers.CATALOG)
        self.assertEqual([], catalog_io.validate(catalog))
        self.assertEqual([], catalog_io.lint(catalog))

    def test_numbers_json_can_hold_but_the_app_cant_are_refused(self):
        catalog = helpers.read_json(helpers.FROZEN_CATALOG)
        for key, value in (("heightM", math.nan), ("heightM", math.inf), ("footprintW", True), ("heightM", "1.0")):
            with self.subTest(f"{key}={value!r}"):
                broken = json.loads(json.dumps(catalog))
                broken["items"][0][key] = value
                self.assertTrue(any(key in p["where"] for p in catalog_io.validate(broken)))
        for value in (True, 45.0, 2**31):
            broken = json.loads(json.dumps(catalog))
            broken["items"][0]["price"]["MXN"] = value
            self.assertTrue(any("price.MXN" in p["where"] for p in catalog_io.validate(broken)), value)


class LintTest(unittest.TestCase):
    def setUp(self):
        self.catalog = helpers.read_json(helpers.FROZEN_CATALOG)
        # §6.3's panel is the item "fence"; the shipped one is "fencepanel", which "Fence this edge" uses.
        self.panel = next(i for i in self.catalog["items"] if i["id"] == "fence")
        self.panel["id"] = catalog_io.FENCE_ID

    def wheres(self):
        return {p["where"]: p["level"] for p in catalog_io.lint(self.catalog)}

    def test_groups_out_of_order_are_an_error(self):
        self.catalog["items"].append(self.catalog["items"].pop(0))
        self.assertEqual("error", self.wheres()["items"])

    def test_the_fence_panel_must_stay_a_fence(self):
        self.assertNotIn("fencepanel.kind", self.wheres())
        self.panel["kind"] = "STRUCTURE"
        self.assertIn("fencepanel.kind", self.wheres())
        self.catalog["items"].remove(self.panel)
        self.assertIn("items", self.wheres())

    def test_an_inset_that_leaves_no_inner_area_warns(self):
        bed = next(i for i in self.catalog["items"] if i["id"] == "bed")
        bed["insetM"] = 0.5
        bed["footprintD"] = 0.9
        self.assertEqual("warning", self.wheres()["bed.insetM"])

    def test_prices_off_d19_are_pointed_out(self):
        self.catalog["items"][0]["price"]["USD"] = 3
        self.assertEqual("info", self.wheres()["tomato.price"])


class D19Test(unittest.TestCase):
    def test_every_shipped_price_follows_d19(self):
        for item in helpers.read_json(helpers.FROZEN_CATALOG)["items"]:
            price = item["price"]
            self.assertEqual((price["USD"], price["GBP"]), catalog_io.d19(price["MXN"]), item["id"])

    def test_halves_round_up(self):
        self.assertEqual((0, 0), catalog_io.d19(0))
        self.assertEqual((3, 2), catalog_io.d19(46))  # 46 / 18.4 is 2.5 exactly
        self.assertEqual((2, 2), catalog_io.d19(45))


if __name__ == "__main__":
    unittest.main()
