package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.GardenMenuConfig
import com.uaybalam.gaia.core.config.QuickMenuConfig
import com.uaybalam.gaia.core.config.StepCardConfig
import com.uaybalam.gaia.core.garden.DockFollow
import com.uaybalam.gaia.core.garden.MenuPose
import com.uaybalam.gaia.domain.GardenSession
import kotlin.math.cos
import kotlin.math.sin

/** Copies [DockFollow]'s pose to the dock's entity when it changes (SP-07, FR-31). A [FrameDriver] ticker. */
class DockPlacer(private val entity: Entity, private val dock: DockFollow) : FrameDriver.Ticker {
    private var lastX = Double.NaN
    private var lastY = Double.NaN
    private var lastZ = Double.NaN
    private var lastYaw = Double.NaN

    override fun tick(nowMs: Long) {
        if (dock.x == lastX && dock.y == lastY && dock.z == lastZ && dock.yawDeg == lastYaw) return
        lastX = dock.x
        lastY = dock.y
        lastZ = dock.z
        lastYaw = dock.yawDeg
        entity.setPosition(dock.x, dock.y, dock.z)
        entity.setYaw(dock.yawDeg, DockConfig.TILT_DEG)
    }
}

/**
 * Keeps the notice panel 1.2 m in front of the head and 0.15 m below eye height while a notice shows (UI-22), the only
 * head-locked content (SP-09), and hides it otherwise. A [FrameDriver] ticker.
 */
class NoticePlacer(private val entity: Entity, private val session: GardenSession) : FrameDriver.Ticker {
    override fun tick(nowMs: Long) {
        val showing = session.state.value.notice != null
        if (entity.enabled != showing) entity.enabled = showing
        val head = session.hmd
        if (!showing || !head.valid) return
        val heading = Math.toRadians(head.headingDeg)
        val dirX = cos(heading)
        val dirZ = sin(heading)
        entity.setPosition(
            head.x + DockConfig.NOTICE_DIST_M * dirX,
            head.y - DockConfig.NOTICE_DROP_M,
            head.z + DockConfig.NOTICE_DIST_M * dirZ,
        )
        // The panel's local +Z, (−sin yaw, cos yaw), points back at the head.
        entity.setYaw(Math.toDegrees(Math.atan2(dirX, -dirZ)))
    }
}

/**
 * Puts an item's quick menu where the long pinch opened it (`QuickMenuPlacement`) while it shows, and hides it otherwise, far below
 * the ground so a hidden panel can't take a pinch. A [FrameDriver] ticker.
 */
class QuickMenuPlacer(private val entity: Entity, private val session: GardenSession) : FrameDriver.Ticker {
    private var placed: MenuPose? = null

    override fun tick(nowMs: Long) {
        val menu = session.shownQuickMenu
        val showing = menu != null
        if (entity.enabled != showing) entity.enabled = showing
        if (menu == null) {
            if (placed != null) {
                placed = null
                entity.setPosition(0.0, QuickMenuConfig.HIDDEN_Y_M, 0.0)
            }
            return
        }
        if (menu.pose == placed) return
        placed = menu.pose
        entity.setPosition(menu.pose.x, menu.pose.y, menu.pose.z)
        entity.setYaw(menu.pose.yawDeg)
    }
}

/**
 * Puts the item picker where its tap opened it (2026-11-27) while it shows, and hides it otherwise, far below the ground like the
 * quick menu. A [FrameDriver] ticker.
 */
class ItemPickerPlacer(private val entity: Entity, private val session: GardenSession) : FrameDriver.Ticker {
    private var placed: MenuPose? = null

    override fun tick(nowMs: Long) {
        val picker = session.shownItemPicker
        val showing = picker != null
        if (entity.enabled != showing) entity.enabled = showing
        if (picker == null) {
            if (placed != null) {
                placed = null
                entity.setPosition(0.0, QuickMenuConfig.HIDDEN_Y_M, 0.0)
            }
            return
        }
        if (picker.pose == placed) return
        placed = picker.pose
        entity.setPosition(picker.pose.x, picker.pose.y, picker.pose.z)
        entity.setYaw(picker.pose.yawDeg)
    }
}

/**
 * Copies the step card's pose (`StepCardFollow`) to its entity while the site is set up (2026-11-27), and hides it far below the
 * ground otherwise. Nothing else hides it meanwhile: the garden's tour waits for the set-up to finish. A [FrameDriver] ticker.
 */
class StepCardPlacer(private val entity: Entity, private val session: GardenSession) : FrameDriver.Ticker {
    private var hidden = true
    private var lastX = Double.NaN
    private var lastY = Double.NaN
    private var lastZ = Double.NaN
    private var lastYaw = Double.NaN

    override fun tick(nowMs: Long) {
        val card = session.stepCard
        val showing = session.settingUp && card.placed
        if (entity.enabled != showing) entity.enabled = showing
        if (!showing) {
            if (!hidden) {
                hidden = true
                lastX = Double.NaN
                entity.setPosition(0.0, StepCardConfig.HIDDEN_Y_M, 0.0)
            }
            return
        }
        hidden = false
        if (card.x == lastX && card.y == lastY && card.z == lastZ && card.yawDeg == lastYaw) return
        lastX = card.x
        lastY = card.y
        lastZ = card.z
        lastYaw = card.yawDeg
        entity.setPosition(card.x, card.y, card.z)
        entity.setYaw(card.yawDeg)
    }
}

/**
 * Puts the garden menu where its long press opened it (2026-11-27) while it's open, and hides it otherwise, far below the ground so
 * a hidden panel can't take a pinch. A [FrameDriver] ticker.
 */
class GardenMenuPlacer(private val entity: Entity, private val session: GardenSession) : FrameDriver.Ticker {
    private var placed: MenuPose? = null

    override fun tick(nowMs: Long) {
        val pose = session.state.value.gardenMenu?.takeIf { session.state.value.stageOpen }
        val showing = pose != null
        if (entity.enabled != showing) entity.enabled = showing
        if (pose == null) {
            if (placed != null) {
                placed = null
                entity.setPosition(0.0, GardenMenuConfig.HIDDEN_Y_M, 0.0)
            }
            return
        }
        if (pose == placed) return
        placed = pose
        entity.setPosition(pose.x, pose.y, pose.z)
        entity.setYaw(pose.yawDeg)
    }
}
