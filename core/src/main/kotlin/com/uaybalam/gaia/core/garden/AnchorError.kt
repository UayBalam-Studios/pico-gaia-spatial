package com.uaybalam.gaia.core.garden

/** `WorldTrackingResult.Error` codes as EVT reasons. Pure. */
object AnchorError {
    const val NOT_READY = -6
    const val NOT_FOUND = -7
    const val TOO_FREQUENT = -8

    fun reason(code: Int): String =
        when (code) {
            -1 -> "failed"
            -2 -> "runtime"
            -3 -> "validation"
            -4 -> "limit"
            -5 -> "permission"
            NOT_READY -> "not_ready"
            NOT_FOUND -> "not_found"
            TOO_FREQUENT -> "too_frequent"
            else -> "code_$code"
        }

    /** A load that failed this way may succeed a moment later: anchors localize as the user looks around. */
    fun worthRetrying(code: Int): Boolean = code == NOT_READY || code == NOT_FOUND || code == TOO_FREQUENT
}
