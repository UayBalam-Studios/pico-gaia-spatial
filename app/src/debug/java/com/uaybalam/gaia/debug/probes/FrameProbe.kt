package com.uaybalam.gaia.debug.probes

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Quat as SdkQuat
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.toSdk
import com.uaybalam.gaia.ecs.transform

/**
 * DBG `frame_probe on|off`: FrameDriver spins the light probe's cube at 30°/s, counterclockwise seen from above. The SDK's
 * Quat is immutable, so the turn comes from a table of quaternions made up front, one per degree, and the path allocates
 * nothing. [yawDeg] keeps advancing on the headless host, where there's no cube. Main thread.
 */
class FrameProbe(private val cube: () -> Entity?) : FrameDriver.Ticker {
    private val table: Array<SdkQuat> by lazy {
        Array(STEPS) { Quat.aboutY(Math.toRadians(it.toDouble()) * PlatformConfig.YAW_SIGN).toSdk() }
    }
    private var lastMs = NEVER

    var on = false
        set(value) {
            field = value
            lastMs = NEVER
        }

    var yawDeg = 0.0
        private set

    override fun tick(nowMs: Long) {
        if (!on) return
        if (lastMs != NEVER) yawDeg = Angles.normalize(yawDeg + DEG_PER_S * (nowMs - lastMs) / MS_PER_S)
        lastMs = nowMs
        cube()?.transform?.setQuaternion(table[yawDeg.toInt() % STEPS])
    }

    private companion object {
        const val STEPS = 360
        const val DEG_PER_S = 30.0
        const val MS_PER_S = 1000.0
        const val NEVER = Long.MIN_VALUE
    }
}
