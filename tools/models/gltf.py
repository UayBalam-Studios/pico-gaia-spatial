"""
Reads a glTF 2.0 file, GLB or `.gltf` with its data embedded, into world-space triangles grouped by primitive, with each
material's color, texture, alpha and sidedness (PRD §6.4, imported models). Stdlib, plus Pillow for the images.

It refuses what it can't bring in faithfully (compressed meshes, KTX2-only textures, sparse accessors, instancing, external
files) with a message saying what to change in the export. It ignores, with a warning, what Gaia doesn't draw: skins (the
rest pose is used), morph targets, animations, vertex colors and the normal, metal-roughness and emissive maps.
"""
import base64
import io
import json
import math
import struct

GLB_MAGIC = b"glTF"
CHUNK_JSON = 0x4E4F534A
CHUNK_BIN = 0x004E4942
REPEAT = 10497
CLAMP = 33071
MIRROR = 33648
TRIANGLES, STRIP, FAN = 4, 5, 6
COMPONENTS = {"SCALAR": 1, "VEC2": 2, "VEC3": 3, "VEC4": 4, "MAT2": 4, "MAT3": 9, "MAT4": 16}
FORMATS = {5120: ("b", 1, 127.0), 5121: ("B", 1, 255.0), 5122: ("h", 2, 32767.0), 5123: ("H", 2, 65535.0),
           5125: ("I", 4, 4294967295.0), 5126: ("f", 4, None)}
REFUSED = {
    "KHR_draco_mesh_compression": "its meshes are Draco-compressed: export again without Draco compression",
    "EXT_meshopt_compression": "its buffers are meshopt-compressed: export again without meshopt compression",
    "EXT_mesh_gpu_instancing": "it uses GPU instancing: apply the instances (Blender: Make Instances Real) and export again",
}
SUPPORTED = {
    "KHR_texture_transform", "KHR_materials_transmission", "KHR_materials_unlit", "KHR_mesh_quantization",
    "KHR_materials_emissive_strength", "KHR_materials_ior", "KHR_materials_volume", "KHR_materials_specular",
    "KHR_materials_clearcoat", "KHR_materials_sheen", "KHR_materials_iridescence", "KHR_materials_anisotropy",
    "KHR_materials_dispersion", "KHR_lights_punctual", "KHR_materials_variants", "KHR_texture_basisu", "EXT_texture_webp",
}
DEFAULT_MATERIAL = {
    "name": "(no material)", "color": (1.0, 1.0, 1.0, 1.0), "texture": None, "occlusion": None, "alphaMode": "OPAQUE",
    "alphaCutoff": 0.5, "doubleSided": False, "metallic": 1.0, "roughness": 1.0, "transmission": 0.0, "unlit": False,
}


class GltfError(ValueError):
    """A file this importer can't bring in; the message says why and what to do."""


def load(data, name="model"):
    """Parses [data], the bytes of a `.glb` or an embedded `.gltf`. Returns a dict, see [_Reader.result]."""
    return _Reader(data, name).result()


def load_file(path):
    with open(path, "rb") as f:
        return load(f.read(), path)


def _identity():
    return [1.0, 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 1.0, 0, 0, 0, 0, 1.0]


def _multiply(a, b):
    """Column-major 4×4 matrices, as glTF stores them: a × b."""
    out = [0.0] * 16
    for col in range(4):
        for row in range(4):
            out[col * 4 + row] = sum(a[k * 4 + row] * b[col * 4 + k] for k in range(4))
    return out


def _trs(node):
    if "matrix" in node:
        return [float(v) for v in node["matrix"]]
    tx, ty, tz = node.get("translation", (0.0, 0.0, 0.0))
    x, y, z, w = node.get("rotation", (0.0, 0.0, 0.0, 1.0))
    sx, sy, sz = node.get("scale", (1.0, 1.0, 1.0))
    rotation = [
        1 - 2 * (y * y + z * z), 2 * (x * y + z * w), 2 * (x * z - y * w),
        2 * (x * y - z * w), 1 - 2 * (x * x + z * z), 2 * (y * z + x * w),
        2 * (x * z + y * w), 2 * (y * z - x * w), 1 - 2 * (x * x + y * y),
    ]
    return [
        rotation[0] * sx, rotation[1] * sx, rotation[2] * sx, 0.0,
        rotation[3] * sy, rotation[4] * sy, rotation[5] * sy, 0.0,
        rotation[6] * sz, rotation[7] * sz, rotation[8] * sz, 0.0,
        tx, ty, tz, 1.0,
    ]


