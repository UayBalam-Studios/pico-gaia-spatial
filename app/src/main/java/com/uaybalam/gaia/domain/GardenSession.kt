package com.uaybalam.gaia.domain

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.config.BuyFromStage
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.config.DragMode
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.LinkConfig
import com.uaybalam.gaia.core.config.PickConfig
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorNotice
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.garden.AlignEvent
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.AlignNotice
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.AlignSource
import com.uaybalam.gaia.core.garden.AlignTransform
import com.uaybalam.gaia.core.garden.AlignmentFlow
import com.uaybalam.gaia.core.garden.AnchorRequest
import com.uaybalam.gaia.core.garden.ControllerMap
import com.uaybalam.gaia.core.garden.DockDrag
import com.uaybalam.gaia.core.garden.DockEvent
import com.uaybalam.gaia.core.garden.DockFollow
import com.uaybalam.gaia.core.garden.DockOcclusion
import com.uaybalam.gaia.core.garden.DragSlop
import com.uaybalam.gaia.core.garden.GardenMenuPlacement
import com.uaybalam.gaia.core.garden.FadeItem
import com.uaybalam.gaia.core.garden.FadePlanner
import com.uaybalam.gaia.core.garden.HmdSample
import com.uaybalam.gaia.core.garden.ItemPick
import com.uaybalam.gaia.core.garden.LodPlanner
import com.uaybalam.gaia.core.garden.LodState
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.MenuPose
import com.uaybalam.gaia.core.garden.MotionState
import com.uaybalam.gaia.core.garden.PadCommand
import com.uaybalam.gaia.core.garden.PlaceMath
import com.uaybalam.gaia.core.garden.PressInput
import com.uaybalam.gaia.core.garden.QuickMenuPlacement
import com.uaybalam.gaia.core.garden.RecenterDetector
import com.uaybalam.gaia.core.garden.ReleaseRewind
import com.uaybalam.gaia.core.garden.StepCardFollow
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.log.Evt
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.NorthSource
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.Rejection
import com.uaybalam.gaia.core.plan.SunMode
import com.uaybalam.gaia.core.plan.SunSettings
import com.uaybalam.gaia.core.safety.SafetySchedule
import com.uaybalam.gaia.core.sun.SunClock
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.controller.PadSource
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.ecs.DragSample
import com.uaybalam.gaia.ecs.GestureSink
import com.uaybalam.gaia.ecs.TapSample
import com.uaybalam.gaia.ecs.TapTarget
import com.uaybalam.gaia.log.GaiaLog
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What started a garden visit (`garden_open_requested source`). */
enum class OpenSource(val evt: String) { BUTTON("button"), CARD("card"), DEBUG("debug") }

/** Why the garden closed (`stage_closed reason`). */
enum class CloseReason(val evt: String) {
    USER("user"),
    SYSTEM("system"),
    BUY("buy"),
    PLAN("plan"),
    REOPEN("reopen"),
    DEBUG("debug"),

    /** Close Gaia, from the garden menu (2026-11-27): the windows close after the garden, once the plan is saved. */
    CLOSE_APP("close_app"),
}

/** The notices the garden can show (UI-22): [key] is the `notice key` keyword. */
enum class NoticeKey(val key: String) {
    TOO_FAR("too_far"),
    WALK_CLOSER("walk_closer"),
    AIM_CLOSER("aim_closer"),
    TRACKING("tracking"),
    LIMIT("limit"),
    MARKERS_CLOSE("markers_close"),
    MARKERS_FAR("markers_far"),
    MARKERS_SHORT("markers_short"),

    /** The taps missed the saved markers or corners a little, and were used anyway (2026-11-27). */
    MARKERS_OFF("markers_off"),
    CORNERS_OFF("corners_off"),

    /** The taps missed them by too much: the steps start again at the first one (2026-11-27). */
    MARKERS_RETRY("markers_retry"),
    CORNERS_RETRY("corners_retry"),

    /** The plan is hidden, or a tap on it was ignored because it is (2026-11-27). */
    PLAN_HIDDEN("plan_hidden"),

    /** An item from the picker is moving: the next tap on the ground puts it there (2026-11-27). */
    TAP_TO_MOVE("tap_to_move"),
    MAX_ITEMS("max_items"),
    HEAD_TRACKING("head_tracking"),
    CONTROLLER("controller"),
    DOCK_UNPINNED("dock_unpinned"),
    BREAK("break"),
    PINS_MAX("pins_max"),
    MEASURES_MAX("measures_max"),
    BOUNDARY_CROSS("boundary_cross"),
    BOUNDARY_SMALL("boundary_small"),
    BOUNDARY_LARGE("boundary_large"),
    BOUNDARY_FEW("boundary_few"),
    BOUNDARY_MANY("boundary_many"),
}

/** The dock's tools (UI-15). Probes is a debug build's. */
enum class DockTool { ADD, SELECT, MEASURE, BOUNDARY, PINS, SUN, SITE, PROBES }

/** Everything the window and the dock show about the garden. */
/** An item's quick menu, which a long pinch opened (2026-11-25): for which item, and where it stands. */
data class QuickMenu(val uid: String, val pose: MenuPose)

/** What the quick menu's buttons do. */
enum class QuickAction(val evt: String) {
    TURN("turn"),
    RAISE("raise"),
    LOWER("lower"),
    BRING_HERE("bring_here"),
    DUPLICATE("duplicate"),
    DELETE("delete"),
    CLOSE("close"),
}

/**
 * The item picker (headset feedback, 2026-11-27): the items near where a tap landed, nearest first, so one of several that overlap
 * can be chosen, moved or removed; and where its panel stands.
 */
data class ItemPicker(val uids: List<String>, val pose: MenuPose)

/** What the garden menu's buttons do (2026-11-27). */
enum class GardenMenuAction(val evt: String) {
    LEAVE("leave"),
    CLOSE_APP("close_app"),
    BRING_DOCK("bring_dock"),
    HIDE_PLAN("hide_plan"),
    CLOSE("close"),
}

/** What the item picker's rows do. */
enum class PickAction(val evt: String) { SELECT("select"), MOVE("move"), REMOVE("remove"), CLOSE("close") }

data class GardenState(
    val openFailed: Boolean = false,
    val stageOpen: Boolean = false,
    val hostKind: String = "",
    val hmdKind: String = "",
    val groundOffsetM: Double = 0.0,
    val dockPinned: Boolean = false,
    val notice: NoticeKey? = null,
    val exitReminderPending: Boolean = false,
    val align: AlignState = AlignState(),
    val hasHeadPose: Boolean = false,
    val faded: Set<String> = emptySet(),
    /** Items standing between the user and the dock, which lose their colliders (`DockOcclusion`). */
    val dockBlockers: Set<String> = emptySet(),
    val fadeManual: Boolean = false,
    val showLabels: Boolean = true,
    val labelScale: Double = 1.0,
    val revealedMarker: MarkerId? = null,
    val dockTool: DockTool = DockTool.ADD,
    val anchorsUnsaved: Boolean = false,
    val breakMinutes: Int? = null,
    val lod: Map<String, LodState> = emptyMap(),
    val lightMode: LightMode = PlatformConfig.LIGHT_MODE,
    val forcePh: Boolean = false,
    val modelsMissing: Set<String> = emptySet(),
    val quickMenu: QuickMenu? = null,
    val itemPicker: ItemPicker? = null,
    /** Hide plan (2026-11-27): everything the plan puts in the garden is hidden, and taps on it do nothing, until it's shown again. */
    val planHidden: Boolean = false,
    /** Whether the dock follows the user (Settings' "Dock follows me", off by default since 2026-11-27). */
    val dockFollows: Boolean = false,
    /** The garden menu's pose while it's open (2026-11-27): a long press on empty ground opens it. */
    val gardenMenu: MenuPose? = null,
)

/**
 * The garden session (FR-30): opening and leaving, the headset pose, alignment, the dock and notices, and where the garden's
 * gestures go (SP-06). App-scoped, so nothing is lost when the Stage closes and DBG commands reach it on the headless host.
 * Every call and [onFrame] run on the main thread. [onFrame] allocates nothing on a normal frame.
 */
