package com.uaybalam.gaia.core.plan

/** What an exported plan file carries (FR-36, PRIV-02): never an anchor id, and the location only when asked for. */
object ExportFields {
    fun of(plan: Plan, includeLocation: Boolean): Plan =
        plan.copy(
            plot = if (includeLocation) plan.plot else plan.plot.copy(location = null),
            site = plan.site.copy(markers = plan.site.markers.map { it.copy(anchorId = null) }),
        )

    fun encode(plan: Plan, includeLocation: Boolean): String = PlanCodec.encode(of(plan, includeLocation))
}
