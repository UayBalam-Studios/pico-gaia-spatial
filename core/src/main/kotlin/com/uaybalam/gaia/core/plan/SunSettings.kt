package com.uaybalam.gaia.core.plan

import java.time.LocalDate

enum class SunMode { NOW, CHOSEN }

/** The sun tool's state (FR-03; the tool arrives in Phase 5). */
data class SunSettings(
    val mode: SunMode = SunMode.NOW,
    val date: LocalDate? = null,
    val minuteOfDay: Int = DEFAULT_MINUTE,
    val shadows: Boolean = false,
) {
    private companion object {
        const val DEFAULT_MINUTE = 600
    }
}
