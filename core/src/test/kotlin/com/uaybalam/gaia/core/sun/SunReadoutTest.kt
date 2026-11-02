package com.uaybalam.gaia.core.sun

import org.junit.Assert.assertEquals
import org.junit.Test

class SunReadoutTest {
    @Test
    fun `matches UI-21's references`() {
        assertEquals(SunReadout.West(71, 17), SunReadout.of(SunAngles(289.34, 17.03)))
        assertEquals(SunReadout.East(69, 80), SunReadout.of(SunAngles(68.64, 79.69)))
    }

    @Test
    fun `below the horizon says so`() {
        assertEquals(SunReadout.Below, SunReadout.of(SunAngles(58.45, -13.56)))
    }

    @Test
    fun `due south counts as east`() {
        assertEquals(SunReadout.East(180, 45), SunReadout.of(SunAngles(180.0, 45.0)))
    }
}
