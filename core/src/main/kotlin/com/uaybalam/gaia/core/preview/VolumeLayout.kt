package com.uaybalam.gaia.core.preview

import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.VolumeConfig
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.SiteFrame
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The Garden volume's size in meters of the room. */
data class VolumeSize(val width: Double, val height: Double, val depth: Double) {
    companion object {
        val DEFAULT = VolumeSize(VolumeConfig.WIDTH_M, VolumeConfig.HEIGHT_M, VolumeConfig.DEPTH_M)
    }
}

/** Where a 2D panel sits in the volume: its center in volume meters and its turn about Y, facing +Z at 0. */
data class VolumePose(val position: Vec3, val yawDeg: Double)

/** The slab under the Garden volume's diorama: its rectangle in the site frame, and its thickness in plan meters. */
data class Slab(val box: FitBox, val depthM: Double) : PreviewGround

/** The Garden volume's diorama: its transform, the slab it stands on, and its scale in volume meters per plan meter. */
class VolumeDiorama(val transform: DioramaTransform, val slab: Slab) {
    val scale: Double get() = transform.scale
}

/**
 * The Garden volume's layout (after Phase 8), pure. The volume's space has its origin at the volume's center, X right, Y up and
 * Z toward its front (the Phase 1-style probe on the emulator). The plan stands level on a slab: the camera's basis at
 * elevation 0 turns it about the vertical by the plan's saved azimuth, and the slab's diagonal fits the floor so every turn
 * stays inside the volume, which clips what crosses its bounds. The viewer's side comes from the platform's viewpoint as a
 * yaw: 0 is the front (+Z), 90 the right (+X).
 */
object VolumeLayout {
    /** The slab's rectangle: the fit box grown by the margin. */
    fun slabBox(box: FitBox): FitBox {
        val margin = max(VolumeConfig.SLAB_MARGIN_MIN_M, VolumeConfig.SLAB_MARGIN_FACTOR * max(box.width, box.depth))
        return FitBox(box.minX - margin, box.maxX + margin, box.minZ - margin, box.maxZ + margin)
    }

    /** The tallest thing on the plan in plan meters: an item's height above the soil, or `MIN_TALL_M`. */
    fun tallestM(plan: Plan, catalog: Catalog?): Double {
        val tallest = plan.items.maxOfOrNull { item -> catalog?.get(item.typeId)?.heightM?.plus(item.dy) ?: 0.0 } ?: 0.0
        return max(tallest + PreviewConfig.SOIL_TOP_M, VolumeConfig.MIN_TALL_M)
    }

    /** Volume meters per plan meter: the slab's diagonal across the floor, and the tallest item under the top band. */
    fun scale(slab: FitBox, tallestM: Double, volume: VolumeSize = VolumeSize.DEFAULT): Double {
        val floor = min(volume.width, volume.depth) * VolumeConfig.FILL / hypot(slab.width, slab.depth)
        val room = volume.height - VolumeConfig.FLOOR_GAP_M - VolumeConfig.SLAB_THICK_M - VolumeConfig.TOP_BAND_M
        return min(floor, room / tallestM)
    }

    /** The diorama for [plan] at [azimuthDeg]: the slab's center at the volume's middle, its top `SLAB_THICK_M` above the gap. */
    fun view(plan: Plan, catalog: Catalog?, azimuthDeg: Double, volume: VolumeSize = VolumeSize.DEFAULT): VolumeDiorama {
        val psi0 = SiteFrame.psi0(plan.plot)
        val slab = slabBox(PreviewFit.box(plan, catalog, psi0))
        val scale = scale(slab, tallestM(plan, catalog), volume)
        val transform =
            DioramaTransform(
                basis = PreviewCamera.basis(azimuthDeg, 0.0),
                target = Vec3(slab.center.x, 0.0, slab.center.z),
                scale = scale,
                rootOffset = Vec3(0.0, slabTopY(volume), 0.0),
                psi0Deg = psi0,
            )
        return VolumeDiorama(transform, Slab(slab, VolumeConfig.SLAB_THICK_M / scale))
    }

