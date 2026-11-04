"""
Thumbnails (D-40, PRD §6.4), from the web planner's thumbnail camera. §6.4 sorts triangles by centroid depth, but that drew
the solar panel half gray, hid the path stones and broke the barrel's hoops into dashes, because long faces sort badly against
small parts. So this keeps §6.4's culling, lighting, glass and downsampling and uses a depth buffer instead.
"""
import math

from PIL import Image

from .palette import GLASS, rgb

RENDER_PX = 512
OUTPUT_PX = 256
FOV_DEG = 38.0
CAMERA_DIR = (0.75, 0.62, 0.95)
LIGHT = (3.0, 5.0, 4.0)
AMBIENT = 0.5
DIFFUSE = 0.7
GLASS_ALPHA = 0.26
TEXTURE_SAMPLE_PX = 512
OPAQUE_SLOT = 0  # gmesh.OPAQUE, GLASS and TRANSPARENT
GLASS_SLOT = 1


def _sub(a, b):
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def _dot(a, b):
    return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]


def _cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def _unit(a):
    length = math.sqrt(_dot(a, a))
    return (a[0] / length, a[1] / length, a[2] / length) if length > 0 else a


class _Canvas:
    def __init__(self, size):
        self.size = size
        self.depth = [0.0] * (size * size)
        self.rgba = bytearray(size * size * 4)

    def fill(self, screen, color, alpha=None):
        """One triangle of (x, y, 1/depth) points: opaque writes depth, and [alpha] blends behind the depth already there."""
        (x0, y0, w0), (x1, y1, w1), (x2, y2, w2) = screen
        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        if area == 0:
            return
        size = self.size
        left = max(int(min(x0, x1, x2)), 0)
        right = min(int(max(x0, x1, x2)) + 1, size - 1)
        top = max(int(min(y0, y1, y2)), 0)
        bottom = min(int(max(y0, y1, y2)) + 1, size - 1)
        depth = self.depth
        rgba = self.rgba
        r, g, b = color
        for py in range(top, bottom + 1):
            cy = py + 0.5
            row = py * size
            for px in range(left, right + 1):
                cx = px + 0.5
                a = ((x1 - cx) * (y2 - cy) - (y1 - cy) * (x2 - cx)) / area
                c = ((x0 - cx) * (y1 - cy) - (y0 - cy) * (x1 - cx)) / area
                d = 1 - a - c
                if a < 0 or c < 0 or d < 0:
                    continue
                w = a * w0 + d * w1 + c * w2
                i = row + px
                if w <= depth[i]:
                    continue
                j = i * 4
                if alpha is None:
                    depth[i] = w
                    rgba[j], rgba[j + 1], rgba[j + 2], rgba[j + 3] = r, g, b, 255
                else:
                    under = rgba[j + 3] / 255
                    out = alpha + under * (1 - alpha)
                    for k, value in enumerate((r, g, b)):
                        rgba[j + k] = round((value * alpha + rgba[j + k] * under * (1 - alpha)) / out)
                    rgba[j + 3] = round(out * 255)

    def fill_textured(self, screen, uvs, texture, shade, blend):
        """
        A textured triangle: perspective-correct UVs from the 1/depth the points carry, nearest texel, times [shade].
        Opaque texels write depth; with [blend], partly transparent ones blend behind what's there, as glass does.
        """
        (x0, y0, w0), (x1, y1, w1), (x2, y2, w2) = screen
        area = (x1 - x0) * (y2 - y0) - (y1 - y0) * (x2 - x0)
        if area == 0:
            return
        width, height, texels = texture
        (u0, v0), (u1, v1), (u2, v2) = uvs
        pu0, pv0, pu1, pv1, pu2, pv2 = u0 * w0, v0 * w0, u1 * w1, v1 * w1, u2 * w2, v2 * w2
        size = self.size
        left = max(int(min(x0, x1, x2)), 0)
        right = min(int(max(x0, x1, x2)) + 1, size - 1)
        top = max(int(min(y0, y1, y2)), 0)
        bottom = min(int(max(y0, y1, y2)) + 1, size - 1)
        depth = self.depth
        rgba = self.rgba
        last_x, last_y = width - 1, height - 1
        for py in range(top, bottom + 1):
            cy = py + 0.5
            row = py * size
            for px in range(left, right + 1):
                cx = px + 0.5
                a = ((x1 - cx) * (y2 - cy) - (y1 - cy) * (x2 - cx)) / area
                c = ((x0 - cx) * (y1 - cy) - (y0 - cy) * (x1 - cx)) / area
                d = 1 - a - c
                if a < 0 or c < 0 or d < 0:
                    continue
                w = a * w0 + d * w1 + c * w2
                i = row + px
                if w <= depth[i]:
                    continue
                tx = min(max(int((a * pu0 + d * pu1 + c * pu2) / w * width), 0), last_x)
                ty = min(max(int((a * pv0 + d * pv1 + c * pv2) / w * height), 0), last_y)
                k = (ty * width + tx) * 4
                alpha = texels[k + 3] if blend else 255
                if alpha == 0:
                    continue
                r, g, b = (min(255, round(texels[k + n] * shade)) for n in range(3))
                j = i * 4
                if alpha == 255:
                    depth[i] = w
                    rgba[j], rgba[j + 1], rgba[j + 2], rgba[j + 3] = r, g, b, 255
                else:
                    opacity = alpha / 255
                    under = rgba[j + 3] / 255
                    out = opacity + under * (1 - opacity)
                    for n, value in enumerate((r, g, b)):
                        rgba[j + n] = round((value * opacity + rgba[j + n] * under * (1 - opacity)) / out)
                    rgba[j + 3] = round(out * 255)


