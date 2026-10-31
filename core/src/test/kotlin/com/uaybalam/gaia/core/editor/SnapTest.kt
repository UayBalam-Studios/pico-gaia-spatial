package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.units.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Test

class SnapTest {
    @Test
    fun `snaps half away from zero`() {
        assertEquals(1.25, Snap.snap(1.26, 0.25), EPS)
        assertEquals(-0.25, Snap.snap(-0.13, 0.25), EPS)
        assertEquals(0.25, Snap.snap(0.125, 0.25), EPS)
        assertEquals(2.1336, Snap.snap(2.0, 0.3048), EPS)
    }

    @Test
    fun `snaps along the site frame's axes`() {
        val snapped = Snap.point(Vec2(9.2953, 9.1489), SnapSettings(true, 0.25), psi0Deg = -29.66)
        assertEquals(9.2271, snapped.x, REFERENCE_EPS)
        assertEquals(9.1302, snapped.z, REFERENCE_EPS)
    }

    @Test
    fun `without a site frame it snaps along the plan axes`() {
        assertEquals(Vec2(1.25, -0.25), Snap.point(Vec2(1.26, -0.13), SnapSettings(true, 0.25)))
    }

    @Test
    fun `with snapping off positions round to a centimeter`() {
        assertEquals(Vec2(1.26, -0.13), Snap.point(Vec2(1.2649, -0.1251), SnapSettings(false, 0.25)))
    }

    @Test
    fun `the default step follows the units`() {
        assertEquals(0.25, SnapSettings.defaultFor(UnitSystem.METRIC).stepM, EPS)
        assertEquals(0.3048, SnapSettings.defaultFor(UnitSystem.IMPERIAL).stepM, EPS)
    }

    @Test
    fun `grid lines never get closer than a quarter meter`() {
        assertEquals(0.25, Snap.lineStep(0.10), EPS)
        assertEquals(0.3048, Snap.lineStep(0.3048), EPS)
    }

    private companion object {
        const val EPS = 1e-9
        const val REFERENCE_EPS = 2e-4
    }
}
