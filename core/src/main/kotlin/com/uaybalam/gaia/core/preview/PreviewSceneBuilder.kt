package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.ShadowConfig
import com.uaybalam.gaia.core.geom.Bounds
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.PolygonOps
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.core.mesh.MeshData
import com.uaybalam.gaia.core.mesh.MeshWriter
import com.uaybalam.gaia.core.mesh.OrientedBox
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.mesh.PolygonMeshBuilder
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.rules.ItemStatus
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.core.units.Units
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** A label in the preview (FR-43): its text, where it hangs in plan meters with Y up, and its text size in dp. */
data class PreviewLabel(val text: String, val x: Double, val y: Double, val z: Double, val sizeDp: Double)

/** One item: its model while the triangle budget lasts, else its PH box (FR-43). [baseY] is its base above the ground. */
data class PreviewItem(val uid: String, val typeId: String, val model: Boolean, val baseY: Double)

/** A tilled row in the site frame: from [x0] to [x1] at [z]. */
data class RowStrip(val z: Double, val x0: Double, val x1: Double) {
    val length: Double get() = x1 - x0
}

/** What the preview draws besides the items' own meshes (UI-11), in plan meters with Y up. Null layers draw nothing. */
class PreviewScene(
    val lawn: MeshData,
    val soil: MeshData,
    val edging: List<OrientedBox>,
    val edgingMesh: MeshData,
    val rows: List<RowStrip>,
    val rowsMesh: MeshData?,
    val ring: MeshData?,
    val outline: MeshData?,
    val outsideOutlines: MeshData?,
    val cautionOutlines: MeshData?,
    val contactShadows: MeshData?,
    val markers: MeshData?,
    val pins: Map<PinKind, MeshData>,
    val candidate: MeshData?,
    val items: List<PreviewItem>,
    val labels: List<PreviewLabel>,
    /** The lawn's square in plan meters: the ground's collider covers it. */
    val lawnBounds: Bounds,
) {
    /** The scene's own triangles, without the items. */
    val sceneTriangles: Int
        get() =
            listOfNotNull(lawn, soil, edgingMesh, rowsMesh, ring, outline, outsideOutlines, cautionOutlines, contactShadows, markers, candidate)
                .sumOf { it.triangleCount } + pins.values.sumOf { it.triangleCount }
}

/** What the preview stands on: the window's lawn disc (UI-11), or the Garden volume's [Slab]. */
sealed interface PreviewGround {
    data object Lawn : PreviewGround
}

/** What the preview scene is built from. [trianglesOf] gives a type's model triangles, or null when it has none. */
class PreviewSceneInput(
    val plan: Plan,
    val catalog: Catalog,
    val rules: RulesResult,
    val selectedUid: String?,
    val candidate: List<Vec2>?,
    val trianglesOf: (String) -> Int?,
    val solidLawn: Boolean,
    val triangleBudget: Int = PreviewConfig.MAX_TRIS,
    /** A SpatialView doesn't clip its 3D content to its bounds (Phase 6), so the lawn stays within this radius. */
    val maxLawnRadiusM: Double = Double.POSITIVE_INFINITY,
    /** The lawn's radius over the fit box's diagonal: UI-11's, or wider to the horizon through a portal. */
    val lawnRadiusFactor: Double = PreviewConfig.LAWN_RADIUS_FACTOR,
    val ground: PreviewGround = PreviewGround.Lawn,
)

