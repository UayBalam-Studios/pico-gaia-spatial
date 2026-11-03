package com.uaybalam.gaia.core.config

/** Export files and the PNG plan sheet (FR-36). Sheet sizes in px; y values are tops unless named a baseline. */
object ExportConfig {
    const val SLUG_MAX_CHARS = 40
    const val SLUG_EMPTY = "plan"
    const val FILE_PREFIX = "gaia"
    const val FILE_DATE_PATTERN = "yyyyMMdd-HHmm"

    const val SHEET_PX = 2048
    const val MARGIN_PX = 96.0
    const val TITLE_TOP_PX = 96.0
    const val TITLE_SIZE_PX = 64.0
    const val SUBTITLE_TOP_PX = 184.0
    const val SUBTITLE_SIZE_PX = 32.0
    const val DRAWING_TOP_PX = 248.0
    const val DRAWING_W_PX = 1856.0
    const val DRAWING_H_PX = 1200.0
    const val LEGEND_TOP_PX = 1480.0
    const val LEGEND_ROW_PX = 36.0
    const val LEGEND_ROWS_PER_COLUMN = 10
    const val LEGEND_COLUMNS = 2
    const val LEGEND_SWATCH_PX = 24.0
    const val LEGEND_TEXT_PX = 24.0
    const val TOTAL_TOP_PX = 1856.0
    const val TOTAL_SIZE_PX = 32.0
    const val FOOTER_BASELINE_PX = 1952.0
    const val FOOTER_SIZE_PX = 28.0

    const val BOUNDARY_STROKE_PX = 4.0
    const val ITEM_STROKE_PX = 2.0
    const val ITEM_NUMBER_PX = 22.0
    const val EDGE_LABEL_PX = 22.0
    const val PIN_DOT_PX = 16.0
    const val PIN_LABEL_PX = 22.0
    const val MARKER_FLAG_PX = 28.0
    const val NORTH_ARROW_PX = 64.0
    const val SCALE_BAR_MAX_PX = 400.0
    const val SCALE_BAR_TEXT_PX = 22.0

    /** Footprints are filled with their swatch at this alpha. */
    const val SWATCH_ALPHA = 0.70

    /** Labels sit this many px from what they name. */
    const val LABEL_GAP_PX = 8.0

    /** Side lengths sit this far outside their edge's midpoint. */
    const val EDGE_LABEL_OUT_PX = 24.0

    /** A legend row's price ends this far before its column does. */
    const val LEGEND_PRICE_INSET_PX = 32.0

    // The sheet's glyphs (PlanSheetRenderer): pin rings, the markers' pennants and the north arrow, as fractions of their size.
    const val PNG_QUALITY = 100
    const val DOT_RING_PX = 2.0
    const val FLAG_POLE_PX = 3.0
    const val FLAG_POLE_FACTOR = 1.6
    const val FLAG_TIP = 0.35
    const val FLAG_DEPTH = 0.7
    const val FLAG_LETTER = 0.55
    const val FLAG_LETTER_X = 0.35
    const val ARROW_HALF_W = 0.3
    const val ARROW_BACK = 0.5
    const val ARROW_NOTCH = 0.25
}
