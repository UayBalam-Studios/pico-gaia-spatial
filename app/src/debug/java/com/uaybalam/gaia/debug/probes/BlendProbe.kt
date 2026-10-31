package com.uaybalam.gaia.debug.probes

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.log.GaiaLog

/**
 * Phase 1's blend probe (task 10), beside the light probe: a 0.6 × 0.6 m black quad at 35% on the ground (the shadow look)
 * and a 0.30 × 0.09 m label quad, white "10.00 m" on a 55% black plate, with `BlendingMode.TRANSPARENT`, the mode the
 * knowledge base documents. The human checks both read as see-through over passthrough, and the label's text shows
 * whether V needs flipping. Main thread.
 */
class BlendProbe(private val session: GardenSession) {
    private var scene: GardenAssembler? = null
    private val entities = mutableListOf<Entity>()
    private val resources = mutableListOf<Resource>()

    fun attach(scene: GardenAssembler) {
        this.scene = scene
    }

    fun detach() {
        remove()
        scene = null
    }

    fun toggle() {
        val garden = scene
        if (garden == null) {
            GaiaLog.evt("probe_blend", "state" to "headless", "ok" to false)
            return
        }
        if (entities.isNotEmpty()) {
            remove()
            GaiaLog.evt("probe_blend", "state" to "off")
            return
        }
        val y = session.state.value.groundOffsetM
        val shadowMesh = ProbeShapes.mesh(ProbeShapes.groundQuad(SHADOW_M, SHADOW_M), "PH_probe_shadow").also { resources += it }
        val shadow =
            ProbeShapes.entity(
                shadowMesh,
                MaterialSet.unlit(Color4(0f, 0f, 0f, SHADOW_ALPHA), transparent = true),
                CENTER_X_M,
                y + SHADOW_LIFT_M,
                CENTER_Z_M,
            )
        val labelMesh = ProbeShapes.mesh(ProbeShapes.uprightQuad(LABEL_W_M, LABEL_H_M), "PH_probe_label").also { resources += it }
        val label =
            ProbeShapes.entity(
                labelMesh,
                ProbeShapes.textMaterial(LABEL_TEXT, LABEL_W_PX, LABEL_H_PX, PLATE_ALPHA, resources),
                CENTER_X_M,
                y + LABEL_UP_M,
                CENTER_Z_M,
            )
        garden.guideRoot.addChild(shadow)
        garden.guideRoot.addChild(label)
        entities += shadow
        entities += label
        GaiaLog.evt("probe_blend", "state" to "on", "blending" to "TRANSPARENT")
    }

    private fun remove() {
        entities.forEach { it.destroy() }
        entities.clear()
        resources.forEach { runCatching { it.close() } }
        resources.clear()
    }

    private companion object {
        const val CENTER_X_M = 0.0
        const val CENTER_Z_M = -2.0
        const val SHADOW_M = 0.6
        const val SHADOW_ALPHA = 0.35f
        const val SHADOW_LIFT_M = 0.004
        const val LABEL_W_M = 0.30
        const val LABEL_H_M = 0.09
        const val LABEL_UP_M = 0.40
        const val LABEL_TEXT = "10.00 m"
        const val LABEL_W_PX = 512
        const val LABEL_H_PX = 154
        const val PLATE_ALPHA = 0.55f
    }
}
