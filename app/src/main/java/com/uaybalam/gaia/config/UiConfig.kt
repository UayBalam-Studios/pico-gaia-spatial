package com.uaybalam.gaia.config

import androidx.compose.ui.unit.dp
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.GardenMenuConfig
import com.uaybalam.gaia.core.config.PickConfig
import com.uaybalam.gaia.core.config.StepCardConfig
import com.uaybalam.gaia.core.config.EditorConfig

/** 2D sizes in dp (UI-01, UI-02, UI-03, UI-12, UI-15, UI-22, SP-12, SP-13). */
object UiConfig {
    val WINDOW_WIDTH = 1280.dp
    val WINDOW_HEIGHT = 800.dp
    val WINDOW_PADDING = 24.dp
    val HEADER_HEIGHT = 72.dp
    val SECTION_GAP = 16.dp
    val BODY_HEIGHT = 584.dp
    val MAIN_WIDTH = 728.dp
    val MAIN_CORNER = 32.dp
    val BODY_GAP = 24.dp
    val INSPECTOR_WIDTH = 480.dp
    val INSPECTOR_CORNER = 32.dp
    val INSPECTOR_PADDING = 20.dp
    val FOOTER_HEIGHT = 64.dp

    /** PlannerWindow while the garden is in its own volume: no main area, the Inspector at full width (the mockup's 640 × 800). */
    val NARROW_WINDOW_WIDTH = 640.dp

    /** The narrow window's body: 800 less the padding, the two 56 dp header rows, the footer and the 16 dp gaps between them. */
    val NARROW_BODY_HEIGHT = 528.dp

    /** The Garden volume's toolbar: the pill, then the compass. */
    val VOLUME_TOOLBAR_GAP = 24.dp

    val BUTTON_DP = 56.dp
    val ROW_DP = 52.dp
    val ROW_BUTTON_DP = 48.dp
    val DOCK_BUTTON_DP = 64.dp
    val DOCK_ROW_DP = 56.dp
    val MIN_TARGET_DP = 44.dp
    const val CONFIRM_ARM_MS = EditorConfig.CONFIRM_ARM_MS

    val APP_MARK = 40.dp
    val APP_MARK_CORNER = 12.dp
    val HEADER_GAP = 12.dp
    val GO_BUTTON_WIDTH = 190.dp
    val BUTTON_ICON = 22.dp
    val BUTTON_ICON_GAP = 10.dp

    val HEADER_ICON_GAP = 8.dp
    val HEADER_DIVIDER_W = 1.dp
    val HEADER_DIVIDER_H = 32.dp
    val HEADER_NAME_CORNER = 18.dp
    val HEADER_NAME_PADDING = 8.dp
    val HEADER_NAME_MAX = 240.dp
    val HEADER_CHEVRON = 16.dp
    val HEADER_CHEVRON_GAP = 4.dp
    val PLAN_ROW = 80.dp
    val PLAN_ROW_CORNER = 20.dp
    val PLAN_ROW_PADDING_START = 8.dp
    val PLAN_ROW_PADDING_END = 16.dp
    val PLAN_ROW_GAP = 14.dp
    val PLAN_TILE = 64.dp
    val PLAN_TILE_CORNER = 14.dp
    val PLAN_SWATCH = 40.dp
    val FIELD_LABEL_GAP = 4.dp
    val SETTINGS_SWITCH_ROW = 66.dp
    val SETTINGS_TITLE_GAP = 6.dp
    val SEGMENT_HEIGHT = 52.dp
    val SEGMENT_ITEM_HEIGHT = 44.dp
    val SEGMENT_CORNER = 26.dp
    val SEGMENT_ON_ROW_WIDTH = 300.dp
    val SETTINGS_STORE_ROW = 56.dp
    val PANE_GAP = 12.dp
    val ROW_GAP = 4.dp
    val TILE_GAP = 8.dp
    val TILE_HEIGHT = 82.dp
    val TILE_CORNER = 18.dp
    val TILE_PADDING_H = 14.dp
    val TILE_PADDING_V = 10.dp
    val COUNT_CHIP_CORNER = 14.dp
    val COUNT_CHIP_PADDING_H = 14.dp
    val COUNT_CHIP_PADDING_V = 6.dp
    val COUNT_PILL_W = 30.dp
    val COUNT_PILL_H = 28.dp
    val SUBTOTAL_WIDTH = 112.dp
    val PANE_ROW_CORNER = 16.dp
    val ITEM_ROW_INDENT = 16.dp
    val SWATCH_DOT = 16.dp
    val SWATCH_DOT_INNER = 14.dp
    val PANE_ROW_GAP_WIDE = 18.dp
    val PANE_TILE = 160.dp
    val PANE_TILE_CORNER = 28.dp
    val PANE_SWATCH = 96.dp
    val BUY_ROW_GAP = 6.dp
    val BUY_ICON = 16.dp

