package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** World anchor names and rotation (FR-07). Pure. */
object AnchorNaming {
    fun name(planId: String, marker: MarkerId): String = "gaia:$planId:${marker.name}"

    /** The rotation about +Y, in degrees, that points an anchor's local +X from Stage point [a] toward [b]: −αS. */
    fun yawDeg(a: Vec2, b: Vec2): Double = -Math.toDegrees(atan2(b.z - a.z, b.x - a.x))

    /** An anchor's local +X axis on the ground for a rotation of [yawDeg] about +Y. */
    fun axisOf(yawDeg: Double): Vec2 {
        val radians = Math.toRadians(yawDeg)
        return Vec2(cos(radians), -sin(radians))
    }
}
