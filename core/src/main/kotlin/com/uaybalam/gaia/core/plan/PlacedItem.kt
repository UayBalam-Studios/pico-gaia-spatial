package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2

/** An item on the plan (FR-03): plan meters, yaw clockwise seen from above, and its height offset [dy] above the ground. */
data class PlacedItem(
    val uid: String,
    val typeId: String,
    val x: Double,
    val z: Double,
    val yawDeg: Double,
    val dy: Double = 0.0,
) {
    val position: Vec2 get() = Vec2(x, z)

    /** Its footprint on the ground (FR-09). */
    fun footprint(type: CatalogItem): Obb = Obb(position, type.footprintW / 2, type.footprintD / 2, yawDeg)
}
