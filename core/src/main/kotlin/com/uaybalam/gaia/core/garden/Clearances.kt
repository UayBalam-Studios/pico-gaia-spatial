package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.ClearanceConfig
import com.uaybalam.gaia.core.geom.Closest
import com.uaybalam.gaia.core.geom.Dist
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.rules.RulesResult
import kotlin.math.hypot
import kotlin.math.roundToLong

/** What a clearance line runs to. */
sealed interface ClearanceTarget {
    data class Edge(val index: Int) : ClearanceTarget

    data class Item(val uid: String) : ClearanceTarget
}

/** One line on the ground: from the selected footprint's closest point [from] to the target's [to]. */
data class Clearance(val target: ClearanceTarget, val distance: Double, val from: Vec2, val to: Vec2) {
    /** Touching or inside each other: the label says "Overlaps" instead of a length. */
    val overlaps: Boolean get() = distance <= 0.0
}

/**
 * The selected item's clearances (FR-22, D-53): the nearest boundary edge and the nearest other items within `MAX_M`, nearest
 * first. A plant in a container doesn't count, and neither does the selected plant's own container: the container stands for them,
 * so the lines show the walkways between beds.
 */
object Clearances {
    fun of(plan: Plan, catalog: Catalog, rules: RulesResult, uid: String): List<Clearance> {
        val item = plan.item(uid) ?: return emptyList()
        val type = catalog[item.typeId] ?: return emptyList()
        val footprint = item.footprint(type)
        val reach = ClearanceConfig.MAX_M + hypot(footprint.halfW, footprint.halfD)
        val nearbyItems = ArrayList<Clearance>()
        for (other in plan.items) {
            if (other.uid == uid || other.uid in rules.containers || rules.containers[uid] == other.uid) continue
            val otherType = catalog[other.typeId] ?: continue
            val otherPrint = other.footprint(otherType)
            if (other.position.distanceTo(item.position) > reach + hypot(otherPrint.halfW, otherPrint.halfD)) continue
            val closest = Dist.obbObb(footprint, otherPrint)
            if (closest.distance <= ClearanceConfig.MAX_M) nearbyItems += clearance(ClearanceTarget.Item(other.uid), closest)
        }
        val nearestItems = nearbyItems.sortedBy(::tieKey).take(ClearanceConfig.COUNT)
        return (listOfNotNull(nearestEdge(plan, footprint)) + nearestItems).sortedBy(::tieKey)
    }

    private fun nearestEdge(plan: Plan, footprint: Obb): Clearance? {
        val vertices = plan.plot.vertices
        var best: Clearance? = null
        for (i in vertices.indices) {
            val closest = Dist.obbSegment(footprint, vertices[i], vertices.edgeEnd(i))
            val current = best
            if (current == null || tieKey(closest.distance) < tieKey(current)) best = clearance(ClearanceTarget.Edge(i), closest)
        }
        return best
    }

    private fun clearance(target: ClearanceTarget, closest: Closest) = Clearance(target, closest.distance, closest.a, closest.b)

    /** Distances this close count as a tie, which a stable sort leaves in order: edges first, then placement order. */
    private fun tieKey(clearance: Clearance): Long = tieKey(clearance.distance)

    private fun tieKey(distance: Double): Long = (distance / TIE_M).roundToLong()

    private const val TIE_M = 1e-9
}
