package com.uaybalam.gaia.core.links

import com.uaybalam.gaia.core.catalog.CatalogLink
import com.uaybalam.gaia.core.money.Region
import org.junit.Assert.assertEquals
import org.junit.Test

class AmazonLinkBuilderTest {
    private val tomato = CatalogLink("Tomato seedlings", "planta de tomate")
    private val lettuce = CatalogLink("Lettuce seedlings", "plántula de lechuga")
    private val corn = CatalogLink("Corn seeds", "semillas de maíz")
    private val greenhouse = CatalogLink("Small greenhouses", "invernadero pequeño")
    private val barrel = CatalogLink("Rain barrels", "barril para agua de lluvia", "Water butts")

    @Test
    fun `builds FR-13's reference URLs`() {
        assertEquals("https://www.amazon.com.mx/s?k=planta+de+tomate", AmazonLinkBuilder.url(tomato, Region.MX))
        assertEquals("https://www.amazon.com.mx/s?k=pl%C3%A1ntula+de+lechuga", AmazonLinkBuilder.url(lettuce, Region.MX))
        assertEquals("https://www.amazon.com.mx/s?k=semillas+de+ma%C3%ADz", AmazonLinkBuilder.url(corn, Region.MX))
        assertEquals("https://www.amazon.com.mx/s?k=invernadero+peque%C3%B1o", AmazonLinkBuilder.url(greenhouse, Region.MX))
        assertEquals("https://www.amazon.com/s?k=Tomato+seedlings", AmazonLinkBuilder.url(tomato, Region.US))
        assertEquals("https://www.amazon.com/s?k=Rain+barrels", AmazonLinkBuilder.url(barrel, Region.US))
        assertEquals("https://www.amazon.co.uk/s?k=Water+butts", AmazonLinkBuilder.url(barrel, Region.UK))
        assertEquals(
            "https://www.amazon.com.mx/s?k=planta+de+tomate&tag=abc-20",
            AmazonLinkBuilder.url(tomato, Region.MX, tag = "abc-20"),
        )
    }
}
