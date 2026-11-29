package com.uaybalam.gaia.core.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** An item's words in another language; a missing one stays in English. [links] are the buy links' labels, in order. */
class ItemText(val name: String?, val note: String?, val desc: String?, val links: List<String>)

/**
 * The catalog's words in one language, from `catalog/text_<language>.json` (2026-11-29). `catalog.json` stays English: its link
 * labels are also the Amazon searches of the US and the UK (FR-13), so a translated label is only ever shown.
 */
class CatalogText(val language: String, val items: Map<String, ItemText>) {
    /** [catalog] with these words, for showing: ids, sizes, prices and search terms don't change. */
    fun applyTo(catalog: Catalog): Catalog =
        Catalog(
            catalog.items.map { item ->
                val text = items[item.id] ?: return@map item
                item.copy(
                    name = text.name ?: item.name,
                    note = text.note ?: item.note,
                    desc = text.desc ?: item.desc,
                    links = item.links.mapIndexed { i, link -> text.links.getOrNull(i)?.let { link.copy(shown = it) } ?: link },
                )
            },
        )

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** The file's words, or null when it can't be read: the catalog then stays in English. Blank words count as missing. */
        fun parse(text: String): CatalogText? =
            try {
                val file = json.decodeFromString<TextFile>(text)
                if (file.schema != SCHEMA || file.version != VERSION) {
                    null
                } else {
                    CatalogText(file.language, file.items.mapValues { (_, item) -> item.toText() })
                }
            } catch (e: SerializationException) {
                null
            } catch (e: IllegalArgumentException) {
                null
            }

        private fun ItemDto.toText() = ItemText(name.orNull(), note.orNull(), desc.orNull(), links)

        private fun String?.orNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

        private const val SCHEMA = "gaia.catalog.text"
        private const val VERSION = 1
    }

    @Serializable
    private class TextFile(val schema: String? = null, val version: Int? = null, val language: String = "", val items: Map<String, ItemDto> = emptyMap())

    @Serializable
    private class ItemDto(val name: String? = null, val note: String? = null, val desc: String? = null, val links: List<String> = emptyList())
}
