package com.uaybalam.gaia.core.log

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class EvtFormatTest {
    @Test
    fun formatsNumbers() {
        assertEquals(
            "EVT item_placed x=1.50 n=3",
            EvtFormat.format("item_placed", "x" to 1.5, "n" to 3),
        )
    }

    @Test
    fun nullRendersDash() {
        assertEquals(
            "EVT item_selected uid=-",
            EvtFormat.format("item_selected", "uid" to null),
        )
    }

    @Test
    fun quotesSpaces() {
        assertEquals(
            "EVT plan_renamed name=\"My homestead\"",
            EvtFormat.format("plan_renamed", "name" to "My homestead"),
        )
    }

    @Test
    fun localeIndependent() {
        val saved = Locale.getDefault()
        try {
            Locale.setDefault(Locale.GERMANY)
            assertEquals(
                "EVT item_placed x=1.50",
                EvtFormat.format("item_placed", "x" to 1.5),
            )
        } finally {
            Locale.setDefault(saved)
        }
    }

    @Test
    fun zeroHasNoSign() {
        assertEquals(
            "EVT item_moved x=0.00 y=-0.01",
            EvtFormat.format("item_moved", "x" to -0.001, "y" to -0.006),
        )
    }
}
