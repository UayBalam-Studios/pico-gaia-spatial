package com.uaybalam.gaia.data.plans

import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanIndex
import com.uaybalam.gaia.core.plan.PlanIndexEntry
import com.uaybalam.gaia.core.units.UnitSystem
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FilePlanStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private lateinit var store: FilePlanStore

    @Before
    fun setUp() {
        store = FilePlanStore { temp.root }
    }

    private fun plan(id: String, updatedAtMs: Long = 1000L, items: Int = 0) =
        Plan(
            id = id,
            name = "Plan $id",
            createdAtMs = 0L,
            updatedAtMs = updatedAtMs,
            units = UnitSystem.METRIC,
            region = Region.MX,
            items = List(items) { PlacedItem("i_$it", "bed", it.toDouble(), 0.0, 0.0) },
        )

    private fun save(current: String?, vararg plans: Plan) {
        plans.forEach { store.writePlan(it) }
        store.writeIndex(PlanIndex(current, plans.map(PlanIndexEntry::of)))
    }

    private fun planFile(id: String) = File(temp.root, "plans/$id/plan.json")

    private fun indexFile() = File(temp.root, "plans/index.json")

    @Test
    fun `a plan comes back as written`() {
        val plan = plan("p_a", items = 3)
        val bytes = store.writePlan(plan)
        assertEquals(planFile("p_a").length().toInt(), bytes)
        assertEquals(PlanFile.Ok(plan), store.readPlan("p_a", NOW))
    }

    @Test
    fun `a write leaves no temporary file`() {
        save("p_a", plan("p_a"))
        assertFalse(File(temp.root, "plans/p_a/plan.json.tmp").exists())
        assertFalse(File(temp.root, "plans/index.json.tmp").exists())
    }

    @Test
    fun `an unknown plan is missing`() {
        assertEquals(PlanFile.Missing, store.readPlan("p_none", NOW))
    }

    @Test
    fun `startup opens the current plan`() {
        save("p_a", plan("p_a", updatedAtMs = 1000L), plan("p_b", updatedAtMs = 2000L))
        val startup = store.startup(NOW)
        assertEquals("p_a", startup.plan?.id)
        assertEquals("p_a", startup.index.currentId)
        assertEquals(2, startup.index.plans.size)
        assertTrue(startup.corrupt.isEmpty())
    }

    @Test
    fun `a corrupt current plan is renamed and the most recently updated valid one opens`() {
        save("p_a", plan("p_a", updatedAtMs = 1000L), plan("p_b", updatedAtMs = 2000L), plan("p_c", updatedAtMs = 3000L))
        planFile("p_a").writeText("{\"schema\":\"gaia.plan\"")
        val startup = store.startup(NOW)
        assertEquals("p_c", startup.plan?.id)
        assertEquals(listOf("plans/p_a/plan.json"), startup.corrupt)
        assertEquals(listOf("p_b", "p_c"), startup.index.plans.map { it.id }.sorted())
        assertFalse(planFile("p_a").exists())
        assertTrue(File(temp.root, "plans/p_a/plan.json.corrupt-$NOW").exists())
    }

    @Test
    fun `a renamed plan isn't reported again`() {
        save("p_a", plan("p_a"), plan("p_b"))
        planFile("p_a").writeText("not json")
        store.startup(NOW)
        store.writeIndex(PlanIndex("p_b", listOf(PlanIndexEntry.of(plan("p_b")))))
        assertTrue(store.startup(NOW + 1).corrupt.isEmpty())
    }

    @Test
    fun `a missing current plan falls through`() {
        save("p_a", plan("p_a"), plan("p_b"))
        planFile("p_a").delete()
        val startup = store.startup(NOW)
        assertEquals("p_b", startup.plan?.id)
        assertEquals(listOf("p_b"), startup.index.plans.map { it.id })
    }

    @Test
    fun `a corrupt index is renamed and the plans are found again`() {
        save("p_a", plan("p_a", updatedAtMs = 1000L), plan("p_b", updatedAtMs = 2000L))
        indexFile().writeText("{broken")
        val startup = store.startup(NOW)
        assertEquals("p_b", startup.plan?.id)
        assertEquals(listOf("plans/index.json"), startup.corrupt)
        assertEquals(2, startup.index.plans.size)
        assertTrue(File(temp.root, "plans/index.json.corrupt-$NOW").exists())
    }

    @Test
    fun `a plan folder the index doesn't list joins it`() {
        save("p_a", plan("p_a", updatedAtMs = 1000L))
        store.writePlan(plan("p_b", updatedAtMs = 500L))
        val startup = store.startup(NOW)
        assertEquals("p_a", startup.plan?.id)
        assertEquals(listOf("p_a", "p_b"), startup.index.plans.map { it.id }.sorted())
    }

    @Test
    fun `a plan from a newer version is left alone`() {
        save("p_a", plan("p_a"), plan("p_b", updatedAtMs = 500L))
        val text = planFile("p_a").readText().replace("\"version\":1", "\"version\":2")
        planFile("p_a").writeText(text)
        val startup = store.startup(NOW)
        assertEquals("p_b", startup.plan?.id)
        assertTrue(startup.corrupt.isEmpty())
        assertEquals(text, planFile("p_a").readText())
    }

    @Test
    fun `a file under the wrong folder counts as corrupt`() {
        store.writePlan(plan("p_a"))
        File(temp.root, "plans/p_b").mkdirs()
        planFile("p_a").copyTo(planFile("p_b"))
        assertEquals(PlanFile.Corrupt("plans/p_b/plan.json"), store.readPlan("p_b", NOW))
    }

    @Test
    fun `nothing on disk means no plan`() {
        val startup = store.startup(NOW)
        assertNull(startup.plan)
        assertTrue(startup.index.plans.isEmpty())
    }

    @Test
    fun `deleting removes the plan's folder`() {
        save("p_a", plan("p_a"), plan("p_b"))
        store.deletePlan("p_a")
        assertFalse(File(temp.root, "plans/p_a").exists())
        assertEquals("p_b", store.startup(NOW).plan?.id)
    }

    private companion object {
        const val NOW = 1_792_000_000_000L
    }
}
