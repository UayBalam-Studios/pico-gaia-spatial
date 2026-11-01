package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.config.SaveConfig
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.log.GaiaLog
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Autosave (FR-34): [SaveConfig.DEBOUNCE_MS] after the last change to the plan, and at once from [flush] when the Stage closes
 * or a container goes to the background. A failed save asks for the snackbar, and the next change tries again (F13). Main
 * thread; [write] does the disk work off it.
 */
class AutoSaver(
    private val plans: PlanSession,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val write: suspend (Plan) -> Int,
) {
    private val lock = Mutex()
    private var saved: Plan? = null
    private var timer: Job? = null
    private var watcher: Job? = null

    private val _saveFailed = MutableStateFlow(false)

    /** True until PlannerWindow has shown the "Couldn't save" snackbar. */
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    /** Starts watching once a plan has opened, so the empty one launch starts with is never saved. */
    fun start() {
        if (watcher != null) return
        watcher =
            scope.launch {
                plans.state.map { it.plan }.distinctUntilChanged { a, b -> a === b }.collect(::onPlanChanged)
            }
    }

    /** [plan] matches what's on disk: it was just opened or written, so it needs no save. */
    fun markSaved(plan: Plan) {
        timer?.cancel()
        timer = null
        saved = plan
    }

    /** Saves the plan now if it has changed since the last save, and waits for that to finish. */
    suspend fun flush() {
        timer?.cancel()
        timer = null
        lock.withLock {
            val plan = plans.state.value.plan
            if (plan === saved || !plans.state.value.ready) return
            val started = clock.elapsedMs()
            try {
                val bytes = write(plan)
                saved = plan
                GaiaLog.evt("plan_saved", "id" to plan.id, "ms" to clock.elapsedMs() - started, "bytes" to bytes)
            } catch (e: IOException) {
                GaiaLog.evt("plan_save_failed", "id" to plan.id, "reason" to e.javaClass.simpleName)
                _saveFailed.value = true
            }
        }
    }

    fun onSaveFailureShown() {
        _saveFailed.value = false
    }

    private fun onPlanChanged(plan: Plan) {
        if (plan === saved) return
        timer?.cancel()
        timer =
            scope.launch {
                delay(SaveConfig.DEBOUNCE_MS)
                timer = null
                flush()
            }
    }
}
