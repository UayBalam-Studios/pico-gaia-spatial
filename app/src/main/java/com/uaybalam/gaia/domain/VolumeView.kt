package com.uaybalam.gaia.domain

import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.VolumeConfig
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.preview.PreviewCamera
import com.uaybalam.gaia.core.preview.VolumeDiorama
import com.uaybalam.gaia.core.preview.VolumeLayout
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The Garden volume's view and pinches (after Phase 8): the plan's saved azimuth, which the window's 3D preview shares; the
 * side the viewer stands on, from the platform's viewpoint; and the volume's taps and drags, turned into the window's editor
 * intents through [IndoorView]. A drag that starts on the selected item moves it, as one undo step; any other drag turns the
 * plan. Logs `view_changed mode=volume`, `view_tap … source=volume` and `volume_viewpoint side yaw`. Main thread.
 */
class VolumeView(
    private val plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val catalogs: CatalogSource,
    private val indoor: IndoorView,
    scope: CoroutineScope,
) {
    private val live = MutableStateFlow<Double?>(null)
    private val _dragging = MutableStateFlow(false)
    private val _viewerYaw = MutableStateFlow(0.0)
    private var draggingItem = false
    private var viewpointSeen = false

    /** The azimuth shown: a drag's while one turns the plan, else the plan's. */
    val azimuthDeg: StateFlow<Double> =
        combine(plans.state.map { it.plan.map.azimuthDeg }, live) { saved, drag -> drag ?: saved }
            .stateIn(scope, SharingStarted.Eagerly, plans.state.value.plan.map.azimuthDeg)

    /** True while a drag turns the plan: the volume follows it without animating. */
    val dragging: StateFlow<Boolean> = _dragging.asStateFlow()

    /** The viewer's side as a yaw: 0 the volume's front (+Z), 90 its right (+X). */
    val viewerYawDeg: StateFlow<Double> = _viewerYaw.asStateFlow()

    private val shownAzimuth: Double
        get() = live.value ?: plan.map.azimuthDeg

    private val plan: Plan
        get() = plans.state.value.plan

    private val catalog: Catalog?
        get() = (catalogs.state.value as? CatalogState.Ready)?.catalog

    init {
        indoor.volumeForwardDeg = ::forwardHeadingDeg
    }

    /** The diorama for the plan as it is, at [azimuth]. */
    fun diorama(azimuth: Double = shownAzimuth): VolumeDiorama = VolumeLayout.view(plan, catalog, azimuth)

    /** Turn the plan left (−1) or right (+1), as the window's preview turns. */
    fun turn(direction: Int) = indoor.setAzimuth(PreviewCamera.turned(shownAzimuth, direction), _viewerYaw.value)

    /** Reset view: the default turn. The volume has no zoom, tilt or pan. */
    fun reset() = indoor.setAzimuth(PreviewConfig.DEFAULT_AZIM_DEG, _viewerYaw.value)

    /** The compass's pinch: north straight ahead of the viewer. Only with north known. */
    fun north() {
        val north = northSite() ?: return
        indoor.setAzimuth(VolumeLayout.northAheadAzimuth(north, _viewerYaw.value), _viewerYaw.value)
    }

    /** The compass's angle at [azimuth], clockwise from the viewer's forward; null without north. */
    fun compassDeg(azimuth: Double = shownAzimuth): Double? =
        northSite()?.let { VolumeLayout.compassDeg(it, diorama(azimuth).transform, _viewerYaw.value) }

    /** The nudge pad's ↑ while the garden is in its volume: the viewer's forward on the plan (FR-40). */
    fun forwardHeadingDeg(): Double = VolumeLayout.forwardHeadingDeg(diorama().transform, _viewerYaw.value)

    /** The platform's viewpoint: 0 front, 1 right, 2 back, 3 left (or DBG `volume_viewpoint`). */
    fun onViewpoint(value: Int) {
        val side = value.mod(SIDES.size)
        val yaw = Angles.normalize(side * QUARTER_TURN_DEG * PlatformConfig.VIEWPOINT_YAW_SIGN)
        if (viewpointSeen && yaw == _viewerYaw.value) return
        viewpointSeen = true
        _viewerYaw.value = yaw
        GaiaLog.evt("volume_viewpoint", "side" to SIDES[side], "yaw" to yaw)
    }

    /** A pinch: [hit] in volume meters where it landed, [uid] the item it landed on, [onEntity] whether it landed on anything. */
    fun tap(hit: Vec3?, uid: String?, onEntity: Boolean) {
        val point = hit?.let { diorama().transform.viewToPlan(it) }
        when {
            uid != null -> indoor.tap(point ?: plan.item(uid)?.position ?: Vec2.ZERO, ViewTarget.ITEM, uid, SOURCE)
            point != null && onEntity -> indoor.tap(point, ViewTarget.GROUND, null, SOURCE)
            else -> indoor.tapNone(SOURCE)
        }
    }

    /** DBG `volume_tap "x z"`: a pinch at that plan point through the volume's hit path, on the soil's top. */
    fun tapAt(p: Vec2) {
        val t = diorama().transform
        val hit = t.planToView(p, PreviewConfig.SOIL_TOP_M)
        val point = t.viewToPlan(hit)
        val uid = plan.items.lastOrNull { item -> catalog?.get(item.typeId)?.let(item::footprint)?.contains(point) == true }?.uid
        tap(hit, uid, onEntity = true)
    }

    /** A drag starts: on the selected item it moves the item; elsewhere it turns the plan. */
    fun dragStart(onItem: String?) {
        val selected = plans.state.value.editor.selectedUid
        draggingItem = onItem != null && onItem == selected
        if (draggingItem) {
            coordinator.edit(EditorIntent.DragStart(onItem!!), canEdit = true, user = null)
        } else {
            live.value = shownAzimuth
            _dragging.value = true
        }
    }

    /** [stepM] is this step of the drag in volume meters, view-local with Y down. */
    fun dragBy(stepM: Vec3) {
        if (draggingItem) {
            val d = VolumeLayout.dragToPlan(stepM, diorama().transform, _viewerYaw.value)
            coordinator.edit(EditorIntent.DragBy(d.x, d.z), canEdit = true, user = null)
            return
        }
        val current = live.value ?: return
        val right = VolumeLayout.viewerRight(_viewerYaw.value)
        val across = stepM.x * right.x + stepM.z * right.z
        live.value = Angles.normalize(current - across * VolumeConfig.TURN_DEG_PER_M)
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
        if (ended != null && !cancelled) indoor.setAzimuth(ended, _viewerYaw.value)
    }

    private fun northSite(): Vec2? {
        val bearing = plan.plot.northBearingDeg ?: return null
        return SiteFrame.toSite(North.direction(bearing), SiteFrame.psi0(plan.plot))
    }

    private companion object {
        const val SOURCE = "volume"
        const val QUARTER_TURN_DEG = 90.0
        val SIDES = listOf("front", "right", "back", "left")
    }
}
