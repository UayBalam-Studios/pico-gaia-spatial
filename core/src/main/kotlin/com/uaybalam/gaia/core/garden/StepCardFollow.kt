package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.StepCardConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Where the step card stands (headset feedback, 2026-11-27): in front of the user while they set up the site, so the next step is
 * always where they look, however they turn. It stays put in the world while they read it and tap the ground, and comes back in
 * front ([StepCardConfig.DIST_M] along the heading, [StepCardConfig.LIFT_M] above the eyes, facing them) once it has been out of
 * view for [StepCardConfig.AWAY_MS], or they walked away from it. It jumps, since it moves only when the user isn't looking at it.
 *
 * [update] runs every frame while the card shows and allocates nothing. [yawDeg] is clockwise seen from above, its local +Z facing
 * the head.
 */
class StepCardFollow {
    var x = 0.0
        private set
    var y = 0.0
        private set
    var z = 0.0
        private set
    var yawDeg = 0.0
        private set

    /** It has been placed on this visit's current set-up. */
    var placed = false
        private set

    private var awaySinceMs = NOT_SET

    /** Puts it in front of the head now: when the set-up starts, or the user asks for it. */
    fun place(headX: Double, headY: Double, headZ: Double, headingDeg: Double) {
        val heading = Math.toRadians(headingDeg)
        x = headX + StepCardConfig.DIST_M * cos(heading)
        y = headY + StepCardConfig.LIFT_M
        z = headZ + StepCardConfig.DIST_M * sin(heading)
        yawDeg = Angles.normalize(Math.toDegrees(atan2(-(headX - x), headZ - z)))
        placed = true
        awaySinceMs = NOT_SET
    }

    /** The set-up ended: next time it starts in front of the user again. */
    fun reset() {
        placed = false
        awaySinceMs = NOT_SET
    }

    /** One frame with a head pose. True when it came back in front of the user on this frame. */
    fun update(nowMs: Long, headX: Double, headY: Double, headZ: Double, headingDeg: Double): Boolean {
        if (!placed) {
            place(headX, headY, headZ, headingDeg)
            return true
        }
        val dx = x - headX
        val dz = z - headZ
        val distance = hypot(dx, dz)
        val off = if (distance <= 0.0) 0.0 else Angles.between(headingDeg, Math.toDegrees(atan2(dz, dx)))
        val away = off > StepCardConfig.AWAY_DEG || distance < StepCardConfig.MIN_M || distance > StepCardConfig.MAX_M
        if (!away) {
            awaySinceMs = NOT_SET
            return false
        }
        if (awaySinceMs == NOT_SET) awaySinceMs = nowMs
        if (nowMs - awaySinceMs < StepCardConfig.AWAY_MS) return false
        place(headX, headY, headZ, headingDeg)
        return true
    }

    private companion object {
        const val NOT_SET = Long.MIN_VALUE
    }
}
