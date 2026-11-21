package com.uaybalam.gaia.ecs

import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.SpatialDragValue
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import com.pico.spatial.ui.foundation.gesture.SpatialTapValue
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.geometry.Offset3D
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.RayTap
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.log.GaiaLog

/** What a controller's ray landed on (SP-06). */
sealed interface TapTarget {
    data object Ground : TapTarget

    data class Item(val uid: String) : TapTarget

    data class Marker(val id: MarkerId) : TapTarget

    /** A boundary corner's flag. */
    data class Corner(val index: Int) : TapTarget

    /** The "+" post at the middle of an edge. */
    data class Post(val edge: Int) : TapTarget

    data class Pin(val uid: String) : TapTarget
}

/**
 * One trigger press of a controller's ray in the garden. [pxX], [pxY], [pxZ] are the SDK's raw position: pixels in the SpatialView's
 * local view space (the API reference; +y down). [stage] is that point converted with `convertPosition(…, ViewCoordinateSpace.Local,
 * localSpatialCoordinateSpace)`, in Stage meters, or the synthetic hit of a debug command. Null when there's no conversion. [entity]
 * is what the SDK says is under the ray, and [target] what that means to Gaia. [kind] is the SDK's `InteractionKind` by name
 * (`debug` for a debug command).
 */
class TapSample(
    val pxX: Float,
    val pxY: Float,
    val pxZ: Float,
    val stage: Vec3?,
    val entity: Entity?,
    val target: TapTarget,
    val kind: String = KIND_DEBUG,
) {
    companion object {
        const val KIND_DEBUG = "debug"
    }
}

/**
 * One drag event: the per-event delta in raw pixels and in meters (+y up), what's being dragged, its item if any, and [ground],
 * where the controller's ray meets the ground now (Stage meters), so the item can follow the ray's end; null when it can't be told.
 */
class DragSample(
    val pxX: Float,
    val pxY: Float,
    val pxZ: Float,
    val dxM: Double,
    val dyM: Double,
    val dzM: Double,
    val entity: Entity?,
    val itemUid: String?,
    val ground: Vec2? = null,
)

/** Receives the garden's raw gestures: `GardenSession`, or the probes while their content is on. Main thread. */
interface GestureSink {
    fun onTap(sample: TapSample)

    /** A ray came down on an item: it can be selected right away, before the release or the drag (headset feedback). */
    fun onItemPress(uid: String) {}

    fun onDragStart()

    fun onDrag(sample: DragSample)

    fun onDragEnd(cancelled: Boolean)
}

/**
 * Converts GardenStage's spatial tap, drag and pointer callbacks (SP-06) into [GestureSink] calls. Gaia is controller-only (the
 * tester's call, 2026-11-21): hand gestures ([PlatformConfig.HAND_KINDS]) are ignored, and only a controller's ray
 * ([PlatformConfig.RAY_KINDS]) counts. App-scoped, so DBG commands reach the same path on the headless host. [pxToMeters] comes
 * from the Stage's density and length converter, and [resolve] from the assemblers that know which entity is which.
 */
class GardenGestures(private val sink: () -> GestureSink) {
    var content: SpatialViewContent? = null
    var pxToMeters: (Float) -> Double = { 0.0 }
    var resolve: (Entity) -> TapTarget = { TapTarget.Ground }

    /** Whether an entity is the ground (its collider or grid), which is all a ray press may land on to count ([onPointer]). */
    var isGround: (Entity) -> Boolean = { false }

    /** The ground's height in Stage meters. */
    var groundY: () -> Double = { 0.0 }

    /** The Stage's content root, which a drag's controller pose is converted into, like head poses. */
    var space: Entity? = null

    private var press: RayPress? = null

    /** A ray press on the ground waiting for its release: Stage meters, and the controller's orientation as the SDK gave it. */
    private class RayPress(val downMs: Long, val hit: Vec3, val rotation: Quat, val kind: String)

    fun onTap(value: SpatialTapValue) {
        val kind = value.interactionKind
        if (kind in PlatformConfig.HAND_KINDS) return
        val p = value.position
        val entity = value.targetEntity
        val target = entity?.let(resolve) ?: TapTarget.Ground
        // A ray on the ground is [onPointer]'s: the system rarely calls it a tap there, and this would count it twice.
        if (target == TapTarget.Ground && kind in PlatformConfig.RAY_KINDS) return
        sink().onTap(TapSample(p.x, p.y, p.z, toStage(p), entity, target, kind.name))
    }

