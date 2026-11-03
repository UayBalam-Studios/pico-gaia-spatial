package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.ids.SequentialIdGen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Import plan (FR-36). */
class PlanImportTest {
    private val source = (PlanCodec.decode(TestFixtures.resource("/plan/plan_v1.json")) as PlanRead.Ok).plan

    private fun import(plan: Plan) = PlanImport.of(plan, TestFixtures.catalog, SequentialIdGen(), NOW, { "$it (imported)" })

    @Test
    fun `a new plan with new ids and no anchors`() {
        val imported = import(source)
        val plan = imported.plan
        assertNotEquals(source.id, plan.id)
        assertEquals("My homestead (imported)", plan.name)
        assertEquals(1, plan.items.size)
        assertNotEquals(source.items.single().uid, plan.items.single().uid)
        assertNotEquals(source.pins.single().uid, plan.pins.single().uid)
        assertTrue(plan.site.markers.all { it.anchorId == null })
        assertEquals(source.site.markers.map { it.label }, plan.site.markers.map { it.label })
        assertNull(plan.site.lastAlignedAtMs)
        assertEquals(NOW, plan.createdAtMs)
        assertEquals(0, imported.dropped)
    }

    @Test
    fun `unknown item types are dropped and counted`() {
        val withUnknown = source.copy(items = source.items + PlacedItem("i_x", "rocket", 1.0, 1.0, 0.0))
        val imported = import(withUnknown)
        assertEquals(1, imported.plan.items.size)
        assertEquals(1, imported.dropped)
    }

    @Test
    fun `a long name is shortened to fit`() {
        val long = source.copy(name = "A".repeat(40))
        assertEquals(40, import(long).plan.name.length)
    }

    private companion object {
        const val NOW = 1_793_600_000_000L
    }
}
