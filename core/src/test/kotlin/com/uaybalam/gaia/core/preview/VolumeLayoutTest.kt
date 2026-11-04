package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.TestFixtures
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.VolumeConfig
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.rules.PlacementRules
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Garden volume's layout: the slab inside the volume at every turn, hits and drags back to the plan, the viewpoints. */
class VolumeLayoutTest {
    private val plan = TestFixtures.mockupPlan
    private val catalog = TestFixtures.catalog
    private val volume = VolumeSize.DEFAULT
    private val azimuths = (0 until 360 step 15).map(Int::toDouble)
    private val viewpoints = listOf(0.0, 90.0, 180.0, 270.0)

    private fun inside(p: Vec3, slackM: Double = 1e-9) {
        assertTrue("x ${p.x}", abs(p.x) <= volume.width / 2 + slackM)
        assertTrue("y ${p.y}", abs(p.y) <= volume.height / 2 + slackM)
        assertTrue("z ${p.z}", abs(p.z) <= volume.depth / 2 + slackM)
    }

    private fun slabCorners(view: VolumeDiorama): List<Vec3> {
        val b = view.slab.box
        val ground = listOf(Vec2(b.minX, b.minZ), Vec2(b.maxX, b.minZ), Vec2(b.maxX, b.maxZ), Vec2(b.minX, b.maxZ))
        return ground.flatMap { site ->
            listOf(0.0, -view.slab.depthM).map { y -> view.transform.siteToView(Vec3(site.x, y, site.z)) }
        }
    }

    @Test
    fun `the slab and every item stay inside the volume at every turn`() {
        for (azimuth in azimuths) {
            val view = VolumeLayout.view(plan, catalog, azimuth)
            slabCorners(view).forEach(::inside)
            for (item in plan.items) {
                val type = catalog[item.typeId] ?: continue
                for (corner in item.footprint(type).corners()) {
                    inside(view.transform.planToView(corner, PreviewConfig.SOIL_TOP_M + type.heightM))
                }
            }
        }
    }

    @Test
    fun `the slab fills the floor's diagonal and is level`() {
        val view = VolumeLayout.view(plan, catalog, 52.0)
        val slab = view.slab.box
        assertEquals(VolumeConfig.FILL * volume.width, hypot(slab.width, slab.depth) * view.scale, 1e-9)
        val corners = slabCorners(view)
        val tops = corners.filterIndexed { i, _ -> i % 2 == 0 }.map { it.y }
        tops.forEach { assertEquals(VolumeLayout.slabTopY(), it, 1e-9) }
        // Its thickness is SLAB_THICK_M in the room, whatever the scale.
        assertEquals(VolumeConfig.SLAB_THICK_M, view.slab.depthM * view.scale, 1e-9)
        // Its underside clears the floor by the gap.
        corners.filterIndexed { i, _ -> i % 2 == 1 }.forEach { assertEquals(-volume.height / 2 + VolumeConfig.FLOOR_GAP_M, it.y, 1e-9) }
    }

    @Test
    fun `the slab reaches past the fit box by its margin`() {
        val box = PreviewFit.box(plan, catalog, SiteFrame.psi0(plan.plot))
        val slab = VolumeLayout.slabBox(box)
        val margin = maxOf(VolumeConfig.SLAB_MARGIN_MIN_M, VolumeConfig.SLAB_MARGIN_FACTOR * maxOf(box.width, box.depth))
        assertEquals(box.width + 2 * margin, slab.width, 1e-9)
        assertEquals(box.depth + 2 * margin, slab.depth, 1e-9)
        assertEquals(box.center.x, slab.center.x, 1e-9)
    }

    @Test
    fun `a tall item on a small plan sets the scale by height`() {
        val tree = PlacedItem("i_tree", "fruittree", 0.0, 0.0, 0.0)
        val small = TestFixtures.plan().copy(items = listOf(tree))
        val view = VolumeLayout.view(small, catalog, 52.0)
        val height = catalog["fruittree"]!!.heightM
        val top = view.transform.planToView(Vec2(0.0, 0.0), PreviewConfig.SOIL_TOP_M + height)
        assertTrue("top ${top.y}", top.y <= volume.height / 2 - VolumeConfig.TOP_BAND_M + 1e-9)
        inside(top)
    }

    @Test
    fun `a hit maps back to the plan point under it`() {
        for (azimuth in azimuths) {
            val t = VolumeLayout.view(plan, catalog, azimuth).transform
            for (point in listOf(Vec2(0.0, 0.0), Vec2(5.5, -3.25), Vec2(-8.0, 12.0))) {
                val back = t.viewToPlan(t.planToView(point, 0.0))
                assertEquals(point.x, back.x, 1e-9)
                assertEquals(point.z, back.z, 1e-9)
            }
        }
    }

