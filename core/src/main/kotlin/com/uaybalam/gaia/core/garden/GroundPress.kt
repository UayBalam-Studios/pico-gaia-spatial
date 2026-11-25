package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import kotlin.math.hypot

/**
 * How a press or a drag was made, as far as Gaia's rules go. The platform's `InteractionKind` maps to it in `PlatformConfig`:
 * every standard spatial input works, and none comes first (the client's ask, 2026-11-23).
 */
enum class PressInput(val evt: String) {
    /** A controller's ray (or a hand's ray): the spot is where the ray landed, and turning the device moves it. */
    RAY("ray"),

    /** Gaze and pinch: the spot is where the user looked as the fingers met; the hand moves to drag. */
    GAZE("gaze"),

    /** A direct pinch or a poke: the hand is at the spot, and holds what it drags. */
    DIRECT("direct"),
}

/**
 * When a press and its release are a tap, whatever the system made of them. On the headset a controller's press on the ground came
 * back as a drag (its hand moved the ray past the system's tap slop there), and hand pinches, which close and open with a wobble,
 * often do too. So `GardenGestures` judges each press itself: a ray by time and how far the device turned ([RayTap.isTap]), a hand by
 * time alone ([GardenConfig.HAND_TAP_MAX_MS]): its spot is where the press landed, and its device pose isn't steady enough to judge
 * (the headset, 2026-11-24). Pure.
 */
object GroundPress {
    fun isTap(input: PressInput, durationMs: Long, turnDeg: Double): Boolean =
        when (input) {
            PressInput.RAY -> RayTap.isTap(durationMs, turnDeg)
            PressInput.GAZE, PressInput.DIRECT -> durationMs in 0..GardenConfig.HAND_TAP_MAX_MS
        }
}

/**
 * One press, released: what it landed on and where (Stage meters, at the press), and how it went. [tap] is [GroundPress]'s verdict,
 * unless the press was [consumed] by a long press or a two-hand twist; [travelM] is only logged.
 */
class PressRelease<T>(
    val target: T,
    val hit: Vec3,
    val input: PressInput,
    val kind: String,
    val durationMs: Long,
    val turnDeg: Double,
    val travelM: Double,
    val consumed: Boolean = false,
) {
    val tap: Boolean get() = !consumed && GroundPress.isTap(input, durationMs, turnDeg)
}

/** A press held long enough to be a long press (`PressTracker.takeLongPress`). */
class LongPress<T>(val pointer: Long, val target: T, val input: PressInput, val kind: String, val heldMs: Long)

/**
 * The presses in flight, one per pointer: two hands, or two controllers, can press at once. [down] keeps a press; [up] gives
 * it back released, or null for a pointer this never saw go down. The device's orientation and position are optional: without them
 * the press counts as steady. Main thread.
 */
class PressTracker<T> {
    private class Down<T>(
        val target: T,
        val hit: Vec3,
        val input: PressInput,
        val kind: String,
        val downMs: Long,
        val rotation: Quat?,
        val device: Vec3?,
    ) {
        /** Offered once as a long press. */
        var offered = false

        /** Taken by a long press or a twist: its release is no tap. */
        var consumed = false
    }

    private val downs = HashMap<Long, Down<T>>(MAX_POINTERS)

    val pressed: Int get() = downs.size

    fun down(pointer: Long, target: T, hit: Vec3, input: PressInput, kind: String, tMs: Long, rotation: Quat?, device: Vec3?) {
        downs[pointer] = Down(target, hit, input, kind, tMs, rotation, device)
    }

    fun up(pointer: Long, tMs: Long, rotation: Quat?, device: Vec3?): PressRelease<T>? {
        val down = downs.remove(pointer) ?: return null
        val turn = if (down.rotation != null && rotation != null) RayTap.turnDeg(down.rotation, rotation) else 0.0
        val travel = if (down.device != null && device != null) (device - down.device).length() else 0.0
        return PressRelease(down.target, down.hit, down.input, down.kind, tMs - down.downMs, turn, travel, down.consumed)
    }

    /**
     * The press held longest, at least [minMs] by [nowMs], on a target [accept] takes, that hasn't been offered yet: each press is
     * offered once. Null when there's none. The caller [consume]s it if it opens something.
     */
    fun takeLongPress(nowMs: Long, minMs: Long, accept: (T) -> Boolean): LongPress<T>? {
        var best: Long? = null
        var bestDown: Down<T>? = null
        for ((pointer, down) in downs) {
            if (down.offered || down.consumed || nowMs - down.downMs < minMs || !accept(down.target)) continue
            if (bestDown == null || down.downMs < bestDown.downMs) {
                best = pointer
                bestDown = down
            }
        }
        val pointer = best ?: return null
        val down = bestDown ?: return null
        down.offered = true
        return LongPress(pointer, down.target, down.input, down.kind, nowMs - down.downMs)
    }