    // The compact Garden card atop the Summary pane (UI-03, mockups 14–16).
    val COMPACT_CARD_HEIGHT = 180.dp
    val COMPACT_CARD_CORNER = 24.dp
    val COMPACT_CARD_PADDING = 20.dp
    val COMPACT_CARD_GAP = 6.dp

    /** A dialog's buttons (UI-12; the outdoor checklist's until it was removed, 2026-11-24). */
    val DIALOG_BUTTON = 60.dp
    val DIALOG_BUTTON_GAP = 12.dp

    val SNACK_ICON = 24.dp

    val DOCK_WIDTH = DockConfig.W_DP.dp
    val DOCK_HEIGHT = DockConfig.H_DP.dp
    val DOCK_CORNER = 40.dp
    val DOCK_PADDING = 16.dp
    val DOCK_TOP_BAR = 72.dp
    val DOCK_TOP_GAP = 12.dp
    val DOCK_CHIP_HEIGHT = 36.dp
    val DOCK_CHIP_DOT = 10.dp
    val DOCK_CHIP_PADDING = 14.dp
    val DOCK_LEAVE_WIDTH = 184.dp
    val DOCK_RAIL_WIDTH = 96.dp
    val DOCK_RAIL_BUTTON_WIDTH = 72.dp
    val DOCK_RAIL_CORNER = 20.dp
    val DOCK_RAIL_ICON = 22.dp
    val DOCK_CONTENT_WIDTH = 544.dp
    val DOCK_MAP_COLUMN = 352.dp
    val DOCK_MAP = 320.dp
    val DOCK_MAP_RIM = 1.dp
    val DOCK_STATUS_GAP = 12.dp
    val DOCK_STATUS_ICON = 20.dp
    val DOCK_PANEL_GAP = 16.dp
    val DOCK_PANEL_CORNER = 22.dp
    val DOCK_PANEL_PADDING = 20.dp
    val DOCK_ICON = 26.dp

    val DOCK_RAIL_GAP = 8.dp
    val DOCK_TOOL_ICON_GAP = 2.dp
    val DOCK_SECTION_LABEL_GAP = 8.dp
    val DOCK_CARD = 124.dp
    val DOCK_CARD_GAP = 16.dp
    val DOCK_CARD_CORNER = 22.dp
    val DOCK_CARD_PADDING = 6.dp
    val DOCK_CARD_RING = 3.dp
    val DOCK_TILE = 72.dp
    val DOCK_TILE_CORNER = 16.dp
    val DOCK_SWATCH = 44.dp
    val DOCK_ADD_BOTTOM = 88.dp
    val DOCK_KEEP_WIDTH = 182.dp
    val DOCK_KEEP_PADDING = 14.dp
    val DOCK_PANEL_ROW_GAP = 8.dp
    val DOCK_ITEM_HEADER = 88.dp
    val DOCK_ITEM_TILE = 80.dp
    val DOCK_ITEM_SWATCH = 48.dp
    val DOCK_CHIP_CORNER = 12.dp
    val DOCK_PRICE_PADDING_H = 10.dp
    val DOCK_PRICE_PADDING_V = 2.dp
    val DOCK_ACTIONS = 268.dp
    val DOCK_ACTION_CELL_W = 88.dp
    val DOCK_ACTION_CELL_H = 84.dp
    val DOCK_ACTION_GAP = 8.dp