    /** The slab's top in volume meters. */
    fun slabTopY(volume: VolumeSize = VolumeSize.DEFAULT): Double = -volume.height / 2 + VolumeConfig.FLOOR_GAP_M + VolumeConfig.SLAB_THICK_M

    /** The unit vector on the floor from the volume's center toward the viewer. */
    fun viewerDirection(viewerYawDeg: Double): Vec3 {
        val yaw = Math.toRadians(viewerYawDeg)
        return Vec3(sin(yaw), 0.0, cos(yaw))
    }

    /** The viewer's right on the floor in volume space: facing into the volume with Y up. */
    fun viewerRight(viewerYawDeg: Double): Vec3 {
        val yaw = Math.toRadians(viewerYawDeg)
        return Vec3(cos(yaw), 0.0, -sin(yaw))
    }

    /** The azimuth that puts [north] (a site-frame direction) straight ahead of the viewer: the compass's pinch. */
    fun northAheadAzimuth(north: Vec2, viewerYawDeg: Double): Double = Angles.normalize(PreviewCamera.northUpAzimuth(north) - viewerYawDeg)

    /** The viewer's forward on the ground, into the volume, as a unit direction in the site frame. */
    fun forwardSite(transform: DioramaTransform, viewerYawDeg: Double): Vec2 {
        val forward = transform.basis.fromView(viewerDirection(viewerYawDeg) * -1.0)
        return Vec2(forward.x, forward.z) * (1.0 / hypot(forward.x, forward.z))
    }

    /** The nudge pad's ↑ (FR-40): the viewer's forward as a plan heading, atan2 of z over x in degrees. */
    fun forwardHeadingDeg(transform: DioramaTransform, viewerYawDeg: Double): Double {
        val plan = SiteFrame.toPlan(forwardSite(transform, viewerYawDeg), transform.psi0Deg)
        return Math.toDegrees(atan2(plan.z, plan.x))
    }

    /**
     * The compass arrow's angle for [north] (a site-frame direction): clockwise from the viewer's forward seen from above, in
     * (−180, 180] like the window's.
     */
    fun compassDeg(north: Vec2, transform: DioramaTransform, viewerYawDeg: Double): Double {
        val forward = forwardSite(transform, viewerYawDeg)
        // Facing f with Y up, the viewer's right is f × up: (−f.z, f.x) on the ground.
        val right = Vec2(-forward.z, forward.x)
        val n = north * (1.0 / north.length())
        return Math.toDegrees(atan2(n.x * right.x + n.z * right.z, n.x * forward.x + n.z * forward.z))
    }

    /** The toolbar: inside the volume on the viewer's side, near the floor, facing the viewer. */
    fun toolbarPose(viewerYawDeg: Double, volume: VolumeSize = VolumeSize.DEFAULT): VolumePose {
        val toward = viewerDirection(viewerYawDeg)
        val reach = min(volume.width, volume.depth) / 2 - VolumeConfig.TOOLBAR_INSET_M
        return VolumePose(Vec3(toward.x * reach, -volume.height / 2 + VolumeConfig.TOOLBAR_Y_M, toward.z * reach), Angles.normalize(viewerYawDeg))
    }

    /**
     * A pinch-drag's step, [dragM] in volume meters (view-local, Y down, as the SDK reports it), as a plan delta: the floor
     * components move it across the ground, and vertical travel moves it toward the viewer (down) or away (up).
     */
    fun dragToPlan(dragM: Vec3, transform: DioramaTransform, viewerYawDeg: Double): Vec2 {
        val toward = viewerDirection(viewerYawDeg)
        val ground = Vec3(dragM.x, 0.0, dragM.z) + toward * (dragM.y * VolumeConfig.DRAG_Y_TO_DEPTH)
        val site = transform.basis.fromView(ground) * (1.0 / transform.scale)
        return SiteFrame.toPlan(Vec2(site.x, site.z), transform.psi0Deg)
    }
}
