package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.garden.Clearance
import com.uaybalam.gaia.core.garden.Clearances
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.rules.PlacementRules
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The plan's statuses (FR-20) and the selected item's clearance lines (FR-22). */
data class RulesState(
    val result: RulesResult = RulesResult.EMPTY,
    val clearanceUid: String? = null,
    val clearances: List<Clearance> = emptyList(),
)

/**
 * Keeps [RulesState] up to date: statuses after each content change, and clearances after that or a new selection (task 7). Both
 * run on `Dispatchers.Default`, and a change that arrives meanwhile replaces the run. App-scoped, because the window and the garden
 * show the same results.
 */
class PlanRules(
    private val plans: PlanSession,
    catalogs: CatalogSource,
    private val clock: Clock,
    scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(RulesState())
    val state: StateFlow<RulesState> = _state.asStateFlow()

    private data class Input(val items: List<PlacedItem>, val plot: Plot, val selected: String?, val catalog: Catalog)

    private var evaluated: Input? = null

    init {
        scope.launch {
            combine(plans.state, catalogs.state) { session, catalog ->
                val ready = (catalog as? CatalogState.Ready)?.catalog
                if (session.ready && ready != null) Input(session.plan.items, session.plan.plot, session.editor.selectedUid, ready) else null
            }.distinctUntilChanged().collectLatest { input -> input?.let { evaluate(it) } }
        }
    }

    private suspend fun evaluate(input: Input) {
        val plan = plans.state.value.plan
        val previous = evaluated
        val contentChanged = previous == null || previous.items != input.items || previous.plot != input.plot || previous.catalog != input.catalog
        val current = _state.value.result
        val next = withContext(Dispatchers.Default) { compute(plan, input, contentChanged, current) }
        evaluated = input
        _state.value = next
    }

    private fun compute(plan: Plan, input: Input, contentChanged: Boolean, current: RulesResult): RulesState {
        val result =
            if (contentChanged) {
                val started = clock.elapsedMs()
                PlacementRules.evaluate(plan, input.catalog).also {
                    val ms = clock.elapsedMs() - started
                    GaiaLog.evt("rules_evaluated", "items" to plan.items.size, "warnings" to it.warnings, "outside" to it.outside, "ms" to ms)
                }
            } else {
                current
            }
        val uid = input.selected ?: return RulesState(result)
        val lines = Clearances.of(plan, input.catalog, result, uid)
        GaiaLog.evt("clearance_shown", "uid" to uid, "n" to lines.size, "min" to lines.firstOrNull()?.distance)
        return RulesState(result, uid, lines)
    }
}
