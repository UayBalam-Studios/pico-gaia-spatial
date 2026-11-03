package com.uaybalam.gaia.core.shop

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.links.AmazonLinkBuilder
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanTotals

/** One type on the list: its count, estimated subtotal and first link for the plan's region (FR-38). */
data class ShoppingRow(val type: CatalogItem, val count: Int, val subtotal: Int, val url: String?)

/** The shopping list (FR-38), pure: one row per type in catalog order, then the total. */
data class ShoppingList(val region: Region, val rows: List<ShoppingRow>, val total: Int) {
    companion object {
        fun of(plan: Plan, catalog: Catalog): ShoppingList {
            val totals = PlanTotals.of(plan, catalog)
            val rows =
                totals.rows.map { row ->
                    ShoppingRow(row.type, row.count, row.subtotal, row.type.links.firstOrNull()?.let { AmazonLinkBuilder.url(it, plan.region) })
                }
            return ShoppingList(plan.region, rows, totals.total)
        }
    }
}
