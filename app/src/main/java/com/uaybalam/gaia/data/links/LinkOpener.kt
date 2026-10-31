package com.uaybalam.gaia.data.links

import android.content.Context

/** How opening a link went: [handler] is the package that took it, [reason] why it failed. */
data class LinkResult(val ok: Boolean, val handler: String?, val reason: String?)

/** Hands a URL to the browser (D-18, TECH-05). */
interface LinkOpener {
    fun open(context: Context, url: String): LinkResult
}
