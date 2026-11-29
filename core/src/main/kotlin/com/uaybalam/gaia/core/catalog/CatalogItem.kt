package com.uaybalam.gaia.core.catalog

import com.uaybalam.gaia.core.money.Currency
import com.uaybalam.gaia.core.money.Region

/** An estimated price in each currency (D-19). */
data class Prices(val mxn: Int, val usd: Int, val gbp: Int) {
    fun inRegion(region: Region): Int =
        when (region.currency) {
            Currency.MXN -> mxn
            Currency.USD -> usd
            Currency.GBP -> gbp
        }
}

/**
 * One buy link: [label] is the US search term and [termEs] the Mexican one; [termEnGb] overrides [label] in the UK. [shown] is the
 * label the user reads, in the app's language.
 */
data class CatalogLink(val label: String, val termEs: String, val termEnGb: String? = null, val shown: String = label)

/** A catalog entry (DATA-01). Sizes are meters; [footprintW] runs along the item's local X axis and [footprintD] along Z. */
data class CatalogItem(
    val id: String,
    val group: Group,
    val kind: Kind,
    val name: String,
    val note: String,
    val desc: String,
    val footprintW: Double,
    val footprintD: Double,
    val heightM: Double,
    val modelScale: Double,
    val insetM: Double,
    val surfaceY: Double,
    val swatch: String,
    val price: Prices,
    val links: List<CatalogLink>,
) {
    /** The swatch card's letters until Phase 5's thumbnails (D-40): "Raised garden bed" → "RG". */
    val initials: String
        get() = name.split(' ').take(MAX_INITIALS).joinToString("") { it.take(1).uppercase() }

    private companion object {
        const val MAX_INITIALS = 2
    }
}
