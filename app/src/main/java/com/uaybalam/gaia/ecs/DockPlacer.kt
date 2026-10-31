package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.garden.DockFollow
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
