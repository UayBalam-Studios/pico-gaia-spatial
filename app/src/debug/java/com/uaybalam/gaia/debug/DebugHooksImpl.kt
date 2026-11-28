package com.uaybalam.gaia.debug

import android.os.StrictMode
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.PreviewClip
import com.uaybalam.gaia.config.PreviewMode
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.config.VolumeSide
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.garden.LodState
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PadCommand
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.core.tour.TourSignal
import com.uaybalam.gaia.data.anchors.AnchorStore
import com.uaybalam.gaia.data.anchors.WorldAnchorStore
import com.uaybalam.gaia.data.export.Exporter
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.ground.FlatGroundSource
import com.uaybalam.gaia.data.ground.GroundSource
import com.uaybalam.gaia.data.ground.PlaneGroundSource
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.debug.probes.AnchorProbe
import com.uaybalam.gaia.debug.probes.BlendProbe
import com.uaybalam.gaia.debug.probes.DockProbe
import com.uaybalam.gaia.debug.probes.DragProbe
import com.uaybalam.gaia.debug.probes.FrameProbe
import com.uaybalam.gaia.debug.probes.GroundTapProbe
import com.uaybalam.gaia.debug.probes.LightProbe
import com.uaybalam.gaia.debug.probes.PlaneProbe
import com.uaybalam.gaia.debug.probes.PlatformProbes
import com.uaybalam.gaia.debug.probes.PreviewProbeView
import com.uaybalam.gaia.debug.probes.StageProbe
import com.uaybalam.gaia.debug.probes.VolumeProbeView
import com.uaybalam.gaia.domain.CloseReason
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.ecs.DragSample
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.GestureSink
import com.uaybalam.gaia.ecs.TapSample
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.AppContainer
import com.uaybalam.gaia.platform.ContainerIds
import com.uaybalam.gaia.platform.DebugCommand
import com.uaybalam.gaia.platform.DebugHooks
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.pico.spatial.ui.platform.containers.closeWindowContainer
import com.pico.spatial.ui.platform.containers.minimizeWindowContainer
import com.pico.spatial.ui.platform.containers.openWindowContainer
import com.pico.spatial.ui.platform.containers.restoreWindowContainer
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Debug builds: StrictMode (TECH-09), the DBG commands (§5.7), the fakes, the headless host and the Phase 1 probes. Commands
 * call the same session methods as the UI, and gestures go through the same path, so a check exercises the real code.
 */
class DebugHooksImpl : DebugHooks {
    private lateinit var container: AppContainer
    private lateinit var settings: DebugSettings
    private lateinit var tapProbe: GroundTapProbe
    private lateinit var dragProbe: DragProbe
    private lateinit var anchorProbe: AnchorProbe
    private lateinit var planeProbe: PlaneProbe
    private lateinit var lightProbe: LightProbe
    private lateinit var blendProbe: BlendProbe
    private lateinit var dockProbe: DockProbe
    private lateinit var stageProbe: StageProbe
    private lateinit var platformProbes: PlatformProbes
    private lateinit var frameProbe: FrameProbe

    private lateinit var planCommands: DebugPlanCommands
    private val fakeHmd = FakeHmdPoseSource()
    private lateinit var fakeAnchors: FakeAnchorStore
    private val realAnchors by lazy { WorldAnchorStore(available = true, scope = container.appScope) }
    private val fakeGround = FakeGroundSource()
    private val realPlanes by lazy { PlaneGroundSource(container.appScope) }
    private val fakeLinks = FakeLinkOpener(fail = false)
    private val failingLinks = FakeLinkOpener(fail = true)
    private val fakeExporter = FakeExporter()
    private lateinit var fakePicker: FakeDocumentPicker
    private val headless = HeadlessGardenHost { container.frameDriver }
    private var scene: GardenAssembler? = null
    private var previewOn by mutableStateOf(false)
    private var volumeOn by mutableStateOf(false)
    private var perfMap = false
    private val frames = FrameStats()