    /** This press's release is no tap. */
    fun consume(pointer: Long) {
        downs[pointer]?.consumed = true
    }

    /** No press held now ends in a tap: a two-hand twist took them. */
    fun consumeAll() {
        for (down in downs.values) down.consumed = true
    }

    /** A pointer that went away without a release (the Stage closed, the gesture was cancelled). */
    fun forget(pointer: Long) {
        downs.remove(pointer)
    }

    fun clear() = downs.clear()

    private companion object {
        const val MAX_POINTERS = 4
    }
}

/**
 * One tap per press. Gaia's own press rule ([PressTracker]) and the system's tap can both report the same press, in either order;
 * the second report of the same target within [GardenConfig.TAP_DEDUPE_MS] (and, with a spot, within [GardenConfig.TAP_DEDUPE_M]
 * of the first) is dropped. Two taps on the ground far apart, even at once, are two taps. Allocation-free.
 */
class TapDedupe(private val windowMs: Long = GardenConfig.TAP_DEDUPE_MS, private val radiusM: Double = GardenConfig.TAP_DEDUPE_M) {
    private var lastKey: Any? = null
    private var lastMs = NONE
    private var lastX = 0.0
    private var lastZ = 0.0
    private var lastHasSpot = false

    /** Whether this report is a new tap. [key] is what it landed on; [at] its spot on the ground (Stage meters), if it has one. */
    fun accept(key: Any?, at: Vec2?, tMs: Long): Boolean {
        val same =
            lastMs != NONE &&
                tMs - lastMs in 0..windowMs &&
                key == lastKey &&
                (at == null || !lastHasSpot || hypot(at.x - lastX, at.z - lastZ) <= radiusM)
        if (same) return false
        lastKey = key
        lastMs = tMs
        lastHasSpot = at != null
        lastX = at?.x ?: 0.0
        lastZ = at?.z ?: 0.0
        return true
    }

    fun reset() {
        lastKey = null
        lastMs = NONE
    }

    private companion object {
        const val NONE = Long.MIN_VALUE
    }
}

/**
 * The dead zone of a hand's drag: its movement counts only once the hand has travelled [slopM] from where the drag began, so the
 * wobble of a pinch that only meant to select doesn't nudge the item. Everything up to and including the event that crosses it is
 * dropped, so the item starts moving smoothly from where it was. Meters. Allocation-free.
 */
class DragSlop(private val slopM: Double = GardenConfig.HAND_DRAG_SLOP_M) {
    private var x = 0.0
    private var y = 0.0
    private var z = 0.0

    var passed = false
        private set

    fun reset() {
        x = 0.0
        y = 0.0
        z = 0.0
        passed = false
    }

    /** Adds one event's movement; true when that movement should move the item. */
    fun add(dx: Double, dy: Double, dz: Double): Boolean {
        if (passed) return true
        x += dx
        y += dy
        z += dz
        if (x * x + y * y + z * z >= slopM * slopM) passed = true
        return false
    }
}

/**
 * Where a hand's drag was a moment ago. A hand jumps as its pinch opens, and that jump rides on the drag's last events, so the item
 * lands where it was [GardenConfig.HAND_RELEASE_REWIND_MS] before the release: the newest position at least that old, or the oldest
 * one kept when the drag was shorter. Plan meters; a ring of [capacity] positions, allocation-free until [at].
 */
class ReleaseRewind(private val capacity: Int = DEFAULT_CAPACITY) {
    private val times = LongArray(capacity)
    private val xs = DoubleArray(capacity)
    private val zs = DoubleArray(capacity)
    private var count = 0
    private var next = 0

    fun reset() {
        count = 0
        next = 0
    }

    fun record(tMs: Long, x: Double, z: Double) {
        times[next] = tMs
        xs[next] = x
        zs[next] = z
        next = (next + 1) % capacity
        if (count < capacity) count++
    }

    /** The position to land on for a release at [endMs], or null when nothing was recorded. */
    fun at(endMs: Long, rewindMs: Long = GardenConfig.HAND_RELEASE_REWIND_MS): Vec2? {
        if (count == 0) return null
        val cutoff = endMs - rewindMs
        var oldest = -1
        for (k in 1..count) {
            val i = (next - k + capacity) % capacity
            if (times[i] <= cutoff) return Vec2(xs[i], zs[i])
            oldest = i
        }
        return Vec2(xs[oldest], zs[oldest])
    }

    private companion object {
        /** About 180 ms at 90 Hz, twice the rewind. */
        const val DEFAULT_CAPACITY = 16
    }
}
