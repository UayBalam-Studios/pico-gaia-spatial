package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.MeasureConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.Plan

/** The ground tape's points (FR-21). */
object Measure {
    /** A point within `SNAP_M` of a boundary corner or a site marker snaps to the nearest one; otherwise it rounds to 0.01 m. */
    fun point(at: Vec2, plan: Plan): Vec2 {
        val anchors = plan.plot.vertices + plan.site.markers.map { Vec2(it.x, it.z) }
        val nearest = anchors.minByOrNull { it.distanceTo(at) }
        return if (nearest != null && nearest.distanceTo(at) <= MeasureConfig.SNAP_M) nearest else Snap.rounded(at)
    }
}
