package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** What the dock did on one update (FR-31). [reason] is the `dock_moved` keyword; null means it didn't move. */
enum class DockEvent(val reason: String?) {
    START("start"),
    FOLLOW("follow"),
    UNPIN("unpin"),
    FAR("far"),

    /** A pinned dock got too far away and unpinned itself; it glides back under the same still rule. */
    AUTO_UNPINNED(null),
}

/**
 * Where the Garden Dock sits and when it moves (D-27, FR-31): 0.70 m from the head, 45° left of the heading, 0.45 m
 * below eye height, facing the head. It moves only once the user has stood still, never while they pinch the dock or
 * drag an item. A glide's target is fixed when it starts. [update] runs every frame from FrameDriver, writes the pose
 * into [x], [y], [z] and [yawDeg], and allocates nothing. [yawDeg] is clockwise seen from above; the fixed tilt is
 * [DockConfig.TILT_DEG].
 */
class DockFollow {
    var x = 0.0
        private set
    var y = 0.0
        private set
    var z = 0.0
        private set
    var yawDeg = 0.0
        private set

    var targetX = 0.0
        private set
    var targetY = 0.0
        private set
    var targetZ = 0.0
        private set
    var targetYawDeg = 0.0
        private set

    var pinned = false
        private set

    var gliding = false
        private set

    private var fromX = 0.0
    private var fromY = 0.0
    private var fromZ = 0.0
    private var fromYaw = 0.0
    private var yawTurn = 0.0
    private var glideStartMs = 0L
    private var unpinPending = false
    private var farPending = false

    /** Puts the dock in place at once when the garden opens. */
    fun place(headX: Double, headY: Double, headZ: Double, headingDeg: Double): DockEvent {
        computeTarget(headX, headY, headZ, headingDeg)
        jumpToTarget()
        return DockEvent.START
    }

    /** Forgets the last visit's pin and glide when the garden opens again. */
    fun reset() {
        pinned = false
        gliding = false
        unpinPending = false
        farPending = false
    }

    /** Pin dock: stops following. Unpinning glides at once. */
    fun setPinned(on: Boolean) {
        if (pinned == on) return
        pinned = on
        unpinPending = !on
        if (on) {
            gliding = false
            farPending = false
        }
    }

    /**
     * One frame. [stillMs] comes from [MotionState]; [busy] is true while the user pinches the dock or drags an item.
     * Returns the event that started on this frame, if any.
     */
    fun update(
        nowMs: Long,
        headX: Double,
        headY: Double,
        headZ: Double,
        headingDeg: Double,
        stillMs: Long,
        busy: Boolean,
        reduceMotion: Boolean,
    ): DockEvent? {
        if (gliding) {
            advanceGlide(nowMs)
            return null
        }
        if (pinned) {
            if (distance3d(headX, headY, headZ) <= DockConfig.PIN_RELEASE_DIST_M) return null
            pinned = false
            farPending = true
            return DockEvent.AUTO_UNPINNED
        }
        if (busy) return null
        if (unpinPending) {
            unpinPending = false
            startGlide(nowMs, headX, headY, headZ, headingDeg, reduceMotion)
            return DockEvent.UNPIN
        }
        if (stillMs < DockConfig.STILL_MS || !needsToMove(headX, headY, headZ, headingDeg)) return null
        startGlide(nowMs, headX, headY, headZ, headingDeg, reduceMotion)
        val event = if (farPending) DockEvent.FAR else DockEvent.FOLLOW
        farPending = false
        return event
    }

    /** How far the dock is from the head. */
    fun distanceTo(headX: Double, headY: Double, headZ: Double): Double = distance3d(headX, headY, headZ)

    /** Writes the place the dock would go for this head pose into the target fields. */
    fun computeTarget(headX: Double, headY: Double, headZ: Double, headingDeg: Double) {
        val direction = Math.toRadians(headingDeg + DockConfig.YAW_OFFSET_DEG)
        targetX = headX + DockConfig.DIST_M * cos(direction)
        targetY = headY - DockConfig.DROP_M
        targetZ = headZ + DockConfig.DIST_M * sin(direction)
        // The dock's local +Z, (−sin yaw, cos yaw), points at the head.
        targetYawDeg = Angles.normalize(Math.toDegrees(atan2(-(headX - targetX), headZ - targetZ)))
    }

    private fun needsToMove(headX: Double, headY: Double, headZ: Double, headingDeg: Double): Boolean {
        val dx = x - headX
        val dz = z - headZ
        val horizontal = hypot(dx, dz)
        if (horizontal > DockConfig.FOLLOW_DIST_M) return true
        if (distance3d(headX, headY, headZ) < DockConfig.FOLLOW_MIN_DIST_M) return true
        val offHeading = Angles.between(headingDeg, Math.toDegrees(atan2(dz, dx)))
        return offHeading > DockConfig.FOLLOW_ANGLE_DEG
    }

    private fun startGlide(
        nowMs: Long,
        headX: Double,
        headY: Double,
        headZ: Double,
        headingDeg: Double,
        reduceMotion: Boolean,
    ) {
        computeTarget(headX, headY, headZ, headingDeg)
        if (reduceMotion) {
            jumpToTarget()
            return
        }
        fromX = x
        fromY = y
        fromZ = z
        fromYaw = yawDeg
        yawTurn = Angles.shortest(yawDeg, targetYawDeg)
        glideStartMs = nowMs
        gliding = true
    }

    private fun advanceGlide(nowMs: Long) {
        val t = (nowMs - glideStartMs).toDouble() / DockConfig.GLIDE_MS
        if (t >= 1.0) {
            jumpToTarget()
            gliding = false
            return
        }
        val eased = t * t * (SMOOTHSTEP_A - SMOOTHSTEP_B * t)
        x = fromX + (targetX - fromX) * eased
        y = fromY + (targetY - fromY) * eased
        z = fromZ + (targetZ - fromZ) * eased
        yawDeg = Angles.normalize(fromYaw + yawTurn * eased)
    }

    private fun jumpToTarget() {
        x = targetX
        y = targetY
        z = targetZ
        yawDeg = targetYawDeg
    }

    private fun distance3d(headX: Double, headY: Double, headZ: Double): Double {
        val dx = x - headX
        val dy = y - headY
        val dz = z - headZ
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    private companion object {
        const val SMOOTHSTEP_A = 3.0
        const val SMOOTHSTEP_B = 2.0
    }
}
