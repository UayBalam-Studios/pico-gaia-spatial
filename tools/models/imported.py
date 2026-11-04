"""
Brings a GLB in as a Gaia model (PRD §6.4, imported models): the file's triangles, turned and scaled as sources.json says,
standing on the ground centered like every model, with its own texture atlases instead of the palette.

Each triangle goes to the slot its material renders as: opaque (slot 0, the `texture` atlas), Gaia's flat glass (slot 1)
or see-through (slot 2, the `alphaTexture` atlas); hidden materials are left out. Double-sided materials get a reversed
copy of each triangle, so nothing depends on the app's face culling. Vertices keep the file's smooth normals and are only
split where a triangle's UVs moved into another tile.
"""
import math
import os

from PIL import Image

from . import atlas, gltf, gmesh, hull, thumbs

SLOTS = {"opaque": gmesh.OPAQUE, "glass": gmesh.GLASS, "transparent": gmesh.TRANSPARENT}
GPU_MIP_FACTOR = 4 / 3
MIN_AREA = 1e-12


def rotation_matrix(degrees):
    """Euler XYZ in degrees, as three.js orders it: R = Rx · Ry · Rz, row-major."""
    x, y, z = (math.radians(d) for d in degrees)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return (
        (cy * cz, -cy * sz, sy),
        (sx * sy * cz + cx * sz, -sx * sy * sz + cx * cz, -sx * cy),
        (-cx * sy * cz + sx * sz, cx * sy * sz + sx * cz, cx * cy),
    )


def _apply(m, v):
    return (
        m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
        m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
        m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2],
    )


def _face_normal(a, b, c):
    u = (b[0] - a[0], b[1] - a[1], b[2] - a[2])
    v = (c[0] - a[0], c[1] - a[1], c[2] - a[2])
    n = (u[1] * v[2] - u[2] * v[1], u[2] * v[0] - u[0] * v[2], u[0] * v[1] - u[1] * v[0])
    length = math.sqrt(n[0] ** 2 + n[1] ** 2 + n[2] ** 2)
    return (n[0] / length, n[1] / length, n[2] / length) if length > 0 else (0.0, 1.0, 0.0), length


def inspect(scene):
    """What the editor shows about a file before it's built: triangles, vertices, raw bounds and each material."""
    points = [p for prim in scene["primitives"] for p in prim["positions"]]
    low = [min(p[i] for p in points) for i in range(3)]
    high = [max(p[i] for p in points) for i in range(3)]
    materials = []
    for material in scene["materials"]:
        texture = material["texture"]
        px = None
        if texture is not None:
            px = list(scene["image"](texture["image"]).size)
        materials.append({
            "name": material["name"], "alphaMode": material["alphaMode"], "doubleSided": material["doubleSided"],
            "transmission": material["transmission"], "texturePx": px, "suggested": gltf.suggested_render(material),
        })
    used = {prim["material"] for prim in scene["primitives"]}
    for index, material in enumerate(materials):
        material["used"] = index in used
    return {
        "triangles": scene["triangles"],
        "vertices": sum(len(prim["positions"]) for prim in scene["primitives"]),
        "min": low, "max": high, "materials": materials, "warnings": list(scene["warnings"]),
    }


def _settings(entry, scene, name):
    settings = entry.get("materials") or []
    if len(settings) != len(scene["materials"]):
        raise ValueError(
            f"{name} has {len(scene['materials'])} materials (with glTF's default) and sources.json lists {len(settings)}: "
            "upload it again in the catalog editor"
        )
    return settings


