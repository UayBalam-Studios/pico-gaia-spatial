package com.uaybalam.gaia.domain

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.config.SafetyConfig
import com.uaybalam.gaia.core.garden.DockEvent
import com.uaybalam.gaia.core.garden.DockFollow
import com.uaybalam.gaia.core.garden.GroundModel
import com.uaybalam.gaia.core.garden.HmdSample
import com.uaybalam.gaia.core.garden.MotionState
import com.uaybalam.gaia.core.garden.RecenterDetector
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.safety.ChecklistMode
import com.uaybalam.gaia.core.safety.SafetySchedule
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.log.GaiaLog
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What started a garden visit (`garden_open_requested source`). */
enum class OpenSource(val evt: String) { BUTTON("button"), CARD("card"), DEBUG("debug") }

/** Why the garden closed (`stage_closed reason`). */
enum class CloseReason(val evt: String) { USER("user"), SYSTEM("system"), BUY("buy"), PLAN("plan"), DEBUG("debug") }

/** The notices the garden can show (UI-22): [key] is the `notice key` keyword. */
enum class NoticeKey(val key: String) {
    TRACKING("tracking"),
    HEAD_TRACKING("head_tracking"),
    CONTROLLER("controller"),
    DOCK_UNPINNED("dock_unpinned"),
}

/** Everything the window and the dock show about the garden. */
data class GardenState(
    val checklistVisible: Boolean = false,
    val openFailed: Boolean = false,
    val stageOpen: Boolean = false,
    val hostKind: String = "",
    val hmdKind: String = "",
    val groundOffsetM: Double = 0.0,
    val groundChecked: Boolean = false,
    val dockPinned: Boolean = false,
    val notice: NoticeKey? = null,
    val exitReminderPending: Boolean = false,
)

/**
 * The garden session (FR-30): opening and leaving, the headset pose, the ground check, the dock and notices. App-scoped,
 * so nothing is lost when the Stage closes. Every call and [onFrame] run on the main thread. [onFrame] allocates nothing
 * on a normal frame.
 */
