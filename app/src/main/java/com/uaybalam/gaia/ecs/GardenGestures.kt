package com.uaybalam.gaia.ecs

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.SpatialDragValue
import com.pico.spatial.ui.foundation.gesture.SpatialPointerInfo
import com.pico.spatial.ui.foundation.gesture.SpatialRotateValue
import com.pico.spatial.ui.foundation.gesture.SpatialTapValue
import com.pico.spatial.ui.foundation.geometry.Rotation3D
import com.pico.spatial.ui.geometry.Offset3D
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PressInput
import com.uaybalam.gaia.core.garden.PressRelease
import com.uaybalam.gaia.core.garden.PressTracker
import com.uaybalam.gaia.core.garden.RayTap
import com.uaybalam.gaia.core.garden.TapDedupe
import com.uaybalam.gaia.core.garden.TwistMath
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.log.GaiaLog

/** What a tap landed on (SP-06). */
sealed interface TapTarget {
    data object Ground : TapTarget

    data class Item(val uid: String) : TapTarget

    data class Marker(val id: MarkerId) : TapTarget

    /** A boundary corner's flag. */
    data class Corner(val index: Int) : TapTarget

    /** The "+" post at the middle of an edge. */
    data class Post(val edge: Int) : TapTarget

    data class Pin(val uid: String) : TapTarget

    /** The bar under the dock that drags it. A tap on it does nothing. */
    data object DockBar : TapTarget

    /** The `on` keyword of the `press` EVT line. */
    val evt: String
        get() =
            when (this) {
                Ground -> "ground"
                is Item -> "item"
                is Marker -> "marker"
                is Corner -> "corner"
                is Post -> "post"
                is Pin -> "pin"
                DockBar -> "dock_bar"
            }
}

/**
 * One tap in the garden, by any standard spatial input. [pxX], [pxY], [pxZ] are the SDK's raw position: pixels in the SpatialView's
 * local view space (the API reference; +y down), or 0 for a tap Gaia judged from a press. [stage] is that point converted with
 * `convertPosition(…, ViewCoordinateSpace.Local, localSpatialCoordinateSpace)`, in Stage meters, or the synthetic hit of a debug
 * command. Null when there's no conversion. [entity] is what the SDK says is under it, and [target] what that means to Gaia. [kind]
 * is the SDK's `InteractionKind` by name (`debug` for a debug command), and [input] how it aimed.
 */
class TapSample(
    val pxX: Float,
    val pxY: Float,
    val pxZ: Float,
    val stage: Vec3?,
    val entity: Entity?,
    val target: TapTarget,
    val kind: String = KIND_DEBUG,
    val input: PressInput = PressInput.RAY,
) {
    companion object {
        const val KIND_DEBUG = "debug"
    }
}

/**
 * One drag event: the per-event delta in raw pixels and in meters (+y up), what's being dragged, its item if any, and [ground],
 * where a ray meets the ground now (Stage meters), so the item can follow the ray's end; null for a hand, or when it can't be told.
 * [input] is how it aimed, and [tMs] when it came (uptime), for a hand drag's release. [dockBar] is a drag of the dock by its bar,
 * which a ray carries along [rayFrom] and [rayDir] (Stage meters; null for a hand, or when the pose can't be read).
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
    val input: PressInput = PressInput.RAY,
    val tMs: Long = 0L,
    val dockBar: Boolean = false,
    val rayFrom: Vec3? = null,
    val rayDir: Vec3? = null,
)

/** Receives the garden's raw gestures: `GardenSession`, or the probes while their content is on. Main thread. */
interface GestureSink {
    fun onTap(sample: TapSample)

    /** Something was pressed: a new press begins, whatever it lands on. */
    fun onPressDown() {}

    /** A press came down on an item: it can be selected right away, before the release or the drag (headset feedback). */
    fun onItemPress(uid: String, input: PressInput) {}

    fun onDragStart()

    fun onDrag(sample: DragSample)

