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
import com.uaybalam.gaia.core.garden.PinchInput
import com.uaybalam.gaia.core.garden.RayTap
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.log.GaiaLog

/** What a pinch landed on (SP-06). */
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
 * One pinch in the garden. [pxX], [pxY], [pxZ] are the SDK's raw position: pixels in the SpatialView's local view space
 * (the API reference; +y down). [stage] is that point converted with `convertPosition(…, ViewCoordinateSpace.Local,
 * localSpatialCoordinateSpace)`, in Stage meters, or the synthetic hit of a debug command. Null when there's no
 * conversion. [entity] is what the SDK says is under the pinch, and [target] what that means to Gaia. [kind] is the SDK's
 * `InteractionKind` by name (`debug` for a debug command), and [input] whether it counts as a ray ([PlatformConfig.RAY_KINDS]).
 */
class TapSample(
    val pxX: Float,
    val pxY: Float,
    val pxZ: Float,
    val stage: Vec3?,
    val entity: Entity?,
    val target: TapTarget,
    val kind: String = KIND_DEBUG,
    val input: PinchInput = PinchInput.HAND,
) {
    companion object {
        const val KIND_DEBUG = "debug"
    }
}

/** One drag event: the per-event delta in raw pixels and in meters (+y up), what's being dragged, and its item if any. */
class DragSample(
    val pxX: Float,
    val pxY: Float,
    val pxZ: Float,
    val dxM: Double,
    val dyM: Double,
    val dzM: Double,
    val entity: Entity?,
    val itemUid: String?,
)

/** Receives the garden's raw gestures: `GardenSession`, or the probes while their content is on. Main thread. */
interface GestureSink {
    fun onTap(sample: TapSample)

    fun onDragStart()

    fun onDrag(sample: DragSample)

    fun onDragEnd(cancelled: Boolean)
}

/**
 * Converts GardenStage's spatial tap and drag callbacks (SP-06) into [GestureSink] calls. App-scoped, so DBG commands
 * reach the same path on the headless host. [pxToMeters] comes from the Stage's density and length converter, and
 * [resolve] from the assemblers that know which entity is which.
 */
class GardenGestures(private val sink: () -> GestureSink) {
    var content: SpatialViewContent? = null
    var pxToMeters: (Float) -> Double = { 0.0 }
    var resolve: (Entity) -> TapTarget = { TapTarget.Ground }

    /** Whether an entity is the ground (its collider or grid), which is all a ray press may land on to count ([onPointer]). */
    var isGround: (Entity) -> Boolean = { false }

    /** The ground's height in Stage meters, for a ray press that didn't land on the ground collider itself. */
    var groundY: () -> Double = { 0.0 }

    private var press: RayPress? = null

    /** A ray press on the ground waiting for its release: Stage meters, and the controller's orientation as the SDK gave it. */
    private class RayPress(val downMs: Long, val device: Vec3, val hit: Vec3, val rotation: Quat, val kind: String)

    fun onTap(value: SpatialTapValue) {
        val p = value.position
        val hit = toStage(p)
        val entity = value.targetEntity
        val kind = value.interactionKind
        val input = if (kind in PlatformConfig.RAY_KINDS) PinchInput.RAY else PinchInput.HAND
        val target = entity?.let(resolve) ?: TapTarget.Ground
        // A ray on the ground is [onPointer]'s: the system rarely calls it a tap there, and this would count it twice.
        if (target == TapTarget.Ground && input == PinchInput.RAY) return
        sink().onTap(TapSample(p.x, p.y, p.z, hit, entity, target, kind.name, input))
    }

    /**
     * The garden's raw pointer events. A controller's press on the ground a few meters away usually reaches the SDK as a drag, since
     * the hand moves the ray past the tap slop there, so a short, steady ray press on the ground counts as a tap at the press
     * ([RayTap]). Presses on items, flags and panels keep to their own gestures. Consumes nothing.
     */
    fun onPointer(events: List<SpatialPointerInfo>): Boolean {
        for (info in events) {
            if (info.kind !in PlatformConfig.RAY_KINDS) continue
            val target = info.targetedEntity
            val onGround = target == null || isGround(target)
            when {
                info.isDownEvent() -> press = if (onGround) rayPress(info) else null
                info.isUpEvent() -> press?.let { down -> release(down, info) }
            }
        }
        return false
    }

    private fun rayPress(info: SpatialPointerInfo): RayPress? {
        val hit = toStage(info.position3D) ?: return null
        val pose = info.inputDevicePose
        val device = toStage(pose.rawPosition) ?: return null
        return RayPress(info.uptimeMillis, device, hit, pose.rawRotation.toCore(), info.kind.name)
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
        sink().onTap(TapSample(0f, 0f, 0f, Vec3(at.x, y, at.z), null, TapTarget.Ground, down.kind, PinchInput.RAY))
    }

    private fun Rotation3D.toCore(): Quat = toQuaternion().let { Quat(it.x.toDouble(), it.y.toDouble(), it.z.toDouble(), it.w.toDouble()) }

    /** A point in the SpatialView's local space (px, +y down) in Stage meters, or null without a conversion. */
    private fun toStage(p: Offset3D): Vec3? =
        content?.let { c ->
            runCatching {
                c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace)
            }.getOrNull()
        }?.let { Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }

    /** A hit at a Stage point through the same path as a real tap, for debug commands: a hand pinch, or a ray with [input]. */
    fun onSyntheticHit(x: Double, y: Double, z: Double, input: PinchInput = PinchInput.HAND) {
        sink().onTap(TapSample(0f, 0f, 0f, Vec3(x, y, z), null, TapTarget.Ground, TapSample.KIND_DEBUG, input))
    }

    /** A pinch on an item through the same path as a real tap, for debug commands. */
    fun onSyntheticItemTap(uid: String) {
        sink().onTap(TapSample(0f, 0f, 0f, null, null, TapTarget.Item(uid)))
    }

    /** A pinch on a flag, post, pin or marker through the same path as a real tap, for debug commands. */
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
        val d = value.dragAmount
        val entity = value.targetEntity
        val uid = (entity?.let(resolve) as? TapTarget.Item)?.uid
        // View space is +y down; Stage space is +y up.
        sink().onDrag(DragSample(d.x, d.y, d.z, pxToMeters(d.x), -pxToMeters(d.y), pxToMeters(d.z), entity, uid))
    }

    fun onDragEnd(cancelled: Boolean) = sink().onDragEnd(cancelled)
}
