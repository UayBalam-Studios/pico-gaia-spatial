package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sign
import kotlin.math.sin

/** The dock's arrows, relative to where the user faces. */
enum class NudgeDir { FORWARD, BACK, LEFT, RIGHT }

/**
 * A nudge (FR-10). With snap on, one grid step along the grid axis closest to the requested direction, ties going to X; the
 * grid runs along the site frame's axes (FR-24). With snap off, [GardenConfig.NUDGE_M] along the exact direction.
 */
object Nudge {
    fun target(from: Vec2, dir: NudgeDir, headingDeg: Double, snap: SnapSettings, psi0Deg: Double = 0.0): Vec2 {
        val d = direction(dir, headingDeg)
        if (!snap.on) return Snap.rounded(from + d * GardenConfig.NUDGE_M)
        val site = AlignMath.rotate(-psi0Deg, d)
        val step =
            if (abs(site.x) >= abs(site.z) - TIE_EPS) Vec2(sign(site.x) * snap.stepM, 0.0) else Vec2(0.0, sign(site.z) * snap.stepM)
        return Snap.point(from + AlignMath.rotate(psi0Deg, step), snap, psi0Deg)
    }

    private fun direction(dir: NudgeDir, headingDeg: Double): Vec2 {
        val radians = Math.toRadians(headingDeg)
        val forward = Vec2(cos(radians), sin(radians))
        val right = Vec2(-sin(radians), cos(radians))
        return when (dir) {
            NudgeDir.FORWARD -> forward
            NudgeDir.BACK -> forward * -1.0
            NudgeDir.RIGHT -> right
            NudgeDir.LEFT -> right * -1.0
        }
    }

    private const val TIE_EPS = 1e-9
}
