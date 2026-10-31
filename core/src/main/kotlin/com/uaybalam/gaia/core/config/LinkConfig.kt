package com.uaybalam.gaia.core.config

import com.uaybalam.gaia.core.money.Region

/** Amazon links (FR-13, D-18). */
object LinkConfig {
    /** Stays empty unless docs/PROGRESS.md records Amazon's written approval (OQ-04). */
    val ASSOCIATE_TAG = mapOf(Region.MX to "", Region.US to "", Region.UK to "")
    const val LINKS_ENABLED = true
    const val REPEAT_MS = 1500L
    const val RESTORE_WAIT_MS = 1000L
}
