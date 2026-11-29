package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.MoveHow
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorReducerTest {
    private val bed = PlacedItem("i_1", "bed", 0.0, 0.0, 0.0)
    private val plan = TestFixtures.plan().copy(items = listOf(bed))
    private val user = UserPose(Vec2(0.0, 5.0), 270.0)

    private fun ctx(canEdit: Boolean = true, pose: UserPose? = user) =
        EditContext(plan, TestFixtures.catalog, SnapSettings(true, 0.25), canEdit, pose)

    private fun reduce(state: EditorState, intent: EditorIntent, c: EditContext = ctx()) = EditorReducer.reduce(state, intent, c)

    private val idle = EditorState()
    private val armed = EditorState(mode = EditorMode.Armed("bed"))

    @Test
    fun `arming deselects`() {
        val result = reduce(EditorState(selectedUid = "i_1"), EditorIntent.Arm("bed"))
        assertEquals(EditorMode.Armed("bed"), result.state.mode)
        assertNull(result.state.selectedUid)
        assertTrue(result.events.any { it.name == "item_armed" })
    }

    @Test
    fun `arming the same type disarms it`() {
        val result = reduce(armed, EditorIntent.Arm("bed"))
        assertEquals(EditorMode.Idle, result.state.mode)
        assertEquals("toggle", result.events.first { it.name == "item_disarmed" }["reason"])
    }

    @Test
    fun `a ground pinch places a snapped item facing the user`() {
        val result = reduce(armed, EditorIntent.GroundTap(Vec2(0.1, 2.1)))
        val action = result.action as PlanAction.PlaceItem
        assertEquals(0.0, action.x, EPS)
        assertEquals(2.0, action.z, EPS)
        assertEquals(PlaceSource.PINCH, action.source)
        assertEquals(3.0, action.distM!!, EPS)
    }

    @Test
    fun `a pinch past 12 m is blocked with a notice`() {
        val result = reduce(armed, EditorIntent.GroundTap(Vec2(0.0, -8.0)))
        assertNull(result.action)
        assertEquals(EditorNotice.TOO_FAR, result.notice)
        assertEquals("too_far", result.events.single()["reason"])
    }

    @Test
    fun `without a head pose there's no distance gate and the yaw is zero`() {
        val result = reduce(armed, EditorIntent.GroundTap(Vec2(0.0, -80.0)), ctx(pose = null))
        val action = result.action as PlanAction.PlaceItem
        assertEquals(0.0, action.yawDeg, 0.0)
        assertNull(action.distM)
    }

    @Test
    fun `a placement without Keep placing selects the new item`() {
        val result = reduce(armed, EditorIntent.Placed("i_1"))
        assertEquals(EditorMode.Idle, result.state.mode)
        assertEquals("i_1", result.state.selectedUid)
    }

    @Test
    fun `with Keep placing it stays armed and selects nothing`() {
        val keeping = armed.copy(keepPlacing = true)
        val result = reduce(keeping, EditorIntent.Placed("i_1"))
        assertEquals(EditorMode.Armed("bed"), result.state.mode)
        assertNull(result.state.selectedUid)
    }

    @Test
    fun `a pinch on an item while armed places at the hit`() {
        val result = reduce(armed, EditorIntent.ItemTap("i_1", Vec2(0.26, 0.26)))
        val action = result.action as PlanAction.PlaceItem
        assertEquals(0.25, action.x, EPS)
    }

    @Test
    fun `moving then a ground pinch moves the item and returns to idle`() {
        val moving = EditorState(mode = EditorMode.Moving("i_1"), selectedUid = "i_1")
        val result = reduce(moving, EditorIntent.GroundTap(Vec2(3.1, 2.9)))
        assertEquals(EditorMode.Idle, result.state.mode)
        assertEquals(PlanAction.MoveItem("i_1", 3.0, 3.0, MoveHow.TAP), result.action)
    }

    @Test
    fun `a far move shows the notice and keeps moving`() {
        val moving = EditorState(mode = EditorMode.Moving("i_1"), selectedUid = "i_1")
        val result = reduce(moving, EditorIntent.GroundTap(Vec2(0.0, -20.0)))
        assertEquals(EditorMode.Moving("i_1"), result.state.mode)
        assertEquals(EditorNotice.TOO_FAR, result.notice)
    }

    @Test
    fun `cancel returns to idle from every mode`() {
        assertEquals(EditorMode.Idle, reduce(armed, EditorIntent.Cancel).state.mode)
        assertEquals(EditorMode.Idle, reduce(EditorState(mode = EditorMode.Moving("i_1")), EditorIntent.Cancel).state.mode)
        val dragging = EditorState(mode = EditorMode.Dragging("i_1", 0.0, 0.0, 1.0, 0.0))
        val cancelled = reduce(dragging, EditorIntent.Cancel)
        assertEquals(EditorMode.Idle, cancelled.state.mode)
        // Nothing was written during the drag, so the item is still at its start.
        assertNull(cancelled.action)
    }

    @Test
    fun `cancel in idle deselects`() {
        val result = reduce(EditorState(selectedUid = "i_1"), EditorIntent.Cancel)
        assertNull(result.state.selectedUid)
        assertEquals("cancel", result.events.single()["reason"])
    }

    @Test
    fun `a ground pinch in idle deselects`() {
        val result = reduce(EditorState(selectedUid = "i_1"), EditorIntent.GroundTap(Vec2.ZERO))
        assertNull(result.state.selectedUid)
        assertEquals("ground", result.events.single()["reason"])
    }

    @Test
    fun `a pinch on an item in idle selects it`() {
        val result = reduce(idle, EditorIntent.ItemTap("i_1", null))
        assertEquals("i_1", result.state.selectedUid)
        assertEquals("bed", result.events.single()["type"])
    }

    @Test
    fun `editing waits for the alignment`() {
        val c = ctx(canEdit = false)
        val intents =
            listOf(
                EditorIntent.Arm("bed"),
                EditorIntent.GroundTap(Vec2.ZERO),
                EditorIntent.ItemTap("i_1", null),
                EditorIntent.PlaceHere,
                EditorIntent.Rotate(15.0),
                EditorIntent.Delete,
            )
        for (intent in intents) {
            val result = reduce(EditorState(selectedUid = "i_1"), intent, c)
            assertEquals(EditorState(selectedUid = "i_1"), result.state)
            assertNull(result.action)
            assertEquals("not_aligned", result.events.single()["reason"])
        }
    }

    @Test
    fun `a window row selects even when nothing's aligned`() {
        assertEquals("i_1", reduce(idle, EditorIntent.Select("i_1"), ctx(canEdit = false)).state.selectedUid)
    }

    @Test
    fun `a drag follows the snapped total and writes once on release`() {
        var state = reduce(idle, EditorIntent.DragStart("i_1")).state
        assertEquals("i_1", state.selectedUid)
        state = reduce(state, EditorIntent.DragBy(0.2, 0.0)).state
        state = reduce(state, EditorIntent.DragBy(0.06, 0.0)).state
        val mode = state.mode as EditorMode.Dragging
        assertEquals(Vec2(0.25, 0.0), mode.candidate(SnapSettings(true, 0.25)))
        val result = reduce(state, EditorIntent.DragEnd)
        assertEquals(EditorMode.Idle, result.state.mode)
        assertEquals(PlanAction.MoveItem("i_1", 0.25, 0.0, MoveHow.DRAG), result.action)
    }

    @Test
    fun `a very short drag is only a tap`() {
        var state = reduce(idle, EditorIntent.DragStart("i_1")).state
        state = reduce(state, EditorIntent.DragBy(0.005, 0.0)).state
        val result = reduce(state, EditorIntent.DragEnd)
        assertNull(result.action)
        assertEquals("i_1", result.state.selectedUid)
    }

    @Test
    fun `a drag doesn't start while armed`() {
        assertEquals(armed, reduce(armed, EditorIntent.DragStart("i_1")).state)
    }

    @Test
    fun `item buttons act on the selection`() {
        val selected = EditorState(selectedUid = "i_1")
        assertEquals(PlanAction.RotateItem("i_1", 90.0), reduce(selected, EditorIntent.Rotate(90.0)).action)
        assertEquals(PlanAction.DeleteItem("i_1"), reduce(selected, EditorIntent.Delete).action)
        assertNotNull(reduce(selected, EditorIntent.Duplicate).action as? PlanAction.DuplicateItem)
        assertNull(reduce(idle, EditorIntent.Delete).action)
        assertFalse(reduce(selected, EditorIntent.BeginMove).state.mode == EditorMode.Idle)
    }

    @Test
    fun `place here uses the head pose and waits for one`() {
        val action = reduce(armed, EditorIntent.PlaceHere).action as PlanAction.PlaceItem
        assertEquals(PlaceSource.HERE, action.source)
        assertEquals(3.5, action.z, EPS)
        assertNull(reduce(armed, EditorIntent.PlaceHere, ctx(pose = null)).action)
    }

    private val square = listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0))
    private val spigot = Pin("n_1", PinKind.WATER, "Water spigot", 2.0, 3.0)
    private val mapped = plan.copy(plot = Plot(vertices = square, shape = PlotShape.RECT), pins = listOf(spigot))

    private fun mappedCtx(
        canEdit: Boolean = true,
        pose: UserPose? = UserPose(Vec2(0.0, 0.0), 270.0),
        fresh: Boolean = true,
        nowMs: Long = 0L,
    ) = EditContext(mapped, TestFixtures.catalog, SnapSettings(true, 0.25), canEdit, pose, 0.0, fresh, nowMs)

    private val walkingTwo = EditorState(mode = EditorMode.Walking(listOf(Vec2(0.0, 0.0), Vec2(1.0, 0.0))))

    @Test
    fun `walking Cancel with two corners needs a second tap`() {
        val first = reduce(walkingTwo, EditorIntent.Cancel, mappedCtx(nowMs = 1000L))
        assertTrue(first.state.mode is EditorMode.Walking)
        assertEquals(1000L, (first.state.mode as EditorMode.Walking).cancelArmedAtMs)
        assertTrue(first.events.none { it.name == "boundary_walk_cancelled" })
        val second = reduce(first.state, EditorIntent.Cancel, mappedCtx(nowMs = 3500L))
        assertEquals(EditorMode.Idle, second.state.mode)
        assertTrue(second.events.any { it.name == "boundary_walk_cancelled" })
    }

    @Test
    fun `walking Cancel's second tap has 3 seconds`() {
        val first = reduce(walkingTwo, EditorIntent.Cancel, mappedCtx(nowMs = 1000L))
        val late = reduce(first.state, EditorIntent.Cancel, mappedCtx(nowMs = 4001L))
        assertEquals(4001L, (late.state.mode as EditorMode.Walking).cancelArmedAtMs)
    }

    @Test
    fun `a walk with one corner cancels at once`() {
        val one = EditorState(mode = EditorMode.Walking(listOf(Vec2.ZERO)))
        assertEquals(EditorMode.Idle, reduce(one, EditorIntent.Cancel, mappedCtx()).state.mode)
    }

    @Test
    fun `discarding a walk needs no second tap`() {
        val result = reduce(walkingTwo, EditorIntent.DiscardWalk, mappedCtx())
        assertEquals(EditorMode.Idle, result.state.mode)
        assertTrue(result.events.any { it.name == "boundary_walk_cancelled" })
    }

    @Test
    fun `a new corner cancels Cancel's first tap`() {
        val armed = EditorState(mode = EditorMode.Walking(listOf(Vec2.ZERO, Vec2(1.0, 0.0)), cancelArmedAtMs = 5L))
        val next = reduce(armed, EditorIntent.GroundTap(Vec2(1.0, 1.0)), mappedCtx())
        assertNull((next.state.mode as EditorMode.Walking).cancelArmedAtMs)
    }

    @Test
    fun `a walk starts empty and logs it`() {
        val result = reduce(idle.copy(selectedUid = "i_1"), EditorIntent.BeginWalk, mappedCtx())
        assertEquals(EditorMode.Walking(), result.state.mode)
        assertNull(result.state.selectedUid)
        assertTrue(result.events.any { it.name == "boundary_walk_started" })
    }

    @Test
    fun `a pinched corner must be within 2 m`() {
        val walking = EditorState(mode = EditorMode.Walking())
        val near = reduce(walking, EditorIntent.GroundTap(Vec2(1.0, 1.0)), mappedCtx())
        assertEquals(1, (near.state.mode as EditorMode.Walking).points.size)
        val added = near.events.single { it.name == "boundary_corner_added" }
        assertEquals(1, added["n"])
        assertEquals("pinch", added["how"])
        assertNull(added["edge"])
        val far = reduce(walking, EditorIntent.GroundTap(Vec2(3.0, 0.0)), mappedCtx())
        assertEquals(EditorNotice.WALK_CLOSER, far.notice)
        assertEquals(0, (far.state.mode as EditorMode.Walking).points.size)
    }

    @Test
    fun `the second corner names the side it finished`() {
        val one = EditorState(mode = EditorMode.Walking(listOf(Vec2(1.0, 0.0))))
        val added = reduce(one, EditorIntent.GroundTap(Vec2(0.0, 1.0)), mappedCtx()).events.single { it.name == "boundary_corner_added" }
        assertEquals(2, added["n"])
        assertEquals(0, added["edge"])
    }

    @Test
    fun `corner at my feet is the user's ground point, at any distance from the last one`() {
        val pose = UserPose(Vec2(30.0, 0.0), 270.0)
        val walking = EditorState(mode = EditorMode.Walking(listOf(Vec2.ZERO)))
        val result = reduce(walking, EditorIntent.CornerAtFeet, mappedCtx(pose = pose))
        assertEquals(Vec2(30.0, 0.0), (result.state.mode as EditorMode.Walking).points.last())
        assertEquals("feet", result.events.single { it.name == "boundary_corner_added" }["how"])
    }

    @Test
    fun `a stale alignment pauses a walk and keeps its corners`() {
        val result = reduce(walkingTwo, EditorIntent.GroundTap(Vec2(1.0, 1.0)), mappedCtx(fresh = false))
        assertEquals(walkingTwo, result.state)
        assertEquals("stale", result.events.single { it.name == "boundary_corner_ignored" }["reason"])
        val feet = reduce(walkingTwo, EditorIntent.CornerAtFeet, mappedCtx(fresh = false))
        assertEquals(walkingTwo, feet.state)
    }

    @Test
    fun `a corner too close to the last is ignored with its reason`() {
        val result = reduce(walkingTwo, EditorIntent.GroundTap(Vec2(1.1, 0.0)), mappedCtx())
        assertEquals(walkingTwo, result.state)
        assertEquals("too_close", result.events.single()["reason"])
    }

    @Test
    fun `Undo corner removes the last one`() {
        val result = reduce(walkingTwo, EditorIntent.UndoCorner, mappedCtx())
        assertEquals(1, (result.state.mode as EditorMode.Walking).points.size)
        assertEquals(2, result.events.single { it.name == "boundary_corner_undone" }["n"])
    }

    @Test
    fun `Finish asks for the boundary and waits to hear it was accepted`() {
        val corners = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 8.0), Vec2(0.0, 8.0))
        val walking = EditorState(mode = EditorMode.Walking(corners))
        val result = reduce(walking, EditorIntent.FinishWalk, mappedCtx())
        assertEquals(PlanAction.SetBoundary(corners), result.action)
        assertEquals(walking, result.state)
        assertEquals(EditorMode.Idle, reduce(walking, EditorIntent.WalkFinished, mappedCtx()).state.mode)
    }

    @Test
    fun `a corner back at the first one finishes the walk`() {
        val corners = listOf(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(10.0, 8.0), Vec2(0.0, 8.0))
        val walking = EditorState(mode = EditorMode.Walking(corners))
        val result = reduce(walking, EditorIntent.GroundTap(Vec2(0.3, 0.2)), mappedCtx(pose = UserPose(Vec2(1.0, 1.0), 270.0)))
        assertEquals(PlanAction.SetBoundary(corners), result.action)
    }

    @Test
    fun `arming ends the map tools but not a walk`() {
        for (mode in listOf(EditorMode.Measuring(), EditorMode.Pinning(PinKind.TREE), EditorMode.MovingCorner(1))) {
            assertEquals(EditorMode.Armed("bed"), reduce(EditorState(mode = mode), EditorIntent.Arm("bed"), mappedCtx()).state.mode)
        }
        val walking = reduce(walkingTwo, EditorIntent.Arm("bed"), mappedCtx())
        assertEquals(walkingTwo.mode, walking.state.mode)
        assertEquals("walking", walking.events.single()["reason"])
    }

    @Test
    fun `pinning adds a pin at the ground tap and selects it`() {
        val pinning = EditorState(mode = EditorMode.Pinning(PinKind.WATER))
        val result = reduce(pinning, EditorIntent.GroundTap(Vec2(0.4, 7.6)), mappedCtx())
        assertEquals(PlanAction.AddPin(PinKind.WATER, "Water spigot", 0.4, 7.6), result.action)
        val selected = reduce(result.state, EditorIntent.SelectPin("n_1"), mappedCtx())
        assertEquals("n_1", selected.state.selectedPinUid)
        assertEquals(pinning.mode, selected.state.mode)
        assertEquals("n_1", selected.events.single { it.name == "pin_selected" }["uid"])
    }

    @Test
    fun `a new pin is called what the app's language calls it`() {
        val spanish = EditContext(mapped, TestFixtures.catalog, SnapSettings(true, 0.25), true, null, pinLabel = { "Llave de agua" })
        val result = reduce(EditorState(mode = EditorMode.Pinning(PinKind.WATER)), EditorIntent.GroundTap(Vec2(0.4, 7.6)), spanish)
        assertEquals(PlanAction.AddPin(PinKind.WATER, "Llave de agua", 0.4, 7.6), result.action)
    }

    @Test
    fun `moving a corner takes the next ground tap as one undo step`() {
        val moving = EditorState(mode = EditorMode.MovingCorner(2), selectedCorner = 2)
        val result = reduce(moving, EditorIntent.GroundTap(Vec2(1.0, 1.5)), mappedCtx())
        assertEquals(PlanAction.MoveVertex(2, 1.0, 1.5, 0.01), result.action)
        assertEquals(EditorMode.Idle, result.state.mode)
        assertEquals(2, result.state.selectedCorner)
    }

    @Test
    fun `a corner's new spot must be within 2 m`() {
        val moving = EditorState(mode = EditorMode.MovingCorner(2), selectedCorner = 2)
        val result = reduce(moving, EditorIntent.GroundTap(Vec2(3.0, 0.0)), mappedCtx())
        assertNull(result.action)
        assertEquals(EditorNotice.WALK_CLOSER, result.notice)
        assertEquals(moving, result.state)
    }

    @Test
    fun `measuring takes two points and keeps going`() {
        val first = reduce(EditorState(mode = EditorMode.Measuring()), EditorIntent.GroundTap(Vec2(1.0, 1.0)), mappedCtx())
        assertEquals(Vec2(1.0, 1.0), (first.state.mode as EditorMode.Measuring).pendingA)
        assertNull(first.action)
        val second = reduce(first.state, EditorIntent.GroundTap(Vec2(4.0, 1.0)), mappedCtx())
        assertEquals(PlanAction.AddMeasurement(Vec2(1.0, 1.0), Vec2(4.0, 1.0)), second.action)
        assertEquals(EditorMode.Measuring(), second.state.mode)
    }

    @Test
    fun `measuring from my feet uses the user's ground point and the same spot twice isn't a tape`() {
        val first = reduce(EditorState(mode = EditorMode.Measuring()), EditorIntent.MeasureFromFeet, mappedCtx())
        assertEquals(Vec2.ZERO, (first.state.mode as EditorMode.Measuring).pendingA)
        val again = reduce(first.state, EditorIntent.MeasureFromFeet, mappedCtx())
        assertNull(again.action)
    }

    @Test
    fun `an item tap means the ground under it in the tools`() {
        val hit = Vec2(1.0, 1.0)
        val tap = EditorIntent.ItemTap("i_1", hit)
        assertTrue((reduce(EditorState(mode = EditorMode.Walking()), tap, mappedCtx()).state.mode as EditorMode.Walking).points.isNotEmpty())
        assertEquals(hit, (reduce(EditorState(mode = EditorMode.Measuring()), tap, mappedCtx()).state.mode as EditorMode.Measuring).pendingA)
        assertEquals(PlanAction.AddPin(PinKind.TREE, "Tree", 1.0, 1.0), reduce(EditorState(mode = EditorMode.Pinning(PinKind.TREE)), tap, mappedCtx()).action)
        assertEquals(PlanAction.MoveVertex(0, 1.0, 1.0, 0.01), reduce(EditorState(mode = EditorMode.MovingCorner(0)), tap, mappedCtx()).action)
    }

    @Test
    fun `a corner flag selects in IDLE, gives a tape its end, and takes over a corner move`() {
        val selected = reduce(idle.copy(selectedUid = "i_1"), EditorIntent.CornerTap(1), mappedCtx())
        assertEquals(1, selected.state.selectedCorner)
        assertNull(selected.state.selectedUid)
        assertEquals(1, selected.events.single { it.name == "corner_selected" }["i"])
        val measure = reduce(EditorState(mode = EditorMode.Measuring()), EditorIntent.CornerTap(1), mappedCtx())
        assertEquals(square[1], (measure.state.mode as EditorMode.Measuring).pendingA)
        val moving = reduce(EditorState(mode = EditorMode.MovingCorner(0), selectedCorner = 0), EditorIntent.CornerTap(2), mappedCtx())
        assertEquals(EditorMode.MovingCorner(2), moving.state.mode)
        assertEquals(2, moving.state.selectedCorner)
        for (mode in listOf(EditorMode.Armed("bed"), EditorMode.Walking(), EditorMode.Pinning(PinKind.TREE))) {
            val state = EditorState(mode = mode)
            assertEquals(state, reduce(state, EditorIntent.CornerTap(1), mappedCtx()).state)
        }
    }

    @Test
    fun `a post inserts a corner only in IDLE`() {
        assertEquals(PlanAction.InsertVertex(1), reduce(idle, EditorIntent.PostTap(1), mappedCtx()).action)
        for (mode in listOf(EditorMode.Armed("bed"), EditorMode.Walking(), EditorMode.Measuring(), EditorMode.Pinning(PinKind.TREE), EditorMode.MovingCorner(0))) {
            assertNull(reduce(EditorState(mode = mode), EditorIntent.PostTap(1), mappedCtx()).action)
        }
    }

    @Test
    fun `a pin tap selects in IDLE and gives a tape its end`() {
        assertEquals("n_1", reduce(idle, EditorIntent.PinTap("n_1"), mappedCtx()).state.selectedPinUid)
        val measure = reduce(EditorState(mode = EditorMode.Measuring()), EditorIntent.PinTap("n_1"), mappedCtx())
        assertEquals(Vec2(2.0, 3.0), (measure.state.mode as EditorMode.Measuring).pendingA)
        val walking = EditorState(mode = EditorMode.Walking())
        assertEquals(walking, reduce(walking, EditorIntent.PinTap("n_1"), mappedCtx()).state)
    }

    @Test
    fun `a marker tap gives a tape its end`() {
        val at = Vec2(4.0, 4.0)
        val measure = reduce(EditorState(mode = EditorMode.Measuring()), EditorIntent.MarkerTap(at), mappedCtx())
        assertEquals(at, (measure.state.mode as EditorMode.Measuring).pendingA)
        assertEquals(idle, reduce(idle, EditorIntent.MarkerTap(at), mappedCtx()).state)
    }

    @Test
    fun `selecting one kind of thing clears the others`() {
        val corner = idle.copy(selectedCorner = 1)
        assertNull(reduce(corner, EditorIntent.SelectPin("n_1"), mappedCtx()).state.selectedCorner)
        assertNull(reduce(corner, EditorIntent.Select("i_1"), mappedCtx()).state.selectedCorner)
        val pin = idle.copy(selectedPinUid = "n_1")
        assertNull(reduce(pin, EditorIntent.SelectEdge(0), mappedCtx()).state.selectedPinUid)
        assertEquals(0, reduce(pin, EditorIntent.SelectEdge(0), mappedCtx()).state.selectedEdge)
    }

    @Test
    fun `empty ground clears any selection, logging only an item's`() {
        val edge = idle.copy(selectedEdge = 1)
        val result = reduce(edge, EditorIntent.GroundTap(Vec2.ZERO), mappedCtx())
        assertNull(result.state.selectedEdge)
        assertTrue(result.events.isEmpty())
    }

    @Test
    fun `leaving a tool ends it, but not a walk`() {
        for (mode in listOf(EditorMode.Measuring(), EditorMode.Pinning(PinKind.TREE), EditorMode.MovingCorner(0), EditorMode.Armed("bed"))) {
            assertEquals(EditorMode.Idle, reduce(EditorState(mode = mode), EditorIntent.EndTool, mappedCtx()).state.mode)
        }
        assertEquals(walkingTwo, reduce(walkingTwo, EditorIntent.EndTool, mappedCtx()).state)
    }

    @Test
    fun `corners changing clears numbered selections and a corner move`() {
        val moving = EditorState(mode = EditorMode.MovingCorner(2), selectedCorner = 2)
        val result = reduce(moving, EditorIntent.CornersRenumbered, mappedCtx())
        assertEquals(EditorMode.Idle, result.state.mode)
        assertNull(result.state.selectedCorner)
    }

    @Test
    fun `square to edge turns the selected item`() {
        val selected = idle.copy(selectedUid = "i_1")
        val tilted = plan.copy(plot = Plot(vertices = square), items = listOf(bed.copy(yawDeg = 12.0)))
        val ctx = EditContext(tilted, TestFixtures.catalog, SnapSettings(), true, null)
        assertEquals(PlanAction.SetItemYaw("i_1", 0.0), EditorReducer.reduce(selected, EditorIntent.SquareEdge, ctx).action)
        assertNull(reduce(selected, EditorIntent.SquareEdge).action)
    }

    @Test
    fun `map edits wait for the alignment`() {
        for (intent in listOf(EditorIntent.BeginWalk, EditorIntent.BeginMeasure, EditorIntent.ChoosePin(PinKind.TREE), EditorIntent.FenceEdge(0))) {
            val result = reduce(idle, intent, mappedCtx(canEdit = false))
            assertEquals(idle, result.state)
            assertNull(result.action)
            assertEquals("not_aligned", result.events.single()["reason"])
        }
    }

    private companion object {
        const val EPS = 1e-9
    }
}
