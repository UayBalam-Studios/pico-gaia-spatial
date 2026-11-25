package com.uaybalam.gaia.core.safety

/** Outdoor safety timing (FR-33): the break reminder. The outdoor checklist is gone (2026-11-24). Pure: time is an input. */
object SafetySchedule {
    /** How many break reminders are due after [stageOpenMs] of continuous Stage time. 0 minutes = off. */
    fun breaksDue(stageOpenMs: Long, breakMinutes: Int): Int {
        if (breakMinutes <= 0 || stageOpenMs < 0) return 0
        return (stageOpenMs / (breakMinutes * MS_PER_MINUTE)).toInt()
    }

    private const val MS_PER_MINUTE = 60_000L
}
