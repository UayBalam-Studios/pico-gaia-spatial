package com.uaybalam.gaia.debug

import android.content.Context
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.links.LinkResult
import com.uaybalam.gaia.log.GaiaLog

/**
 * Captures a link instead of opening it (TECH-05): `link_captured url`. With [fail], it refuses like a headset with no
 * browser, because this emulator's browser always resolves and the UI-13 dialog could never show.
 */
class FakeLinkOpener(private val fail: Boolean) : LinkOpener {
    override fun open(context: Context, url: String): LinkResult {
        GaiaLog.evt("link_captured", "url" to url)
        return if (fail) LinkResult(ok = false, handler = null, reason = "no_handler") else LinkResult(ok = true, handler = "fake", reason = null)
    }
}
