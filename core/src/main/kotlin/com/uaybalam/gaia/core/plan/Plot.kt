package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Vec2

enum class PlotShape { NONE, RECT, POLYGON }

enum class PlotSource { NONE, TYPED, EDITED, IMPORTED, WALKED }

enum class NorthSource { NONE, TYPED, FACED, IMPORTED }

/** Where an imported boundary came from (DATA-03). */
data class ImportInfo(val format: String, val fileName: String, val points: Int)

/** The boundary and where it sits in the world (FR-03). Empty until Phase 4 can set one. */
data class Plot(
    val vertices: List<Vec2> = emptyList(),
    val shape: PlotShape = PlotShape.NONE,
    val source: PlotSource = PlotSource.NONE,
    val importInfo: ImportInfo? = null,
    val northBearingDeg: Double? = null,
    val northSource: NorthSource = NorthSource.NONE,
    val location: GeoPoint? = null,
) {
    val hasBoundary: Boolean get() = vertices.isNotEmpty()
}