    /** An item's quick menu (2026-11-25): `QuickMenuConfig`'s panel in its own layout units, like the dock's. */
    val QUICK_MENU_WIDTH = 768.dp
    val QUICK_MENU_HEIGHT = 144.dp
    val QUICK_MENU_CORNER = 32.dp
    val QUICK_MENU_PADDING = 16.dp

    // The step card (2026-11-27): the site set-up's steps in front of the user, at the dock's scale.
    val STEP_CARD_WIDTH = StepCardConfig.W_DP.dp
    val STEP_CARD_HEIGHT = StepCardConfig.H_DP.dp
    val STEP_CARD_CORNER = 40.dp
    val STEP_CARD_PADDING = 24.dp
    val STEP_CARD_GAP = 12.dp
    val STEP_DOT = 30.dp
    val STEP_DOT_GAP = 6.dp
    val STEP_LINK = 18.dp
    val STEP_LINK_HEIGHT = 2.dp

    // The garden menu (2026-11-27), at the dock's scale.
    val GARDEN_MENU_WIDTH = GardenMenuConfig.W_DP.dp
    val GARDEN_MENU_HEIGHT = GardenMenuConfig.H_DP.dp
    val GARDEN_MENU_CORNER = 36.dp
    val GARDEN_MENU_PADDING = 24.dp
    val GARDEN_MENU_GAP = 12.dp
    val GARDEN_MENU_BUTTON = 76.dp

