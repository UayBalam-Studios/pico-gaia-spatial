package com.uaybalam.gaia.debug

import android.os.Process
import com.uaybalam.gaia.core.editor.EditorIntent
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.safety.ChecklistMode
import com.uaybalam.gaia.core.settings.LabelScale
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.platform.AppContainer
import com.uaybalam.gaia.ui.windows.planner.InspectorPane

/**
 * The Phase 2 and 3 rows of §5.7's debug commands, plus `link_dialog` for the failure dialog's buttons, `dock_tool` for the rail,
 * `fade_walking` for its Settings switch, `break_now` to see the reminder and `pane` to show a pane. Each goes through what its button or pinch would
 * call, and gestures through `GardenGestures`, so a check exercises the real paths on either host. Uids can be written as the
 * nth item in placement order; link numbers are 1-based. Main thread.
 */
class DebugPlanCommands(private val app: AppContainer, private val settings: DebugSettings) {
    private val garden get() = app.gardenSession
    private val plans get() = app.planSession
    private val gestures get() = app.gardenGestures

    fun handle(cmd: String, arg: String?) {
        when (cmd) {
            "ground_tap" -> numbers(arg, 2)?.let { (x, z) -> groundTap(x, z) }
            "tap_plan" -> numbers(arg, 2)?.let { (x, z) -> tapPlan(x, z) }
            "here" -> garden.here()
            "align_skip" -> garden.debugAlignSkip()
            "marker_label" -> markerLabel(arg)
            "residual" -> if (arg == "use") garden.residualUse() else garden.residualTry()
            "arm" -> arg?.let(garden::arm)
            "disarm" -> garden.cancel()
            "keep_placing" -> garden.setKeepPlacing(arg == "on")
            "place" -> place(arg)
            "select" -> uid(arg)?.let(::select)
            "deselect" -> deselect()
            "move_to" -> moveTo(arg)
            "drag" -> drag(arg)
            "nudge" -> nudge(arg)
            "rotate" -> arg?.removePrefix("+")?.toDoubleOrNull()?.let(garden::rotate)
            "raise" -> garden.raise(arg == "up")
            "bring_here" -> garden.bringHere()
            "dup" -> garden.duplicate()
            "del" -> garden.delete()
            "clear_items" -> app.sessionCoordinator.clearItems()
            "undo" -> garden.undo()
            "redo" -> garden.redo()
            "link" -> linkIndex(arg)?.let(garden::buyFromWindow)
            "buy_garden" -> linkIndex(arg)?.let(garden::buyFromDock)
            "link_opener" -> settings.linkOpener = arg ?: "real"
            "link_dialog" -> if (arg == "copy") app.linkCoordinator.onLinkCopied() else app.linkCoordinator.dismissFailure()
            "region" -> Region.entries.firstOrNull { it.name == arg }?.let(app.settings::setRegion)
            "units" -> app.settings.setUnits(if (arg == "imperial") UnitSystem.IMPERIAL else UnitSystem.METRIC)
            "fade" -> garden.setFadeManual(arg == "on")
            "dock_tool" -> DockTool.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let(garden::setDockTool)
            "realign" -> if (arg == "markers") garden.realignMarkers()
            "change_markers" -> garden.changeMarkers()
            "align_identity" -> garden.debugAlignIdentity()
            "align_cancel" -> garden.alignCancel()
            "pinch_instead" -> garden.pinchInstead()
            "plan_new" -> app.planLibrary.create()
            "plan_dup" -> app.planLibrary.duplicate()
            "plan_delete" -> arg?.let(app.planLibrary::delete)
            "plan_open" -> arg?.let(app.planLibrary::open)
            "plan_rename" -> arg?.let(app.planLibrary::rename)
            "snap" -> app.settings.setSnapOn(arg == "on")
            "grid_step" -> arg?.toDoubleOrNull()?.let(app.settings::setGridStep)
            "reduce_motion" -> app.settings.setReduceMotion(arg == "on")
            "show_labels" -> app.settings.setShowLabels(arg == "on")
            "dock_follow" -> app.settings.setDockFollow(arg == "on")
            "fade_walking" -> app.settings.setFadeWalking(arg == "on")
            "label_scale" -> LabelScale.parse(arg?.toDoubleOrNull())?.let(app.settings::setLabelScale)
            "checklist_mode" -> app.settings.setChecklistMode(if (arg == "every") ChecklistMode.EVERY else ChecklistMode.DAILY)
            "break_minutes" -> arg?.toIntOrNull()?.let(app.settings::setBreakMinutes)
            "break_now" -> garden.debugBreakNow()
            "kill_now" -> Process.killProcess(Process.myPid())
            "pane" -> InspectorPane.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let { app.inspectorPane.value = it }
            else -> GaiaLog.evt("debug_unknown", "cmd" to cmd)
        }
    }