    /**
     * The garden's raw pointer events. A controller's press on the ground a few meters away usually reaches the SDK as a drag, since
     * the hand moves the ray past the tap slop there, so a short, steady press on the ground counts as a tap at the press ([RayTap]).
     * A press on an item selects it at once. Presses on flags and panels keep to their own gestures. Consumes nothing.
     */
    fun onPointer(events: List<SpatialPointerInfo>): Boolean {
        for (info in events) {
            if (info.kind !in PlatformConfig.RAY_KINDS) continue
            val target = info.targetedEntity
            val onGround = target == null || isGround(target)
            if (info.isDownEvent() && target != null && !onGround) (resolve(target) as? TapTarget.Item)?.let { sink().onItemPress(it.uid) }
            when {
                info.isDownEvent() -> press = if (onGround) rayPress(info) else null
                info.isUpEvent() -> press?.let { down -> release(down, info) }
            }
        }
        return false
    }

    private fun rayPress(info: SpatialPointerInfo): RayPress? {
        val hit = toStage(info.position3D) ?: return null
        return RayPress(info.uptimeMillis, hit, info.inputDevicePose.rawRotation.toCore(), info.kind.name)
    }

    private fun release(down: RayPress, info: SpatialPointerInfo) {
        press = null
        val turn = RayTap.turnDeg(down.rotation, info.inputDevicePose.rawRotation.toCore())
        val ms = info.uptimeMillis - down.downMs
        val y = groundY()
        val at = RayTap.groundPoint(down.hit, y)
        val tap = RayTap.isTap(ms, turn) && at != null
        GaiaLog.evt("ray_press", "tap" to tap, "ms" to ms, "turn" to turn, "on_ground" to (at != null))
        if (!tap || at == null) return
        sink().onTap(TapSample(0f, 0f, 0f, Vec3(at.x, y, at.z), null, TapTarget.Ground, down.kind))
    }

    private fun Rotation3D.toCore(): Quat = toQuaternion().let { Quat(it.x.toDouble(), it.y.toDouble(), it.z.toDouble(), it.w.toDouble()) }

    /** A point in the SpatialView's local space (px, +y down) in Stage meters, or null without a conversion. */
    private fun toStage(p: Offset3D): Vec3? =
        content?.let { c ->
            runCatching {
                c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace)
            }.getOrNull()
        }?.let { Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }

    /** A ray's hit at a Stage point through the same path as a real one, for debug commands. */
    fun onSyntheticHit(x: Double, y: Double, z: Double) {
        sink().onTap(TapSample(0f, 0f, 0f, Vec3(x, y, z), null, TapTarget.Ground, TapSample.KIND_DEBUG))
    }

    /** A ray on an item through the same path as a real tap, for debug commands. */
    fun onSyntheticItemTap(uid: String) {
        sink().onTap(TapSample(0f, 0f, 0f, null, null, TapTarget.Item(uid)))
    }

    /** A ray on a flag, post, pin or marker through the same path as a real tap, for debug commands. */
    fun onSyntheticTarget(target: TapTarget) {
        sink().onTap(TapSample(0f, 0f, 0f, null, null, target))
    }

    /** One complete drag by a Stage translation through the same path as a real drag, for debug commands. */
    fun onSyntheticDrag(uid: String, dx: Double, dz: Double) {
        sink().onDragStart()
        sink().onDrag(DragSample(0f, 0f, 0f, dx, 0.0, dz, null, uid))
        sink().onDragEnd(false)
    }

    fun onDragStart() = sink().onDragStart()

    fun onDrag(value: SpatialDragValue) {
        if (value.interactionKind in PlatformConfig.HAND_KINDS) return
        val d = value.dragAmount
        val entity = value.targetEntity
        val uid = (entity?.let(resolve) as? TapTarget.Item)?.uid
        // View space is +y down; Stage space is +y up.
        sink().onDrag(DragSample(d.x, d.y, d.z, pxToMeters(d.x), -pxToMeters(d.y), pxToMeters(d.z), entity, uid, rayGround(value)))
    }

    fun onDragEnd(cancelled: Boolean) = sink().onDragEnd(cancelled)

    /**
     * Where the drag's controller ray meets the ground. On the headset a drag's controller pose came in Stage meters, pointing along
     * its local −Z (its rotation turned −Z exactly onto the ray's floor hit), so the ray is the pose's position and that direction,
     * through the content root. [RayTap.groundFromRay] refuses a pose that doesn't look like a hand-held controller.
     */
    private fun rayGround(value: SpatialDragValue): Vec2? {
        val pose = value.inputDevicePose
        val raw = pose.rawPosition
        val root = space
        return runCatching {
            val position = Vector3(raw.x, raw.y, raw.z).let { p -> root?.convertPositionFrom(p, null) ?: p }
            val rotation = pose.rawRotation.toQuaternion().let { q -> root?.convertRotationFrom(q, null) ?: q }
            val forward = rotation.rotateVector(FORWARD)
            RayTap.groundFromRay(
                Vec3(position.x.toDouble(), position.y.toDouble(), position.z.toDouble()),
                Vec3(forward.x.toDouble(), forward.y.toDouble(), forward.z.toDouble()),
                groundY(),
            )
        }.getOrNull()
    }

    private companion object {
        val FORWARD = Vector3(0f, 0f, -1f)
    }
}
