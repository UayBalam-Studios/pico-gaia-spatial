package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.Placement
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import kotlin.math.ceil
import kotlin.math.max

/**
 * Fence this edge (FR-19, D-38): panels just inside the boundary, stopping `INSET_M` short of each corner, where the next edge's
 * fence line runs. They overlap evenly, and neighbors are staggered by `STAGGER_M` so they don't z-fight.
 */
object FenceEdge {
    /** How many panels of length [panelM] line an edge of [lengthM]. */
    fun panelCount(lengthM: Double, panelM: Double): Int =
        max(1, ceil((lengthM - 2 * FenceConfig.INSET_M) / panelM - COUNT_EPS).toInt())

    /** The panels' centers and yaw for [edge] of a D-07 ring, not snapped. */
    fun layout(vertices: List<Vec2>, edge: Int, panelM: Double): List<Placement> {
        val start = vertices[edge]
        val end = vertices.edgeEnd(edge)
        val length = start.distanceTo(end)
        val along = (end - start) * (1 / length)
        val inward = Vec2(-along.z, along.x)
        val yaw = AlignMath.headingOf(along.x, along.z)
        val count = panelCount(length, panelM)
        if (count == 1) {
            val center = start + along * (length / 2) + inward * FenceConfig.INSET_M
            return listOf(Placement(center.x, center.z, yaw))
        }
        val spacing = (length - 2 * FenceConfig.INSET_M - panelM) / (count - 1)
        return List(count) { k ->
            val distance = FenceConfig.INSET_M + panelM / 2 + k * spacing
            val center = start + along * distance + inward * (FenceConfig.INSET_M + FenceConfig.STAGGER_M * (k % 2))
            Placement(center.x, center.z, yaw)
        }
    }

    private const val COUNT_EPS = 1e-9
}
