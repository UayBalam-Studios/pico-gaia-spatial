package com.uaybalam.gaia.core.tour

import com.uaybalam.gaia.core.tour.ControlKind.DRAG
import com.uaybalam.gaia.core.tour.ControlKind.FEET
import com.uaybalam.gaia.core.tour.ControlKind.PINCH
import com.uaybalam.gaia.core.tour.ControlKind.TRIGGER
import com.uaybalam.gaia.core.tour.ControlKind.TRIGGER_DRAG

/**
 * The tours' steps, in order. PlannerWindow's covers everything the window does, from its header to "Go to garden"; the garden's
 * covers the dock, setting up the site and each tool. Each step's words live in `strings.xml` under `tour_<id>_title`,
 * `tour_<id>_body` and, for "try it" steps, `tour_<id>_try` (UI-24). Every standard spatial input works (the client's ask,
 * 2026-11-23): the controls cards (`w_controls`, `g_controls`) teach tapping with the hands or a controller once, and the
 * other cards show at most one line of their own: dragging, or what works from where the user stands (the tester's ask, 2026-11-21).
 * The controller's buttons are shortcuts, with a card of their own after Select. Pinch support in the onboarding (2026-11-24): both
 * welcome cards say to look at a button and pinch, and the window tour lets the user practice a pinch and a pinch-and-drag on its
 * own cards, right after the controls card, before any real control. Every hand tip comes with the controller's beside it ([TAP],
 * [DRAGS]), and the "try it" lines name both. Pure.
 */
object Tours {
    /** How to tap, with hands and with a controller. */
    private val TAP = listOf(PINCH, TRIGGER)

    /** How to drag, with hands and with a controller. */
    private val DRAGS = listOf(DRAG, TRIGGER_DRAG)

    val WINDOW: List<TourStep> =
        listOf(
            TourStep("w_welcome", controls = TAP),
            TourStep("w_controls", layout = TourLayout.CONTROLS),
            practice("w_pinch", TourPractice.TAP, TAP),
            practice("w_drag", TourPractice.DRAG, DRAGS),
            TourStep("w_plan", TourTarget.PLAN_NAME, await = TourSignal.PLANS_OPENED),
            TourStep("w_plot", TourTarget.PLOT_CHIP, await = TourSignal.PLOT_OPENED),
            TourStep("w_undo", TourTarget.UNDO_REDO),
            TourStep("w_add", TourTarget.ADD_ITEMS, await = TourSignal.ADD_OPENED),
            TourStep("w_preview", TourTarget.MAIN_AREA, DRAGS, requires = setOf(TourCondition.MAIN_AREA)),
            TourStep("w_toolbar", TourTarget.VIEW_TOOLBAR, requires = setOf(TourCondition.MAIN_AREA)),
            TourStep("w_volume", controls = DRAGS, requires = setOf(TourCondition.VOLUME)),
            TourStep("w_summary", TourTarget.INSPECTOR, effect = TourEffect.SHOW_SUMMARY),
            TourStep("w_item", TourTarget.INSPECTOR),
            TourStep("w_shopping", TourTarget.SHOPPING, await = TourSignal.SHOPPING_OPENED),
            TourStep("w_plans", TourTarget.PLANS, await = TourSignal.PLANS_OPENED),
            TourStep("w_settings", TourTarget.SETTINGS, await = TourSignal.SETTINGS_OPENED),
            TourStep("w_footer", TourTarget.FOOTER),
            TourStep("w_garden", TourTarget.GO_TO_GARDEN),
            TourStep("w_done"),
        )

    val GARDEN: List<TourStep> =
        listOf(
            TourStep("g_welcome", controls = TAP),
            TourStep("g_controls", layout = TourLayout.CONTROLS),
            TourStep("g_dock", TourTarget.DOCK_PIN),
            TourStep("g_leave", TourTarget.DOCK_LEAVE),
            TourStep("g_chip", TourTarget.DOCK_ALIGN_CHIP),
            TourStep("g_undo", TourTarget.DOCK_UNDO_REDO),
            TourStep("g_map", TourTarget.DOCK_MAP),
            TourStep(
                "g_align",
                TourTarget.DOCK_CONTENT,
                await = TourSignal.ALIGNED,
                requires = setOf(TourCondition.NOT_ALIGNED),
            ),
            TourStep("g_add", TourTarget.RAIL_ADD, listOf(FEET), await = TourSignal.TOOL_ADD),
            TourStep("g_select", TourTarget.RAIL_SELECT, DRAGS, await = TourSignal.TOOL_SELECT),
            TourStep("g_buttons"),
            TourStep("g_measure", TourTarget.RAIL_MEASURE, listOf(FEET), await = TourSignal.TOOL_MEASURE),
            TourStep("g_boundary", TourTarget.RAIL_BOUNDARY, listOf(FEET), await = TourSignal.TOOL_BOUNDARY),
            TourStep("g_pins", TourTarget.RAIL_PINS, await = TourSignal.TOOL_PINS),
            TourStep("g_sun", TourTarget.RAIL_SUN, await = TourSignal.TOOL_SUN),
            TourStep("g_site", TourTarget.RAIL_SITE, await = TourSignal.TOOL_SITE),
            TourStep("g_safety"),
            TourStep("g_done"),
        )

    /** A card the user practices on, which moves on once they've done it. */
    private fun practice(id: String, practice: TourPractice, controls: List<ControlKind>) =
        TourStep(id, controls = controls, await = practice.signal, practice = practice)

    /** The garden tour's card about setting up the site, which points at the step card. */
    const val GARDEN_SETUP_STEP = "g_align"

    /**
     * Whether the step card shows (2026-11-27): not while the garden tour is still on the cards before its set-up card, so a first
     * visit reads the dock's cards first and then finds the steps in front of it, not two panels at once.
     */
    fun stepCardAllowed(state: TourState?): Boolean {
        if (state == null || state.tour != TourId.GARDEN) return true
        return state.index >= GARDEN.indexOfFirst { it.id == GARDEN_SETUP_STEP }
    }

    fun steps(tour: TourId): List<TourStep> =
        when (tour) {
            TourId.WINDOW -> WINDOW
            TourId.GARDEN -> GARDEN
        }
}
