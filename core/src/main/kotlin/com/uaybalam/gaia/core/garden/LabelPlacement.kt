package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import kotlin.math.hypot
import kotlin.math.min

/** Where an item's label goes (SP-04), in plan meters with y above the ground. */
object LabelPlacement {
    /**
     * [LabelConfig.ITEM_LABEL_UP_M] above the item's top, capped at [LabelConfig.MAX_Y_M]. A tall item's label moves to the
     * side facing the user, so nothing is drawn high in the sky.
     */
    fun item(center: Vec2, topM: Double, w: Double, d: Double, user: Vec2?): Vec3 {
        val y = min(topM + LabelConfig.ITEM_LABEL_UP_M, LabelConfig.MAX_Y_M)
        if (topM <= LabelConfig.TALL_ITEM_M || user == null) return Vec3(center.x, y, center.z)
        val toUser = user - center
        val length = toUser.length()
        if (length == 0.0) return Vec3(center.x, y, center.z)
        val offset = hypot(w, d) / 2 + LabelConfig.TALL_LABEL_GAP_M
        val side = center + toUser * (offset / length)
        return Vec3(side.x, y, side.z)
    }
}
