package com.uaybalam.gaia.ui.stage.garden

import com.uaybalam.gaia.domain.CloseReason
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GardenState
import com.uaybalam.gaia.domain.NoticeKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the dock and the notice panel show in Phase 1. */
data class GardenUiState(
    val groundChecked: Boolean = false,
    val dockPinned: Boolean = false,
    val notice: NoticeKey? = null,
)

/** GardenStage's state and intents (§5.3). Main thread. */
class GardenViewModel(private val session: GardenSession, scope: CoroutineScope) {
    val state: StateFlow<GardenUiState> =
        session.state.map(::uiState).stateIn(scope, SharingStarted.Eagerly, uiState(session.state.value))

    fun onLeave() = session.leaveGarden(CloseReason.USER)

    fun onTogglePin() = session.setDockPinned(!session.state.value.dockPinned)

    fun onRaise() = session.groundUp()

    fun onLower() = session.groundDown()

    fun onLooksRight() = session.groundOk()

    fun onGroundCheck() = session.groundCheckAgain()

    fun onDockPinched(pinching: Boolean) {
        session.dockBusy = pinching
    }

    fun onDockMeasured(widthDp: Float) {
        session.dockPanelWidthDp = widthDp
    }

    private fun uiState(garden: GardenState) =
        GardenUiState(
            groundChecked = garden.groundChecked,
            dockPinned = garden.dockPinned,
            notice = garden.notice,
        )
}
