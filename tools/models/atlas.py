"""
One texture per imported model part (PRD §6.4, imported models): every material of the part packed into a square atlas, so
the app draws the part with one material whatever the file held.

UVs end inside [0, 1] whatever the file's sampler did. A material that repeats its texture gets the repeats drawn into its
cell, and each triangle moves by whole tiles into the cell. Above [MAX_TILES_PER_AXIS] or [MAX_TILES] repeats it gets its
average color instead. So nothing depends on how the app's sampler wraps, which no 6.1.9 document says. The color factor is
multiplied in in linear light; ambient occlusion is multiplied in when it shares the color's UVs. See-through atlases keep
alpha (cut-outs get a hard edge at their cutoff) and fill fully transparent texels with nearby color, so filtering doesn't
darken the edges.
"""
import math

from PIL import Image, ImageFilter

from .gltf import CLAMP, MIRROR, linear_to_srgb, srgb_to_linear

MAX_TILES_PER_AXIS = 8
MAX_TILES = 16
PADDING_PX = 4
SOLID_CELL_PX = 8
MIN_ATLAS_PX = 64
TILE_EPSILON = 1e-4
FILL_RADII = (2, 6, 18)

_TO_LINEAR = [srgb_to_linear(i / 255) for i in range(256)]


def _lut(factor):
    """A 0–255 lookup that multiplies an sRGB channel by a linear [factor]."""
    return [round(linear_to_srgb(_TO_LINEAR[i] * factor) * 255) for i in range(256)]


def _transform(uv, transform):
    if not transform:
        return uv
    (ox, oy), rotation, (sx, sy) = transform
    c, s = math.cos(rotation), math.sin(rotation)
    u, v = uv[0] * sx, uv[1] * sy
    return (c * u + s * v + ox, -s * u + c * v + oy)


class Cell:
    """One material's place in an atlas: an image (or a flat color) repeated [tiles] times, and how its UVs map in."""

    def __init__(self, key, image, tiles, mirror):
        self.key = key
        self.image = image
        self.tiles = tiles
        self.mirror = mirror
        self.cutoff = None
        self.x = self.y = self.width = self.height = 0

    def size(self, scale):
        if self.image is None:
            return SOLID_CELL_PX, SOLID_CELL_PX
        w, h = self.image.size
        return max(1, round(w * self.tiles[0] * scale)), max(1, round(h * self.tiles[1] * scale))


def material_image(material, image_of, transparent):
    """The material's texture with its color factor and occlusion multiplied in, or None for a flat color."""
    texture = material["texture"]
    r, g, b, a = material["color"]
    if texture is None:
        return None
    image = image_of(texture["image"]).copy()
    bands = list(image.split())
    for i, factor in enumerate((r, g, b)):
        if factor != 1.0:
            bands[i] = bands[i].point(_lut(factor))
    if transparent and a != 1.0:
        bands[3] = bands[3].point(lambda v: round(v * a))
    image = Image.merge("RGBA", bands)
    occlusion = material.get("occlusion")
    if occlusion and occlusion["texCoord"] == texture["texCoord"] and occlusion["transform"] == texture["transform"]:
        strength = occlusion["strength"]
        ao = image_of(occlusion["image"]).getchannel("R").resize(image.size, Image.BILINEAR)
        factor = ao.point(lambda v: round(linear_to_srgb(1 + strength * (v / 255 - 1)) * 255))
        rgb = [_multiply(band, factor) for band in image.split()[:3]]
        image = Image.merge("RGBA", rgb + [image.getchannel("A")])
    return image


def _multiply(band, factor):
    from PIL import ImageChops

    return ImageChops.multiply(band, factor)


def flat_color(material, transparent):
    """A flat material's sRGB color, with alpha when see-through."""
    r, g, b, a = material["color"]
    return tuple(round(linear_to_srgb(v) * 255) for v in (r, g, b)) + (round(a * 255) if transparent else 255,)


def average_color(image):
    return image.convert("RGBA").resize((1, 1), Image.BOX).getpixel((0, 0))


