package com.uaybalam.gaia.core.config

/** Saving and the plan library (FR-34, FR-35). */
object SaveConfig {
    const val DEBOUNCE_MS = 800L
    const val MAX_PLANS = 50
    const val MAX_NAME_CHARS = 40

    /** Snapshots per plan (FR-35). */
    const val MAX_SNAPSHOTS = 20

    /** A plan's thumbnail is redrawn after a save at most this often (DATA-04). */
    const val THUMB_MIN_INTERVAL_MS = 10_000L

    /** The thumbnail's side in px (DATA-04). */
    const val THUMB_PX = 256

    /** Thumbnails are kept at 1/this of their size for the Plans pane's 64 dp tiles: 128 px at 2 px a dp. */
    const val THUMB_TILE_SAMPLE = 2
}
