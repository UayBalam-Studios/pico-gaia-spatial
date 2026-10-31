package com.uaybalam.gaia.debug.probes

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.DragSample
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.ecs.setPosition
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.hypot

/**
 * Phase 1's drag probe (task 7): a 0.5 m cube standing at Stage (0, groundY, −3). Logs `probe_drag phase dx dy dz dist`
 * with the cumulative movement in meters, the raw per-event pixels, and the cube's distance from the user, which is what
 * decides `DRAG_MODE`. The cube moves as reported. Main thread.
 */
class DragProbe(private val session: GardenSession) {
    private var cube: Entity? = null
    private val resources = mutableListOf<Resource>()
    private var dragging = false
    private var totalX = 0.0
    private var totalY = 0.0
    private var totalZ = 0.0
    private var cubeX = 0.0
    private var cubeZ = START_Z_M

    fun attach(scene: GardenAssembler) {
        detach()
        val y = session.state.value.groundOffsetM + CUBE_M / 2
        cubeX = 0.0
        cubeZ = START_Z_M
        val entity =
            ProbeShapes.box(
                CUBE_M,
                CUBE_M,
                CUBE_M,
                MaterialSet.unlit(Color4(GRAY, GRAY, GRAY, 1f)),
                cubeX,
                y,
                cubeZ,
                "PH_probe_drag",
                resources,
            )
        ProbeShapes.makeInteractable(entity, CUBE_M, CUBE_M, CUBE_M)
        scene.guideRoot.addChild(entity)
        cube = entity
    }

    fun detach() {
        cube?.destroy()
        cube = null
        resources.forEach { runCatching { it.close() } }
        resources.clear()
    }

    fun onDragStart() {
        dragging = false
        totalX = 0.0
        totalY = 0.0
        totalZ = 0.0
    }

    fun onDrag(sample: DragSample) {
        val entity = cube ?: return
        if (sample.target != entity) return
        if (!dragging) {
            dragging = true
            log("start", sample)
        }
        totalX += sample.dxM
        totalY += sample.dyM
        totalZ += sample.dzM
        cubeX += sample.dxM
        cubeZ += sample.dzM
        entity.setPosition(cubeX, session.state.value.groundOffsetM + CUBE_M / 2, cubeZ)
        log("update", sample)
    }

    fun onDragEnd(cancelled: Boolean) {
        if (!dragging) return
        dragging = false
        log(if (cancelled) "cancel" else "end", null)
    }

    private fun log(phase: String, sample: DragSample?) {
        val head = session.hmd
        val dist = if (head.valid) hypot(cubeX - head.x, cubeZ - head.z) else hypot(cubeX, cubeZ)
        GaiaLog.evt(
            "probe_drag",
            "phase" to phase,
            "dx" to ProbeShapes.fixed(totalX, DRAG_DECIMALS),
            "dy" to ProbeShapes.fixed(totalY, DRAG_DECIMALS),
            "dz" to ProbeShapes.fixed(totalZ, DRAG_DECIMALS),
            "dist" to ProbeShapes.fixed(dist, DRAG_DECIMALS),
            "raw_x" to sample?.pxX,
            "raw_y" to sample?.pxY,
            "raw_z" to sample?.pxZ,
        )
    }

    private companion object {
        const val CUBE_M = 0.5
        const val START_Z_M = -3.0
        const val GRAY = 0.7f
        const val DRAG_DECIMALS = 4
    }
}