def plan_uvs(triangle_uvs, wrap):
    """
    Moves each triangle by whole tiles so its UVs start in [0, 1), and how many tiles the material then spans per axis.
    [triangle_uvs] is a list of three (u, v) per triangle. Returns (shifts, tiles).
    """
    shifts, span_u, span_v = [], 1.0, 1.0
    for uvs in triangle_uvs:
        shift = []
        for axis, mode in enumerate(wrap):
            low = min(uv[axis] for uv in uvs)
            if mode == CLAMP:
                shift.append(0)
            elif mode == MIRROR:
                shift.append(2 * math.floor(low / 2 + TILE_EPSILON / 2))
            else:
                shift.append(math.floor(low + TILE_EPSILON))
        shifts.append(tuple(shift))
        span_u = max(span_u, max(uv[0] for uv in uvs) - shift[0])
        span_v = max(span_v, max(uv[1] for uv in uvs) - shift[1])
    tiles = tuple(1 if mode == CLAMP else max(1, math.ceil(span - TILE_EPSILON)) for span, mode in zip((span_u, span_v), wrap))
    return shifts, tiles


def tiled(image, tiles, mirror):
    """[image] repeated tiles[0] × tiles[1] times, every other copy mirrored for MIRRORED_REPEAT."""
    if tiles == (1, 1):
        return image
    w, h = image.size
    out = Image.new(image.mode, (w * tiles[0], h * tiles[1]))
    for ty in range(tiles[1]):
        for tx in range(tiles[0]):
            copy = image
            if mirror[0] and tx % 2:
                copy = copy.transpose(Image.FLIP_LEFT_RIGHT)
            if mirror[1] and ty % 2:
                copy = copy.transpose(Image.FLIP_TOP_BOTTOM)
            out.paste(copy, (tx * w, ty * h))
    return out


def _shelves(cells, size, scale):
    """Shelf packing, tallest first: whether the cells fit in [size]², placing them if they do."""
    x = y = shelf = 0
    for cell in cells:
        w, h = cell.size(scale)
        w, h = w + 2 * PADDING_PX, h + 2 * PADDING_PX
        if w > size or h > size:
            return False
        if x + w > size:
            x, y, shelf = 0, y + shelf, 0
        if y + h > size:
            return False
        cell.x, cell.y = x + PADDING_PX, y + PADDING_PX
        cell.width, cell.height = w - 2 * PADDING_PX, h - 2 * PADDING_PX
        x += w
        shelf = max(shelf, h)
    return True


def _power_of_two_at_least(n):
    return 1 << max(0, math.ceil(math.log2(max(n, 1))))


def pack(cells, max_size):
    """Places [cells] in the smallest square power-of-two atlas up to [max_size], shrinking them evenly if they must."""
    order = sorted(cells, key=lambda c: (-c.size(1.0)[1], -c.size(1.0)[0], c.key))
    size = MIN_ATLAS_PX
    while size < max_size and not _shelves(order, size, 1.0):
        size *= 2
    if _shelves(order, size, 1.0):
        return size, 1.0
    low, high = 0.0, 1.0
    for _ in range(24):
        middle = (low + high) / 2
        if _shelves(order, size, middle):
            low = middle
        else:
            high = middle
    if not _shelves(order, size, low):
        raise ValueError(f"{len(cells)} materials don't fit a {size} px atlas")
    return size, low


def _paste_padded(atlas, image, x, y):
    """Pastes [image] at (x, y) and repeats its edge pixels into the padding around it."""
    w, h = image.size
    atlas.paste(image, (x, y))
    p = PADDING_PX
    atlas.paste(image.crop((0, 0, w, 1)).resize((w, p)), (x, y - p))
    atlas.paste(image.crop((0, h - 1, w, h)).resize((w, p)), (x, y + h))
    atlas.paste(image.crop((0, 0, 1, h)).resize((p, h)), (x - p, y))
    atlas.paste(image.crop((w - 1, 0, w, h)).resize((p, h)), (x + w, y))
    for cx, cy, px, py in ((0, 0, x - p, y - p), (w - 1, 0, x + w, y - p), (0, h - 1, x - p, y + h), (w - 1, h - 1, x + w, y + h)):
        atlas.paste(image.crop((cx, cy, cx + 1, cy + 1)).resize((p, p)), (px, py))


def fill_transparent(image):
    """Gives fully transparent texels the color of the nearest see-through or opaque ones, keeping their alpha at 0."""
    alpha = image.getchannel("A")
    if alpha.getextrema()[0] > 0:
        return image
    result = image
    hole = alpha.point(lambda v: 255 if v == 0 else 0)
    premultiplied = image.convert("RGBa")
    for radius in FILL_RADII:
        blurred = premultiplied.filter(ImageFilter.GaussianBlur(radius)).convert("RGBA")
        weight = blurred.getchannel("A").point(lambda v: 255 if v > 0 else 0)
        mask = Image.composite(hole, Image.new("L", image.size, 0), weight)
        rgb = Image.composite(blurred.convert("RGB"), result.convert("RGB"), mask)
        result = Image.merge("RGBA", list(rgb.split()) + [alpha])
        hole = Image.composite(Image.new("L", image.size, 0), hole, weight)
    return result


