package com.uaybalam.gaia.core.tour

import com.uaybalam.gaia.core.tour.ControlKind.FEET
import com.uaybalam.gaia.core.tour.ControlKind.KEYS
import com.uaybalam.gaia.core.tour.ControlKind.PINCH
import com.uaybalam.gaia.core.tour.ControlKind.PINCH_DRAG
import com.uaybalam.gaia.core.tour.ControlKind.TRIGGER
import com.uaybalam.gaia.core.tour.ControlKind.TRIGGER_DRAG

/**
 * The tours' steps, in order. PlannerWindow's covers everything the window does, from its header to "Go to garden"; the garden's
 * covers the dock, setting up the site and each tool. Each step's words live in `strings.xml` under `tour_<id>_title`,
 * `tour_<id>_body` and, for "try it" steps, `tour_<id>_try` (UI-24). Pure.
 */
object Tours {
    val WINDOW: List<TourStep> =
        listOf(
            TourStep("w_welcome"),
            TourStep("w_controls", layout = TourLayout.CONTROLS),
            TourStep("w_plan", TourTarget.PLAN_NAME, listOf(PINCH, TRIGGER), await = TourSignal.PLANS_OPENED),
            TourStep("w_plot", TourTarget.PLOT_CHIP, listOf(PINCH, TRIGGER), await = TourSignal.PLOT_OPENED),
            TourStep("w_undo", TourTarget.UNDO_REDO, listOf(PINCH, KEYS)),
            TourStep("w_add", TourTarget.ADD_ITEMS, listOf(PINCH, TRIGGER), await = TourSignal.ADD_OPENED),
            TourStep("w_preview", TourTarget.MAIN_AREA, listOf(PINCH, PINCH_DRAG, TRIGGER_DRAG), requires = setOf(TourCondition.MAIN_AREA)),
            TourStep("w_toolbar", TourTarget.VIEW_TOOLBAR, listOf(PINCH, TRIGGER), requires = setOf(TourCondition.MAIN_AREA)),
            TourStep("w_volume", controls = listOf(PINCH, PINCH_DRAG), requires = setOf(TourCondition.VOLUME)),
            TourStep("w_summary", TourTarget.INSPECTOR, listOf(PINCH, TRIGGER), effect = TourEffect.SHOW_SUMMARY),
            TourStep("w_item", TourTarget.INSPECTOR, listOf(PINCH, KEYS)),
            TourStep("w_shopping", TourTarget.SHOPPING, listOf(PINCH, TRIGGER), await = TourSignal.SHOPPING_OPENED),
            TourStep("w_plans", TourTarget.PLANS, listOf(PINCH, TRIGGER), await = TourSignal.PLANS_OPENED),
            TourStep("w_settings", TourTarget.SETTINGS, listOf(PINCH, TRIGGER), await = TourSignal.SETTINGS_OPENED),
            TourStep("w_footer", TourTarget.FOOTER, listOf(PINCH)),
            TourStep("w_garden", TourTarget.GO_TO_GARDEN, listOf(PINCH, TRIGGER, KEYS)),
            TourStep("w_done"),
        )

    val GARDEN: List<TourStep> =
        listOf(
            TourStep("g_welcome"),
            TourStep("g_controls", layout = TourLayout.CONTROLS),
            TourStep("g_dock", TourTarget.DOCK_PIN, listOf(PINCH, TRIGGER)),
            TourStep("g_leave", TourTarget.DOCK_LEAVE, listOf(PINCH, TRIGGER)),
            TourStep("g_chip", TourTarget.DOCK_ALIGN_CHIP),
            TourStep("g_undo", TourTarget.DOCK_UNDO_REDO, listOf(PINCH, TRIGGER)),
            TourStep("g_map", TourTarget.DOCK_MAP),
            TourStep(
                "g_align",
                TourTarget.DOCK_CONTENT,
                listOf(PINCH, TRIGGER, FEET),
                await = TourSignal.ALIGNED,
                requires = setOf(TourCondition.NOT_ALIGNED),
            ),
            TourStep("g_add", TourTarget.RAIL_ADD, listOf(PINCH, FEET), await = TourSignal.TOOL_ADD),
            TourStep("g_select", TourTarget.RAIL_SELECT, listOf(PINCH, PINCH_DRAG, TRIGGER_DRAG), await = TourSignal.TOOL_SELECT),
            TourStep("g_measure", TourTarget.RAIL_MEASURE, listOf(PINCH, FEET), await = TourSignal.TOOL_MEASURE),
            TourStep("g_boundary", TourTarget.RAIL_BOUNDARY, listOf(PINCH, FEET), await = TourSignal.TOOL_BOUNDARY),
            TourStep("g_pins", TourTarget.RAIL_PINS, listOf(PINCH, TRIGGER), await = TourSignal.TOOL_PINS),
            TourStep("g_sun", TourTarget.RAIL_SUN, listOf(PINCH, TRIGGER), await = TourSignal.TOOL_SUN),
            TourStep("g_site", TourTarget.RAIL_SITE, listOf(PINCH, FEET), await = TourSignal.TOOL_SITE),
            TourStep("g_safety"),
            TourStep("g_done"),
        )

    fun steps(tour: TourId): List<TourStep> =
        when (tour) {
            TourId.WINDOW -> WINDOW
            TourId.GARDEN -> GARDEN
        }
}
