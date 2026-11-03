package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow

/** A site-frame box on the ground (FR-43): what the view fits. */
data class FitBox(val minX: Double, val maxX: Double, val minZ: Double, val maxZ: Double) {
    val center: Vec2 get() = Vec2((minX + maxX) / 2, (minZ + maxZ) / 2)
    val width: Double get() = maxX - minX
    val depth: Double get() = maxZ - minZ

    /** The box's 8 corners from the ground to `FIT_HEIGHT_M`. */
    fun corners(): List<Vec3> =
        listOf(minX, maxX).flatMap { x -> listOf(0.0, PreviewConfig.FIT_HEIGHT_M).flatMap { y -> listOf(minZ, maxZ).map { z -> Vec3(x, y, z) } } }
}

/** What the fit box spans in view meters along r, u and c. */
data class ViewSpans(val w: Double, val h: Double, val d: Double)

/** The preview's fit (FR-43), pure. */
object PreviewFit {
    /** The site-frame box around the boundary, item footprints, pins and markers; a 10 m square on the origin without them. */
    fun box(plan: Plan, catalog: Catalog?, psi0Deg: Double): FitBox {
        val points = ArrayList<Vec2>()
        points += plan.plot.vertices
        for (item in plan.items) {
            val type = catalog?.get(item.typeId) ?: continue
            points += item.footprint(type).corners()
        }
        points += plan.pins.map { it.position }
        points += plan.site.markers.map { Vec2(it.x, it.z) }
        if (points.isEmpty()) {
            val half = PreviewConfig.EMPTY_EXTENT_M / 2
            return FitBox(-half, half, -half, half)
        }
        val site = points.map { SiteFrame.toSite(it, psi0Deg) }
        return FitBox(site.minOf { it.x }, site.maxOf { it.x }, site.minOf { it.z }, site.maxOf { it.z })
    }

    fun spans(box: FitBox, basis: ViewBasis): ViewSpans {
        val corners = box.corners()
        fun span(axis: Vec3): Double = corners.maxOf { it dot axis } - corners.minOf { it dot axis }
        return ViewSpans(span(basis.r), span(basis.u), span(basis.c))
    }

    /** The usable area: the main area less the padding and the toolbar's band (FR-43). */
    fun usable(areaWidthDp: Double, areaHeightDp: Double): Pair<Double, Double> =
        (areaWidthDp - 2 * PreviewConfig.PAD_DP) to (areaHeightDp - PreviewConfig.TOP_DP - PreviewConfig.PAD_DP)

    /**
     * S_fit in dp per plan meter, also kept under the depth limit when there is one: [depthLimitM] meters deep at
     * [dpPerM] window dp per meter. 0 means no limit.
     */
    fun fitScale(spans: ViewSpans, areaWidthDp: Double, areaHeightDp: Double, depthLimitM: Double, dpPerM: Double): Double {
        val (w, h) = usable(areaWidthDp, areaHeightDp)
        val fit = min(w / spans.w, h / spans.h)
        return if (depthLimitM > 0.0) min(fit, depthLimitM * dpPerM / spans.d) else fit
    }

    /**
     * The lawn's radius (UI-11): 0.6 × the box's diagonal, but no wider than the main area holds at [fitScale], since a
     * SpatialView doesn't clip its 3D content to its bounds (Phase 6).
     */
    fun lawnRadius(box: FitBox, fitScale: Double, areaWidthDp: Double): Double =
        min(PreviewConfig.LAWN_RADIUS_FACTOR * hypot(box.width, box.depth), (areaWidthDp / 2 - PreviewConfig.PAD_DP) / fitScale)

    /** S at zoom level [zoom]. */
    fun scale(fitScale: Double, zoom: Int): Double = fitScale * PreviewConfig.ZOOM_STEP.pow(zoom)

    /** The same between levels, while a zoom animates. */
    fun scale(fitScale: Double, zoom: Double): Double = fitScale * PreviewConfig.ZOOM_STEP.pow(zoom)
}
