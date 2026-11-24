package com.uaybalam.gaia.core.tour

import com.uaybalam.gaia.core.tour.ControlKind.DRAG
import com.uaybalam.gaia.core.tour.ControlKind.FEET

/**
 * The tours' steps, in order. PlannerWindow's covers everything the window does, from its header to "Go to garden"; the garden's
 * covers the dock, setting up the site and each tool. Each step's words live in `strings.xml` under `tour_<id>_title`,
 * `tour_<id>_body` and, for "try it" steps, `tour_<id>_try` (UI-24). Every standard spatial input works (the client's ask,
 * 2026-11-23): the controls cards (`w_controls`, `g_controls`) teach tapping with the hands, a controller or a mouse once, and the
 * other cards show at most one line of their own: dragging, or what works from where the user stands (the tester's ask, 2026-11-21).
 * The controller's buttons are shortcuts, with a card of their own after Select. Pure.
 */
object Tours {
    val WINDOW: List<TourStep> =
        listOf(
            TourStep("w_welcome"),
            TourStep("w_controls", layout = TourLayout.CONTROLS),
            TourStep("w_plan", TourTarget.PLAN_NAME, await = TourSignal.PLANS_OPENED),
            TourStep("w_plot", TourTarget.PLOT_CHIP, await = TourSignal.PLOT_OPENED),
            TourStep("w_undo", TourTarget.UNDO_REDO),
            TourStep("w_add", TourTarget.ADD_ITEMS, await = TourSignal.ADD_OPENED),
            TourStep("w_preview", TourTarget.MAIN_AREA, listOf(DRAG), requires = setOf(TourCondition.MAIN_AREA)),
            TourStep("w_toolbar", TourTarget.VIEW_TOOLBAR, requires = setOf(TourCondition.MAIN_AREA)),
            TourStep("w_volume", controls = listOf(DRAG), requires = setOf(TourCondition.VOLUME)),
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
            TourStep("g_welcome"),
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
            TourStep("g_select", TourTarget.RAIL_SELECT, listOf(DRAG), await = TourSignal.TOOL_SELECT),
            TourStep("g_buttons"),
            TourStep("g_measure", TourTarget.RAIL_MEASURE, listOf(FEET), await = TourSignal.TOOL_MEASURE),
            TourStep("g_boundary", TourTarget.RAIL_BOUNDARY, listOf(FEET), await = TourSignal.TOOL_BOUNDARY),
            TourStep("g_pins", TourTarget.RAIL_PINS, await = TourSignal.TOOL_PINS),
            TourStep("g_sun", TourTarget.RAIL_SUN, await = TourSignal.TOOL_SUN),
            TourStep("g_site", TourTarget.RAIL_SITE, await = TourSignal.TOOL_SITE),
            TourStep("g_safety"),
            TourStep("g_done"),
        )

    fun steps(tour: TourId): List<TourStep> =
        when (tour) {
            TourId.WINDOW -> WINDOW
            TourId.GARDEN -> GARDEN
        }
}
