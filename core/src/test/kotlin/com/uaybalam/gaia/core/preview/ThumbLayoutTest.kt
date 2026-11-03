package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.TestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-43's thumbnail (DATA-04). */
class ThumbLayoutTest {
    @Test
    fun `the mockup plan draws its soil then 33 boxes far to near`() {
        val drawing = ThumbLayout.layout(TestFixtures.mockupPlan, TestFixtures.catalog)
        assertEquals(256, drawing.sizePx)
        assertNotNull(drawing.soil)
        assertEquals(33, drawing.boxes.size)
        assertTrue(drawing.boxes.zipWithNext().all { (a, b) -> a.depth >= b.depth })
        val all = drawing.boxes.flatMap { box -> box.faces.flatMap { it.points } } + drawing.soil!!.points
        assertTrue(all.all { it.x in 0.0..256.0 && it.z in 0.0..256.0 })
    }

    @Test
    fun `an empty plan is just the background`() {
        val drawing = ThumbLayout.layout(TestFixtures.plan(), TestFixtures.catalog)
        assertNull(drawing.soil)
        assertTrue(drawing.boxes.isEmpty())
    }
}