    private fun groundTap(x: Double, z: Double) = gestures.onSyntheticHit(x, garden.state.value.groundOffsetM, z)

    private fun tapPlan(x: Double, z: Double) {
        val transform = garden.state.value.align.transform ?: return
        val stage = AlignMath.toStage(transform, Vec2(x, z))
        groundTap(stage.x, stage.z)
    }

    private fun markerLabel(arg: String?) {
        val parts = arg?.trim()?.split(' ', limit = 2) ?: return
        if (parts.size != 2) return
        val marker = MarkerId.entries.firstOrNull { it.name == parts[0] } ?: return
        garden.chooseLabel(marker, parts[1])
    }

    private fun place(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != PLACE_PARTS) return
        val x = parts[1].toDoubleOrNull() ?: return
        val z = parts[2].toDoubleOrNull() ?: return
        val yaw = parts[3].toDoubleOrNull() ?: return
        val p = Snap.point(Vec2(x, z), plans.state.value.snap)
        app.sessionCoordinator.apply(PlanAction.PlaceItem(parts[0], p.x, p.z, yaw, PlaceSource.DEBUG))
    }

    /** "Pinches that item". With no garden to pinch in, it's the window's row. */
    private fun select(uid: String) {
        if (garden.state.value.align.step == AlignStep.Aligned && garden.state.value.stageOpen) {
            gestures.onSyntheticItemTap(uid)
        } else {
            windowSelect(uid)
        }
    }

    private fun windowSelect(uid: String) {
        app.sessionCoordinator.edit(EditorIntent.Select(uid), garden.canEdit(), garden.userPose())
    }

    /** A pinch on empty ground, at the user's feet. */
    private fun deselect() {
        val feet = garden.userGround() ?: Vec2.ZERO
        groundTap(feet.x, feet.z)
    }

    private fun moveTo(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != MOVE_PARTS) return
        val uid = uid(parts[0]) ?: return
        val x = parts[1].toDoubleOrNull() ?: return
        val z = parts[2].toDoubleOrNull() ?: return
        windowSelect(uid)
        garden.beginMove()
        tapPlan(x, z)
    }

    private fun drag(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != MOVE_PARTS) return
        val uid = uid(parts[0]) ?: return
        val dx = parts[1].toDoubleOrNull() ?: return
        val dz = parts[2].toDoubleOrNull() ?: return
        gestures.onSyntheticDrag(uid, dx, dz)
    }

    private fun nudge(arg: String?) {
        val dir =
            when (arg) {
                "up" -> NudgeDir.FORWARD
                "down" -> NudgeDir.BACK
                "left" -> NudgeDir.LEFT
                "right" -> NudgeDir.RIGHT
                else -> return
            }
        garden.nudge(dir)
    }

    /** A uid, or the nth item in placement order. */
    private fun uid(arg: String?): String? {
        val text = arg?.trim() ?: return null
        val items = plans.state.value.plan.items
        val n = text.toIntOrNull()
        return if (n != null) items.getOrNull(n - 1)?.uid else items.firstOrNull { it.uid == text }?.uid
    }

    private fun linkIndex(arg: String?): Int? = arg?.toIntOrNull()?.minus(1)

    private fun numbers(arg: String?, count: Int): List<Double>? {
        val values = arg?.trim()?.split(WHITESPACE)?.mapNotNull(String::toDoubleOrNull) ?: return null
        return values.takeIf { it.size == count }
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val PLACE_PARTS = 4
        const val MOVE_PARTS = 3
    }
}
