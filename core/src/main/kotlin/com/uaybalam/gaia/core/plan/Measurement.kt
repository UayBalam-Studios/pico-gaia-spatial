package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geom.Vec2

/** A tape between two plan points (FR-21; the tools arrive in Phase 4). */
data class Measurement(val a: Vec2, val b: Vec2)
