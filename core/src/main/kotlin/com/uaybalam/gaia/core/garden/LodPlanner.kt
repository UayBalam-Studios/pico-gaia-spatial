package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem

/** How an item draws by its distance from the user (FR-29): the model, its `PH_` box, or nothing. */
enum class LodState { NEAR, PH, HIDDEN }

/** The states after one evaluation; [changed] says whether any item's state changed, [countsChanged] whether `lod_state` should log. */
class LodResult(val states: Map<String, LodState>, val near: Int, val ph: Int, val hidden: Int, val changed: Boolean, val countsChanged: Boolean)

/**
 * Item LOD with hysteresis (FR-29): an item goes to the farther state at the threshold + half of `LOD_HYST_M` and comes back at
 * the threshold − half, so it can't flicker at the edge. Pure apart from the states it remembers.
 */
class LodPlanner {
    private var states: Map<String, LodState> = emptyMap()
    private var near = 0
    private var ph = 0
    private var hidden = 0

    fun evaluate(items: List<PlacedItem>, user: Vec2): LodResult {
        val next = HashMap<String, LodState>(items.size)
        val counts = IntArray(LodState.entries.size)
        for (item in items) {
            val state = next(states[item.uid] ?: LodState.NEAR, item.position.distanceTo(user))
            next[item.uid] = state
            counts[state.ordinal]++
        }
        val changed = next != states
        val countsChanged =
            counts[LodState.NEAR.ordinal] != near || counts[LodState.PH.ordinal] != ph || counts[LodState.HIDDEN.ordinal] != hidden
        if (changed) states = next
        near = counts[LodState.NEAR.ordinal]
        ph = counts[LodState.PH.ordinal]
        hidden = counts[LodState.HIDDEN.ordinal]
        return LodResult(states, near, ph, hidden, changed, countsChanged)
    }

    fun reset() {
        states = emptyMap()
        near = 0
        ph = 0
        hidden = 0
    }

    companion object {
        private const val HALF_HYST_M = GardenConfig.LOD_HYST_M / 2

        fun next(current: LodState, distanceM: Double): LodState =
            when {
                distanceM > GardenConfig.RENDER_RADIUS_M + HALF_HYST_M -> LodState.HIDDEN
                current == LodState.HIDDEN && distanceM >= GardenConfig.RENDER_RADIUS_M - HALF_HYST_M -> LodState.HIDDEN
                distanceM > GardenConfig.LOD_DIST_M + HALF_HYST_M -> LodState.PH
                current != LodState.NEAR && distanceM >= GardenConfig.LOD_DIST_M - HALF_HYST_M -> LodState.PH
                else -> LodState.NEAR
            }
    }
}
