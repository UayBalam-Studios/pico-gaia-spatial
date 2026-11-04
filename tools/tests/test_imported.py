import json
import os
import tempfile
import unittest

from PIL import Image

import gen_models
from models import gltf, gmesh, imported, probe_glb, sources
from models.glb_builder import GlbBuilder, box
from tests import helpers


def quiet(*_args, **_kwargs):
    pass


class ImportTest(unittest.TestCase):
    """The probe GLB stands in for the shed in a copy of the assets, as the catalog editor would publish it."""

    @classmethod
    def setUpClass(cls):
        cls.probe = probe_glb.build()
        cls.dense = probe_glb.build(dense=True)

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = helpers.copy_assets(os.path.join(self.tmp.name, "assets"))
        self.glb_dir = os.path.join(self.tmp.name, "glb")
        os.makedirs(self.glb_dir)
        self.items = helpers.read_json(helpers.CATALOG)["items"]
        self.shed = next(i for i in self.items if i["id"] == "shed")
        self.shed.update(heightM=1.80, footprintW=2.30, footprintD=1.50)
        self.sources = helpers.read_json(helpers.SOURCES)

    def tearDown(self):
        self.tmp.cleanup()

    def use(self, data, **settings):
        with open(os.path.join(self.glb_dir, "shed.glb"), "wb") as f:
            f.write(data)
        scene = gltf.load(data)
        entry = sources.glb_entry("shed", materials=gltf.material_settings(scene))
        info = imported.inspect(scene)
        entry["scale"] = round(self.shed["heightM"] / (info["max"][1] - info["min"][1]), 6)
        entry.update(settings)
        self.sources["models"]["shed"] = entry
        return entry

    def generate(self):
        lines = []
        errors = gen_models.generate(self.items, self.sources, self.out, self.glb_dir, ["shed"], log=lines.append, warn=quiet)
        return errors, lines

    def meta(self):
        return gen_models.read_meta(self.out)["shed"]

    def mesh(self):
        with open(os.path.join(self.out, "models", "shed.gmesh"), "rb") as f:
            return gmesh.decode(f.read())

    def test_the_probe_builds_three_slots_with_its_own_atlases(self):
        self.use(self.probe)
        errors, lines = self.generate()
        self.assertEqual([], errors)
        meta = self.meta()
        self.assertEqual("shed.tex.jpg", meta["texture"])
        self.assertEqual("shed.alpha.png", meta["alphaTexture"])
        self.assertEqual(3, meta["submeshes"])
        self.assertEqual(34, meta["triangles"])  # 32, plus the double-sided leaf's 2 reversed copies
        slots = {material: count // 3 for material, _, count in self.mesh()["submeshes"]}
        self.assertEqual({gmesh.OPAQUE: 26, gmesh.GLASS: 2, gmesh.TRANSPARENT: 6}, slots)
        self.assertAlmostEqual(1.80, meta["height"], places=4)
        self.assertEqual(0.0, meta["min"][1])
        self.assertAlmostEqual(0.0, meta["min"][0] + meta["max"][0], places=5)
        self.assertIn("rebuilt 1", lines[-1])
        self.assertIn("5 written", lines[-1])  # the mesh, its thumbnail, its two atlases and meta.json
        with Image.open(os.path.join(self.out, "thumbs", "shed.png")) as thumb:
            self.assertEqual(((256, 256), "RGBA"), (thumb.size, thumb.mode))
            self.assertGreater(thumb.getchannel("A").getextrema()[1], 0)
        self.assertEqual([], gen_models.self_test(self.items, self.out, quiet))

    def test_a_dense_part_gets_32_bit_indices(self):
        self.use(self.dense)
        errors, _ = self.generate()
        self.assertEqual([], errors)
        mesh = self.mesh()
        self.assertGreater(mesh["vertices"], 0xFFFF)
        self.assertGreater(self.meta()["triangles"], 100000)

    def test_rotation_turns_the_front_and_hidden_materials_drop_out(self):
        entry = self.use(self.probe, rotationDeg=[0.0, 90.0, 0.0])
        for material in entry["materials"]:
            if material["name"] != "Crate":
                material["render"] = "hidden"
        self.shed.update(heightM=0.60, footprintW=1.0, footprintD=1.0)
        entry["scale"] = 1.0
        errors, _ = self.generate()
        self.assertEqual([], errors)
        mesh = self.mesh()
        self.assertEqual(12, mesh["index_count"] // 3)
        normals = [tuple(round(v, 4) for v in mesh["normals"][i:i + 3]) for i in range(0, len(mesh["normals"]), 3)]
        self.assertIn((1.0, 0.0, 0.0), normals)  # FRONT (+Z) now faces +X
        self.assertNotIn("alphaTexture", self.meta())

    def test_roughness_and_metallic_reach_meta_json(self):
        self.use(self.probe, roughness=0.6, metallic=0.1)
        self.assertEqual([], self.generate()[0])
        self.assertEqual((0.6, 0.1), (self.meta()["roughness"], self.meta()["metallic"]))

    def test_a_model_off_its_catalog_height_or_footprint_is_refused(self):
        self.use(self.probe)
        self.shed.update(footprintW=1.2)
        errors, _ = self.generate()
        self.assertTrue(any("reaches" in e for e in errors), errors)
        self.shed.update(footprintW=2.30, heightM=1.20)
        errors, _ = self.generate()
        self.assertTrue(any("shed: height" in e for e in errors), errors)
        self.assertNotIn("texture", gen_models.read_meta(self.out)["shed"])  # the shipped shed is untouched

    def test_a_file_whose_materials_changed_asks_to_be_uploaded_again(self):
        entry = self.use(self.probe)
        entry["materials"].pop()
        errors, _ = self.generate()
        self.assertTrue(any("upload it again" in e for e in errors), errors)

    def test_everything_hidden_is_an_error(self):
        entry = self.use(self.probe)
        for material in entry["materials"]:
            material["render"] = "hidden"
        errors, _ = self.generate()
        self.assertTrue(any("every material is hidden" in e for e in errors), errors)

    def test_a_flat_shaded_part_without_normals_gets_face_normals(self):
        g = GlbBuilder()
        positions, _, uvs, indices = box(1.0, 1.8, 1.0)
        g.node(g.mesh([{"positions": positions, "uvs": uvs, "indices": indices, "material": g.material("Paint", color=(0.2, 0.4, 0.6, 1))}]))
        self.use(g.to_bytes())
        self.shed.update(footprintW=1.0, footprintD=1.0)
        self.assertEqual([], self.generate()[0])
        self.assertEqual("shed.tex.png", self.meta()["texture"])  # only a flat color, so lossless
        normals = self.mesh()["normals"]
        tops = [i for i in range(0, len(normals), 3) if abs(normals[i + 1] - 1.0) < 1e-6]
        self.assertEqual(6, len(tops))  # the top's two triangles, three corners each


class InspectTest(unittest.TestCase):
    def test_inspection_lists_materials_with_their_sizes_and_suggestions(self):
        info = imported.inspect(gltf.load(probe_glb.build()))
        self.assertEqual(32, info["triangles"])
        crate = info["materials"][0]
        self.assertEqual(([384, 256], "opaque", True), (crate["texturePx"], crate["suggested"], crate["used"]))
        self.assertFalse(info["materials"][-1]["used"])
        self.assertAlmostEqual(1.1, info["max"][1], places=5)

    def test_the_average_color_is_a_hex_swatch(self):
        tex = Image.new("RGBA", (4, 4), (10, 20, 30, 255))
        triangle = ((0, 0, 0), (1, 0, 0), (0, 1, 0), gmesh.OPAQUE, ((0.5, 0.5),) * 3)
        self.assertEqual("#0a141e", imported.average_color([triangle], {gmesh.OPAQUE: tex}))


if __name__ == "__main__":
    unittest.main()
