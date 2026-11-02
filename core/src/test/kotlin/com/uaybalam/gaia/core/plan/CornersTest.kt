package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CornersTest {
    private fun rect(w: Double, d: Double) = listOf(Vec2(-w / 2, -d / 2), Vec2(w / 2, -d / 2), Vec2(w / 2, d / 2), Vec2(-w / 2, d / 2))

    @Test
    fun `letters run A to Z and then two letters`() {
        assertEquals("A", Corners.letter(0))
        assertEquals("Z", Corners.letter(25))
        assertEquals("AA", Corners.letter(26))
        assertEquals("BL", Corners.letter(63))
    }

    @Test
    fun `the default pair is the longest edge within marker range`() {
        assertEquals(CornerPair(0, 1), Corners.defaultPair(rect(15.0, 10.0)))
        assertEquals(CornerPair(1, 2), Corners.defaultPair(rect(10.0, 15.0)))
        assertEquals(CornerPair(1, 2), Corners.defaultPair(rect(70.0, 10.0)))
    }

    @Test
    fun `with no edge in range it's edge 0`() {
        assertEquals(CornerPair(0, 1), Corners.defaultPair(rect(70.0, 70.0)))
        assertEquals(CornerPair(0, 1), Corners.defaultPair(rect(2.0, 2.0)))
    }

    @Test
    fun `the corner list needs two corners at least 3 m apart`() {
        val plot = rect(15.0, 2.0)
        assertTrue(Corners.canPair(plot, 0, 2))
        assertFalse(Corners.canPair(plot, 0, 0))
        assertFalse(Corners.canPair(plot, 0, 3))
        assertFalse(Corners.canPair(plot, 0, 9))
    }

    @Test
    fun `adjacent corners name their edge either way round`() {
        assertEquals(0, Corners.edgeBetween(0, 1, 4))
        assertEquals(0, Corners.edgeBetween(1, 0, 4))
        assertEquals(3, Corners.edgeBetween(3, 0, 4))
        assertNull(Corners.edgeBetween(0, 2, 4))
    }
}