    @Test
    fun `a drag across the floor moves the item that far over the plan`() {
        for (azimuth in azimuths) {
            val t = VolumeLayout.view(plan, catalog, azimuth).transform
            for (viewer in viewpoints) {
                val step = Vec3(0.012, 0.0, -0.007)
                val delta = VolumeLayout.dragToPlan(step, t, viewer)
                assertEquals(hypot(step.x, step.z) / t.scale, delta.length(), 1e-9)
                // The plan point under the item moves as the hand does on the floor.
                val from = Vec2(1.0, 2.0)
                val moved = t.planToView(from + delta, 0.0) - t.planToView(from, 0.0)
                assertEquals(step.x, moved.x, 1e-9)
                assertEquals(step.z, moved.z, 1e-9)
            }
        }
    }

    @Test
    fun `lowering the hand brings the item toward the viewer`() {
        val t = VolumeLayout.view(plan, catalog, 30.0).transform
        for (viewer in viewpoints) {
            val delta = VolumeLayout.dragToPlan(Vec3(0.0, 0.01, 0.0), t, viewer)
            val moved = t.planToView(delta, 0.0) - t.planToView(Vec2.ZERO, 0.0)
            val toward = VolumeLayout.viewerDirection(viewer)
            assertEquals(0.01 * VolumeConfig.DRAG_Y_TO_DEPTH, moved.x * toward.x + moved.z * toward.z, 1e-9)
        }
    }

    @Test
    fun `the compass points north from each side`() {
        val t = VolumeLayout.view(plan, catalog, 0.0).transform
        // At azimuth 0 site −Z runs into the volume from its front.
        val north = Vec2(0.0, -1.0)
        assertEquals(0.0, VolumeLayout.compassDeg(north, t, 0.0), 1e-9)
        // From the right side, the volume's back is on the viewer's right.
        assertEquals(90.0, VolumeLayout.compassDeg(north, t, 90.0), 1e-9)
        assertEquals(180.0, abs(VolumeLayout.compassDeg(north, t, 180.0)), 1e-9)
        assertEquals(-90.0, VolumeLayout.compassDeg(north, t, 270.0), 1e-9)
        // Turning the plan turns the compass with it, the same way as the window's: a larger azimuth puts north to the right.
        val turned = VolumeLayout.view(plan, catalog, PreviewConfig.TURN_STEP_DEG).transform
        assertEquals(PreviewConfig.TURN_STEP_DEG, VolumeLayout.compassDeg(north, turned, 0.0), 1e-9)
        val windowCompass = PreviewCamera.compassDeg(north, PreviewCamera.basis(PreviewConfig.TURN_STEP_DEG, PreviewConfig.DEFAULT_ELEV_DEG))
        assertTrue(windowCompass > 0.0)
    }

    @Test
    fun `the nudge pad's forward is the viewer's`() {
        val t = VolumeLayout.view(plan, catalog, 52.0).transform
        // From the front it matches the window's preview at the same azimuth.
        assertEquals(PreviewCamera.forwardHeadingDeg(52.0, t.psi0Deg), VolumeLayout.forwardHeadingDeg(t, 0.0), 1e-9)
        // From the back it's the opposite way.
        val front = VolumeLayout.forwardHeadingDeg(t, 0.0)
        val back = VolumeLayout.forwardHeadingDeg(t, 180.0)
        assertEquals(180.0, abs(com.uaybalam.gaia.core.geom.Angles.normalize(back - front)), 1e-9)
    }

    @Test
    fun `the toolbar faces the viewer from inside the volume`() {
        for (viewer in viewpoints) {
            val pose = VolumeLayout.toolbarPose(viewer)
            inside(pose.position)
            val toward = VolumeLayout.viewerDirection(viewer)
            assertEquals(volume.depth / 2 - VolumeConfig.TOOLBAR_INSET_M, pose.position.x * toward.x + pose.position.z * toward.z, 1e-9)
            assertEquals(com.uaybalam.gaia.core.geom.Angles.normalize(viewer), pose.yawDeg, 1e-9)
            assertEquals(-volume.height / 2 + VolumeConfig.TOOLBAR_Y_M, pose.position.y, 1e-9)
        }
    }