def build(item, entry, stage, glb_dir, scene=None):
    """Writes the item's `.gmesh`, atlases and thumbnail into [stage]; returns its meta.json entry and report."""
    type_id = item["id"]
    path = os.path.join(glb_dir, entry["file"])
    if scene is None:
        scene = gltf.load_file(path)
    settings = _settings(entry, scene, entry["file"])
    warnings = list(scene["warnings"])
    rotation = rotation_matrix(entry.get("rotationDeg") or (0.0, 0.0, 0.0))
    scale = float(entry["scale"]) * float(item.get("modelScale", 1.0))

    # Every kept triangle: (slot, material, primitive, corner vertex indices, reversed copy).
    prims = []
    triangles = []
    for pi, prim in enumerate(scene["primitives"]):
        setting = settings[prim["material"]]
        if setting["render"] == "hidden":
            prims.append(None)
            continue
        positions = [_apply(rotation, p) for p in prim["positions"]]
        normals = [_apply(rotation, n) for n in prim["normals"]] if prim["normals"] else None
        prims.append((positions, normals))
        slot = SLOTS[setting["render"]]
        for corners in prim["triangles"]:
            a, b, c = (positions[i] for i in corners)
            if _face_normal(a, b, c)[1] < MIN_AREA:
                continue
            triangles.append((slot, prim["material"], pi, corners, False))
            if setting["doubleSided"]:
                triangles.append((slot, prim["material"], pi, (corners[0], corners[2], corners[1]), True))
    if not triangles:
        raise ValueError(f"{entry['file']}: every material is hidden, so nothing is left to draw")

    used = {(pi, i) for _, _, pi, corners, _ in triangles for i in corners}
    points = [prims[pi][0][i] for pi, i in used]
    low = [min(p[k] for p in points) for k in range(3)]
    high = [max(p[k] for p in points) for k in range(3)]
    cx, cz, y0 = (low[0] + high[0]) / 2, (low[2] + high[2]) / 2, low[1]

    def place(p):
        return ((p[0] - cx) * scale, (p[1] - y0) * scale, (p[2] - cz) * scale)

    # Atlases: per see-through or opaque slot, every material's triangles and their UVs.
    atlas_uvs = {}
    textures = {}
    has_image = {}
    for slot, transparent in ((gmesh.OPAQUE, False), (gmesh.TRANSPARENT, True)):
        groups = {}
        order = {}
        for n, (tri_slot, material_index, pi, corners, _) in enumerate(triangles):
            if tri_slot != slot:
                continue
            material = scene["materials"][material_index]
            texture = material["texture"]
            uv_set = scene["primitives"][pi]["uvs"].get(texture["texCoord"]) if texture else None
            if texture is not None and uv_set is None:
                warnings.append(f"{material['name']}: its texture's UV set is missing, so it's drawn in its color factor")
                material = dict(material, texture=None)
            group = groups.setdefault(material_index, (material, []))
            group[1].append(tuple(uv_set[i] for i in corners) if group[0]["texture"] else ((0.0, 0.0),) * 3)
            order.setdefault(material_index, []).append(n)
        if not groups:
            continue
        image, mapped, atlas_warnings, has_image[slot] = atlas.build(groups, scene["image"], entry["textureSize"], transparent)
        warnings += atlas_warnings
        textures[slot] = image
        for material_index, indices in order.items():
            for n, uvs in zip(indices, mapped[material_index]):
                atlas_uvs[n] = uvs

    # Vertices: shared where a corner keeps the same place, side and atlas UV; split otherwise.
    positions, normals, uvs = [], [], []
    seen = {}
    runs = {gmesh.OPAQUE: [], gmesh.GLASS: [], gmesh.TRANSPARENT: []}
    thumb_triangles = []
    for n, (slot, material_index, pi, corners, flipped) in enumerate(triangles):
        source_positions, source_normals = prims[pi]
        corner_uvs = atlas_uvs.get(n, ((0.0, 0.0),) * 3)
        face = None
        if source_normals is None:
            face = _face_normal(*(source_positions[i] for i in corners))[0]
        out = []
        for i, uv in zip(corners, corner_uvs):
            key = (slot, pi, i, flipped, uv) if face is None else (n, i)
            index = seen.get(key)
            if index is None:
                index = len(positions)
                seen[key] = index
                positions.append(place(source_positions[i]))
                normal = face if face is not None else source_normals[i]
                if flipped and face is None:
                    normal = (-normal[0], -normal[1], -normal[2])
                normals.append(normal)
                uvs.append(uv)
            out.append(index)
        runs[slot].extend(out)
        thumb_triangles.append((positions[out[0]], positions[out[1]], positions[out[2]], slot, tuple(corner_uvs)))

    indices = []
    submeshes = []
    for slot in (gmesh.OPAQUE, gmesh.GLASS, gmesh.TRANSPARENT):
        if runs[slot]:
            submeshes.append((slot, len(indices), len(runs[slot])))
            indices.extend(runs[slot])
    low = [min(p[k] for p in positions) for k in range(3)]
    high = [max(p[k] for p in positions) for k in range(3)]
    models = os.path.join(stage, "models")
    gmesh.write(os.path.join(models, f"{type_id}.gmesh"), positions, normals, uvs, indices, submeshes, low + high)

    meta = {
        "triangles": len(indices) // 3,
        "min": [round(v, 6) for v in low],
        "max": [round(v, 6) for v in high],
        "height": round(high[1], 6),
        "submeshes": len(submeshes),
        "hull": [[round(v, 6) for v in p] for p in hull.shadow_hull(positions, high[1])],
    }
    stats = {"source": "glb", "vertices": len(positions), "drawCalls": len(submeshes), "texturePx": 0, "alphaPx": 0,
             "textureBytes": 0, "gpuBytes": 0}
    if gmesh.OPAQUE in textures:
        name = f"{type_id}.tex.jpg" if has_image[gmesh.OPAQUE] else f"{type_id}.tex.png"
        image = textures[gmesh.OPAQUE]
        if name.endswith(".jpg"):
            image.save(os.path.join(models, name), "JPEG", quality=entry["jpegQuality"], subsampling=2, optimize=True)
        else:
            image.save(os.path.join(models, name), "PNG")
        meta["texture"] = name
        stats["texturePx"] = image.size[0]
        stats["textureBytes"] += os.path.getsize(os.path.join(models, name))
        stats["gpuBytes"] += round(image.size[0] ** 2 * 4 * GPU_MIP_FACTOR)
    if gmesh.TRANSPARENT in textures:
        name = f"{type_id}.alpha.png"
        image = textures[gmesh.TRANSPARENT]
        image.save(os.path.join(models, name), "PNG")
        meta["alphaTexture"] = name
        stats["alphaPx"] = image.size[0]
        stats["textureBytes"] += os.path.getsize(os.path.join(models, name))
        stats["gpuBytes"] += round(image.size[0] ** 2 * 4 * GPU_MIP_FACTOR)
    for key in ("roughness", "metallic"):
        if entry.get(key) is not None:
            meta[key] = float(entry[key])

    thumb_textures = {slot: image.convert("RGBA") for slot, image in textures.items()}
    thumbs.render_textured(thumb_triangles, thumb_textures).save(os.path.join(stage, "thumbs", f"{type_id}.png"))
    stats["averageColor"] = average_color(thumb_triangles, thumb_textures)
    stats["slotTriangles"] = {str(slot): len(run) // 3 for slot, run in runs.items() if run}
    return {"meta": meta, "points": positions, "stats": stats, "warnings": warnings}


def average_color(triangles, textures):
    """The model's color as it looks: each triangle's atlas color at its center, weighted by its area. As #rrggbb."""
    pixels = {slot: (image.size[0], image.load()) for slot, image in textures.items()}
    total = [0.0, 0.0, 0.0]
    weight = 0.0
    for a, b, c, slot, uvs in triangles:
        area = _face_normal(a, b, c)[1]
        if slot == gmesh.GLASS:
            color = (0xBF, 0xE6, 0xEA)
        else:
            size, access = pixels[slot]
            u = sum(uv[0] for uv in uvs) / 3
            v = sum(uv[1] for uv in uvs) / 3
            color = access[min(int(u * size), size - 1), min(int(v * size), size - 1)][:3]
        for k in range(3):
            total[k] += color[k] * area
        weight += area
    if weight == 0:
        return "#808080"
    return "#" + "".join(f"{round(v / weight):02x}" for v in total)