/** The preview's scene (FR-43, UI-11), pure, built off Main: no measurements, tapes, clearances, grid or sun shadows. */
object PreviewSceneBuilder {
    fun build(input: PreviewSceneInput): PreviewScene {
        val plan = input.plan
        val psi0 = SiteFrame.psi0(plan.plot)
        val box = PreviewFit.box(plan, input.catalog, psi0)
        val soilRing = soilPolygon(plan, box, psi0)
        val edging = edgingBoards(soilRing)
        val rows = if (plan.plot.hasBoundary) tilledRows(plan.plot.vertices, psi0) else emptyList()
        val items = itemsOf(input, soilRing)
        val soilBed = PolygonMeshBuilder.prism(soilRing, 0.0, PreviewConfig.SOIL_TOP_M)
        val slab = input.ground as? Slab
        return PreviewScene(
            lawn = if (slab != null) slabTop(slab, psi0) else lawn(box, psi0, input.solidLawn, lawnRadius(box, input)),
            soil = if (slab != null) MeshData.concat(listOf(soilBed, slabSides(slab, psi0))) else soilBed,
            edging = edging,
            edgingMesh = BoxMeshBuilder.merged(edging),
            rows = rows,
            rowsMesh = rowsMesh(rows, psi0),
            ring = selectionRing(input),
            outline = selectionOutline(input),
            outsideOutlines = warningOutlines(input) { it is ItemStatus.Outside },
            cautionOutlines = warningOutlines(input) { it is ItemStatus.Overlap || it is ItemStatus.TooClose },
            contactShadows = contactShadows(input, items),
            markers = markers(plan),
            pins = pins(plan),
            candidate =
                input.candidate?.let {
                    OverlayMeshBuilder.polyline(it, true, PreviewConfig.CANDIDATE_RIBBON_M, PreviewConfig.SOIL_TOP_M + PreviewConfig.OUTLINE_LIFT_M)
                },
            items = items,
            labels = labels(input, soilRing),
            lawnBounds = if (slab != null) slabBounds(slab, psi0) else lawnBounds(box, psi0, lawnRadius(box, input)),
        )
    }

    /** The slab's corners in plan meters, in the site frame's order (minX, minZ), (maxX, minZ), (maxX, maxZ), (minX, maxZ). */
    private fun slabCorners(slab: Slab, psi0Deg: Double): List<Vec2> {
        val b = slab.box
        return listOf(Vec2(b.minX, b.minZ), Vec2(b.maxX, b.minZ), Vec2(b.maxX, b.maxZ), Vec2(b.minX, b.maxZ)).map { SiteFrame.toPlan(it, psi0Deg) }
    }

    /** The slab's top, level with the lawn; u 0 everywhere, so the lawn's fade never shows on it. */
    private fun slabTop(slab: Slab, psi0Deg: Double): MeshData {
        val writer = MeshWriter(QUAD, 2)
        face(writer, slabCorners(slab, psi0Deg).map { Vec3(it.x, 0.0, it.z) }, Vec3.UP)
        return writer.build()
    }

    /** The slab's four sides and underside, [Slab.depthM] deep. */
    private fun slabSides(slab: Slab, psi0Deg: Double): MeshData {
        val corners = slabCorners(slab, psi0Deg)
        val center = SiteFrame.toPlan(slab.box.center, psi0Deg)
        val top = corners.map { Vec3(it.x, 0.0, it.z) }
        val bottom = corners.map { Vec3(it.x, -slab.depthM, it.z) }
        val writer = MeshWriter(QUAD * (QUAD + 1), 2 * (QUAD + 1))
        for (i in corners.indices) {
            val j = (i + 1) % corners.size
            val out = (corners[i] + corners[j]) * HALF - center
            val length = out.length()
            face(writer, listOf(top[i], top[j], bottom[j], bottom[i]), Vec3(out.x / length, 0.0, out.z / length))
        }
        face(writer, bottom, Vec3(0.0, -1.0, 0.0))
        return writer.build()
    }

    /** The slab's square in plan meters, around its turned rectangle: the ground's collider covers it. */
    private fun slabBounds(slab: Slab, psi0Deg: Double): Bounds {
        val corners = slabCorners(slab, psi0Deg)
        return Bounds(corners.minOf { it.x }, corners.minOf { it.z }, corners.maxOf { it.x }, corners.maxOf { it.z })
    }

