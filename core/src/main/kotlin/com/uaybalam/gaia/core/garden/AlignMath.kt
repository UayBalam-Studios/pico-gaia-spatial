package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** A two-point fit and its residual: |b − a| − |B − A| in meters, signed (FR-05). */
data class TwoPointFit(val transform: AlignTransform, val residualM: Double)

/** Which site marker an anchor belongs to (FR-05, FR-07). */
enum class MarkerId { A, B }

/**
 * Garden frames and alignment math (FR-05, TECH-12): the only place Stage-space values cross into plan meters.
 * R(ψ)·(x, z) = (x cos ψ − z sin ψ, x sin ψ + z cos ψ), with ψ clockwise seen from above.
 */
object AlignMath {
    fun rotate(psiDeg: Double, p: Vec2): Vec2 {
        val radians = Math.toRadians(psiDeg)
        val c = cos(radians)
        val s = sin(radians)
        return Vec2(p.x * c - p.z * s, p.x * s + p.z * c)
    }

    /** `toStage(p) = (tx, tz) + R(ψ)·p`. */
    fun toStage(transform: AlignTransform, p: Vec2): Vec2 =
        Vec2(transform.tx, transform.tz) + rotate(transform.psiDeg, p)

    /** `toPlan(s) = R(−ψ)·(s − (tx, tz))`. */
    fun toPlan(transform: AlignTransform, s: Vec2): Vec2 =
        rotate(-transform.psiDeg, s - Vec2(transform.tx, transform.tz))

    /** The Stage heading deg(atan2(f.z, f.x)) of a horizontal forward vector, in [0, 360). */
    fun headingOf(forwardX: Double, forwardZ: Double): Double =
        Angles.normalize(Math.toDegrees(atan2(forwardZ, forwardX)))

    /** A Stage heading or yaw in the plan frame. */
    fun toPlanHeading(stageDeg: Double, psiDeg: Double): Double = Angles.normalize(stageDeg - psiDeg)

    /** A plan heading or yaw in the Stage frame. */
    fun toStageHeading(planDeg: Double, psiDeg: Double): Double = Angles.normalize(planDeg + psiDeg)

    /**
     * Fits plan points [planA] and [planB] to Stage ground points [a] and [b], so a length mismatch splits evenly
     * between the two ends.
     */
    fun solveTwoPoint(planA: Vec2, planB: Vec2, a: Vec2, b: Vec2, groundY: Double = 0.0): TwoPointFit {
        val psi = Angles.normalize(Math.toDegrees(directionOf(a, b) - directionOf(planA, planB)))
        val translation = midpoint(a, b) - rotate(psi, midpoint(planA, planB))
        val residual = (b - a).length() - (planB - planA).length()
        return TwoPointFit(AlignTransform(psi, translation.x, translation.z, groundY), residual)
    }

    /**
     * Fits from one loaded anchor: [p] is its Stage ground point and [u] its local +X axis on the ground, normalized.
     * Both anchors point from marker A toward marker B (FR-07).
     */
    fun solveOneAnchor(which: MarkerId, planA: Vec2, planB: Vec2, p: Vec2, u: Vec2, groundY: Double = 0.0): AlignTransform {
        val psi = Angles.normalize(Math.toDegrees(atan2(u.z, u.x) - directionOf(planA, planB)))
        val anchored = if (which == MarkerId.A) planA else planB
        val translation = p - rotate(psi, anchored)
        return AlignTransform(psi, translation.x, translation.z, groundY)
    }

    private fun directionOf(from: Vec2, to: Vec2): Double = atan2(to.z - from.z, to.x - from.x)

    private fun midpoint(a: Vec2, b: Vec2): Vec2 = (a + b) * 0.5
}
