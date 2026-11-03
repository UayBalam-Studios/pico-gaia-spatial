package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.editor.DeselectReason
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Which pane the Inspector shows beside Summary and the Item pane (UI-01). */
enum class InspectorPane {
    SUMMARY,
    PLOT,
    PLANS,
    SETTINGS,
    ADD,
    SHOPPING;

    /** Plot, Plans and Settings stay up over a selection; Add and Shopping give way to the Item pane and come back when it closes. */
    val overItems: Boolean
        get() = this == PLOT || this == PLANS || this == SETTINGS
}

/**
 * The Inspector's open pane (UI-01, UI-02), app-scoped so it outlives the window's composition and DBG `pane` reaches it. The header's
 * buttons open a pane (which deselects) or close the one on screen; the Item pane covers Add and Shopping while an item is selected.
 * Leaving the Add pane ends what it armed (FR-40); opening Shopping logs `shopping_opened types total` (FR-38). Main thread.
 */
class InspectorPanes(private val plans: PlanSession, private val coordinator: SessionCoordinator) {
    private val _pane = MutableStateFlow(InspectorPane.SUMMARY)

    val pane: StateFlow<InspectorPane> = _pane.asStateFlow()

    /** The pane on screen, which the header shows as selected: the Item pane covers Add and Shopping (UI-02). */
    fun shown(itemShown: Boolean): InspectorPane {
        val open = _pane.value
        return if (itemShown && !open.overItems) InspectorPane.SUMMARY else open
    }

    /** A header button, the name button or the plot chip: opens [target] with nothing selected. */
    fun show(target: InspectorPane) {
        leave(target)
        _pane.value = target
        coordinator.edit(EditorIntent.Deselect(DeselectReason.CANCEL), canEdit = true, user = null)
        if (target == InspectorPane.SHOPPING) {
            val totals = plans.state.value.totals
            GaiaLog.evt("shopping_opened", "types" to totals.rows.size, "total" to totals.total)
        }
    }

    /** A header button opens its pane, or closes it when it's the one on screen (UI-02). */
    fun toggle(target: InspectorPane) {
        if (shown(itemShown()) == target) backToSummary() else show(target)
    }

    /** A pane's back button (UI-01). */
    fun backToSummary() {
        leave(InspectorPane.SUMMARY)
        _pane.value = InspectorPane.SUMMARY
    }

    /** A pinch on an item, or a Summary row: the Item pane shows, over Add or Shopping, or instead of Plot, Plans or Settings. */
    fun showItem() {
        if (_pane.value.overItems) _pane.value = InspectorPane.SUMMARY
    }

    private fun itemShown(): Boolean {
        val state = plans.state.value
        return state.editor.selectedUid?.let(state.plan::item) != null
    }

    private fun leave(next: InspectorPane) {
        if (_pane.value == InspectorPane.ADD && next != InspectorPane.ADD && plans.state.value.editor.mode is EditorMode.Armed) {
            coordinator.edit(EditorIntent.EndTool, canEdit = true, user = null)
        }
    }
}
