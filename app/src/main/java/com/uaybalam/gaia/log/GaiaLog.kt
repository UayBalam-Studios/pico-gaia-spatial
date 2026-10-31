package com.uaybalam.gaia.log

import android.util.Log
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.log.EvtFormat

/** Writes acceptance events to logcat as `Gaia: EVT <name> key=value ...` (TECH-02). */
object GaiaLog {
    const val TAG = "Gaia"

    fun evt(name: String, vararg kv: Pair<String, Any?>) {
        Log.i(TAG, EvtFormat.format(name, *kv))
    }

    /** Logs an event a pure reducer returned. */
    fun emit(evt: Evt) {
        Log.i(TAG, evt.toString())
    }
}