    /** A flat quad, its [corners] in order around it, wound so its front faces [normal]. */
    private fun face(writer: MeshWriter, corners: List<Vec3>, normal: Vec3) {
        val wound = (corners[1] - corners[0]) cross (corners[2] - corners[0])
        val ordered = if ((wound dot normal) >= 0.0) corners else corners.reversed()
        val index = ordered.map { writer.vertex(it.x, it.y, it.z, normal.x, normal.y, normal.z, 0.0, HALF) }
        writer.triangle(index[0], index[1], index[2])
        writer.triangle(index[0], index[2], index[3])
    }

    /** The boundary, or with none the fit box's rectangle grown by 1 m, in plan meters and positive orientation. */
    fun soilPolygon(plan: Plan, box: FitBox, psi0Deg: Double): List<Vec2> {
        if (plan.plot.hasBoundary) return PolygonOps.normalize(plan.plot.vertices)
        val grow = PreviewConfig.SOIL_GROW_M
        val corners =
            listOf(
                Vec2(box.minX - grow, box.minZ - grow),
                Vec2(box.maxX + grow, box.minZ - grow),
                Vec2(box.maxX + grow, box.maxZ + grow),
                Vec2(box.minX - grow, box.maxZ + grow),
            )
        return PolygonOps.normalize(corners.map { SiteFrame.toPlan(it, psi0Deg) })
    }

    /** One board per edge, centered on it and 0.06 m longer at each end. */
    fun edgingBoards(ring: List<Vec2>): List<OrientedBox> =
        ring.indices.mapNotNull { i ->
            val a = ring[i]
            val b = ring.edgeEnd(i)
            val length = a.distanceTo(b)
            if (length == 0.0) return@mapNotNull null
            val mid = (a + b) * HALF
            OrientedBox(
                sizeX = length + 2 * PreviewConfig.EDGING_OVERHANG_M,
                sizeY = PreviewConfig.EDGING_H_M,
                sizeZ = PreviewConfig.EDGING_W_M,
                x = mid.x,
                y = PreviewConfig.EDGING_H_M / 2,
                z = mid.z,
                yawDeg = Math.toDegrees(atan2(b.z - a.z, b.x - a.x)),
            )
        }

    /**
     * Rows parallel to site X every `ROW_STEP_M` from `ROW_START_M` inside the boundary's lowest site Z, clipped to the
     * boundary inset by `ROW_INSET_M`: the parts of each line inside the polygon and at least that far from every edge.
     */
    fun tilledRows(boundary: List<Vec2>, psi0Deg: Double): List<RowStrip> {
        val site = boundary.map { SiteFrame.toSite(it, psi0Deg) }
        val zMin = site.minOf { it.z }
        val zMax = site.maxOf { it.z }
        val rows = ArrayList<RowStrip>()
        var z = zMin + PreviewConfig.ROW_START_M
        while (z <= zMax) {
            for ((x0, x1) in insetIntervals(site, z, PreviewConfig.ROW_INSET_M + PreviewConfig.ROW_EDGE_TOL_M)) {
                if (x1 - x0 >= PreviewConfig.ROW_MIN_M) rows += RowStrip(z, x0, x1)
            }
            z += PreviewConfig.ROW_STEP_M
        }
        return rows
    }

    /** The intervals of the line at [z] inside [ring] that stay at least [inset] from every edge. */
    private fun insetIntervals(ring: List<Vec2>, z: Double, inset: Double): List<Pair<Double, Double>> {
        var kept = insideIntervals(ring, z)
        for (i in ring.indices) {
            val near = nearEdge(ring[i], ring.edgeEnd(i), z, inset) ?: continue
            kept = kept.flatMap { (x0, x1) -> subtract(x0, x1, near.first, near.second) }
        }
        return kept
    }