class GardenSession(
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val permissions: PermissionGate,
    private val plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val saver: AutoSaver,
    private val settings: SettingsSession,
    private val anchors: SiteAnchors,
    private val retryOrphans: () -> Unit,
    private val rules: PlanRules,
    private val ground: GroundSession,
    private val cornerLabel: (String) -> String,
    private val links: LinkCoordinator,
    private val catalogs: CatalogSource,
    private val hostFor: () -> GardenHost,
    private val hmdFor: () -> HmdPoseSource,
    private val padFor: () -> PadSource,
) : GestureSink {
    private val _state = MutableStateFlow(GardenState())
    val state: StateFlow<GardenState> = _state.asStateFlow()

    private val _mapUser = MutableStateFlow<UserPose?>(null)

    /** The user on the plan, refreshed at [DockConfig.MINIMAP_HZ] for the mini-map and the status line. */
    val mapUser: StateFlow<UserPose?> = _mapUser.asStateFlow()

    /** The latest headset pose, refilled by [onFrame]. */
    val hmd = HmdSample()

    /** The dock's pose; DockPlacer copies it to the entity. */
    val dock = DockFollow()

    /** The step card's pose while the site is being set up (2026-11-27); `StepCardPlacer` copies it to the entity. */
    val stepCard = StepCardFollow()

    val motion = MotionState()
    private val recenter = RecenterDetector()
    private val fades = FadePlanner()
    private val lods = LodPlanner()

    private var host: GardenHost? = null
    private var hmdSource: HmdPoseSource? = null
    private var padSource: PadSource? = null
    private val pad = ControllerMap()
    private var lastSource = OpenSource.BUTTON
    private var openRequestedAtMs = 0L
    private var closeReason: CloseReason? = null
    private var minimized = false
    private var restored = false
    private var dockPlaced = false
    private var shownAtFrameMs = NOT_SET
    private var noticeShownAtMs = NOT_SET
    private var revealedAtMs = NOT_SET
    private var paused = false
    private var lastFrameMs = 0L
    private var lastFadeMs = NOT_SET
    private var lastLodMs = NOT_SET
    private var lastMapMs = NOT_SET
    private var lastRefreshMs = NOT_SET
    private var breaksShown = 0
    private var loadJob: Job? = null
    private var reopenJob: Job? = null
    private var dragUid: String? = null
    private var dragSeen = false
    private var dragGrab: Vec2? = null
    private var dragFollowLogged = false

    /** The visit's first head pose was checked against the floor (`AlignEvent.HeadHeight`); a recenter or a resume checks again. */
    private var headChecked = false
    private var dragInput = PressInput.RAY

    /** A drag moved an item since the latest press, so that press's release is no tap on it. */
    private var dragApplied = false
    private val slop = DragSlop()
    private val rewind = ReleaseRewind()

    /** A drag of the dock by its bar (2026-11-24, the human's ask). */
    private val dockDrag = DockDrag()

    /** The item a two-hand twist holds (2026-11-25), and how far it has turned. */
    private var twistUid: String? = null
    private var twistDeg = 0.0

    /** How gaze and pinch moves an item (FR-10); DBG `hand_drag` changes both until the tester settles them. */
    private var handDragMode = GardenConfig.HAND_DRAG_MODE
    private var handDragScale = GardenConfig.HAND_DRAG_SCALE
    private var pendingBuy: PendingBuy? = null
    private val plannerStarted = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val _toolChosen = MutableSharedFlow<DockTool>(extraBufferCapacity = TOUR_EVENT_BUFFER)
    private val _dockShown = MutableSharedFlow<Unit>(extraBufferCapacity = TOUR_EVENT_BUFFER)

    /** A tool the user picked on the rail (or DBG `dock_tool`), for the garden tour's "try it" steps. */
    val toolChosen: SharedFlow<DockTool> = _toolChosen.asSharedFlow()

    /** The dock was first placed in front of the user on this visit. */
    val dockShown: SharedFlow<Unit> = _dockShown.asSharedFlow()

    private class PendingBuy(val type: CatalogItem, val index: Int)

    /** True while the user pinches the dock: the dock doesn't glide then (FR-31). */
    var dockBusy = false

    /** The Reduce motion setting: the dock jumps instead of gliding. */
    var reduceMotion = false
        private set

    /** The dp the dock's panel really got, for `probe_dock`. */
    var dockPanelWidthDp = 0f

    /** The SDK's `PhysicalLengthConverter` rule in the Stage, for `probe_dock`. */
    var stageDpPerM = 0f

    init {
        scope.launch {
            settings.state.collect { current ->
                reduceMotion = current.reduceMotion
                _state.update {
                    it.copy(showLabels = current.showLabels, labelScale = current.labelScale.factor, dockFollows = current.dockFollow)
                }
            }
        }
        scope.launch { _state.map { it.align.transform }.distinctUntilChanged().collect(ground::setTransform) }
    }

    /**
     * "Go to garden": permissions, then the Stage (F2). The outdoor checklist that came first is gone (the human's ask,
     * 2026-11-24).
     */
    fun goToGarden(source: OpenSource) = openGarden(source)

    /** Opens the garden. */
    fun openGarden(source: OpenSource) {
        if (_state.value.stageOpen) {
            reopenBackgrounded(source)
            return
        }
        lastSource = source
        val chosen = hostFor()
        host = chosen
        _state.update { it.copy(openFailed = false, hostKind = chosen.kind) }
        GaiaLog.evt("garden_host", "host" to chosen.kind)
        scope.launch {
            plans.state.first { it.ready }
            permissions.requestForGarden()
            openRequestedAtMs = clock.elapsedMs()
            GaiaLog.evt("garden_open_requested", "source" to source.evt)
            chosen.open(this@GardenSession) { reason ->
                GaiaLog.evt("stage_open_failed", "reason" to reason)
                _state.update { it.copy(openFailed = true) }
            }
        }
    }

    /**
     * Home sends the Stage to the background (ON_PAUSE, ON_STOP) without closing it, so its content stays composed, `stageOpen`
     * stays true, and "Go to garden" used to do nothing until the process died. Pressed while the Stage is stopped, it closes that
     * Stage and starts a new visit. If the close doesn't come back in time, it asks the host to open the garden again, which brings
     * the stopped Stage back to the front.
     */
    private fun reopenBackgrounded(source: OpenSource) {
        if (!paused) {
            GaiaLog.evt("intent_ignored", "reason" to "stage_open")
            return
        }
        if (reopenJob?.isActive == true) return
        GaiaLog.evt("stage_reopen", "from" to "background")
        reopenJob =
            scope.launch {
                leaveGarden(CloseReason.REOPEN)
                withTimeoutOrNull(CLOSE_WAIT_MS) { _state.first { !it.stageOpen } }
                if (!_state.value.stageOpen) {
                    goToGarden(source)
                    return@launch
                }
                GaiaLog.evt("stage_reopen_failed", "reason" to "close_timeout")
                host?.open(this@GardenSession) { reason ->
                    GaiaLog.evt("stage_open_failed", "reason" to reason)
                    _state.update { it.copy(openFailed = true) }
                }
            }
    }

    /** The snackbar's Try again. */
    fun retryOpen() = openGarden(lastSource)

    fun onOpenFailureShown() = _state.update { it.copy(openFailed = false) }

    /** Leave garden (the dock) or a debug close (FR-30). */
    fun leaveGarden(reason: CloseReason) {
        if (!_state.value.stageOpen) return
        closeReason = reason
        // The API reference allows restoring only while a Stage is open, so this comes before the close.
        restoreWindow("before_close")
        host?.close(this)
    }

    /** A plan is about to change: FR-35 closes the Stage first, and this waits until it's closed. */
    suspend fun closeForPlanChange() {
        leaveGarden(CloseReason.PLAN)
        withTimeoutOrNull(CLOSE_WAIT_MS) { _state.first { !it.stageOpen } }
    }

    /** The garden's content appeared: the Stage's first composition, or the headless host's open. */
    fun onGardenShown() {
        GaiaLog.evt("stage_opened", "style" to "mixed", "ms" to clock.elapsedMs() - openRequestedAtMs)
        dockPlaced = false
        shownAtFrameMs = NOT_SET
        paused = false
        closeReason = null
        restored = false
        lastFadeMs = NOT_SET
        lastLodMs = NOT_SET
        lastMapMs = NOT_SET
        lastRefreshMs = NOT_SET
        breaksShown = 0
        dragUid = null
        dragSeen = false
        dockDrag.cancel()
        twistUid = null
        headChecked = false
        motion.reset()
        recenter.reset()
        fades.reset()
        lods.reset()
        startHmd(hmdFor())
        startPad(padFor())
        dock.reset()
        stepCard.reset()
        _state.update {
            it.copy(
                stageOpen = true,
                groundOffsetM = 0.0,
                dockPinned = false,
                notice = null,
                align = AlignState(loadToken = it.align.loadToken),
                faded = emptySet(),
                dockBlockers = emptySet(),
                revealedMarker = null,
                anchorsUnsaved = !anchors.available,
                breakMinutes = null,
                dockTool = DockTool.ADD,
                lod = emptyMap(),
                quickMenu = null,
                itemPicker = null,
                planHidden = false,
                gardenMenu = null,
            )
        }
        _mapUser.value = null
        GaiaLog.evt("ground_set", "y" to 0.0, "source" to "system")
        val ok = host?.minimizeWindow() ?: false
        minimized = ok
        GaiaLog.evt("window_minimized", "ok" to ok)
        anchors.start()
        ground.start()
        retryOrphans()
        runAlign(AlignEvent.Start(anchors.available))
    }

    /** The entity tree is built (`garden_ready`). */
    fun onSceneReady(tris: Int, items: Int) {
        GaiaLog.evt("garden_ready", "ms" to clock.elapsedMs() - openRequestedAtMs, "tris" to tris, "items" to items)
    }

    /** The garden's content left: Leave garden, a system close or the headless host's close. */
    fun onGardenGone() {
        if (!_state.value.stageOpen) return
        val reason = closeReason ?: CloseReason.SYSTEM
        closeReason = null
        cancelGestures()
        edit(EditorIntent.DiscardWalk)
        if (plans.state.value.editor.mode != EditorMode.Idle) edit(EditorIntent.Cancel)
        hmdSource?.stop()
        hmdSource = null
        padSource?.stop()
        padSource = null
        loadJob?.cancel()
        anchors.stop()
        ground.stop()
        GaiaLog.evt("stage_closed", "reason" to reason.evt)
        if (minimized && !restored) restoreWindow("after_close")
        val closingApp = reason == CloseReason.CLOSE_APP
        _state.update {
            it.copy(
                stageOpen = false,
                notice = null,
                exitReminderPending = !closingApp,
                faded = emptySet(),
                dockBlockers = emptySet(),
                gardenMenu = null,
            )
        }
        noticeShownAtMs = NOT_SET
        val closing = host
        scope.launch {
            saver.flush()
            // Close Gaia: the windows go only once the plan is on disk.
            if (closingApp) closing?.closeApp()
        }
        openPendingBuy()
    }

    fun onExitReminderShown() = _state.update { it.copy(exitReminderPending = false) }

    /** Headset off or home while in the garden (SP-11). */
    fun onBackground() {
        dockBusy = false
        paused = true
        cancelGestures()
        scope.launch { saver.flush() }
    }

    /** Back from the background: the Stage frame may have moved (FR-30). */
    fun onForeground() {
        val resuming = paused
        paused = false
        recenter.reset()
        if (resuming && _state.value.stageOpen) {
            headChecked = false
            runAlign(AlignEvent.Rebase(REBASE_RESUME, anchors.available))
        }
    }

    /** PlannerWindow came to the foreground; a buy from the garden waits for this (FR-13). */
    fun onPlannerForeground() {
        plannerStarted.tryEmit(Unit)
    }

    /** Ground check: Raise. */
    fun groundUp() = runAlign(AlignEvent.GroundUp)

    /** Ground check: Lower. */
    fun groundDown() = runAlign(AlignEvent.GroundDown)

    /** Ground check: Looks right. */
    fun groundOk() = runAlign(AlignEvent.GroundOk)

    /** The Site panel's Ground check. */
    fun groundCheckAgain() = runAlign(AlignEvent.GroundCheckAgain)

    /** Place here with an item armed. In a marker step it's DBG `here` only: the dock's "at my feet" button is gone (headset feedback). */
    fun here() {
        val step = _state.value.align.step
        if (step is AlignStep.PinchA || step is AlignStep.PinchB) {
            userGround()?.let { runAlign(AlignEvent.Here(it)) }
        } else {
            edit(EditorIntent.PlaceHere)
        }
    }

    /** A marker step's Back. */
    fun alignBack() = runAlign(AlignEvent.Back)

    /** A step started from ALIGNED: back to the alignment, unchanged. */
    fun alignCancel() = runAlign(AlignEvent.Cancel)

    /** "Pinch my markers instead", while the anchors load. */
    fun pinchInstead() = runAlign(AlignEvent.PinchInstead)

    /** The Site panel's Re-align with markers. */
    fun realignMarkers() {
        endEditing()
        runAlign(AlignEvent.RealignMarkers)
    }

    /** The Site panel's Change markers. */
    fun changeMarkers() {
        endEditing()
        runAlign(AlignEvent.ChangeMarkers)
    }

    /** The Site panel's Re-align by two corners. */
    fun realignCorners() {
        endEditing()
        runAlign(AlignEvent.RealignCorners)
    }

    /** The Boundary panel's Fit boundary to two corners. */
    fun fitBoundary() {
        endEditing()
        runAlign(AlignEvent.FitBoundary)
    }

    /** A walk stays through these steps: its corners are in plan meters, and re-aligning is how a paused one resumes (FR-17). */
    private fun endEditing() {
        val mode = plans.state.value.editor.mode
        if (mode != EditorMode.Idle && mode !is EditorMode.Walking) edit(EditorIntent.Cancel)
    }

    /** The corner list, or DBG `corners`. */
    fun pickCorners(i: Int, j: Int) = runAlign(AlignEvent.PickCorners(i, j))

    /** The side offer's Update side. */
    fun sideUpdate() = runAlign(AlignEvent.SideUpdate)

    /** The side offer's Keep. */
    fun sideKeep() = runAlign(AlignEvent.SideKeep)

    fun chooseLabel(marker: MarkerId, label: String) = runAlign(AlignEvent.Label(marker, label))

    /** DBG `align_skip`. */
    fun debugAlignSkip() = runAlign(AlignEvent.DebugSkip)

    /** DBG `align_identity`. */
    fun debugAlignIdentity() = runAlign(AlignEvent.DebugIdentity)

    /** DBG `break_now`: the next break reminder, without waiting for it. */
    fun debugBreakNow() = remindBreak(settings.state.value.breakMinutes.takeIf { it > 0 } ?: SafetyConfig.BREAK_DEFAULT_MIN)

    private fun runAlign(event: AlignEvent) {
        val result = AlignmentFlow.reduce(_state.value.align, event, plans.state.value.plan, clock.epochMs(), cornerLabel)
        result.events.forEach(GaiaLog::emit)
        result.actions.forEach { coordinator.apply(it) }
        _state.update { it.copy(align = result.state, groundOffsetM = result.state.groundY) }
        if (result.state.step != AlignStep.Aligned) {
            closeItemPicker("align")
            closeQuickMenu("align")
        }
        result.notices.forEach { showNotice(noticeFor(it)) }
        result.anchors?.let(::runAnchors)
        startToolMode()
    }

    /** What the flow asked of the anchors (FR-07). They run off this call, and a load answers back into the flow. */
    private fun runAnchors(request: AnchorRequest) {
        val planId = plans.state.value.plan.id
        val transform = _state.value.align.transform
        when (request) {
            is AnchorRequest.Load -> {
                loadJob?.cancel()
                loadJob =
                    scope.launch {
                        val found = anchors.load(request.ids)
                        runAlign(AlignEvent.AnchorsLoaded(request.token, found.poses, found.reason))
                    }
            }
            is AnchorRequest.ReplaceBoth ->
                if (transform != null) {
                    scope.launch { setAnchorsSaved(anchors.replaceBoth(planId, transform, request.old)) }
                }
            is AnchorRequest.CreateMissing ->
                if (transform != null) {
                    scope.launch { setAnchorsSaved(anchors.createMissing(planId, transform, request.marker)) }
                }
        }
    }

    private fun setAnchorsSaved(saved: Boolean) = _state.update { it.copy(anchorsUnsaved = !saved) }

    private fun noticeFor(notice: AlignNotice): NoticeKey =
        when (notice) {
            AlignNotice.AIM_CLOSER -> NoticeKey.AIM_CLOSER
            AlignNotice.MARKERS_CLOSE -> NoticeKey.MARKERS_CLOSE
            AlignNotice.MARKERS_FAR -> NoticeKey.MARKERS_FAR
            AlignNotice.MARKERS_SHORT -> NoticeKey.MARKERS_SHORT
            AlignNotice.MARKERS_OFF -> NoticeKey.MARKERS_OFF
            AlignNotice.MARKERS_RETRY -> NoticeKey.MARKERS_RETRY
            AlignNotice.CORNERS_OFF -> NoticeKey.CORNERS_OFF
            AlignNotice.CORNERS_RETRY -> NoticeKey.CORNERS_RETRY
            AlignNotice.BOUNDARY_CROSS -> NoticeKey.BOUNDARY_CROSS
            AlignNotice.BOUNDARY_SMALL -> NoticeKey.BOUNDARY_SMALL
            AlignNotice.BOUNDARY_LARGE -> NoticeKey.BOUNDARY_LARGE
        }

    fun arm(typeId: String) = edit(EditorIntent.Arm(typeId))

    /** Cancel, in the dock or from a window button. */
    fun cancel() = edit(EditorIntent.Cancel)

    fun setKeepPlacing(on: Boolean) = edit(EditorIntent.SetKeepPlacing(on))

    fun beginMove() = edit(EditorIntent.BeginMove)

    fun bringHere() = edit(EditorIntent.BringHere)

    fun nudge(dir: NudgeDir) = edit(EditorIntent.NudgeBy(dir))

    fun rotate(deltaDeg: Double) = edit(EditorIntent.Rotate(deltaDeg))

    fun raise(up: Boolean) = edit(EditorIntent.Raise(up))

    fun duplicate() = edit(EditorIntent.Duplicate)

    fun delete() = edit(EditorIntent.Delete)

    fun undo() = coordinator.undo()

    fun redo() = coordinator.redo()

    fun squareToEdge() = edit(EditorIntent.SquareEdge)

    /** The Boundary tool: "Walk your property line", or "Walk it again" after its second tap. */
    fun beginWalk() = edit(EditorIntent.BeginWalk)

    fun cornerAtFeet() = edit(EditorIntent.CornerAtFeet)

    fun undoCorner() = edit(EditorIntent.UndoCorner)

    fun finishWalk() = edit(EditorIntent.FinishWalk)

    /** DBG `walk_cancel`: no second tap. */
    fun discardWalk() = edit(EditorIntent.DiscardWalk)

    fun selectEdge(edge: Int) = edit(EditorIntent.SelectEdge(edge))

    fun typeEdgeLength(edge: Int, length: Double) = edit(EditorIntent.SetEdgeLength(edge, length))

    fun fenceEdge(edge: Int) = edit(EditorIntent.FenceEdge(edge))

    fun beginMoveCorner() = edit(EditorIntent.BeginMoveCorner)

    fun deleteCorner() = edit(EditorIntent.DeleteCorner)

    fun measureFromFeet() = edit(EditorIntent.MeasureFromFeet)

    fun clearMeasures() = edit(EditorIntent.ClearMeasures)

    fun choosePin(kind: PinKind) = edit(EditorIntent.ChoosePin(kind))

    fun selectPin(uid: String) = edit(EditorIntent.SelectPin(uid))

    fun renamePin(uid: String, label: String) = edit(EditorIntent.RenamePin(uid, label))

    fun deletePin(uid: String) = edit(EditorIntent.DeletePin(uid))

    private fun edit(intent: EditorIntent) {
        val outcome = coordinator.edit(intent, canEdit(), userPose(), !_state.value.align.stale)
        when (outcome.notice) {
            EditorNotice.TOO_FAR -> showNotice(NoticeKey.TOO_FAR)
            EditorNotice.WALK_CLOSER -> showNotice(NoticeKey.WALK_CLOSER)
            EditorNotice.TOO_MANY_CORNERS -> showNotice(NoticeKey.BOUNDARY_MANY)
            null -> Unit
        }
        when (outcome.rejection) {
            Rejection.MAX_ITEMS -> showNotice(NoticeKey.MAX_ITEMS)
            Rejection.DY_RANGE, Rejection.OUT_OF_RANGE -> showNotice(NoticeKey.LIMIT)
            Rejection.MAX_PINS -> showNotice(NoticeKey.PINS_MAX)
            Rejection.MAX_MEASUREMENTS -> showNotice(NoticeKey.MEASURES_MAX)
            Rejection.BOUNDARY_SELF_INTERSECTS -> showNotice(NoticeKey.BOUNDARY_CROSS)
            Rejection.BOUNDARY_TOO_SMALL -> showNotice(NoticeKey.BOUNDARY_SMALL)
            Rejection.BOUNDARY_TOO_LARGE -> showNotice(NoticeKey.BOUNDARY_LARGE)
            Rejection.BOUNDARY_TOO_FEW -> showNotice(NoticeKey.BOUNDARY_FEW)
            Rejection.BOUNDARY_TOO_MANY -> showNotice(NoticeKey.BOUNDARY_MANY)
            else -> Unit
        }
    }

    /** Editing waits for the alignment in the garden (FR-04); with the Stage closed it isn't what's stopping it. */
    fun canEdit(): Boolean {
        val garden = _state.value
        return !garden.stageOpen || AlignmentFlow.canEdit(garden.align, plans.state.value.plan)
    }

    /** The user's ground point in Stage meters, from a fresh head pose (FR-30). */
    fun userGround(): Vec2? = if (hasFreshPose()) Vec2(hmd.x, hmd.z) else null

    /** The user on the plan, once it's aligned and with a fresh head pose (FR-30). */
    fun userPose(): UserPose? {
        val transform = _state.value.align.transform ?: return null
        val ground = userGround() ?: return null
        return UserPose(AlignMath.toPlan(transform, ground), AlignMath.toPlanHeading(hmd.headingDeg, transform.psiDeg))
    }

    private fun hasFreshPose(): Boolean = hmd.valid && lastFrameMs - hmd.tMs <= GardenConfig.HMD_STALE_MS

    /**
     * The left trigger is a modifier (`ControllerMap`), so a ray press it makes is no selection: the right controller aims. A hand's
     * press never passes through it.
     */
    private fun leftTriggerRay(input: PressInput): Boolean {
        if (input != PressInput.RAY || padSource?.leftTriggerLast() != true) return false
        GaiaLog.evt("intent_ignored", "reason" to "left_trigger")
        return true
    }

    override fun onPressDown() {
        dragApplied = false
    }

    override fun onTap(sample: TapSample) {
        if (sample.kind != TapSample.KIND_DEBUG && leftTriggerRay(sample.input)) return
        // A tap anywhere but the menu's own item puts the quick menu away, and any tap the item picker and the garden menu.
        _state.value.quickMenu?.let { menu -> if ((sample.target as? TapTarget.Item)?.uid != menu.uid) closeQuickMenu("tap") }
        closeItemPicker("tap")
        closeGardenMenu("tap")
        // A press that dragged an item is no tap on it, even when it was short and steady enough to look like one.
        if (sample.target is TapTarget.Item && dragApplied) {
            GaiaLog.evt("intent_ignored", "reason" to "dragged")
            return
        }
        // A hidden plan takes no taps; the site set-up's taps are on the real ground, so they still count.
        if (hiddenEditing(sample.target)) return
        when (val target = sample.target) {
            TapTarget.Ground -> onGroundHit(sample)
            is TapTarget.Item -> onItemHit(target.uid, sample.stage, sample.input)
            is TapTarget.Marker -> onMarkerHit(target.id)
            is TapTarget.Corner -> onAligned { edit(EditorIntent.CornerTap(target.index)) }
            is TapTarget.Post -> onAligned { edit(EditorIntent.PostTap(target.edge)) }
            is TapTarget.Pin -> onAligned { edit(EditorIntent.PinTap(target.uid)) }
            // Its drags move the dock; a tap on it does nothing.
            TapTarget.DockBar -> Unit
        }
    }

    /**
     * While the plan is hidden (2026-11-27) a tap on it, or on the ground once aligned, does nothing but say so: editing what can't be
     * seen would surprise. The dock's bar keeps working.
     */
    private fun hiddenEditing(target: TapTarget): Boolean {
        if (!_state.value.planHidden || target == TapTarget.DockBar) return false
        if (target == TapTarget.Ground && _state.value.align.step != AlignStep.Aligned) return false
        GaiaLog.evt("intent_ignored", "reason" to "hidden")
        showNotice(NoticeKey.PLAN_HIDDEN)
        return true
    }

    /** Their colliders are off during alignment steps (FR-06), so this guards only a tap already on its way. */
    private fun onAligned(action: () -> Unit) {
        if (_state.value.align.step == AlignStep.Aligned) action() else GaiaLog.evt("intent_ignored", "reason" to "not_aligned")
    }

    private fun onGroundHit(sample: TapSample) {
        val stage = sample.stage
        if (stage == null) {
            GaiaLog.evt("intent_ignored", "reason" to "no_hit")
            return
        }
        val at = Vec2(stage.x, stage.z)
        val align = _state.value.align
        when (align.step) {
            is AlignStep.PinchA, is AlignStep.PinchB -> {
                val user = userGround()
                GaiaLog.evt("align_pinch", "input" to sample.input.evt, "kind" to sample.kind, "dist" to user?.distanceTo(at))
                runAlign(AlignEvent.Pinch(at, user))
            }
            AlignStep.Aligned -> align.transform?.let { transform ->
                val p = AlignMath.toPlan(transform, at)
                val idle = plans.state.value.editor.mode == EditorMode.Idle
                edit(EditorIntent.GroundTap(p))
                // A tap on the ground right beside items lists them, since a ray can miss a small one (2026-11-27).
                if (idle) openItemPicker(p, at, hit = null, radius = PickConfig.GROUND_RADIUS_M, input = sample.input)
            }
            else -> GaiaLog.evt("intent_ignored", "reason" to "not_aligned")
        }
    }

    /**
     * During alignment a tap on an item is ignored, so a tap always means the real ground (SP-06). Once aligned, a tap that selects an
     * item opens the item picker beside it (2026-11-27): the items around the spot, to choose another, move one or remove one.
     */
    private fun onItemHit(uid: String, stage: Vec3?, input: PressInput) {
        val align = _state.value.align
        val transform = align.transform
        if (align.step != AlignStep.Aligned || transform == null) {
            GaiaLog.evt("intent_ignored", "reason" to "not_aligned")
            return
        }
        val hit = stage?.let { AlignMath.toPlan(transform, Vec2(it.x, it.z)) }
        edit(EditorIntent.ItemTap(uid, hit))
        val editor = plans.state.value.editor
        if (editor.mode != EditorMode.Idle || editor.selectedUid != uid) return
        val at = hit ?: plans.state.value.plan.item(uid)?.position ?: return
        openItemPicker(at, AlignMath.toStage(transform, at), hit = uid, radius = PickConfig.RADIUS_M, input = input)
    }

    /** Lists the items around [at] (plan meters; [stage] is the same spot in the Stage) in the item picker, if there are any. */
    private fun openItemPicker(at: Vec2, stage: Vec2, hit: String?, radius: Double, input: PressInput) {
        val catalog = (catalogs.state.value as? CatalogState.Ready)?.catalog ?: return
        val uids = ItemPick.near(plans.state.value.plan.items, catalog, at, hit, radius)
        if (uids.isEmpty()) return
        val pose =
            if (hmd.valid) {
                QuickMenuPlacement.place(hmd.x, hmd.y, hmd.z, hmd.headingDeg, stage.x, stage.z, PickConfig.SIDE_M, PickConfig.DROP_M)
            } else {
                QuickMenuPlacement.place(0.0, NO_POSE_EYE_M, 0.0, NO_POSE_HEADING, stage.x, stage.z, PickConfig.SIDE_M, PickConfig.DROP_M)
            }
        _state.update { it.copy(itemPicker = ItemPicker(uids, pose)) }
        GaiaLog.evt("item_picker_opened", "count" to uids.size, "hit" to (hit != null), "input" to input.evt)
    }

    /** The item picker shows while nothing else is going on: no tool, move, drag or twist, and the plan in view. */
    val shownItemPicker: ItemPicker?
        get() {
            val picker = _state.value.itemPicker ?: return null
            if (_state.value.planHidden || _state.value.quickMenu != null) return null
            return picker.takeIf { plans.state.value.editor.mode == EditorMode.Idle }
        }

    /**
     * An item picker row (2026-11-27): Select selects that item and keeps the list open; Move selects it and moves it to the next
     * tap on the ground; Remove deletes it (one undo step) and keeps the rest listed; Close puts the picker away.
     */
    fun pickAction(action: PickAction, uid: String?) {
        val picker = shownItemPicker
        if (picker == null || (action != PickAction.CLOSE && (uid == null || uid !in picker.uids))) {
            closeItemPicker("stale")
            return
        }
        GaiaLog.evt("item_picker_action", "action" to action.evt, "uid" to uid)
        when (action) {
            PickAction.SELECT -> select(uid!!)
            PickAction.MOVE -> {
                if (!select(uid!!)) return
                closeItemPicker("action")
                beginMove()
                if (plans.state.value.editor.mode is EditorMode.Moving) showNotice(NoticeKey.TAP_TO_MOVE)
            }
            PickAction.REMOVE -> {
                if (!select(uid!!)) return
                delete()
                val left = picker.uids.filter { it != uid && plans.state.value.plan.item(it) != null }
                if (left.isEmpty()) closeItemPicker("empty") else _state.update { it.copy(itemPicker = picker.copy(uids = left)) }
            }
            PickAction.CLOSE -> closeItemPicker("button")
        }
    }

    /** Selects [uid] as a tap on it would, without the picker; true when it's selected. */
    private fun select(uid: String): Boolean {
        if (plans.state.value.editor.selectedUid != uid) edit(EditorIntent.ItemTap(uid, null))
        return plans.state.value.editor.selectedUid == uid
    }

    private fun closeItemPicker(reason: String) {
        if (_state.value.itemPicker == null) return
        _state.update { it.copy(itemPicker = null) }
        GaiaLog.evt("item_picker_closed", "reason" to reason)
    }

    /** SP-06: in IDLE, a marker pinch shows its label, which matters with Labels off. In MEASURING, it's where the tape goes. */
    private fun onMarkerHit(id: MarkerId) {
        if (_state.value.align.step != AlignStep.Aligned) return
        val mode = plans.state.value.editor.mode
        if (mode is EditorMode.Measuring) {
            plans.state.value.plan.site.marker(id)?.let { edit(EditorIntent.MarkerTap(Vec2(it.x, it.z))) }
            return
        }
        if (mode != EditorMode.Idle) return
        revealedAtMs = NOT_SET
        _state.update { it.copy(revealedMarker = id) }
    }

    override fun onDragStart() {
        if (dockDrag.active) endDockDrag(cancelled = true, tMs = 0L)
        dragUid = null
        dragSeen = false
        dragGrab = null
        dragFollowLogged = false
        dragInput = PressInput.RAY
        slop.reset()
        rewind.reset()
    }

    /**
     * A press on an item selects it at once when no tool is active, whatever pressed it; elsewhere the release decides, as a tap on
     * the ground.
     */
    override fun onItemPress(uid: String, input: PressInput) {
        if (_state.value.align.step != AlignStep.Aligned || _state.value.planHidden) return
        if (plans.state.value.editor.mode != EditorMode.Idle) return
        if (input == PressInput.RAY && padSource?.leftTriggerLast() == true) return
        edit(EditorIntent.ItemTap(uid, null))
    }

    /**
     * A drag on an item moves it (FR-10), by how it was made. A ray's drag follows the ray's end on the ground. A hand's moves only
     * once the hand has left [GardenConfig.HAND_DRAG_SLOP_M] behind, so a pinch's wobble just selects; gaze and pinch moves it as the
     * system reports, slow and steady ([handDragMode], [handDragScale]; the tester, 2026-11-24), and a direct pinch with the hand.
     */
    override fun onDrag(sample: DragSample) {
        if (!dragSeen) {
            dragSeen = true
            dragInput = sample.input
            if (sample.input == PressInput.RAY && padSource?.leftTriggerLast() == true) return
            if (sample.dockBar) {
                startDockDrag(sample)
                return
            }
            val uid = sample.itemUid ?: return
            if (_state.value.planHidden) return
            edit(EditorIntent.DragStart(uid))
            if (plans.state.value.editor.mode is EditorMode.Dragging) {
                dragUid = uid
                // The item moves away from where the picker opened, so it goes (2026-11-27); a press on its own buttons isn't this.
                closeItemPicker("drag")
            }
        }
        if (dockDrag.active) {
            moveDock(sample)
            return
        }
        val uid = dragUid ?: return
        val transform = _state.value.align.transform ?: return
        val ground = sample.ground
        if (!dragFollowLogged) {
            dragFollowLogged = true
            GaiaLog.evt("drag_input", "input" to dragInput.evt, "follow" to (ground != null), "gain" to dragGain(uid))
        }
        if (dragInput == PressInput.RAY && ground != null) {
            followRay(AlignMath.toPlan(transform, ground))
            dragApplied = true
            return
        }
        if (dragInput != PressInput.RAY && !slop.add(sample.dxM, sample.dyM, sample.dzM)) return
        val delta = AlignMath.rotate(-transform.psiDeg, Vec2(sample.dxM, sample.dzM))
        val gain = dragGain(uid)
        edit(EditorIntent.DragBy(delta.x * gain, delta.z * gain))
        dragApplied = true
        if (dragInput == PressInput.RAY) return
        val live = (plans.state.value.editor.mode as? EditorMode.Dragging)?.live() ?: return
        rewind.record(sample.tMs, live.x, live.z)
    }

    /** A drag's gain for its input (`PlaceMath.inputGain`). */
    private fun dragGain(uid: String): Double = PlaceMath.inputGain(dragInput, distanceToItem(uid), handDragMode, handDragScale)

    /** DBG `hand_drag scaled|reported|<scale>`: how gaze and pinch moves an item, until the tester settles it. Not persisted. */
    fun setHandDrag(mode: DragMode, scale: Double) {
        handDragMode = mode
        handDragScale = scale
        GaiaLog.evt("hand_drag_mode", "mode" to mode.name.lowercase(), "scale" to scale)
    }

    /**
     * The dragged item follows the ray's end on the ground (the tester's ask, 2026-11-21): it keeps the offset from the ray's end
     * it had when the drag began, so the spot that was grabbed stays under the dot.
     */
    private fun followRay(rayEnd: Vec2) {
        val mode = plans.state.value.editor.mode as? EditorMode.Dragging ?: return
        val current = mode.live()
        val grab = dragGrab ?: (current - rayEnd).also { dragGrab = it }
        val target = rayEnd + grab
        edit(EditorIntent.DragBy(target.x - current.x, target.z - current.z))
    }

    private fun distanceToItem(uid: String): Double {
        val user = userPose()?.position ?: return 0.0
        return plans.state.value.plan.item(uid)?.position?.distanceTo(user) ?: 0.0
    }

    override fun onDragEnd(cancelled: Boolean, tMs: Long) {
        if (dockDrag.active) {
            endDockDrag(cancelled, tMs)
            return
        }
        if (dragUid == null) return
        dragUid = null
        if (!cancelled && dragInput != PressInput.RAY) rewindRelease(tMs)
        edit(if (cancelled) EditorIntent.Cancel else EditorIntent.DragEnd)
    }

    /** A hand's drag lands where the item was a moment before the release, without the jump of the pinch opening (`ReleaseRewind`). */
    private fun rewindRelease(endMs: Long) {
        val mode = plans.state.value.editor.mode as? EditorMode.Dragging ?: return
        val back = rewind.at(endMs) ?: return
        val now = mode.live()
        if (back == now) return
        GaiaLog.evt("drag_rewind", "dist" to back.distanceTo(now))
        edit(EditorIntent.DragBy(back.x - now.x, back.z - now.z))
    }

    private fun cancelGestures() {
        if (twistUid != null) onTwistEnd(cancelled = true)
        if (dockDrag.active) endDockDrag(cancelled = true, tMs = 0L)
        if (dragUid != null) onDragEnd(cancelled = true, tMs = 0L)
    }

    /**
     * The dock's bar was taken, by any standard input: the dock goes where the ray or hand takes it, within reach and facing the user
     * (`DockDrag`, `DockFollow.dragTo`), whether it was following or pinned. It works with or without an alignment, like the dock.
     */
    private fun startDockDrag(sample: DragSample) {
        if (!hmd.valid) {
            GaiaLog.evt("intent_ignored", "reason" to "no_head")
            return
        }
        dock.beginDrag()
        dockDrag.begin(sample.input, dock.x, dock.y, dock.z, sample.rayFrom, sample.rayDir)
        GaiaLog.evt("dock_drag", "input" to sample.input.evt, "by" to if (dockDrag.byRay) "ray" else "hand")
        moveDock(sample)
    }

    private fun moveDock(sample: DragSample) {
        if (!hmd.valid) return
        if (!dockDrag.move(sample.tMs, sample.dxM, sample.dyM, sample.dzM, sample.rayFrom, sample.rayDir, dock.x, dock.y, dock.z)) return
        dock.dragTo(dockDrag.toX, dockDrag.toY, dockDrag.toZ, hmd.x, hmd.y, hmd.z)
    }

    /** Let go: the dock stays where it was taken, pinned (FR-31), and a hand's release lands without the pinch opening's jump. */
    private fun endDockDrag(cancelled: Boolean, tMs: Long) {
        if (cancelled) {
            dockDrag.cancel()
        } else if (dockDrag.end(tMs) && hmd.valid) {
            dock.dragTo(dockDrag.toX, dockDrag.toY, dockDrag.toZ, hmd.x, hmd.y, hmd.z)
        }
        val event = dock.endDrag() ?: return
        report(event)
        _state.update { it.copy(dockPinned = true) }
    }

    /**
     * Both hands took hold of an item to twist it (2026-11-25, the human's ask): it turns with them, live, and lands on the editor's
     * 15° steps when they let go, as one undo step (`EditorMode.Twisting`). A drag the first hand began is kept where it got to.
     */
    override fun onTwistStart(uid: String, input: PressInput) {
        if (_state.value.align.step != AlignStep.Aligned || _state.value.planHidden || dockDrag.active || twistUid != null) return
        if (dragUid != null) {
            // The second hand joined a one-hand drag: the move so far stands, without a release's rewind.
            dragUid = null
            edit(EditorIntent.DragEnd)
        }
        edit(EditorIntent.TwistStart(uid))
        if (plans.state.value.editor.mode !is EditorMode.Twisting) return
        twistUid = uid
        twistDeg = 0.0
        GaiaLog.evt("twist_start", "uid" to uid, "input" to input.evt)
    }

    override fun onTwist(deltaDeg: Double) {
        if (twistUid == null) return
        twistDeg += deltaDeg
        edit(EditorIntent.TwistBy(deltaDeg))
    }

    override fun onTwistEnd(cancelled: Boolean) {
        val uid = twistUid ?: return
        twistUid = null
        GaiaLog.evt("twist_end", "uid" to uid, "deg" to twistDeg, "cancelled" to cancelled)
        edit(if (cancelled) EditorIntent.Cancel else EditorIntent.TwistEnd)
    }

    /**
     * A long pinch on an item (2026-11-25, the human's ask) opens its quick menu, by any input, unless the press already moved it:
     * a hand past its dead zone, a ray past [GardenConfig.LONG_PRESS_RAY_MOVE_M]. A ray's small move is put back, since it meant the
     * menu. True when the menu opened, so the press's release is no tap.
     */
    override fun onItemLongPress(uid: String, input: PressInput): Boolean {
        if (_state.value.align.step != AlignStep.Aligned || _state.value.planHidden || dockDrag.active || twistUid != null) return false
        when (val mode = plans.state.value.editor.mode) {
            EditorMode.Idle -> Unit
            is EditorMode.Dragging -> {
                if (mode.uid != uid) return false
                if (dragInput != PressInput.RAY && slop.passed) return false
                if (hypot(mode.dx, mode.dz) > GardenConfig.LONG_PRESS_RAY_MOVE_M) return false
                dragUid = null
                edit(EditorIntent.DragBy(-mode.dx, -mode.dz))
                edit(EditorIntent.DragEnd)
            }
            else -> return false
        }
        if (plans.state.value.editor.selectedUid != uid) edit(EditorIntent.ItemTap(uid, null))
        if (plans.state.value.editor.selectedUid != uid) return false
        return openQuickMenu(uid, input)
    }

    private fun openQuickMenu(uid: String, input: PressInput): Boolean {
        val transform = _state.value.align.transform ?: return false
        val item = plans.state.value.plan.item(uid) ?: return false
        val at = AlignMath.toStage(transform, item.position)
        val pose =
            if (hmd.valid) {
                QuickMenuPlacement.place(hmd.x, hmd.y, hmd.z, hmd.headingDeg, at.x, at.z)
            } else {
                QuickMenuPlacement.place(0.0, NO_POSE_EYE_M, 0.0, NO_POSE_HEADING, at.x, at.z)
            }
        closeItemPicker("quick_menu")
        _state.update { it.copy(quickMenu = QuickMenu(uid, pose)) }
        GaiaLog.evt("quick_menu_opened", "uid" to uid, "input" to input.evt)
        return true
    }

    /**
     * A press held on empty ground for `GardenConfig.GROUND_MENU_MS` (2026-11-27), by any input, opens the garden menu, in any step
     * or tool: it's longer than any tap, so nothing a tap would do is lost. Not while the dock, an item or a twist is being moved.
     */
    override fun onGroundLongPress(input: PressInput): Boolean {
        if (dockDrag.active || twistUid != null || dragUid != null) return false
        GaiaLog.evt("ground_long_press", "input" to input.evt)
        return openGardenMenu(input.evt)
    }

    /**
     * The garden menu (2026-11-27, the human's ask: leaving and closing Gaia took the dock, then the window): Leave garden, Close Gaia,
     * Bring the dock here and Hide plan, in front of the user where it opened. A tap anywhere else puts it away.
     */
    fun openGardenMenu(source: String): Boolean {
        if (!_state.value.stageOpen) return false
        val pose =
            if (hmd.valid) {
                GardenMenuPlacement.place(hmd.x, hmd.y, hmd.z, hmd.headingDeg)
            } else {
                GardenMenuPlacement.place(0.0, NO_POSE_EYE_M, 0.0, NO_POSE_HEADING)
            }
        closeItemPicker("garden_menu")
        closeQuickMenu("garden_menu")
        _state.update { it.copy(gardenMenu = pose) }
        GaiaLog.evt("garden_menu_opened", "input" to source)
        return true
    }

    /** A garden menu button. Each one puts the menu away. */
    fun gardenMenuAction(action: GardenMenuAction) {
        if (_state.value.gardenMenu == null) {
            GaiaLog.evt("intent_ignored", "reason" to "no_garden_menu")
            return
        }
        GaiaLog.evt("garden_menu_action", "action" to action.evt)
        closeGardenMenu("action")
        when (action) {
            GardenMenuAction.LEAVE -> leaveGarden(CloseReason.USER)
            GardenMenuAction.CLOSE_APP -> closeApp()
            GardenMenuAction.BRING_DOCK -> bringDock()
            GardenMenuAction.HIDE_PLAN -> togglePlanHidden()
            GardenMenuAction.CLOSE -> Unit
        }
    }

    private fun closeGardenMenu(reason: String) {
        if (_state.value.gardenMenu == null) return
        _state.update { it.copy(gardenMenu = null) }
        GaiaLog.evt("garden_menu_closed", "reason" to reason)
    }

    /**
     * Close Gaia (2026-11-27): leaves the garden as Leave garden does, saving the plan, and then closes the app's windows, so the user
     * is back in the headset's home without going through the planner window.
     */
    fun closeApp() {
        if (!_state.value.stageOpen) return
        GaiaLog.evt("app_close_requested", "from" to "garden")
        leaveGarden(CloseReason.CLOSE_APP)
    }

    /** The quick menu shows while its item is selected and nothing else is going on: no tool, move, drag or twist. */
    val shownQuickMenu: QuickMenu?
        get() {
            val menu = _state.value.quickMenu ?: return null
            val editor = plans.state.value.editor
            return menu.takeIf { editor.selectedUid == it.uid && editor.mode == EditorMode.Idle }
        }

    /** A quick menu button: Turn 90° and Raise or Lower keep it open for another press; the rest put it away. */
    fun quickAction(action: QuickAction) {
        val menu = shownQuickMenu
        if (menu == null) {
            closeQuickMenu("stale")
            return
        }
        GaiaLog.evt("quick_menu_action", "action" to action.evt, "uid" to menu.uid)
        when (action) {
            QuickAction.TURN -> rotate(EditorConfig.ROTATE_LARGE_DEG)
            QuickAction.RAISE -> raise(true)
            QuickAction.LOWER -> raise(false)
            QuickAction.BRING_HERE -> {
                bringHere()
                closeQuickMenu("action")
            }
            QuickAction.DUPLICATE -> {
                duplicate()
                closeQuickMenu("action")
            }
            QuickAction.DELETE -> {
                delete()
                closeQuickMenu("action")
            }
            QuickAction.CLOSE -> closeQuickMenu("button")
        }
    }

    private fun closeQuickMenu(reason: String) {
        if (_state.value.quickMenu == null) return
        _state.update { it.copy(quickMenu = null) }
        GaiaLog.evt("quick_menu_closed", "reason" to reason)
    }

    /** Face me: the dock turns where it is to face the user, pinned or not (2026-11-24, the human's ask). */
    fun faceDock() {
        if (!hmd.valid) {
            showNotice(NoticeKey.HEAD_TRACKING)
            return
        }
        if (dockDrag.active) return
        report(dock.faceHead(hmd.x, hmd.z, reduceMotion))
    }

    /** Pin dock (FR-31), with "Dock follows me" on. */
    fun setDockPinned(on: Boolean) {
        dock.setPinned(on)
        _state.update { it.copy(dockPinned = on) }
    }

    /**
     * Bring here (2026-11-27): the dock glides once to the user's front-left and stays there. The dock's top bar, the right stick
     * pressed in, a long pinch on empty ground, or DBG `dock_call`.
     */
    fun bringDock() {
        if (!hmd.valid) {
            showNotice(NoticeKey.HEAD_TRACKING)
            return
        }
        if (dockDrag.active) return
        dock.bringHere(hmd.x, hmd.y, hmd.z, hmd.headingDeg, reduceMotion)?.let(::report)
    }

    /**
     * Hide plan (2026-11-27): everything the plan puts in the garden goes, so the user sees the real ground and finds their way; the
     * alignment, the grid and the models stay as they are, and showing it again only turns them back on. The dock's top bar, the left
     * stick pressed in, or DBG `hide_plan`.
     */
    fun setPlanHidden(on: Boolean) {
        if (!_state.value.stageOpen || _state.value.planHidden == on) return
        if (on) {
            cancelGestures()
            closeGardenMenu("hidden")
            closeItemPicker("hidden")
            closeQuickMenu("hidden")
            if (plans.state.value.editor.mode !is EditorMode.Walking) endEditing()
        }
        _state.update { it.copy(planHidden = on) }
        GaiaLog.evt("plan_hidden", "on" to on)
        if (on) showNotice(NoticeKey.PLAN_HIDDEN)
    }

    fun togglePlanHidden() = setPlanHidden(!_state.value.planHidden)

    /** "Show the steps here" on the dock: the step card comes in front of the user now. */
    fun bringStepCard() {
        if (!hmd.valid) {
            showNotice(NoticeKey.HEAD_TRACKING)
            return
        }
        stepCard.place(hmd.x, hmd.y, hmd.z, hmd.headingDeg)
        GaiaLog.evt("step_card_moved", "reason" to "asked")
    }

    /** The site set-up's steps show on the step card while the plan isn't ready to edit (2026-11-27). */
    val settingUp: Boolean
        get() {
            val garden = _state.value
            return garden.stageOpen && garden.align.step != AlignStep.NotStarted && !AlignmentFlow.canEdit(garden.align, plans.state.value.plan)
        }

    /** "I'm facing north" (FR-26). It needs a head pose and an alignment, which is what makes the heading mean anything. */
    fun faceNorth() {
        val user = userPose()
        if (user == null) {
            showNotice(NoticeKey.HEAD_TRACKING)
            return
        }
        coordinator.apply(PlanAction.SetNorth(North.faced(user.headingDeg), NorthSource.FACED))
    }

    /** The dock's latitude and longitude (UI-21). */
    fun setLocation(location: GeoPoint) {
        coordinator.apply(PlanAction.SetLocation(location))
    }

    private fun setSun(edit: (SunSettings) -> SunSettings) {
        val current = plans.state.value.plan.sun
        val next = edit(current)
        if (next != current) coordinator.apply(PlanAction.SetSun(next))
    }

    /** The Sun panel's Now and Pick a time (UI-21). */
    fun setSunMode(mode: SunMode) = setSun { it.copy(mode = mode) }

    /** The Sun panel's slider, at its nearest stop. */
    fun setSunMinute(minute: Int) = setSun { it.copy(minuteOfDay = SunClock.sliderMinute(minute.toDouble())) }

    /** The Sun panel's date stepper; null is today (FR-27). */
    fun setSunDate(date: LocalDate?) = setSun { it.copy(date = date) }

    /** The Sun panel's "Sun shadows". */
    fun setSunShadows(on: Boolean) = setSun { it.copy(shadows = on) }

    /** DBG `light_mode` (D-26). */
    fun setLightMode(mode: LightMode) {
        _state.update { it.copy(lightMode = mode) }
        GaiaLog.evt("light_mode", "mode" to mode.name.lowercase())
    }

    /** DBG `models ph|real`. */
    fun setForcePh(on: Boolean) = _state.update { it.copy(forcePh = on) }

    /** DBG `models miss <id>`: acts as if that type's model had failed to load (FR-29). Null brings them all back. */
    fun setModelMissing(id: String?) = _state.update { it.copy(modelsMissing = if (id == null) emptySet() else it.modelsMissing + id) }

    /** The dock's "Fade items" (FR-33). */
    fun setFadeManual(on: Boolean) {
        _state.update { it.copy(fadeManual = on) }
        lastFadeMs = NOT_SET
    }

    /** The dock's "Labels", which is Settings' "Labels in the garden". */
    fun setShowLabels(on: Boolean) = settings.setShowLabels(on)

    /** Which panel the dock shows, when something other than the rail decides (FR-04). */
    fun setDockTool(tool: DockTool) = _state.update { it.copy(dockTool = tool) }

    /**
     * The dock's tool rail. Leaving a tool ends what it started, so a later pinch can't do something by surprise. While walking only
     * Boundary and Site are open: Site for a Re-align, and nothing else a pinch could mean (FR-17).
     */
    fun chooseTool(next: DockTool) {
        val mode = plans.state.value.editor.mode
        if (mode is EditorMode.Walking && next != DockTool.BOUNDARY && next != DockTool.SITE) {
            GaiaLog.evt("intent_ignored", "reason" to "walking")
            return
        }
        val ends =
            when (mode) {
                is EditorMode.Armed -> next != DockTool.ADD
                is EditorMode.Measuring -> next != DockTool.MEASURE
                is EditorMode.Pinning -> next != DockTool.PINS
                is EditorMode.MovingCorner -> next != DockTool.BOUNDARY
                else -> false
            }
        if (ends) edit(EditorIntent.EndTool)
        if (next != DockTool.SELECT) closeItemPicker("tool")
        setDockTool(next)
        startToolMode()
        _toolChosen.tryEmit(next)
    }

    /** The Measure tool's panel means the Measure mode, once editing is open; it may have been picked before that. */
    private fun startToolMode() {
        val stageOpen = _state.value.stageOpen
        if (stageOpen && _state.value.dockTool == DockTool.MEASURE && canEdit() && plans.state.value.editor.mode == EditorMode.Idle) {
            edit(EditorIntent.BeginMeasure)
        }
    }

    /** The dock's buy row, after its second tap (FR-13). */
    fun buyFromDock(index: Int) {
        val type = selectedType() ?: return
        if (PlatformConfig.BUY_FROM_STAGE == BuyFromStage.DIRECT) {
            links.open(type, index)
            return
        }
        GaiaLog.evt("buy_leave_garden", "type" to type.id, "idx" to index + 1)
        pendingBuy = PendingBuy(type, index)
        leaveGarden(CloseReason.BUY)
    }

    /** The window's buy rows and DBG `link`. */
    fun buyFromWindow(index: Int) {
        selectedType()?.let { links.open(it, index) }
    }

    private fun selectedType(): CatalogItem? {
        val state = plans.state.value
        val item = state.editor.selectedUid?.let(state.plan::item) ?: return null
        return (catalogs.state.value as? CatalogState.Ready)?.catalog?.get(item.typeId)
    }

    /** PlannerWindow was restored just before the close, so this waits briefly for it to come forward (FR-13). */
    private fun openPendingBuy() {
        val buy = pendingBuy ?: return
        pendingBuy = null
        scope.launch {
            withTimeoutOrNull(LinkConfig.RESTORE_WAIT_MS) { plannerStarted.first() }
            links.open(buy.type, buy.index)
        }
    }

    /** DBG `hmd`: swaps the pose source, right away if the garden is open. */
    fun onHmdSourceChanged() {
        if (_state.value.stageOpen) startHmd(hmdFor())
    }

    /** The controllers' buttons (`ControllerMap`), with the Stage: they can only be read in Full Space. */
    private fun startPad(source: PadSource) {
        padSource?.stop()
        pad.reset()
        padSource = if (source.start()) source else null
    }

    private fun updatePad(nowMs: Long) {
        val source = padSource ?: return
        val commands = source.commands(pad, nowMs)
        for (i in commands.indices) runPad(commands[i])
    }

    /**
     * One controller command (the tester's mapping, 2026-11-21), also DBG `pad`. Undo and redo work anytime in the garden; B steps back
     * in the site set-up and otherwise cancels or lets the item go; A places the armed item or starts moving the selected one; the
     * rest need a selected item.
     */
    fun runPad(command: PadCommand) {
        if (!_state.value.stageOpen) return
        GaiaLog.evt("pad_command", "cmd" to command.evt)
        val step = _state.value.align.step
        val editor = plans.state.value.editor
        if (command == PadCommand.HIDE_PLAN) {
            togglePlanHidden()
            return
        }
        if (command == PadCommand.CALL_DOCK) {
            bringDock()
            return
        }
        // A hidden plan takes no edits; Undo and Redo would change what can't be seen.
        if (_state.value.planHidden && step == AlignStep.Aligned) {
            GaiaLog.evt("intent_ignored", "reason" to "hidden")
            showNotice(NoticeKey.PLAN_HIDDEN)
            return
        }
        when (command) {
            PadCommand.UNDO -> undo()
            PadCommand.REDO -> redo()
            PadCommand.CANCEL ->
                if (step is AlignStep.PinchA || step is AlignStep.PinchB || step is AlignStep.Labels) alignBack() else cancel()
            PadCommand.PRIMARY ->
                when {
                    editor.mode is EditorMode.Armed -> edit(EditorIntent.PlaceHere)
                    editor.selectedUid != null -> beginMove()
                    else -> GaiaLog.evt("intent_ignored", "reason" to "no_selection")
                }
            else -> {
                if (editor.selectedUid == null) {
                    GaiaLog.evt("intent_ignored", "reason" to "no_selection")
                    return
                }
                itemCommand(command)
            }
        }
    }

    private fun itemCommand(command: PadCommand) {
        when (command) {
            PadCommand.TURN_LEFT -> rotate(-EditorConfig.ROTATE_SMALL_DEG)
            PadCommand.TURN_RIGHT -> rotate(EditorConfig.ROTATE_SMALL_DEG)
            PadCommand.TURN_QUARTER -> rotate(EditorConfig.ROTATE_LARGE_DEG)
            PadCommand.RAISE -> raise(true)
            PadCommand.LOWER -> raise(false)
            PadCommand.NUDGE_FORWARD -> nudge(NudgeDir.FORWARD)
            PadCommand.NUDGE_BACK -> nudge(NudgeDir.BACK)
            PadCommand.NUDGE_LEFT -> nudge(NudgeDir.LEFT)
            PadCommand.NUDGE_RIGHT -> nudge(NudgeDir.RIGHT)
            PadCommand.DUPLICATE -> duplicate()
            PadCommand.DELETE -> delete()
            PadCommand.BRING_HERE -> bringHere()
            else -> Unit
        }
    }

    private fun startHmd(source: HmdPoseSource) {
        val previous = hmdSource
        val space = previous?.space
        previous?.stop()
        source.space = space ?: source.space
        val ok = source.start()
        hmdSource = source
        hmd.invalidate(0L)
        recenter.reset()
        _state.update { it.copy(hmdKind = source.kind) }
        GaiaLog.evt("hmd_pose_source", "source" to source.kind, "ok" to ok)
    }

    /** The Stage's content root, which head poses are converted into. */
    fun setPoseSpace(space: Entity?) {
        hmdSource?.space = space
        anchors.setSpace(space)
        ground.setSpace(space)
    }

    /** Shows a notice for [SafetyConfig.NOTICE_MS]; newest wins (UI-22). */
    fun showNotice(key: NoticeKey) {
        GaiaLog.evt("notice", "key" to key.key)
        noticeShownAtMs = NOT_SET
        _state.update { it.copy(notice = key) }
    }

    /** One frame (FR-30), called by FrameDriver from either host. */
    fun onFrame(nowMs: Long) {
        if (paused || !_state.value.stageOpen) return
        lastFrameMs = nowMs
        if (shownAtFrameMs == NOT_SET) shownAtFrameMs = nowMs
        val source = hmdSource
        if (source == null) hmd.invalidate(nowMs) else source.sample(hmd, nowMs)
        if (hmd.valid != _state.value.hasHeadPose) _state.update { it.copy(hasHeadPose = hmd.valid) }
        if (hmd.valid) {
            motion.update(nowMs, hmd.x, hmd.z)
            if (recenter.update(nowMs, hmd.x, hmd.y, hmd.z, hmd.headingDeg)) {
                GaiaLog.evt("recenter_detected", "dpos" to recenter.dposM, "dyaw" to recenter.dyawDeg)
                headChecked = false
                runAlign(AlignEvent.Rebase(REBASE_RECENTER, anchors.available))
            }
            // The floor must be under the head before the dock is placed, or the floor plane can sit above the dock and take every
            // pinch and trigger meant for it (the headset, 2026-11-24).
            if (!headChecked) {
                headChecked = true
                runAlign(AlignEvent.HeadHeight(hmd.y))
            }
        }
        updateDock(nowMs)
        updateStepCard(nowMs)
        updatePad(nowMs)
        expireNotice(nowMs)
        expireRevealedMarker(nowMs)
        updateFades(nowMs)
        updateLod(nowMs)
        updateMapUser(nowMs)
        updateBreak(nowMs)
        refreshAnchors(nowMs)
    }

    /** FR-33: after each `break_minutes` with the Stage open. The count restarts when it reopens. */
    private fun updateBreak(nowMs: Long) {
        val minutes = settings.state.value.breakMinutes
        val due = SafetySchedule.breaksDue(nowMs - shownAtFrameMs, minutes)
        if (due <= breaksShown) return
        breaksShown = due
        remindBreak(due * minutes)
    }

    private fun remindBreak(minutes: Int) {
        GaiaLog.evt("break_reminder", "minutes" to minutes)
        _state.update { it.copy(breakMinutes = minutes) }
        showNotice(NoticeKey.BREAK)
    }

    /** FR-07: only if anchor transforms update live, which Phase 1 couldn't confirm. */
    private fun refreshAnchors(nowMs: Long) {
        if (!PlatformConfig.ANCHOR_TRANSFORM_LIVE) return
        val align = _state.value.align
        if (align.step != AlignStep.Aligned || align.source != AlignSource.ANCHORS) return
        if (lastRefreshMs != NOT_SET && nowMs - lastRefreshMs < AlignConfig.ANCHOR_REFRESH_MS) return
        lastRefreshMs = nowMs
        val ids = plans.state.value.plan.site.markers.mapNotNull { marker -> marker.anchorId?.let { marker.id to it } }.toMap()
        runAlign(AlignEvent.Refresh(anchors.poses(ids)))
    }

    private fun updateDock(nowMs: Long) {
        if (!dockPlaced) {
            when {
                hmd.valid -> report(dock.place(hmd.x, hmd.y, hmd.z, hmd.headingDeg))
                nowMs - shownAtFrameMs >= HEAD_POSE_WAIT_MS -> {
                    // FR-30, no head pose: a fixed spot in front of the Stage origin, and no following.
                    report(dock.place(0.0, NO_POSE_EYE_M, 0.0, NO_POSE_HEADING))
                    showNotice(NoticeKey.HEAD_TRACKING)
                }
                else -> return
            }
            dockPlaced = true
            _dockShown.tryEmit(Unit)
            return
        }
        if (!hmd.valid) {
            // No pose to follow: a running glide finishes, and nothing new starts.
            dock.hold(nowMs)
            return
        }
        // With "Dock follows me" off (the default since 2026-11-27) it stays where it is, wherever the user goes; Bring here calls it.
        val follow = settings.state.value.dockFollow
        val busy = dockBusy || dragUid != null || twistUid != null
        val event = dock.update(nowMs, hmd.x, hmd.y, hmd.z, hmd.headingDeg, motion.stillMs(nowMs), busy, reduceMotion, follow)
        if (event != null) report(event)
    }

    /**
     * The step card stands in front of the user while the site is set up and comes back in front when they've turned or walked away
     * from it (`StepCardFollow`); afterwards it's gone until the next set-up step.
     */
    private fun updateStepCard(nowMs: Long) {
        if (!settingUp) {
            if (stepCard.placed) stepCard.reset()
            return
        }
        if (!hmd.valid) {
            if (!stepCard.placed && nowMs - shownAtFrameMs >= HEAD_POSE_WAIT_MS) stepCard.place(0.0, NO_POSE_EYE_M, 0.0, NO_POSE_HEADING)
            return
        }
        val first = !stepCard.placed
        if (stepCard.update(nowMs, hmd.x, hmd.y, hmd.z, hmd.headingDeg)) {
            GaiaLog.evt("step_card_moved", "reason" to if (first) "start" else "away")
        }
    }

    private fun report(event: DockEvent) {
        if (event == DockEvent.AUTO_UNPINNED) {
            _state.update { it.copy(dockPinned = false) }
            showNotice(NoticeKey.DOCK_UNPINNED)
        } else {
            GaiaLog.evt("dock_moved", "reason" to event.reason)
        }
    }

    private fun expireNotice(nowMs: Long) {
        if (_state.value.notice == null) return
        if (noticeShownAtMs == NOT_SET) noticeShownAtMs = nowMs
        if (nowMs - noticeShownAtMs >= SafetyConfig.NOTICE_MS) {
            noticeShownAtMs = NOT_SET
            _state.update { it.copy(notice = null) }
        }
    }

    private fun expireRevealedMarker(nowMs: Long) {
        if (_state.value.revealedMarker == null) return
        if (revealedAtMs == NOT_SET) revealedAtMs = nowMs
        if (nowMs - revealedAtMs >= SafetyConfig.NOTICE_MS) {
            revealedAtMs = NOT_SET
            _state.update { it.copy(revealedMarker = null) }
        }
    }

    /** FR-33, at [GardenConfig.FADE_EVAL_HZ]; without a head pose only the manual switch applies. The dock blockers ride along. */
    private fun updateFades(nowMs: Long) {
        if (lastFadeMs != NOT_SET && nowMs - lastFadeMs < MS_PER_S / GardenConfig.FADE_EVAL_HZ) return
        lastFadeMs = nowMs
        val garden = _state.value
        val catalog = (catalogs.state.value as? CatalogState.Ready)?.catalog ?: return
        val transform = garden.align.transform ?: return
        val plan = plans.state.value.plan
        val fadeWalking = settings.state.value.fadeWalking
        val ruled = rules.state.value.result
        // In a step started from ALIGNED the plan shows per FADE_MODE, so the real ground stays in view (FR-06).
        val manual = garden.fadeManual || garden.align.fromAligned
        val items =
            plan.items.mapNotNull { item ->
                val type = catalog[item.typeId] ?: return@mapNotNull null
                val base = ruled.baseM(item) + (ground.state.value.autoDy[item.uid] ?: 0.0)
                FadeItem(item.uid, item.footprint(type), base, base + type.heightM)
            }
        updateDockBlockers(items, transform)
        // With FADE_MODE = NONE nothing fades: no evaluation, and the faded set stays empty (headset feedback).
        if (!PlatformConfig.FADES_ON) return
        val user = userPose()
        val result =
            if (user != null) {
                fades.evaluate(items, user.position, hmd.y - transform.groundY, motion.speedMps, fadeWalking, manual, nowMs)
            } else {
                fades.evaluate(items, FAR_AWAY, 0.0, 0.0, false, manual, nowMs)
            }
        if (result.changed) GaiaLog.emit(Evt("items_faded", "count" to result.faded.size, "reason" to result.reason.evt))
        if (result.faded != garden.faded) _state.update { it.copy(faded = result.faded) }
    }

    /**
     * Items between the user and the dock give up their colliders, so a controller's ray reaches the dock's buttons through them
     * (FR-31). Evaluated with the fades; without a head pose or a placed dock nothing is in the way.
     */
    private fun updateDockBlockers(items: List<FadeItem>, transform: AlignTransform) {
        val user = userPose()
        val blockers =
            if (user == null || !dockPlaced) {
                emptySet()
            } else {
                val eye = Vec3(user.position.x, hmd.y - transform.groundY, user.position.z)
                val center = AlignMath.toPlan(transform, Vec2(dock.x, dock.z))
                val yaw = Math.toRadians(dock.yawDeg)
                val axis = AlignMath.toPlan(transform, Vec2(dock.x + cos(yaw), dock.z + sin(yaw))) - center
                val dockAt = Vec3(center.x, dock.y - transform.groundY, center.z)
                DockOcclusion.blockers(items, eye, dockAt, axis, DockConfig.W_M / 2, DockConfig.H_M / 2)
            }
        val previous = _state.value.dockBlockers
        if (blockers == previous) return
        if (blockers.size != previous.size) GaiaLog.evt("dock_blockers", "count" to blockers.size)
        _state.update { it.copy(dockBlockers = blockers) }
    }

    /** FR-29, at [GardenConfig.LOD_EVAL_HZ]; without a head pose items stay as they are. */
    private fun updateLod(nowMs: Long) {
        if (lastLodMs != NOT_SET && nowMs - lastLodMs < MS_PER_S / GardenConfig.LOD_EVAL_HZ) return
        lastLodMs = nowMs
        val user = userPose() ?: return
        val result = lods.evaluate(plans.state.value.plan.items, user.position)
        if (result.countsChanged) GaiaLog.evt("lod_state", "near" to result.near, "ph" to result.ph, "hidden" to result.hidden)
        if (result.changed) _state.update { it.copy(lod = result.states) }
    }

    private fun updateMapUser(nowMs: Long) {
        if (lastMapMs != NOT_SET && nowMs - lastMapMs < MS_PER_S / DockConfig.MINIMAP_HZ) return
        lastMapMs = nowMs
        _mapUser.value = userPose()
    }

    private fun restoreWindow(moment: String) {
        val ok = host?.restoreWindow() ?: false
        restored = ok
        GaiaLog.evt("window_restored", "ok" to ok, "when" to moment)
    }

    private companion object {
        const val NOT_SET = Long.MIN_VALUE
        const val TOUR_EVENT_BUFFER = 8
        const val HEAD_POSE_WAIT_MS = 2000L
        const val CLOSE_WAIT_MS = 3000L
        const val NO_POSE_EYE_M = 1.60
        const val NO_POSE_HEADING = 270.0
        const val MS_PER_S = 1000L
        const val REBASE_RECENTER = "recenter"
        const val REBASE_RESUME = "resume"
        val FAR_AWAY = Vec2(1e9, 1e9)
    }
}
