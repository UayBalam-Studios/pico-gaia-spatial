package com.uaybalam.gaia.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CoreSmokeTest {
    @Test
    fun coreVersionIsOne() {
        assertEquals(1, CORE_VERSION)
    }
}
