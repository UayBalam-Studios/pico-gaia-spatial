package com.uaybalam.gaia.domain

import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.PreviewClip
import com.uaybalam.gaia.config.PreviewMode
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.MapConfig
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.FreeSpot
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.map.MapLayout
import com.uaybalam.gaia.core.map.MapTarget
import com.uaybalam.gaia.core.map.MapTransform
import com.uaybalam.gaia.core.plan.MapView
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.preview.DioramaSeat
import com.uaybalam.gaia.core.preview.DioramaTransform
import com.uaybalam.gaia.core.preview.PreviewCamera
import com.uaybalam.gaia.core.preview.PreviewFit
import com.uaybalam.gaia.core.preview.PreviewHit
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

/** What a main-area tap landed on (`view_tap target`). Pins and markers count as ground. */
enum class ViewTarget(val evt: String) { ITEM("item"), GROUND("ground"), NONE("none") }

/**
 * PlannerWindow's main area (FR-43, FR-32, FR-40, D-48): the plan's saved view, or a drag's live one while it turns, tilts or
 * pans; the toolbar's changes, which settle into the plan (not an undo step) and log `view_changed`; focus on an item selected in
 * the 3D preview or from a Summary row; taps and drags turned into editor intents; and the Add pane's arming and "+". Both main
 * areas, the window's panes and DBG go through here. Main thread.
 */
