package com.uaybalam.gaia.domain

import android.app.Application
import com.pico.spatial.ui.platform.containers.closeWindowContainer
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.openWindowContainer
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.volume.VolumeCommand
import com.uaybalam.gaia.core.volume.VolumeEvent
import com.uaybalam.gaia.core.volume.VolumeRules
import com.uaybalam.gaia.core.volume.VolumeState
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.ActivityTracker
import com.uaybalam.gaia.platform.ContainerIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Opens and closes the Garden volume (tag `garden`) after the Settings switch "Garden in its own volume", as [VolumeRules]
 * decides, through the Context-based container API from the app's latest Activity (the probe opened it from LaunchActivity's
 * and from the volume's own). PlannerWindow and the volume report their content shown and gone; the garden's Stage reports
 * through [StageGardenHost]. Logs `volume_opened ms`, `volume_closed reason`, `volume_minimized ok` and `volume_restored ok`.
 * Main thread.
 */
class GardenVolumeHost(
    private val app: Application,
    private val activities: ActivityTracker,
    private val settings: SettingsSession,
    private val display: IndoorDisplay,
    private val clock: Clock,
    stageOpen: Flow<Boolean>,
    scope: CoroutineScope,
) {
    private var state = VolumeState()
    private var openAskedAtMs = NOT_SET

    init {
        scope.launch {
            settings.state.map { it.gardenVolume }.distinctUntilChanged().collect { on ->
                display.setInVolume(on)
                handle(VolumeEvent.Switch(on))
            }
        }
        scope.launch {
            stageOpen.distinctUntilChanged().drop(1).collect { open -> if (!open) handle(VolumeEvent.GardenClosed) }
        }
    }

    fun onPlannerShown() = handle(VolumeEvent.PlannerShown)

    fun onPlannerGone() = handle(VolumeEvent.PlannerGone)

    fun onVolumeShown() {
        if (state.opening) GaiaLog.evt("volume_opened", "ms" to clock.elapsedMs() - openAskedAtMs)
        handle(VolumeEvent.Shown)
    }

    fun onVolumeGone() = handle(VolumeEvent.Gone)

    /** The garden's Stage opened: PlannerWindow minimizes, and the volume with it. */
    fun onGardenOpened() = handle(VolumeEvent.GardenOpened)

    /** The garden is about to close: the volume comes back while the Stage is still open, as PlannerWindow does. */
    fun onGardenClosing() = handle(VolumeEvent.GardenClosing)

    private fun handle(event: VolumeEvent) {
        val step = VolumeRules.reduce(state, event)
        state = step.state
        step.closed?.let { GaiaLog.evt("volume_closed", "reason" to it.evt) }
        step.commands.forEach(::run)
    }

    private fun run(command: VolumeCommand) {
        val context = activities.contextOr(app)
        when (command) {
            VolumeCommand.Open -> {
                openAskedAtMs = clock.elapsedMs()
                val opened = runCatching { context.openWindowContainer(ContainerIds.GARDEN_VOLUME, ContainerIds.VOLUME_TAG, null) }
                opened.exceptionOrNull()?.let {
                    GaiaLog.evt("volume_open_failed", "error" to it.javaClass.simpleName)
                    handle(VolumeEvent.OpenFailed)
                }
            }
            is VolumeCommand.Close -> runCatching { context.closeWindowContainer(ContainerIds.GARDEN_VOLUME, ContainerIds.VOLUME_TAG) }
            VolumeCommand.Minimize -> {
                val ok = runCatching { context.minimizeWindowContainer(ContainerIds.GARDEN_VOLUME, ContainerIds.VOLUME_TAG) }.getOrDefault(false)
                GaiaLog.evt("volume_minimized", "ok" to ok)
                handle(VolumeEvent.Minimized(ok))
            }
            VolumeCommand.Restore -> {
                val ok = runCatching { context.restoreWindowContainer(ContainerIds.GARDEN_VOLUME, ContainerIds.VOLUME_TAG) }.getOrDefault(false)
                GaiaLog.evt("volume_restored", "ok" to ok)
                handle(VolumeEvent.Restored(ok))
            }
            VolumeCommand.SwitchOff -> settings.setGardenVolume(false)
        }
    }

    private companion object {
        const val NOT_SET = Long.MIN_VALUE
    }
}
