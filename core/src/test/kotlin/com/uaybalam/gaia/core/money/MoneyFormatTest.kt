package com.uaybalam.gaia.core.money

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test
    fun `formats whole amounts per region`() {
        assertEquals("$1,200 MXN", MoneyFormat.format(1200, Region.MX))
        assertEquals("$12,985 MXN", MoneyFormat.format(12985, Region.MX))
        assertEquals("$0 MXN", MoneyFormat.format(0, Region.MX))
        assertEquals("$65", MoneyFormat.format(65, Region.US))
        assertEquals("£1,234", MoneyFormat.format(1234, Region.UK))
    }

    @Test
    fun `the short form has no currency code`() {
        assertEquals("$1,100", MoneyFormat.short(1100, Region.MX))
        assertEquals("£45", MoneyFormat.short(45, Region.UK))
    }
}
