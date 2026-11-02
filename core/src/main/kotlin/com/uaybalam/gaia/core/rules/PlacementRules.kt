package com.uaybalam.gaia.core.rules

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.catalog.Kind
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import kotlin.math.hypot

/**
 * What the rules found. [containers] maps a plant to the container it sits in. It's kept apart from the status because a plant
 * in a bed still sits on the soil when a closer warning outranks IN_CONTAINER (FR-08).
 */
class RulesResult(
    val statuses: Map<String, ItemStatus>,
    val containers: Map<String, String>,
    val surfaces: Map<String, Double>,
    val warnings: Int,
    val outside: Int,
) {
    fun status(uid: String): ItemStatus = statuses[uid] ?: ItemStatus.Ok

    /** How high an item's base sits above the ground (FR-08). */
    fun baseM(item: PlacedItem): Double = item.dy + (surfaces[item.uid] ?: 0.0)

    companion object {
        val EMPTY = RulesResult(emptyMap(), emptyMap(), emptyMap(), 0, 0)
    }
}

/** The placement rules (FR-20, D-14, D-39), pure. Nothing here blocks anything: the real yard is the authority. */
object PlacementRules {
    private class Placed(val item: PlacedItem, val type: CatalogItem, val footprint: Obb) {
        val radius = hypot(footprint.halfW, footprint.halfD)

        /** A container's footprint shrunk by its inset per side, where a plant's center counts as in it. */
        val inner: Obb? =
            if (type.kind == Kind.CONTAINER) {
                footprint.copy(halfW = footprint.halfW - type.insetM, halfD = footprint.halfD - type.insetM)
            } else {
                null
            }
    }

    fun evaluate(plan: Plan, catalog: Catalog): RulesResult {
        val placed = plan.items.mapNotNull { item -> catalog[item.typeId]?.let { Placed(item, it, item.footprint(it)) } }
        val containers = HashMap<String, Placed>()
        for (plant in placed) {
            if (plant.type.kind != Kind.PLANT) continue
            val center = plant.item.position
            placed.firstOrNull { it.inner?.contains(center) == true }?.let { containers[plant.item.uid] = it }
        }
        val overlaps = HashMap<String, String>()
        val tooClose = HashMap<String, String>()
        for (i in placed.indices) {
            val a = placed[i]
            for (j in i + 1 until placed.size) {
                val b = placed[j]
                if (neverWarn(a, b)) continue
                val dx = a.item.x - b.item.x
                val dz = a.item.z - b.item.z
                val reach = a.radius + b.radius
                if (dx * dx + dz * dz > reach * reach) continue
                if (containers[a.item.uid] === b || containers[b.item.uid] === a) continue
                if (a.footprint.penetration(b.footprint) <= PlacementConfig.OVERLAP_EPS_M) continue
                val found = if (a.type.kind == Kind.PLANT && b.type.kind == Kind.PLANT) tooClose else overlaps
                found.getOrPut(a.item.uid) { b.item.uid }
                found.getOrPut(b.item.uid) { a.item.uid }
            }
        }
        val boundary = if (plan.plot.hasBoundary) Polygon(plan.plot.vertices) else null
        val statuses = LinkedHashMap<String, ItemStatus>()
        var warnings = 0
        var outside = 0
        for (entry in placed) {
            val uid = entry.item.uid
            val status =
                when {
                    boundary != null && !PolygonOps.rectInside(boundary, entry.footprint) -> ItemStatus.Outside
                    uid in overlaps -> ItemStatus.Overlap(overlaps.getValue(uid))
                    uid in tooClose -> ItemStatus.TooClose(tooClose.getValue(uid))
                    uid in containers -> ItemStatus.InContainer(containers.getValue(uid).item.uid)
                    else -> ItemStatus.Ok
                }
            statuses[uid] = status
            if (status.isWarning) warnings++
            if (status == ItemStatus.Outside) outside++
        }
        return RulesResult(
            statuses,
            containers.mapValues { it.value.item.uid },
            containers.mapValues { it.value.type.surfaceY },
            warnings,
            outside,
        )
    }

    private fun neverWarn(a: Placed, b: Placed): Boolean =
        (a.type.kind == Kind.FENCE && b.type.kind == Kind.FENCE) || (a.type.kind == Kind.GROUND && b.type.kind == Kind.GROUND)
}
