package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.SaveConfig
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.min

/** What a thumbnail face is painted with: the lawn, the soil, the edging, or an item's swatch, its sides [shaded]. */
sealed interface ThumbFill {
    data object Soil : ThumbFill

    data object Edging : ThumbFill

    data class Swatch(val hex: String, val shaded: Boolean) : ThumbFill
}

/** A filled polygon in px, y down, with an optional outline. */
class ThumbPolygon(val points: List<Vec2>, val fill: ThumbFill, val stroke: ThumbFill? = null, val strokePx: Double = 0.0)

/** One item's visible faces, and how far it is along −c: larger is farther. */
class ThumbBox(val uid: String, val depth: Double, val faces: List<ThumbPolygon>)

/** A plan thumbnail (DATA-04): the lawn color behind the [soil], then the [boxes] far to near. */
class ThumbDrawing(val sizePx: Int, val soil: ThumbPolygon?, val boxes: List<ThumbBox>)

/** FR-43's thumbnail: the default view (α 52, ε 33, fitted) drawn orthographically, pure. */
object ThumbLayout {
    fun layout(plan: Plan, catalog: Catalog?, sizePx: Int = SaveConfig.THUMB_PX): ThumbDrawing {
        if (plan.isEmpty || catalog == null && !plan.plot.hasBoundary) return ThumbDrawing(sizePx, null, emptyList())
        val psi0 = SiteFrame.psi0(plan.plot)
        val basis = PreviewCamera.basis(PreviewConfig.DEFAULT_AZIM_DEG, PreviewConfig.DEFAULT_ELEV_DEG)
        val box = PreviewFit.box(plan, catalog, psi0)
        val corners = box.corners()
        val minX = corners.minOf { it dot basis.r }
        val maxX = corners.maxOf { it dot basis.r }
        val minY = corners.minOf { it dot basis.u }
        val maxY = corners.maxOf { it dot basis.u }
        val usable = sizePx - 2 * PreviewConfig.THUMB_PAD_PX
        val scale = min(usable / (maxX - minX), usable / (maxY - minY))
        val midX = (minX + maxX) / 2
        val midY = (minY + maxY) / 2
        val half = sizePx / 2.0
        fun px(site: Vec3): Vec2 = Vec2(half + ((site dot basis.r) - midX) * scale, half - ((site dot basis.u) - midY) * scale)
        fun planPoint(p: Vec2, y: Double): Vec3 {
            val s = SiteFrame.toSite(p, psi0)
            return Vec3(s.x, y, s.z)
        }

        val soilRing = if (plan.plot.hasBoundary) plan.plot.vertices else null
        val soil =
            soilRing?.let { ring ->
                ThumbPolygon(ring.map { px(planPoint(it, PreviewConfig.SOIL_TOP_M)) }, ThumbFill.Soil, ThumbFill.Edging, EDGING_PX)
            }
        val soilPolygon = soilRing?.let(::Polygon)
        val boxes =
            plan.items.mapNotNull { item ->
                val type = catalog?.get(item.typeId) ?: return@mapNotNull null
                val base = if (soilPolygon?.contains(item.position) == true) PreviewConfig.SOIL_TOP_M else 0.0
                val top = base + min(type.heightM, PreviewConfig.THUMB_MAX_HEIGHT_M)
                val footprint = item.footprint(type).corners()
                val faces = ArrayList<ThumbPolygon>()
                for (i in footprint.indices) {
                    val a = footprint[i]
                    val b = footprint[(i + 1) % footprint.size]
                    val outward = sideNormal(a, b, item.position)
                    val siteNormal = SiteFrame.toSite(outward, psi0)
                    // A side shows when it faces the viewer.
                    if (Vec3(siteNormal.x, 0.0, siteNormal.z) dot basis.c <= 0.0) continue
                    faces +=
                        ThumbPolygon(
                            listOf(planPoint(a, base), planPoint(b, base), planPoint(b, top), planPoint(a, top)).map(::px),
                            ThumbFill.Swatch(type.swatch, shaded = true),
                        )
                }
                faces += ThumbPolygon(footprint.map { px(planPoint(it, top)) }, ThumbFill.Swatch(type.swatch, shaded = false))
                val center = planPoint(item.position, (base + top) / 2)
                ThumbBox(item.uid, -(center dot basis.c), faces)
            }.sortedByDescending { it.depth }
        return ThumbDrawing(sizePx, soil, boxes)
    }

    /** The side's outward normal on the ground, away from the box's [center]. */
    private fun sideNormal(a: Vec2, b: Vec2, center: Vec2): Vec2 {
        val along = b - a
        val normal = Vec2(along.z, -along.x) * (1 / along.length())
        val mid = (a + b) * HALF
        return if ((mid - center).dot(normal) < 0) normal * -1.0 else normal
    }

    private const val EDGING_PX = 2.0
    private const val HALF = 0.5
}
