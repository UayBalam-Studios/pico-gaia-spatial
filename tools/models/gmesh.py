"""The `.gmesh` file (DATA-02), little-endian."""
import array
import struct
import sys

MAGIC = b"GMSH"
VERSION = 1
FLAG_32_BIT = 1
OPAQUE = 0
GLASS = 1
TRANSPARENT = 2  # An imported model's see-through parts, drawn with its own alpha atlas.
MATERIALS = (OPAQUE, GLASS, TRANSPARENT)
HEADER = "<HHIIH"
SUBMESH = "<BII"


def write(path, positions, normals, uvs, indices, submeshes, bounds):
    """[submeshes] holds (material, first index, index count); [bounds] holds min x, y, z and max x, y, z."""
    with open(path, "wb") as f:
        f.write(encode(positions, normals, uvs, indices, submeshes, bounds))


def encode(positions, normals, uvs, indices, submeshes, bounds):
    """The file's bytes. [positions], [normals] and [uvs] hold rows of 3, 3 and 2 floats."""
    vertex_count = len(positions)
    wide = vertex_count > 0xFFFF
    parts = [MAGIC, struct.pack(HEADER, VERSION, FLAG_32_BIT if wide else 0, vertex_count, len(indices), len(submeshes))]
    for material, first, count in submeshes:
        parts.append(struct.pack(SUBMESH, material, first, count))
    for rows, width in ((positions, 3), (normals, 3), (uvs, 2)):
        flat = array.array("f", (v for row in rows for v in row))
        if len(flat) != vertex_count * width:
            raise ValueError(f"{len(flat)} floats for {vertex_count} vertices")
        parts.append(_little(flat).tobytes())
    parts.append(_little(array.array("I" if wide else "H", indices)).tobytes())
    parts.append(struct.pack("<6f", *bounds))
    return b"".join(parts)


def _little(values):
    if sys.byteorder != "little":
        values.byteswap()
    return values


def read(path):
    with open(path, "rb") as f:
        data = f.read()
    return header(data, path)


def header(data, path="gmesh"):
    """Counts, submeshes and bounds, after checking the magic, the version and the length."""
    if data[:4] != MAGIC:
        raise ValueError(f"{path}: bad magic")
    version, flags, vertex_count, index_count, submesh_count = struct.unpack_from(HEADER, data, 4)
    if version != VERSION:
        raise ValueError(f"{path}: version {version}")
    at = 4 + struct.calcsize(HEADER)
    submeshes = []
    for _ in range(submesh_count):
        submeshes.append(struct.unpack_from(SUBMESH, data, at))
        at += struct.calcsize(SUBMESH)
    at += vertex_count * (3 + 3 + 2) * 4
    index_size = 4 if flags & FLAG_32_BIT else 2
    at += index_count * index_size
    bounds = struct.unpack_from("<6f", data, at)
    at += struct.calcsize("<6f")
    if at != len(data):
        raise ValueError(f"{path}: {len(data)} bytes, expected {at}")
    return {"vertices": vertex_count, "indices": index_count, "submeshes": submeshes, "bounds": bounds}


def decode(data, path="gmesh"):
    """Everything in the file: [header]'s counts as `vertices` and `index_count`, `submeshes`, `bounds`, and flat arrays
    `positions`, `normals` and `uvs` of floats and `indices` of ints."""
    info = header(data, path)
    vertices, index_count = info["vertices"], info["indices"]
    at = 4 + struct.calcsize(HEADER) + len(info["submeshes"]) * struct.calcsize(SUBMESH)
    arrays = {}
    for name, width in (("positions", 3), ("normals", 3), ("uvs", 2)):
        values = array.array("f")
        values.frombytes(data[at:at + vertices * width * 4])
        arrays[name] = _little(values)
        at += vertices * width * 4
    wide = struct.unpack_from("<H", data, 6)[0] & FLAG_32_BIT
    indices = array.array("I" if wide else "H")
    indices.frombytes(data[at:at + index_count * indices.itemsize])
    arrays["indices"] = _little(indices)
    return {"vertices": vertices, "index_count": index_count, "submeshes": info["submeshes"], "bounds": info["bounds"], **arrays}
