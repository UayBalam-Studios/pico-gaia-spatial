package com.uaybalam.gaia.core.links

import com.uaybalam.gaia.core.config.LinkConfig

/** Ignores a link open within [repeatMs] of the previous one that went through (FR-13). */
class LinkThrottle(private val repeatMs: Long = LinkConfig.REPEAT_MS) {
    private var lastOpenMs: Long? = null

    /** True if a link may open now, and starts a new window. */
    fun tryOpen(nowMs: Long): Boolean {
        val last = lastOpenMs
        if (last != null && nowMs - last < repeatMs) return false
        lastOpenMs = nowMs
        return true
    }
}
