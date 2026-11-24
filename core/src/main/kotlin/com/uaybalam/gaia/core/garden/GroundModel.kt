package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GroundConfig
import com.uaybalam.gaia.core.geom.Dist
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import kotlin.math.abs
import kotlin.math.roundToLong

/** A detected plane on the ground (FR-08): its [outline] in plan meters and its height in the Stage. */
class GroundPlane(val outline: List<Vec2>, val heightM: Double, val semanticFloor: Boolean, val facesUp: Boolean) {
    val area: Double = Polygon(outline).area()
}

/**
 * The ground-check offset and floor planes (FR-06, FR-08). The offset stays a whole multiple of its 0.02 m step: rounded to the
 * nearest step after each change, with limits compared at a 1e-9 tolerance, so 25 steps reach exactly 0.50.
 */
object GroundModel {
    /** The offset one step above [offset], or [offset] itself at the limit, [GroundConfig.CHECK_MAX_M] from [base]. */
    fun raised(offset: Double, base: Double = 0.0): Double = stepped(offset, base, 1)

    /** The offset one step below [offset], or [offset] itself at the limit, [GroundConfig.CHECK_MAX_M] from [base]. */
    fun lowered(offset: Double, base: Double = 0.0): Double = stepped(offset, base, -1)

    private fun stepped(offset: Double, base: Double, direction: Int): Double {
        val steps = ((offset - base) / GroundConfig.CHECK_STEP_M).roundToLong() + direction
        val next = steps * GroundConfig.CHECK_STEP_M
        return if (abs(next) > GroundConfig.CHECK_MAX_M + TOLERANCE) offset else base + next
    }

    /**
     * The floor to use when [groundY] can't be it: the head at [headY] is less than [GroundConfig.MIN_EYE_M] or more than
     * [GroundConfig.MAX_EYE_M] above it, so the floor goes [GroundConfig.ASSUMED_EYE_M] below the head. Null when [groundY] is
     * plausible. Stage meters.
     */
    fun fromHead(headY: Double, groundY: Double): Double? {
        val eye = headY - groundY
        if (eye >= GroundConfig.MIN_EYE_M && eye <= GroundConfig.MAX_EYE_M) return null
        return headY - GroundConfig.ASSUMED_EYE_M
    }

    /** Semantic FLOOR, or upward-facing within `PLANE_FLOOR_MAX_DY_M` of [groundY]. */
    fun isFloor(plane: GroundPlane, groundY: Double): Boolean =
        plane.semanticFloor || (plane.facesUp && abs(plane.heightM - groundY) <= GroundConfig.PLANE_FLOOR_MAX_DY_M)

    /** The floor plane containing [p] (the largest if several), else the nearest within `PLANE_SEARCH_M`, else [groundY]. */
    fun heightAt(p: Vec2, planes: List<GroundPlane>, groundY: Double): Double {
        val floors = planes.filter { isFloor(it, groundY) }
        floors.filter { Polygon(it.outline).contains(p) }.maxByOrNull { it.area }?.let { return it.heightM }
        val nearest = floors.minByOrNull { distanceTo(p, it) } ?: return groundY
        return if (distanceTo(p, nearest) <= GroundConfig.PLANE_SEARCH_M) nearest.heightM else groundY
    }

    /** How far the ground at [p] sits above [groundY]. It's 0 in FLAT mode, where [planes] are empty, and it isn't saved. */
    fun autoDy(p: Vec2, planes: List<GroundPlane>, groundY: Double): Double = heightAt(p, planes, groundY) - groundY

    private fun distanceTo(p: Vec2, plane: GroundPlane): Double =
        plane.outline.indices.minOf { Dist.pointSegment(p, plane.outline[it], plane.outline.edgeEnd(it)).distance }

    private const val TOLERANCE = 1e-9
}
