package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.sqrt

/**
 * Spots a recenter (FR-30): a jump of more than [GardenConfig.RECENTER_JUMP_M] or a turn of more than
 * [GardenConfig.RECENTER_TURN_DEG] between consecutive samples less than [GardenConfig.RECENTER_WINDOW_MS] apart.
 * The knowledge base documents no recenter event, so this is the only path. [update] allocates nothing.
 */
class RecenterDetector {
    private var hasLast = false
    private var lastT = 0L
    private var lastX = 0.0
    private var lastY = 0.0
    private var lastZ = 0.0
    private var lastHeading = 0.0

    /** The size of the last detected jump, in meters. */
    var dposM = 0.0
        private set

    /** The size of the last detected turn, in degrees. */
    var dyawDeg = 0.0
        private set

    /** Feeds one sample; true when it's a recenter. */
    fun update(tMs: Long, x: Double, y: Double, z: Double, headingDeg: Double): Boolean {
        var detected = false
        if (hasLast && tMs - lastT < GardenConfig.RECENTER_WINDOW_MS) {
            val dx = x - lastX
            val dy = y - lastY
            val dz = z - lastZ
            val dpos = sqrt(dx * dx + dy * dy + dz * dz)
            val dyaw = Angles.between(lastHeading, headingDeg)
            if (dpos > GardenConfig.RECENTER_JUMP_M || dyaw > GardenConfig.RECENTER_TURN_DEG) {
                dposM = dpos
                dyawDeg = dyaw
                detected = true
            }
        }
        hasLast = true
        lastT = tMs
        lastX = x
        lastY = y
        lastZ = z
        lastHeading = headingDeg
        return detected
    }

    /** Forgets the last sample, so the next pose isn't compared with one from before a pause. */
    fun reset() {
        hasLast = false
    }
}
