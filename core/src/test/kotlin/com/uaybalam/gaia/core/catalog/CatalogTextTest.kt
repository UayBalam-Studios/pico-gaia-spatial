package com.uaybalam.gaia.core.catalog

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.links.AmazonLinkBuilder
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.settings.AppLanguage
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogTextTest {
    private val languages =
        AppLanguage.entries.filter { it != AppLanguage.SYSTEM && it != AppLanguage.ENGLISH }.map { Locale.forLanguageTag(it.tag).language }

    private fun shipped(language: String): CatalogText =
        CatalogText.parse(File(System.getProperty("assetsDir"), "catalog/text_$language.json").readText())!!

    private fun text(items: String) = """{"schema":"gaia.catalog.text","version":1,"language":"es","items":$items}"""

    @Test
    fun `words replace the English ones and nothing else changes`() {
        val words = CatalogText.parse(text("""{"bed":{"name":"Cama","note":"Nota","desc":"Texto","links":["Camas","Huertos"]}}"""))!!
        val base = TestFixtures.catalog
        val shown = words.applyTo(base)
        val bed = shown["bed"]!!
        assertEquals("Cama", bed.name)
        assertEquals("Nota", bed.note)
        assertEquals("Texto", bed.desc)
        assertEquals(listOf("Camas", "Huertos"), bed.links.map { it.shown })
        assertEquals(base["bed"]!!.links.map { it.label }, bed.links.map { it.label })
        assertEquals(base["bed"]!!.price, bed.price)
        assertEquals(base.items.map { it.id }, shown.items.map { it.id })
        assertEquals(base["coop"], shown["coop"])
    }

    @Test
    fun `a missing or blank word stays in English`() {
        val words = CatalogText.parse(text("""{"bed":{"name":"  ","links":["Camas"]}}"""))!!
        val base = TestFixtures.catalog["bed"]!!
        val bed = words.applyTo(TestFixtures.catalog)["bed"]!!
        assertEquals(base.name, bed.name)
        assertEquals(base.desc, bed.desc)
        assertEquals(listOf("Camas", base.links[1].label), bed.links.map { it.shown })
    }

    @Test
    fun `the Amazon searches don't change with the language`() {
        for (language in languages) {
            val shown = shipped(language).applyTo(TestFixtures.liveCatalog)
            for (item in TestFixtures.liveCatalog.items) {
                for (region in Region.entries) {
                    assertEquals(
                        item.links.map { AmazonLinkBuilder.url(it, region) },
                        shown[item.id]!!.links.map { AmazonLinkBuilder.url(it, region) },
                    )
                }
            }
        }
    }

    @Test
    fun `an unreadable file gives nothing`() {
        assertNull(CatalogText.parse("not json"))
        assertNull(CatalogText.parse("""{"schema":"gaia.catalog","version":1,"items":{}}"""))
        assertNull(CatalogText.parse("""{"schema":"gaia.catalog.text","version":2,"items":{}}"""))
    }

    @Test
    fun `each shipped language has words for every shipped item`() {
        assertEquals(listOf("es", "zh"), languages)
        for (language in languages) {
            val words = shipped(language)
            assertEquals(language, words.language)
            assertEquals(language, TestFixtures.liveCatalog.items.map { it.id }.toSet(), words.items.keys)
            for (item in TestFixtures.liveCatalog.items) {
                val at = "$language ${item.id}"
                val text = words.items.getValue(item.id)
                assertNotNull(at, text.name)
                assertNotNull(at, text.note)
                assertNotNull(at, text.desc)
                assertEquals(at, item.links.size, text.links.size)
                assertTrue(at, text.links.none { it.isBlank() })
            }
            assertEquals("$language names", words.items.size, words.items.values.map { it.name }.toSet().size)
        }
    }
}
