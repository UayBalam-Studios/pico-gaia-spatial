package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DockOcclusionTest {
    // The user stands at the origin facing −Z, with the dock 0.7 m ahead and 0.45 m below the eye.
    private val eye = Vec3(0.0, 1.6, 0.0)
    private val dock = Vec3(0.0, 1.15, -0.7)
    private val axis = Vec2(1.0, 0.0)

    private fun item(uid: String, x: Double, z: Double, top: Double, half: Double = 0.2, yaw: Double = 0.0) =
        FadeItem(uid, Obb(Vec2(x, z), half, half, yaw), 0.0, top)

    private fun blockers(vararg items: FadeItem) = DockOcclusion.blockers(items.toList(), eye, dock, axis, 0.32, 0.20)

    @Test
    fun `a tall item between the user and the dock is in the way`() {
        assertEquals(setOf("tree"), blockers(item("tree", 0.0, -0.4, 2.5)))
    }

    @Test
    fun `an item behind the dock or off to the side is not`() {
        assertTrue(blockers(item("behind", 0.0, -2.0, 2.5), item("side", 2.0, -0.4, 2.5)).isEmpty())
    }

    @Test
    fun `a low bed under the sight lines is not`() {
        assertTrue(blockers(item("bed", 0.0, -0.4, 0.30)).isEmpty())
    }

    @Test
    fun `an item reaching up into the lines to the dock's lower edge is`() {
        // The lines to the dock's lower corners come down to 0.95 m, so a 1.05 m coop just ahead catches them.
        assertEquals(setOf("coop"), blockers(item("coop", 0.0, -0.4, 1.05)))
        // A 0.90 m one stays under every line.
        assertTrue(blockers(item("coop", 0.0, -0.4, 0.90)).isEmpty())
    }

    @Test
    fun `a turned footprint is tested in its own frame`() {
        // A long, thin fence panel along the sight line, turned 90°, still crosses it.
        val panel = FadeItem("fence", Obb(Vec2(0.0, -0.4), 0.9, 0.03, 90.0), 0.0, 1.8)
        assertEquals(setOf("fence"), blockers(panel))
        // Moved 0.6 m aside, it no longer does.
        val aside = FadeItem("fence", Obb(Vec2(0.75, -0.4), 0.9, 0.03, 90.0), 0.0, 1.8)
        assertTrue(blockers(aside).isEmpty())
    }

    @Test
    fun `no items, no blockers`() {
        assertTrue(blockers().isEmpty())
    }
}
