package com.uaybalam.gaia.core.config

/** The guided tours' timing. */
object TourConfig {
    /** How long after PlannerWindow first shows, or the garden's dock is placed, a first-time tour starts by itself. */
    const val AUTO_START_DELAY_MS = 900L

    /** The drag practice is done once its slider has been let go this far along (0 to 1). */
    const val PRACTICE_DRAG_DONE = 0.9f
}
