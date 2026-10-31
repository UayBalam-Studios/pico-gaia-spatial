package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2

/** The user's ground point and heading in plan meters and degrees, from a fresh head pose (FR-30). */
data class UserPose(val position: Vec2, val headingDeg: Double)
