package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class GroundModelTest {
    private fun rect(x: Double, z: Double, w: Double, d: Double, y: Double, floor: Boolean = true) =
        GroundPlane(
            listOf(Vec2(x - w / 2, z - d / 2), Vec2(x + w / 2, z - d / 2), Vec2(x + w / 2, z + d / 2), Vec2(x - w / 2, z + d / 2)),
            y,
            semanticFloor = floor,
            facesUp = true,
        )

    @Test
    fun theCheckStepsAroundItsBaseNotTheOrigin() {
        val base = -1.82
        assertEquals(base + 0.02, GroundModel.raised(base, base), 1e-9)
        assertEquals(base - 0.02, GroundModel.lowered(base, base), 1e-9)
        // Half a meter from the base is the limit, as it is from 0.
        var offset = base
        repeat(30) { offset = GroundModel.lowered(offset, base) }
        assertEquals(base - 0.50, offset, 1e-9)
    }

    @Test
    fun aHeadNotAPlausibleHeightAboveTheFloorMovesItUnderTheHead() {
        // The headset (2026-11-24): the head 0.22 m below the origin.
        assertEquals(-1.82, GroundModel.fromHead(-0.22, 0.0)!!, 1e-9)
        assertEquals(-0.80, GroundModel.fromHead(0.80, 0.0)!!, 1e-9)
        assertEquals(1.0, GroundModel.fromHead(2.6, 0.0)!!, 1e-9)
        // Standing, sitting, and a tall user: the floor stays.
        assertEquals(null, GroundModel.fromHead(1.65, 0.0))
        assertEquals(null, GroundModel.fromHead(1.15, 0.0))
        assertEquals(null, GroundModel.fromHead(2.0, 0.0))
        // Measured from the floor it's checked against.
        assertEquals(null, GroundModel.fromHead(-0.22, -1.82))
    }

    @Test
    fun threeStepsUpIsSixCentimeters() {
        var offset = 0.0
        repeat(3) { offset = GroundModel.raised(offset) }
        assertEquals(0.06, offset, 0.0)
    }

    @Test
    fun twentyFiveStepsReachTheLimitExactly() {
        var offset = 0.0
        repeat(25) { offset = GroundModel.raised(offset) }
        assertEquals(0.50, offset, 0.0)
    }

    @Test
    fun theLimitsHold() {
        var offset = 0.50
        offset = GroundModel.raised(offset)
        assertEquals(0.50, offset, 0.0)
        offset = -0.50
        offset = GroundModel.lowered(offset)
        assertEquals(-0.50, offset, 0.0)
    }

    @Test
    fun upAndDownReturnToZero() {
        assertEquals(0.0, GroundModel.lowered(GroundModel.raised(0.0)), 0.0)
    }

    @Test
    fun aPointInsideAFloorTakesItsHeight() {
        assertEquals(0.12, GroundModel.autoDy(Vec2(0.0, 0.0), listOf(rect(0.0, 0.0, 2.0, 2.0, 0.12)), 0.0), EPS)
    }

    @Test
    fun aPointNearAFloorTakesItsHeight() {
        assertEquals(0.12, GroundModel.autoDy(Vec2(3.0, 0.0), listOf(rect(0.0, 0.0, 2.0, 2.0, 0.12)), 0.0), EPS)
    }

    @Test
    fun aPointFarFromEveryFloorStaysOnTheGround() {
        assertEquals(0.0, GroundModel.autoDy(Vec2(5.0, 0.0), listOf(rect(0.0, 0.0, 2.0, 2.0, 0.12)), 0.0), EPS)
    }

    @Test
    fun theLargestContainingFloorWins() {
        val planes = listOf(rect(0.0, 0.0, 1.0, 1.0, 0.05), rect(0.0, 0.0, 4.0, 4.0, 0.10))
        assertEquals(0.10, GroundModel.autoDy(Vec2.ZERO, planes, 0.0), EPS)
    }

    @Test
    fun theNearestFloorWinsOutsideThemAll() {
        val planes = listOf(rect(0.0, 0.0, 1.0, 1.0, 0.05), rect(5.0, 0.0, 1.0, 1.0, 0.10))
        assertEquals(0.10, GroundModel.autoDy(Vec2(3.0, 0.0), planes, 0.0), EPS)
    }

    @Test
    fun aHighTabletopIsntAFloor() {
        val table = rect(0.0, 0.0, 2.0, 2.0, 0.40, floor = false)
        assertEquals(0.0, GroundModel.autoDy(Vec2.ZERO, listOf(table), 0.0), EPS)
    }

    @Test
    fun aLowUpwardPlaneIsAFloor() {
        val low = rect(0.0, 0.0, 2.0, 2.0, 0.20, floor = false)
        assertEquals(0.20, GroundModel.autoDy(Vec2.ZERO, listOf(low), 0.0), EPS)
    }

    @Test
    fun heightsAreRelativeToTheGround() {
        assertEquals(0.02, GroundModel.autoDy(Vec2.ZERO, listOf(rect(0.0, 0.0, 2.0, 2.0, 0.12)), 0.10), EPS)
    }

    @Test
    fun flatModeHasNoPlanes() {
        assertEquals(0.0, GroundModel.autoDy(Vec2.ZERO, emptyList(), 0.0), 0.0)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