    /** The drag ended at [tMs] (uptime, like [DragSample.tMs]), or was cancelled. */
    fun onDragEnd(cancelled: Boolean, tMs: Long)

    /** Both hands (or both controllers) took hold of an item to twist it. */
    fun onTwistStart(uid: String, input: PressInput) {}

    /** The twist turned [deltaDeg] more, in degrees of yaw. */
    fun onTwist(deltaDeg: Double) {}

    fun onTwistEnd(cancelled: Boolean) {}

    /** A press held on an item for `GardenConfig.LONG_PRESS_MS`: true when it opened something, so its release is no tap. */
    fun onItemLongPress(uid: String, input: PressInput): Boolean = false

    /** A press held on empty ground for `GardenConfig.GROUND_MENU_MS` (2026-11-27): true when it opened something, so no tap. */
    fun onGroundLongPress(input: PressInput): Boolean = false
}

/**
 * Converts GardenStage's spatial tap, drag and pointer callbacks (SP-06) into [GestureSink] calls. Every standard spatial input
 * works the same way: a look and a pinch, a direct pinch or poke, or a controller's ray (the client's ask, 2026-11-23).
 *
 * On the headset the system's own tap often never came: a controller's press on the ground a few meters away arrived as a drag
 * (the hand moved the ray past the system's tap slop there), and hand pinches wobble as they close and open. So each press is also
 * judged here, from the raw pointer events ([onPointer]): a short, steady press is a tap at the spot it landed on, by `:core`'s
 * rules for its input (`GroundPress`). The system's tap still counts when it comes, and [dedupe] keeps the two from counting one
 * press twice. App-scoped, so DBG commands reach the same path on the headless host. [pxToMeters] comes from the Stage's density
 * and length converter, and [resolve] from the assemblers that know which entity is which.
 */
class GardenGestures(private val sink: () -> GestureSink) : FrameDriver.Ticker {
    var content: SpatialViewContent? = null
    var pxToMeters: (Float) -> Double = { 0.0 }
    var resolve: (Entity) -> TapTarget = { TapTarget.Ground }

    /** Whether an entity is the ground (its collider or grid). */
    var isGround: (Entity) -> Boolean = { false }

    /** The ground's height in Stage meters. */
    var groundY: () -> Double = { 0.0 }

    /** The Stage's content root, which a drag's controller pose is converted into, like head poses. */
    var space: Entity? = null

    private val presses = PressTracker<TapTarget>()
    private val dedupe = TapDedupe()
    private val main = Handler(Looper.getMainLooper())

    /** The item a two-hand twist holds. */
    private var twistUid: String? = null

    /** Whether an entity is an item, which is all a two-hand twist takes hold of. */
    fun isItem(entity: Entity): Boolean = resolve(entity) is TapTarget.Item

    /**
     * Each frame: a press held on an item for [GardenConfig.LONG_PRESS_MS] is a long press, by any input (2026-11-25), offered once;
     * so is one held on empty ground for [GardenConfig.GROUND_MENU_MS] (2026-11-27), longer than any tap. Its release is no tap when
     * the sink takes it. Uptime, like the pointer events.
     */
    override fun tick(nowMs: Long) {
        if (presses.pressed == 0 || twistUid != null) return
        val now = SystemClock.uptimeMillis()
        presses.takeLongPress(now, GardenConfig.LONG_PRESS_MS) { it is TapTarget.Item }?.let { long ->
            val uid = (long.target as? TapTarget.Item)?.uid
            if (uid != null && sink().onItemLongPress(uid, long.input)) presses.consume(long.pointer)
        }
        presses.takeLongPress(now, GardenConfig.GROUND_MENU_MS) { it == TapTarget.Ground }?.let { long ->
            if (sink().onGroundLongPress(long.input)) presses.consume(long.pointer)
        }
    }

