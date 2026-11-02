package com.uaybalam.gaia.platform

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.GroundMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.ids.RandomIdGen
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.data.catalog.AssetCatalogRepository
import com.uaybalam.gaia.data.anchors.WorldAnchorStore
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.ground.FlatGroundSource
import com.uaybalam.gaia.data.ground.GroundSource
import com.uaybalam.gaia.data.ground.PlaneGroundSource
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.hmd.ProviderHmdPoseSource
import com.uaybalam.gaia.data.links.ExternalLinkOpener
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.models.AssetModelRepository
import com.uaybalam.gaia.data.models.ModelSource
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.data.permissions.SystemPermissionGate
import com.uaybalam.gaia.data.plans.FilePlanStore
import com.uaybalam.gaia.data.settings.PrefsSettingsStore
import com.uaybalam.gaia.data.thumbs.ThumbnailRepository
import com.uaybalam.gaia.debug.DebugHooksImpl
import com.uaybalam.gaia.domain.AutoSaver
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GroundSession
import com.uaybalam.gaia.domain.LinkCoordinator
import com.uaybalam.gaia.domain.PlanLibrary
import com.uaybalam.gaia.domain.PlanRules
import com.uaybalam.gaia.domain.PlanNames
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.SessionCoordinator
import com.uaybalam.gaia.domain.SettingsSession
import com.uaybalam.gaia.domain.SiteAnchors
import com.uaybalam.gaia.domain.StageGardenHost
import com.uaybalam.gaia.domain.SunSession
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenGestures
import com.uaybalam.gaia.ui.windows.planner.InspectorPane
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** App-scoped dependencies, created in [GaiaApp.onCreate] (§5.3, constructor injection). */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val clock = SystemClock
    val idGen: IdGen = RandomIdGen()
    val activities = ActivityTracker().also { app.registerActivityLifecycleCallbacks(it) }
    val debugHooks: DebugHooks = DebugHooksImpl()
    val debugCommands = MutableSharedFlow<DebugCommand>(extraBufferCapacity = DEBUG_COMMAND_BUFFER)

    val catalogRepository: CatalogSource = AssetCatalogRepository(app, appScope, clock)
    val models: ModelSource = AssetModelRepository(app, appScope, clock)
    val thumbnails = ThumbnailRepository(app, appScope)
    val settings = SettingsSession(PrefsSettingsStore(app)) { Locale.getDefault().country }
    val planSession = PlanSession(emptyPlan())
    val sessionCoordinator = SessionCoordinator(planSession, catalogRepository, idGen, clock, settings, appScope)
    private val worldAnchors = WorldAnchorStore(PlatformConfig.ANCHORS_AVAILABLE, appScope)
    val siteAnchors = SiteAnchors({ debugHooks.anchorStore() ?: worldAnchors }, planSession, sessionCoordinator)
    val planLibrary =
        PlanLibrary(
            store = FilePlanStore { app.filesDir },
            plans = planSession,
            coordinator = sessionCoordinator,
            settings = settings,
            ids = idGen,
            clock = clock,
            names =
                PlanNames(
                    first = app.getString(R.string.plan_first_name),
                    numbered = { app.getString(R.string.plan_base_name, it) },
                    copied = { app.getString(R.string.plan_copy_name, it) },
                ),
            scope = appScope,
            closeGarden = { gardenSession.closeForPlanChange() },
            removeAnchors = siteAnchors::removeAll,
        ).also { siteAnchors.orphaned = it::addOrphans }
    val autoSaver = AutoSaver(planSession, clock, appScope, planLibrary::persist).also { planLibrary.saver = it }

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

    val planRules = PlanRules(planSession, catalogRepository, clock, appScope)
    val sunSession = SunSession(planSession, clock, appScope) { debugHooks.sunZone() ?: ZoneId.systemDefault() }
    private val planeGround: GroundSource = PlaneGroundSource(appScope)
    val groundSession =
        GroundSession(planSession, appScope) {
            debugHooks.groundSource() ?: if (PlatformConfig.GROUND_MODE == GroundMode.PLANES) planeGround else FlatGroundSource
        }

    val gardenSession: GardenSession =
        GardenSession(
            clock = clock,
            scope = appScope,
            permissions = permissionGate,
            plans = planSession,
            coordinator = sessionCoordinator,
            saver = autoSaver,
            settings = settings,
            anchors = siteAnchors,
            retryOrphans = planLibrary::retryOrphans,
            rules = planRules,
            ground = groundSession,
            cornerLabel = { app.getString(R.string.corner_label, it) },
            links = linkCoordinator,
            catalogs = catalogRepository,
            hostFor = ::selectedHost,
            hmdFor = ::selectedHmd,
        )

    /** App-scoped, so the open pane outlives the window's composition and DBG `pane` can reach it. */
    val inspectorPane = MutableStateFlow(InspectorPane.SUMMARY)

    /** The footer's warnings chip was pressed and the Summary pane hasn't scrolled to them yet (UI-14). */
    val warningsAsked = MutableStateFlow(false)
    val frameDriver = FrameDriver(gardenSession, debugHooks.frameObserver())
    val gardenGestures = GardenGestures { debugHooks.gestureSink() ?: gardenSession }

    /** The opener link probes use: the real browser, ignoring DBG `link_opener`. */
    val linkOpener: LinkOpener get() = externalLinks

    /** The garden host DBG `garden_host` picked, or the Stage. */
    fun selectedHost(): GardenHost = debugHooks.gardenHost() ?: stageHost

    /** The pose source DBG `hmd` picked, or HMD tracking. */
    fun selectedHmd(): HmdPoseSource = debugHooks.hmdPoseSource() ?: ProviderHmdPoseSource

    /** Opens the saved plan off the launch path (FR-34). */
    fun start() {
        appScope.launch { planLibrary.restore() }
    }

    /** What the session holds until the saved plan has been read: nothing is shown or saved from it. */
    private fun emptyPlan(): Plan {
        val defaults = AppSettings.defaultFor(Locale.getDefault().country)
        return Plan(id = "", name = "", createdAtMs = 0L, updatedAtMs = 0L, units = defaults.units, region = defaults.region)
    }

    private companion object {
        const val DEBUG_COMMAND_BUFFER = 32
    }
}

/** The app container for composables, provided at each container's root. */
val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
