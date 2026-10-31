package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import org.junit.Assert.assertEquals
import org.junit.Test

class DuplicatorTest {
    private val snap = SnapSettings(true, 0.25)

    private fun copyOf(source: PlacedItem, others: List<PlacedItem> = emptyList()): Vec2 =
        Duplicator.position(source, listOf(source) + others, TestFixtures.catalog, snap)

    private fun assertAt(x: Double, z: Double, p: Vec2) {
        assertEquals(x, p.x, EPS)
        assertEquals(z, p.z, EPS)
    }

    @Test
    fun `a bed goes to the next grid point past its width`() {
        assertAt(2.0, 0.0, copyOf(PlacedItem("a", "bed", 0.0, 0.0, 0.0)))
    }

    @Test
    fun `a second copy takes the other side`() {
        val bed = PlacedItem("a", "bed", 0.0, 0.0, 0.0)
        val first = PlacedItem("b", "bed", 2.0, 0.0, 0.0)
        assertAt(-2.0, 0.0, copyOf(bed, listOf(first)))
    }

    @Test
    fun `a tomato rounds away from the source`() {
        assertAt(0.75, 0.0, copyOf(PlacedItem("a", "tomato", 0.0, 0.0, 0.0)))
    }

    @Test
    fun `fences go end to end along the panel`() {
        assertAt(1.9, 0.0, copyOf(PlacedItem("a", "fence", 0.0, 0.0, 0.0)))
        assertAt(0.0, 1.9, copyOf(PlacedItem("a", "fence", 0.0, 0.0, 90.0)))
    }

    @Test
    fun `a fence goes to the other end when the first is taken`() {
        val fence = PlacedItem("a", "fence", 0.0, 0.0, 0.0)
        val taken = PlacedItem("b", "fence", 1.9, 0.0, 0.0)
        assertAt(-1.9, 0.0, copyOf(fence, listOf(taken)))
    }

    @Test
    fun `when every side is taken the first spot is used anyway`() {
        val bed = PlacedItem("a", "bed", 0.0, 0.0, 0.0)
        val around =
            listOf(
                PlacedItem("b", "bed", 2.0, 0.0, 0.0),
                PlacedItem("c", "bed", -2.0, 0.0, 0.0),
                PlacedItem("d", "bed", 0.0, 1.25, 0.0),
                PlacedItem("e", "bed", 0.0, -1.25, 0.0),
            )
        assertAt(2.0, 0.0, copyOf(bed, around))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
