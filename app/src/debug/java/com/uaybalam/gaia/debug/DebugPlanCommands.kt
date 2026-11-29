package com.uaybalam.gaia.debug

import android.content.Context
import android.os.Process
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.DragMode
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.editor.NudgeDir
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PressInput
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.Measurement
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.PlanCodec
import com.uaybalam.gaia.core.plan.PlanRead
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.settings.AppLanguage
import com.uaybalam.gaia.core.settings.LabelScale
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.domain.GardenMenuAction
import com.uaybalam.gaia.domain.PickAction
import com.uaybalam.gaia.domain.QuickAction
import com.uaybalam.gaia.domain.InspectorPane
import com.uaybalam.gaia.ecs.TapTarget
import com.uaybalam.gaia.platform.AppContainer
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Phase 2, 3 and 4 rows of §5.7's debug commands, plus `link_dialog` for the failure dialog's buttons, `dock_tool` for the rail,
 * `fade_walking` for its Settings switch, `break_now` to see the reminder, `pane` to show a pane, `fixture_plan` a phase early, and
 * `edge_select`, `corner_feet`, `measure_feet` and `pin_select` for buttons §5.7 has no row for. Each goes through what its button or
 * pinch would call, and gestures through `GardenGestures`, so a check exercises the real paths on either host. Uids can be written as
 * the nth item in placement order; corner, edge, link and pin numbers are 1-based. Main thread.
 */
