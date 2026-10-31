package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FadePlannerTest {
    private val planner = FadePlanner()

    private fun bed(x: Double, z: Double, uid: String = "bed") =
        FadeItem(uid, Obb(Vec2(x, z), 0.95, 0.55, 0.0), 0.0, 0.42)

    private fun evaluate(
        items: List<FadeItem>,
        user: Vec2,
        speed: Double = 0.0,
        walkFade: Boolean = true,
        manual: Boolean = false,
        now: Long = 0L,
    ) = planner.evaluate(items, user, HEAD, speed, walkFade, manual, now)

    @Test
    fun `an item fades when the user comes within its grown footprint`() {
        val near = evaluate(listOf(bed(0.0, 0.0)), Vec2(1.6, 0.0))
        assertEquals(setOf("bed"), near.faded)
        assertEquals(FadeReason.NEAR, near.reason)
        assertTrue(near.changed)
    }

    @Test
    fun `an item stays when the user is outside it`() {
        assertTrue(evaluate(listOf(bed(0.0, 0.0)), Vec2(2.0, 0.0)).faded.isEmpty())
    }

    @Test
    fun `an item fades when its bounds reach the head`() {
        val tall = FadeItem("tall", Obb(Vec2(0.0, 0.0), 0.1, 0.1, 0.0), 0.0, 3.0)
        val result = evaluate(listOf(tall), Vec2(1.2, 0.0))
        assertTrue(result.faded.isEmpty())
        val close = evaluate(listOf(tall), Vec2(0.45, 0.0))
        assertEquals(setOf("tall"), close.faded)
    }

    @Test
    fun `while walking only items within 4 m fade`() {
        val items = listOf(bed(3.0, 0.0, "near"), bed(5.0, 0.0, "far"))
        val result = evaluate(items, Vec2.ZERO, speed = 1.0)
        assertEquals(setOf("near"), result.faded)
        assertEquals(FadeReason.WALKING, result.reason)
    }

    @Test
    fun `the walking fade can be turned off`() {
        assertTrue(evaluate(listOf(bed(3.0, 0.0)), Vec2.ZERO, speed = 1.0, walkFade = false).faded.isEmpty())
    }

    @Test
    fun `an item returns after the hold time`() {
        val items = listOf(bed(3.0, 0.0))
        assertEquals(1, evaluate(items, Vec2.ZERO, speed = 1.0, now = 1000L).faded.size)
        val holding = evaluate(items, Vec2.ZERO, speed = 0.0, now = 1499L)
        assertEquals(1, holding.faded.size)
        assertFalse(holding.changed)
        val back = evaluate(items, Vec2.ZERO, speed = 0.0, now = 1500L)
        assertTrue(back.faded.isEmpty())
        assertTrue(back.changed)
        assertEquals(FadeReason.WALKING, back.reason)
    }

    @Test
    fun `the manual switch fades everything`() {
        val items = listOf(bed(30.0, 0.0, "a"), bed(50.0, 0.0, "b"))
        val result = evaluate(items, Vec2.ZERO, manual = true)
        assertEquals(setOf("a", "b"), result.faded)
        assertEquals(FadeReason.MANUAL, result.reason)
    }

    private companion object {
        const val HEAD = 1.60
    }
}