def build(groups, image_of, max_size, transparent):
    """
    The atlas for one part. [groups] maps a material key to (material, [three (u, v) per triangle]). Returns (atlas image,
    {key: [three atlas (u, v) per triangle]}, warnings, whether any cell holds an image). Opaque atlases are RGB,
    see-through ones RGBA.
    """
    warnings = []
    cells = []
    plans = {}
    for key, (material, triangle_uvs) in groups.items():
        texture = material["texture"]
        image = material_image(material, image_of, transparent)
        if image is None:
            color = flat_color(material, transparent)
            cell = Cell(key, None, (1, 1), (False, False))
            cell.color = color
            cells.append(cell)
            plans[key] = None
            continue
        uvs = [[_transform(uv, texture["transform"]) for uv in tri] for tri in triangle_uvs]
        shifts, tiles = plan_uvs(uvs, texture["wrap"])
        if tiles[0] > MAX_TILES_PER_AXIS or tiles[1] > MAX_TILES_PER_AXIS or tiles[0] * tiles[1] > MAX_TILES:
            warnings.append(f"{material['name']}: its texture repeats {tiles[0]} × {tiles[1]} times, so it's drawn in its average color")
            cell = Cell(key, None, (1, 1), (False, False))
            cell.color = average_color(image) if transparent else average_color(image)[:3] + (255,)
            cells.append(cell)
            plans[key] = None
            continue
        mirror = tuple(mode == MIRROR for mode in texture["wrap"])
        clamp = tuple(mode == CLAMP for mode in texture["wrap"])
        cell = Cell(key, image, tiles, mirror)
        cell.cutoff = round(material["alphaCutoff"] * 255) if transparent and material["alphaMode"] == "MASK" else None
        cells.append(cell)
        plans[key] = (uvs, shifts, tiles, clamp)
    single = len(cells) == 1 and cells[0].image is not None and cells[0].tiles == (1, 1)
    if single:
        cell = cells[0]
        size = min(max_size, max(MIN_ATLAS_PX, _power_of_two_at_least(max(cell.image.size))))
        atlas = cell.image.resize((size, size), Image.LANCZOS) if cell.image.size != (size, size) else cell.image
        cell.x = cell.y = 0
        cell.width = cell.height = size
    else:
        size, scale = pack(cells, max_size)
        atlas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        for cell in cells:
            if cell.image is None:
                content = Image.new("RGBA", (cell.width, cell.height), cell.color)
            else:
                content = tiled(cell.image, cell.tiles, cell.mirror).resize((cell.width, cell.height), Image.LANCZOS)
            _paste_padded(atlas, content, cell.x, cell.y)
    mapped = {}
    for cell in cells:
        material, triangle_uvs = groups[cell.key]
        plan = plans[cell.key]
        if plan is None:
            center = ((cell.x + cell.width / 2) / size, (cell.y + cell.height / 2) / size)
            mapped[cell.key] = [(center, center, center) for _ in triangle_uvs]
            continue
        uvs, shifts, tiles, clamp = plan
        out = []
        for tri, (su, sv) in zip(uvs, shifts):
            corners = []
            for u, v in tri:
                u, v = u - su, v - sv
                if clamp[0]:
                    u = min(max(u, 0.0), 1.0)
                if clamp[1]:
                    v = min(max(v, 0.0), 1.0)
                u = min(max(u / tiles[0], 0.0), 1.0)
                v = min(max(v / tiles[1], 0.0), 1.0)
                corners.append(((cell.x + u * cell.width) / size, (cell.y + v * cell.height) / size))
            out.append(tuple(corners))
        mapped[cell.key] = out
    for cell in cells:
        if cell.cutoff is not None:
            # A cut-out's hard edge, made at the atlas's size so resizing doesn't soften it again.
            p = 0 if single else PADDING_PX
            box = (cell.x - p, cell.y - p, cell.x + cell.width + p, cell.y + cell.height + p)
            region = atlas.crop(box)
            region.putalpha(region.getchannel("A").point(lambda v, cutoff=cell.cutoff: 255 if v >= cutoff else 0))
            atlas.paste(region, box[:2])
    if transparent:
        atlas = fill_transparent(atlas.convert("RGBA"))
    else:
        atlas = atlas.convert("RGB")
    return atlas, mapped, warnings, any(cell.image is not None for cell in cells)
