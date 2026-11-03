package com.uaybalam.gaia.core.geom

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A unit rotation quaternion (x, y, z, w), Hamilton convention: `a * b` applies `b` first, then `a`, and [rotate]
 * matches the column-vector rotation matrix of the same rotation.
 */
data class Quat(val x: Double, val y: Double, val z: Double, val w: Double) {
    operator fun times(o: Quat) =
        Quat(
            w * o.x + x * o.w + y * o.z - z * o.y,
            w * o.y - x * o.z + y * o.w + z * o.x,
            w * o.z + x * o.y - y * o.x + z * o.w,
            w * o.w - x * o.x - y * o.y - z * o.z,
        )

    fun conjugate() = Quat(-x, -y, -z, w)

    /** R·v for this rotation. */
    fun rotate(v: Vec3): Vec3 {
        // v' = v + 2w(q×v) + 2 q×(q×v), with q = (x, y, z)
        val q = Vec3(x, y, z)
        val t = (q cross v) * 2.0
        return v + t * w + (q cross t)
    }

    companion object {
        val IDENTITY = Quat(0.0, 0.0, 0.0, 1.0)

        /** Rotation by [radians] about +X (right-handed). */
        fun aboutX(radians: Double) = Quat(sin(radians / 2), 0.0, 0.0, cos(radians / 2))

        /** Rotation by [radians] about +Y (right-handed: counterclockwise seen from above). */
        fun aboutY(radians: Double) = Quat(0.0, sin(radians / 2), 0.0, cos(radians / 2))

        /**
         * Rotation by [deg] about +Y, clockwise seen from above (the plan frame's angle sense, D-07): local +X turns
         * toward +Z, and local +Z ends at (−sin deg, 0, cos deg).
         */
        fun fromYawClockwise(deg: Double) = aboutY(-Math.toRadians(deg))

        /**
         * The rotation that takes local −Z onto [forward], with local +Y as close to [up] as possible. When [forward]
         * is nearly vertical, up = −Z instead (FR-28).
         */
        fun lookRotation(forward: Vec3, up: Vec3 = Vec3.UP): Quat {
            val back = (forward * -1.0).normalized()
            val usableUp = if (abs(back dot up.normalized()) > NEARLY_PARALLEL) Vec3(0.0, 0.0, -1.0) else up
            val right = (usableUp cross back).normalized()
            val trueUp = back cross right
            return fromBasis(right, trueUp, back)
        }

        /** The rotation whose matrix has the rows [r0], [r1] and [r2]: it takes a vector v to (v·r0, v·r1, v·r2) (FR-43). */
        fun fromRows(r0: Vec3, r1: Vec3, r2: Vec3): Quat = fromBasis(Vec3(r0.x, r1.x, r2.x), Vec3(r0.y, r1.y, r2.y), Vec3(r0.z, r1.z, r2.z))

        /** The rotation whose matrix has the columns [c0], [c1] and [c2] (Shepperd's method). */
        private fun fromBasis(c0: Vec3, c1: Vec3, c2: Vec3): Quat {
            val trace = c0.x + c1.y + c2.z
            return when {
                trace > 0 -> {
                    val s = sqrt(trace + 1.0) * 2.0
                    Quat((c1.z - c2.y) / s, (c2.x - c0.z) / s, (c0.y - c1.x) / s, s / 4.0)
                }
                c0.x >= c1.y && c0.x >= c2.z -> {
                    val s = sqrt(1.0 + c0.x - c1.y - c2.z) * 2.0
                    Quat(s / 4.0, (c1.x + c0.y) / s, (c2.x + c0.z) / s, (c1.z - c2.y) / s)
                }
                c1.y >= c2.z -> {
                    val s = sqrt(1.0 + c1.y - c0.x - c2.z) * 2.0
                    Quat((c1.x + c0.y) / s, s / 4.0, (c2.y + c1.z) / s, (c2.x - c0.z) / s)
                }
                else -> {
                    val s = sqrt(1.0 + c2.z - c0.x - c1.y) * 2.0
                    Quat((c2.x + c0.z) / s, (c2.y + c1.z) / s, s / 4.0, (c0.y - c1.x) / s)
                }
            }
        }

        private const val NEARLY_PARALLEL = 0.999
    }
}
