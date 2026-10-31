package com.uaybalam.gaia.debug

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.garden.HmdSample
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * The fake headset (TECH-05): DBG `hmd_pose` moves it at walking speed, eye height 1.60 m, and emits `fake_pose_reached`
 * on arrival; DBG `hmd_jump` puts it there in one frame, which is what a recenter looks like. Headings are degrees
 * clockwise from Stage +X. Main thread.
 */
class FakeHmdPoseSource : HmdPoseSource {
    override val kind = "fake"
    override var space: Entity? = null

    /** DBG `hmd_eye`: the fake head's height, for bringing the dock into the fixed camera's view. */
    var eyeM = EYE_M

    private var x = 0.0
    private var z = 0.0
    private var heading = FACING_MINUS_Z
    private var targetX = 0.0
    private var targetZ = 0.0
    private var targetHeading = FACING_MINUS_Z
    private var moving = false
    private var lastMs = NEVER

    /** Starts moving there at 1.4 m/s and 90°/s. */
    fun moveTo(x: Double, z: Double, headingDeg: Double) {
        targetX = x
        targetZ = z
        targetHeading = Angles.normalize(headingDeg)
        moving = true
    }

    /** Puts the pose there on the next frame. */
    fun jumpTo(x: Double, z: Double, headingDeg: Double) {
        this.x = x
        this.z = z
        heading = Angles.normalize(headingDeg)
        targetX = x
        targetZ = z
        targetHeading = heading
        moving = false
    }

    override fun start(): Boolean = true

    override fun stop() {
        lastMs = NEVER
    }

    override fun sample(into: HmdSample, nowMs: Long) {
        val dt = if (lastMs == NEVER) 0.0 else (nowMs - lastMs) / MS_PER_S
        lastMs = nowMs
        if (moving) advance(dt)
        into.set(x, eyeM, z, heading, nowMs)
    }

    private fun advance(dt: Double) {
        val dx = targetX - x
        val dz = targetZ - z
        val distance = hypot(dx, dz)
        val step = min(distance, WALK_MPS * dt)
        if (distance > 0.0) {
            x += dx / distance * step
            z += dz / distance * step
        }
        val turn = Angles.shortest(heading, targetHeading)
        val turnStep = min(abs(turn), TURN_DEG_S * dt)
        heading = Angles.normalize(heading + if (turn < 0) -turnStep else turnStep)
        if (hypot(targetX - x, targetZ - z) < ARRIVED_M && Angles.between(heading, targetHeading) < ARRIVED_DEG) {
            x = targetX
            z = targetZ
            heading = targetHeading
            moving = false
            GaiaLog.evt("fake_pose_reached", "x" to x, "z" to z, "heading" to heading)
        }
    }

    private companion object {
        const val EYE_M = 1.60
        const val FACING_MINUS_Z = 270.0
        const val WALK_MPS = 1.4
        const val TURN_DEG_S = 90.0
        const val ARRIVED_M = 1e-3
        const val ARRIVED_DEG = 0.1
        const val MS_PER_S = 1000.0
        const val NEVER = Long.MIN_VALUE
    }
}
