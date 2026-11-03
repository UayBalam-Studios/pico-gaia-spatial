package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.map.MapLayout
import com.uaybalam.gaia.core.plan.MoveHow
import com.uaybalam.gaia.core.plan.PlaceSource
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.preview.PreviewCamera
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** FR-40: placing, moving and nudging indoors. */
class IndoorEditTest {
    private val square =
        TestFixtures.plan().copy(
            plot = Plot(listOf(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(5.0, 5.0), Vec2(-5.0, 5.0)), PlotShape.RECT),
            items = listOf(PlacedItem("i_bed", "bed", 0.0, 0.0, 0.0)),
        )
    private val snap = SnapSettings(true, 0.25)

    private fun ctx(plan: com.uaybalam.gaia.core.plan.Plan = square) =
        EditContext(plan, TestFixtures.catalog, snap, canEdit = true, user = null, psi0Deg = SiteFrame.psi0(plan.plot))

    @Test
    fun `a map tap places the armed item snapped and square to the site frame`() {
        val plan = TestFixtures.mockupPlan
        val action = EditorReducer.reduce(EditorState(mode = EditorMode.Armed("tomato")), EditorIntent.MapTap(Vec2(10.0, 10.0)), ctx(plan)).action
        val place = action as PlanAction.PlaceItem
        assertEquals(PlaceSource.MAP, place.source)
        assertEquals(330.34, place.yawDeg, 0.01)
        val site = SiteFrame.toSite(Vec2(place.x, place.z), SiteFrame.psi0(plan.plot))
        assertEquals(0.0, Math.IEEEremainder(site.x, 0.25), 1e-6)
        assertEquals(0.0, Math.IEEEremainder(site.z, 0.25), 1e-6)
    }

    @Test
    fun `a map tap moves the moving item, or deselects when idle`() {
        val moving = EditorReducer.reduce(EditorState(mode = EditorMode.Moving("i_bed"), selectedUid = "i_bed"), EditorIntent.MapTap(Vec2(2.1, 1.0)), ctx())
        val move = moving.action as PlanAction.MoveItem
        assertEquals(MoveHow.MAP, move.how)
        assertEquals(2.0, move.x, 1e-9)
        assertEquals(EditorMode.Idle, moving.state.mode)
        val idle = EditorReducer.reduce(EditorState(selectedUid = "i_bed"), EditorIntent.MapTap(Vec2(3.0, 3.0)), ctx())
        assertNull(idle.state.selectedUid)
        assertNull(idle.action)
    }

    @Test
    fun `plus places where it was told, square to the site frame`() {
        val action = EditorReducer.reduce(EditorState(), EditorIntent.PlaceAt("bed", Vec2(0.0, -1.25), PlaceSource.CENTER), ctx()).action
        val place = action as PlanAction.PlaceItem
        assertEquals(PlaceSource.CENTER, place.source)
        assertEquals(0.0, place.yawDeg, 1e-9)
        assertEquals(-1.25, place.z, 1e-9)
    }

    @Test
    fun `at azimuth 52 the up arrow moves minus X on the site`() {
        val heading = PreviewCamera.forwardHeadingDeg(52.0, 0.0)
        val result = EditorReducer.reduce(EditorState(selectedUid = "i_bed"), EditorIntent.NudgeBy(NudgeDir.FORWARD, heading), ctx())
        val move = result.action as PlanAction.MoveItem
        assertEquals(-0.25, move.x, 1e-9)
        assertEquals(0.0, move.z, 1e-9)
    }

    @Test
    fun `on the 2D map up is up the map`() {
        // With the site frame's −Z up (φ = −ψ0), ↑ moves along the site's −Z.
        val heading = MapLayout.upHeadingDeg(0.0)
        val result = EditorReducer.reduce(EditorState(selectedUid = "i_bed"), EditorIntent.NudgeBy(NudgeDir.FORWARD, heading), ctx())
        val move = result.action as PlanAction.MoveItem
        assertEquals(0.0, move.x, 1e-9)
        assertEquals(-0.25, move.z, 1e-9)
    }
}
