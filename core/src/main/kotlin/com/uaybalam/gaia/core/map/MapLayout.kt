package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.MapConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Bounds
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Plan meters to canvas units: canvas = origin + scale · R(φ)·(p − center); x to the right, y down (FR-32). */
class MapTransform(
    val originX: Double,
    val originY: Double,
    val scale: Double,
    val phiDeg: Double,
    val center: Vec2,
) {
    fun toCanvas(p: Vec2): Vec2 {
        val rotated = AlignMath.rotate(phiDeg, p - center)
        return Vec2(originX + scale * rotated.x, originY + scale * rotated.z)
    }

    /** The inverse: a canvas point back to plan meters (FR-32's hit test). */
    fun toPlan(canvas: Vec2): Vec2 = center + AlignMath.rotate(-phiDeg, Vec2((canvas.x - originX) / scale, (canvas.z - originY) / scale))
}

/** What a map tap landed on (FR-32's hit test): an item, a pin, a marker, or nothing but ground. */
sealed interface MapTarget {
    data class Item(val uid: String) : MapTarget

    data class Pin(val uid: String) : MapTarget

    data class Marker(val id: MarkerId) : MapTarget

    data object Ground : MapTarget
}

/** Map layouts (FR-32): the dock's heading-up mini-map and PlannerWindow's 2D plan map. */
object MapLayout {
    /** MINI: the user at the center, their heading up, [DockConfig.MINIMAP_RADIUS_M] to the rim. */
    fun mini(user: Vec2, headingDeg: Double, width: Double, height: Double): MapTransform =
        MapTransform(width / 2, height / 2, miniScale(width, height), MINI_PHI_DEG - headingDeg, user)

    /** MINI without a head pose (FR-30): centered on [center], plan-up. */
    fun miniPlanUp(center: Vec2, width: Double, height: Double): MapTransform =
        MapTransform(width / 2, height / 2, miniScale(width, height), 0.0, center)

    /** PLAN's rotation: north up when asked for and known, otherwise the site frame's −Z up (φ = −ψ0). */
    fun planPhi(plan: Plan, northUp: Boolean): Double {
        val north = plan.plot.northBearingDeg
        // + 0.0 keeps a square plot's φ at 0, not −0.
        return if (northUp && north != null) north else -SiteFrame.psi0(plan.plot) + 0.0
    }

    /**
     * PLAN (FR-32): fitted to the boundary, items, pins and markers turned by φ, zoomed by 2^k, centered on [view]'s
     * center clamped inside that box, or the box's center for a plan never viewed.
     */
    fun plan(plan: Plan, catalog: Catalog?, width: Double, height: Double, view: MapView, pad: Double = MapConfig.PAD_DP): MapTransform {
        val phi = planPhi(plan, view.northUp)
        val box = rotatedBounds(plan, catalog, phi)
        val fit = fitScale(box, width, height, pad)
        val scale = fit * MapConfig.ZOOM_FACTOR.pow(view.zoomLevel.coerceIn(0, MapConfig.MAX_ZOOM))
        val wanted = if (view.isUnset) Vec2((box.minX + box.maxX) / 2, (box.minZ + box.maxZ) / 2) else AlignMath.rotate(phi, Vec2(view.centerX, view.centerZ))
        val clamped = Vec2(wanted.x.coerceIn(box.minX, box.maxX), wanted.z.coerceIn(box.minZ, box.maxZ))
        return MapTransform(width / 2, height / 2, scale, phi, AlignMath.rotate(-phi, clamped))
    }

    /** The nudge pad's ↑ on the 2D map (FR-40): up the map, as a heading (atan2 of z over x) in plan degrees. */
    fun upHeadingDeg(phiDeg: Double): Double {
        val up = AlignMath.rotate(-phiDeg, Vec2(0.0, -1.0))
        return Math.toDegrees(kotlin.math.atan2(up.z, up.x))
    }

    /** S_fit for [box] in a [width] × [height] canvas less [pad] on each side. */
    fun fitScale(box: Bounds, width: Double, height: Double, pad: Double): Double =
        min((width - 2 * pad) / max(box.width, MIN_EXTENT_M), (height - 2 * pad) / max(box.depth, MIN_EXTENT_M))

    /** The content's bounding box after turning it by [phiDeg], or a 20 m square on the origin when there's none. */
    fun rotatedBounds(plan: Plan, catalog: Catalog?, phiDeg: Double): Bounds {
        val points = contentPoints(plan, catalog).map { AlignMath.rotate(phiDeg, it) }
        if (points.isEmpty()) {
            val half = MapConfig.EMPTY_EXTENT_M / 2
            return Bounds(-half, -half, half, half)
        }
        return Bounds(points.minOf { it.x }, points.minOf { it.z }, points.maxOf { it.x }, points.maxOf { it.z })
    }

    /** The boundary's vertices, the items' footprint corners, the pins and the markers. */
    fun contentPoints(plan: Plan, catalog: Catalog?): List<Vec2> {
        val points = ArrayList<Vec2>(plan.plot.vertices)
        for (item in plan.items) {
            val type = catalog?.get(item.typeId) ?: continue
            points += item.footprint(type).corners()
        }
        points += plan.pins.map { it.position }
        points += plan.site.markers.map { Vec2(it.x, it.z) }
        return points
    }

    /**
     * FR-32's hit test at a canvas point: the item whose footprint holds it, else the nearest item, pin or marker within
     * [hitDp] canvas units, else ground. Returns the plan point too.
     */
    fun hit(transform: MapTransform, plan: Plan, catalog: Catalog?, canvas: Vec2, hitDp: Double = MapConfig.HIT_DP): Pair<Vec2, MapTarget> {
        val point = transform.toPlan(canvas)
        val holder =
            plan.items.lastOrNull { item ->
                val type = catalog?.get(item.typeId) ?: return@lastOrNull false
                item.footprint(type).contains(point)
            }
        if (holder != null) return point to MapTarget.Item(holder.uid)
        val reach = hitDp / transform.scale
        var best: MapTarget = MapTarget.Ground
        var bestDistance = reach
        for (item in plan.items) {
            val type = catalog?.get(item.typeId) ?: continue
            val d = item.footprint(type).distanceTo(point)
            if (d <= bestDistance) {
                best = MapTarget.Item(item.uid)
                bestDistance = d
            }
        }
        for (pin in plan.pins) {
            val d = pin.position.distanceTo(point)
            if (d <= bestDistance) {
                best = MapTarget.Pin(pin.uid)
                bestDistance = d
            }
        }
        for (marker in plan.site.markers) {
            val d = Vec2(marker.x, marker.z).distanceTo(point)
            if (d <= bestDistance) {
                best = MapTarget.Marker(marker.id)
                bestDistance = d
            }
        }
        return point to best
    }

    private fun miniScale(width: Double, height: Double): Double =
        (min(width, height) / 2 - DockConfig.MINIMAP_MARGIN_DP) / DockConfig.MINIMAP_RADIUS_M

    private const val MINI_PHI_DEG = -90.0

    /** A box narrower than this fits as if it were this wide, so a single point doesn't divide by zero. */
    private const val MIN_EXTENT_M = 1.0
}
