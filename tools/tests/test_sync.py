import os
import struct
import tempfile
import unittest

from PIL import Image

from models import gmesh, sync
from tests import helpers


def gmesh_bytes(normal_z=1.0):
    positions = [(0.0, 0.0, 0.0), (1.0, 0.0, 0.0), (0.0, 1.0, 0.0)]
    normals = [(0.0, 0.0, normal_z)] * 3
    uvs = [(0.0, 0.0), (1.0, 0.0), (0.0, 1.0)]
    return gmesh.encode(positions, normals, uvs, [0, 1, 2], [(gmesh.OPAQUE, 0, 3)], [0, 0, 0, 1, 1, 0])


class SyncTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.candidate = os.path.join(self.tmp.name, "candidate")
        self.out = os.path.join(self.tmp.name, "out")
        for root in (self.candidate, self.out):
            for directory in sync.DIRS:
                os.makedirs(os.path.join(root, directory))

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, root, relative, data):
        with open(os.path.join(root, relative), "wb") as f:
            f.write(data)

    def test_normals_a_libm_apart_count_as_the_same_mesh(self):
        self.put(self.candidate, "models/bed.gmesh", gmesh_bytes(1.0))
        self.put(self.out, "models/bed.gmesh", gmesh_bytes(struct.unpack("<f", struct.pack("<f", 1.0 - 1e-7))[0]))
        self.assertEqual(["models/bed.gmesh"], sync.plan(self.candidate, self.out)["same"])
        self.put(self.out, "models/bed.gmesh", gmesh_bytes(0.5))
        self.assertEqual(["models/bed.gmesh"], sync.plan(self.candidate, self.out)["write"])

    def test_pngs_compare_by_pixels_and_jpegs_within_a_step(self):
        image = Image.new("RGBA", (4, 4), (10, 20, 30, 255))
        image.save(os.path.join(self.candidate, "thumbs", "bed.png"))
        image.save(os.path.join(self.out, "thumbs", "bed.png"), compress_level=1)
        rgb = Image.new("RGB", (8, 8), (100, 150, 200))
        rgb.save(os.path.join(self.candidate, "models", "bed.tex.jpg"), quality=95)
        Image.new("RGB", (8, 8), (101, 151, 199)).save(os.path.join(self.out, "models", "bed.tex.jpg"), quality=95)
        self.assertEqual(["models/bed.tex.jpg", "thumbs/bed.png"], sorted(sync.plan(self.candidate, self.out)["same"]))
        Image.new("RGB", (8, 8), (0, 0, 0)).save(os.path.join(self.out, "models", "bed.tex.jpg"))
        self.assertEqual(["models/bed.tex.jpg"], sync.plan(self.candidate, self.out)["write"])

    def test_only_gaia_files_that_left_are_deleted(self):
        for name in ("gone.gmesh", "gone.tex.jpg", "gone.alpha.png", "meta.json", "palette.png", "README.txt", "x.gmesh"):
            self.put(self.out, f"models/{name}", b"x")
        self.put(self.out, "thumbs/gone.png", b"x")
        self.put(self.candidate, "models/meta.json", b"x")
        steps = sync.plan(self.candidate, self.out)
        self.assertEqual(
            ["models/gone.alpha.png", "models/gone.gmesh", "models/gone.tex.jpg", "thumbs/gone.png"], sorted(steps["delete"])
        )
        sync.apply(self.candidate, self.out, steps)
        self.assertEqual(["README.txt", "meta.json", "palette.png", "x.gmesh"], sorted(os.listdir(os.path.join(self.out, "models"))))

    def test_force_writes_what_only_differs_in_bytes(self):
        self.put(self.candidate, "models/meta.json", b"{}")
        self.put(self.out, "models/meta.json", b"{}")
        self.assertEqual([], sync.plan(self.candidate, self.out)["write"])
        self.assertEqual(["models/meta.json"], sync.plan(self.candidate, self.out, force=True)["write"])

    def test_a_write_replaces_the_whole_file(self):
        target = os.path.join(self.out, "models", "meta.json")
        sync.write_file(target, b"new")
        with open(target, "rb") as f:
            self.assertEqual(b"new", f.read())
        self.assertEqual(["meta.json"], os.listdir(os.path.join(self.out, "models")))


class ShippedAssetsTest(unittest.TestCase):
    def test_the_shipped_tree_is_all_gaia_files(self):
        for directory in sync.DIRS:
            for name in os.listdir(os.path.join(helpers.ASSETS, directory)):
                self.assertTrue(sync.ours(directory, name), name)


if __name__ == "__main__":
    unittest.main()
