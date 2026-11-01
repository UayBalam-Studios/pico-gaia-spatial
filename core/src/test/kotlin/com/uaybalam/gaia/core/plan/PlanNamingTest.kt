package com.uaybalam.gaia.core.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanNamingTest {
    private val numbered = { n: Int -> "Plan $n" }
    private val copied = { name: String -> "$name copy" }

    @Test
    fun `a new plan takes the smallest unused number from 2`() {
        assertEquals("Plan 3", PlanNaming.newPlan(listOf("My homestead", "Plan 2", "Plan 4"), numbered))
        assertEquals("Plan 2", PlanNaming.newPlan(listOf("My homestead"), numbered))
        assertEquals("Plan 2", PlanNaming.newPlan(emptyList(), numbered))
    }

    @Test
    fun `a duplicate is the name plus copy`() {
        assertEquals("Back field copy", PlanNaming.copy("Back field", copied))
    }

    @Test
    fun `a long name shortens so its copy fits`() {
        val name = "x".repeat(40)
        val copy = PlanNaming.copy(name, copied)
        assertEquals(40, copy.length)
        assertTrue(copy.endsWith(" copy"))
    }

    @Test
    fun `names are trimmed, 1 to 40 characters`() {
        assertEquals("Back field", PlanNaming.cleaned("  Back field "))
        assertEquals("x".repeat(40), PlanNaming.cleaned("x".repeat(40)))
        assertNull(PlanNaming.cleaned("x".repeat(41)))
        assertNull(PlanNaming.cleaned("   "))
        assertNull(PlanNaming.cleaned(""))
    }
}
