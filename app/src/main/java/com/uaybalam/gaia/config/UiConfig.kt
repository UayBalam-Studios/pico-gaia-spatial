package com.uaybalam.gaia.config

import androidx.compose.ui.unit.dp
import com.uaybalam.gaia.core.config.DockConfig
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

    val CARD_PADDING = 40.dp
    val CARD_GO_HEIGHT = 72.dp
    val CARD_GAP = 12.dp

    val CHECKLIST_WIDTH = 680.dp
    val CHECKLIST_CORNER = 40.dp
    val CHECKLIST_ICON_DISC = 64.dp
    val CHECKLIST_ICON = 32.dp
    val CHECKLIST_BULLET = 8.dp
    val CHECKLIST_BULLET_TOP = 8.dp
    val CHECKLIST_BULLET_GAP = 14.dp
    val CHECKLIST_LINE_GAP = 12.dp
    val CHECKLIST_BUTTON = 60.dp
    val CHECKLIST_BUTTON_GAP = 12.dp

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
    val DISABLED_ALPHA = 0.38f

    val NOTICE_CORNER = 28.dp
    val NOTICE_PADDING = 16.dp
}
