package com.uaybalam.gaia.core.ids

import java.time.LocalDate

/** Time as an input (TECH-05, TECH-11): `:app`'s SystemClock in the app, [FixedClock] in tests. */
interface Clock {
    /** Milliseconds since boot, including deep sleep. */
    fun elapsedMs(): Long

    /** Milliseconds since the Unix epoch, for what's saved with a plan (`updatedAtMs`, `lastAlignedAtMs`). */
    fun epochMs(): Long

    /** The device's local date. */
    fun today(): LocalDate
}

/** A clock that only moves when told to. */
class FixedClock(var nowMs: Long = 0L, var date: LocalDate = LocalDate.of(2026, 1, 1)) : Clock {
    override fun elapsedMs(): Long = nowMs

    override fun epochMs(): Long = nowMs

    override fun today(): LocalDate = date
}
