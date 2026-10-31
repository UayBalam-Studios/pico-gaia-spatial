package com.uaybalam.gaia.debug.probes

import android.content.Context
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Phase 1's platform probes (task 11): what happens to the Stage when the browser opens from it (→ `BUY_FROM_STAGE`), and
 * which runtime permissions the garden needs. Main thread.
 */
class PlatformProbes(
    private val session: GardenSession,
    private val links: LinkOpener,
    private val permissions: PermissionGate,
    private val context: () -> Context,
    private val scope: CoroutineScope,
) {
    /** With the Stage closed, this is task 11's check from PlannerWindow: only `probe_browser_open` applies. */
    fun runBrowserFromStage() {
        val stageOpen = session.state.value.stageOpen
        val result = links.open(context(), BROWSER_URL)
        GaiaLog.evt("probe_browser_open", "ok" to result.ok, "handler" to result.handler, "reason" to result.reason)
        if (!stageOpen) return
        if (!result.ok) {
            GaiaLog.evt("probe_browser_stage", "outcome" to if (result.reason == NO_HANDLER) NO_HANDLER else "blocked")
            return
        }
        scope.launch {
            delay(SETTLE_MS)
            GaiaLog.evt("probe_browser_stage", "outcome" to if (session.state.value.stageOpen) "coexists" else "stage_closed")
        }
    }

    fun runPermissions() {
        permissions.gardenPermissions().forEach {
            GaiaLog.evt("probe_permission", "name" to it.name, "required" to it.required, "granted" to it.granted)
        }
    }

    private companion object {
        const val BROWSER_URL = "https://www.amazon.com.mx/s?k=planta+de+tomate"
        const val NO_HANDLER = "no_handler"
        const val SETTLE_MS = 3000L
    }
}
