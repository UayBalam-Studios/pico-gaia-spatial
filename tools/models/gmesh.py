"""The `.gmesh` file (DATA-02), little-endian."""
import struct

MAGIC = b"GMSH"
VERSION = 1
FLAG_32_BIT = 1
OPAQUE = 0
GLASS = 1


def write(path, positions, normals, uvs, indices, submeshes, bounds):
    """[submeshes] holds (material, first index, index count); [bounds] holds min x, y, z and max x, y, z."""
    vertex_count = len(positions)
    wide = vertex_count > 0xFFFF
    with open(path, "wb") as f:
        f.write(MAGIC)
        f.write(struct.pack("<HHIIH", VERSION, FLAG_32_BIT if wide else 0, vertex_count, len(indices), len(submeshes)))
        for material, first, count in submeshes:
            f.write(struct.pack("<BII", material, first, count))
        for rows in (positions, normals, uvs):
            for row in rows:
                f.write(struct.pack(f"<{len(row)}f", *row))
        f.write(struct.pack(f"<{len(indices)}{'I' if wide else 'H'}", *indices))
        f.write(struct.pack("<6f", *bounds))


def read(path):
    with open(path, "rb") as f:
        data = f.read()
    if data[:4] != MAGIC:
        raise ValueError(f"{path}: bad magic")
    version, flags, vertex_count, index_count, submesh_count = struct.unpack_from("<HHIIH", data, 4)
    if version != VERSION:
        raise ValueError(f"{path}: version {version}")
    at = 4 + struct.calcsize("<HHIIH")
    submeshes = []
    for _ in range(submesh_count):
        submeshes.append(struct.unpack_from("<BII", data, at))
        at += struct.calcsize("<BII")
    at += vertex_count * (3 + 3 + 2) * 4
    index_size = 4 if flags & FLAG_32_BIT else 2
    at += index_count * index_size
    bounds = struct.unpack_from("<6f", data, at)
    at += struct.calcsize("<6f")
    if at != len(data):
        raise ValueError(f"{path}: {len(data)} bytes, expected {at}")
    return {"vertices": vertex_count, "indices": index_count, "submeshes": submeshes, "bounds": bounds}
