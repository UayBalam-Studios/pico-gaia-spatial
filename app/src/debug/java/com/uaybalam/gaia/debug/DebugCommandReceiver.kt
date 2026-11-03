package com.uaybalam.gaia.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.DebugCommand
import com.uaybalam.gaia.platform.GaiaApp

/** Parses `--es cmd <cmd> [--es arg <value>]` and forwards it to `AppContainer.debugCommands` (TECH-03). */
class DebugCommandReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val cmd = intent.getStringExtra(EXTRA_CMD) ?: return
        val arg = intent.getStringExtra(EXTRA_ARG)
        // TECH-02 and PRIV-02: no EVT line ever carries coordinates or an imported file's name.
        GaiaLog.evt("debug_cmd", "cmd" to cmd, "arg" to if (cmd in PRIVATE) REDACTED else arg)
        val app = context.applicationContext as? GaiaApp ?: return
        app.container.debugCommands.tryEmit(DebugCommand(cmd, arg))
    }

    private companion object {
        const val EXTRA_CMD = "cmd"
        const val EXTRA_ARG = "arg"
        val PRIVATE = setOf("location", "import_file", "import_plan_file")
        const val REDACTED = "<redacted>"
    }
}
