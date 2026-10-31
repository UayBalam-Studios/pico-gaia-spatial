package com.uaybalam.gaia.core.garden

/**
 * The rigid transform from the plan frame to the Stage frame (D-07, FR-05): yaw [psiDeg], clockwise seen from above;
 * ground translation ([tx], [tz]); and the ground height [groundY].
 */
data class AlignTransform(val psiDeg: Double, val tx: Double, val tz: Double, val groundY: Double = 0.0) {
    companion object {
        val IDENTITY = AlignTransform(0.0, 0.0, 0.0)
    }
}
