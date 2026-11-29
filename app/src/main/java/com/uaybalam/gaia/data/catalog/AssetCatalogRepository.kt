package com.uaybalam.gaia.data.catalog

import android.content.Context
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogCodec
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.catalog.CatalogText
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.log.GaiaLog
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where the catalog comes from (TECH-05). */
interface CatalogSource {
    val state: StateFlow<CatalogState>
}

/**
 * Loads `assets/catalog/catalog.json` once at app start, off the main thread (FR-01), and shows it in the language of [wordsTag]:
 * `catalog/text_<language>.json` over the English words, again whenever the language changes. Emits `catalog_text lang items`, or
 * `catalog_text_failed lang` when the language's file can't be read, which leaves English.
 */
class AssetCatalogRepository(
    context: Context,
    scope: CoroutineScope,
    private val clock: Clock,
    private val wordsTag: StateFlow<String>,
) : CatalogSource {
    private val assets = context.applicationContext.assets
    private val _state = MutableStateFlow<CatalogState>(CatalogState.Loading)
    override val state: StateFlow<CatalogState> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { load() }
    }

    private suspend fun load() {
        val started = clock.elapsedMs()
        val result =
            try {
                CatalogCodec.parse(assets.open(ASSET).bufferedReader().use { it.readText() })
            } catch (e: IOException) {
                CatalogState.Failed("asset: ${e.message}")
            }
        when (result) {
            is CatalogState.Ready -> {
                GaiaLog.evt("catalog_loaded", "count" to result.catalog.items.size, "ms" to clock.elapsedMs() - started)
                wordsTag.collect { tag -> _state.value = CatalogState.Ready(inLanguage(result.catalog, tag)) }
            }
            is CatalogState.Failed -> {
                GaiaLog.evt("catalog_failed", "reason" to result.reason)
                _state.value = result
            }
            CatalogState.Loading -> Unit
        }
    }

    private fun inLanguage(catalog: Catalog, tag: String): Catalog {
        val language = Locale.forLanguageTag(tag).language
        if (language == ENGLISH) return catalog
        val text =
            try {
                CatalogText.parse(assets.open("$TEXT_PREFIX$language$TEXT_SUFFIX").bufferedReader().use { it.readText() })
            } catch (e: IOException) {
                null
            }
        if (text == null) {
            GaiaLog.evt("catalog_text_failed", "lang" to language)
            return catalog
        }
        GaiaLog.evt("catalog_text", "lang" to language, "items" to text.items.size)
        return text.applyTo(catalog)
    }

    private companion object {
        const val ASSET = "catalog/catalog.json"
        const val TEXT_PREFIX = "catalog/text_"
        const val TEXT_SUFFIX = ".json"
        const val ENGLISH = "en"
    }
}
