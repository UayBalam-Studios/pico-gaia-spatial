package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.log.Evt

/** What a plot change logs (FR-16, FR-26, FR-42), from the reducer and from undo and redo. */
object PlotEvents {
    /**
     * `plot_changed`, and `site_frame` when the change moved ψ0, for a boundary change; `location_set` and `north_set` for
     * theirs. Nothing if the plot is the same. Coordinates never go in a line (PRIV-02).
     */
    fun changed(before: Plot, after: Plot): List<Evt> {
        val events = ArrayList<Evt>()
        if (before.vertices != after.vertices || before.shape != after.shape || before.source != after.source) {
            events += plotChanged(after)
            val psi0 = SiteFrame.psi0(after)
            if (kotlin.math.abs(psi0 - SiteFrame.psi0(before)) > PSI0_EPS) events += Evt("site_frame", "psi0" to psi0)
        }
        if (before.location != after.location) {
            events += Evt("location_set", "state" to if (after.location == null) "cleared" else "set")
        }
        if (before.northBearingDeg != after.northBearingDeg || before.northSource != after.northSource) {
            events += Evt("north_set", "deg" to North.text(after.northBearingDeg), "source" to after.northSource)
        }
        return events
    }

    private fun plotChanged(plot: Plot): Evt {
        val polygon = Polygon(plot.vertices)
        return Evt(
            "plot_changed",
            "shape" to plot.shape,
            "vertices" to plot.vertices.size,
            "area" to polygon.area(),
            "perimeter" to polygon.perimeter(),
            "source" to plot.source,
        )
    }

    private const val PSI0_EPS = 1e-9
}
