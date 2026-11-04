import base64
import json
import math
import struct
import unittest

from PIL import Image

from models import gltf, probe_glb
from models.glb_builder import GlbBuilder, box, quad


def triangle_glb(**node):
    g = GlbBuilder()
    mesh = g.mesh([{"positions": [(0, 0, 0), (1, 0, 0), (0, 1, 0)], "normals": [(0, 0, 1)] * 3, "indices": [0, 1, 2]}])
    g.node(mesh, **node)
    return g


class LoadTest(unittest.TestCase):
    def test_the_probe_reads_with_its_materials_and_their_suggestions(self):
        scene = gltf.load(probe_glb.build())
        names = [m["name"] for m in scene["materials"]]
        self.assertEqual(["Crate", "Ground tiles", "Window", "Leaf", "Pane", "Pole paint", "(no material)"], names)
        self.assertEqual(
            ["opaque", "opaque", "transparent", "transparent", "glass", "opaque", "opaque"],
            [gltf.suggested_render(m) for m in scene["materials"]],
        )
        leaf = scene["materials"][3]
        self.assertEqual(("MASK", 0.5, True), (leaf["alphaMode"], leaf["alphaCutoff"], leaf["doubleSided"]))
        self.assertEqual((gltf.REPEAT, gltf.REPEAT), scene["materials"][1]["texture"]["wrap"])
        self.assertEqual(32, scene["triangles"])
        self.assertEqual([], scene["warnings"])
        self.assertEqual((384, 256), scene["image"](scene["materials"][0]["texture"]["image"]).size)

    def test_node_transforms_reach_positions_and_normals(self):
        turn = (0.0, math.sin(math.pi / 4), 0.0, math.cos(math.pi / 4))  # 90° about +Y
        g = triangle_glb(translation=(5, 0, 0), rotation=turn, scale=(2, 2, 2))
        prim = gltf.load(g.to_bytes())["primitives"][0]
        expected = [(5, 0, 0), (5, 0, -2), (5, 2, 0)]
        for got, want in zip(prim["positions"], expected):
            self.assertTrue(all(abs(a - b) < 1e-9 for a, b in zip(got, want)), (got, want))
        self.assertTrue(all(abs(a - b) < 1e-9 for a, b in zip(prim["normals"][0], (1, 0, 0))))

    def test_a_parents_matrix_applies_to_its_children(self):
        g = GlbBuilder()
        mesh = g.mesh([{"positions": [(0, 0, 0), (1, 0, 0), (0, 1, 0)], "indices": [0, 1, 2]}])
        child = g.node(mesh, root=False)
        g.node(children=[child], matrix=[1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 3, 0, 1])
        prim = gltf.load(g.to_bytes())["primitives"][0]
        self.assertEqual([0.0, 3.0, 0.0], [round(v, 9) for v in prim["positions"][0]])
        self.assertIsNone(prim["normals"])

    def test_a_mirroring_scale_reverses_the_winding(self):
        prim = gltf.load(triangle_glb(scale=(-1, 1, 1)).to_bytes())["primitives"][0]
        self.assertEqual([(0, 2, 1)], prim["triangles"])
        self.assertTrue(all(abs(a - b) < 1e-9 for a, b in zip(prim["normals"][0], (0, 0, 1))))

    def test_strips_and_fans_become_triangles(self):
        g = GlbBuilder()
        square = [(0, 0, 0), (1, 0, 0), (0, 1, 0), (1, 1, 0)]
        g.node(g.mesh([{"positions": square, "mode": gltf.STRIP}, {"positions": square, "indices": [0, 1, 3, 2], "mode": gltf.FAN}]))
        prims = gltf.load(g.to_bytes())["primitives"]
        self.assertEqual([(0, 1, 2), (2, 1, 3)], prims[0]["triangles"])
        self.assertEqual([(0, 1, 3), (0, 3, 2)], prims[1]["triangles"])

    def test_normalized_and_interleaved_accessors(self):
        g = GlbBuilder()
        data = b"".join(struct.pack("<3f2Bxx", x, y, 0.0, 255, 0) for x, y in ((0, 0), (1, 0), (0, 1)))
        view = g._view(data)
        g.json["bufferViews"][view]["byteStride"] = 16
        g.json["accessors"] += [
            {"bufferView": view, "componentType": 5126, "count": 3, "type": "VEC3", "min": [0, 0, 0], "max": [1, 1, 0]},
            {"bufferView": view, "byteOffset": 12, "componentType": 5121, "normalized": True, "count": 3, "type": "VEC2"},
        ]
        g.json["meshes"].append({"primitives": [{"attributes": {"POSITION": 0, "TEXCOORD_0": 1}}]})
        g.node(0)
        prim = gltf.load(g.to_bytes())["primitives"][0]
        self.assertEqual([(0.0, 0.0, 0.0), (1.0, 0.0, 0.0), (0.0, 1.0, 0.0)], prim["positions"])
        self.assertEqual([(1.0, 0.0)] * 3, prim["uvs"][0])

    def test_an_embedded_gltf_reads_like_a_glb(self):
        g = triangle_glb()
        document = json.loads(g.to_bytes()[20:20 + struct.unpack_from("<I", g.to_bytes(), 12)[0]])
        document["buffers"] = [{"byteLength": len(g.bin), "uri": "data:application/octet-stream;base64," + base64.b64encode(g.bin).decode()}]
        self.assertEqual(1, gltf.load(json.dumps(document).encode())["triangles"])

    def test_vertex_colors_skins_and_animations_are_ignored_with_a_warning(self):
        g = triangle_glb()
        colors = g.accessor([(1, 0, 0, 1)] * 3)
        g.json["meshes"][0]["primitives"][0]["attributes"]["COLOR_0"] = colors
        g.json["animations"] = [{"channels": [], "samplers": []}]
        warnings = gltf.load(g.to_bytes())["warnings"]
        self.assertTrue(any("vertex colors" in w for w in warnings))
        self.assertTrue(any("animations" in w for w in warnings))