    // The item picker (2026-11-27), at the dock's scale.
    val PICKER_WIDTH = PickConfig.W_DP.dp
    val PICKER_HEIGHT = PickConfig.H_DP.dp
    val PICKER_CORNER = 32.dp
    val PICKER_PADDING = 16.dp
    val PICKER_HEADER = 56.dp
    val PICKER_ROW = 92.dp
    val PICKER_ROW_CORNER = 20.dp
    val PICKER_ROW_GAP = 8.dp
    val PICKER_THUMB = 64.dp
    val PICKER_RING = 3.dp
    val DOCK_NUDGE_GAP = 16.dp
    val DOCK_NUDGE_CELL = 64.dp
    val DOCK_NUDGE_CORNER = 20.dp
    val DOCK_NUDGE_RING = 18.dp
    val DOCK_NUDGE_RING_CORNER = 5.dp
    val DOCK_SELECT_CARD = 146.dp
    val DOCK_SWITCH_ROW = 64.dp
    val DOCK_STATUS_CARD = 106.dp
    val DOCK_LETTER = 28.dp
    val DOCK_LABEL_CHIP_W = 172.dp
    val DOCK_LABEL_CHIP_H = 64.dp
    val DOCK_LABEL_CHIP_GAP = 10.dp
    val DOCK_LABEL_ROW = 52.dp
    val DOCK_CHECK_ICON = 20.dp
    val DOCK_RAIL_BUTTON_COMPACT = 61.dp
    val DOCK_BANNER_HEIGHT = 56.dp
    val DOCK_BANNER_CORNER = 28.dp
    val DOCK_BANNER_GAP = 8.dp
    val DOCK_BANNER_PADDING_START = 16.dp
    val DOCK_BANNER_PADDING_END = 8.dp
    val DOCK_BANNER_ICON = 24.dp
    val DOCK_BANNER_LEAVE_W = 131.dp
    val DOCK_BANNER_LEAVE_H = 44.dp
    const val DOCK_RAIL_DIM_ALPHA = 0.38f
    val DOCK_WALK_CARD = 60.dp
    val DOCK_WALK_RING = 1.dp
    val DOCK_WALK_ROW = 48.dp
    val DOCK_WALK_ROW_CORNER = 16.dp
    val DOCK_ROW_CORNER = 18.dp
    val DOCK_ROW_PADDING = 16.dp
    val DOCK_ROW_GAP = 6.dp
    val DOCK_EDGE_CARD_ROW = 52.dp
    val DOCK_EDGE_RING = 2.dp
    val DOCK_EDGE_CARD_PADDING = 8.dp
    val DOCK_ROW_BUTTON = 48.dp
    val DOCK_PIN_ROW = 64.dp
    val DOCK_PIN_DOT = 14.dp
    val DOCK_PIN_CHIP_GAP = 8.dp
    val DOCK_TAPE_GLYPH_W = 22.dp
    val DOCK_TAPE_GLYPH_H = 4.dp
    val DOCK_DASH_GLYPH_W = 18.dp
    val DOCK_DASH_GLYPH_H = 2.dp
    val DOCK_DASH_ON = 7.dp
    val DOCK_CLEARANCE_LINE = 24.dp
    val DOCK_SQUARE_W = 208.dp
    val DOCK_SQUARE_H = 48.dp
    val DOCK_SQUARE_ICON = 20.dp
    val DOCK_CORNER_CHIP = 64.dp
    val DOCK_MAP_BOUNDARY = 3.dp
    val DOCK_MAP_PIN = 10.dp
    val DOCK_MAP_PIN_EDGE = 1.dp
    val DOCK_MAP_LIVE_DASH = 6.dp
    val DOCK_MAP_NORTH_TICK = 7.dp
    val DOCK_MAP_NORTH_TICK_WIDTH = 3.dp
    val DOCK_MAP_NORTH_DISC = 10.dp
    val DOCK_SEGMENT_HEIGHT = 72.dp
    val DOCK_SEGMENT_ITEM = 64.dp
    val DOCK_SUN_GAP = 14.dp
    val DOCK_DATE_GAP = 10.dp
    val DOCK_TIME_CARD = 118.dp
    val DOCK_TIME_PADDING_H = 18.dp
    val DOCK_TIME_PADDING_V = 12.dp
    val DOCK_READOUT_PADDING = 6.dp

    val PLOT_CHIP_ICON = 22.dp
    val WARNING_DOT = 12.dp
    val FOOTER_WARNING_H = 48.dp
    val FOOTER_WARNING_PADDING = 18.dp
    val ITEM_CARD_CORNER = 18.dp
    val ITEM_CARD_PADDING = 14.dp
    val DISABLED_ALPHA = 0.38f

    val NOTICE_CORNER = 28.dp
    val NOTICE_PADDING = 16.dp

    // The main area's overlays (UI-11, UI-11b).
    val MAIN_INSET = 16.dp
    val MAIN_BAR_HEIGHT = 72.dp
    val MAIN_BAR_PADDING = 8.dp
    val MAIN_BAR_GAP = 8.dp
    val MAIN_BAR_DIVIDER_W = 1.dp
    val MAIN_BAR_DIVIDER_H = 32.dp
    val COMPASS = 64.dp
    val COMPASS_ARROW = 26.dp
    val COMPASS_LETTER_GAP = 2.dp
    val HINT_CORNER = 18.dp
    val HINT_PADDING_H = 16.dp
    val HINT_PADDING_V = 8.dp
    val LABEL_CORNER = 8.dp
    val LABEL_PADDING_H = 8.dp
    val LABEL_PADDING_V = 2.dp
    val MAP_LABEL_TEXT = 12.dp
    val MAP_LABEL_LIFT = 10.dp
    val MAP_SCALE_BAR = 3.dp
    val MAP_SCALE_TICK = 8.dp
    val MAP_NORTH = 40.dp
    val IMPORT_CARD_WIDTH = 440.dp
    val IMPORT_CARD_CORNER = 24.dp
    val IMPORT_CARD_PADDING = 16.dp

