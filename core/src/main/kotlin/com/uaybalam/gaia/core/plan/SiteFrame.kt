package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.geom.edgeLength
import kotlin.math.atan2

/** A boundary's size in the site frame: [width] along site X, [depth] along site Z. */
data class SiteSize(val width: Double, val depth: Double)

/**
 * The site frame (FR-42, D-49): the plan frame turned by ψ0 so its axes run along the boundary. Snapping, the garden grid, an
 * item's placing yaw and everything shown to the user use it; stored coordinates stay in the plan frame.
 */
object SiteFrame {
    /** 0 without a boundary; otherwise the longest edge's direction (the first on a tie), wrapped into [−45, 45). */
    fun psi0(plot: Plot): Double = psi0(plot.vertices)

    fun psi0(vertices: List<Vec2>): Double {
        if (vertices.size < 2) return 0.0
        var longest = 0
        for (i in vertices.indices) {
            if (vertices.edgeLength(i) > vertices.edgeLength(longest) + TIE_EPS) longest = i
        }
        val d = vertices.edgeEnd(longest) - vertices[longest]
        return wrap(Math.toDegrees(atan2(d.z, d.x)))
    }

    /** An edge direction in degrees, wrapped into [−45, 45). */
    fun wrap(edgeDeg: Double): Double {
        val wrapped = (edgeDeg + QUARTER_WRAP_OFFSET_DEG) % QUARTER_TURN_DEG
        return (if (wrapped < 0) wrapped + QUARTER_TURN_DEG else wrapped) - QUARTER_WRAP_OFFSET_DEG
    }

    fun toSite(p: Vec2, psi0Deg: Double): Vec2 = AlignMath.rotate(-psi0Deg, p)

    fun toPlan(q: Vec2, psi0Deg: Double): Vec2 = AlignMath.rotate(psi0Deg, q)

    fun siteYaw(yawDeg: Double, psi0Deg: Double): Double = Angles.normalize(yawDeg - psi0Deg)

    /** The bounding box in the site frame, which is the boundary's displayed size. */
    fun size(plot: Plot): SiteSize {
        if (!plot.hasBoundary) return SiteSize(0.0, 0.0)
        val psi0 = psi0(plot)
        val bounds = Polygon(plot.vertices.map { toSite(it, psi0) }).bounds()
        return SiteSize(bounds.width, bounds.depth)
    }

    private const val TIE_EPS = 1e-9
    private const val QUARTER_TURN_DEG = 90.0
    private const val QUARTER_WRAP_OFFSET_DEG = 45.0
}
