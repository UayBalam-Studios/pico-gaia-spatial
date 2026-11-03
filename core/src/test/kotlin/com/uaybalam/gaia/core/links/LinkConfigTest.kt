package com.uaybalam.gaia.core.links

import com.uaybalam.gaia.core.catalog.CatalogLink
import com.uaybalam.gaia.core.config.LinkConfig
import com.uaybalam.gaia.core.money.Region
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D-18, OQ-04: change this only together with Amazon's written approval, recorded in docs/PROGRESS.md. */
class LinkConfigTest {
    private val barrel = CatalogLink("Rain barrels", "barril para agua de lluvia", "Water butts")

    @Test
    fun `every region has an associate tag entry, and every one is blank`() {
        assertEquals(Region.entries.toSet(), LinkConfig.ASSOCIATE_TAG.keys)
        for ((region, tag) in LinkConfig.ASSOCIATE_TAG) {
            assertTrue("$region's associate tag must stay blank (OQ-04)", tag.isBlank())
        }
    }

    @Test
    fun `no built link carries a tag`() {
        for (region in Region.entries) {
            assertFalse(AmazonLinkBuilder.url(barrel, region).contains("tag="))
        }
    }
}
