package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.GardenMenuConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenMenuTest {
    @Test
    fun `it opens straight ahead, a little below the eyes, facing the head`() {
        val pose = GardenMenuPlacement.place(1.0, 1.6, 2.0, 270.0)
        assertEquals(1.0, pose.x, EPS)
        assertEquals(2.0 - GardenMenuConfig.DIST_M, pose.z, EPS)
        assertEquals(1.6 - GardenMenuConfig.DROP_M, pose.y, EPS)
        // Local +Z, (−sin yaw, cos yaw), points back at the head.
        assertEquals(1.0, Math.cos(Math.toRadians(pose.yawDeg)), EPS)
    }

    @Test
    fun `facing +X it opens on +X and faces back along -X`() {
        val pose = GardenMenuPlacement.place(0.0, 1.6, 0.0, 0.0)
        assertEquals(GardenMenuConfig.DIST_M, pose.x, EPS)
        assertEquals(0.0, pose.z, EPS)
        assertEquals(-1.0, -Math.sin(Math.toRadians(pose.yawDeg)), EPS)
    }

    @Test
    fun `holding the ground for the menu never takes a press that would have been a tap`() {
        assertTrue(GardenConfig.GROUND_MENU_MS > GardenConfig.RAY_TAP_MAX_MS)
        assertTrue(GardenConfig.GROUND_MENU_MS > GardenConfig.HAND_TAP_MAX_MS)
        assertTrue(GardenConfig.GROUND_MENU_MS > GardenConfig.LONG_PRESS_MS)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
