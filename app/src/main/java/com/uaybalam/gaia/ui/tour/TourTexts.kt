package com.uaybalam.gaia.ui.tour

import com.uaybalam.gaia.R
import com.uaybalam.gaia.core.tour.ControlKind
import com.uaybalam.gaia.core.tour.TourStep

/** A step's words in `strings.xml` (UI-24): its title and body, and the "try it" line for steps that wait. */
data class TourTexts(val title: Int, val body: Int, val tryIt: Int? = null) {
    companion object {
        /** [step]'s words; every step in `Tours` has them (TourTextsTest). */
        fun of(step: TourStep): TourTexts =
            when (step.id) {
                "w_welcome" -> TourTexts(R.string.tour_w_welcome_title, R.string.tour_w_welcome_body)
                "w_controls" -> TourTexts(R.string.tour_w_controls_title, R.string.tour_w_controls_body)
                "w_pinch" -> TourTexts(R.string.tour_w_pinch_title, R.string.tour_w_pinch_body, R.string.tour_w_pinch_try)
                "w_drag" -> TourTexts(R.string.tour_w_drag_title, R.string.tour_w_drag_body, R.string.tour_w_drag_try)
                "w_plan" -> TourTexts(R.string.tour_w_plan_title, R.string.tour_w_plan_body, R.string.tour_w_plan_try)
                "w_plot" -> TourTexts(R.string.tour_w_plot_title, R.string.tour_w_plot_body, R.string.tour_w_plot_try)
                "w_undo" -> TourTexts(R.string.tour_w_undo_title, R.string.tour_w_undo_body)
                "w_add" -> TourTexts(R.string.tour_w_add_title, R.string.tour_w_add_body, R.string.tour_w_add_try)
                "w_preview" -> TourTexts(R.string.tour_w_preview_title, R.string.tour_w_preview_body)
                "w_toolbar" -> TourTexts(R.string.tour_w_toolbar_title, R.string.tour_w_toolbar_body)
                "w_volume" -> TourTexts(R.string.tour_w_volume_title, R.string.tour_w_volume_body)
                "w_summary" -> TourTexts(R.string.tour_w_summary_title, R.string.tour_w_summary_body)
                "w_item" -> TourTexts(R.string.tour_w_item_title, R.string.tour_w_item_body)
                "w_shopping" -> TourTexts(R.string.tour_w_shopping_title, R.string.tour_w_shopping_body, R.string.tour_w_shopping_try)
                "w_plans" -> TourTexts(R.string.tour_w_plans_title, R.string.tour_w_plans_body, R.string.tour_w_plans_try)
                "w_settings" -> TourTexts(R.string.tour_w_settings_title, R.string.tour_w_settings_body, R.string.tour_w_settings_try)
                "w_footer" -> TourTexts(R.string.tour_w_footer_title, R.string.tour_w_footer_body)
                "w_garden" -> TourTexts(R.string.tour_w_garden_title, R.string.tour_w_garden_body)
                "w_done" -> TourTexts(R.string.tour_w_done_title, R.string.tour_w_done_body)
                "g_welcome" -> TourTexts(R.string.tour_g_welcome_title, R.string.tour_g_welcome_body)
                "g_controls" -> TourTexts(R.string.tour_g_controls_title, R.string.tour_g_controls_body)
                "g_dock" -> TourTexts(R.string.tour_g_dock_title, R.string.tour_g_dock_body)
                "g_leave" -> TourTexts(R.string.tour_g_leave_title, R.string.tour_g_leave_body)
                "g_chip" -> TourTexts(R.string.tour_g_chip_title, R.string.tour_g_chip_body)
                "g_undo" -> TourTexts(R.string.tour_g_undo_title, R.string.tour_g_undo_body)
                "g_map" -> TourTexts(R.string.tour_g_map_title, R.string.tour_g_map_body)
                "g_align" -> TourTexts(R.string.tour_g_align_title, R.string.tour_g_align_body, R.string.tour_g_align_try)
                "g_add" -> TourTexts(R.string.tour_g_add_title, R.string.tour_g_add_body, R.string.tour_g_add_try)
                "g_select" -> TourTexts(R.string.tour_g_select_title, R.string.tour_g_select_body, R.string.tour_g_select_try)
                "g_buttons" -> TourTexts(R.string.tour_g_buttons_title, R.string.tour_g_buttons_body)
                "g_measure" -> TourTexts(R.string.tour_g_measure_title, R.string.tour_g_measure_body, R.string.tour_g_measure_try)
                "g_boundary" -> TourTexts(R.string.tour_g_boundary_title, R.string.tour_g_boundary_body, R.string.tour_g_boundary_try)
                "g_pins" -> TourTexts(R.string.tour_g_pins_title, R.string.tour_g_pins_body, R.string.tour_g_pins_try)
                "g_sun" -> TourTexts(R.string.tour_g_sun_title, R.string.tour_g_sun_body, R.string.tour_g_sun_try)
                "g_site" -> TourTexts(R.string.tour_g_site_title, R.string.tour_g_site_body, R.string.tour_g_site_try)
                "g_safety" -> TourTexts(R.string.tour_g_safety_title, R.string.tour_g_safety_body)
                "g_done" -> TourTexts(R.string.tour_g_done_title, R.string.tour_g_done_body)
                else -> error("No words for tour step ${step.id}")
            }

        /** A control's line on the card and its icon. */
        fun control(kind: ControlKind): Pair<Int, Int> =
            when (kind) {
                ControlKind.PINCH -> R.string.control_pinch to R.drawable.ic_gaia_hand
                ControlKind.TRIGGER -> R.string.control_trigger to R.drawable.ic_gaia_controller
                ControlKind.DRAG -> R.string.control_drag to R.drawable.ic_gaia_hand
                ControlKind.TRIGGER_DRAG -> R.string.control_trigger_drag to R.drawable.ic_gaia_controller
                ControlKind.FEET -> R.string.control_feet to R.drawable.ic_gaia_feet
            }
    }
}
