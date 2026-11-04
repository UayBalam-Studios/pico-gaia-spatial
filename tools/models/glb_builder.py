"""
Writes small glTF 2.0 binaries (GLB) from Python data: the importer's test fixtures and the probe model (`probe_glb.py`).
Stdlib, plus Pillow for the embedded PNG and JPEG images.
"""
import io
import json
import struct

from .gltf import CHUNK_BIN, CHUNK_JSON, GLB_MAGIC, REPEAT

_CODES = {"f": 5126, "I": 5125, "H": 5123, "B": 5121}
_TYPES = {1: "SCALAR", 2: "VEC2", 3: "VEC3", 4: "VEC4"}


class GlbBuilder:
    def __init__(self, generator="Gaia glb_builder"):
        self.json = {
            "asset": {"version": "2.0", "generator": generator},
            "scene": 0,
            "scenes": [{"nodes": []}],
            "nodes": [],
            "meshes": [],
            "materials": [],
            "accessors": [],
            "bufferViews": [],
            "buffers": [],
        }
        self.bin = bytearray()

    def _list(self, key):
        return self.json.setdefault(key, [])

    def _view(self, data):
        while len(self.bin) % 4:
            self.bin.append(0)
        self._list("bufferViews").append({"buffer": 0, "byteOffset": len(self.bin), "byteLength": len(data)})
        self.bin += data
        return len(self.json["bufferViews"]) - 1

    def accessor(self, rows, code="f", normalized=False, bounds=False):
        """[rows] of 1–4 numbers each, stored tightly packed."""
        rows = [row if isinstance(row, (tuple, list)) else (row,) for row in rows]
        width = len(rows[0])
        data = struct.pack(f"<{len(rows) * width}{code}", *(v for row in rows for v in row))
        accessor = {"bufferView": self._view(data), "componentType": _CODES[code], "count": len(rows), "type": _TYPES[width]}
        if normalized:
            accessor["normalized"] = True
        if bounds:
            accessor["min"] = [min(row[i] for row in rows) for i in range(width)]
            accessor["max"] = [max(row[i] for row in rows) for i in range(width)]
        self._list("accessors").append(accessor)
        return len(self.json["accessors"]) - 1

    def image(self, pil_image, mime="image/png"):
        out = io.BytesIO()
        pil_image.save(out, "PNG" if mime == "image/png" else "JPEG", quality=92)
        self._list("images").append({"bufferView": self._view(out.getvalue()), "mimeType": mime})
        return len(self.json["images"]) - 1

    def texture(self, image, wrap=(REPEAT, REPEAT)):
        self._list("samplers").append({"wrapS": wrap[0], "wrapT": wrap[1]})
        self._list("textures").append({"source": image, "sampler": len(self.json["samplers"]) - 1})
        return len(self.json["textures"]) - 1

    def material(self, name, color=(1.0, 1.0, 1.0, 1.0), texture=None, alpha_mode=None, cutoff=None, double_sided=False,
                 transmission=None, tex_coord=0, transform=None, metallic=0.0, roughness=0.9):
        pbr = {"baseColorFactor": list(color), "metallicFactor": metallic, "roughnessFactor": roughness}
        if texture is not None:
            info = {"index": texture}
            if tex_coord:
                info["texCoord"] = tex_coord
            if transform:
                info["extensions"] = {"KHR_texture_transform": transform}
                self._use("KHR_texture_transform")
            pbr["baseColorTexture"] = info
        material = {"name": name, "pbrMetallicRoughness": pbr}
        if alpha_mode:
            material["alphaMode"] = alpha_mode
        if cutoff is not None:
            material["alphaCutoff"] = cutoff
        if double_sided:
            material["doubleSided"] = True
        if transmission is not None:
            material["extensions"] = {"KHR_materials_transmission": {"transmissionFactor": transmission}}
            self._use("KHR_materials_transmission")
        self._list("materials").append(material)
        return len(self.json["materials"]) - 1

    def _use(self, extension, required=False):
        used = self._list("extensionsUsed")
        if extension not in used:
            used.append(extension)
        if required and extension not in self._list("extensionsRequired"):
            self.json["extensionsRequired"].append(extension)

    def mesh(self, primitives):
        """Each primitive: positions, and optionally normals, uvs, uvs1, indices, material and mode."""
        built = []
        for p in primitives:
            attributes = {"POSITION": self.accessor(p["positions"], bounds=True)}
            if p.get("normals"):
                attributes["NORMAL"] = self.accessor(p["normals"])
            if p.get("uvs"):
                attributes["TEXCOORD_0"] = self.accessor(p["uvs"])
            if p.get("uvs1"):
                attributes["TEXCOORD_1"] = self.accessor(p["uvs1"])
            primitive = {"attributes": attributes}
            if p.get("indices") is not None:
                wide = max(p["indices"]) > 0xFFFF
                primitive["indices"] = self.accessor(list(p["indices"]), "I" if wide else "H")
            if p.get("material") is not None:
                primitive["material"] = p["material"]
            if p.get("mode") is not None:
                primitive["mode"] = p["mode"]
            built.append(primitive)
        self.json["meshes"].append({"primitives": built})
        return len(self.json["meshes"]) - 1

    def node(self, mesh=None, translation=None, rotation=None, scale=None, matrix=None, children=None, root=True):
        node = {}
        for key, value in (("mesh", mesh), ("translation", translation), ("rotation", rotation), ("scale", scale),
                           ("matrix", matrix), ("children", children)):
            if value is not None:
                node[key] = list(value) if isinstance(value, tuple) else value
        self.json["nodes"].append(node)
        index = len(self.json["nodes"]) - 1
        if root:
            self.json["scenes"][0]["nodes"].append(index)
        return index

    def to_bytes(self):
        while len(self.bin) % 4:
            self.bin.append(0)
        document = dict(self.json)
        document["buffers"] = [{"byteLength": len(self.bin)}]
        for key in ("materials",):
            if not document[key]:
                del document[key]
        text = json.dumps(document, separators=(",", ":")).encode("utf-8")
        text += b" " * (-len(text) % 4)
        chunks = struct.pack("<II", len(text), CHUNK_JSON) + text + struct.pack("<II", len(self.bin), CHUNK_BIN) + bytes(self.bin)
        return GLB_MAGIC + struct.pack("<II", 2, 12 + len(chunks)) + chunks


