package com.uaybalam.gaia.core.safety

import java.time.LocalDate

/** When the outdoor checklist shows (FR-33). */
enum class ChecklistMode { DAILY, EVERY }

/** Outdoor safety timing (FR-33). Pure: time and dates are inputs. */
object SafetySchedule {
    /** Whether "Go to garden" shows the checklist. [lastAccepted] is the day "I'm ready" was last pressed. */
    fun checklistDue(mode: ChecklistMode, lastAccepted: LocalDate?, today: LocalDate): Boolean =
        when (mode) {
            ChecklistMode.EVERY -> true
            ChecklistMode.DAILY -> lastAccepted != today
        }

    /** How many break reminders are due after [stageOpenMs] of continuous Stage time. 0 minutes = off. */
    fun breaksDue(stageOpenMs: Long, breakMinutes: Int): Int {
        if (breakMinutes <= 0 || stageOpenMs < 0) return 0
        return (stageOpenMs / (breakMinutes * MS_PER_MINUTE)).toInt()
    }

    private const val MS_PER_MINUTE = 60_000L
}
