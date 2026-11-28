package com.uaybalam.gaia.domain

import android.app.Application
import com.pico.spatial.ui.platform.containers.OpenStageResult
import com.pico.spatial.ui.platform.containers.StageStyle
import com.pico.spatial.ui.platform.containers.closeStage
import com.pico.spatial.ui.platform.containers.closeWindowContainer
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.openStage
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.ActivityTracker
import com.uaybalam.gaia.platform.ContainerIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The real garden: the Stage `garden` in the Mixed style (SP-02), through the Context-based container API, so debug
 * commands work without a Composable. GardenStage's composition reports the Stage shown and gone. The Garden volume, when
 * it's open, minimizes and comes back with PlannerWindow. Main thread.
 */
class StageGardenHost(
    private val app: Application,
    private val activities: ActivityTracker,
    private val scope: CoroutineScope,
    private val volume: () -> GardenVolumeHost,
) : GardenHost {
    override val kind = "stage"

    override fun open(session: GardenSession, onFailed: (String) -> Unit) {
        scope.launch {
            val outcome =
                runCatching {
                    context().openStage(
                        ContainerIds.GARDEN,
                        StageStyle.Mixed,
                        null,
                        PlatformConfig.UPPER_LIMB_MODE,
                    )
                }
            when (val result = outcome.getOrNull()) {
                OpenStageResult.Allowed -> Unit
                OpenStageResult.NotAllowed -> onFailed("not_allowed")
                is OpenStageResult.Error -> onFailed("error_${result.code}")
                null -> onFailed(outcome.exceptionOrNull()?.javaClass?.simpleName ?: "unknown")
            }
        }
    }

    override fun close(session: GardenSession) {
        scope.launch { closeStage() }
    }

    override fun minimizeWindow(): Boolean {
        val ok = runCatching { context().minimizeWindowContainer(ContainerIds.PLANNER, null) }.getOrDefault(false)
        volume().onGardenOpened()
        return ok
    }

    override fun restoreWindow(): Boolean {
        volume().onGardenClosing()
        return runCatching { context().restoreWindowContainer(ContainerIds.PLANNER, null) }.getOrDefault(false)
    }

    /**
     * Close Gaia: the Garden volume, then PlannerWindow, the last window, through `closeWindowContainer(id, tag)` (6.1.9 API reference,
     * `SpatialNavigator`; the Context form the Garden volume already uses). With no window left the app is closed.
     */
    override fun closeApp() {
        val context = context()
        val volume = runCatching { context.closeWindowContainer(ContainerIds.GARDEN_VOLUME, ContainerIds.VOLUME_TAG) }.isSuccess
        val planner = runCatching { context.closeWindowContainer(ContainerIds.PLANNER, null) }.isSuccess
        GaiaLog.evt("app_closed", "volume" to volume, "planner" to planner)
    }

    private fun context() = activities.contextOr(app)
}
