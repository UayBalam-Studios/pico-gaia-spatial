package com.uaybalam.gaia.core.money

/** The default region for a device locale's country (FR-02, D-20). */
object RegionDefaults {
    fun fromCountry(country: String): Region =
        when (country) {
            "MX" -> Region.MX
            "GB" -> Region.UK
            else -> Region.US
        }
}
