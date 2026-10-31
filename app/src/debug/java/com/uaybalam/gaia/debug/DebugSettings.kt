package com.uaybalam.gaia.debug

import android.content.Context
import androidx.core.content.edit

/** Debug-only preferences, `gaia_debug`: the garden host, the pose source, the probe anchor and the human's answers. */
class DebugSettings(context: Context) {
    private val prefs = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    var headlessHost: Boolean
        get() = prefs.getString(GARDEN_HOST, null) == HEADLESS
        set(value) = prefs.edit { putString(GARDEN_HOST, if (value) HEADLESS else STAGE) }

    var fakeHmd: Boolean
        get() = prefs.getString(HMD, null) == FAKE
        set(value) = prefs.edit { putString(HMD, if (value) FAKE else PROVIDER) }

    var probeContent: Boolean
        get() = prefs.getBoolean(PROBE_CONTENT, true)
        set(value) = prefs.edit { putBoolean(PROBE_CONTENT, value) }

    var probeAnchorId: String?
        get() = prefs.getString(PROBE_ANCHOR, null)
        set(value) = prefs.edit { putString(PROBE_ANCHOR, value) }

    fun putProbeResult(key: String, value: String) = prefs.edit { putString(RESULT_PREFIX + key, value) }

    private companion object {
        const val NAME = "gaia_debug"
        const val GARDEN_HOST = "garden_host"
        const val HEADLESS = "headless"
        const val STAGE = "stage"
        const val HMD = "hmd"
        const val FAKE = "fake"
        const val PROVIDER = "provider"
        const val PROBE_CONTENT = "probe_content"
        const val PROBE_ANCHOR = "probe_anchor"
        const val RESULT_PREFIX = "probe_result_"
    }
}
