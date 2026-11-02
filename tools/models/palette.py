"""The shared palette: 16 × 16 swatches of 16 px, four shades per color (PRD §6.2, §6.4)."""
from PIL import Image

GLASS = "glass"

COLORS = {
    # From the web planner's `MAT` in farm.js.
    "lawn": "8cc154", "lawnDk": "77a943", "soil": "7a5335", "soilDk": "5f3f27", "edge": "a9764a", "wood": "b98a58",
    "woodDk": "8c6338", "woodLt": "d0a771", "plank": "c79463", "stem": "5f9a3c", "vine": "53853a", "leaf": "69ac3f",
    "leafLt": "8cc85c", "leafDk": "4d8531", "tomato": "e2543a", "lettuce": "9ad167", "lettuceIn": "c4e08a", "grape": "7d4f9e",
    "cornStalk": "83ad48", "cornLeaf": "9cc255", "cob": "f1c33d", "husk": "d8c064", "pumpkin": "e07f34", "pumpkinDk": "c96a26",
    "stone": "bcb3a2", "stoneDk": "a79b86", "terracotta": "c9744a", "rosemary": "4f7c46", "basil": "6fbf4a", "thyme": "8a9b58",
    "bloom": "b083bd", "compost": "4a3524", "compostBits": "7c6a3a", "roofRed": "b35340", "roofGray": "8f9497", "white": "f1e7d2",
    GLASS: "bfe6ea", "metal": "aab0b4", "metalDk": "6f7679", "water": "3f86b0", "barrel": "4a7fa0", "bee": "f1c33d",
    "beeDk": "3a2f22", "door": "77502f", "dark": "4a3a2b",
    # New for the homestead models.
    "fruit": "e8743b", "berry": "4b3f8f", "tankBlack": "3b3b3b", "panelBlue": "2f4f7f", "gravel": "c9bfae", "wire": "9aa3a8",
}

SIZE = 256
SWATCHES = 16
SWATCH_PX = SIZE // SWATCHES
SHADES = (0.55, 0.70, 0.85, 1.00)
BAKE_LIGHT = (0.4777, 0.7961, 0.3715)
MAX_COLOR_INDEX = 63

_SORTED = sorted(set(COLORS.values()))


def rgb(name):
    value = COLORS[name]
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))


def color_index(name):
    return _SORTED.index(COLORS[name])


def shade_level(normal):
    """The nearest of the four shades to the Lambert factor 0.45 + 0.55 · max(0, n · L)."""
    factor = 0.45 + 0.55 * max(0.0, sum(n * l for n, l in zip(normal, BAKE_LIGHT)))
    return min(range(len(SHADES)), key=lambda level: abs(SHADES[level] - factor))


def uv(name, normal):
    """The center of the triangle's swatch, top-left origin."""
    swatch = color_index(name) * len(SHADES) + shade_level(normal)
    return ((swatch % SWATCHES + 0.5) / SWATCHES, (swatch // SWATCHES + 0.5) / SWATCHES)


def image(baked):
    """`palette.png` repeats each base color in all four shade swatches; `palette_baked.png` multiplies each by its shade."""
    if len(_SORTED) - 1 > MAX_COLOR_INDEX:
        raise ValueError(f"{len(_SORTED)} colors, the palette holds {MAX_COLOR_INDEX + 1}")
    out = Image.new("RGB", (SIZE, SIZE), (0, 0, 0))
    for index, value in enumerate(_SORTED):
        base = tuple(int(value[i:i + 2], 16) for i in (0, 2, 4))
        for level, shade in enumerate(SHADES):
            swatch = index * len(SHADES) + level
            color = tuple(round(c * shade) for c in base) if baked else base
            x = swatch % SWATCHES * SWATCH_PX
            y = swatch // SWATCHES * SWATCH_PX
            out.paste(color, (x, y, x + SWATCH_PX, y + SWATCH_PX))
    return out
