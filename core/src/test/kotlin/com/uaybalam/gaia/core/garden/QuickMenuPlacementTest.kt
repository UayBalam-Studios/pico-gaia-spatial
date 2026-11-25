package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.QuickMenuConfig
import com.uaybalam.gaia.core.geom.Angles
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickMenuPlacementTest {
    private val eps = 1e-9

    /** The menu's front, local +Z = (-sin yaw, cos yaw), points from the menu at the head. */
    private fun facesHead(pose: MenuPose, headX: Double, headZ: Double) {
        val yaw = Math.toRadians(pose.yawDeg)
        val toHead = Math.toDegrees(atan2(headZ - pose.z, headX - pose.x))
        val front = Math.toDegrees(atan2(cos(yaw), -sin(yaw)))
        assertEquals(0.0, Angles.between(toHead, front), 1e-6)
    }

    @Test
    fun `a far item puts the menu within reach, right of the line to it`() {
        // Facing -Z with the item 5 m ahead.
        val pose = QuickMenuPlacement.place(0.0, 1.6, 0.0, 270.0, 0.0, -5.0)
        assertEquals(QuickMenuConfig.SIDE_M, pose.x, eps)
        assertEquals(-QuickMenuConfig.MAX_M, pose.z, eps)
        assertEquals(1.6 - QuickMenuConfig.DROP_M, pose.y, eps)
        facesHead(pose, 0.0, 0.0)
    }

    @Test
    fun `a near item keeps the menu out of the head's way`() {
        val pose = QuickMenuPlacement.place(1.0, 1.5, 2.0, 0.0, 1.5, 2.0)
        // The item is 0.5 m along +X: the menu sits at the minimum distance, right of +X being +Z.
        assertEquals(1.0 + QuickMenuConfig.MIN_M, pose.x, eps)
        assertEquals(2.0 + QuickMenuConfig.SIDE_M, pose.z, eps)
        facesHead(pose, 1.0, 2.0)
    }

    @Test
    fun `in between, it stops short of the item`() {
        val pose = QuickMenuPlacement.place(0.0, 1.6, 0.0, 270.0, -1.0, 0.0)
        // 1.0 m away along -X: 0.60 m out; right of -X is -Z.
        assertEquals(-(1.0 - QuickMenuConfig.GAP_M), pose.x, eps)
        assertEquals(-QuickMenuConfig.SIDE_M, pose.z, eps)
        assertEquals(hypot(0.60, QuickMenuConfig.SIDE_M), hypot(pose.x, pose.z), eps)
    }

    @Test
    fun `an item right under the head puts it along the heading`() {
        val pose = QuickMenuPlacement.place(0.0, 1.6, 0.0, 90.0, 0.0, 0.0)
        // Heading 90 is +Z: out along +Z, right of +Z is -X.
        assertEquals(QuickMenuConfig.MIN_M, pose.z, eps)
        assertEquals(-QuickMenuConfig.SIDE_M, pose.x, eps)
    }
}
