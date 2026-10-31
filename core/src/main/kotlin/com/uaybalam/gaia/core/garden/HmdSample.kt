package com.uaybalam.gaia.core.garden

/**
 * The latest headset pose in Stage meters (FR-30, TECH-04): a mutable holder FrameDriver refills each tick, so the
 * per-frame path allocates nothing. [headingDeg] is clockwise from Stage +X; [tMs] is when it was sampled.
 */
class HmdSample {
    var x = 0.0
    var y = 0.0
    var z = 0.0
    var headingDeg = 0.0
    var valid = false
    var tMs = 0L

    fun set(x: Double, y: Double, z: Double, headingDeg: Double, tMs: Long) {
        this.x = x
        this.y = y
        this.z = z
        this.headingDeg = headingDeg
        this.tMs = tMs
        valid = true
    }

    fun invalidate(tMs: Long) {
        valid = false
        this.tMs = tMs
    }
}