    /**
     * A two-hand twist began on an item (the system's `detectSpatialRotateGesture`, kept to the vertical axis). The hands' presses
     * are the twist's now, so neither ends in a tap.
     */
    fun onRotateStart(value: SpatialRotateValue) {
        val uid = (value.targetEntity?.let(resolve) as? TapTarget.Item)?.uid ?: return
        twistUid = uid
        presses.consumeAll()
        sink().onTwistStart(uid, PlatformConfig.inputOf(value.leftInteractionKind))
        onRotate(value)
    }

    /** Each event's turn, as a yaw delta (`TwistMath`). */
    fun onRotate(value: SpatialRotateValue) {
        if (twistUid == null) return
        val rotation = value.rotation
        val axis = rotation.axis
        val delta =
            TwistMath.yawDelta(rotation.degree.toDouble(), axis.x.toDouble(), axis.y.toDouble(), axis.z.toDouble(), PlatformConfig.TWIST_YAW_SIGN)
        if (delta != 0.0) sink().onTwist(delta)
    }

    fun onRotateEnd(cancelled: Boolean) {
        if (twistUid == null) return
        twistUid = null
        sink().onTwistEnd(cancelled)
    }

    /** The Stage closed: presses in flight are gone with it. */
    fun reset() {
        presses.clear()
        dedupe.reset()
        twistUid = null
        main.removeCallbacksAndMessages(null)
    }

    /** The system's tap. A tap on the ground must land on it: one on a panel or the sky can never drop a marker. */
    fun onTap(value: SpatialTapValue) {
        val kind = value.interactionKind
        val p = value.position
        val entity = value.targetEntity
        val target = entity?.let(resolve) ?: TapTarget.Ground
        val stage = toStage(p)
        if (target == TapTarget.Ground) {
            val at = stage?.let { RayTap.groundPoint(it, groundY()) } ?: return
            deliver(TapSample(p.x, p.y, p.z, Vec3(at.x, groundY(), at.z), entity, target, kind.name, PlatformConfig.inputOf(kind)), VIA_TAP)
            return
        }
        deliver(TapSample(p.x, p.y, p.z, stage, entity, target, kind.name, PlatformConfig.inputOf(kind)), VIA_TAP)
    }

    /**
     * The garden's raw pointer events, from every input. A press on an item selects it at once; each press on the ground, an item,
     * a flag, a post, a pin or a marker is kept per pointer (two hands can press at once), and its release is a tap when `:core`
     * says so for its input. Presses on panels keep to their own gestures. Consumes nothing.
     */
    fun onPointer(events: List<SpatialPointerInfo>): Boolean {
        for (info in events) {
            when {
                info.isDownEvent() -> down(info)
                info.isUpEvent() -> up(info)
            }
        }
        return false
    }

    private fun down(info: SpatialPointerInfo) {
        val pointer = info.pointerId.value
        sink().onPressDown()
        val input = PlatformConfig.inputOf(info.kind)
        val entity = info.targetedEntity
        val onGround = entity == null || isGround(entity)
        val target = if (entity == null || onGround) TapTarget.Ground else resolve(entity)
        val hit = toStage(info.position3D)
        // Something that isn't Gaia's (a panel), a miss of the ground, or no conversion: no press to judge.
        val ours = (onGround || target != TapTarget.Ground) && hit != null && (!onGround || RayTap.groundPoint(hit, groundY()) != null)
        if (target is TapTarget.Item) sink().onItemPress(target.uid, input)
        if (!ours || hit == null) {
            presses.forget(pointer)
            return
        }
        presses.down(pointer, target, hit, input, info.kind.name, info.uptimeMillis, rotationOf(info), deviceOf(info))
    }

    private fun up(info: SpatialPointerInfo) {
        val release = presses.up(info.pointerId.value, info.uptimeMillis, rotationOf(info), deviceOf(info)) ?: return
        judge(release)
    }

