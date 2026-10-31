package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.MoveHow
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.PlanAction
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

    private companion object {
        const val EPS = 1e-9
    }
}
