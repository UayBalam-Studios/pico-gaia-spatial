"""
Copies a finished, self-tested tree of `models/` and `thumbs/` into the app's assets, writing only what really changed.

"Really" matters because a rebuild isn't byte-identical everywhere: another Pillow writes the same pixels in different PNG
bytes, and another libm moves a few normals by about 1e-15. So a file counts as unchanged when:
- a `.gmesh` is byte-equal, or equal in everything but normals within [NORMAL_TOLERANCE];
- a PNG decodes to the same mode, size and pixels;
- a JPEG is byte-equal, or decodes within [JPEG_TOLERANCE] per channel;
- anything else is byte-equal.
Only files named like Gaia's models and thumbnails are ever deleted; `meta.json` and the palettes never are.
"""
import os
import re
import tempfile

from . import gmesh

NORMAL_TOLERANCE = 1e-6
JPEG_TOLERANCE = 2
DIRS = ("models", "thumbs")
FIXED = {"models": ("meta.json", "palette.png", "palette_baked.png"), "thumbs": ()}
PATTERNS = {
    "models": re.compile(r"[a-z]{3,16}\.(gmesh|tex\.jpg|tex\.png|alpha\.png)"),
    "thumbs": re.compile(r"[a-z]{3,16}\.png"),
}


def ours(directory, name):
    """Whether [name] in [directory] is a file the models tool writes."""
    return name in FIXED[directory] or bool(PATTERNS[directory].fullmatch(name))


def _read(path):
    with open(path, "rb") as f:
        return f.read()


def _same_gmesh(a, b):
    try:
        left, right = gmesh.decode(a), gmesh.decode(b)
    except (ValueError, IndexError):
        return False
    for key in ("vertices", "index_count", "submeshes", "bounds"):
        if left[key] != right[key]:
            return False
    for key in ("positions", "uvs", "indices"):
        if left[key].tobytes() != right[key].tobytes():
            return False
    return all(abs(x - y) <= NORMAL_TOLERANCE for x, y in zip(left["normals"], right["normals"]))


def _same_image(a_path, b_path, tolerance):
    from PIL import Image, ImageChops

    try:
        with Image.open(a_path) as a, Image.open(b_path) as b:
            if a.mode != b.mode or a.size != b.size:
                return False
            if tolerance == 0:
                return a.tobytes() == b.tobytes()
            difference = ImageChops.difference(a.convert("RGBA"), b.convert("RGBA"))
            return all(high <= tolerance for _, high in difference.getextrema())
    except OSError:
        return False


def same(a_path, b_path):
    """Whether two files hold the same content by the rules above."""
    a, b = _read(a_path), _read(b_path)
    if a == b:
        return True
    name = os.path.basename(a_path)
    if name.endswith(".gmesh"):
        return _same_gmesh(a, b)
    if name.endswith(".png"):
        return _same_image(a_path, b_path, 0)
    if name.endswith(".jpg"):
        return _same_image(a_path, b_path, JPEG_TOLERANCE)
    return False


def plan(candidate, out, force=False):
    """What syncing [candidate] into [out] does: lists of `models/…` and `thumbs/…` paths to write, delete and leave."""
    result = {"write": [], "delete": [], "same": []}
    for directory in DIRS:
        source = os.path.join(candidate, directory)
        target = os.path.join(out, directory)
        wanted = sorted(n for n in os.listdir(source) if ours(directory, n)) if os.path.isdir(source) else []
        for name in wanted:
            there = os.path.join(target, name)
            relative = f"{directory}/{name}"
            if not force and os.path.isfile(there) and same(os.path.join(source, name), there):
                result["same"].append(relative)
            else:
                result["write"].append(relative)
        if os.path.isdir(target):
            for name in sorted(os.listdir(target)):
                if name not in wanted and PATTERNS[directory].fullmatch(name) and name not in FIXED[directory]:
                    result["delete"].append(f"{directory}/{name}")
    return result


def write_file(path, data):
    """Writes through a temporary file in the same folder, then renames it, so a reader never sees half a file."""
    directory = os.path.dirname(path) or "."
    os.makedirs(directory, exist_ok=True)
    handle, temporary = tempfile.mkstemp(dir=directory, prefix=".tmp-")
    try:
        with os.fdopen(handle, "wb") as f:
            f.write(data)
        os.replace(temporary, path)
    except BaseException:
        if os.path.exists(temporary):
            os.remove(temporary)
        raise


def apply(candidate, out, steps):
    """Carries out a [plan]."""
    for relative in steps["write"]:
        write_file(os.path.join(out, relative), _read(os.path.join(candidate, relative)))
    for relative in steps["delete"]:
        os.remove(os.path.join(out, relative))


def sync(candidate, out, force=False):
    steps = plan(candidate, out, force)
    apply(candidate, out, steps)
    return steps
