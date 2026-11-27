package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.PickConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem

/**
 * The item picker's list (headset feedback, 2026-11-27): the items whose footprint comes within [PickConfig.RADIUS_M] of where a
 * tap landed on the ground, nearest first. One the spot is inside counts as 0 away, and among those the smallest comes first, so a
 * lettuce in a bed is listed before the bed. [hit] is the item the tap itself landed on, which is always listed: a tall model can
 * be hit above ground some way off its footprint. Pure.
 */
object ItemPick {
    fun near(
        items: List<PlacedItem>,
        catalog: Catalog,
        at: Vec2,
        hit: String? = null,
        radius: Double = PickConfig.RADIUS_M,
        max: Int = PickConfig.MAX_ITEMS,
    ): List<String> {
        class Candidate(val uid: String, val distance: Double, val area: Double, val center: Double)
        val found = ArrayList<Candidate>()
        for (item in items) {
            val type = catalog[item.typeId] ?: continue
            val footprint = item.footprint(type)
            val distance = footprint.distanceTo(at)
            if (distance > radius && item.uid != hit) continue
            found += Candidate(item.uid, distance, footprint.halfW * footprint.halfD, footprint.center.distanceTo(at))
        }
        found.sortWith(compareBy<Candidate>({ it.distance }, { it.area }, { it.center }))
        val listed = found.take(max).map { it.uid }
        if (hit == null || hit in listed || found.none { it.uid == hit }) return listed
        return listed.dropLast(1) + hit
    }
}
