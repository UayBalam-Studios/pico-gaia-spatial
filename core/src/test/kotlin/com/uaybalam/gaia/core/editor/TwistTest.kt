package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.garden.UserPose
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.PlanAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The two-hand twist (2026-11-25): a live yaw while it runs, one undo step when it ends. */
class TwistTest {
    private val bed = PlacedItem("i_1", "bed", 0.0, 0.0, 10.0)
    private val plan = TestFixtures.plan().copy(items = listOf(bed))
    private val user = UserPose(Vec2(0.0, 5.0), 270.0)

    private fun ctx(snap: Boolean = true, psi0Deg: Double = 0.0, canEdit: Boolean = true) =
        EditContext(plan, TestFixtures.catalog, SnapSettings(snap, 0.25), canEdit, user, psi0Deg)

    private fun reduce(state: EditorState, intent: EditorIntent, c: EditContext = ctx()) = EditorReducer.reduce(state, intent, c)

    private val idle = EditorState()

    @Test
    fun `a twist selects the item, follows the hands and writes once on 15 degree steps`() {
        var state = reduce(idle, EditorIntent.TwistStart("i_1")).state
        assertEquals("i_1", state.selectedUid)
        state = reduce(state, EditorIntent.TwistBy(20.0)).state
        state = reduce(state, EditorIntent.TwistBy(12.0)).state
        assertEquals(42.0, (state.mode as EditorMode.Twisting).live(), 1e-9)
        val result = reduce(state, EditorIntent.TwistEnd)
        assertEquals(EditorMode.Idle, result.state.mode)
        assertEquals("i_1", result.state.selectedUid)
        assertEquals(PlanAction.SetItemYaw("i_1", 45.0), result.action)
        assertTrue(result.events.any { it.name == "item_twisted" })
    }

    @Test
    fun `without snap the twist lands where the hands left it`() {
        var state = reduce(idle, EditorIntent.TwistStart("i_1"), ctx(snap = false)).state
        state = reduce(state, EditorIntent.TwistBy(-17.5), ctx(snap = false)).state
        assertEquals(PlanAction.SetItemYaw("i_1", 352.5), reduce(state, EditorIntent.TwistEnd, ctx(snap = false)).action)
    }

    @Test
    fun `the steps follow the site frame`() {
        val mode = EditorMode.Twisting("i_1", startYawDeg = 10.0, deltaDeg = 21.0)
        // 31 degrees is 21 past a site frame turned 10 degrees: it lands on 10 + 15.
        assertEquals(25.0, mode.candidate(snap = true, psi0Deg = 10.0), 1e-9)
        assertEquals(30.0, mode.candidate(snap = true, psi0Deg = 0.0), 1e-9)
    }

    @Test
    fun `a twist under two degrees was only a grab`() {
        var state = reduce(idle, EditorIntent.TwistStart("i_1")).state
        state = reduce(state, EditorIntent.TwistBy(1.5)).state
        val result = reduce(state, EditorIntent.TwistEnd)
        assertNull(result.action)
        assertEquals(EditorMode.Idle, result.state.mode)
    }

    @Test
    fun `a small twist lands on the nearest step`() {
        var state = reduce(idle, EditorIntent.TwistStart("i_1")).state
        state = reduce(state, EditorIntent.TwistBy(-4.0)).state
        // 6 degrees snaps to 0.
        assertEquals(PlanAction.SetItemYaw("i_1", 0.0), reduce(state, EditorIntent.TwistEnd).action)
    }

    @Test
    fun `a twist that snaps back to where it began writes nothing`() {
        // The bed's 10 degrees is on a step of a site frame turned 10 degrees; 5 more snaps back to it.
        val c = ctx(psi0Deg = 10.0)
        var state = reduce(idle, EditorIntent.TwistStart("i_1"), c).state
        state = reduce(state, EditorIntent.TwistBy(5.0), c).state
        val result = reduce(state, EditorIntent.TwistEnd, c)
        assertNull(result.action)
        assertEquals(EditorMode.Idle, result.state.mode)
    }

    @Test
    fun `cancel puts the twist away without writing`() {
        var state = reduce(idle, EditorIntent.TwistStart("i_1")).state
        state = reduce(state, EditorIntent.TwistBy(40.0)).state
        val result = reduce(state, EditorIntent.Cancel)
        assertNull(result.action)
        assertEquals(EditorMode.Idle, result.state.mode)
    }

    @Test
    fun `a twist waits for the alignment and doesn't start while armed`() {
        val blocked = reduce(idle, EditorIntent.TwistStart("i_1"), ctx(canEdit = false))
        assertEquals(idle, blocked.state)
        val armed = EditorState(mode = EditorMode.Armed("bed"))
        assertEquals(armed, reduce(armed, EditorIntent.TwistStart("i_1")).state)
    }

    @Test
    fun `a tap while twisting does nothing`() {
        val state = reduce(idle, EditorIntent.TwistStart("i_1")).state
        assertEquals(state, reduce(state, EditorIntent.GroundTap(Vec2(1.0, 1.0))).state)
        assertEquals(state, reduce(state, EditorIntent.ItemTap("i_1", null)).state)
    }
}
