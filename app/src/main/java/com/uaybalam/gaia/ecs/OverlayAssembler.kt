package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.SiteMarker
import com.uaybalam.gaia.domain.GardenSession
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The plan's overlays in this phase (SP-04, SP-05), in plan coordinates: the site markers, and the selected item's ring and
 * outline with their pulses. A [FrameDriver] ticker; pulses only change an opacity, so they allocate nothing. The meshes
 * move between entities, so they're persistent until [dispose]. Main thread.
 */
class OverlayAssembler(
    private val root: Entity,
    private val materials: MaterialSet,
    private val session: GardenSession,
    private val scope: CoroutineScope,
) : FrameDriver.Ticker {
    private val markerEntities = HashMap<MarkerId, Entity>()
    private val markerIds = HashMap<Entity, MarkerId>()
    private var discMesh: MeshResource? = null
    private var poleMesh: MeshResource? = null
    private var markers = emptyList<SiteMarker>()
    private var markerShape: ShapeResource? = null
    private var markerPhysics: PhysicsMaterialResource? = null
    private var collidersOn = true

    private val ring = Entity().also { it.enabled = false; root.addChild(it) }
    private val outline = Entity().also { it.enabled = false; root.addChild(it) }
    private val ringOpacity = OpacityControllerComponent(1f).also { ring.components.set(it) }
    private val outlineOpacity = OpacityControllerComponent(1f).also { outline.components.set(it) }
    private val ringMeshes = HashMap<String, MeshResource>()
    private val outlineMeshes = HashMap<String, MeshResource>()
    private var shownType: String? = null
    private var moving = false

    fun markerOf(entity: Entity): MarkerId? = markerIds[entity]

    /** Shows the plan's markers (SP-05): a cyan disc and pole with a collider as tall as the pole (SP-12). */
    fun setMarkers(markers: List<SiteMarker>) {
        this.markers = markers
        val disc = discMesh
        val pole = poleMesh
        if (disc == null || pole == null) {
            if (markers.isNotEmpty()) buildMarkerMeshes()
            return
        }
        val live = markers.mapTo(HashSet()) { it.id }
        markerEntities.keys.filter { it !in live }.forEach { id ->
            markerEntities.remove(id)?.let {
                markerIds.remove(it)
                it.destroy()
            }
        }
        for (marker in markers) {
            val entity = markerEntities[marker.id] ?: createMarker(marker.id, disc, pole)
            entity.setPosition(marker.x, 0.0, marker.z)
        }
    }

    /** During alignment steps a pinch has to reach the real ground, not a possibly misplaced marker (FR-06, SP-06). */
    fun setCollidersOn(on: Boolean) {
        if (collidersOn == on) return
        collidersOn = on
        markerEntities.values.forEach(::applyCollider)
    }

    private fun applyCollider(entity: Entity) {
        if (collidersOn) {
            entity.components.set(CollisionComponent(listOf(markerCollider()), markerMaterial()))
        } else {
            entity.components.remove(CollisionComponent::class.java)
        }
    }

    private fun markerCollider(): ShapeResource =
        markerShape ?: ShapeResource.createBox(
            Vector3(
                OverlayConfig.POST_COLLIDER_M.toFloat(),
                OverlayConfig.MARKER_POLE_H_M.toFloat(),
                OverlayConfig.POST_COLLIDER_M.toFloat(),
            ),
        ).offsetByTranslation(Vector3(0f, (OverlayConfig.MARKER_POLE_H_M / 2).toFloat(), 0f)).also {
            it.toGlobal()
            markerShape = it
        }

    private fun markerMaterial(): PhysicsMaterialResource =
        markerPhysics ?: PhysicsMaterialResource().also {
            it.toGlobal()
            markerPhysics = it
        }

    private fun buildMarkerMeshes() {
        scope.launch {
            val disc =
                MeshFactory.offMain {
                    val data =
                        OverlayMeshBuilder.disc(
                            0.0,
                            0.0,
                            OverlayConfig.MARKER_DISC_M,
                            OverlayConfig.MARKER_DISC_SEGMENTS,
                            OverlayConfig.MARKER_LIFT_M,
                        )
                    MeshFactory.resource(MeshFactory.model(data), "marker_disc").also { it.toGlobal() }
                }
            val pole =
                MeshFactory.offMain {
                    val data =
                        BoxMeshBuilder.build(
                            OverlayConfig.MARKER_POLE_W_M,
                            OverlayConfig.MARKER_POLE_H_M,
                            OverlayConfig.MARKER_POLE_W_M,
                            centerY = OverlayConfig.MARKER_POLE_H_M / 2,
                        )
                    MeshFactory.resource(MeshFactory.model(data), "marker_pole").also { it.toGlobal() }
                }
            discMesh = disc
            poleMesh = pole
            setMarkers(markers)
        }
    }

    private fun createMarker(id: MarkerId, disc: MeshResource, pole: MeshResource): Entity {
        val entity =
            Entity().apply {
                components.set(ModelComponent(pole, materials.marker))
                if (collidersOn) components.set(CollisionComponent(listOf(markerCollider()), markerMaterial()))
                components.set(InteractableComponent())
                if (PlatformConfig.ITEM_HOVER) components.set(HoverEffectComponent())
                addChild(Entity().apply { components.set(ModelComponent(disc, materials.marker)) })
            }
        root.addChild(entity)
        markerEntities[id] = entity
        markerIds[entity] = id
        return entity
    }

    /** Shows the ring and outline at [at] for the selected item, or hides them (SP-04). */
    fun setSelection(type: CatalogItem?, at: Vec2?, yawDeg: Double, moving: Boolean) {
        this.moving = moving
        if (type == null || at == null) {
            ring.enabled = false
            outline.enabled = false
            shownType = null
            outlineOpacity.opacity = 1f
            return
        }
        ring.setPosition(at.x, 0.0, at.z)
        outline.setPosition(at.x, 0.0, at.z)
        outline.setYaw(yawDeg)
        if (!moving) outlineOpacity.opacity = 1f
        if (shownType == type.id) return
        shownType = type.id
        val ringMesh = ringMeshes[type.id]
        val outlineMesh = outlineMeshes[type.id]
        if (ringMesh != null && outlineMesh != null) {
            show(ringMesh, outlineMesh)
        } else {
            scope.launch { buildSelectionMeshes(type) }
        }
    }

    private suspend fun buildSelectionMeshes(type: CatalogItem) {
        val outer = max(type.footprintW, type.footprintD) * OverlayConfig.RING_RADIUS_SCALE + OverlayConfig.RING_RADIUS_PAD_M
        val ringMesh =
            ringMeshes[type.id] ?: MeshFactory.offMain {
                val data =
                    OverlayMeshBuilder.ring(
                        0.0,
                        0.0,
                        outer,
                        outer * OverlayConfig.RING_INNER_RATIO,
                        OverlayConfig.RING_SEGMENTS,
                        OverlayConfig.RING_LIFT_M,
                    )
                MeshFactory.resource(MeshFactory.model(data), "selection_ring").also { it.toGlobal() }
            }.also { ringMeshes[type.id] = it }
        val outlineMesh =
            outlineMeshes[type.id] ?: MeshFactory.offMain {
                val footprint = Obb(Vec2.ZERO, type.footprintW / 2, type.footprintD / 2, 0.0)
                val data = OverlayMeshBuilder.outline(footprint, OverlayConfig.OUTLINE_WIDTH_M, OverlayConfig.OUTLINE_LIFT_M)
                MeshFactory.resource(MeshFactory.model(data), "selection_outline").also { it.toGlobal() }
            }.also { outlineMeshes[type.id] = it }
        if (shownType == type.id) show(ringMesh, outlineMesh)
    }

    private fun show(ringMesh: MeshResource, outlineMesh: MeshResource) {
        setMesh(ring, ringMesh, materials.selectionRing)
        setMesh(outline, outlineMesh, materials.outline)
        ring.enabled = true
        outline.enabled = true
    }

    private fun setMesh(entity: Entity, mesh: MeshResource, material: com.pico.spatial.core.ecs.resource.Material) {
        val current = entity.components[ModelComponent::class.java]
        if (current == null) entity.components.set(ModelComponent(mesh, material)) else current.mesh = mesh
    }

    /** The ring breathes slowly and a MOVING outline pulses at 1 Hz; both hold still with Reduce motion (SP-04). */
    override fun tick(nowMs: Long) {
        if (!ring.enabled) return
        if (session.reduceMotion) {
            ringOpacity.opacity = 1f
            outlineOpacity.opacity = 1f
            return
        }
        val seconds = nowMs / MS_PER_S
        ringOpacity.opacity =
            (OverlayConfig.RING_PULSE_MEAN + OverlayConfig.RING_PULSE_SWING * sin(OverlayConfig.RING_PULSE_RAD_S * seconds)).toFloat()
        if (moving) {
            val phase = 0.5 + 0.5 * sin(2 * PI * OverlayConfig.MOVING_PULSE_HZ * seconds)
            outlineOpacity.opacity = (OverlayConfig.MOVING_PULSE_MIN + (1 - OverlayConfig.MOVING_PULSE_MIN) * phase).toFloat()
        }
    }

    fun dispose() {
        discMesh?.close()
        poleMesh?.close()
        markerShape?.close()
        markerPhysics?.close()
        ringMeshes.values.forEach { it.close() }
        outlineMeshes.values.forEach { it.close() }
    }

    private companion object {
        const val MS_PER_S = 1000.0
    }
}
