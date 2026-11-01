package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.editor.UndoStack
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanTotals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The plan and what goes with it (§5.3): its undo stack, the editor's state, its totals and how it snaps. */
data class SessionState(
    val plan: Plan,
    val undo: UndoStack = UndoStack(),
    val editor: EditorState = EditorState(),
    val totals: PlanTotals = PlanTotals(plan.region, 0, 0, emptyList()),
    val snap: SnapSettings = SnapSettings.defaultFor(plan.units),
    val ready: Boolean = false,
)

/**
 * The app-scoped plan (§5.3). PlannerWindow and the garden read the same state, so a selection in one shows in the other,
 * and the Stage opening or closing touches none of it. It starts with an empty plan that isn't [SessionState.ready], until
 * `PlanLibrary` has read the saved one off Main. `SessionCoordinator` is its only writer. Main thread.
 */
class PlanSession(initial: Plan) {
    private val _state = MutableStateFlow(SessionState(initial))
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** When each placed item's `item_placed` was logged, for `item_entity_ready ms`. */
    val placedAtMs = HashMap<String, Long>()

    fun update(transform: (SessionState) -> SessionState) = _state.update(transform)
}
