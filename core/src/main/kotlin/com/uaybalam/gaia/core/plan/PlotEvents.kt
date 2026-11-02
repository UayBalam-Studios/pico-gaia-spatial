package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.log.Evt

/** What a boundary change logs (FR-16, FR-42), from the reducer and from undo and redo. */
object PlotEvents {
    /** `plot_changed`, and `site_frame` when the change moved ψ0. Nothing if the plot is the same. */
    fun changed(before: Plot, after: Plot): List<Evt> {
        if (before == after) return emptyList()
        val events = arrayListOf(plotChanged(after))
        val psi0 = SiteFrame.psi0(after)
        if (kotlin.math.abs(psi0 - SiteFrame.psi0(before)) > PSI0_EPS) events += Evt("site_frame", "psi0" to psi0)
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
