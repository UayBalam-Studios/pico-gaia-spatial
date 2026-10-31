package com.uaybalam.gaia.data.catalog

import android.content.Context
import com.uaybalam.gaia.core.catalog.CatalogCodec
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.log.GaiaLog
import java.io.IOException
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

/** Loads `assets/catalog/catalog.json` once at app start, off the main thread (FR-01). */
class AssetCatalogRepository(context: Context, scope: CoroutineScope, private val clock: Clock) : CatalogSource {
    private val assets = context.applicationContext.assets
    private val _state = MutableStateFlow<CatalogState>(CatalogState.Loading)
    override val state: StateFlow<CatalogState> = _state.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { load() }
    }

    private fun load() {
        val started = clock.elapsedMs()
        val result =
            try {
                CatalogCodec.parse(assets.open(ASSET).bufferedReader().use { it.readText() })
            } catch (e: IOException) {
                CatalogState.Failed("asset: ${e.message}")
            }
        when (result) {
            is CatalogState.Ready ->
                GaiaLog.evt("catalog_loaded", "count" to result.catalog.items.size, "ms" to clock.elapsedMs() - started)
            is CatalogState.Failed -> GaiaLog.evt("catalog_failed", "reason" to result.reason)
            CatalogState.Loading -> Unit
        }
        _state.value = result
    }

    private companion object {
        const val ASSET = "catalog/catalog.json"
    }
}
