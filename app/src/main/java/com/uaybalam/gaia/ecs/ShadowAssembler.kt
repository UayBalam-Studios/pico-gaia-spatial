package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.uaybalam.gaia.core.config.ShadowConfig
import com.uaybalam.gaia.core.garden.ShadowCaster
import com.uaybalam.gaia.core.garden.ShadowMath
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Shadows on the real ground (FR-28), each kind as one dark mesh just above the ground, built off the main thread. Contact
 * shadows are every footprint grown a little, rebuilt when the items change. Sun shadows are rebuilt when the items or the sun
 * change, waiting a moment when only the sun moved, so a slider doesn't rebuild on every step. Main thread.
 */
class ShadowAssembler(
    parent: Entity,
    private val materials: MaterialSet,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val contact = Entity().also { parent.addChild(it) }
    private val sun = Entity().also { parent.addChild(it) }
    private var contactMesh: MeshResource? = null
    private var sunMesh: MeshResource? = null
    private var contactJob: Job? = null
    private var sunJob: Job? = null

    fun updateContact(footprints: List<Obb>) {
        contactJob?.cancel()
        if (footprints.isEmpty()) {
            contact.enabled = false
            return
        }
        contactJob =
            scope.launch {
                val built =
                    MeshFactory.offMain {
                        val grown = footprints.map { it.grown(ShadowConfig.CONTACT_GROW_M) }
                        val data = OverlayMeshBuilder.footprints(grown, ShadowConfig.CONTACT_LIFT_M)
                        MeshFactory.resource(MeshFactory.model(data), "contact_shadows")
                    }
                show(contact, built, materials.contactShadow)
                contactMesh?.close()
                contactMesh = built
            }
    }

    /** [dir] is the direction to the sun in the plan frame (dP, FR-27), or null when sun shadows don't show. */
    fun updateSun(casters: List<ShadowCaster>, dir: Vec3?, debounce: Boolean) {
        sunJob?.cancel()
        materials.setContactAlpha(if (dir != null) ShadowConfig.CONTACT_ALPHA_WITH_SUN else ShadowConfig.CONTACT_ALPHA)
        if (dir == null || casters.isEmpty()) {
            sun.enabled = false
            return
        }
        sunJob =
            scope.launch {
                if (debounce) delay(ShadowConfig.REBUILD_DEBOUNCE_MS)
                val started = clock.elapsedMs()
                val built =
                    MeshFactory.offMain {
                        val data = OverlayMeshBuilder.convex(casters.map { ShadowMath.polygon(it, dir) }, ShadowConfig.LIFT_M)
                        MeshFactory.resource(MeshFactory.model(data), "sun_shadows")
                    }
                show(sun, built, materials.sunShadow)
                sunMesh?.close()
                sunMesh = built
                GaiaLog.evt("shadows_built", "items" to casters.size, "ms" to clock.elapsedMs() - started)
            }
    }

    private fun show(entity: Entity, mesh: MeshResource, material: Material) {
        val current = entity.components[ModelComponent::class.java]
        if (current == null) entity.components.set(ModelComponent(mesh, material)) else current.mesh = mesh
        entity.enabled = true
    }

    fun dispose() {
        contactJob?.cancel()
        sunJob?.cancel()
        contactMesh?.close()
        contactMesh = null
        sunMesh?.close()
        sunMesh = null
    }
}