    @Test
    fun `the toolbar stays clear of the slab at every turn`() {
        val reach = volume.depth / 2 - VolumeConfig.TOOLBAR_INSET_M
        for (azimuth in azimuths) {
            val view = VolumeLayout.view(plan, catalog, azimuth)
            slabCorners(view).forEach { assertTrue(hypot(it.x, it.z) < reach) }
        }
    }

    private fun slabScene(plan: Plan) =
        PreviewSceneBuilder.build(
            PreviewSceneInput(
                plan = plan,
                catalog = catalog,
                rules = PlacementRules.evaluate(plan, catalog),
                selectedUid = null,
                candidate = null,
                trianglesOf = { 500 },
                solidLawn = true,
                ground = VolumeLayout.view(plan, catalog, 52.0).slab,
            ),
        )

    @Test
    fun `the slab's top is the lawn and its sides join the soil`() {
        val window = PreviewSceneBuilder.build(
            PreviewSceneInput(plan, catalog, PlacementRules.evaluate(plan, catalog), null, null, { 500 }, solidLawn = true),
        )
        val slab = slabScene(plan)
        assertEquals(2, slab.lawn.triangleCount)
        // The soil bed's prism, then four sides and the underside.
        assertEquals(window.soil.triangleCount + 10, slab.soil.triangleCount)
        for (i in 0 until slab.lawn.vertexCount) {
            assertEquals(0f, slab.lawn.positions[i * 3 + 1])
            assertEquals(1f, slab.lawn.normals[i * 3 + 1])
        }
        // The soil bed, rows, edging, labels and items are the window's.
        assertEquals(window.edging.size, slab.edging.size)
        assertEquals(window.edgingMesh.triangleCount, slab.edgingMesh.triangleCount)
        assertEquals(window.rows, slab.rows)
        assertEquals(window.labels, slab.labels)
        assertEquals(window.items, slab.items)
    }

    @Test
    fun `every slab face winds toward its normal`() {
        val soil = slabScene(plan).soil
        val prism = PreviewSceneBuilder.build(
            PreviewSceneInput(plan, catalog, PlacementRules.evaluate(plan, catalog), null, null, { 500 }, solidLawn = true),
        ).soil.triangleCount
        for (t in prism until soil.triangleCount) {
            val v = (0 until 3).map { soil.indices[t * 3 + it] }
            fun p(i: Int) = Vec3(soil.positions[i * 3].toDouble(), soil.positions[i * 3 + 1].toDouble(), soil.positions[i * 3 + 2].toDouble())
            val wound = (p(v[1]) - p(v[0])) cross (p(v[2]) - p(v[0]))
            val n = Vec3(soil.normals[v[0] * 3].toDouble(), soil.normals[v[0] * 3 + 1].toDouble(), soil.normals[v[0] * 3 + 2].toDouble())
            assertTrue("triangle $t", (wound dot n) > 0.0)
        }
    }

    @Test
    fun `the slab's collider covers its corners`() {
        val view = VolumeLayout.view(plan, catalog, 52.0)
        val bounds = slabScene(plan).lawnBounds
        val b = view.slab.box
        for (site in listOf(Vec2(b.minX, b.minZ), Vec2(b.maxX, b.minZ), Vec2(b.maxX, b.maxZ), Vec2(b.minX, b.maxZ))) {
            val corner = SiteFrame.toPlan(site, view.transform.psi0Deg)
            assertTrue(corner.x >= bounds.minX - 1e-9 && corner.x <= bounds.maxX + 1e-9)
            assertTrue(corner.z >= bounds.minZ - 1e-9 && corner.z <= bounds.maxZ + 1e-9)
        }
    }

    @Test
    fun `the viewer's right is across their view`() {
        for (viewer in viewpoints) {
            val toward = VolumeLayout.viewerDirection(viewer)
            val right = VolumeLayout.viewerRight(viewer)
            assertEquals(0.0, toward dot right, 1e-12)
            // Facing into the volume (−toward) with Y up, right is forward × up.
            val expected = (toward * -1.0) cross Vec3.UP
            assertEquals(expected.x, right.x, 1e-12)
            assertEquals(expected.z, right.z, 1e-12)
        }
    }

    @Test
    fun `the compass's pinch puts north straight ahead of the viewer`() {
        for (viewer in viewpoints) {
            for (north in listOf(Vec2(0.0, -1.0), Vec2(0.6, 0.8), Vec2(-1.0, 0.0))) {
                val azimuth = VolumeLayout.northAheadAzimuth(north, viewer)
                val t = VolumeLayout.view(plan, catalog, azimuth).transform
                assertEquals(0.0, VolumeLayout.compassDeg(north, t, viewer), 1e-9)
            }
        }
    }
}
