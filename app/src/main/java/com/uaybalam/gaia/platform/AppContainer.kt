package com.uaybalam.gaia.platform

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.hmd.ProviderHmdPoseSource
import com.uaybalam.gaia.data.links.ExternalLinkOpener
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.data.permissions.SystemPermissionGate
import com.uaybalam.gaia.debug.DebugHooksImpl
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.StageGardenHost
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenGestures
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow

/** App-scoped dependencies, created in [GaiaApp.onCreate] (§5.3, constructor injection). */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val clock = SystemClock
    val activities = ActivityTracker().also { app.registerActivityLifecycleCallbacks(it) }
    val debugHooks: DebugHooks = DebugHooksImpl()
    val debugCommands = MutableSharedFlow<DebugCommand>(extraBufferCapacity = DEBUG_COMMAND_BUFFER)

    val linkOpener: LinkOpener = ExternalLinkOpener()
    val permissionGate: PermissionGate = SystemPermissionGate(app)
    private val stageHost = StageGardenHost(app, activities, appScope)

    val gardenSession =
        GardenSession(
            clock = clock,
            scope = appScope,
            permissions = permissionGate,
            hostFor = ::selectedHost,
            hmdFor = ::selectedHmd,
        )
    val frameDriver = FrameDriver(gardenSession, debugHooks.frameObserver())
    val gardenGestures = GardenGestures(debugHooks::gestureSink)

    /** The garden host DBG `garden_host` picked, or the Stage. */
    fun selectedHost(): GardenHost = debugHooks.gardenHost() ?: stageHost

    /** The pose source DBG `hmd` picked, or HMD tracking. */
    fun selectedHmd(): HmdPoseSource = debugHooks.hmdPoseSource() ?: ProviderHmdPoseSource

    private companion object {
        const val DEBUG_COMMAND_BUFFER = 32
    }
}

/** The app container for composables, provided at each container's root. */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
