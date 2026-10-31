package com.uaybalam.gaia.core.plan

/** A real feature marked on the plan (FR-23; the tools arrive in Phase 4). */
data class Pin(val uid: String, val kind: PinKind, val label: String, val x: Double, val z: Double)
