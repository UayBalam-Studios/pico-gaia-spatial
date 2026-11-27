package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.plan.PlacedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemPickTest {
    private val catalog = TestFixtures.catalog

    private fun item(uid: String, type: String, x: Double, z: Double) = PlacedItem(uid, type, x, z, 0.0)

    @Test
    fun `overlapping items are listed smallest first, then the ones nearby`() {
        val items =
            listOf(
                item("bed", "bed", 0.0, 0.0),
                item("lettuce", "lettuce", 0.2, 0.0),
                item("barrel", "barrel", 1.2, 0.0),
                item("far", "shed", 10.0, 10.0),
            )
        assertEquals(listOf("lettuce", "bed", "barrel"), ItemPick.near(items, catalog, Vec2(0.2, 0.0)))
    }

    @Test
    fun `nothing near the spot lists nothing`() {
        assertTrue(ItemPick.near(listOf(item("bed", "bed", 0.0, 0.0)), catalog, Vec2(5.0, 5.0)).isEmpty())
    }

    @Test
    fun `the item the tap landed on is always listed`() {
        val items = listOf(item("bed", "bed", 0.0, 0.0), item("tree", "fruittree", 4.0, 0.0))
        assertEquals(listOf("bed", "tree"), ItemPick.near(items, catalog, Vec2(0.5, 0.0), hit = "tree"))
    }

    @Test
    fun `at most five, and the hit one takes the last place when it's beyond them`() {
        val items = (0 until 7).map { item("l$it", "lettuce", it * 0.1, 0.0) } + item("tree", "fruittree", 5.0, 0.0)
        val listed = ItemPick.near(items, catalog, Vec2(0.0, 0.0), hit = "tree")
        assertEquals(5, listed.size)
        assertEquals(listOf("l0", "l1", "l2", "l3", "tree"), listed)
    }
}
