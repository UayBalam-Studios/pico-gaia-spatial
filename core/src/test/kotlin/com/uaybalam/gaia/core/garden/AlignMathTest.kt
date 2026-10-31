package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class AlignMathTest {
    private fun assertVec(expected: Vec2, actual: Vec2, delta: Double = CENTI) {
        assertEquals(expected.x, actual.x, delta)
        assertEquals(expected.z, actual.z, delta)
    }

    @Test
    fun twoPointSameLength() {
        val fit = AlignMath.solveTwoPoint(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(2.0, 3.0), Vec2(2.0, 13.0))
        assertEquals(90.0, fit.transform.psiDeg, CENTI)
        assertEquals(2.0, fit.transform.tx, CENTI)
        assertEquals(3.0, fit.transform.tz, CENTI)
        assertEquals(0.0, fit.residualM, CENTI)
        assertVec(Vec2(1.0, 8.0), AlignMath.toStage(fit.transform, Vec2(5.0, 1.0)))
    }

    @Test
    fun twoPointMismatchSplitsEvenly() {
        val fit = AlignMath.solveTwoPoint(Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(2.0, 3.0), Vec2(2.0, 13.2))
        assertEquals(90.0, fit.transform.psiDeg, CENTI)
        assertEquals(2.0, fit.transform.tx, CENTI)
        assertEquals(3.1, fit.transform.tz, CENTI)
        assertEquals(0.2, fit.residualM, CENTI)
    }

    @Test
    fun twoPointAtAnAngle() {
        val fit = AlignMath.solveTwoPoint(Vec2(-5.0, -5.0), Vec2(5.0, -5.0), Vec2(0.0, 0.0), Vec2(7.0711, 7.0711))
        assertEquals(45.0, fit.transform.psiDeg, CENTI)
        assertEquals(0.0, fit.transform.tx, MILLI)
        assertEquals(7.0711, fit.transform.tz, MILLI)
        assertEquals(0.0, fit.residualM, MILLI)
    }

    @Test
    fun oneAnchorA() {
        val transform =
            AlignMath.solveOneAnchor(MarkerId.A, Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(2.0, 3.0), Vec2(0.0, 1.0))
        assertEquals(90.0, transform.psiDeg, CENTI)
        assertEquals(2.0, transform.tx, CENTI)
        assertEquals(3.0, transform.tz, CENTI)
    }

    @Test
    fun oneAnchorB() {
        val transform =
            AlignMath.solveOneAnchor(MarkerId.B, Vec2(0.0, 0.0), Vec2(10.0, 0.0), Vec2(2.0, 13.0), Vec2(0.0, 1.0))
        assertEquals(90.0, transform.psiDeg, CENTI)
        assertEquals(2.0, transform.tx, CENTI)
        assertEquals(3.0, transform.tz, CENTI)
    }

    @Test
    fun stageHeadingBecomesPlanHeading() {
        val heading = AlignMath.headingOf(0.0, -1.0)
        assertEquals(270.0, heading, CENTI)
        assertEquals(180.0, AlignMath.toPlanHeading(heading, 90.0), CENTI)
    }

    @Test
    fun headingsAndYawsConvertBothWays() {
        val random = Random(SEED)
        repeat(SAMPLES) {
            val psi = random.nextDouble() * 720 - 360
            val plan = random.nextDouble() * 360
            val back = AlignMath.toPlanHeading(AlignMath.toStageHeading(plan, psi), psi)
            assertEquals(plan, back, EXACT)
        }
    }

    @Test
    fun toPlanUndoesToStage() {
        val random = Random(SEED)
        repeat(SAMPLES) {
            val transform =
                AlignTransform(random.nextDouble() * 360, random.nextDouble() * 200 - 100, random.nextDouble() * 200 - 100)
            val p = Vec2(random.nextDouble() * 200 - 100, random.nextDouble() * 200 - 100)
            assertVec(p, AlignMath.toPlan(transform, AlignMath.toStage(transform, p)), EXACT)
        }
    }

    private companion object {
        const val CENTI = 0.005
        const val MILLI = 0.0005
        const val EXACT = 1e-9
        const val SEED = 1337L
        const val SAMPLES = 20
    }
}