def _normal_matrix(m):
    """The inverse transpose of [m]'s 3×3 part (row-major), and its determinant's sign."""
    a, b, c = m[0], m[4], m[8]
    d, e, f = m[1], m[5], m[9]
    g, h, i = m[2], m[6], m[10]
    det = a * (e * i - f * h) - b * (d * i - f * g) + c * (d * h - e * g)
    if abs(det) < 1e-20:
        return (a, b, c, d, e, f, g, h, i), 1.0
    inv = 1.0 / det
    # The inverse's transpose: the cofactor matrix over the determinant.
    return (
        (e * i - f * h) * inv, (f * g - d * i) * inv, (d * h - e * g) * inv,
        (c * h - b * i) * inv, (a * i - c * g) * inv, (b * g - a * h) * inv,
        (b * f - c * e) * inv, (c * d - a * f) * inv, (a * e - b * d) * inv,
    ), (1.0 if det > 0 else -1.0)


def srgb_to_linear(c):
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def linear_to_srgb(c):
    c = min(max(c, 0.0), 1.0)
    return c * 12.92 if c <= 0.0031308 else 1.055 * c ** (1 / 2.4) - 0.055


class _Reader:
    def __init__(self, data, name):
        self.name = name
        self.warnings = []
        self.json, self.bin = self._split(data)
        asset = self.json.get("asset") or {}
        if not str(asset.get("version", "")).startswith("2."):
            raise GltfError(f"glTF version {asset.get('version')!r}: Gaia reads glTF 2.0")
        for extension in self.json.get("extensionsRequired") or []:
            if extension in REFUSED:
                raise GltfError(f"{name}: {REFUSED[extension]}")
            if extension not in SUPPORTED:
                raise GltfError(f"{name}: it requires the extension {extension}, which Gaia can't read")
        for extension in self.json.get("extensionsUsed") or []:
            if extension in REFUSED:
                raise GltfError(f"{name}: {REFUSED[extension]}")
        self.buffers = [self._buffer(i, b) for i, b in enumerate(self.json.get("buffers") or [])]
        self._images = {}

    def _split(self, data):
        if data[:4] == GLB_MAGIC:
            if len(data) < 12:
                raise GltfError(f"{self.name}: truncated GLB")
            _, version, length = struct.unpack_from("<4sII", data, 0)
            if version != 2:
                raise GltfError(f"{self.name}: GLB version {version}: Gaia reads glTF 2.0")
            at, document, binary = 12, None, None
            while at + 8 <= min(length, len(data)):
                chunk_length, chunk_type = struct.unpack_from("<II", data, at)
                chunk = data[at + 8:at + 8 + chunk_length]
                if chunk_type == CHUNK_JSON and document is None:
                    document = json.loads(chunk.decode("utf-8"))
                elif chunk_type == CHUNK_BIN and binary is None:
                    binary = bytes(chunk)
                at += 8 + chunk_length
            if document is None:
                raise GltfError(f"{self.name}: a GLB with no JSON chunk")
            return document, binary
        try:
            return json.loads(data.decode("utf-8-sig")), None
        except (UnicodeDecodeError, ValueError):
            raise GltfError(f"{self.name}: not a GLB or glTF file") from None

    def _data_uri(self, uri, what):
        if not uri.startswith("data:"):
            raise GltfError(f"{self.name}: {what} is in a separate file ({uri}): export as one .glb, or embed the files")
        header, _, payload = uri.partition(",")
        if not header.endswith(";base64"):
            raise GltfError(f"{self.name}: {what} has a data URI that isn't base64")
        return base64.b64decode(payload)

    def _buffer(self, index, buffer):
        if "uri" in buffer:
            return self._data_uri(buffer["uri"], f"buffer {index}")
        if self.bin is None:
            raise GltfError(f"{self.name}: buffer {index} has no data")
        return self.bin

    def _view(self, index):
        view = self.json["bufferViews"][index]
        if "extensions" in view and "EXT_meshopt_compression" in view["extensions"]:
            raise GltfError(f"{self.name}: {REFUSED['EXT_meshopt_compression']}")
        start = view.get("byteOffset", 0)
        return self.buffers[view["buffer"]], start, view.get("byteLength", 0), view.get("byteStride")

    def accessor(self, index):
        """The accessor's elements as tuples of floats (normalized integers scaled to 0–1 or −1–1) or ints."""
        accessor = self.json["accessors"][index]
        if "sparse" in accessor:
            raise GltfError(f"{self.name}: accessor {index} is sparse: apply its morph targets or modifiers and export again")
        width = COMPONENTS[accessor["type"]]
        code, size, scale = FORMATS[accessor["componentType"]]
        count = accessor["count"]
        if "bufferView" not in accessor:
            return [tuple([0] * width)] * count
        data, start, _, stride = self._view(accessor["bufferView"])
        start += accessor.get("byteOffset", 0)
        element = size * width
        stride = stride or element
        normalized = accessor.get("normalized", False) and scale is not None
        if stride == element:
            values = struct.unpack_from(f"<{count * width}{code}", data, start)
            rows = [values[i:i + width] for i in range(0, len(values), width)]
        else:
            fmt = struct.Struct(f"<{width}{code}")
            rows = [fmt.unpack_from(data, start + i * stride) for i in range(count)]
        if normalized:
            rows = [tuple(max(v / scale, -1.0) for v in row) for row in rows]
        return rows

    def image(self, index):
        """Image [index] as an RGBA Pillow image."""
        if index not in self._images:
            from PIL import Image

            image = self.json["images"][index]
            if "bufferView" in image:
                data, start, length, _ = self._view(image["bufferView"])
                raw = data[start:start + length]
            elif "uri" in image:
                raw = self._data_uri(image["uri"], f"image {index}")
            else:
                raise GltfError(f"{self.name}: image {index} has no data")
            try:
                with Image.open(io.BytesIO(raw)) as opened:
                    self._images[index] = opened.convert("RGBA")
            except OSError as e:
                raise GltfError(f"{self.name}: image {index} doesn't decode ({e}): use PNG or JPEG textures") from None
        return self._images[index]

    def _texture(self, info, what):
        """A material's texture reference: its image, UV set, wrap modes and KHR_texture_transform."""
        if info is None:
            return None
        texture = self.json["textures"][info["index"]]
        source = texture.get("source")
        extensions = texture.get("extensions") or {}
        if source is None and "EXT_texture_webp" in extensions:
            source = extensions["EXT_texture_webp"].get("source")
        if source is None:
            if "KHR_texture_basisu" in extensions:
                raise GltfError(f"{self.name}: the {what} texture is KTX2 only: export PNG or JPEG textures")
            raise GltfError(f"{self.name}: the {what} texture has no image")
        sampler = (self.json.get("samplers") or [{}])[texture["sampler"]] if "sampler" in texture else {}
        transform = (info.get("extensions") or {}).get("KHR_texture_transform")
        tex_coord = info.get("texCoord", 0)
        if transform and "texCoord" in transform:
            tex_coord = transform["texCoord"]
        return {
            "image": source,
            "texCoord": tex_coord,
            "wrap": (sampler.get("wrapS", REPEAT), sampler.get("wrapT", REPEAT)),
            "transform": None if not transform else (
                tuple(transform.get("offset", (0.0, 0.0))), float(transform.get("rotation", 0.0)), tuple(transform.get("scale", (1.0, 1.0)))
            ),
            "strength": float(info.get("strength", 1.0)),
        }

    def materials(self):
        result = []
        for index, material in enumerate(self.json.get("materials") or []):
            pbr = material.get("pbrMetallicRoughness") or {}
            extensions = material.get("extensions") or {}
            for key, what in (("normalTexture", "normal"), ("emissiveTexture", "emissive")):
                if key in material:
                    self.warnings.append(f"material {index}: its {what} map is ignored")
            if "metallicRoughnessTexture" in pbr:
                self.warnings.append(f"material {index}: its metal-roughness map is ignored; the factors are used")
            result.append({
                "name": material.get("name") or f"material {index}",
                "color": tuple(float(v) for v in pbr.get("baseColorFactor", (1.0, 1.0, 1.0, 1.0))),
                "texture": self._texture(pbr.get("baseColorTexture"), f"material {index} color"),
                "occlusion": self._texture(material.get("occlusionTexture"), f"material {index} occlusion"),
                "alphaMode": material.get("alphaMode", "OPAQUE"),
                "alphaCutoff": float(material.get("alphaCutoff", 0.5)),
                "doubleSided": bool(material.get("doubleSided", False)),
                "metallic": float(pbr.get("metallicFactor", 1.0)),
                "roughness": float(pbr.get("roughnessFactor", 1.0)),
                "transmission": float((extensions.get("KHR_materials_transmission") or {}).get("transmissionFactor", 0.0)),
                "unlit": "KHR_materials_unlit" in extensions,
            })
        return result

    def _primitive(self, mesh_index, primitive, world, default_material):
        mode = primitive.get("mode", TRIANGLES)
        if mode not in (TRIANGLES, STRIP, FAN):
            self.warnings.append(f"mesh {mesh_index}: points and lines are skipped")
            return None
        attributes = primitive.get("attributes") or {}
        if "POSITION" not in attributes:
            return None
        extensions = primitive.get("extensions") or {}
        if "KHR_draco_mesh_compression" in extensions:
            raise GltfError(f"{self.name}: {REFUSED['KHR_draco_mesh_compression']}")
        if primitive.get("targets"):
            self.warnings.append(f"mesh {mesh_index}: its morph targets are ignored")
        if "COLOR_0" in attributes:
            self.warnings.append(f"mesh {mesh_index}: its vertex colors are ignored")
        local = self.accessor(attributes["POSITION"])
        count = len(local)
        if "indices" in primitive:
            indices = [row[0] for row in self.accessor(primitive["indices"])]
        else:
            indices = list(range(count))
        if mode == STRIP:
            triangles = [
                (indices[i], indices[i + 1], indices[i + 2]) if i % 2 == 0 else (indices[i + 1], indices[i], indices[i + 2])
                for i in range(len(indices) - 2)
            ]
        elif mode == FAN:
            triangles = [(indices[0], indices[i], indices[i + 1]) for i in range(1, len(indices) - 1)]
        else:
            triangles = [tuple(indices[i:i + 3]) for i in range(0, len(indices) - 2, 3)]
        triangles = [t for t in triangles if max(t) < count and t[0] != t[1] and t[1] != t[2] and t[0] != t[2]]
        m = world
        positions = [
            (m[0] * x + m[4] * y + m[8] * z + m[12], m[1] * x + m[5] * y + m[9] * z + m[13], m[2] * x + m[6] * y + m[10] * z + m[14])
            for x, y, z in local
        ]
        normal_matrix, sign = _normal_matrix(m)
        if sign < 0:
            triangles = [(a, c, b) for a, b, c in triangles]
        normals = None
        if "NORMAL" in attributes:
            n = normal_matrix
            normals = []
            for x, y, z in self.accessor(attributes["NORMAL"]):
                nx, ny, nz = n[0] * x + n[1] * y + n[2] * z, n[3] * x + n[4] * y + n[5] * z, n[6] * x + n[7] * y + n[8] * z
                length = math.sqrt(nx * nx + ny * ny + nz * nz) or 1.0
                normals.append((nx / length, ny / length, nz / length))
        uvs = {}
        for key, accessor in attributes.items():
            if key.startswith("TEXCOORD_"):
                uvs[int(key[9:])] = [(row[0], row[1]) for row in self.accessor(accessor)]
        material = primitive.get("material", default_material)
        return {"material": material, "positions": positions, "normals": normals, "uvs": uvs, "triangles": triangles}

    def primitives(self, default_material):
        nodes = self.json.get("nodes") or []
        scenes = self.json.get("scenes") or []
        if scenes:
            roots = scenes[self.json.get("scene", 0)].get("nodes") or []
        else:
            children = {c for node in nodes for c in node.get("children") or []}
            roots = [i for i in range(len(nodes)) if i not in children]
        if self.json.get("animations"):
            self.warnings.append("its animations are ignored")
        result = []
        stack = [(index, _identity()) for index in reversed(roots)]
        visited = set()
        while stack:
            index, parent = stack.pop()
            if index in visited:
                continue
            visited.add(index)
            node = nodes[index]
            if "EXT_mesh_gpu_instancing" in (node.get("extensions") or {}):
                raise GltfError(f"{self.name}: {REFUSED['EXT_mesh_gpu_instancing']}")
            world = _multiply(parent, _trs(node))
            if "mesh" in node:
                if "skin" in node:
                    self.warnings.append(f"node {index}: skinned, so it's brought in in its rest pose")
                for primitive in self.json["meshes"][node["mesh"]].get("primitives") or []:
                    built = self._primitive(node["mesh"], primitive, world, default_material)
                    if built and built["triangles"]:
                        result.append(built)
            for child in reversed(node.get("children") or []):
                stack.append((child, world))
        return result

    def result(self):
        """`materials` (the file's, then the default material), `primitives`, the `image` loader and `warnings`."""
        materials = self.materials()
        default = len(materials)
        primitives = self.primitives(default)
        if not primitives:
            raise GltfError(f"{self.name}: no triangles in its default scene")
        materials.append(dict(DEFAULT_MATERIAL))
        return {
            "materials": materials,
            "primitives": primitives,
            "image": self.image,
            "warnings": self.warnings,
            "triangles": sum(len(p["triangles"]) for p in primitives),
        }


def suggested_render(material):
    """What a material should render as: glass for transmission, see-through for blended or cut-out alpha, else opaque."""
    if material["transmission"] > 0:
        return "glass"
    if material["alphaMode"] in ("BLEND", "MASK"):
        return "transparent"
    return "opaque"


def material_settings(scene):
    """The sources.json `materials` list for a freshly imported file."""
    return [
        {"name": m["name"], "render": suggested_render(m), "doubleSided": m["doubleSided"]} for m in scene["materials"]
    ]
