package com.uaybalam.gaia.core.config

/** Outdoor safety timing (FR-33). */
object SafetyConfig {
    const val BREAK_DEFAULT_MIN = 20
    val BREAK_CHOICES_MIN = listOf(15, 20, 30, 0)
    const val NOTICE_MS = 6000L
    const val EXIT_SNACK_MS = 6000L
}
