import unittest

from PIL import Image

from models import atlas
from models.gltf import CLAMP, MIRROR, REPEAT


def material(name="m", image=None, color=(1.0, 1.0, 1.0, 1.0), wrap=(REPEAT, REPEAT), alpha="OPAQUE", cutoff=0.5):
    texture = None if image is None else {"image": image, "texCoord": 0, "wrap": wrap, "transform": None, "strength": 1.0}
    return {"name": name, "color": color, "texture": texture, "occlusion": None, "alphaMode": alpha, "alphaCutoff": cutoff}


class PlanTest(unittest.TestCase):
    def test_each_triangle_moves_by_whole_tiles(self):
        shifts, tiles = atlas.plan_uvs([[(2.2, 0.1), (2.8, 0.1), (2.2, 0.9)], [(-0.5, 0.0), (0.4, 0.0), (0.4, 1.0)]], (REPEAT, REPEAT))
        self.assertEqual([(2, 0), (-1, 0)], shifts)
        self.assertEqual((2, 1), tiles)  # the second spans 0.5 to 1.4

    def test_mirrored_shifts_are_even_and_clamped_ones_none(self):
        shifts, tiles = atlas.plan_uvs([[(3.2, 5.5), (3.4, 5.5), (3.2, 5.9)]], (MIRROR, CLAMP))
        self.assertEqual([(2, 0)], shifts)
        self.assertEqual((2, 1), tiles)


class BuildTest(unittest.TestCase):
    def setUp(self):
        self.images = {
            0: Image.new("RGBA", (300, 200), (200, 50, 50, 255)),
            1: Image.new("RGBA", (64, 64), (20, 120, 220, 255)),
        }

    def test_one_plain_texture_is_the_atlas_and_keeps_its_uvs(self):
        uvs = [((0.1, 0.2), (0.9, 0.2), (0.5, 0.8))]
        image, mapped, warnings, has_image = atlas.build({0: (material(image=0), uvs)}, self.images.get, 1024, False)
        self.assertEqual((512, 512), image.size)
        self.assertEqual("RGB", image.mode)
        self.assertEqual(uvs, mapped[0])
        self.assertTrue(has_image)
        self.assertEqual([], warnings)

    def test_cells_land_inside_a_power_of_two_atlas_with_padding_from_their_edges(self):
        groups = {
            0: (material(image=0), [((0, 0), (1, 0), (1, 1))]),
            1: (material(image=1), [((0, 0), (2, 0), (2, 1))]),
            2: (material(color=(0.5, 0.5, 0.5, 1.0)), [((0, 0), (0, 0), (0, 0))]),
        }
        image, mapped, _, _ = atlas.build(groups, self.images.get, 1024, False)
        self.assertEqual((512, 512), image.size)
        size = image.size[0]
        for key, triangles in mapped.items():
            for tri in triangles:
                for u, v in tri:
                    self.assertTrue(0 <= u <= 1 and 0 <= v <= 1, (key, u, v))
        u, v = mapped[0][0][0]
        x, y = round(u * size), round(v * size)
        self.assertEqual((200, 50, 50), image.getpixel((x - 2, y - 2)))  # the padding repeats the cell's corner
        self.assertEqual((188, 188, 188), image.getpixel((round(mapped[2][0][0][0] * size), round(mapped[2][0][0][1] * size))))

    def test_a_linear_color_factor_darkens_in_srgb(self):
        white = {0: Image.new("RGBA", (8, 8), (255, 255, 255, 255))}
        image, _, _, _ = atlas.build({0: (material(image=0, color=(0.5, 1.0, 1.0, 1.0)), [((0, 0), (1, 0), (1, 1))])}, white.get, 64, False)
        self.assertEqual((188, 255, 255), image.getpixel((4, 4)))

    def test_too_many_repeats_fall_back_to_the_average_color(self):
        groups = {0: (material(image=1), [((0, 0), (20, 0), (20, 1))])}
        image, mapped, warnings, has_image = atlas.build(groups, self.images.get, 256, False)
        self.assertTrue(any("average color" in w for w in warnings))
        self.assertFalse(has_image)
        u, v = mapped[0][0][0]
        self.assertEqual((20, 120, 220), image.getpixel((int(u * image.size[0]), int(v * image.size[0]))))

    def test_cutouts_get_a_hard_edge_and_transparent_texels_take_nearby_color(self):
        leaf = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
        for x in range(8, 24):
            for y in range(8, 24):
                leaf.putpixel((x, y), (40, 160, 40, 200 if x < 16 else 90))
        groups = {0: (material(image=0, alpha="MASK", cutoff=0.5), [((0, 0), (1, 0), (1, 1))])}
        image, _, _, _ = atlas.build(groups, {0: leaf}.get, 256, True)
        self.assertEqual("RGBA", image.mode)
        alphas = {image.getpixel((x, 20 * image.size[0] // 32))[3] for x in range(image.size[0])}
        self.assertEqual({0, 255}, alphas)
        r, g, b, a = image.getpixel((1, 1))
        self.assertEqual(0, a)
        self.assertGreater(g, r)  # filled with the leaf's green, not black

    def test_cells_too_big_together_shrink_evenly(self):
        big = {0: Image.new("RGBA", (1024, 1024), (255, 0, 0, 255)), 1: Image.new("RGBA", (1024, 1024), (0, 255, 0, 255))}
        groups = {0: (material(image=0), [((0, 0), (1, 0), (1, 1))]), 1: (material(image=1), [((0, 0), (1, 0), (1, 1))])}
        image, mapped, _, _ = atlas.build(groups, big.get, 1024, False)
        self.assertEqual((1024, 1024), image.size)
        self.assertLess(mapped[0][0][1][0] - mapped[0][0][0][0], 0.5)


if __name__ == "__main__":
    unittest.main()
