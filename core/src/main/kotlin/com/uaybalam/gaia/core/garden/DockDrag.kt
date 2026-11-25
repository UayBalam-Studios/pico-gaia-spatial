package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Vec3

/**
 * Where a drag of the dock by its bar takes it (2026-11-24, the human's ask: it drags like any other Spatial UI window). [DockFollow]
 * keeps it within reach and turns it to face the user.
 *
 * A controller's ray carries the dock on the ray: it stays as far along the ray as where the ray took hold, and keeps the offset
 * from that point it had then, so the spot that was grabbed stays on the ray. A hand moves it with the hand, 1:1, once the hand has
 * left [GardenConfig.HAND_DRAG_SLOP_M] behind, so a pinch's wobble doesn't move it, and the release lands where the dock was
 * [GardenConfig.HAND_RELEASE_REWIND_MS] before it, without the jump of the pinch opening. A ray whose pose can't be read, or doesn't
 * point near the dock, moves it by the same deltas as a hand, with no dead zone.
 */
class DockDrag(private val slopM: Double = GardenConfig.HAND_DRAG_SLOP_M) {
    var active = false
        private set

    var input = PressInput.RAY
        private set

    /** Whether the ray carries it, rather than the drag's deltas. */
    var byRay = false
        private set

    /** Where the dock should be now, in Stage meters. */
    var toX = 0.0
        private set
    var toY = 0.0
        private set
    var toZ = 0.0
        private set

    private var grabT = 0.0
    private var offX = 0.0
    private var offY = 0.0
    private var offZ = 0.0
    private val slop = DragSlop(slopM)
    private val times = LongArray(REWIND_CAPACITY)
    private val xs = DoubleArray(REWIND_CAPACITY)
    private val ys = DoubleArray(REWIND_CAPACITY)
    private val zs = DoubleArray(REWIND_CAPACITY)
    private var count = 0
    private var next = 0

    /** The bar was taken with the dock at ([dockX], [dockY], [dockZ]); [rayFrom] and [rayDir] are the ray's, for a ray. */
    fun begin(input: PressInput, dockX: Double, dockY: Double, dockZ: Double, rayFrom: Vec3?, rayDir: Vec3?) {
        active = true
        this.input = input
        byRay = false
        slop.reset()
        count = 0
        next = 0
        toX = dockX
        toY = dockY
        toZ = dockZ
        if (input != PressInput.RAY || rayFrom == null || rayDir == null) return
        val length = rayDir.length()
        if (length <= 0.0) return
        val t = ((dockX - rayFrom.x) * rayDir.x + (dockY - rayFrom.y) * rayDir.y + (dockZ - rayFrom.z) * rayDir.z) / length
        if (t < DockConfig.DRAG_MIN_M) return
        val atX = rayFrom.x + rayDir.x / length * t
        val atY = rayFrom.y + rayDir.y / length * t
        val atZ = rayFrom.z + rayDir.z / length * t
        offX = dockX - atX
        offY = dockY - atY
        offZ = dockZ - atZ
        if (offX * offX + offY * offY + offZ * offZ > DockConfig.DRAG_RAY_MAX_OFF_M * DockConfig.DRAG_RAY_MAX_OFF_M) return
        grabT = t
        byRay = true
    }

    /**
     * One drag event at [tMs]: the per-event deltas ([dxM], [dyM], [dzM], Stage meters), the ray now, and where the dock is now
     * ([dockX], [dockY], [dockZ], after [DockFollow] kept it within reach). True when the dock should go to [toX], [toY], [toZ].
     */
    fun move(
        tMs: Long,
        dxM: Double,
        dyM: Double,
        dzM: Double,
        rayFrom: Vec3?,
        rayDir: Vec3?,
        dockX: Double,
        dockY: Double,
        dockZ: Double,
    ): Boolean {
        if (!active) return false
        val length = rayDir?.length() ?: 0.0
        if (byRay && rayFrom != null && rayDir != null && length > 0.0) {
            toX = rayFrom.x + rayDir.x / length * grabT + offX
            toY = rayFrom.y + rayDir.y / length * grabT + offY
            toZ = rayFrom.z + rayDir.z / length * grabT + offZ
            return true
        }
        // The event that leaves the dead zone behind moves it by its own delta.
        if (input != PressInput.RAY && !slop.add(dxM, dyM, dzM) && !slop.passed) return false
        toX = dockX + dxM
        toY = dockY + dyM
        toZ = dockZ + dzM
        if (input != PressInput.RAY) record(tMs)
        return true
    }

    /**
     * The drag ended at [endMs]. For a hand, the place the dock was [GardenConfig.HAND_RELEASE_REWIND_MS] before is in [toX], [toY],
     * [toZ], and the result is true when that's somewhere else than the latest one.
     */
    fun end(endMs: Long): Boolean {
        if (!active) return false
        active = false
        if (input == PressInput.RAY || count == 0) return false
        val cutoff = endMs - GardenConfig.HAND_RELEASE_REWIND_MS
        val latest = (next - 1 + REWIND_CAPACITY) % REWIND_CAPACITY
        var pick = -1
        for (k in 1..count) {
            val i = (next - k + REWIND_CAPACITY) % REWIND_CAPACITY
            pick = i
            if (times[i] <= cutoff) break
        }
        if (pick == latest) return false
        toX = xs[pick]
        toY = ys[pick]
        toZ = zs[pick]
        return true
    }

    /** Lets go without a release: the dock stays where it is. */
    fun cancel() {
        active = false
    }

    private fun record(tMs: Long) {
        times[next] = tMs
        xs[next] = toX
        ys[next] = toY
        zs[next] = toZ
        next = (next + 1) % REWIND_CAPACITY
        if (count < REWIND_CAPACITY) count++
    }

    private companion object {
        /** About 180 ms at 90 Hz, twice the rewind, as `ReleaseRewind`. */
        const val REWIND_CAPACITY = 16
    }
}
