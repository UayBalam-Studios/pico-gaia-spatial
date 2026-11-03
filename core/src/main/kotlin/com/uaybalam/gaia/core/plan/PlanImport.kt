package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.ids.IdGen

/** An imported plan and how many items of unknown types it lost (`plan_imported items dropped`). */
class ImportedPlan(val plan: Plan, val dropped: Int)

/**
 * Plans pane → Import plan (FR-36), pure: a decoded plan file becomes a new plan with a new id, new item and pin uids, its
 * markers without anchor ids (it re-aligns by pinching), never aligned here, and named "<name> (imported)".
 */
object PlanImport {
    /** [imported] is `plan_imported_name`. */
    fun of(source: Plan, catalog: Catalog, ids: IdGen, nowMs: Long, imported: (String) -> String): ImportedPlan {
        val (known, unknown) = source.items.partition { catalog[it.typeId] != null }
        val plan =
            source.copy(
                id = ids.planId(),
                name = PlanNaming.copy(source.name, imported),
                createdAtMs = nowMs,
                updatedAtMs = nowMs,
                site = source.site.copy(markers = source.site.markers.map { it.copy(anchorId = null) }, lastAlignedAtMs = null),
                items = known.map { it.copy(uid = ids.itemUid()) },
                pins = source.pins.map { it.copy(uid = ids.pinUid()) },
            )
        return ImportedPlan(plan, unknown.size)
    }
}
