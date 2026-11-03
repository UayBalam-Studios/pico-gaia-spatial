package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.cos

/**
 * Where the diorama sits against the window's surface (Phase 6): IN_FRONT puts the lawn's far edge on it, so everything stands
 * in front of the surface within the depth limit; BEHIND puts the fit box's nearest point just behind it, for a portal.
 */
enum class DioramaSeat { IN_FRONT, BEHIND }

/**
 * The diorama's transform (FR-43): PreviewRoot at [rootOffset] in the SpatialView, scaled by [scale] view meters per plan
 * meter and turned so its rows are r, u and c; TargetOffset moves the site-frame [target] to the root; PlanFrame turns plan
 * coordinates into site coordinates by −ψ0.
 */
class DioramaTransform(
    val basis: ViewBasis,
    val target: Vec3,
    val scale: Double,
    val rootOffset: Vec3,
    val psi0Deg: Double,
) {
    fun siteToView(site: Vec3): Vec3 = rootOffset + basis.toView(site - target) * scale

    fun viewToSite(view: Vec3): Vec3 = target + basis.fromView((view - rootOffset) * (1.0 / scale))

    fun planToView(plan: Vec2, y: Double): Vec3 {
        val site = SiteFrame.toSite(plan, psi0Deg)
        return siteToView(Vec3(site.x, y, site.z))
    }

    /** The plan point under a hit at [view] (meters in the SpatialView). */
    fun viewToPlan(view: Vec3): Vec2 {
        val site = viewToSite(view)
        return SiteFrame.toPlan(Vec2(site.x, site.z), psi0Deg)
    }
}

/** The preview's view and hit math (FR-43), pure. */
object PreviewHit {
    /**
     * The transform for [view] in a main area of [areaWidthDp] × [areaHeightDp] dp at [dpPerM] window dp per meter.
     * A plan that has never been viewed uses the fit box's center as its target. [zoom] can fall between levels while a
     * change animates. [surfaceZ] is where the window's surface lies in the view's space: a SpatialView's origin is half the
     * window's depth in front of it (knowledge base 6.1), and what lies behind the surface is clipped, so with it the root
     * sits where the lawn's farthest edge, at the fit, rests just in front of the surface. Without it the root sits at the
     * origin, as FR-43 has it.
     */
    fun transform(
        plan: Plan,
        catalog: Catalog?,
        view: MapView,
        areaWidthDp: Double,
        areaHeightDp: Double,
        dpPerM: Double,
        depthLimitM: Double,
        zoom: Double = view.zoomLevel.toDouble(),
        surfaceZ: Double? = null,
        seat: DioramaSeat = DioramaSeat.IN_FRONT,
    ): DioramaTransform {
        val psi0 = SiteFrame.psi0(plan.plot)
        val box = PreviewFit.box(plan, catalog, psi0)
        val basis = PreviewCamera.basis(view.azimuthDeg, view.elevationDeg)
        val spans = PreviewFit.spans(box, basis)
        val fit = PreviewFit.fitScale(spans, areaWidthDp, areaHeightDp, depthLimitM, dpPerM)
        val s = PreviewFit.scale(fit, zoom)
        val target = targetSite(targetOf(plan, view, box, psi0), psi0)
        val z =
            surfaceZ?.let {
                when (seat) {
                    DioramaSeat.IN_FRONT -> {
                        // The lawn's farthest point along c, from the target: its center's offset less its radius's reach back.
                        val lawnCenter = Vec3(box.center.x, 0.0, box.center.z)
                        val radius = PreviewFit.lawnRadius(box, fit, areaWidthDp)
                        val far = ((lawnCenter - target) dot basis.c) - radius * cos(Math.toRadians(view.elevationDeg))
                        it + PreviewConfig.SURFACE_GAP_M - far * fit / dpPerM
                    }
                    // The fit box's nearest corner along c, from the target, just behind the surface at the fit's scale.
                    DioramaSeat.BEHIND -> it - PreviewConfig.SURFACE_GAP_M - box.corners().maxOf { c -> (c - target) dot basis.c } * fit / dpPerM
                }
            } ?: 0.0
        return DioramaTransform(
            basis = basis,
            target = target,
            scale = s / dpPerM,
            rootOffset = Vec3(0.0, -PreviewConfig.ROOT_DOWN_DP / dpPerM, z),
            psi0Deg = psi0,
        )
    }

    /** The view's target in plan meters: the saved one, or the fit box's center for a plan never viewed. */
    fun targetOf(plan: Plan, view: MapView, box: FitBox, psi0Deg: Double): Vec2 =
        if (view.isUnset) SiteFrame.toPlan(box.center, psi0Deg) else Vec2(view.centerX, view.centerZ)

    /** T in the site frame, at `TARGET_Y_M`. */
    fun targetSite(target: Vec2, psi0Deg: Double): Vec3 {
        val site = SiteFrame.toSite(target, psi0Deg)
        return Vec3(site.x, PreviewConfig.TARGET_Y_M, site.z)
    }

    /** Reset view: the fit box's center at zoom 0 from the default angles. */
    fun resetView(plan: Plan, catalog: Catalog?, northUp: Boolean): MapView {
        val psi0 = SiteFrame.psi0(plan.plot)
        val center = SiteFrame.toPlan(PreviewFit.box(plan, catalog, psi0).center, psi0)
        return MapView(0, center.x, center.z, northUp, PreviewConfig.DEFAULT_AZIM_DEG, PreviewConfig.DEFAULT_ELEV_DEG)
    }
}
