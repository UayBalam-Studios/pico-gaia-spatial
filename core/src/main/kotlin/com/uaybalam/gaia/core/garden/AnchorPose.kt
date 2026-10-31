package com.uaybalam.gaia.core.garden

/**
 * A world anchor's pose in Stage meters (TECH-04): its position, and its local +X axis on the ground, normalized
 * ([axisX], [axisZ]). No SDK type crosses into `:core`.
 */
data class AnchorPose(val x: Double, val y: Double, val z: Double, val axisX: Double, val axisZ: Double)
