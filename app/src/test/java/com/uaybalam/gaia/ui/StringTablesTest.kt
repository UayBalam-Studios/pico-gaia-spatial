package com.uaybalam.gaia.ui

import com.uaybalam.gaia.core.settings.AppLanguage
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** The string tables agree: every language has every key with the same placeholders, and each is in the app's language lists. */
class StringTablesTest {
    private class Table(val words: Map<String, Map<String, String>>)

    private val english = table("values")
    private val others = mapOf("es" to table("values-es"), "zh" to table("values-zh"))

    private fun elements(file: String): List<Element> {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$file")).documentElement
        return (0 until root.childNodes.length).mapNotNull { root.childNodes.item(it) as? Element }
    }

    /** Each translatable key's words: one under "" for a string, one per quantity for a plural. */
    private fun table(folder: String): Table =
        Table(
            elements("$folder/strings.xml")
                .filter { it.getAttribute("translatable") != "false" }
                .associate { element ->
                    val words =
                        if (element.tagName == "plurals") {
                            val items = element.getElementsByTagName("item")
                            (0 until items.length).associate { (items.item(it) as Element).getAttribute("quantity") to items.item(it).textContent }
                        } else {
                            mapOf("" to element.textContent)
                        }
                    element.getAttribute("name") to words
                },
        )

    private fun placeholders(text: String): List<String> = PLACEHOLDER.findAll(text).map { it.value }.sorted().toList()

    @Test
    fun everyLanguageHasEveryKey() {
        for ((language, table) in others) assertEquals(language, english.words.keys, table.words.keys)
    }

    @Test
    fun everyTranslationTakesTheSameValues() {
        for ((language, table) in others) {
            for ((key, words) in table.words) {
                val expected = english.words.getValue(key).let { placeholders(it[""] ?: it.getValue("other")) }
                for (text in words.values) assertEquals("$language $key", expected, placeholders(text))
            }
        }
    }

    @Test
    fun noWordsAreMissingOrBreakTheResourceFormat() {
        for ((language, table) in others) {
            for ((key, words) in table.words) {
                for (text in words.values) {
                    assertTrue("$language $key", text.isNotBlank())
                    assertEquals("$language $key", text.trim(), text)
                    assertFalse("$language $key", UNESCAPED_QUOTE.containsMatchIn(text))
                }
            }
        }
    }

    @Test
    fun pluralsHaveTheirLanguagesForms() {
        val forms = mapOf("es" to setOf("one", "many", "other"), "zh" to setOf("other"))
        for ((language, table) in others) {
            for ((key, words) in table.words) if ("" !in words) assertEquals("$language $key", forms.getValue(language), words.keys)
        }
    }

    @Test
    fun theTablesAndTheLanguageListsMatch() {
        val tags = AppLanguage.entries.filter { it != AppLanguage.SYSTEM }.map { it.tag }
        val tables = listOf(english) + others.values
        assertEquals(tags, tables.map { it.words.getValue("language_tag").getValue("") })
        assertEquals(tags, elements("xml/locales_config.xml").map { it.getAttribute("android:name") })
        assertEquals(others.keys.toList(), tags.drop(1).map { Locale.forLanguageTag(it).language })
    }

    private companion object {
        val PLACEHOLDER = Regex("%\\d+\\$[sd]|%%")
        val UNESCAPED_QUOTE = Regex("(?<!\\\\)['\"]")
    }
}
