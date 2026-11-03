package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.rules.PlacementRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** UI-11's scene for the §6.8 plan, and FR-43's triangle budget. */
class PreviewSceneTest {
    private val plan = TestFixtures.mockupPlan

    private fun scene(plan: Plan, selected: String? = null, triangles: (String) -> Int? = { 500 }) =
        PreviewSceneBuilder.build(
            PreviewSceneInput(
                plan = plan,
                catalog = TestFixtures.catalog,
                rules = PlacementRules.evaluate(plan, TestFixtures.catalog),
                selectedUid = selected,
                candidate = null,
                trianglesOf = triangles,
                solidLawn = true,
            ),
        )

    @Test
    fun `the mockup plan's soil bed`() {
        val scene = scene(plan)
        assertEquals(4, scene.edging.size)
        assertEquals(12, scene.soil.triangleCount)
        assertEquals(21, scene.rows.size)
        scene.rows.forEach { assertEquals(15.25, it.length, 0.01) }
    }

    @Test
    fun `the ring and outline show only around the selected item`() {
        val plain = scene(plan)
        assertNull(plain.ring)
        assertNull(plain.outline)
        val selected = scene(plan, selected = "i_m01")
        assertNotNull(selected.ring)
        assertNotNull(selected.outline)
        assertTrue(selected.labels.any { it.text.startsWith("Raised garden bed · 1.90 × 1.10 m") })
    }

    @Test
    fun `no measurements, tapes or grid, only side, marker and pin labels`() {
        val labels = scene(plan).labels.map { it.text }
        assertEquals(4 + 2 + 2, labels.size)
        assertTrue("A · Gate" in labels)
        assertTrue("Water spigot" in labels)
        assertFalse(labels.any { it.startsWith("8.77") })
    }

    @Test
    fun `past the triangle budget the rest get boxes in placement order`() {
        val tanks = (1..200).map { PlacedItem("i_$it", "tank", (it % 20) * 2.0, (it / 20) * 2.0, 0.0) }
        val many = TestFixtures.plan().copy(items = tanks)
        val items = scene(many) { 1828 }.items
        assertEquals(136, items.count { it.model })
        assertTrue(items.take(136).all { it.model })
        assertTrue(items.drop(136).none { it.model })
    }

    @Test
    fun `a type without a model gets its box and keeps the budget`() {
        val items = scene(plan) { if (it == "greenhouse") null else 300 }.items
        assertFalse(items.first { it.typeId == "greenhouse" }.model)
        assertTrue(items.filter { it.typeId != "greenhouse" }.all { it.model })
    }
}
