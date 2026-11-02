"""The shadow hull in `meta.json` (PRD §6.4): a 2D convex hull per height band."""
import math

BANDS = 4
MAX_PER_BAND = 16
MAX_POINTS = 64


def convex_hull(points):
    """Andrew's monotone chain on (x, z); collinear points are dropped."""
    unique = sorted(set(points))
    if len(unique) < 3:
        return unique

    def turn(o, a, b):
        return (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])

    def half(sequence):
        chain = []
        for p in sequence:
            while len(chain) >= 2 and turn(chain[-2], chain[-1], p) <= 0:
                chain.pop()
            chain.append(p)
        return chain

    lower = half(unique)
    upper = half(reversed(unique))
    return lower[:-1] + upper[:-1]


def shadow_hull(vertices, top):
    """Up to 16 hull points per band, each at its band's top height, and 64 in all."""
    hull = []
    for band in range(BANDS):
        low = top * band / BANDS
        high = top * (band + 1) / BANDS
        in_band = [(x, z) for x, y, z in vertices if low <= y < high or (band == BANDS - 1 and y == top)]
        points = convex_hull(in_band)
        step = math.ceil(len(points) / MAX_PER_BAND) if points else 1
        hull += [(x, high, z) for x, z in points[::step]]
    return hull[:MAX_POINTS]