class IndoorView(
    private val plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val catalogs: CatalogSource,
    private val display: IndoorDisplay,
    private val areaWidthDp: Double,
    private val areaHeightDp: Double,
    private val showItemPane: () -> Unit,
    scope: CoroutineScope,
) {
    private val live = MutableStateFlow<MapView?>(null)
    private val _dragging = MutableStateFlow(false)
    private val _refused = MutableStateFlow<Rejection?>(null)
    private var draggingItem = false

    /** What the main area shows: a drag's view while one runs, else the plan's. */
    val view: StateFlow<MapView> =
        combine(plans.state, live) { state, drag -> drag ?: state.plan.map }
            .stateIn(scope, SharingStarted.Eagerly, plans.state.value.plan.map)

    /** True while a drag turns, tilts or pans the view: the preview follows it without animating. */
    val dragging: StateFlow<Boolean> = _dragging.asStateFlow()

    /** A window edit the plan refused, to say why (F13): the 200-item limit. */
    val refused: StateFlow<Rejection?> = _refused.asStateFlow()

    /** The same as [view], read straight from the session, so a change is seen before the flow catches up. */
    val shown: MapView
        get() = live.value ?: plans.state.value.plan.map

    private val catalog: Catalog?
        get() = (catalogs.state.value as? CatalogState.Ready)?.catalog

    private val plan: Plan
        get() = plans.state.value.plan

    private val mode: PreviewMode
        get() = display.mode.value

    /** True while the diorama shows through a portal (`PREVIEW_CLIP`). */
    private val portal: Boolean
        get() = display.clip.value == PreviewClip.PORTAL

    /** The lawn's radius over the fit box's diagonal: UI-11's, or to the horizon through a portal. */
    fun lawnRadiusFactor(): Double = if (portal) PreviewConfig.PORTAL_LAWN_RADIUS_FACTOR else PreviewConfig.LAWN_RADIUS_FACTOR

    init {
        // A newly opened plan, or the other main area, reports the view it shows.
        scope.launch {
            combine(plans.state.map { it.plan.id to it.ready }.distinctUntilChanged(), display.mode) { opened, _ -> opened }
                .collect { (id, ready) ->
                    // After the change that opened the plan has logged its own lines.
                    yield()
                    if (ready && id.isNotEmpty()) report()
                }
        }
    }

    fun zoom(delta: Int) {
        val current = materialized()
        val max = if (mode == PreviewMode.SPATIAL_VIEW) PreviewConfig.MAX_ZOOM else MapConfig.MAX_ZOOM
        settle(current.copy(zoomLevel = (current.zoomLevel + delta).coerceIn(0, max)))
    }

    fun zoomTo(level: Int) = zoom(level - shown.zoomLevel)

    /** Turn the view left (−1) or right (+1); the 2D map doesn't turn. */
    fun turn(direction: Int) {
        if (mode != PreviewMode.SPATIAL_VIEW) {
            GaiaLog.evt("intent_ignored", "reason" to "map_view")
            return
        }
        val current = materialized()
        settle(current.copy(azimuthDeg = PreviewCamera.turned(current.azimuthDeg, direction)))
    }

    /** Reset view, or the 2D map's Fit: the whole plan at zoom 0. */
    fun reset() {
        val current = shown
        val fitted =
            if (mode == PreviewMode.SPATIAL_VIEW) {
                PreviewHit.resetView(plan, catalog, current.northUp)
            } else {
                val center = mapTransform(MapView(northUp = current.northUp)).center
                current.copy(zoomLevel = 0, centerX = center.x, centerZ = center.z)
            }
        settle(fitted)
    }

    /** The compass's pinch (north up the screen), or the 2D map's North up on and off. Only with north known. */
    fun north() {
        val bearing = plan.plot.northBearingDeg ?: return
        val current = materialized()
        if (mode == PreviewMode.SPATIAL_VIEW) {
            val north = SiteFrame.toSite(North.direction(bearing), SiteFrame.psi0(plan.plot))
            settle(current.copy(azimuthDeg = PreviewCamera.northUpAzimuth(north)))
        } else {
            settle(current.copy(northUp = !current.northUp))
        }
    }

    /**
     * Selecting an item in the preview or from a Summary row focuses the preview on it (D-48): the target moves there and the zoom
     * rises to at least `FOCUS_ZOOM`. A placement's selection doesn't, so "+" keeps searching around the same target (FR-40).
     * With the garden in its own volume the window shows no preview, so its saved view stays.
     */
    fun focus(uid: String) {
        if (mode != PreviewMode.SPATIAL_VIEW || display.inVolume.value) return
        val item = plan.item(uid) ?: return
        val current = materialized()
        settle(current.copy(centerX = item.x, centerZ = item.z, zoomLevel = max(current.zoomLevel, PreviewConfig.FOCUS_ZOOM)))
    }

    /** A Summary or warnings row: selects the item here and in the garden, which read the same session, and focuses it. */
    fun select(uid: String) {
        coordinator.edit(EditorIntent.Select(uid), canEdit = true, user = null)
        if (plans.state.value.editor.selectedUid == uid) focus(uid)
    }

    /** The Add pane's card body: arms [typeId] for the main area, or disarms it on a second pinch (FR-40). */
    fun arm(typeId: String) {
        coordinator.edit(EditorIntent.Arm(typeId), canEdit = true, user = null)
    }

    fun setKeepPlacing(on: Boolean) {
        coordinator.edit(EditorIntent.SetKeepPlacing(on), canEdit = true, user = null)
    }

    /** The Add pane's Cancel, or Esc: disarms, or deselects (§5.5). */
    fun cancel() {
        coordinator.edit(EditorIntent.Cancel, canEdit = true, user = null)
    }

    /**
     * The Add pane's "+" (FR-40): [typeId] at the free grid spot nearest the view's snapped target, facing the site frame, or at
     * the target itself when the search finds none (`source=center` either way).
     */
    fun placeCenter(typeId: String) {
        val catalog = catalog ?: return
        val type = catalog[typeId] ?: return
        val state = plans.state.value
        val psi0 = SiteFrame.psi0(state.plan.plot)
        val c0 = Snap.point(target(), state.snap, psi0)
        val spot = FreeSpot.find(state.plan, catalog, type, Angles.normalize(psi0), c0, state.snap.stepM) ?: c0
        edit(EditorIntent.PlaceAt(typeId, spot, PlaceSource.CENTER))
    }

    /** The Item pane's EDIT buttons and the window's shortcuts: rotate, duplicate and delete the selected item. */
    fun edit(intent: EditorIntent) {
        val outcome = coordinator.edit(intent, canEdit = true, user = null)
        if (outcome.rejection == Rejection.MAX_ITEMS) _refused.value = Rejection.MAX_ITEMS
    }

    fun onRefusedShown() {
        _refused.value = null
    }

    /**
     * A drag on the main area starts. On the selected item it moves the item (FR-40); elsewhere it turns and tilts the
     * preview or pans the map.
     */
    fun dragStart(onItem: String?) {
        val selected = plans.state.value.editor.selectedUid
        draggingItem = onItem != null && onItem == selected
        if (draggingItem) {
            coordinator.edit(EditorIntent.DragStart(onItem!!), canEdit = true, user = null)
        } else {
            live.value = materialized()
            _dragging.value = true
        }
    }

    /** [dxDp] and [dyDp] are this step of the drag on the window, y down. */
    fun dragBy(dxDp: Double, dyDp: Double) {
        if (draggingItem) {
            val d = planDelta(dxDp, dyDp)
            coordinator.edit(EditorIntent.DragBy(d.x, d.z), canEdit = true, user = null)
            return
        }
        val current = live.value ?: return
        live.value =
            if (mode == PreviewMode.SPATIAL_VIEW) {
                val (azimuth, elevation) = PreviewCamera.dragged(current.azimuthDeg, current.elevationDeg, dxDp, dyDp)
                current.copy(azimuthDeg = azimuth, elevationDeg = elevation)
            } else {
                // The map moves with the hand, so its center moves the other way; the layout clamps it inside the plan.
                val t = mapTransform(current)
                val moved = t.center + AlignMath.rotate(-t.phiDeg, Vec2(-dxDp / t.scale, -dyDp / t.scale))
                val clamped = mapTransform(current.copy(centerX = moved.x, centerZ = moved.z)).center
                current.copy(centerX = clamped.x, centerZ = clamped.z)
            }
    }

    fun dragEnd(cancelled: Boolean = false) {
        if (draggingItem) {
            draggingItem = false
            coordinator.edit(if (cancelled) EditorIntent.Cancel else EditorIntent.DragEnd, canEdit = true, user = null)
            return
        }
        val ended = live.value
        live.value = null
        _dragging.value = false
        if (ended != null && !cancelled) settle(ended)
    }

    /**
     * A tap at plan point [p] on [target] (FR-40, `view_tap`): an item selects; the ground places the armed item, takes the moving
     * one there, or deselects. While placing or moving, a tap on an item means the ground under it (SP-06), placed the indoor way.
     * [source] names where it came from when that isn't the window (`source=volume`).
     */
    fun tap(p: Vec2, target: ViewTarget, uid: String?, source: String? = null) {
        val fields = listOfNotNull("x" to p.x, "z" to p.z, "target" to target.evt, "uid" to uid, source?.let { "source" to it })
        GaiaLog.evt("view_tap", *fields.toTypedArray())
        if (target == ViewTarget.ITEM && uid != null && plans.state.value.editor.mode == EditorMode.Idle) {
            showItemPane()
            edit(EditorIntent.ItemTap(uid, p))
            if (plans.state.value.editor.selectedUid == uid) focus(uid)
        } else {
            edit(EditorIntent.MapTap(p))
        }
    }

    /** A tap on the 2D map at [canvas] dp, through FR-32's hit test. */
    fun mapTap(canvas: Vec2) {
        val (point, uid) = mapHit(canvas)
        tap(point, if (uid != null) ViewTarget.ITEM else ViewTarget.GROUND, uid)
    }

    /** A drag on the 2D map starting at [canvas] dp. */
    fun mapDragStart(canvas: Vec2) = dragStart(mapHit(canvas).second)

    private fun mapHit(canvas: Vec2): Pair<Vec2, String?> {
        val (point, target) = MapLayout.hit(mapTransform(shown), plan, catalog, canvas)
        return point to (target as? MapTarget.Item)?.uid
    }

    /** A pinch that landed on nothing the preview knows (`view_tap target=none`): it changes nothing. */
    fun tapNone(source: String? = null) {
        val fields = listOfNotNull("target" to ViewTarget.NONE.evt, source?.let { "source" to it })
        GaiaLog.evt("view_tap", *fields.toTypedArray())
    }

    /** DBG `view_tap "x z"`: a tap at that plan point through the shown main area's hit path. */
    fun tapAt(p: Vec2) {
        if (mode == PreviewMode.MAP_2D) {
            mapTap(mapTransform(shown).toCanvas(p))
        } else {
            // The pinch's hit lands on the soil's top; the item under it is the one whose footprint holds it.
            val t = diorama(shown)
            val point = t.viewToPlan(t.planToView(p, PreviewConfig.SOIL_TOP_M))
            val uid = plan.items.lastOrNull { item -> catalog?.get(item.typeId)?.let(item::footprint)?.contains(point) == true }?.uid
            tap(point, if (uid != null) ViewTarget.ITEM else ViewTarget.GROUND, uid)
        }
    }

    /** The nudge pad, relative to the view (FR-40). */
    fun nudge(dir: NudgeDir) = edit(EditorIntent.NudgeBy(dir, forwardHeadingDeg()))

    /** The Garden volume's forward for the nudge pad while the garden is in its own volume; set by [VolumeView]. */
    var volumeForwardDeg: (() -> Double)? = null

    /** ↑'s heading on the plan: the Garden volume's viewer's forward, the preview's forward on the ground, or up the map. */
    fun forwardHeadingDeg(): Double {
        val volume = volumeForwardDeg
        if (display.inVolume.value && volume != null) return volume()
        return if (mode == PreviewMode.SPATIAL_VIEW) {
            PreviewCamera.forwardHeadingDeg(shown.azimuthDeg, SiteFrame.psi0(plan.plot))
        } else {
            MapLayout.upHeadingDeg(mapTransform(shown).phiDeg)
        }
    }

    /**
     * The Garden volume turns the plan: its saved azimuth, the one the window's preview turns too, settled like the toolbar's
     * changes (`view_changed mode=volume azimuth viewer`). A plan never viewed has its target spelled out first, so the window's
     * preview still shows what it showed.
     */
    fun setAzimuth(azimuthDeg: Double, viewerYawDeg: Double) {
        val next = materialized().copy(azimuthDeg = Angles.normalize(azimuthDeg))
        coordinator.apply(PlanAction.SetMap(next))
        GaiaLog.evt("view_changed", "mode" to "volume", "azimuth" to next.azimuthDeg, "viewer" to viewerYawDeg)
    }

    /** The view's target in plan meters: the saved one, or the fit's center for a plan never viewed. */
    fun target(current: MapView = shown): Vec2 =
        if (mode == PreviewMode.SPATIAL_VIEW) {
            val psi0 = SiteFrame.psi0(plan.plot)
            PreviewHit.targetOf(plan, current, PreviewFit.box(plan, catalog, psi0), psi0)
        } else {
            mapTransform(current).center
        }

    /** The 2D map's transform for [view] in the main area. */
    fun mapTransform(view: MapView): MapTransform = MapLayout.plan(plan, catalog, areaWidthDp, areaHeightDp, view)

    /**
     * The preview's transform for [view] in the main area; [zoom] falls between levels while a change animates, and
     * [surfaceZ] is the window's surface in the SpatialView's space, when the view has measured it. Through a portal the
     * diorama sits behind the surface with no depth limit; otherwise in front of it, within `PREVIEW_DEPTH_M`.
     */
    fun diorama(view: MapView, zoom: Double = view.zoomLevel.toDouble(), surfaceZ: Double? = null): DioramaTransform {
        val depth = if (portal) NO_DEPTH_LIMIT else display.depthM.value
        val seat = if (portal) DioramaSeat.BEHIND else DioramaSeat.IN_FRONT
        return PreviewHit.transform(plan, catalog, view, areaWidthDp, areaHeightDp, PlatformConfig.WINDOW_DP_PER_M, depth, zoom, surfaceZ, seat)
    }

    /**
     * The lawn's largest radius in plan meters: without a portal, what stays inside the main area at the fit, since a SpatialView
     * doesn't clip its 3D content to its bounds (Phase 6); through one, no limit.
     */
    fun maxLawnRadiusM(): Double {
        if (portal) return Double.POSITIVE_INFINITY
        val fitScale = diorama(shown.copy(zoomLevel = 0)).scale * PlatformConfig.WINDOW_DP_PER_M
        return (areaWidthDp / 2 - PreviewConfig.PAD_DP) / fitScale
    }

    /** A drag step on the window as a move on the plan: along the ground under the view, or across the map. */
    private fun planDelta(dxDp: Double, dyDp: Double): Vec2 {
        val current = shown
        if (mode == PreviewMode.MAP_2D) {
            val t = mapTransform(current)
            return AlignMath.rotate(-t.phiDeg, Vec2(dxDp / t.scale, dyDp / t.scale))
        }
        // Across the screen is along r; up the screen is along the ground away from the viewer, stretched by 1 / sin ε.
        val t = diorama(current)
        val dpPerPlanMeter = t.scale * PlatformConfig.WINDOW_DP_PER_M
        val r = t.basis.r
        val away = Vec3(-t.basis.c.x, 0.0, -t.basis.c.z).normalized()
        val stretch = 1.0 / sin(Math.toRadians(current.elevationDeg))
        val site = (r * dxDp + away * (-dyDp * stretch)) * (1.0 / dpPerPlanMeter)
        return AlignMath.rotate(SiteFrame.psi0(plan.plot), Vec2(site.x, site.z))
    }

    /** The view with its target spelled out, so a change to a plan never viewed starts from what it shows. */
    private fun materialized(): MapView {
        val current = shown
        if (!current.isUnset) return current
        val center = target(current)
        return current.copy(centerX = center.x, centerZ = center.z)
    }

    private fun settle(next: MapView) {
        coordinator.apply(PlanAction.SetMap(next))
        report(next)
    }

    /** `view_changed mode azimuth elevation zoom tx tz`: the map reports φ as its azimuth and 90 as its elevation. */
    private fun report(current: MapView = shown) {
        val center = target(current)
        if (mode == PreviewMode.SPATIAL_VIEW) {
            GaiaLog.evt(
                "view_changed",
                "mode" to "preview",
                "azimuth" to current.azimuthDeg,
                "elevation" to current.elevationDeg,
                "zoom" to current.zoomLevel,
                "tx" to center.x,
                "tz" to center.z,
            )
        } else {
            GaiaLog.evt(
                "view_changed",
                "mode" to "map",
                "azimuth" to mapTransform(current).phiDeg,
                "elevation" to MAP_ELEVATION_DEG,
                "zoom" to current.zoomLevel,
                "tx" to center.x,
                "tz" to center.z,
            )
        }
    }

    private companion object {
        const val MAP_ELEVATION_DEG = 90.0
        const val NO_DEPTH_LIMIT = 0.0
    }
}
