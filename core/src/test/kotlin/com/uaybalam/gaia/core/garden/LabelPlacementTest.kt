package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class LabelPlacementTest {
    @Test
    fun `a label floats above a short item`() {
        val p = LabelPlacement.item(Vec2(1.0, 2.0), 0.42, 1.9, 1.1, Vec2.ZERO)
        assertEquals(1.0, p.x, EPS)
        assertEquals(0.72, p.y, EPS)
        assertEquals(2.0, p.z, EPS)
    }

    @Test
    fun `a label is capped above an item just under the limit`() {
        assertEquals(2.40, LabelPlacement.item(Vec2.ZERO, 2.10, 1.0, 1.0, Vec2(5.0, 0.0)).y, EPS)
    }

    @Test
    fun `a tall item's label moves to the side facing the user`() {
        val p = LabelPlacement.item(Vec2.ZERO, 2.85, 3.0, 4.0, Vec2(10.0, 0.0))
        assertEquals(2.60, p.x, EPS)
        assertEquals(2.40, p.y, EPS)
        assertEquals(0.0, p.z, EPS)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
