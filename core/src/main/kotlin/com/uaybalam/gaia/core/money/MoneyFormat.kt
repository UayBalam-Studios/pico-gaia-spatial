package com.uaybalam.gaia.core.money

import java.util.Locale

/** Whole-unit prices (FR-02): "$1,200 MXN", "$1,200", "£1,200". Totals are integer sums. */
object MoneyFormat {
    fun format(amount: Int, region: Region): String =
        when (region) {
            Region.MX -> "${short(amount, region)} ${Currency.MXN}"
            Region.US, Region.UK -> short(amount, region)
        }

    /** The price without a currency code, for the dock's cards (UI-16): "$1,100". */
    fun short(amount: Int, region: Region): String {
        val symbol = if (region == Region.UK) "£" else "$"
        return symbol + String.format(Locale.US, "%,d", amount)
    }
}
