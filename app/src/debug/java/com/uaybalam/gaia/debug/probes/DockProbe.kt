package com.uaybalam.gaia.debug.probes

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.log.GaiaLog

/**
 * Phase 1's dock probe (task 6): a 0.10 m reference bar as a 3D entity just below the dock, to compare with the bar of
 * 0.10 × `DOCK_DP_PER_M` dp inside it. `probe_dock dp_per_m` reports the dp the panel really got per meter and the SDK's
 * `PhysicalLengthConverter` rule, the documented dp-to-meter rule. Main thread.
 */
class DockProbe(private val session: GardenSession) {
    private var scene: GardenAssembler? = null
    private var bar: Entity? = null
    private val resources = mutableListOf<Resource>()

    fun attach(scene: GardenAssembler) {
        this.scene = scene
    }

    fun detach() {
        bar?.destroy()
        bar = null
        resources.forEach { runCatching { it.close() } }
        resources.clear()
        scene = null
    }

    fun run() {
        val garden = scene
        if (garden != null && bar == null) {
            val entity =
                ProbeShapes.box(
                    BAR_W_M,
                    BAR_H_M,
                    BAR_D_M,
                    MaterialSet.unlit(Color4(1f, 1f, 1f, 1f)),
                    0.0,
                    -(DockConfig.H_M / 2 + BAR_GAP_M),
                    0.0,
                    "PH_probe_dock_bar",
                    resources,
                )
            garden.dockEntity.addChild(entity)
            bar = entity
        }
        GaiaLog.evt(
            "probe_dock",
            "dp_per_m" to session.dockPanelWidthDp / DockConfig.W_M,
            "rule_dp_per_m" to session.stageDpPerM,
            "panel_dp" to session.dockPanelWidthDp,
            "config" to PlatformConfig.DOCK_DP_PER_M,
        )
    }

    private companion object {
        const val BAR_W_M = 0.10
        const val BAR_H_M = 0.01
        const val BAR_D_M = 0.005
        const val BAR_GAP_M = 0.03
    }
}