def _camera(points):
    """The web planner's thumbnail camera, framing [points]: its eye, its forward axis and a projection to the canvas."""
    low = [min(p[i] for p in points) for i in range(3)]
    high = [max(p[i] for p in points) for i in range(3)]
    center = tuple((low[i] + high[i]) / 2 for i in range(3))
    size = tuple(high[i] - low[i] for i in range(3))
    distance = max(size) * 1.85 + 0.5
    eye = tuple(center[i] + distance * CAMERA_DIR[i] for i in range(3))
    target = (center[0], center[1] - 0.05 * size[1], center[2])

    forward = _unit(_sub(target, eye))
    right = _unit(_cross(forward, (0.0, 1.0, 0.0)))
    up = _cross(right, forward)
    focal = 1 / math.tan(math.radians(FOV_DEG) / 2)

    def project(p):
        v = _sub(p, eye)
        depth = _dot(v, forward)
        x = _dot(v, right) * focal / depth
        y = _dot(v, up) * focal / depth
        return ((x + 1) / 2 * RENDER_PX, (1 - y) / 2 * RENDER_PX, 1 / depth)

    return eye, forward, project


def render(triangles):
    """[triangles] holds (a, b, c, color name). Returns a 256² RGBA image with a transparent background."""
    points = [p for t in triangles for p in t[:3]]
    eye, forward, project = _camera(points)
    light = _unit(LIGHT)
    canvas = _Canvas(RENDER_PX)
    glass = []
    for a, b, c, color in triangles:
        normal = _unit(_cross(_sub(b, a), _sub(c, a)))
        centroid = tuple((a[i] + b[i] + c[i]) / 3 for i in range(3))
        to_face = _sub(centroid, eye)
        if _dot(normal, to_face) >= 0:
            continue
        screen = (project(a), project(b), project(c))
        if color == GLASS:
            glass.append((_dot(to_face, forward), screen))
            continue
        shade = min(1.0, AMBIENT + DIFFUSE * max(0.0, _dot(normal, light)))
        canvas.fill(screen, tuple(round(v * shade) for v in rgb(color)))
    for _, screen in sorted(glass, key=lambda entry: -entry[0]):
        canvas.fill(screen, rgb(GLASS), GLASS_ALPHA)
    image = Image.frombytes("RGBA", (RENDER_PX, RENDER_PX), bytes(canvas.rgba))
    return image.resize((OUTPUT_PX, OUTPUT_PX), Image.LANCZOS)


def render_textured(triangles, textures):
    """
    An imported model's thumbnail, from the same camera and light as the procedural ones. [triangles] holds
    (a, b, c, slot, (three atlas uvs)); [textures] maps slots 0 and 2 to their RGBA atlases.
    """
    points = [p for t in triangles for p in t[:3]]
    eye, forward, project = _camera(points)
    light = _unit(LIGHT)
    canvas = _Canvas(RENDER_PX)
    samples = {}
    for slot, image in textures.items():
        if image.size[0] > TEXTURE_SAMPLE_PX:
            image = image.resize((TEXTURE_SAMPLE_PX, TEXTURE_SAMPLE_PX), Image.BOX)
        image = image.convert("RGBA")
        samples[slot] = (image.size[0], image.size[1], image.tobytes())
    later = []
    for a, b, c, slot, uvs in triangles:
        normal = _unit(_cross(_sub(b, a), _sub(c, a)))
        centroid = tuple((a[i] + b[i] + c[i]) / 3 for i in range(3))
        to_face = _sub(centroid, eye)
        if _dot(normal, to_face) >= 0:
            continue
        screen = (project(a), project(b), project(c))
        shade = min(1.0, AMBIENT + DIFFUSE * max(0.0, _dot(normal, light)))
        if slot == OPAQUE_SLOT:
            canvas.fill_textured(screen, uvs, samples[slot], shade, blend=False)
        else:
            later.append((_dot(to_face, forward), slot, screen, uvs, shade))
    for _, slot, screen, uvs, shade in sorted(later, key=lambda entry: -entry[0]):
        if slot == GLASS_SLOT:
            canvas.fill(screen, rgb(GLASS), GLASS_ALPHA)
        else:
            canvas.fill_textured(screen, uvs, samples[slot], shade, blend=True)
    image = Image.frombytes("RGBA", (RENDER_PX, RENDER_PX), bytes(canvas.rgba))
    return image.resize((OUTPUT_PX, OUTPUT_PX), Image.LANCZOS)
