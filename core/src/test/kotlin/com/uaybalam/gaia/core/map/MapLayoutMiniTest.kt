package com.uaybalam.gaia.core.map

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class MapLayoutMiniTest {
    private fun assertAt(x: Double, y: Double, p: Vec2) {
        assertEquals(x, p.x, EPS)
        assertEquals(y, p.z, EPS)
    }

    @Test
    fun `the user's heading points up`() {
        val map = MapLayout.mini(Vec2.ZERO, 0.0, 320.0, 320.0)
        assertAt(160.0, 109.33, map.toCanvas(Vec2(5.0, 0.0)))
        assertAt(210.67, 160.0, map.toCanvas(Vec2(0.0, 5.0)))
    }

    @Test
    fun `the user stays at the center`() {
        assertAt(160.0, 160.0, MapLayout.mini(Vec2(3.0, -7.0), 123.0, 320.0, 320.0).toCanvas(Vec2(3.0, -7.0)))
    }

    @Test
    fun `turning 90 degrees turns the map 90 degrees`() {
        val map = MapLayout.mini(Vec2.ZERO, 90.0, 320.0, 320.0)
        // Facing +Z, a point at (0, 5) is straight ahead, and one at (5, 0) is to the left.
        assertAt(160.0, 109.33, map.toCanvas(Vec2(0.0, 5.0)))
        assertAt(109.33, 160.0, map.toCanvas(Vec2(5.0, 0.0)))
    }

    @Test
    fun `without a head pose the map is plan-up around the center`() {
        val map = MapLayout.miniPlanUp(Vec2.ZERO, 320.0, 320.0)
        assertAt(160.0, 109.33, map.toCanvas(Vec2(0.0, -5.0)))
    }

    private companion object {
        const val EPS = 0.01
    }
}
