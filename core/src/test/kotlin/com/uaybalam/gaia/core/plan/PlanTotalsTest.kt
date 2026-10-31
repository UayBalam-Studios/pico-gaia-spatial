package com.uaybalam.gaia.core.plan

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanTotalsTest {
    private val types =
        listOf("tomato", "tomato", "lettuce", "corn", "compost", "greenhouse", "bed", "coop", "barrel", "beehive", "fence")

    private fun plan(region: Region): Plan =
        TestFixtures.plan(region).copy(items = types.mapIndexed { i, type -> PlacedItem("i_$i", type, 0.0, 0.0, 0.0) })

    @Test
    fun `adds up the reference plan in each region`() {
        val mx = PlanTotals.of(plan(Region.MX), TestFixtures.catalog)
        assertEquals(11, mx.count)
        assertEquals("$12,985 MXN", MoneyFormat.format(mx.total, Region.MX))
        assertEquals(705, PlanTotals.of(plan(Region.US), TestFixtures.catalog).total)
        assertEquals(529, PlanTotals.of(plan(Region.UK), TestFixtures.catalog).total)
    }

    @Test
    fun `rows come in catalog order with counts and subtotals`() {
        val rows = PlanTotals.of(plan(Region.MX), TestFixtures.catalog).rows
        assertEquals(
            listOf("tomato", "lettuce", "corn", "compost", "coop", "bed", "greenhouse", "barrel", "beehive", "fence"),
            rows.map { it.type.id },
        )
        assertEquals(2, rows[0].count)
        assertEquals(90, rows[0].subtotal)
        assertEquals(listOf("i_0", "i_1"), rows[0].uids)
    }

    @Test
    fun `an empty plan costs nothing`() {
        val totals = PlanTotals.of(TestFixtures.plan(), TestFixtures.catalog)
        assertEquals(0, totals.count)
        assertEquals(0, totals.total)
        assertEquals(emptyList<TypeTotal>(), totals.rows)
    }
}
