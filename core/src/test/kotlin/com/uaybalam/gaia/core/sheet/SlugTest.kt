package com.uaybalam.gaia.core.sheet

import org.junit.Assert.assertEquals
import org.junit.Test

/** FR-36's slug rule. */
class SlugTest {
    @Test
    fun `names become file-safe slugs`() {
        assertEquals("my-homestead", Slug.of("My homestead"))
        assertEquals("huerto-2026", Slug.of("¡Huerto 2026!"))
        assertEquals("plan", Slug.of(""))
        assertEquals("plan", Slug.of("¡¿!"))
        assertEquals(40, Slug.of("a".repeat(60)).length)
    }

    @Test
    fun `a file name carries the slug and the time`() {
        assertEquals("gaia-my-homestead-20261102-0915.png", Slug.fileName("My homestead", "20261102-0915", "png"))
    }
}
