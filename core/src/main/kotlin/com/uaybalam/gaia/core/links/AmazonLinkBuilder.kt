package com.uaybalam.gaia.core.links

import com.uaybalam.gaia.core.catalog.CatalogLink
import com.uaybalam.gaia.core.config.LinkConfig
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.money.SearchLanguage
import java.net.URLEncoder

/** Amazon search-result URLs (FR-13, D-18): no product pages, and a tag only when `LinkConfig` has one. */
object AmazonLinkBuilder {
    fun url(link: CatalogLink, region: Region, tag: String = LinkConfig.ASSOCIATE_TAG[region].orEmpty()): String {
        val query = URLEncoder.encode(term(link, region), Charsets.UTF_8.name())
        val base = "https://${region.domain}/s?k=$query"
        return if (tag.isBlank()) base else "$base&tag=$tag"
    }

    private fun term(link: CatalogLink, region: Region): String =
        when (region.language) {
            SearchLanguage.ES -> link.termEs
            SearchLanguage.EN -> link.label
            SearchLanguage.EN_GB -> link.termEnGb ?: link.label
        }
}