    /** How far the main area's buttons, compass and hint float above a portal plane (`PREVIEW_CLIP` PORTAL). */
    val OVERLAY_LIFT = 8.dp

    // The Add pane (UI-10) and the Item pane's EDIT section (UI-05).
    val ADD_CARD = 96.dp
    val ADD_CARD_CORNER = 18.dp
    val ADD_CARD_PADDING = 12.dp
    val ADD_CARD_GAP = 14.dp
    val ADD_CARD_RING = 3.dp
    val ADD_TILE = 72.dp
    val ADD_TILE_CORNER = 16.dp
    val ADD_SWATCH = 44.dp
    val ADD_KEEP_PADDING = 16.dp
    val EDIT_GAP = 8.dp
    val NUDGE_CORNER = 16.dp

    // The Plans pane's snapshot rows (UI-07, mockup 19).
    val SNAP_ROW = 64.dp
    val SNAP_ROW_CORNER = 18.dp
    val SNAP_ROW_PADDING_START = 16.dp
    val SNAP_ROW_PADDING_END = 6.dp
    val SNAP_BUTTON = 52.dp

    // The Shopping pane (UI-09, mockup 18).
    val SHOP_ROW = 60.dp
    val SHOP_ROW_CORNER = 18.dp
    val SHOP_ROW_PADDING_START = 6.dp
    val SHOP_ROW_PADDING_END = 6.dp
    val SHOP_ROW_GAP = 12.dp
    val SHOP_TILE = 48.dp
    val SHOP_TILE_CORNER = 12.dp
    val SHOP_SWATCH = 28.dp
    val SHOP_ROWS_GAP = 6.dp
    val SHOP_LINK_PADDING_H = 14.dp
    val SHOP_RULE = 1.dp

    // The first-time tours' cards (TourOverlay) and the controls guide.
    val TOUR_CARD_WIDTH = 440.dp
    val TOUR_CARD_WIDE = 760.dp
    val DOCK_TOUR_CARD_WIDTH = 320.dp
    val DOCK_TOUR_CARD_WIDE = 720.dp
    val TOUR_CARD_CORNER = 28.dp
    val TOUR_CARD_PADDING = 22.dp
    val DOCK_TOUR_CARD_PADDING = 18.dp
    val TOUR_CARD_GAP = 10.dp
    val TOUR_TARGET_GAP = 16.dp
    val DOCK_TOUR_TARGET_GAP = 12.dp
    val TOUR_MARGIN = 16.dp
    val TOUR_SPOT_PADDING = 6.dp
    val TOUR_SPOT_CORNER = 20.dp
    val TOUR_RING = 3.dp
    val TOUR_CONTROL_DISC = 36.dp
    val TOUR_CONTROL_ICON = 20.dp
    val TOUR_CONTROL_GAP = 12.dp
    val TOUR_TRY_CORNER = 16.dp
    val TOUR_TRY_PADDING = 12.dp
    val TOUR_SKIP_PADDING = 14.dp

    /** The practice cards (2026-11-24): the pinch target's disc and sprout, and the room around the drag practice's slider. */
    val TOUR_PRACTICE_TARGET = 112.dp
    val TOUR_PRACTICE_ICON = 56.dp
    val TOUR_PRACTICE_SLIDER_PADDING = 12.dp

    /** The window's tour floats above the main area's portal and its buttons (`OVERLAY_LIFT`). */
    val TOUR_LIFT = 16.dp
    val GUIDE_GAP = 12.dp
    val GUIDE_CARD_CORNER = 22.dp
    val GUIDE_CARD_PADDING = 16.dp
    val GUIDE_ICON_DISC = 48.dp
    val GUIDE_ICON = 26.dp
    /** AlertDialog keeps to about 620-680 dp (UI-12), whatever is asked. */
    val CONTROLS_DIALOG_WIDTH = 680.dp
    val CONTROLS_DIALOG_CORNER = 40.dp
}
