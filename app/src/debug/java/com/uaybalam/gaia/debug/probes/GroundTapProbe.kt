package com.uaybalam.gaia.debug.probes

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.GardenGestures
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.ecs.TapSample
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.hypot

/**
 * Phase 1's ground pinch probe (task 7): eight numbered discs on the ground. A ground hit logs
 * `probe_tap disc dist err hit_x hit_z`: the nearest disc's number (1–8), its distance from the Stage origin, the
 * distance from the hit to its center, and where the hit landed. DBG `probe_tap_marker n` sends a synthetic hit at disc
 * n through the same path. Main thread.
 */
class GroundTapProbe(private val session: GardenSession, private val gestures: GardenGestures) {
    private val entities = mutableListOf<Entity>()
    private val resources = mutableListOf<Resource>()

    /** Adds the discs under the garden's root. */
    fun attach(scene: GardenAssembler) {
        detach()
        val y = session.state.value.groundOffsetM + LIFT_M
        val disc = ProbeShapes.mesh(OverlayMeshBuilder.disc(0.0, 0.0, DISC_RADIUS_M, DISC_SEGMENTS, 0.0), "PH_probe_disc")
        resources += disc
        val quad = ProbeShapes.mesh(ProbeShapes.groundQuad(LABEL_M, LABEL_M), "PH_probe_disc_label")
        resources += quad
        val material = MaterialSet.unlit(Color4(CYAN_R, CYAN_G, CYAN_B, 1f))
        DISCS.forEachIndexed { index, p ->
            val entity = ProbeShapes.entity(disc, material, p.x, y, p.z)
            val number =
                ProbeShapes.entity(
                    quad,
                    ProbeShapes.textMaterial("${index + 1}", LABEL_PX, LABEL_PX, 0f, resources),
                    0.0,
                    LABEL_LIFT_M,
                    0.0,
                )
            entity.addChild(number)
            scene.guideRoot.addChild(entity)
            entities += entity
        }
    }

    fun detach() {
        entities.forEach { it.destroy() }
        entities.clear()
        resources.forEach { runCatching { it.close() } }
        resources.clear()
    }

    /** DBG `probe_tap_marker n`. */
    fun hitMarker(number: Int) {
        val p = DISCS.getOrNull(number - 1) ?: return
        gestures.onSyntheticHit(p.x, session.state.value.groundOffsetM, p.z)
    }

    fun onTap(sample: TapSample) {
        val hit = sample.stage
        if (hit == null) {
            GaiaLog.evt("probe_tap", "disc" to null, "raw_x" to sample.pxX, "raw_y" to sample.pxY, "raw_z" to sample.pxZ)
            return
        }
        val index = DISCS.indices.minBy { hypot(DISCS[it].x - hit.x, DISCS[it].z - hit.z) }
        val disc = DISCS[index]
        GaiaLog.evt(
            "probe_tap",
            "disc" to index + 1,
            "dist" to ProbeShapes.fixed(hypot(disc.x, disc.z), TAP_DECIMALS),
            "err" to ProbeShapes.fixed(hypot(disc.x - hit.x, disc.z - hit.z), TAP_DECIMALS),
            "hit_x" to ProbeShapes.fixed(hit.x, TAP_DECIMALS),
            "hit_z" to ProbeShapes.fixed(hit.z, TAP_DECIMALS),
            "hit_y" to ProbeShapes.fixed(hit.y, TAP_DECIMALS),
            "raw_x" to sample.pxX,
            "raw_y" to sample.pxY,
            "raw_z" to sample.pxZ,
        )
    }

    private companion object {
        val DISCS =
            listOf(
                Vec2(0.0, -1.0),
                Vec2(0.0, -3.0),
                Vec2(0.0, -6.0),
                Vec2(0.0, -10.0),
                Vec2(2.0, -3.0),
                Vec2(-2.0, -3.0),
                Vec2(3.0, -6.0),
                Vec2(-3.0, -6.0),
            )
        const val DISC_RADIUS_M = 0.15
        const val DISC_SEGMENTS = 24
        const val LIFT_M = 0.003
        const val LABEL_M = 0.20
        const val LABEL_PX = 128
        const val LABEL_LIFT_M = 0.002
        const val TAP_DECIMALS = 3
        const val CYAN_R = 0.180f
        const val CYAN_G = 0.769f
        const val CYAN_B = 0.839f
    }
}
