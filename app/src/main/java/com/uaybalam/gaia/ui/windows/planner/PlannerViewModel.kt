package com.uaybalam.gaia.ui.windows.planner

import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.OpenSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What PlannerWindow shows in Phase 1. Everything else in it is static until later phases. */
data class PlannerUiState(
    val checklistVisible: Boolean = false,
    val openFailed: Boolean = false,
    val exitReminderPending: Boolean = false,
)

/** PlannerWindow's state and intents (§5.3). Main thread. */
class PlannerViewModel(private val session: GardenSession, scope: CoroutineScope) {
    val state: StateFlow<PlannerUiState> =
        session.state.map(::uiState).stateIn(scope, SharingStarted.Eagerly, uiState(session.state.value))

    fun onGoToGarden(source: OpenSource) = session.goToGarden(source)

    fun onChecklistReady() = session.acceptChecklist()

    fun onChecklistNotNow() = session.declineChecklist()

    fun onExitReminderShown() = session.onExitReminderShown()

    fun onOpenFailureShown() = session.onOpenFailureShown()

    fun onTryAgain() = session.retryOpen()

    private fun uiState(garden: GardenState) =
        PlannerUiState(
            checklistVisible = garden.checklistVisible,
            openFailed = garden.openFailed,
            exitReminderPending = garden.exitReminderPending,
        )
}