class DebugPlanCommands(
    private val context: () -> Context,
    private val app: AppContainer,
    private val settings: DebugSettings,
    private val sunCommands: DebugSunCommands,
    private val indoorCommands: DebugIndoorCommands,
) {
    private val garden get() = app.gardenSession
    private val plans get() = app.planSession
    private val gestures get() = app.gardenGestures

    fun handle(cmd: String, arg: String?) {
        when (cmd) {
            "ground_tap" -> numbers(arg, 2)?.let { (x, z) -> groundTap(x, z) }
            "ground_ray" -> numbers(arg, 2)?.let { (x, z) -> groundTap(x, z) }
            "tap_plan" -> numbers(arg, 2)?.let { (x, z) -> tapPlan(x, z) }
            "here" -> garden.here()
            "align_skip" -> garden.debugAlignSkip()
            "marker_label" -> markerLabel(arg)
            "arm" -> arg?.let(garden::arm)
            "disarm" -> garden.cancel()
            "keep_placing" -> garden.setKeepPlacing(arg == "on")
            "place" -> place(arg)
            "select" -> uid(arg)?.let(::select)
            "deselect" -> deselect()
            "move_to" -> moveTo(arg)
            "drag" -> drag(arg)
            "drag_hand" -> dragHand(arg, PressInput.GAZE)
            "drag_direct" -> dragHand(arg, PressInput.DIRECT)
            "press" -> press(arg)
            "dock_drag" -> dockDrag(arg)
            "twist" -> twist(arg)
            "long_press" -> longPress(arg)
            "quick_menu" -> QuickAction.entries.firstOrNull { it.evt == arg }?.let(garden::quickAction)
            "dock_face" -> garden.faceDock()
            "dock_call" -> garden.bringDock()
            "hide_plan" -> if (arg == "on" || arg == "off") garden.setPlanHidden(arg == "on") else garden.togglePlanHidden()
            "pick" -> pick(arg)
            "step_card" -> garden.bringStepCard()
            "garden_menu" ->
                if (arg.isNullOrBlank() || arg == "open") {
                    garden.openGardenMenu("debug")
                } else {
                    GardenMenuAction.entries.firstOrNull { it.evt == arg }?.let(garden::gardenMenuAction)
                }
            "hand_drag" -> handDrag(arg)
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
            "language" -> AppLanguage.ofKey(arg)?.let(app.languages::choose)
            "units" -> app.settings.setUnits(if (arg == "imperial") UnitSystem.IMPERIAL else UnitSystem.METRIC)
            "fade" -> garden.setFadeManual(arg == "on")
            "dock_tool" -> DockTool.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let(garden::chooseTool)
            "realign" -> if (arg == "corners") garden.realignCorners() else garden.realignMarkers()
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
            "garden_volume" -> app.settings.setGardenVolume(arg == "on")
            "label_scale" -> LabelScale.parse(arg?.toDoubleOrNull())?.let(app.settings::setLabelScale)
            "break_minutes" -> arg?.toIntOrNull()?.let(app.settings::setBreakMinutes)
            "break_now" -> garden.debugBreakNow()
            "kill_now" -> Process.killProcess(Process.myPid())
            "pane" -> pane(arg)
            "warnings_chip" -> showWarnings()
            "walk_start" -> garden.beginWalk()
            "walk_finish" -> garden.finishWalk()
            "walk_undo" -> garden.undoCorner()
            "walk_cancel" -> garden.discardWalk()
            "walk_cancel_tap" -> garden.cancel()
            "corner_feet" -> garden.cornerAtFeet()
            "corners" -> indices(arg, 2)?.let { (i, j) -> garden.pickCorners(i, j) }
            "side_offer" -> if (arg == "update") garden.sideUpdate() else garden.sideKeep()
            "plot_rect" -> numbers(arg, 2)?.let { (w, d) -> app.sessionCoordinator.applyPlot(PlanAction.SetRect(w, d)) }
            "plot_clear" -> app.sessionCoordinator.applyPlot(PlanAction.ClearBoundary)
            "edge_select" -> indices(arg, 1)?.let { (edge) -> garden.selectEdge(edge) }
            "edge_len" -> edgeLength(arg)
            "corner_select" -> indices(arg, 1)?.let { (corner) -> gestures.onSyntheticTarget(TapTarget.Corner(corner)) }
            "corner_move" -> cornerMove(arg)
            "corner_insert" -> indices(arg, 1)?.let { (edge) -> gestures.onSyntheticTarget(TapTarget.Post(edge)) }
            "corner_delete" -> cornerDelete(arg)
            "fence_edge" -> indices(arg, 1)?.let { (edge) -> garden.fenceEdge(edge) }
            "square_edge" -> garden.squareToEdge()
            "fit_boundary" -> garden.fitBoundary()
            "measure" -> garden.chooseTool(if (arg == "on") DockTool.MEASURE else DockTool.ADD)
            "measure_point" -> numbers(arg, 2)?.let { (x, z) -> tapPlan(x, z) }
            "measure_feet" -> garden.measureFromFeet()
            "measure_clear" -> garden.clearMeasures()
            "pin_kind" -> pinKind(arg)
            "pin_add" -> numbers(arg, 2)?.let { (x, z) -> tapPlan(x, z) }
            "pin_select" -> pinUid(arg)?.let { gestures.onSyntheticTarget(TapTarget.Pin(it)) }
            "pin_rename" -> pinRename(arg)
            "pin_delete" -> pinUid(arg)?.let(garden::deletePin)
            "seed_plan" -> seedPlan(arg)
            "fixture_plan" -> if (arg == "mockup") fixturePlan()
            else -> if (!indoorCommands.handle(cmd, arg)) sunCommands.handle(cmd, arg)
        }
    }

    /** A tap on the ground at a Stage point (`ground_tap`, or its older name `ground_ray`), with no press to judge. */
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
        val state = plans.state.value
        val p = Snap.point(Vec2(x, z), state.snap, SiteFrame.psi0(state.plan.plot))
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

    /** The window's Summary row: selects, shows the Item pane and focuses the 3D preview (D-48). */
    private fun windowSelect(uid: String) {
        app.inspectorPanes.showItem()
        app.indoorView.select(uid)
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

    /** `drag_hand "n dx dz"`: a hand's drag of item n by that much hand movement (Stage meters), streamed with its dead zone and rewind. */
    private fun dragHand(arg: String?, input: PressInput) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != MOVE_PARTS) return
        val uid = uid(parts[0]) ?: return
        val dx = parts[1].toDoubleOrNull() ?: return
        val dz = parts[2].toDoubleOrNull() ?: return
        gestures.onSyntheticHandDrag(uid, dx, dz, input)
    }

    /**
     * `press "<ray|gaze|direct> x z ms move"`: one press on the ground at a Stage point, judged like a real one: [ms] long, a ray
     * turning `move` degrees or a hand travelling `move` meters (`press … tap`).
     */
    private fun press(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != PRESS_PARTS) return
        val input = PressInput.entries.firstOrNull { it.evt == parts[0] } ?: return
        val x = parts[1].toDoubleOrNull() ?: return
        val z = parts[2].toDoubleOrNull() ?: return
        val ms = parts[3].toLongOrNull() ?: return
        val move = parts[4].toDoubleOrNull() ?: return
        gestures.onSyntheticPress(input, x, z, ms, move)
    }

    /** `twist "n deg"`: both hands twist item n by that many degrees of yaw, as a stream through the session's twist path. */
    private fun twist(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != TWIST_PARTS) return
        val uid = uid(parts[0]) ?: return
        val deg = parts[1].removePrefix("+").toDoubleOrNull() ?: return
        gestures.onSyntheticTwist(uid, deg)
    }

    /**
     * `long_press "n [<ray|gaze|direct>] [ms]"`: a press held on item n (gaze, 900 ms by default), judged by the frame loop and the
     * press rule like a real one.
     */
    private fun longPress(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        val uid = uid(parts.getOrNull(0)) ?: return
        val input = parts.getOrNull(1)?.let { p -> PressInput.entries.firstOrNull { it.evt == p } } ?: PressInput.GAZE
        val ms = parts.getOrNull(2)?.toLongOrNull() ?: LONG_PRESS_DEFAULT_MS
        gestures.onSyntheticHold(uid, input, ms)
    }

    /**
     * `dock_drag "<ray|gaze|direct> dx dy dz"`: a drag of the dock by its bar, by that much movement in Stage meters. A ray aims from
     * a hand [DockConfig.HAND_DROP_M] below the head at the dock's center and turns with it; a hand streams the deltas.
     */
    private fun dockDrag(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        if (parts.size != DOCK_DRAG_PARTS) return
        val input = PressInput.entries.firstOrNull { it.evt == parts[0] } ?: return
        val dx = parts[1].toDoubleOrNull() ?: return
        val dy = parts[2].toDoubleOrNull() ?: return
        val dz = parts[3].toDoubleOrNull() ?: return
        val head = garden.hmd
        val dock = garden.dock
        val hand = Vec3(head.x, head.y - DockConfig.HAND_DROP_M, head.z)
        gestures.onSyntheticDockDrag(input, dx, dy, dz, hand, Vec3(dock.x, dock.y, dock.z))
    }

    /**
     * `hand_drag scaled|reported|<scale>`: how gaze and pinch moves an item. `scaled` scales it by the item's distance, `reported`
     * goes back to the default, and a number moves it as reported times that (0.5 is half as fast).
     */
    private fun handDrag(arg: String?) {
        when (arg) {
            "scaled" -> garden.setHandDrag(DragMode.HAND_SCALED, 1.0)
            "reported" -> garden.setHandDrag(DragMode.AS_REPORTED, GardenConfig.HAND_DRAG_SCALE)
            else -> arg?.toDoubleOrNull()?.takeIf { it > 0.0 }?.let { garden.setHandDrag(DragMode.AS_REPORTED, it) }
        }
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

    private fun edgeLength(arg: String?) {
        val (edge, length) = numbers(arg, 2) ?: return
        garden.typeEdgeLength(edge.toInt() - 1, length)
    }

    /** Select, Move corner, then a ground tap at that plan point. */
    private fun cornerMove(arg: String?) {
        val (corner, x, z) = numbers(arg, MOVE_PARTS) ?: return
        gestures.onSyntheticTarget(TapTarget.Corner(corner.toInt() - 1))
        garden.beginMoveCorner()
        tapPlan(x, z)
    }

    private fun cornerDelete(arg: String?) {
        val (corner) = indices(arg, 1) ?: return
        gestures.onSyntheticTarget(TapTarget.Corner(corner))
        garden.deleteCorner()
    }

    private fun pinKind(arg: String?) {
        val kind =
            when (arg) {
                "water" -> PinKind.WATER
                "power" -> PinKind.POWER
                "tree" -> PinKind.TREE
                "utility" -> PinKind.UTILITY
                "gate" -> PinKind.GATE
                "other" -> PinKind.OTHER
                else -> return
            }
        garden.chooseTool(DockTool.PINS)
        garden.choosePin(kind)
    }

    private fun pinRename(arg: String?) {
        val parts = arg?.trim()?.split(' ', limit = 2) ?: return
        if (parts.size != 2) return
        pinUid(parts[0])?.let { garden.renamePin(it, parts[1]) }
    }

    /** A pin's uid, or the nth pin. */
    private fun pinUid(arg: String?): String? {
        val text = arg?.trim() ?: return null
        val pins = plans.state.value.plan.pins
        val n = text.toIntOrNull()
        return if (n != null) pins.getOrNull(n - 1)?.uid else pins.firstOrNull { it.uid == text }?.uid
    }

    /**
     * §5.7's `seed_plan "items corners pins measurements"`: with 3 or more corners, a regular polygon of radius 30 m around the plan
     * origin replaces the boundary. Then items rotating through the catalog on a 2 m grid inside it, pins on a 25 m circle and tapes from
     * the origin to a 20 m circle. One undo step.
     */
    /** What the footer's warnings chip does (UI-14). */
    private fun showWarnings() {
        app.inspectorPanes.show(InspectorPane.SUMMARY)
        app.warningsAsked.value = true
    }

    /** §5.7's `pane`: `summary` is a back button, `item` a pinch on the selected item, the rest their header buttons opening. */
    private fun pane(arg: String?) {
        val panes = app.inspectorPanes
        when (arg) {
            "summary" -> panes.backToSummary()
            "item" -> if (plans.state.value.editor.selectedUid != null) panes.showItem()
            else -> InspectorPane.entries.firstOrNull { it.name.equals(arg, ignoreCase = true) }?.let(panes::show)
        }
    }

    private fun seedPlan(arg: String?) {
        val (items, corners, pins, tapes) = numbers(arg, SEED_PARTS)?.map { it.toInt() } ?: return
        val state = plans.state.value
        val plan = state.plan
        val types = (app.catalogRepository.state.value as? CatalogState.Ready)?.catalog?.items ?: return
        val plot =
            if (corners >= PlotConfig.MIN_VERTICES) {
                Plot(vertices = onCircle(corners, SEED_RADIUS_M), shape = PlotShape.POLYGON, source = PlotSource.EDITED)
            } else {
                plan.plot
            }
        val side = ceil(sqrt(items.toDouble())).toInt().coerceAtLeast(1)
        val seeded =
            List(items) { i ->
                val x = (i % side - side / 2) * SEED_GRID_M
                val z = (i / side - side / 2) * SEED_GRID_M
                PlacedItem(app.idGen.itemUid(), types[i % types.size].id, x, z, 0.0)
            }
        val kinds = PinKind.entries
        val seededPins =
            onCircle(pins, SEED_PIN_RADIUS_M).mapIndexed { i, p ->
                val kind = kinds[i % kinds.size]
                Pin(app.idGen.pinUid(), kind, kind.defaultLabel, p.x, p.z)
            }
        val content =
            plan.content.copy(
                plot = plot,
                items = plan.items + seeded,
                pins = plan.pins + seededPins,
                measurements = plan.measurements + onCircle(tapes, SEED_TAPE_RADIUS_M).map { Measurement(Vec2.ZERO, it) },
            )
        app.sessionCoordinator.apply(PlanAction.RestoreContent(content))
    }

    private fun onCircle(count: Int, radius: Double): List<Vec2> =
        List(count.coerceAtLeast(0)) { i ->
            val angle = 2 * PI * i / count
            Vec2(radius * cos(angle), radius * sin(angle))
        }

    /** §6.8's mockup plan as a new plan, so screens can be compared with the mockups (D-50). */
    private fun fixturePlan() {
        app.appScope.launch {
            val text = withContext(Dispatchers.IO) { context().assets.open(FIXTURE).use { it.readBytes().decodeToString() } }
            (PlanCodec.decode(text) as? PlanRead.Ok)?.let { app.planLibrary.addPlan(it.plan, logOpened = true) }
        }
    }

    /**
     * DBG `pick "<select|move|remove> n"` presses that button on the item picker's nth row (1-based, as listed), or `pick close`
     * its close button (2026-11-27). The picker opens on a real or `ground_tap`/`select` tap.
     */
    private fun pick(arg: String?) {
        val parts = arg?.trim()?.split(WHITESPACE) ?: return
        val action = PickAction.entries.firstOrNull { it.evt == parts.firstOrNull() } ?: return
        if (action == PickAction.CLOSE) {
            garden.pickAction(action, null)
            return
        }
        val row = parts.getOrNull(1)?.toIntOrNull() ?: return
        garden.pickAction(action, garden.state.value.itemPicker?.uids?.getOrNull(row - 1))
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

    /** 1-based numbers from a command, as 0-based indices (CLAUDE.md). */
    private fun indices(arg: String?, count: Int): List<Int>? = numbers(arg, count)?.map { it.toInt() - 1 }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        const val PLACE_PARTS = 4
        const val MOVE_PARTS = 3
        const val PRESS_PARTS = 5
        const val DOCK_DRAG_PARTS = 4
        const val TWIST_PARTS = 2
        const val LONG_PRESS_DEFAULT_MS = 900L
        const val SEED_PARTS = 4
        const val SEED_RADIUS_M = 30.0
        const val SEED_GRID_M = 2.0
        const val SEED_PIN_RADIUS_M = 25.0
        const val SEED_TAPE_RADIUS_M = 20.0
        const val FIXTURE = "fixtures/mockup_homestead.json"
    }
}
