package com.uaybalam.gaia.platform

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import com.uaybalam.gaia.R
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.ids.RandomIdGen
import com.uaybalam.gaia.core.money.RegionDefaults
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.data.catalog.AssetCatalogRepository
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.hmd.ProviderHmdPoseSource
import com.uaybalam.gaia.data.links.ExternalLinkOpener
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.data.permissions.SystemPermissionGate
import com.uaybalam.gaia.debug.DebugHooksImpl
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.LinkCoordinator
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.SessionCoordinator
import com.uaybalam.gaia.domain.StageGardenHost
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenGestures
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow

/** App-scoped dependencies, created in [GaiaApp.onCreate] (§5.3, constructor injection). */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val clock = SystemClock
    val idGen: IdGen = RandomIdGen()
    val activities = ActivityTracker().also { app.registerActivityLifecycleCallbacks(it) }
    val debugHooks: DebugHooks = DebugHooksImpl()
    val debugCommands = MutableSharedFlow<DebugCommand>(extraBufferCapacity = DEBUG_COMMAND_BUFFER)

    val catalogRepository: CatalogSource = AssetCatalogRepository(app, appScope, clock)
    val planSession = PlanSession(defaultPlan())
    val sessionCoordinator = SessionCoordinator(planSession, catalogRepository, idGen, clock, appScope)

    private val externalLinks: LinkOpener = ExternalLinkOpener()
    val linkCoordinator =
        LinkCoordinator(
            session = planSession,
            clock = clock,
            opener = { debugHooks.linkOpener() ?: externalLinks },
            context = { activities.contextOr(app) },
        )
    val permissionGate: PermissionGate = SystemPermissionGate(app)
    private val stageHost = StageGardenHost(app, activities, appScope)

    val gardenSession =
        GardenSession(
            clock = clock,
            scope = appScope,
            permissions = permissionGate,
            plans = planSession,
            coordinator = sessionCoordinator,
            links = linkCoordinator,
            catalogs = catalogRepository,
            hostFor = ::selectedHost,
            hmdFor = ::selectedHmd,
        )
    val frameDriver = FrameDriver(gardenSession, debugHooks.frameObserver())
    val gardenGestures = GardenGestures { debugHooks.gestureSink() ?: gardenSession }

    /** The opener link probes use: the real browser, ignoring DBG `link_opener`. */
    val linkOpener: LinkOpener get() = externalLinks

    /** The garden host DBG `garden_host` picked, or the Stage. */
    fun selectedHost(): GardenHost = debugHooks.gardenHost() ?: stageHost

    /** The pose source DBG `hmd` picked, or HMD tracking. */
    fun selectedHmd(): HmdPoseSource = debugHooks.hmdPoseSource() ?: ProviderHmdPoseSource

    /** A new plan (FR-35's first plan): no boundary, no markers, region and units from the locale (D-20, D-21). */
    private fun defaultPlan(): Plan {
        val country = Locale.getDefault().country
        val now = clock.epochMs()
        return Plan(
            id = idGen.planId(),
            name = app.getString(R.string.plan_first_name),
            createdAtMs = now,
            updatedAtMs = now,
            units = Units.defaultFor(country),
            region = RegionDefaults.fromCountry(country),
        )
    }

    private companion object {
        const val DEBUG_COMMAND_BUFFER = 32
    }
}

/** The app container for composables, provided at each container's root. */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
