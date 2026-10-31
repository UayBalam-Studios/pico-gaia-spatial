package com.uaybalam.gaia.core.catalog

/** The whole catalog, in file order (DATA-01). */
class Catalog(val items: List<CatalogItem>) {
    private val byId = items.associateBy { it.id }

    operator fun get(id: String): CatalogItem? = byId[id]

    fun inGroup(group: Group): List<CatalogItem> = items.filter { it.group == group }
}

/** The catalog as the app sees it while it loads (FR-01). */
sealed interface CatalogState {
    data object Loading : CatalogState

    data class Ready(val catalog: Catalog) : CatalogState

    data class Failed(val reason: String) : CatalogState
}
