package com.uaybalam.gaia.core.geom

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class QuatTest {
    private fun assertVec(expected: Vec3, actual: Vec3, delta: Double) {
        assertEquals(expected.x, actual.x, delta)
        assertEquals(expected.y, actual.y, delta)
        assertEquals(expected.z, actual.z, delta)
    }

    @Test
    fun yawClockwiseTurnsPlusXTowardPlusZ() {
        assertVec(Vec3(0.0, 0.0, 1.0), Quat.fromYawClockwise(90.0).rotate(Vec3(1.0, 0.0, 0.0)), EXACT)
    }

    @Test
    fun yawClockwiseMatchesTheFootprintAxes() {
        val deg = 30.0
        val radians = Math.toRadians(deg)
        val q = Quat.fromYawClockwise(deg)
        assertVec(Vec3(Math.cos(radians), 0.0, Math.sin(radians)), q.rotate(Vec3(1.0, 0.0, 0.0)), EXACT)
        assertVec(Vec3(-Math.sin(radians), 0.0, Math.cos(radians)), q.rotate(Vec3(0.0, 0.0, 1.0)), EXACT)
    }

    @Test
    fun lookRotationMapsMinusZOntoForward() {
        val random = Random(SEED)
        val forwards = mutableListOf(Vec3(0.0, -1.0, 0.0), Vec3(0.0, 1.0, 0.0))
        repeat(SAMPLES - forwards.size) {
            forwards += Vec3(random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1, random.nextDouble() * 2 - 1).normalized()
        }
        for (forward in forwards) {
            val q = Quat.lookRotation(forward)
            assertVec(forward, q.rotate(Vec3(0.0, 0.0, -1.0)), LOOK)
            assertEquals(1.0, Vec3(q.x, q.y, q.z).length().let { it * it } + q.w * q.w, LOOK)
        }
    }

    @Test
    fun lookRotationKeepsUpUp() {
        val q = Quat.lookRotation(Vec3(1.0, 0.0, 0.0))
        assertVec(Vec3(0.0, 1.0, 0.0), q.rotate(Vec3(0.0, 1.0, 0.0)), LOOK)
    }

    @Test
    fun productAppliesTheRightFactorFirst() {
        val combined = Quat.aboutY(Math.PI / 2) * Quat.aboutX(Math.PI / 2)
        val v = Vec3(0.0, 1.0, 0.0)
        assertVec(Quat.aboutY(Math.PI / 2).rotate(Quat.aboutX(Math.PI / 2).rotate(v)), combined.rotate(v), EXACT)
    }

    private companion object {
        const val EXACT = 1e-9
        const val LOOK = 1e-6
        const val SEED = 1337L
        const val SAMPLES = 20
    }
}