    /** Scanline crossings of the line at [z], paired. */
    private fun insideIntervals(ring: List<Vec2>, z: Double): List<Pair<Double, Double>> {
        val xs = ArrayList<Double>()
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring.edgeEnd(i)
            if ((a.z <= z && b.z > z) || (b.z <= z && a.z > z)) xs += a.x + (z - a.z) / (b.z - a.z) * (b.x - a.x)
        }
        xs.sort()
        return (0 until xs.size / 2).map { xs[2 * it] to xs[2 * it + 1] }
    }

    /**
     * Where the line at [z] comes closer than [r] to segment AB: the union of the two end discs and the band along the
     * segment. The distance is convex along the line, so the union is one interval.
     */
    private fun nearEdge(a: Vec2, b: Vec2, z: Double, r: Double): Pair<Double, Double>? {
        val parts = listOfNotNull(discSpan(a, z, r), discSpan(b, z, r), bandSpan(a, b, z, r))
        if (parts.isEmpty()) return null
        return parts.minOf { it.first } to parts.maxOf { it.second }
    }

    private fun discSpan(center: Vec2, z: Double, r: Double): Pair<Double, Double>? {
        val dz = z - center.z
        if (dz * dz >= r * r) return null
        val half = kotlin.math.sqrt(r * r - dz * dz)
        return center.x - half to center.x + half
    }

    /** Points (x, z) with 0 ≤ t ≤ L along AB and |s| < r across it, each constraint linear in x. */
    private fun bandSpan(a: Vec2, b: Vec2, z: Double, r: Double): Pair<Double, Double>? {
        val length = a.distanceTo(b)
        if (length == 0.0) return null
        val d = (b - a) * (1 / length)
        val n = Vec2(-d.z, d.x)
        var lo = Double.NEGATIVE_INFINITY
        var hi = Double.POSITIVE_INFINITY
        // t(x) = (x − a.x)·d.x + (z − a.z)·d.z, needed in [0, L]; s(x) likewise along n, needed in (−r, r).
        fun clamp(coef: Double, offset: Double, min: Double, max: Double): Boolean {
            if (coef == 0.0) return offset in min..max
            val x0 = (min - offset) / coef + a.x
            val x1 = (max - offset) / coef + a.x
            lo = max(lo, minOf(x0, x1))
            hi = minOf(hi, maxOf(x0, x1))
            return true
        }
        if (!clamp(d.x, (z - a.z) * d.z, 0.0, length)) return null
        if (!clamp(n.x, (z - a.z) * n.z, -r, r)) return null
        return if (lo < hi) lo to hi else null
    }

    private fun subtract(x0: Double, x1: Double, c0: Double, c1: Double): List<Pair<Double, Double>> {
        if (c1 <= x0 || c0 >= x1) return listOf(x0 to x1)
        return listOfNotNull((x0 to c0).takeIf { c0 > x0 }, (c1 to x1).takeIf { c1 < x1 })
    }

    private fun rowsMesh(rows: List<RowStrip>, psi0Deg: Double): MeshData? {
        if (rows.isEmpty()) return null
        val y = PreviewConfig.SOIL_TOP_M + PreviewConfig.ROW_H_M / 2
        val boxes =
            rows.map { row ->
                val mid = SiteFrame.toPlan(Vec2((row.x0 + row.x1) / 2, row.z), psi0Deg)
                // Site +X lies at ψ0 on the plan, so a box turned by ψ0 runs along the site frame's X.
                OrientedBox(row.length, PreviewConfig.ROW_H_M, PreviewConfig.ROW_W_M, mid.x, y, mid.z, psi0Deg)
            }
        return BoxMeshBuilder.merged(boxes)
    }

    /** 0.6 × the fit box's diagonal (UI-11), or the input's factor, within [PreviewSceneInput.maxLawnRadiusM]. */
    private fun lawnRadius(box: FitBox, input: PreviewSceneInput): Double =
        minOf(input.lawnRadiusFactor * hypot(box.width, box.depth), input.maxLawnRadiusM)

    private fun lawnBounds(box: FitBox, psi0Deg: Double, radius: Double): Bounds {
        val center = SiteFrame.toPlan(box.center, psi0Deg)
        return Bounds(center.x - radius, center.z - radius, center.x + radius, center.z + radius)
    }

    /** A 48-segment disc on the fit box; u runs 0 at the center to 1 at the rim. */
    private fun lawn(box: FitBox, psi0Deg: Double, solid: Boolean, radius: Double): MeshData {
        val center = SiteFrame.toPlan(box.center, psi0Deg)
        val segments = PreviewConfig.LAWN_SEGMENTS
        val inner = if (solid) 1.0 else 1.0 - PreviewConfig.LAWN_FADE
        val writer = MeshWriter(1 + 2 * segments, segments * 3)
        val hub = writer.vertex(center.x, 0.0, center.z, 0.0, 1.0, 0.0, 0.0, HALF)
        val firstInner = hub + 1
        for (i in 0 until segments) {
            val angle = 2 * PI * i / segments
            writer.vertex(center.x + radius * inner * cos(angle), 0.0, center.z + radius * inner * sin(angle), 0.0, 1.0, 0.0, inner, HALF)
        }
        for (i in 0 until segments) writer.triangle(hub, firstInner + (i + 1) % segments, firstInner + i)
        if (!solid) {
            val firstOuter = firstInner + segments
            for (i in 0 until segments) {
                val angle = 2 * PI * i / segments
                writer.vertex(center.x + radius * cos(angle), 0.0, center.z + radius * sin(angle), 0.0, 1.0, 0.0, 1.0, HALF)
            }
            for (i in 0 until segments) {
                val next = (i + 1) % segments
                writer.triangle(firstInner + i, firstInner + next, firstOuter + next)
                writer.triangle(firstInner + i, firstOuter + next, firstOuter + i)
            }
        }
        return writer.build()
    }

    /** The items' split, without the meshes: which show their models, and their bases on the soil or the lawn. */
    fun itemsOf(input: PreviewSceneInput): List<PreviewItem> {
        val psi0 = SiteFrame.psi0(input.plan.plot)
        return itemsOf(input, soilPolygon(input.plan, PreviewFit.box(input.plan, input.catalog, psi0), psi0))
    }

    /** Models in placement order while their triangles fit the budget; once one doesn't, PH boxes for the rest. */
    private fun itemsOf(input: PreviewSceneInput, soil: List<Vec2>): List<PreviewItem> {
        val soilPolygon = Polygon(soil)
        var used = 0
        var full = false
        return input.plan.items.mapNotNull { item ->
            if (input.catalog[item.typeId] == null) return@mapNotNull null
            val triangles = input.trianglesOf(item.typeId)
            val model = !full && triangles != null && used + triangles <= input.triangleBudget
            if (model) used += triangles!! else if (triangles != null) full = true
            val ground = if (soilPolygon.contains(item.position)) PreviewConfig.SOIL_TOP_M else 0.0
            PreviewItem(item.uid, item.typeId, model, ground + input.rules.baseM(item))
        }
    }

    private fun selectionRing(input: PreviewSceneInput): MeshData? {
        val item = input.selectedUid?.let(input.plan::item) ?: return null
        val type = input.catalog[item.typeId] ?: return null
        val outer = max(type.footprintW, type.footprintD) * OverlayConfig.RING_RADIUS_SCALE + OverlayConfig.RING_RADIUS_PAD_M
        return OverlayMeshBuilder.ring(item.x, item.z, outer, outer * OverlayConfig.RING_INNER_RATIO, OverlayConfig.RING_SEGMENTS, liftedSoil())
    }

    private fun selectionOutline(input: PreviewSceneInput): MeshData? {
        val item = input.selectedUid?.let(input.plan::item) ?: return null
        val type = input.catalog[item.typeId] ?: return null
        return OverlayMeshBuilder.outline(item.footprint(type), PreviewConfig.OUTLINE_W_M, liftedSoil())
    }

    private fun warningOutlines(input: PreviewSceneInput, wanted: (ItemStatus) -> Boolean): MeshData? {
        val footprints =
            input.plan.items.mapNotNull { item ->
                val type = input.catalog[item.typeId] ?: return@mapNotNull null
                if (wanted(input.rules.status(item.uid))) item.footprint(type) else null
            }
        return if (footprints.isEmpty()) null else OverlayMeshBuilder.outlines(footprints, PreviewConfig.OUTLINE_W_M, liftedSoil())
    }

    private fun contactShadows(input: PreviewSceneInput, items: List<PreviewItem>): MeshData? {
        val footprints =
            items.mapNotNull { shown ->
                val item = input.plan.item(shown.uid) ?: return@mapNotNull null
                val type = input.catalog[item.typeId] ?: return@mapNotNull null
                item.footprint(type).grown(ShadowConfig.CONTACT_GROW_M)
            }
        return if (footprints.isEmpty()) null else OverlayMeshBuilder.footprints(footprints, liftedSoil())
    }

    /** A cyan disc on the ground with a pole for each marker. */
    private fun markers(plan: Plan): MeshData? {
        val markers = plan.site.markers
        if (markers.isEmpty()) return null
        val poleH = PreviewConfig.POLE_H_M
        val discs = markers.map { OverlayMeshBuilder.disc(Vec2(it.x, it.z), PreviewConfig.MARKER_DISC_R_M, OverlayConfig.MARKER_DISC_SEGMENTS, liftedSoil()) }
        val poles =
            BoxMeshBuilder.merged(
                markers.map { OrientedBox(PreviewConfig.MARKER_POLE_W_M, poleH, PreviewConfig.MARKER_POLE_W_M, it.x, poleH / 2, it.z) },
            )
        return MeshData.concat(discs + poles)
    }

    private fun pins(plan: Plan): Map<PinKind, MeshData> =
        plan.pins.groupBy { it.kind }.mapValues { (_, pins) ->
            OverlayMeshBuilder.pins(pins.map { it.position }, PreviewConfig.PIN_POLE_W_M, PreviewConfig.POLE_H_M, PreviewConfig.PIN_BALL_M)
        }

    private fun labels(input: PreviewSceneInput, soil: List<Vec2>): List<PreviewLabel> {
        val plan = input.plan
        val labels = ArrayList<PreviewLabel>()
        if (plan.plot.hasBoundary) {
            for (i in soil.indices) {
                val a = soil[i]
                val b = soil.edgeEnd(i)
                val length = a.distanceTo(b)
                if (length == 0.0) continue
                // The ring is positive, so (dz, −dx) points outside.
                val out = Vec2((b.z - a.z) / length, -(b.x - a.x) / length) * PreviewConfig.EDGE_LABEL_OUT_M
                val at = (a + b) * HALF + out
                labels += PreviewLabel(Units.length(length, plan.units), at.x, PreviewConfig.EDGE_LABEL_UP_M, at.z, PreviewConfig.EDGE_LABEL_DP)
            }
        }
        val top = PreviewConfig.POLE_H_M + PreviewConfig.MARK_LABEL_UP_M
        for (marker in plan.site.markers) {
            labels += PreviewLabel("${marker.id.name}$JOIN${marker.label}", marker.x, top, marker.z, PreviewConfig.MARK_LABEL_DP)
        }
        for (pin in plan.pins) labels += PreviewLabel(pin.label, pin.x, top, pin.z, PreviewConfig.MARK_LABEL_DP)
        val selected = input.selectedUid?.let(plan::item)
        val type = selected?.let { input.catalog[it.typeId] }
        if (selected != null && type != null) {
            val size = "${Units.lengthBare(type.footprintW, plan.units)} × ${Units.length(type.footprintD, plan.units)}"
            val ground = if (Polygon(soil).contains(selected.position)) PreviewConfig.SOIL_TOP_M else 0.0
            val y = ground + input.rules.baseM(selected) + type.heightM + PreviewConfig.ITEM_LABEL_UP_M
            labels += PreviewLabel("${type.name}$JOIN$size", selected.x, y, selected.z, PreviewConfig.ITEM_LABEL_DP)
        }
        return labels
    }

    private fun liftedSoil(): Double = PreviewConfig.SOIL_TOP_M + PreviewConfig.OUTLINE_LIFT_M

    private const val HALF = 0.5
    private const val QUAD = 4
    private const val JOIN = " · "
}
