package com.uaybalam.gaia.platform

import android.app.Application
import androidx.compose.runtime.staticCompositionLocalOf
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.ExportMode
import com.uaybalam.gaia.config.GroundMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.config.ExportConfig
import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.core.ids.IdGen
import com.uaybalam.gaia.core.ids.RandomIdGen
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.sheet.SheetTexts
import com.uaybalam.gaia.core.settings.AppSettings
import com.uaybalam.gaia.data.catalog.AssetCatalogRepository
import com.uaybalam.gaia.data.anchors.WorldAnchorStore
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.controller.ProviderPadSource
import com.uaybalam.gaia.data.export.AppExternalExporter
import com.uaybalam.gaia.data.export.Exporter
import com.uaybalam.gaia.data.export.MediaStoreExporter
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.files.SystemDocumentPicker
import com.uaybalam.gaia.data.ground.FlatGroundSource
import com.uaybalam.gaia.data.ground.GroundSource
import com.uaybalam.gaia.data.ground.PlaneGroundSource
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.hmd.ProviderHmdPoseSource
import com.uaybalam.gaia.data.language.LanguageStore
import com.uaybalam.gaia.data.language.SystemLanguageStore
import com.uaybalam.gaia.data.links.ExternalLinkOpener
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.models.AssetModelRepository
import com.uaybalam.gaia.data.models.ModelSource
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.data.permissions.SystemPermissionGate
import com.uaybalam.gaia.data.plans.FilePlanStore
import com.uaybalam.gaia.data.plans.PlanThumbnails
import com.uaybalam.gaia.data.settings.PrefsSettingsStore
import com.uaybalam.gaia.data.thumbs.ThumbnailRepository
import com.uaybalam.gaia.debug.DebugHooksImpl
import com.uaybalam.gaia.domain.AutoSaver
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GroundSession
import com.uaybalam.gaia.domain.IndoorDisplay
import com.uaybalam.gaia.domain.BoundaryImport
import com.uaybalam.gaia.domain.IndoorView
import com.uaybalam.gaia.domain.InspectorPanes
import com.uaybalam.gaia.domain.PlanExport
import com.uaybalam.gaia.domain.PlanImports
import com.uaybalam.gaia.domain.SnapshotLibrary
import com.uaybalam.gaia.domain.LanguageSession
import com.uaybalam.gaia.domain.LinkCoordinator
import com.uaybalam.gaia.domain.PlanLibrary
import com.uaybalam.gaia.domain.PlanRules
import com.uaybalam.gaia.domain.PlanNames
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.SessionCoordinator
import com.uaybalam.gaia.domain.SettingsSession
import com.uaybalam.gaia.domain.SiteAnchors
import com.uaybalam.gaia.domain.StageGardenHost
import com.uaybalam.gaia.domain.GardenVolumeHost
import com.uaybalam.gaia.domain.VolumeView
import com.uaybalam.gaia.domain.SunSession
import com.uaybalam.gaia.domain.TourSession
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenGestures
import com.uaybalam.gaia.ui.common.Dates
import com.uaybalam.gaia.ui.common.pinLabel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** App-scoped dependencies, created in [GaiaApp.onCreate] (§5.3, constructor injection). */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val clock = SystemClock
    val idGen: IdGen = RandomIdGen()
    val activities = ActivityTracker().also { app.registerActivityLifecycleCallbacks(it) }
    val debugHooks: DebugHooks = DebugHooksImpl()
    val debugCommands = MutableSharedFlow<DebugCommand>(extraBufferCapacity = DEBUG_COMMAND_BUFFER)

    private val languageStore: LanguageStore = SystemLanguageStore(app)

    /** Settings' Language, and the language the strings on screen are in. */
    val languages = LanguageSession(languageStore, app.getString(R.string.language_tag), { gardenSession.state.value.stageOpen }, appScope)

    val catalogRepository: CatalogSource = AssetCatalogRepository(app, appScope, clock, languages.wordsTag)
    val models: ModelSource = AssetModelRepository(app, appScope, clock)
    val thumbnails = ThumbnailRepository(app, appScope)
    val settings = SettingsSession(PrefsSettingsStore(app), languageStore::systemCountry)
    val planSession = PlanSession(emptyPlan())
    val sessionCoordinator =
        SessionCoordinator(planSession, catalogRepository, idGen, clock, settings, appScope) { app.getString(pinLabel(it)) }
    private val worldAnchors = WorldAnchorStore(PlatformConfig.ANCHORS_AVAILABLE, appScope)
    val siteAnchors = SiteAnchors({ debugHooks.anchorStore() ?: worldAnchors }, planSession, sessionCoordinator)
    private val planStore = FilePlanStore { app.filesDir }
    val planLibrary =
        PlanLibrary(
            store = planStore,
            plans = planSession,
            coordinator = sessionCoordinator,
            settings = settings,
            ids = idGen,
            clock = clock,
            names =
                PlanNames(
                    first = { app.getString(R.string.plan_first_name) },
                    numbered = { app.getString(R.string.plan_base_name, it) },
                    copied = { app.getString(R.string.plan_copy_name, it) },
                ),
            scope = appScope,
            closeGarden = { gardenSession.closeForPlanChange() },
            removeAnchors = siteAnchors::removeAll,
        ).also { siteAnchors.orphaned = it::addOrphans }
    /** The plans' thumbnails (DATA-04), drawn after saves the way the main area shows plans. */
    val planThumbnails = PlanThumbnails(planStore, catalogRepository, { indoorDisplay.mode.value }, clock, appScope)
    val autoSaver =
        AutoSaver(planSession, clock, appScope) { plan -> planLibrary.persist(plan).also { planThumbnails.onSaved(plan) } }
            .also { planLibrary.saver = it }

    /** The open plan's snapshots, named "Snapshot · Oct 24, 09:12" in the app's language and the device's time zone (FR-35). */
    val snapshots =
        SnapshotLibrary(
            store = planStore,
            plans = planSession,
            coordinator = sessionCoordinator,
            ids = idGen,
            clock = clock,
            defaultName = { at -> app.getString(R.string.snapshot_name, dates().dayTime(at)) },
            scope = appScope,
        )

    private val externalLinks: LinkOpener = ExternalLinkOpener()
    val linkCoordinator =
        LinkCoordinator(
            session = planSession,
            clock = clock,
            opener = { debugHooks.linkOpener() ?: externalLinks },
            context = { activities.contextOr(app) },
        )
    val permissionGate: PermissionGate = SystemPermissionGate(app)
    private val stageHost = StageGardenHost(app, activities, appScope) { gardenVolume }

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
            padFor = { ProviderPadSource() },
        )

    /** The Inspector's open pane, app-scoped so it outlives the window's composition and DBG `pane` can reach it. */
    val inspectorPanes = InspectorPanes(planSession, sessionCoordinator)

    /** The footer's warnings chip was pressed and the Summary pane hasn't scrolled to them yet (UI-14). */
    val warningsAsked = MutableStateFlow(false)
    val frameDriver = FrameDriver(gardenSession, debugHooks.frameObserver())
    val gardenGestures = GardenGestures { debugHooks.gestureSink() ?: gardenSession }

    /** Which main area PlannerWindow shows, and how deep the 3D preview may be (D-47, R-16). */
    val indoorDisplay = IndoorDisplay()

    /** The first-time tours of PlannerWindow and the garden's dock. */
    val tours = TourSession(settings, gardenSession, planSession, inspectorPanes, indoorDisplay, appScope)

    /** Opens and closes the Garden volume after the Settings switch "Garden in its own volume" (after Phase 8). */
    val gardenVolume =
        GardenVolumeHost(app, activities, settings, indoorDisplay, clock, gardenSession.state.map { it.stageOpen }, appScope)

    /** The system picker. Probes use it whatever `PICKER_AVAILABLE` says. */
    val systemPicker = SystemDocumentPicker(app, activities, ImportConfig.MAX_BYTES)
    private val mediaStoreExporter by lazy { MediaStoreExporter(app) }
    private val appExternalExporter by lazy { AppExternalExporter(app) }

    /** The picker imports use: DBG `picker fake`, else the system's once the probe found it; null hides Import (OQ-03). */
    fun documentPicker(): DocumentPicker? = debugHooks.documentPicker() ?: systemPicker.takeIf { PlatformConfig.PICKER_AVAILABLE }

    /** Where exports go: DBG `exporter fake`, else what `EXPORT_MODE` says; null hides Export (FR-36). */
    fun exporter(): Exporter? =
        debugHooks.exporter()
            ?: when (PlatformConfig.EXPORT_MODE) {
                ExportMode.MEDIASTORE -> mediaStoreExporter
                ExportMode.APP_EXTERNAL -> appExternalExporter
                ExportMode.NONE -> null
            }

    /** Plans pane → Import plan (FR-36). */
    val planImports =
        PlanImports(
            picker = ::documentPicker,
            library = planLibrary,
            catalogs = catalogRepository,
            ids = idGen,
            clock = clock,
            importedName = { name -> app.getString(R.string.plan_imported_name, name) },
            scope = appScope,
        )

    /** Plot pane → Import boundary, and its preview in the main area (FR-37). */
    val boundaryImport = BoundaryImport(::documentPicker, planSession, sessionCoordinator, clock, appScope)

    /** Export (FR-36): the sheet's words from strings.xml, its date and the file names' stamp in the device's time zone. */
    val planExport =
        PlanExport(
            plans = planSession,
            catalogs = catalogRepository,
            clock = clock,
            exporter = ::exporter,
            sheetTexts = {
                SheetTexts(
                    noBoundary = app.getString(R.string.no_boundary),
                    source = { source -> sourceText(source) },
                    date = dates().full(clock.epochMs()),
                    total = app.getString(R.string.total),
                    estimate = { amount -> app.getString(R.string.est_price, amount) },
                    footer = app.getString(R.string.sheet_footer),
                    north = app.getString(R.string.north_letter),
                )
            },
            stamp = { at -> DateTimeFormatter.ofPattern(ExportConfig.FILE_DATE_PATTERN, Locale.US).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())) },
            scope = appScope,
        )

    private fun dates() = Dates(app.getString(R.string.language_tag))

    private fun sourceText(source: PlotSource): String =
        when (source) {
            PlotSource.TYPED -> app.getString(R.string.source_typed)
            PlotSource.EDITED -> app.getString(R.string.source_edited)
            PlotSource.IMPORTED -> app.getString(R.string.source_imported)
            PlotSource.WALKED -> app.getString(R.string.source_walked)
            PlotSource.NONE -> ""
        }

    /** PlannerWindow's main area: the view, its buttons and drags, and taps turned into editor intents (FR-40, FR-43). */
    val indoorView =
        IndoorView(
            plans = planSession,
            coordinator = sessionCoordinator,
            catalogs = catalogRepository,
            display = indoorDisplay,
            areaWidthDp = UiConfig.MAIN_WIDTH.value.toDouble(),
            areaHeightDp = UiConfig.BODY_HEIGHT.value.toDouble(),
            showItemPane = inspectorPanes::showItem,
            scope = appScope,
        )

    /** The Garden volume's turn, viewer and pinches, through the same intents as the main area's (after Phase 8). */
    val volumeView = VolumeView(planSession, sessionCoordinator, catalogRepository, indoorView, appScope)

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
