package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Dist
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd

/** Square to edge (FR-11): the yaw that turns an item parallel to the boundary edge nearest its center. */
object SquareToEdge {
    /** The new yaw, or null without a boundary. Ties go to the lower edge index, then to the smaller yaw. */
    fun yaw(center: Vec2, currentYaw: Double, vertices: List<Vec2>): Double? {
        if (vertices.isEmpty()) return null
        var nearest = 0
        var nearestDistance = Double.MAX_VALUE
        for (i in vertices.indices) {
            val distance = Dist.pointSegment(center, vertices[i], vertices.edgeEnd(i)).distance
            if (distance < nearestDistance - TIE_EPS) {
                nearest = i
                nearestDistance = distance
            }
        }
        val d = vertices.edgeEnd(nearest) - vertices[nearest]
        val e = AlignMath.headingOf(d.x, d.z)
        return QUARTERS.map { Angles.normalize(e + it) }
            .sorted()
            .minByOrNull { Angles.between(it, currentYaw) }
    }

    private val QUARTERS = listOf(0.0, 90.0, 180.0, 270.0)
    private const val TIE_EPS = 1e-9
}
