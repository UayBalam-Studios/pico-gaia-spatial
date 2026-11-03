package com.uaybalam.gaia.core.shop

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.PlacedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** FR-38, on FR-14's reference plan. */
class ShoppingListTest {
    private val types = listOf("tomato", "tomato", "lettuce", "corn", "compost", "greenhouse", "bed", "coop", "barrel", "beehive", "fence")
    private val plan =
        TestFixtures.plan().copy(items = types.mapIndexed { i, type -> PlacedItem("i_$i", type, i * 3.0, 0.0, 0.0) })

    @Test
    fun `ten rows in catalog order with the total`() {
        val list = ShoppingList.of(plan, TestFixtures.catalog)
        assertEquals(10, list.rows.size)
        assertEquals("tomato", list.rows.first().type.id)
        assertEquals(2, list.rows.first().count)
        assertEquals(TestFixtures.catalog.items.map { it.id }.filter { it in types }, list.rows.map { it.type.id })
        assertEquals("$12,985 MXN", MoneyFormat.format(list.total, Region.MX))
        assertEquals("https://www.amazon.com.mx/s?k=planta+de+tomate", list.rows.first().url)
    }

    @Test
    fun `in the US the links go to amazon_com in English`() {
        val list = ShoppingList.of(plan.copy(region = Region.US), TestFixtures.catalog)
        assertTrue(list.rows.all { it.url!!.startsWith("https://www.amazon.com/s?k=") })
        assertEquals("https://www.amazon.com/s?k=Tomato+seedlings", list.rows.first().url)
    }
}