    override fun install(container: AppContainer) {
        this.container = container
        val app = container.app
        val session = container.gardenSession
        val scope = container.appScope
        val context = { container.activities.contextOr(app) }
        settings = DebugSettings(app)
        fakeAnchors = FakeAnchorStore(app, settings)
        fakePicker = FakeDocumentPicker(app)
        tapProbe = GroundTapProbe(session, container.gardenGestures)
        dragProbe = DragProbe(session)
        anchorProbe = AnchorProbe(session, settings, scope)
        planeProbe = PlaneProbe(session, scope)
        lightProbe = LightProbe(session, scope)
        blendProbe = BlendProbe(session)
        dockProbe = DockProbe(session)
        stageProbe = StageProbe(session, context, container::selectedHost, scope)
        platformProbes = PlatformProbes(session, container.linkOpener, container.permissionGate, context, app, container.systemPicker, scope)
        frameProbe = FrameProbe { lightProbe.cubeEntity }
        planCommands = DebugPlanCommands(context, container, settings, DebugSunCommands(container, settings, fakeGround), DebugIndoorCommands(container))
        container.frameDriver.add(frameProbe)
        container.indoorDisplay.overrideMode(previewModeOf(settings.previewMode))
        container.indoorDisplay.overrideDepth(settings.previewDepth?.toDoubleOrNull())
        container.indoorDisplay.overrideClip(previewClipOf(settings.previewClip))
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().penaltyLog().build())
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().penaltyLog().build())
        scope.launch { container.debugCommands.collect(::handle) }
    }

    override fun gardenHost(): GardenHost? = if (settings.headlessHost) headless else null

    override fun hmdPoseSource(): HmdPoseSource? = if (settings.fakeHmd) fakeHmd else null

    override fun anchorStore(): AnchorStore? =
        when (settings.anchors) {
            ANCHORS_FAKE -> fakeAnchors
            ANCHORS_REAL -> realAnchors
            else -> null
        }

    override fun linkOpener(): LinkOpener? =
        when (settings.linkOpener) {
            OPENER_FAKE -> fakeLinks
            OPENER_FAIL -> failingLinks
            else -> null
        }

    /** SunSession asks as soon as it's built, before [install] has run. */
    override fun sunZone(): ZoneId? = if (::settings.isInitialized) settings.sunTz?.let(ZoneId::of) else null

    override fun groundSource(): GroundSource? =
        when (settings.groundMode) {
            GROUND_FAKE -> fakeGround
            GROUND_PLANES -> realPlanes
            GROUND_FLAT -> FlatGroundSource
            else -> null
        }

    override fun exporter(): Exporter? = if (::settings.isInitialized && settings.exporter == FAKE) fakeExporter else null

    override fun documentPicker(): DocumentPicker? = if (::settings.isInitialized && settings.picker == FAKE) fakePicker else null

    override fun onWindowKey(code: Int, ctrl: Boolean, shift: Boolean) = platformProbes.onKey(code, ctrl, shift)

    /** DBG `perf_map on`: every 2D map draw logs its main-thread time (Phase 6's perf gate, recorded only). */
    override fun onMapDrawn(nanos: Long, shapes: Int) {
        if (perfMap) GaiaLog.evt("map_drawn", "ms" to nanos / NANOS_PER_MS, "shapes" to shapes)
    }

    override fun gestureSink(): GestureSink? = if (settings.probeContent) sink else null

    /** DBG `probes_tool on` shows the dock's Probes button, hidden by default; the garden reads it when it opens. */
    override val hasProbes get() = ::settings.isInitialized && settings.probesTool

    override fun frameObserver(): FrameDriver.Observer = frames

    override fun onGardenAssembled(scene: GardenAssembler) {
        this.scene = scene
        anchorProbe.attach(scene)
        lightProbe.attach(scene)
        blendProbe.attach(scene)
        dockProbe.attach(scene)
        if (settings.probeContent) showProbeContent(scene)
    }

    override fun onGardenDisposed() {
        planeProbe.stop()
        anchorProbe.detach()
        lightProbe.detach()
        blendProbe.detach()
        dockProbe.detach()
        tapProbe.detach()
        dragProbe.detach()
        scene = null
    }

    private fun showProbeContent(garden: GardenAssembler) {
        tapProbe.attach(garden)
        dragProbe.attach(garden)
    }

    private val sink =
        object : GestureSink {
            override fun onTap(sample: TapSample) = tapProbe.onTap(sample)

            override fun onDragStart() = dragProbe.onDragStart()

            override fun onDrag(sample: DragSample) = dragProbe.onDrag(sample)

            override fun onDragEnd(cancelled: Boolean, tMs: Long) = dragProbe.onDragEnd(cancelled)
        }

    @Composable
    override fun plannerProbeShowing(): Boolean = previewOn

    @Composable
    override fun PlannerProbe(modifier: Modifier) = PreviewProbeView(modifier)

    @Composable
    override fun volumeProbeShowing(): Boolean = volumeOn

    @Composable
    override fun VolumeProbe(modifier: Modifier) = VolumeProbeView(modifier)

    @OptIn(ExperimentalLayoutApi::class)
    @Composable
    override fun DockProbes(modifier: Modifier) {
        Column(
            modifier =
                modifier
                    .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                    .background(VisualConfig.probeFill)
                    .padding(UiConfig.DOCK_PANEL_PADDING),
            verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
        ) {
            Text(text = "Probes", color = PicoTheme.colorScheme.labelPrimary, style = PicoTheme.typography.titleMedium)
            Box(
                Modifier.width((DOCK_BAR_M * PlatformConfig.DOCK_DP_PER_M).dp)
                    .height(DOCK_BAR_HEIGHT.dp)
                    .background(VisualConfig.white)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
                verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
            ) {
                PROBE_BUTTONS.forEach { (label, cmd, arg) ->
                    Button(
                        onClick = { handle(DebugCommand(cmd, arg)) },
                        size = ButtonDefaults.buttonSize(height = UiConfig.MIN_TARGET_DP),
                        shape = GaiaButtons.pill,
                    ) {
                        Text(text = label)
                    }
                }
            }
        }
    }

    private fun handle(command: DebugCommand) {
        val session = container.gardenSession
        val arg = command.arg
        when (command.cmd) {
            "garden_host" -> {
                settings.headlessHost = arg == "headless"
                GaiaLog.evt("garden_host", "host" to if (settings.headlessHost) "headless" else "stage", "pending" to true)
            }
            "hmd" -> {
                settings.fakeHmd = arg == "fake"
                session.onHmdSourceChanged()
            }
            "hmd_pose" -> parsePose(arg)?.let { (x, z, heading) -> fakeHmd.moveTo(x, z, heading) }
            "hmd_jump" -> parsePose(arg)?.let { (x, z, heading) -> fakeHmd.jumpTo(x, z, heading) }
            "hmd_eye" -> arg?.toDoubleOrNull()?.let { fakeHmd.eyeM = it }
            "go_garden" -> session.goToGarden(OpenSource.DEBUG)
            "garden_open" -> session.openGarden(OpenSource.DEBUG)
            "garden_close" -> session.leaveGarden(CloseReason.DEBUG)
            "ground" ->
                when (arg) {
                    "up" -> session.groundUp()
                    "down" -> session.groundDown()
                    "ok" -> session.groundOk()
                }
            "pin_dock" -> session.setDockPinned(arg == "on")
            "probe_stage" -> stageProbe.run()
            "probe_light" -> lightProbe.toggle()
            "probe_blend" -> blendProbe.toggle()
            "probe_opacity" -> lightProbe.toggleOpacity()
            "probe_planes" -> planeProbe.runPlanes()
            "probe_mesh" -> {
                planeProbe.runMesh()
                planeProbe.runTracking()
            }
            "probe_browser_stage" -> platformProbes.runBrowserFromStage()
            "probe_permission" -> platformProbes.runPermissions()
            "probe_dock" -> dockProbe.run()
            "probe_hover" -> lightProbe.setHover(arg == "on")
            "probe_preview" -> previewOn = arg == "on"
            "probe_volume" -> probeVolume(arg)
            "volume_side" -> setVolumeSide(arg)
            "probe_picker" -> platformProbes.runPicker()
            "probe_export" -> platformProbes.runExport()
            "probe_keys" -> platformProbes.keysOn = arg == "on"
            "perf_map" -> perfMap = arg == "on"
            "preview_mode" -> setPreviewMode(arg)
            "preview_depth" -> setPreviewDepth(arg)
            "preview_clip" -> setPreviewClip(arg)
            "exporter" -> settings.exporter = if (arg == FAKE) FAKE else REAL
            "picker" -> settings.picker = if (arg == FAKE) FAKE else REAL
            "import_file" -> arg?.let { importWith(it, container.boundaryImport::start) }
            "import_plan_file" -> arg?.let { importWith(it, container.planImports::start) }
            "probe_tap_marker" -> arg?.toIntOrNull()?.let(tapProbe::hitMarker)
            "probe_anchor" -> anchorProbe.run(arg)
            "probe_content" -> setProbeContent(arg == "on")
            "probes_tool" -> settings.probesTool = arg != "off"
            "probe_result" -> recordResult(arg)
            "frame_probe" -> frameProbe.on = arg == "on"
            "dump_state" -> dumpState()
            "anchors" -> settings.anchors = arg
            "anchor_mode" -> arg?.let { settings.anchorMode = it }
            "recenter" -> recenter()
            "anchor_shift" -> anchorShift(arg)
            "pause_resume" -> pauseResume()
            "background" -> background()
            "pad" -> PadCommand.entries.firstOrNull { it.evt == arg }?.let(container.gardenSession::runPad)
            "tour" -> tour(arg)
            else -> planCommands.handle(command.cmd, arg)
        }
    }

    /**
     * The Garden volume's probe: `on|off` shows or hides the probe content in the volume, `open|close|minimize|restore` call the
     * container API on the volume (tag `garden`) from the app's latest Activity, and `narrow|wide` switch PlannerWindow's
     * constraints between 640 and 1280 dp. Each call logs `probe_volume_call op ok ms context`.
     */
    private fun probeVolume(arg: String?) {
        val context = container.activities.contextOr(container.app)
        val id = ContainerIds.GARDEN_VOLUME
        val tag = ContainerIds.VOLUME_TAG
        val call: (() -> Boolean)? =
            when (arg) {
                "on" -> { { volumeOn = true; true } }
                "off" -> { { volumeOn = false; true } }
                "open" -> { { context.openWindowContainer(id, tag, null); true } }
                "close" -> { { context.closeWindowContainer(id, tag); true } }
                "minimize" -> { { context.minimizeWindowContainer(id, tag) } }
                "restore" -> { { context.restoreWindowContainer(id, tag) } }
                "narrow" -> { { container.indoorDisplay.setInVolume(true); true } }
                "wide" -> { { container.indoorDisplay.setInVolume(false); true } }
                else -> null
            }
        if (call == null) return
        val started = System.nanoTime()
        val result = runCatching(call)
        GaiaLog.evt(
            "probe_volume_call",
            "op" to arg,
            "ok" to (result.getOrNull() ?: false),
            "error" to result.exceptionOrNull()?.javaClass?.simpleName,
            "ms" to (System.nanoTime() - started) / NANOS_PER_MS,
            "context" to context.javaClass.simpleName,
        )
    }

    /** DBG `volume_side left|right|top|bottom|system|off`: where the Garden volume opens next; off goes back to `VOLUME_SIDE`. */
    private fun setVolumeSide(arg: String?) {
        container.indoorDisplay.overrideVolumeSide(VolumeSide.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) })
        GaiaLog.evt("volume_side", "side" to container.indoorDisplay.volumeSide.value.name.lowercase())
    }

    /** DBG `preview_mode spatial|map|off`: which main area PlannerWindow shows; off goes back to `PREVIEW_MODE`. */
    private fun setPreviewMode(arg: String?) {
        settings.previewMode = arg?.takeIf { previewModeOf(it) != null }
        container.indoorDisplay.overrideMode(previewModeOf(settings.previewMode))
        GaiaLog.evt("preview_mode", "mode" to container.indoorDisplay.mode.value.name.lowercase())
    }

    /** DBG `preview_depth <m>|off`: the diorama's depth limit, 0 for none; off goes back to `PREVIEW_DEPTH_M`. */
    private fun setPreviewDepth(arg: String?) {
        val depth = arg?.toDoubleOrNull()?.takeIf { it >= 0.0 }
        settings.previewDepth = depth?.toString()
        container.indoorDisplay.overrideDepth(depth)
        GaiaLog.evt("preview_depth", "m" to container.indoorDisplay.depthM.value)
    }

    /** §5.7's `import_file` and `import_plan_file`: with the fake picker on, the next pick is `getExternalFilesDir("debug")/<path>`. */
    private fun importWith(path: String, start: () -> Unit) {
        if (settings.picker != FAKE) {
            GaiaLog.evt("intent_ignored", "reason" to "picker_not_fake")
            return
        }
        fakePicker.next = path
        start()
    }

    /** DBG `preview_clip portal|none|off`: whether the diorama shows through a portal; off goes back to `PREVIEW_CLIP`. */
    private fun setPreviewClip(arg: String?) {
        settings.previewClip = arg?.takeIf { previewClipOf(it) != null }
        container.indoorDisplay.overrideClip(previewClipOf(settings.previewClip))
        GaiaLog.evt("preview_clip", "clip" to container.indoorDisplay.clip.value.name.lowercase())
    }

    private fun previewClipOf(arg: String?): PreviewClip? = PreviewClip.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }

    private fun previewModeOf(arg: String?): PreviewMode? =
        when (arg) {
            PREVIEW_SPATIAL -> PreviewMode.SPATIAL_VIEW
            PREVIEW_MAP -> PreviewMode.MAP_2D
            else -> null
        }

    /** Debug addition to §5.7: the discs and drag cube off, for the memory baseline (task 12). */
    private fun setProbeContent(on: Boolean) {
        settings.probeContent = on
        val garden = scene ?: return
        if (on) {
            showProbeContent(garden)
        } else {
            tapProbe.detach()
            dragProbe.detach()
        }
    }

    /** DBG `recenter`: what a recenter looks like from here. The head and the fake anchors' Stage poses jump together. */
    /**
     * DBG `tour window|garden|next|back|skip|reset|done|controls|state`: starts a tour, presses its card's buttons, makes both start by
     * themselves again (reset) or neither (done, for scripted passes after `pm clear`), opens Settings → Help → Controls, or logs
     * `tour_state`.
     */
    private fun tour(arg: String?) {
        val tours = container.tours
        when (arg) {
            "window" -> tours.start(TourId.WINDOW)
            "garden" -> tours.start(TourId.GARDEN)
            "next" -> tours.next()
            "back" -> tours.back()
            "skip" -> tours.skip()
            "reset" -> tours.resetDone()
            "done" -> tours.markAllDone()
            "controls" -> tours.showControls()
            "practice_tap" -> tours.practice(TourSignal.PRACTICE_TAP)
            "practice_drag" -> tours.practice(TourSignal.PRACTICE_DRAG)
            "state" -> {
                val running = tours.state.value
                val (n, of) = running?.position(tours.context.value) ?: (0 to 0)
                val settings = container.settings.state.value
                GaiaLog.evt(
                    "tour_state",
                    "tour" to running?.tour?.key,
                    "step" to running?.step?.id,
                    "n" to n,
                    "of" to of,
                    "window_done" to settings.tourWindowDone,
                    "garden_done" to settings.tourGardenDone,
                )
            }
            else -> GaiaLog.evt("intent_ignored", "reason" to "tour_arg")
        }
    }

    private fun recenter() {
        val hmd = container.gardenSession.hmd
        val head = Vec2(hmd.x, hmd.z)
        val next = head + Vec2(RECENTER_DX_M, 0.0)
        fakeAnchors.moveWithHead(head, next, RECENTER_TURN_DEG)
        fakeHmd.jumpTo(next.x, next.z, hmd.headingDeg + RECENTER_TURN_DEG)
    }

    /** DBG `anchor_shift "dx dz"`: the fake anchors move while the head doesn't, as a live transform update would. */
    private fun anchorShift(arg: String?) {
        val values = arg?.trim()?.split(WHITESPACE)?.mapNotNull(String::toDoubleOrNull) ?: return
        if (values.size != 2) return
        fakeAnchors.moveWithHead(Vec2.ZERO, Vec2(values[0], values[1]), 0.0)
    }

    /** DBG `pause_resume`: the garden's lifecycle events, in order, as the Stage would see them (SP-11). */
    private fun pauseResume() {
        val session = container.gardenSession
        GaiaLog.evt("lifecycle", "container" to ContainerIds.GARDEN, "state" to "background")
        session.onBackground()
        GaiaLog.evt("lifecycle", "container" to ContainerIds.GARDEN, "state" to "foreground")
        session.onForeground()
    }

    /** DBG `background`: Home with the garden open, and no way back but "Go to garden" (ON_STOP without ON_DESTROY). */
    private fun background() {
        GaiaLog.evt("lifecycle", "container" to ContainerIds.GARDEN, "state" to "background")
        container.gardenSession.onBackground()
    }

    private fun recordResult(arg: String?) {
        val parts = arg?.split("=", limit = 2) ?: return
        if (parts.size != 2) return
        settings.putProbeResult(parts[0], parts[1])
        GaiaLog.evt("probe_result", "key" to parts[0], "value" to parts[1])
    }

    private fun dumpState() {
        val session = container.gardenSession
        val state = session.state.value
        val plan = container.planSession.state.value
        val mode = plan.editor.mode
        val transform = state.align.transform
        val sun = container.sunSession.state.value
        val ground = container.groundSession.state.value
        val lods = plan.plan.items.groupingBy { state.lod[it.uid] ?: LodState.NEAR }.eachCount()
        GaiaLog.evt(
            "state",
            "stage_open" to state.stageOpen,
            "host" to state.hostKind,
            "align" to state.align.step.javaClass.simpleName,
            "ground_y" to state.groundOffsetM,
            "hmd" to state.hmdKind,
            "dock_pinned" to state.dockPinned,
            "dock_at" to session.dock.let { "${fmt(it.x)}:${fmt(it.y)}:${fmt(it.z)}" },
            "dock_yaw" to fmt(session.dock.yawDeg),
            "dock_follows" to state.dockFollows,
            "plan_hidden" to state.planHidden,
            "garden_menu" to (state.gardenMenu != null),
            "picker" to state.itemPicker?.uids?.joinToString(","),
            "step_card" to session.stepCard.takeIf { it.placed }?.let { "${fmt(it.x)}:${fmt(it.y)}:${fmt(it.z)}" },
            "probe_yaw" to frameProbe.yawDeg,
            "mode" to mode.name,
            "selected" to plan.editor.selectedUid,
            "armed" to (mode as? EditorMode.Armed)?.typeId,
            "keep" to plan.editor.keepPlacing,
            "items" to plan.plan.items.size,
            "items_xz" to plan.plan.items.joinToString(",") { "${it.uid}:${fmt(it.x)}:${fmt(it.z)}" },
            "region" to plan.plan.region,
            "units" to plan.plan.units,
            "psi" to transform?.psiDeg,
            "tx" to transform?.tx,
            "tz" to transform?.tz,
            "markers" to plan.plan.site.markers.joinToString(",") { "${it.id}:${fmt(it.x)}:${fmt(it.z)}" },
            "faded" to state.faded.size,
            "plan" to plan.plan.id,
            "plans" to container.planLibrary.index.value.plans.size,
            "anchors" to MarkerId.entries.joinToString(",") { "${it.name}:${plan.plan.site.marker(it)?.anchorId ?: "none"}" },
            "stale" to state.align.stale,
            "vertices" to plan.plan.plot.vertices.joinToString(",") { "${fmt(it.x)}:${fmt(it.z)}" },
            "statuses" to container.planRules.state.value.result.statuses.entries.joinToString(",") { (uid, status) -> "$uid:${status.key}" },
            "measurements" to plan.plan.measurements.size,
            "pins" to plan.plan.pins.size,
            "light_mode" to state.lightMode.name.lowercase(),
            "light_on" to (state.lightMode != LightMode.UNLIT_BAKED),
            "sun_az" to sun.angles?.azimuthDeg,
            "sun_el" to sun.angles?.elevationDeg,
            "shadows" to sun.shadows,
            "ground_mode" to ground.kind,
            "lod" to LodState.entries.joinToString(":") { "${lods[it] ?: 0}" },
            "items_dy" to plan.plan.items.joinToString(",") { "${it.uid}:${fmt(it.dy)}:${fmt(ground.autoDy[it.uid] ?: 0.0)}" },
            "head_x" to session.hmd.x,
            "head_y" to session.hmd.y,
            "head_z" to session.hmd.z,
            "heading" to session.hmd.headingDeg,
            "head_valid" to session.hmd.valid,
        )
    }

    private fun fmt(value: Double): String = String.format(Locale.US, "%.2f", value)

    private fun parsePose(arg: String?): Triple<Double, Double, Double>? {
        val values = arg?.trim()?.split(WHITESPACE)?.mapNotNull(String::toDoubleOrNull) ?: return null
        return if (values.size == POSE_VALUES) Triple(values[0], values[1], values[2]) else null
    }

    /** `perf_frame p95_us max_us` every 10 s while ticks arrive (§5.7). */
    private class FrameStats : FrameDriver.Observer {
        private val samples = LongArray(CAPACITY)
        private var count = 0
        private var lastReportMs = NEVER

        override fun onTick(durationNanos: Long, nowMs: Long) {
            if (lastReportMs == NEVER) lastReportMs = nowMs
            if (count < CAPACITY) samples[count++] = durationNanos
            if (nowMs - lastReportMs < REPORT_MS || count == 0) return
            samples.sort(0, count)
            val p95 = samples[(count * P95).toInt().coerceAtMost(count - 1)]
            GaiaLog.evt("perf_frame", "p95_us" to p95 / NANOS_PER_US, "max_us" to samples[count - 1] / NANOS_PER_US, "ticks" to count)
            count = 0
            lastReportMs = nowMs
        }

        private companion object {
            const val CAPACITY = 2048
            const val REPORT_MS = 10_000L
            const val P95 = 0.95
            const val NANOS_PER_US = 1000L
            const val NEVER = Long.MIN_VALUE
        }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val ANCHORS_FAKE = "fake"
        const val ANCHORS_REAL = "real"
        const val RECENTER_DX_M = 1.0
        const val RECENTER_TURN_DEG = 30.0
        const val OPENER_FAKE = "fake"
        const val OPENER_FAIL = "fail"
        const val GROUND_FAKE = "fake"
        const val GROUND_PLANES = "planes"
        const val GROUND_FLAT = "flat"
        const val FAKE = "fake"
        const val REAL = "real"
        const val PREVIEW_SPATIAL = "spatial"
        const val PREVIEW_MAP = "map"
        const val NANOS_PER_MS = 1_000_000.0
        const val POSE_VALUES = 3
        const val DOCK_BAR_M = 0.10
        const val DOCK_BAR_HEIGHT = 6
        val PROBE_BUTTONS =
            listOf(
                Triple("Discs and cube on", "probe_content", "on"),
                Triple("Discs and cube off", "probe_content", "off"),
                Triple("Stage", "probe_stage", null),
                Triple("Dock bars", "probe_dock", null),
                Triple("Light", "probe_light", null),
                Triple("Blend", "probe_blend", null),
                Triple("Opacity", "probe_opacity", null),
                Triple("Hover on", "probe_hover", "on"),
                Triple("Hover off", "probe_hover", "off"),
                Triple("Spin on", "frame_probe", "on"),
                Triple("Spin off", "frame_probe", "off"),
                Triple("Anchor create", "probe_anchor", "create"),
                Triple("Anchor load", "probe_anchor", "load"),
                Triple("Anchor remove", "probe_anchor", "remove"),
                Triple("Planes", "probe_planes", null),
                Triple("Mesh", "probe_mesh", null),
                Triple("Browser", "probe_browser_stage", null),
                Triple("Permissions", "probe_permission", null),
                Triple("State", "dump_state", null),
            )
    }
}