    /** A released press: logged, and a tap when it was short and steady enough for its input. */
    private fun judge(release: PressRelease<TapTarget>) {
        val tap = release.tap
        GaiaLog.evt(
            "press",
            "input" to release.input.evt,
            "kind" to release.kind,
            "on" to release.target.evt,
            "tap" to tap,
            "ms" to release.durationMs,
            "turn" to release.turnDeg,
            "travel" to release.travelM,
            "consumed" to release.consumed,
        )
        if (release.consumed) {
            // A long press or a twist took it: the system's own tap on the same target, if it comes, is the same press.
            dedupe.accept(release.target, null, SystemClock.uptimeMillis())
            return
        }
        if (!tap) return
        val target = release.target
        val stage =
            if (target == TapTarget.Ground) {
                val y = groundY()
                RayTap.groundPoint(release.hit, y)?.let { Vec3(it.x, y, it.z) } ?: return
            } else {
                release.hit
            }
        deliver(TapSample(0f, 0f, 0f, stage, null, target, release.kind, release.input), VIA_PRESS)
    }

    /** One tap per press: the system's tap and the press's own verdict can both report it, in either order. */
    private fun deliver(sample: TapSample, via: String) {
        val at = if (sample.target == TapTarget.Ground) sample.stage?.let { Vec2(it.x, it.z) } else null
        if (!dedupe.accept(sample.target, at, SystemClock.uptimeMillis())) {
            GaiaLog.evt("tap_merged", "via" to via, "on" to sample.target.evt)
            return
        }
        sink().onTap(sample)
    }

    /** A ray's orientation (its spot follows it); null when the event has no device pose. */
    private fun rotationOf(info: SpatialPointerInfo): Quat? = runCatching { info.inputDevicePose.rawRotation.toCore() }.getOrNull()

    /** Where the device is, in Stage meters: the headset showed a pointer event's pose in view pixels, like its position. */
    private fun deviceOf(info: SpatialPointerInfo): Vec3? = runCatching { toStage(info.inputDevicePose.rawPosition) }.getOrNull()

    private fun Rotation3D.toCore(): Quat = toQuaternion().let { Quat(it.x.toDouble(), it.y.toDouble(), it.z.toDouble(), it.w.toDouble()) }