class GardenSession(
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val permissions: PermissionGate,
    private val hostFor: () -> GardenHost,
    private val hmdFor: () -> HmdPoseSource,
) {
    private val _state = MutableStateFlow(GardenState())
    val state: StateFlow<GardenState> = _state.asStateFlow()

    /** The latest headset pose, refilled by [onFrame]. */
    val hmd = HmdSample()

    /** The dock's pose; DockPlacer copies it to the entity. */
    val dock = DockFollow()

    val motion = MotionState()
    private val recenter = RecenterDetector()

    private var host: GardenHost? = null
    private var hmdSource: HmdPoseSource? = null
    private var checklistAcceptedOn: LocalDate? = null
    private var pendingSource = OpenSource.BUTTON
    private var lastSource = OpenSource.BUTTON
    private var openRequestedAtMs = 0L
    private var closeReason: CloseReason? = null
    private var minimized = false
    private var restored = false
    private var dockPlaced = false
    private var shownAtFrameMs = NOT_SET
    private var noticeShownAtMs = NOT_SET
    private var paused = false

    /** True while the user pinches the dock or drags something: the dock doesn't glide then (FR-31). */
    var dockBusy = false

    /** The Reduce motion setting (Phase 3 stores it): the dock jumps instead of gliding. */
    var reduceMotion = false

    /** The dp the dock's panel really got, for `probe_dock`. */
    var dockPanelWidthDp = 0f

    /** The SDK's `PhysicalLengthConverter` rule in the Stage, for `probe_dock`. */
    var stageDpPerM = 0f

    /** "Go to garden": the checklist when it's due, then permissions, then the Stage (F2). */
    fun goToGarden(source: OpenSource) {
        if (_state.value.stageOpen) return
        pendingSource = source
        if (SafetySchedule.checklistDue(ChecklistMode.DAILY, checklistAcceptedOn, clock.today())) {
            GaiaLog.evt("checklist_shown")
            _state.update { it.copy(checklistVisible = true) }
        } else {
            openGarden(source)
        }
    }

    fun acceptChecklist() {
        if (!_state.value.checklistVisible) return
        checklistAcceptedOn = clock.today()
        GaiaLog.evt("checklist_accepted")
        _state.update { it.copy(checklistVisible = false) }
        openGarden(pendingSource)
    }

    fun declineChecklist() {
        if (!_state.value.checklistVisible) return
        GaiaLog.evt("checklist_declined")
        _state.update { it.copy(checklistVisible = false) }
    }

    /** DBG `checklist reset`. */
    fun resetChecklist() {
        checklistAcceptedOn = null
    }

    /** Opens the garden without the checklist. */
    fun openGarden(source: OpenSource) {
        if (_state.value.stageOpen) return
        lastSource = source
        val chosen = hostFor()
        host = chosen
        _state.update { it.copy(openFailed = false, hostKind = chosen.kind) }
        GaiaLog.evt("garden_host", "host" to chosen.kind)
        scope.launch {
            permissions.requestForGarden()
            openRequestedAtMs = clock.elapsedMs()
            GaiaLog.evt("garden_open_requested", "source" to source.evt)
            chosen.open(this@GardenSession) { reason ->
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

    /** The garden's content appeared: the Stage's first composition, or the headless host's open. */
    fun onGardenShown() {
        GaiaLog.evt("stage_opened", "style" to "mixed", "ms" to clock.elapsedMs() - openRequestedAtMs)
        dockPlaced = false
        shownAtFrameMs = NOT_SET
        paused = false
        closeReason = null
        restored = false
        motion.reset()
        recenter.reset()
        startHmd(hmdFor())
        dock.reset()
        _state.update {
            it.copy(stageOpen = true, groundOffsetM = 0.0, groundChecked = false, dockPinned = false, notice = null)
        }
        GaiaLog.evt("ground_set", "y" to 0.0, "source" to "system")
        val ok = host?.minimizeWindow() ?: false
        minimized = ok
        GaiaLog.evt("window_minimized", "ok" to ok)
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
        hmdSource?.stop()
        hmdSource = null
        GaiaLog.evt("stage_closed", "reason" to reason.evt)
        if (minimized && !restored) restoreWindow("after_close")
        _state.update { it.copy(stageOpen = false, notice = null, exitReminderPending = true) }
        noticeShownAtMs = NOT_SET
    }

    fun onExitReminderShown() = _state.update { it.copy(exitReminderPending = false) }

    /** Headset off or home while in the garden (SP-11). */
    fun onBackground() {
        dockBusy = false
        paused = true
    }

    fun onForeground() {
        paused = false
        recenter.reset()
    }

    /** Ground check: Raise. */
    fun groundUp() = setGround(GroundModel.raised(_state.value.groundOffsetM))

    /** Ground check: Lower. */
    fun groundDown() = setGround(GroundModel.lowered(_state.value.groundOffsetM))

    /** Ground check: Looks right. */
    fun groundOk() = _state.update { it.copy(groundChecked = true) }

    /** The Site panel's Ground check. */
    fun groundCheckAgain() = _state.update { it.copy(groundChecked = false) }

    private fun setGround(offset: Double) {
        if (offset == _state.value.groundOffsetM) return
        _state.update { it.copy(groundOffsetM = offset) }
        GaiaLog.evt("ground_set", "y" to offset, "source" to "check")
    }

    /** Pin dock (FR-31). */
    fun setDockPinned(on: Boolean) {
        dock.setPinned(on)
        _state.update { it.copy(dockPinned = on) }
    }

    /** DBG `hmd`: swaps the pose source, right away if the garden is open. */
    fun onHmdSourceChanged() {
        if (_state.value.stageOpen) startHmd(hmdFor())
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
        if (shownAtFrameMs == NOT_SET) shownAtFrameMs = nowMs
        val source = hmdSource
        if (source == null) hmd.invalidate(nowMs) else source.sample(hmd, nowMs)
        if (hmd.valid) {
            motion.update(nowMs, hmd.x, hmd.z)
            if (recenter.update(nowMs, hmd.x, hmd.y, hmd.z, hmd.headingDeg)) {
                GaiaLog.evt("recenter_detected", "dpos" to recenter.dposM, "dyaw" to recenter.dyawDeg)
            }
        }
        updateDock(nowMs)
        expireNotice(nowMs)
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
            return
        }
        if (!hmd.valid) {
            // No pose to follow: a running glide finishes, and nothing new starts.
            dock.update(nowMs, dock.x, dock.y, dock.z, dock.yawDeg, 0L, true, reduceMotion)
            return
        }
        val event =
            dock.update(nowMs, hmd.x, hmd.y, hmd.z, hmd.headingDeg, motion.stillMs(nowMs), dockBusy, reduceMotion)
        if (event != null) report(event)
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

    private fun restoreWindow(moment: String) {
        val ok = host?.restoreWindow() ?: false
        restored = ok
        GaiaLog.evt("window_restored", "ok" to ok, "when" to moment)
    }

    private companion object {
        const val NOT_SET = Long.MIN_VALUE
        const val HEAD_POSE_WAIT_MS = 2000L
        const val NO_POSE_EYE_M = 1.60
        const val NO_POSE_HEADING = 270.0
    }
}
