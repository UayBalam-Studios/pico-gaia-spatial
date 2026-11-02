package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geom.Vec2

/** A real feature marked on the plan (FR-23). */
data class Pin(val uid: String, val kind: PinKind, val label: String, val x: Double, val z: Double) {
    val position: Vec2 get() = Vec2(x, z)
}
