package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.config.TourConfig
import com.uaybalam.gaia.core.garden.AlignmentFlow
import com.uaybalam.gaia.core.tour.TourCondition
import com.uaybalam.gaia.core.tour.TourEffect
import com.uaybalam.gaia.core.tour.TourEnd
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.core.tour.TourReducer
import com.uaybalam.gaia.core.tour.TourResult
import com.uaybalam.gaia.core.tour.TourSignal
import com.uaybalam.gaia.core.tour.TourState
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch

/**
 * The first-time tours: PlannerWindow's, which starts by itself the first time the window shows, and the garden's, which starts the
 * first time the dock appears. Each runs until Next on its last card or Skip tour, and then doesn't start by itself again; Settings
 * → Help and the Site tool start them again. "Try it" steps move on when the user opens their pane or tool, and the garden's set-up
 * step when the plan aligns. Opening the garden ends the window tour; leaving the garden ends the garden's without marking it done.
 * [TourReducer] holds the rules; this logs its `tour_*` events and keeps the "done" flags in Settings. Main thread.
 */
class TourSession(
    private val settings: SettingsSession,
    private val garden: GardenSession,
    private val plans: PlanSession,
    private val panes: InspectorPanes,
    display: IndoorDisplay,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<TourState?>(null)

    /** The running tour, or null. */
    val state: StateFlow<TourState?> = _state.asStateFlow()

    /** What holds now for the steps' conditions (TourCondition). */
    val context: StateFlow<Set<TourCondition>> =
        combine(display.inVolume, garden.state, plans.state) { inVolume, g, p ->
            buildSet {
                add(if (inVolume) TourCondition.VOLUME else TourCondition.MAIN_AREA)
                if (!AlignmentFlow.canEdit(g.align, p.plan)) add(TourCondition.NOT_ALIGNED)
            }
        }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, setOf(TourCondition.MAIN_AREA, TourCondition.NOT_ALIGNED))

    private val _controlsShown = MutableStateFlow(false)

    /** Settings → Help → Controls is open in PlannerWindow. */
    val controlsShown: StateFlow<Boolean> = _controlsShown.asStateFlow()

    private var windowAsked = false
    private var autoStart: Job? = null

    init {
        // Panes the header opens are the window's "try it" signals.
        scope.launch {
            panes.pane.drop(1).collect { pane -> paneSignal(pane)?.let(::signal) }
        }
        // Tools the user picks on the dock's rail are the garden's, not the ones a selection or the end of set-up opens.
        scope.launch {
            garden.toolChosen.collect { tool -> toolSignal(tool)?.let(::signal) }
        }
        scope.launch {
            garden.dockShown.collect { onDockShown() }
        }
        // The plan aligning finishes the set-up step; other changes to the conditions pass over steps that no longer apply.
        scope.launch {
            context.drop(1).collect { now ->
                if (TourCondition.NOT_ALIGNED !in now) signal(TourSignal.ALIGNED)
                _state.value?.let { apply(TourReducer.recheck(it, now)) }
            }
        }
        // The garden opening ends the window tour and, the first time, starts its own; leaving ends the garden's.
        scope.launch {
            garden.state.map { it.stageOpen }.distinctUntilChanged().drop(1).collect { open ->
                autoStart?.cancel()
                val running = _state.value
                if (open) {
                    if (running?.tour == TourId.WINDOW) end(running, TourReducer.replace(running))
                } else if (running?.tour == TourId.GARDEN) {
                    end(running, TourReducer.replace(running))
                }
            }
        }
    }

    /** PlannerWindow's first composition: the window tour starts by itself once, after Settings are read, if it never finished. */
    fun onWindowShown() {
        if (windowAsked) return
        windowAsked = true
        autoStart(TourId.WINDOW)
    }

    /**
     * The dock was placed in front of the user: the garden's tour starts by itself if it never finished, once the site is set up
     * (2026-11-27, headset feedback: starting with the dock hid the step card and put the tour's first card on the dock mid-set-up).
     */
    private fun onDockShown() = autoStart(TourId.GARDEN)

    /** Settings → Help, the Site tool or DBG `tour start`: runs [tour] from its first card, ending any other. */
    fun start(tour: TourId) {
        autoStart?.cancel()
        _state.value?.let { end(it, TourReducer.replace(it)) }
        apply(TourReducer.start(tour, context.value, auto = false))
    }

    fun next() {
        _state.value?.let { apply(TourReducer.next(it, context.value)) }
    }

    fun back() {
        _state.value?.let { apply(TourReducer.back(it, context.value)) }
    }

    fun skip() {
        _state.value?.let { apply(TourReducer.skip(it)) }
    }

    /** A practice card's target was pinched, or its slider dragged to the end (or DBG `tour practice_tap|practice_drag`). */
    fun practice(done: TourSignal) {
        GaiaLog.evt("tour_practice", "done" to done.name.lowercase())
        signal(done)
    }

    /** Settings → Help → Controls, or DBG `tour controls`. */
    fun showControls() {
        _controlsShown.value = true
        GaiaLog.evt("controls_shown")
    }

    fun closeControls() {
        _controlsShown.value = false
    }

    /** Settings → Help → "Garden tour on my next visit". */
    fun setGardenTourDue(due: Boolean) = settings.setTourDone(TourId.GARDEN, !due)

    /** DBG `tour reset`: both tours start by themselves again. */
    fun resetDone() {
        TourId.entries.forEach { settings.setTourDone(it, false) }
        windowAsked = false
    }

    /** DBG `tour done`: neither starts by itself, for scripted passes after `pm clear`; a running one ends. */
    fun markAllDone() {
        autoStart?.cancel()
        _state.value?.let { end(it, TourReducer.replace(it)) }
        TourId.entries.forEach { settings.setTourDone(it, true) }
    }

    private fun autoStart(tour: TourId) {
        autoStart?.cancel()
        autoStart =
            scope.launch {
                settings.loaded.first { it }
                if (settings.state.value.tourDone(tour)) return@launch
                // The site's set-up has its own card in front of the user, so the garden's tour waits until the plan can be edited.
                if (tour == TourId.GARDEN) context.first { TourCondition.NOT_ALIGNED !in it }
                delay(TourConfig.AUTO_START_DELAY_MS)
                val wanted = if (tour == TourId.GARDEN) garden.state.value.stageOpen else !garden.state.value.stageOpen
                if (!wanted || _state.value != null || settings.state.value.tourDone(tour)) return@launch
                apply(TourReducer.start(tour, context.value, auto = true))
            }
    }

    private fun signal(signal: TourSignal) {
        _state.value?.let { apply(TourReducer.signal(it, signal, context.value)) }
    }

    private fun end(state: TourState, result: TourResult) {
        // The window tour counts as seen once the garden takes over; a garden tour left halfway starts again next visit.
        val done = result.ended == TourEnd.FINISHED || result.ended == TourEnd.SKIPPED || state.tour == TourId.WINDOW
        apply(result, done)
    }

    private fun apply(result: TourResult, markDone: Boolean? = null) {
        val before = _state.value
        result.events.forEach(GaiaLog::emit)
        _state.value = result.state
        if (result.ended != null && before != null) {
            val done = markDone ?: (result.ended == TourEnd.FINISHED || result.ended == TourEnd.SKIPPED)
            if (done) settings.setTourDone(before.tour, true)
        }
        when (result.entered?.effect) {
            TourEffect.SHOW_SUMMARY -> panes.show(InspectorPane.SUMMARY)
            null -> Unit
        }
    }

    private fun paneSignal(pane: InspectorPane): TourSignal? =
        when (pane) {
            InspectorPane.PLANS -> TourSignal.PLANS_OPENED
            InspectorPane.PLOT -> TourSignal.PLOT_OPENED
            InspectorPane.ADD -> TourSignal.ADD_OPENED
            InspectorPane.SHOPPING -> TourSignal.SHOPPING_OPENED
            InspectorPane.SETTINGS -> TourSignal.SETTINGS_OPENED
            InspectorPane.SUMMARY -> null
        }

    private fun toolSignal(tool: DockTool): TourSignal? =
        when (tool) {
            DockTool.ADD -> TourSignal.TOOL_ADD
            DockTool.SELECT -> TourSignal.TOOL_SELECT
            DockTool.MEASURE -> TourSignal.TOOL_MEASURE
            DockTool.BOUNDARY -> TourSignal.TOOL_BOUNDARY
            DockTool.PINS -> TourSignal.TOOL_PINS
            DockTool.SUN -> TourSignal.TOOL_SUN
            DockTool.SITE -> TourSignal.TOOL_SITE
            DockTool.PROBES -> null
        }
}
