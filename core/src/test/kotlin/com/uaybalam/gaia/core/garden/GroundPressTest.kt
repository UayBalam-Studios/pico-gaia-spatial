package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GroundPressTest {
    @Test
    fun `a ray keeps the controller's rule from the headset`() {
        assertTrue(GroundPress.isTap(PressInput.RAY, 99, 7.6))
        assertFalse(GroundPress.isTap(PressInput.RAY, 733, 10.2))
        assertTrue(GroundPress.isTap(PressInput.RAY, 200, 2.0))
    }

    @Test
    fun `a hand's pinch is judged by its time alone`() {
        // The headset's gaze pinches (2026-11-24): 89–111 ms, with a device pose that read 94–98° and 0.41–0.56 m apart. Taps.
        assertTrue(GroundPress.isTap(PressInput.GAZE, 100, 98.49))
        assertTrue(GroundPress.isTap(PressInput.GAZE, 89, 93.67))
        // Slower than a trigger: 900 ms is still a pinch, and a held one isn't.
        assertTrue(GroundPress.isTap(PressInput.GAZE, 900, 0.0))
        assertFalse(GroundPress.isTap(PressInput.GAZE, GardenConfig.HAND_TAP_MAX_MS + 1, 0.0))
        // The item drag that followed: 6.9 s.
        assertFalse(GroundPress.isTap(PressInput.GAZE, 6901, 73.45))
        assertTrue(GroundPress.isTap(PressInput.DIRECT, 300, 40.0))
        assertFalse(GroundPress.isTap(PressInput.DIRECT, -1, 0.0))
    }

    @Test
    fun `presses are tracked per pointer`() {
        val presses = PressTracker<String>()
        presses.down(1, "ground", Vec3(0.0, 0.0, -3.0), PressInput.GAZE, "GazePinch", 1000, null, Vec3(0.2, 1.1, -0.3))
        presses.down(2, "bed", Vec3(1.0, 0.4, -2.0), PressInput.GAZE, "GazePinch", 1050, null, Vec3(-0.2, 1.1, -0.3))
        assertEquals(2, presses.pressed)
        val right = presses.up(1, 1300, null, Vec3(0.21, 1.1, -0.31))!!
        assertEquals("ground", right.target)
        assertEquals(300L, right.durationMs)
        assertEquals(0.0141, right.travelM, 1e-3)
        assertTrue(right.tap)
        val left = presses.up(2, 2100, null, Vec3(-0.2, 1.1, -0.1))!!
        assertEquals("bed", left.target)
        assertEquals(0.20, left.travelM, 1e-9)
        assertFalse("the left hand held its pinch for 1.05 s", left.tap)
        assertNull(presses.up(2, 1600, null, null))
    }

    @Test
    fun `a ray's release reports how far it turned, and the press keeps its spot`() {
        val presses = PressTracker<String>()
        presses.down(7, "ground", Vec3(0.03, 0.0, -1.99), PressInput.RAY, "RayBasedPinch", 0, Quat.aboutY(0.0), null)
        val up = presses.up(7, 120, Quat.aboutY(Math.toRadians(4.0)), null)!!
        assertEquals(4.0, up.turnDeg, 1e-6)
        assertEquals(-1.99, up.hit.z, 1e-9)
        assertTrue(up.tap)
    }

    @Test
    fun `without poses a press counts as steady`() {
        val presses = PressTracker<String>()
        presses.down(3, "ground", Vec3(0.0, 0.0, -2.0), PressInput.RAY, "Pointer", 0, null, null)
        val up = presses.up(3, 80, null, null)!!
        assertEquals(0.0, up.turnDeg, 0.0)
        assertEquals(0.0, up.travelM, 0.0)
        assertTrue(up.tap)
    }

    @Test
    fun `a press held on an item is offered once as a long press, and then isn't a tap`() {
        val presses = PressTracker<String>()
        presses.down(1, "bed", Vec3(1.0, 0.4, -2.0), PressInput.GAZE, "GazePinch", 1000, null, null)
        assertNull("not yet", presses.takeLongPress(1600, GardenConfig.LONG_PRESS_MS) { it == "bed" })
        val long = presses.takeLongPress(1700, GardenConfig.LONG_PRESS_MS) { it == "bed" }!!
        assertEquals("bed", long.target)
        assertEquals(700L, long.heldMs)
        assertNull("offered once", presses.takeLongPress(1800, GardenConfig.LONG_PRESS_MS) { it == "bed" })
        presses.consume(long.pointer)
        val up = presses.up(1, 1750, null, null)!!
        assertTrue(up.consumed)
        assertFalse("its release opened nothing else", up.tap)
    }

    @Test
    fun `a long press offered but not taken still taps when it's short enough`() {
        val presses = PressTracker<String>()
        presses.down(1, "bed", Vec3(1.0, 0.4, -2.0), PressInput.GAZE, "GazePinch", 0, null, null)
        assertEquals("bed", presses.takeLongPress(800, GardenConfig.LONG_PRESS_MS) { true }!!.target)
        assertTrue(presses.up(1, 900, null, null)!!.tap)
    }

    @Test
    fun `only accepted targets are long presses, the oldest first`() {
        val presses = PressTracker<String>()
        presses.down(1, "ground", Vec3(0.0, 0.0, -2.0), PressInput.RAY, "RayBasedPinch", 0, null, null)
        presses.down(2, "bed", Vec3(1.0, 0.4, -2.0), PressInput.DIRECT, "DirectPinch", 100, null, null)
        presses.down(3, "coop", Vec3(2.0, 0.4, -2.0), PressInput.DIRECT, "DirectPinch", 50, null, null)
        val first = presses.takeLongPress(1000, GardenConfig.LONG_PRESS_MS) { it != "ground" }!!
        assertEquals("coop", first.target)
        assertEquals("bed", presses.takeLongPress(1000, GardenConfig.LONG_PRESS_MS) { it != "ground" }!!.target)
        assertNull(presses.takeLongPress(1000, GardenConfig.LONG_PRESS_MS) { it != "ground" })
    }

    @Test
    fun `a twist takes every press held`() {
        val presses = PressTracker<String>()
        presses.down(1, "bed", Vec3(1.0, 0.4, -2.0), PressInput.GAZE, "GazePinch", 0, null, null)
        presses.down(2, "bed", Vec3(1.0, 0.4, -2.0), PressInput.GAZE, "GazePinch", 40, null, null)
        presses.consumeAll()
        assertFalse(presses.up(1, 300, null, null)!!.tap)
        assertFalse(presses.up(2, 300, null, null)!!.tap)
        assertNull(presses.takeLongPress(2000, GardenConfig.LONG_PRESS_MS) { true })
    }

    @Test
    fun `the same press reported twice is one tap`() {
        val dedupe = TapDedupe()
        assertTrue(dedupe.accept("ground", Vec2(1.0, -3.0), 1000))
        // The system's tap for the same press, a moment later and a few centimeters off.
        assertFalse(dedupe.accept("ground", Vec2(1.05, -3.02), 1100))
        // A tap far from it, even right away, is another one.
        assertTrue(dedupe.accept("ground", Vec2(4.0, -3.0), 1150))
        // And the same spot again after the window.
        assertTrue(dedupe.accept("ground", Vec2(4.0, -3.0), 1150 + GardenConfig.TAP_DEDUPE_MS + 1))
    }

    @Test
    fun `taps on things are told apart by what they hit`() {
        val dedupe = TapDedupe()
        assertTrue(dedupe.accept("item:bed", null, 0))
        assertFalse(dedupe.accept("item:bed", null, 200))
        assertTrue(dedupe.accept("item:coop", null, 250))
        assertTrue(dedupe.accept("ground", Vec2(0.0, 0.0), 260))
        dedupe.reset()
        assertTrue(dedupe.accept("ground", Vec2(0.0, 0.0), 270))
    }

    @Test
    fun `a pinch's wobble doesn't move the item`() {
        val slop = DragSlop(0.02)
        assertFalse(slop.add(0.005, 0.0, 0.0))
        assertFalse(slop.add(0.0, 0.0, -0.008))
        // 2.0 cm right and 0.8 cm back: past the slop. The crossing event is dropped too, so nothing jumps.
        assertFalse(slop.add(0.015, 0.0, 0.0))
        assertTrue(slop.passed)
        assertTrue(slop.add(0.001, 0.0, 0.0))
        slop.reset()
        assertFalse(slop.passed)
        assertFalse(slop.add(0.01, 0.0, 0.0))
    }

    @Test
    fun `a release lands where the drag was a moment before`() {
        val rewind = ReleaseRewind()
        assertNull(rewind.at(0))
        // Ten events 11 ms apart (about 90 Hz), from 1000 to 1099 ms.
        for (i in 0..9) rewind.record(1000L + i * 11, i * 0.1, 0.0)
        // Released at 1100: 80 ms earlier is 1020, and the newest position by then is the one at 1011.
        assertEquals(0.1, rewind.at(1100, 80)!!.x, 1e-9)
        // Released at 1135: back to 1055, the sixth event.
        assertEquals(0.5, rewind.at(1135, 80)!!.x, 1e-9)
        // A release long after the last event lands on the last one.
        assertEquals(0.9, rewind.at(5000, 80)!!.x, 1e-9)
    }

    @Test
    fun `a drag shorter than the rewind lands on its oldest kept position`() {
        val rewind = ReleaseRewind(capacity = 4)
        for (i in 0..5) rewind.record(1000L + i * 10, i.toDouble(), 0.0)
        // Only i = 2..5 are kept, all newer than 1050 - 80.
        assertEquals(2.0, rewind.at(1050, 80)!!.x, 1e-9)
        rewind.reset()
        assertNull(rewind.at(1050))
    }
}
