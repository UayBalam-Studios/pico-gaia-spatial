package com.uaybalam.gaia.domain

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.AlignTransform
import com.uaybalam.gaia.core.garden.GroundModel
import com.uaybalam.gaia.core.garden.GroundPlane
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.data.ground.FlatGroundSource
import com.uaybalam.gaia.data.ground.GroundSource
import com.uaybalam.gaia.data.ground.StagePlane
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the ground source says (FR-08): [autoDy] holds only the items that aren't at groundY, and it isn't saved. */
data class GroundState(
    val kind: String = FlatGroundSource.kind,
    val detect: Boolean = true,
    val floors: Int = 0,
    val autoDy: Map<String, Double> = emptyMap(),
) {
    /** Whether the Site panel's Detect ground row shows (UI-18). */
    val canDetect: Boolean get() = kind != FlatGroundSource.kind
}

/**
 * Floor planes while the garden is open (FR-08): each item's `autoDy`, recomputed off the main thread when the planes, the
 * alignment or the items change. In `GROUND_MODE = FLAT` its source has no planes and every item is at groundY. App-scoped.
 */
class GroundSession(
    private val plans: PlanSession,
    private val scope: CoroutineScope,
    private val sourceFor: () -> GroundSource,
) {
    private data class Input(val planes: List<StagePlane>, val transform: AlignTransform?, val detect: Boolean, val items: List<PlacedItem>)

    private val _state = MutableStateFlow(GroundState())
    val state: StateFlow<GroundState> = _state.asStateFlow()
    private val transform = MutableStateFlow<AlignTransform?>(null)
    private val detect = MutableStateFlow(true)
    private var source: GroundSource? = null
    private var space: Entity? = null
    private var job: Job? = null

    fun start() {
        stop()
        val chosen = sourceFor()
        source = chosen
        chosen.space = space
        _state.update { it.copy(kind = chosen.kind) }
        GaiaLog.evt("ground_mode", "mode" to chosen.kind)
        chosen.start()
        job =
            scope.launch {
                combine(chosen.planes, transform, detect, plans.state.map { it.plan.items }.distinctUntilChanged(), ::Input)
                    .collectLatest { input ->
                        val (floors, autoDy) = withContext(Dispatchers.Default) { compute(input) }
                        if (floors != _state.value.floors) GaiaLog.evt("ground_planes", "count" to floors)
                        _state.update { it.copy(floors = floors, autoDy = autoDy) }
                    }
            }
    }

    fun stop() {
        job?.cancel()
        job = null
        source?.stop()
        source = null
        _state.update { it.copy(floors = 0, autoDy = emptyMap()) }
    }

    /** DBG `ground_mode`: swaps the source, right away if the garden is open. */
    fun onSourceChanged() {
        if (source != null) start()
    }

    fun setDetect(on: Boolean) {
        detect.value = on
        _state.update { it.copy(detect = on) }
    }

    fun setTransform(next: AlignTransform?) {
        transform.value = next
    }

    fun setSpace(next: Entity?) {
        space = next
        source?.space = next
    }

    private fun compute(input: Input): Pair<Int, Map<String, Double>> {
        val align = input.transform
        if (align == null || !input.detect) return 0 to emptyMap()
        val planes =
            input.planes.map { plane ->
                GroundPlane(plane.outline.map { AlignMath.toPlan(align, it) }, plane.y, plane.semanticFloor, plane.facesUp)
            }
        val floors = planes.count { GroundModel.isFloor(it, align.groundY) }
        val autoDy =
            input.items.mapNotNull { item ->
                val dy = GroundModel.autoDy(item.position, planes, align.groundY)
                if (abs(dy) > TINY_M) item.uid to dy else null
            }.toMap()
        return floors to autoDy
    }

    private companion object {
        const val TINY_M = 1e-6
    }
}