    /** A point in the SpatialView's local space (px, +y down) in Stage meters, or null without a conversion. */
    private fun toStage(p: Offset3D): Vec3? =
        content?.let { c ->
            runCatching {
                c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace)
            }.getOrNull()
        }?.let { Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }

    /** A tap's hit at a Stage point through the session's path, for debug commands (a ray's tap, with no press to judge). */
    fun onSyntheticHit(x: Double, y: Double, z: Double) {
        sink().onTap(TapSample(0f, 0f, 0f, Vec3(x, y, z), null, TapTarget.Ground, TapSample.KIND_DEBUG))
    }

    /**
     * One whole press on the ground at a Stage point, judged and deduplicated like a real one (DBG `press`): [ms] long, with a ray
     * turning [move] degrees, or a hand travelling [move] meters.
     */
    fun onSyntheticPress(input: PressInput, x: Double, z: Double, ms: Long, move: Double) {
        val y = groundY()
        val t = SystemClock.uptimeMillis()
        val hand = input != PressInput.RAY
        val kind = "debug_${input.evt}"
        sink().onPressDown()
        presses.down(SYNTHETIC_POINTER, TapTarget.Ground, Vec3(x, y, z), input, kind, t, Quat.aboutY(0.0), Vec3(0.0, HAND_Y_M, 0.0))
        val rotation = if (hand) Quat.aboutY(0.0) else Quat.aboutY(Math.toRadians(move))
        val device = if (hand) Vec3(move, HAND_Y_M, 0.0) else Vec3(0.0, HAND_Y_M, 0.0)
        presses.up(SYNTHETIC_POINTER, t + ms, rotation, device)?.let(::judge)
    }

    /** A tap on an item through the same path as a real tap, for debug commands. */
    fun onSyntheticItemTap(uid: String) {
        sink().onTap(TapSample(0f, 0f, 0f, null, null, TapTarget.Item(uid)))
    }

    /** A tap on a flag, post, pin or marker through the same path as a real tap, for debug commands. */
    fun onSyntheticTarget(target: TapTarget) {
        sink().onTap(TapSample(0f, 0f, 0f, null, null, target))
    }

    /**
     * A two-hand twist of an item by [deg] degrees of yaw (DBG `twist`), as a stream: [SYNTHETIC_STEPS] events, through the same
     * path as the system's rotate gesture after its sign.
     */
    fun onSyntheticTwist(uid: String, deg: Double) {
        sink().onPressDown()
        twistUid = uid
        presses.consumeAll()
        sink().onTwistStart(uid, PressInput.GAZE)
        for (i in 1..SYNTHETIC_STEPS) sink().onTwist(deg / SYNTHETIC_STEPS)
        twistUid = null
        sink().onTwistEnd(false)
    }

    /**
     * A press held on an item for [heldMs] (DBG `long_press`): it goes down like a real one, the frame loop offers it as a long press,
     * and it's released after [heldMs], when it's judged like any other.
     */
    fun onSyntheticHold(uid: String, input: PressInput, heldMs: Long) {
        val t = SystemClock.uptimeMillis()
        sink().onPressDown()
        sink().onItemPress(uid, input)
        presses.down(SYNTHETIC_POINTER, TapTarget.Item(uid), Vec3(0.0, 0.0, 0.0), input, TapSample.KIND_DEBUG, t, null, null)
        main.postDelayed({ presses.up(SYNTHETIC_POINTER, t + heldMs, null, null)?.let(::judge) }, heldMs)
    }

    /** One complete drag by a Stage translation through the same path as a real drag, for debug commands. */
    fun onSyntheticDrag(uid: String, dx: Double, dz: Double) {
        sink().onDragStart()
        val t = SystemClock.uptimeMillis()
        sink().onDrag(DragSample(0f, 0f, 0f, dx, 0.0, dz, null, uid, tMs = t))
        sink().onDragEnd(false, t)
    }

    /**
     * A hand's drag of an item by a Stage translation of the hand, as a stream (DBG `drag_hand`): [SYNTHETIC_STEPS] events
     * [SYNTHETIC_STEP_MS] apart, then a still hold of [SYNTHETIC_HOLD_STEPS] before the release, so the dead zone, the gain and the
     * release's rewind all run.
     */
    fun onSyntheticHandDrag(uid: String, dx: Double, dz: Double, input: PressInput) {
        val t0 = SystemClock.uptimeMillis()
        sink().onPressDown()
        sink().onItemPress(uid, input)
        sink().onDragStart()
        for (i in 1..SYNTHETIC_STEPS + SYNTHETIC_HOLD_STEPS) {
            val moving = i <= SYNTHETIC_STEPS
            val sx = if (moving) dx / SYNTHETIC_STEPS else 0.0
            val sz = if (moving) dz / SYNTHETIC_STEPS else 0.0
            sink().onDrag(DragSample(0f, 0f, 0f, sx, 0.0, sz, null, uid, input = input, tMs = t0 + i * SYNTHETIC_STEP_MS))
        }
        sink().onDragEnd(false, t0 + (SYNTHETIC_STEPS + SYNTHETIC_HOLD_STEPS + 1) * SYNTHETIC_STEP_MS)
    }

    /**
     * A drag of the dock by its bar (DBG `dock_drag`): [dx], [dy], [dz] of movement in Stage meters, streamed as [SYNTHETIC_STEPS]
     * events and a still hold before the release, like [onSyntheticHandDrag]. A ray aims from [rayFrom] at the dock's center
     * ([dockAt]) and turns with it, so the ray carries the dock; a hand's events are the deltas.
     */
    fun onSyntheticDockDrag(input: PressInput, dx: Double, dy: Double, dz: Double, rayFrom: Vec3, dockAt: Vec3) {
        val t0 = SystemClock.uptimeMillis()
        val ray = input == PressInput.RAY
        sink().onPressDown()
        sink().onDragStart()
        for (i in 0..SYNTHETIC_STEPS + SYNTHETIC_HOLD_STEPS) {
            val done = i.coerceAtMost(SYNTHETIC_STEPS).toDouble() / SYNTHETIC_STEPS
            val moving = i in 1..SYNTHETIC_STEPS
            val aim = Vec3(dockAt.x + dx * done, dockAt.y + dy * done, dockAt.z + dz * done)
            val sx = if (moving) dx / SYNTHETIC_STEPS else 0.0
            val sy = if (moving) dy / SYNTHETIC_STEPS else 0.0
            val sz = if (moving) dz / SYNTHETIC_STEPS else 0.0
            sink().onDrag(
                DragSample(
                    0f,
                    0f,
                    0f,
                    sx,
                    sy,
                    sz,
                    null,
                    null,
                    input = input,
                    tMs = t0 + i * SYNTHETIC_STEP_MS,
                    dockBar = true,
                    rayFrom = if (ray) rayFrom else null,
                    rayDir = if (ray) aim - rayFrom else null,
                ),
            )
        }
        sink().onDragEnd(false, t0 + (SYNTHETIC_STEPS + SYNTHETIC_HOLD_STEPS + 1) * SYNTHETIC_STEP_MS)
    }

    fun onDragStart() = sink().onDragStart()

    fun onDrag(value: SpatialDragValue) {
        val d = value.dragAmount
        val entity = value.targetEntity
        val target = entity?.let(resolve)
        val uid = (target as? TapTarget.Item)?.uid
        val input = PlatformConfig.inputOf(value.interactionKind)
        // Only a ray has an end on the ground to follow, or carries the dock; a hand's pose points wherever the wrist does.
        val ray = if (input == PressInput.RAY) rayOf(value) else null
        val ground = ray?.let { (from, dir) -> RayTap.groundFromRay(from, dir, groundY()) }
        // View space is +y down; Stage space is +y up.
        sink().onDrag(
            DragSample(
                d.x,
                d.y,
                d.z,
                pxToMeters(d.x),
                -pxToMeters(d.y),
                pxToMeters(d.z),
                entity,
                uid,
                ground,
                input,
                SystemClock.uptimeMillis(),
                dockBar = target == TapTarget.DockBar,
                rayFrom = ray?.first,
                rayDir = ray?.second,
            ),
        )
    }

    fun onDragEnd(cancelled: Boolean) = sink().onDragEnd(cancelled, SystemClock.uptimeMillis())

    /**
     * The drag's ray: where it starts and which way it points, in the content root's space. On the headset a drag's controller pose
     * came in Stage meters, pointing along its local -Z (its rotation turned -Z exactly onto the ray's floor hit), so the ray is the
     * pose's position and that direction, through the content root. [RayTap.groundFromRay] refuses a pose that doesn't look like a
     * hand-held controller, and `DockDrag` one that doesn't pass near the dock.
     */
    private fun rayOf(value: SpatialDragValue): Pair<Vec3, Vec3>? {
        val pose = value.inputDevicePose
        val raw = pose.rawPosition
        val root = space
        return runCatching {
            val position = Vector3(raw.x, raw.y, raw.z).let { p -> root?.convertPositionFrom(p, null) ?: p }
            val rotation = pose.rawRotation.toQuaternion().let { q -> root?.convertRotationFrom(q, null) ?: q }
            val forward = rotation.rotateVector(FORWARD)
            Vec3(position.x.toDouble(), position.y.toDouble(), position.z.toDouble()) to
                Vec3(forward.x.toDouble(), forward.y.toDouble(), forward.z.toDouble())
        }.getOrNull()
    }

    private companion object {
        val FORWARD = Vector3(0f, 0f, -1f)
        const val VIA_TAP = "tap"
        const val VIA_PRESS = "press"
        const val SYNTHETIC_POINTER = -1L
        const val HAND_Y_M = 1.1
        const val SYNTHETIC_STEPS = 20
        const val SYNTHETIC_HOLD_STEPS = 10
        const val SYNTHETIC_STEP_MS = 11L
    }
}
