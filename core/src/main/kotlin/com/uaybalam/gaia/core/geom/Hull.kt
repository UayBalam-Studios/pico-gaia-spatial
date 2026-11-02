package com.uaybalam.gaia.core.geom

/** The convex hull of ground points (FR-15), for sun shadows (FR-28) and floor planes (FR-08). */
object Hull {
    /**
     * The hull's corners in the D-07 orientation, with collinear points dropped (Andrew's monotone chain). Fewer than 3
     * corners means the points have no area, and the caller rejects that.
     */
    fun of(points: List<Vec2>): List<Vec2> {
        val sorted = points.distinct().sortedWith(compareBy({ it.x }, { it.z }))
        if (sorted.size < MIN_RING) return sorted
        val lower = chain(sorted)
        val upper = chain(sorted.asReversed())
        val ring = lower.dropLast(1) + upper.dropLast(1)
        return if (ring.size < MIN_RING) listOf(sorted.first(), sorted.last()) else ring
    }

    private fun chain(points: List<Vec2>): List<Vec2> {
        val chain = ArrayList<Vec2>(points.size)
        for (p in points) {
            while (chain.size >= 2 && turn(chain[chain.size - 2], chain[chain.size - 1], p) <= EPS) chain.removeAt(chain.size - 1)
            chain += p
        }
        return chain
    }

    private fun turn(a: Vec2, b: Vec2, c: Vec2): Double = (b.x - a.x) * (c.z - a.z) - (b.z - a.z) * (c.x - a.x)

    private const val MIN_RING = 3
    private const val EPS = 1e-12
}
