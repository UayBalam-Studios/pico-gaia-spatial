package com.uaybalam.gaia.debug.probes

import android.content.Context
import com.pico.spatial.core.container.getSelfSpaceState
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Phase 1's Stage probe: is the Stage open and in Full Space, where its origin is and which way it faces, whether the head
 * pose works, the upper-limb mode used, and what minimizing and restoring PlannerWindow really do. Main thread.
 */
class StageProbe(
    private val session: GardenSession,
    private val context: () -> Context,
    private val host: () -> GardenHost,
    private val scope: CoroutineScope,
) {
    fun run() {
        val state = session.state.value
        val space = runCatching { context().getSelfSpaceState().name }.getOrElse { it.javaClass.simpleName }
        GaiaLog.evt("probe_stage", "ok" to state.stageOpen, "style" to "mixed", "space" to space, "host" to state.hostKind)
        val head = session.hmd
        GaiaLog.evt("probe_hmd", "ok" to head.valid, "source" to state.hmdKind)
        val heading = Math.toRadians(head.headingDeg)
        val forward = Vec3(cos(heading), 0.0, sin(heading))
        GaiaLog.evt(
            "probe_origin",
            "x" to head.x,
            "y" to head.y,
            "z" to head.z,
            "fwd_x" to forward.x,
            "fwd_z" to forward.z,
            "valid" to head.valid,
        )
        GaiaLog.evt("probe_limb", "mode" to PlatformConfig.UPPER_LIMB_MODE.toString())
        scope.launch {
            GaiaLog.evt("probe_window", "op" to "restore", "ok" to host().restoreWindow())
            delay(WINDOW_STEP_MS)
            GaiaLog.evt("probe_window", "op" to "minimize", "ok" to host().minimizeWindow())
        }
    }

    private companion object {
        const val WINDOW_STEP_MS = 1500L
    }
}
