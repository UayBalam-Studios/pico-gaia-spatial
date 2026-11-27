package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** What the dock did on one update (FR-31). [reason] is the `dock_moved` keyword; null means it didn't move. */
enum class DockEvent(val reason: String?) {
    START("start"),
    FOLLOW("follow"),
    UNPIN("unpin"),
    FAR("far"),

    /** Face me: it turns where it is to face the user. */
    FACE("face"),

    /** The user dragged it by its bar and let go: it stays there, pinned. */
    DRAG("drag"),

    /** Bring here: it glides once to the user's front-left, and stays there (2026-11-27). */
    CALL("call"),

    /** A pinned dock got too far away and unpinned itself; it glides back under the same still rule. */
    AUTO_UNPINNED(null),
}

/**
 * Where the Garden Dock sits and when it moves (D-27, FR-31): 0.70 m from the head, 45° left of the heading, 0.45 m below eye
 * height, facing the head. It moves only once the user has stood still, never while they pinch the dock or drag an item.
 *
 * Since 2026-11-27 it follows only with Settings' "Dock follows me" on, which is off by default (headset feedback: a dock that
 * follows is annoying). Otherwise it stays in the world where it opened or was dragged, with no distance rule bringing it back,
 * and moves only when the user drags it, turns it with Face me, or calls it with Bring here ([bringHere]).
 *
 * Smoother since 2026-11-24 (the human's ask): the head it follows is smoothed over [DockConfig.HEAD_SMOOTH_MS], so a head's bob
 * or a glance doesn't shift its spot; a glide keeps aiming at where the user is now, not where they were when it started; and it
 * moves like a critically damped spring ([DockConfig.GLIDE_OMEGA]), easing in and out whatever the frame rate. The user can also
 * drag it by its bar anywhere within reach ([beginDrag], [dragTo], [endDrag]), where it stays, pinned, and turn it to face them
 * where it is ([faceHead]).
 *
 * [update] runs every frame from FrameDriver, writes the pose into [x], [y], [z] and [yawDeg], and allocates nothing. [yawDeg] is
 * clockwise seen from above; the fixed tilt is [DockConfig.TILT_DEG].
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

    /** The user is dragging it by its bar. */
    var dragging = false
        private set

    // The smoothed head the dock's spot comes from.
    private var headX = 0.0
    private var headY = 0.0
    private var headZ = 0.0
    private var heading = 0.0
    private var lastHeadUnset = true
    private var lastMs = NOT_SET

    // The glide's velocity, per axis and for the yaw (per ms).
    private var vx = 0.0
    private var vy = 0.0
    private var vz = 0.0
    private var vYaw = 0.0

    /** A face-me or bring-here glide keeps the target it was given; a follow glide keeps aiming at the user's front-left. */
    private var facing = false
    private var unpinPending = false
    private var farPending = false

    /** Puts the dock in place at once when the garden opens. */
    fun place(headX: Double, headY: Double, headZ: Double, headingDeg: Double): DockEvent {
        resetHead(headX, headY, headZ, headingDeg)
        computeTarget(headX, headY, headZ, headingDeg)
        jumpToTarget()
        return DockEvent.START
    }

    /** Forgets the last visit's pin, glide and drag when the garden opens again. */
    fun reset() {
        pinned = false
        gliding = false
        dragging = false
        facing = false
        unpinPending = false
        farPending = false
        lastMs = NOT_SET
    }

    /** Pin dock: stops following. Unpinning glides at once. */
    fun setPinned(on: Boolean) {
        if (pinned == on) return
        pinned = on
        unpinPending = !on
        if (on) {
            if (!facing) stopGlide()
            farPending = false
        }
    }

    /**
     * One frame. [stillMs] comes from [MotionState]; [busy] is true while the user pinches the dock or drags an item. Without
     * [follow] only a glide the user asked for (Face me, Bring here) moves it. Returns the event that started on this frame, if any.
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
        follow: Boolean = true,
    ): DockEvent? {
        val dtMs = if (lastMs == NOT_SET) 0.0 else (nowMs - lastMs).coerceAtLeast(0L).toDouble()
        lastMs = nowMs
        smoothHead(dtMs, headX, headY, headZ, headingDeg)
        if (dragging) return null
        if (gliding) {
            advanceGlide(dtMs, reaim = follow)
            return null
        }
        if (!follow) {
            unpinPending = false
            farPending = false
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
            startGlide(headX, headY, headZ, headingDeg, reduceMotion)
            return DockEvent.UNPIN
        }
        if (stillMs < DockConfig.STILL_MS || !needsToMove(headX, headY, headZ, headingDeg)) return null
        startGlide(headX, headY, headZ, headingDeg, reduceMotion)
        val event = if (farPending) DockEvent.FAR else DockEvent.FOLLOW
        farPending = false
        return event
    }

    /**
     * A frame with no head pose: a running glide finishes toward the target it has, without re-aiming, and nothing new starts.
     */
    fun hold(nowMs: Long) {
        val dtMs = if (lastMs == NOT_SET) 0.0 else (nowMs - lastMs).coerceAtLeast(0L).toDouble()
        lastMs = nowMs
        if (gliding && !dragging) advanceGlide(dtMs, reaim = false)
    }

    /** How far the dock is from the head. */
    fun distanceTo(headX: Double, headY: Double, headZ: Double): Double = distance3d(headX, headY, headZ)

    /** Writes the place the dock would go for this head pose into the target fields. */
    fun computeTarget(headX: Double, headY: Double, headZ: Double, headingDeg: Double) {
        val direction = Math.toRadians(headingDeg + DockConfig.YAW_OFFSET_DEG)
        targetX = headX + DockConfig.DIST_M * cos(direction)
        targetY = headY - DockConfig.DROP_M
        targetZ = headZ + DockConfig.DIST_M * sin(direction)
        targetYawDeg = facingYaw(targetX, targetZ, headX, headZ)
    }

    /**
     * Face me: the dock turns where it is until it faces the head at ([headX], [headZ]), and stays pinned or following as it was.
     * It jumps with Reduce motion.
     */
    fun faceHead(headX: Double, headZ: Double, reduceMotion: Boolean): DockEvent {
        dragging = false
        targetX = x
        targetY = y
        targetZ = z
        targetYawDeg = facingYaw(x, z, headX, headZ)
        if (reduceMotion) {
            jumpToTarget()
            stopGlide()
        } else {
            facing = true
            gliding = true
        }
        return DockEvent.FACE
    }

    /**
     * Bring here: one glide to where the dock opens, 45° left of the head's heading, aimed at the head as it is now and not re-aimed
     * on the way, so it lands and stays. It jumps with Reduce motion. A drag in progress keeps the dock.
     */
    fun bringHere(headX: Double, headY: Double, headZ: Double, headingDeg: Double, reduceMotion: Boolean): DockEvent? {
        if (dragging) return null
        resetHead(headX, headY, headZ, headingDeg)
        computeTarget(headX, headY, headZ, headingDeg)
        if (reduceMotion) {
            jumpToTarget()
            stopGlide()
        } else {
            facing = true
            gliding = true
        }
        return DockEvent.CALL
    }

    /** The user took hold of its bar: whatever glide was running stops, and it goes where the hand or ray takes it. */
    fun beginDrag() {
        stopGlide()
        dragging = true
    }

    /**
     * Where the drag has it now: at ([toX], [toY], [toZ]), kept between [DockConfig.DRAG_MIN_M] and [DockConfig.DRAG_MAX_M] of the
     * head, and turned to face the head, as a system window turns while it's carried.
     */
    fun dragTo(toX: Double, toY: Double, toZ: Double, headX: Double, headY: Double, headZ: Double) {
        if (!dragging) return
        var dx = toX - headX
        var dy = toY - headY
        var dz = toZ - headZ
        val length = sqrt(dx * dx + dy * dy + dz * dz)
        val kept = length.coerceIn(DockConfig.DRAG_MIN_M, DockConfig.DRAG_MAX_M)
        if (length > 0.0 && kept != length) {
            val scale = kept / length
            dx *= scale
            dy *= scale
            dz *= scale
        }
        x = headX + dx
        y = headY + dy
        z = headZ + dz
        yawDeg = facingYaw(x, z, headX, headZ)
        targetX = x
        targetY = y
        targetZ = z
        targetYawDeg = yawDeg
    }

    /** The user let go of its bar: it stays where it is, pinned, until Pin dock is pressed again or the user walks far away. */
    fun endDrag(): DockEvent? {
        if (!dragging) return null
        dragging = false
        pinned = true
        unpinPending = false
        farPending = false
        return DockEvent.DRAG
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

    /** A follow glide. With Reduce motion it jumps to where the user is now. */
    private fun startGlide(headX: Double, headY: Double, headZ: Double, headingDeg: Double, reduceMotion: Boolean) {
        if (reduceMotion) {
            computeTarget(headX, headY, headZ, headingDeg)
            jumpToTarget()
            stopGlide()
            return
        }
        computeTarget(this.headX, this.headY, this.headZ, heading)
        facing = false
        gliding = true
    }

    /**
     * One step of a critically damped spring toward the target, solved exactly for [dtMs], so it eases in and out and stays stable
     * at any frame rate. A follow glide re-aims at the smoothed head each step; a face-me glide keeps the yaw it was given. A step
     * with no time in it can't arrive, so a glide isn't over before the smoothed head has caught up.
     */
    private fun advanceGlide(dtMs: Double, reaim: Boolean = true) {
        if (reaim && !facing) computeTarget(headX, headY, headZ, heading)
        val w = DockConfig.GLIDE_OMEGA / MS_PER_S
        val decay = exp(-w * dtMs)
        var e = x - targetX
        var k = vx + w * e
        x = targetX + (e + k * dtMs) * decay
        vx = (vx - w * k * dtMs) * decay
        e = y - targetY
        k = vy + w * e
        y = targetY + (e + k * dtMs) * decay
        vy = (vy - w * k * dtMs) * decay
        e = z - targetZ
        k = vz + w * e
        z = targetZ + (e + k * dtMs) * decay
        vz = (vz - w * k * dtMs) * decay
        e = -Angles.shortest(yawDeg, targetYawDeg)
        k = vYaw + w * e
        yawDeg = Angles.normalize(targetYawDeg + (e + k * dtMs) * decay)
        vYaw = (vYaw - w * k * dtMs) * decay
        if (dtMs > 0.0 && arrived()) {
            jumpToTarget()
            stopGlide()
        }
    }

    private fun arrived(): Boolean {
        val dx = x - targetX
        val dy = y - targetY
        val dz = z - targetZ
        val offM = sqrt(dx * dx + dy * dy + dz * dz)
        val speed = sqrt(vx * vx + vy * vy + vz * vz) * MS_PER_S
        return offM <= DockConfig.GLIDE_DONE_M &&
            speed <= DockConfig.GLIDE_DONE_MPS &&
            abs(Angles.shortest(yawDeg, targetYawDeg)) <= DockConfig.GLIDE_DONE_DEG &&
            abs(vYaw) * MS_PER_S <= DockConfig.GLIDE_DONE_DEG_PER_S
    }

    /** Exponential smoothing over [DockConfig.HEAD_SMOOTH_MS]; the heading takes the short way round. */
    private fun smoothHead(dtMs: Double, headX: Double, headY: Double, headZ: Double, headingDeg: Double) {
        if (lastHeadUnset) {
            resetHead(headX, headY, headZ, headingDeg)
            return
        }
        val a = 1.0 - exp(-dtMs / DockConfig.HEAD_SMOOTH_MS)
        this.headX += (headX - this.headX) * a
        this.headY += (headY - this.headY) * a
        this.headZ += (headZ - this.headZ) * a
        heading = Angles.normalize(heading + Angles.shortest(heading, headingDeg) * a)
    }

    private fun resetHead(headX: Double, headY: Double, headZ: Double, headingDeg: Double) {
        this.headX = headX
        this.headY = headY
        this.headZ = headZ
        heading = headingDeg
        lastHeadUnset = false
    }

    private fun stopGlide() {
        gliding = false
        facing = false
        vx = 0.0
        vy = 0.0
        vz = 0.0
        vYaw = 0.0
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
        const val NOT_SET = Long.MIN_VALUE
        const val MS_PER_S = 1000.0

        /** The yaw whose local +Z, (−sin yaw, cos yaw), points from ([fromX], [fromZ]) at the head. */
        fun facingYaw(fromX: Double, fromZ: Double, headX: Double, headZ: Double): Double =
            Angles.normalize(Math.toDegrees(atan2(-(headX - fromX), headZ - fromZ)))
    }
}
