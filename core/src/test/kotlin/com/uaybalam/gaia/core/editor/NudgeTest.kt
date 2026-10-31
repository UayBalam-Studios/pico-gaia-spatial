package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgeTest {
    private val snapOn = SnapSettings(true, 0.25)
    private val snapOff = SnapSettings(false, 0.25)

    private fun assertAt(x: Double, z: Double, p: Vec2) {
        assertEquals(x, p.x, EPS)
        assertEquals(z, p.z, EPS)
    }

    @Test
    fun `facing minus Z, up is minus Z and right is plus X`() {
        assertAt(0.0, -0.25, Nudge.target(Vec2.ZERO, NudgeDir.FORWARD, 270.0, snapOn))
        assertAt(0.25, 0.0, Nudge.target(Vec2.ZERO, NudgeDir.RIGHT, 270.0, snapOn))
        assertAt(0.0, 0.25, Nudge.target(Vec2.ZERO, NudgeDir.BACK, 270.0, snapOn))
        assertAt(-0.25, 0.0, Nudge.target(Vec2.ZERO, NudgeDir.LEFT, 270.0, snapOn))
    }

    @Test
    fun `a tie goes to the X axis`() {
        assertAt(0.25, 0.0, Nudge.target(Vec2.ZERO, NudgeDir.FORWARD, 45.0, snapOn))
    }

    @Test
    fun `with snap off it moves 10 cm along the exact direction`() {
        assertAt(0.07, 0.07, Nudge.target(Vec2.ZERO, NudgeDir.FORWARD, 45.0, snapOff))
    }

    @Test
    fun `it moves from where the item is`() {
        assertAt(3.5, -4.0, Nudge.target(Vec2(3.25, -4.0), NudgeDir.RIGHT, 270.0, snapOn))
    }

    private companion object {
        const val EPS = 1e-9
    }
}