def box(width, height, depth, center=(0.0, 0.0, 0.0)):
    """A box's 24 vertices (4 per face, outward normals), its uvs (each face 0–1) and 36 indices, counterclockwise."""
    cx, cy, cz = center
    w, h, d = width / 2, height / 2, depth / 2
    faces = [
        ((0, 0, 1), [(-w, -h, d), (w, -h, d), (w, h, d), (-w, h, d)]),
        ((0, 0, -1), [(w, -h, -d), (-w, -h, -d), (-w, h, -d), (w, h, -d)]),
        ((1, 0, 0), [(w, -h, d), (w, -h, -d), (w, h, -d), (w, h, d)]),
        ((-1, 0, 0), [(-w, -h, -d), (-w, -h, d), (-w, h, d), (-w, h, -d)]),
        ((0, 1, 0), [(-w, h, d), (w, h, d), (w, h, -d), (-w, h, -d)]),
        ((0, -1, 0), [(-w, -h, -d), (w, -h, -d), (w, -h, d), (-w, -h, d)]),
    ]
    positions, normals, uvs, indices = [], [], [], []
    for normal, corners in faces:
        base = len(positions)
        for (x, y, z), uv in zip(corners, ((0, 1), (1, 1), (1, 0), (0, 0))):
            positions.append((x + cx, y + cy, z + cz))
            normals.append(normal)
            uvs.append(uv)
        indices += [base, base + 1, base + 2, base, base + 2, base + 3]
    return positions, normals, uvs, indices


def quad(width, height, center=(0.0, 0.0, 0.0), facing="z", uv_scale=1.0):
    """A flat rectangle facing +Z (upright) or +Y (lying), with uvs 0–[uv_scale]."""
    cx, cy, cz = center
    w, h = width / 2, height / 2
    if facing == "z":
        corners = [(-w, -h, 0), (w, -h, 0), (w, h, 0), (-w, h, 0)]
        normal = (0, 0, 1)
    else:
        corners = [(-w, 0, h), (w, 0, h), (w, 0, -h), (-w, 0, -h)]
        normal = (0, 1, 0)
    positions = [(x + cx, y + cy, z + cz) for x, y, z in corners]
    s = uv_scale
    return positions, [normal] * 4, [(0, s), (s, s), (s, 0), (0, 0)], [0, 1, 2, 0, 2, 3]
