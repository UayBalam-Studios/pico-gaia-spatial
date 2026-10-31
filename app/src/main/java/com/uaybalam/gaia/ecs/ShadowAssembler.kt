package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.uaybalam.gaia.core.config.ShadowConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Contact shadows (FR-28): every footprint grown a little, as one dark mesh just above the ground, built off the main thread
 * and rebuilt when the items change. Sun shadows arrive in Phase 5. Main thread.
 */
class ShadowAssembler(
    parent: Entity,
    private val materials: MaterialSet,
    private val scope: CoroutineScope,
) {
    private val entity = Entity().also { parent.addChild(it) }
    private var mesh: MeshResource? = null
    private var job: Job? = null

    fun update(footprints: List<Obb>) {
        job?.cancel()
        if (footprints.isEmpty()) {
            entity.enabled = false
            return
        }
        job =
            scope.launch {
                val built =
                    MeshFactory.offMain {
                        val grown = footprints.map { it.grown(ShadowConfig.CONTACT_GROW_M) }
                        val data = OverlayMeshBuilder.footprints(grown, ShadowConfig.CONTACT_LIFT_M)
                        MeshFactory.resource(MeshFactory.model(data), "contact_shadows")
                    }
                val current = entity.components[ModelComponent::class.java]
                if (current == null) {
                    entity.components.set(ModelComponent(built, materials.contactShadow))
                } else {
                    current.mesh = built
                }
                entity.enabled = true
                mesh?.close()
                mesh = built
            }
    }

    fun dispose() {
        job?.cancel()
        mesh?.close()
        mesh = null
    }
}
