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
import com.uaybalam.gaia.config.FadeMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * One entity per item at life size (SP-03, SP-04): `PH_<id>` boxes until Phase 5. A root holds the collider and sits at the
 * item's base and yaw; under it are the model and, once needed, the outline that `FADE_MODE = OUTLINES` shows, so a faded
 * item can still be pinched. Meshes and materials are shared per type, and a mesh builds off the main thread the first time
 * its type appears. The SDK releases a resource with its last user, so these caches are persistent until [dispose]. Main
 * thread.
 */
class ItemAssembler(
    private val root: Entity,
    private val materials: MaterialSet,
    private val plans: PlanSession,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private class ItemEntity(val root: Entity, val model: Entity, val type: CatalogItem) {
        var outline: Entity? = null
        var opacity: OpacityControllerComponent? = null
        var faded = false
    }

    private val entities = LinkedHashMap<String, ItemEntity>()
    private val uids = HashMap<Entity, String>()
    private val meshes = HashMap<String, MeshResource>()
    private val outlineMeshes = HashMap<String, MeshResource>()
    private val shapes = HashMap<String, ShapeResource>()
    private val building = HashSet<String>()
    private val physics by lazy { PhysicsMaterialResource().also { it.toGlobal() } }

    private var items = emptyList<PlacedItem>()
    private var catalog: Catalog? = null
    private var dragUid: String? = null
    private var dragAt: Vec2? = null
    private var faded = emptySet<String>()
    private var rules = RulesResult.EMPTY
    private var collidersOn = true

    /** Runs once each time every item has its entity. */
    var onBuilt: (() -> Unit)? = null

    /** The triangles the items draw. */
    val triangles: Int get() = entities.size * BOX_TRIANGLES

    fun uidOf(entity: Entity): String? = uids[entity]

    /** Makes the entities match the plan. While a drag runs, that item shows at [dragAt] without touching the plan. */
    fun sync(items: List<PlacedItem>, catalog: Catalog?, dragUid: String?, dragAt: Vec2?, faded: Set<String>, rules: RulesResult) {
        this.items = items
        this.catalog = catalog
        this.dragUid = dragUid
        this.dragAt = dragAt
        this.faded = faded
        this.rules = rules
        rebuild()
    }

    /** During alignment steps a pinch has to reach the real ground, so items take no hits (FR-06, SP-06). */
    fun setCollidersOn(on: Boolean) {
        if (collidersOn == on) return
        collidersOn = on
        entities.values.forEach(::applyCollider)
    }

    private fun applyCollider(entity: ItemEntity) {
        if (collidersOn) {
            entity.root.components.set(CollisionComponent(listOf(shapeFor(entity.type)), physics))
        } else {
            entity.root.components.remove(CollisionComponent::class.java)
        }
    }

    private fun rebuild() {
        val catalog = catalog ?: return
        val live = items.mapTo(HashSet()) { it.uid }
        entities.keys.filter { it !in live }.forEach(::remove)
        var missing = false
        for (item in items) {
            val type = catalog[item.typeId] ?: continue
            val entity = entities[item.uid] ?: create(item, type)
            if (entity == null) {
                missing = true
                continue
            }
            place(entity, item)
            applyFade(entity, item.uid in faded)
        }
        if (!missing) onBuilt?.invoke()
    }

    private fun place(entity: ItemEntity, item: PlacedItem) {
        val at = if (item.uid == dragUid) dragAt ?: item.position else item.position
        val base = rules.baseM(item)
        entity.root.setPosition(at.x, base, at.z)
        entity.root.setYaw(item.yawDeg)
        entity.outline?.setPosition(0.0, -base, 0.0)
    }

    private fun create(item: PlacedItem, type: CatalogItem): ItemEntity? {
        val mesh = meshFor(type) ?: return null
        val model = Entity().apply { components.set(ModelComponent(mesh, materials.item(type))) }
        val itemRoot =
            Entity().apply {
                if (collidersOn) components.set(CollisionComponent(listOf(shapeFor(type)), physics))
                components.set(InteractableComponent())
                if (PlatformConfig.ITEM_HOVER) components.set(HoverEffectComponent())
                addChild(model)
            }
        root.addChild(itemRoot)
        val entity = ItemEntity(itemRoot, model, type)
        entities[item.uid] = entity
        uids[itemRoot] = item.uid
        plans.placedAtMs.remove(item.uid)?.let { placedAt ->
            GaiaLog.evt("item_entity_ready", "uid" to item.uid, "ms" to clock.elapsedMs() - placedAt)
        }
        return entity
    }

    private fun remove(uid: String) {
        val entity = entities.remove(uid) ?: return
        uids.remove(entity.root)
        entity.root.destroy()
    }

    private fun meshFor(type: CatalogItem): MeshResource? {
        meshes[type.id]?.let { return it }
        if (building.add(type.id)) {
            scope.launch {
                meshes[type.id] =
                    MeshFactory.offMain {
                        val data = BoxMeshBuilder.build(type.footprintW, type.heightM, type.footprintD, centerY = type.heightM / 2)
                        MeshFactory.resource(MeshFactory.model(data), "PH_${type.id}").also { it.toGlobal() }
                    }
                building.remove(type.id)
                rebuild()
            }
        }
        return null
    }

    /** At least [GardenConfig.MIN_COLLIDER_M] per side, standing on the ground (SP-12). */
    private fun shapeFor(type: CatalogItem): ShapeResource =
        shapes.getOrPut(type.id) {
            val height = max(type.heightM, GardenConfig.MIN_COLLIDER_M)
            ShapeResource.createBox(
                Vector3(
                    max(type.footprintW, GardenConfig.MIN_COLLIDER_M).toFloat(),
                    height.toFloat(),
                    max(type.footprintD, GardenConfig.MIN_COLLIDER_M).toFloat(),
                ),
            ).offsetByTranslation(Vector3(0f, (height / 2).toFloat(), 0f)).also { it.toGlobal() }
        }

    private fun applyFade(entity: ItemEntity, on: Boolean) {
        if (entity.faded == on) return
        entity.faded = on
        when (PlatformConfig.FADE_MODE) {
            FadeMode.OPACITY -> {
                val component =
                    entity.opacity ?: OpacityControllerComponent(1f).also {
                        entity.root.components.set(it)
                        entity.opacity = it
                    }
                component.opacity = if (on) OverlayConfig.FADE_OPACITY else 1f
            }
            FadeMode.OUTLINES -> {
                entity.model.enabled = !on
                if (on) outlineOf(entity)
                entity.outline?.enabled = on
            }
        }
    }

    private fun outlineOf(entity: ItemEntity) {
        if (entity.outline != null) return
        val type = entity.type
        val mesh =
            outlineMeshes.getOrPut(type.id) {
                val footprint = Obb(Vec2.ZERO, type.footprintW / 2, type.footprintD / 2, 0.0)
                val data = OverlayMeshBuilder.outline(footprint, OverlayConfig.OUTLINE_WIDTH_M, OverlayConfig.OUTLINE_LIFT_M)
                MeshFactory.resource(MeshFactory.model(data), "item_fade_outline").also { it.toGlobal() }
            }
        val outline = Entity().apply { components.set(ModelComponent(mesh, materials.fadedOutline)) }
        entity.root.addChild(outline)
        entity.outline = outline
    }

    fun dispose() {
        entities.keys.toList().forEach(::remove)
        meshes.values.forEach { it.close() }
        meshes.clear()
        outlineMeshes.values.forEach { it.close() }
        outlineMeshes.clear()
        shapes.values.forEach { it.close() }
        shapes.clear()
        physics.close()
    }

    private companion object {
        const val BOX_TRIANGLES = 12
    }
}
