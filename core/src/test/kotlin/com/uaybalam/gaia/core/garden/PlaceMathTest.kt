package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DragMode
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.editor.SnapSettings
import com.uaybalam.gaia.core.geom.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaceMathTest {
    private val snap = SnapSettings(true, 0.25)

    private fun here(x: Double, z: Double, heading: Double, w: Double, d: Double) =
        PlaceMath.placeHere(UserPose(Vec2(x, z), heading), w, d, snap)

    @Test
    fun `a bed placed here keeps a meter from the user's feet`() {
        val facingMinusZ = here(0.0, 5.0, 270.0, 1.9, 1.1)
        assertEquals(0.0, facingMinusZ.yawDeg, EPS)
        assertEquals(0.0, facingMinusZ.x, EPS)
        assertEquals(3.5, facingMinusZ.z, EPS)
        val facingPlusX = here(0.0, 0.0, 0.0, 1.9, 1.1)
        assertEquals(90.0, facingPlusX.yawDeg, EPS)
        assertEquals(1.5, facingPlusX.x, EPS)
        assertEquals(0.0, facingPlusX.z, EPS)
    }

    @Test
    fun `a fruit tree placed here clears its bigger footprint`() {
        val tree = here(0.0, 5.0, 270.0, 3.0, 3.0)
        assertEquals(0.0, tree.x, EPS)
        assertEquals(2.5, tree.z, EPS)
    }

    @Test
    fun `a pinched item faces the user`() {
        val user = UserPose(Vec2.ZERO, 0.0)
        val p = Snap.point(Vec2(3.1, 0.1), snap)
        assertEquals(Vec2(3.0, 0.0), p)
        assertEquals(90.0, PlaceMath.faceUser(p, user), EPS)
        assertEquals(135.0, PlaceMath.faceUser(Vec2(2.0, 2.0), user), EPS)
    }

    @Test
    fun `the emulator check's bed faces the user`() {
        assertEquals(30.0, PlaceMath.faceUser(Vec2(2.0, -2.0), UserPose(Vec2(0.0, 1.0), 270.0)), EPS)
    }

    @Test
    fun `yaws round in the site frame`() {
        val user = UserPose(Vec2(-2.0, 3.0), 0.0)
        assertEquals(30.34, PlaceMath.faceUser(Vec2.ZERO, user, psi0Deg = -29.66), EPS)
    }

    @Test
    fun `very close to the user, an item follows their heading`() {
        val user = UserPose(Vec2.ZERO, 270.0)
        assertEquals(0.0, PlaceMath.faceUser(Vec2(0.1, 0.1), user), EPS)
    }

    @Test
    fun `bring here keeps the item's yaw in its reach`() {
        val p = PlaceMath.bringHere(UserPose(Vec2(0.0, 5.0), 270.0), 1.9, 1.1, 90.0, snap)
        // At yaw 90 the long side runs along the heading, so h is 0.95.
        assertEquals(0.0, p.x, EPS)
        assertEquals(3.0, p.z, EPS)
    }

    @Test
    fun `drags count as reported or scale with distance`() {
        assertEquals(1.0, PlaceMath.dragGain(3.0, DragMode.AS_REPORTED), EPS)
        assertEquals(5.0, PlaceMath.dragGain(3.0, DragMode.HAND_SCALED), EPS)
        assertEquals(1.0, PlaceMath.dragGain(0.3, DragMode.HAND_SCALED), EPS)
        assertEquals(8.0, PlaceMath.dragGain(30.0, DragMode.HAND_SCALED), EPS)
    }

    @Test
    fun `a pinch drags slowly, as the system reports`() {
        // The tester's corn 3.1 m away moved 5.17 times the hand with distance scaling, too quick and extreme (2026-11-24).
        assertEquals(1.0, PlaceMath.inputGain(PressInput.GAZE, 3.1), EPS)
        assertEquals(1.0, PlaceMath.inputGain(PressInput.GAZE, 12.0), EPS)
        assertEquals(0.5, PlaceMath.inputGain(PressInput.GAZE, 3.1, DragMode.AS_REPORTED, 0.5), EPS)
        // DBG `hand_drag scaled` brings the distance scaling back.
        assertEquals(3.1 / 0.6, PlaceMath.inputGain(PressInput.GAZE, 3.1, DragMode.HAND_SCALED, 1.0), EPS)
    }

    @Test
    fun `a ray and a direct pinch keep their gain`() {
        assertEquals(1.0, PlaceMath.inputGain(PressInput.RAY, 3.1), EPS)
        assertEquals(1.0, PlaceMath.inputGain(PressInput.DIRECT, 0.4), EPS)
        // The hand's settings never reach a ray.
        assertEquals(1.0, PlaceMath.inputGain(PressInput.RAY, 3.1, DragMode.HAND_SCALED, 0.5), EPS)
    }

    private companion object {
        const val EPS = 1e-9
    }
}