class RefuseTest(unittest.TestCase):
    def assertRefused(self, data, words):
        with self.assertRaises(gltf.GltfError) as caught:
            gltf.load(data)
        self.assertIn(words, str(caught.exception))

    def test_compressed_files_say_how_to_export_them(self):
        g = triangle_glb()
        g.json["extensionsRequired"] = ["KHR_draco_mesh_compression"]
        self.assertRefused(g.to_bytes(), "without Draco")
        g = triangle_glb()
        g.json["extensionsUsed"] = ["EXT_meshopt_compression"]
        self.assertRefused(g.to_bytes(), "without meshopt")

    def test_unknown_required_extensions_ktx2_and_sparse_are_refused(self):
        g = triangle_glb()
        g.json["extensionsRequired"] = ["EXT_future_thing"]
        self.assertRefused(g.to_bytes(), "EXT_future_thing")
        g = triangle_glb()
        g.json["textures"] = [{"extensions": {"KHR_texture_basisu": {"source": 0}}}]
        g.json["images"] = [{"uri": "data:image/ktx2;base64,AAAA"}]
        g.json["materials"] = [{"pbrMetallicRoughness": {"baseColorTexture": {"index": 0}}}]
        self.assertRefused(g.to_bytes(), "KTX2")
        g = triangle_glb()
        g.json["accessors"][0]["sparse"] = {"count": 1}
        self.assertRefused(g.to_bytes(), "sparse")

    def test_external_files_and_other_formats_are_refused(self):
        document = {"asset": {"version": "2.0"}, "buffers": [{"uri": "model.bin", "byteLength": 4}]}
        self.assertRefused(json.dumps(document).encode(), "export as one .glb")
        self.assertRefused(b"solid cube\nendsolid", "not a GLB or glTF")
        self.assertRefused(b"glTF" + struct.pack("<II", 1, 12), "version 1")


if __name__ == "__main__":
    unittest.main()
