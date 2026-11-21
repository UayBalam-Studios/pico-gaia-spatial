package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.OpacityControllerComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.config.FadeMode
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.garden.LodState
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.BoxMeshBuilder
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.data.models.ItemModel
import com.uaybalam.gaia.data.models.ModelLibrary
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** What the items show (FR-08, FR-29, FR-33). */
data class ItemsInput(
    val items: List<PlacedItem>,
    val catalog: Catalog?,
    val dragUid: String?,
    val dragAt: Vec2?,
    val faded: Set<String>,
    val rules: RulesResult,
    val autoDy: Map<String, Double>,
    val lod: Map<String, LodState>,
    val library: ModelLibrary?,
    val forcePh: Boolean,
    val missing: Set<String>,
    val lightMode: LightMode,
    /** Items between the user and the dock: no collider, so a controller's ray reaches the dock (`DockOcclusion`). */
    val dockBlockers: Set<String> = emptySet(),
)

/**
 * One entity per item at life size (SP-03, SP-04, FR-29). A root holds the collider and sits at the item's base and yaw. Under
 * it are the generated model, a second mesh for any glass and a third for an imported model's see-through parts (the SDK's
 * MeshModel has one triangle list per mesh), the `PH_` box that LOD or a missing model shows, and the outline that
 * `FADE_MODE = OUTLINES` shows, so a faded item can still be pinched. Meshes, atlases and materials are shared per type, and
 * build off the main thread the first time their type needs them; a model whose mesh or atlas fails shows its `PH_` box. The
 * SDK releases a resource with its last user, so these caches are persistent until [dispose]. [textureSample] decodes
 * atlases at a fraction of their size. Main thread.
 */
class ItemAssembler(
    private val root: Entity,
    private val materials: MaterialSet,
    private val plans: PlanSession,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val textureSample: Int = 1,
) {
    private class ItemEntity(val uid: String, val root: Entity, val type: CatalogItem) {
        var model: Entity? = null
        var glass: Entity? = null
        var transparent: Entity? = null
        var box: Entity? = null
        var outline: Entity? = null
        var opacity: OpacityControllerComponent? = null
        var faded = false
        var hasCollider = false
    }

    private class ModelMeshes(val opaque: MeshResource?, val glass: MeshResource?, val transparent: MeshResource?)

    private val entities = LinkedHashMap<String, ItemEntity>()
    private val uids = HashMap<Entity, String>()
    private val modelMeshes = HashMap<String, ModelMeshes>()
    private val boxMeshes = HashMap<String, MeshResource>()
    private val outlineMeshes = HashMap<String, MeshResource>()
    private val shapes = HashMap<String, ShapeResource>()
    private val building = HashSet<String>()
    private val reportedMissing = HashSet<String>()
    private val failed = HashSet<String>()
    private val textureGate = Semaphore(VisualConfig.MODEL_TEXTURE_PARALLEL)
    private val physics by lazy { PhysicsMaterialResource().also { it.toGlobal() } }

    private var input: ItemsInput? = null
    private var collidersOn = true

    /** Runs once each time every item shows what it should. */
    var onBuilt: (() -> Unit)? = null

    /** The triangles the items draw once their meshes are built, because `garden_ready` comes before the first mesh does. */
    val triangles: Int
        get() {
            val current = input ?: return 0
            val catalog = current.catalog ?: return 0
            return current.items.sumOf { item ->
                val model = catalog[item.typeId]?.let(::modelOf)
                when (current.lod[item.uid] ?: LodState.NEAR) {
                    LodState.NEAR -> if (model != null && !current.forcePh) model.meta.triangles else BOX_TRIANGLES
                    LodState.PH -> BOX_TRIANGLES
                    LodState.HIDDEN -> 0
                }
            }
        }

    fun uidOf(entity: Entity): String? = uids[entity]

    /** The generated model an item of [type] shows, or null for the `PH_` box. */
    fun modelOf(type: CatalogItem): ItemModel? {
        val current = input ?: return null
        return if (type.id in current.missing || type.id in failed) null else current.library?.models?.get(type.id)
    }

    /** Makes the entities match [next]. While a drag runs, that item shows at `dragAt` without touching the plan. */
    fun sync(next: ItemsInput) {
        val previous = input
        input = next
        if (previous != null && (previous.lightMode != next.lightMode || previous.missing != next.missing)) dropLooks()
        if (previous?.dockBlockers != next.dockBlockers) entities.values.forEach(::applyCollider)
        rebuild()
    }

    /** During alignment steps a pinch has to reach the real ground, so items take no hits (FR-06, SP-06). */
    fun setCollidersOn(on: Boolean) {
        if (collidersOn == on) return
        collidersOn = on
        entities.values.forEach(::applyCollider)
    }

    /**
     * Anything pinchable that hides loses its collider too (Phase 4), and that includes an item past the render radius. So does an
     * item between the user and the dock, whose collider would catch a controller's ray meant for the dock's buttons.
     */
    private fun applyCollider(entity: ItemEntity) {
        val blocking = input?.dockBlockers?.contains(entity.uid) == true
        val wanted = collidersOn && lodOf(entity) != LodState.HIDDEN && !blocking
        if (wanted == entity.hasCollider) return
        entity.hasCollider = wanted
        if (wanted) {
            entity.root.components.set(CollisionComponent(listOf(shapeFor(entity.type)), physics))
        } else {
            entity.root.components.remove(CollisionComponent::class.java)
        }
    }

    private fun lodOf(entity: ItemEntity): LodState = input?.lod?.get(entity.uid) ?: LodState.NEAR

    private fun rebuild() {
        val current = input ?: return
        val catalog = current.catalog ?: return
        val live = current.items.mapTo(HashSet()) { it.uid }
        entities.keys.filter { it !in live }.forEach(::remove)
        var ready = true
        for (item in current.items) {
            val type = catalog[item.typeId] ?: continue
            val entity = entities[item.uid] ?: create(item, type)
            place(entity, item)
            if (applyLook(entity)) {
                reportReady(item.uid)
            } else {
                ready = false
            }
        }
        if (ready) onBuilt?.invoke()
    }

    private fun place(entity: ItemEntity, item: PlacedItem) {
        val current = input ?: return
        val at = if (item.uid == current.dragUid) current.dragAt ?: item.position else item.position
        val base = current.rules.baseM(item) + (current.autoDy[item.uid] ?: 0.0)
        entity.root.setPosition(at.x, base, at.z)
        entity.root.setYaw(item.yawDeg)
        entity.outline?.setPosition(0.0, -base, 0.0)
    }

    private fun create(item: PlacedItem, type: CatalogItem): ItemEntity {
        val itemRoot =
            Entity().apply {
                components.set(InteractableComponent())
                if (PlatformConfig.ITEM_HOVER) components.set(HoverEffectComponent())
            }
        root.addChild(itemRoot)
        val entity = ItemEntity(item.uid, itemRoot, type)
        entities[item.uid] = entity
        uids[itemRoot] = item.uid
        applyCollider(entity)
        return entity
    }

    private fun reportReady(uid: String) {
        plans.placedAtMs.remove(uid)?.let { placedAt ->
            GaiaLog.evt("item_entity_ready", "uid" to uid, "ms" to clock.elapsedMs() - placedAt)
        }
    }

    private fun remove(uid: String) {
        val entity = entities.remove(uid) ?: return
        uids.remove(entity.root)
        entity.root.destroy()
    }

    /** Shows what the item's distance, fade and model call for. False while a resource it needs is still building. */
    private fun applyLook(entity: ItemEntity): Boolean {
        val current = input ?: return false
        if (current.library == null) return false
        val model = modelOf(entity.type)
        if (model == null && reportedMissing.add(entity.type.id)) GaiaLog.evt("model_missing", "type" to entity.type.id)
        val lod = lodOf(entity)
        val wantsModel = model != null && !current.forcePh && lod == LodState.NEAR
        val wantsBox = !wantsModel && lod != LodState.HIDDEN
        if (wantsModel && !ensureModel(entity, model!!)) return false
        if (wantsBox && !ensureBox(entity)) return false
        val faded = entity.uid in current.faded
        val outlined = faded && PlatformConfig.FADE_MODE == FadeMode.OUTLINES
        if (outlined) outlineOf(entity)
        entity.model?.enabled = wantsModel && !outlined
        entity.glass?.enabled = wantsModel && !outlined
        entity.transparent?.enabled = wantsModel && !outlined
        entity.box?.enabled = wantsBox && !outlined
        entity.outline?.enabled = outlined
        if (PlatformConfig.FADE_MODE == FadeMode.OPACITY && entity.faded != faded) {
            val component =
                entity.opacity ?: OpacityControllerComponent(1f).also {
                    entity.root.components.set(it)
                    entity.opacity = it
                }
            component.opacity = if (faded) OverlayConfig.FADE_OPACITY else 1f
        }
        entity.faded = faded
        entity.root.enabled = lod != LodState.HIDDEN
        applyCollider(entity)
        return true
    }

    private fun ensureModel(entity: ItemEntity, model: ItemModel): Boolean {
        if (entity.model != null || entity.glass != null || entity.transparent != null) return true
        val mesh = modelMeshesFor(entity.type, model) ?: return false
        val mode = input?.lightMode ?: return false
        // An imported model draws with its own atlases; a generated one with the shared palette (FR-29).
        val texture = model.meta.texture
        val alphaTexture = model.meta.alphaTexture
        if (mesh.transparent != null && alphaTexture == null) {
            fail(model.id, "texture")
            scope.launch { rebuild() }
            return false
        }
        val opaque =
            when {
                mesh.opaque == null -> null
                texture != null -> texturedMaterial(model, texture, transparent = false) ?: return false
                else -> paletteMaterial() ?: return false
            }
        val seeThrough = if (alphaTexture != null && mesh.transparent != null) texturedMaterial(model, alphaTexture, true) ?: return false else null
        mesh.opaque?.let { entity.model = child(entity, it, opaque!!) }
        mesh.glass?.let { entity.glass = child(entity, it, materials.glass(mode)) }
        mesh.transparent?.let { entity.transparent = child(entity, it, seeThrough!!) }
        return true
    }

    private fun ensureBox(entity: ItemEntity): Boolean {
        if (entity.box != null) return true
        val mesh = boxMeshFor(entity.type) ?: return false
        val mode = input?.lightMode ?: return false
        entity.box = child(entity, mesh, materials.item(entity.type, mode))
        return true
    }

    private fun child(entity: ItemEntity, mesh: MeshResource, material: Material): Entity {
        val part = Entity().apply { components.set(ModelComponent(mesh, material)) }
        entity.root.addChild(part)
        return part
    }

    /** The light mode changed, so every part comes back with its new material; only DBG `light_mode` and `models miss` do this. */
    private fun dropLooks() {
        for (entity in entities.values) {
            entity.model?.destroy()
            entity.model = null
            entity.glass?.destroy()
            entity.glass = null
            entity.transparent?.destroy()
            entity.transparent = null
            entity.box?.destroy()
            entity.box = null
        }
    }

    private fun modelMeshesFor(type: CatalogItem, model: ItemModel): ModelMeshes? {
        modelMeshes[type.id]?.let { return it }
        val library = input?.library ?: return null
        if (building.add(type.id)) {
            scope.launch {
                var reason = "gmesh"
                attempt {
                    val parts = withContext(Dispatchers.IO) { library.parts(model.id) } ?: error("${model.id}.gmesh doesn't read")
                    reason = "mesh"
                    MeshFactory.offMain {
                        ModelMeshes(
                            parts.opaque?.let { MeshFactory.resource(MeshFactory.model(it), type.id).also(MeshResource::toGlobal) },
                            parts.glass?.let { MeshFactory.resource(MeshFactory.model(it), "${type.id}_glass").also(MeshResource::toGlobal) },
                            parts.transparent?.let {
                                MeshFactory.resource(MeshFactory.model(it), "${type.id}_alpha").also(MeshResource::toGlobal)
                            },
                        )
                    }
                }.onSuccess { modelMeshes[type.id] = it }.onFailure { fail(type.id, reason) }
                building.remove(type.id)
                rebuild()
            }
        }
        return null
    }

    /**
     * An imported model's material for its atlas [name], once the atlas has decoded and uploaded: a few at a time, decoding at
     * 1/[textureSample] of its size. Null meanwhile; a failure shows the model's `PH_` box.
     */
    private fun texturedMaterial(model: ItemModel, name: String, transparent: Boolean): Material? {
        val current = input ?: return null
        materials.textured(name, current.lightMode, transparent, model.meta.roughness, model.meta.metallic)?.let { return it }
        if (materials.hasModelTexture(name)) return null
        val library = current.library ?: return null
        val key = "texture_$name"
        if (building.add(key)) {
            scope.launch {
                val started = clock.elapsedMs()
                textureGate.withPermit {
                    attempt {
                        val bitmap = withContext(Dispatchers.IO) { library.texture(name, textureSample) } ?: error("$name doesn't decode")
                        bitmap to MeshFactory.offMain { TextureResource.create(bitmap) }
                    }
                }.onSuccess { (bitmap, texture) ->
                    val px = bitmap.width
                    materials.setModelTexture(name, texture, bitmap)
                    GaiaLog.evt("model_texture_ready", "type" to model.id, "texture" to name, "px" to px, "ms" to clock.elapsedMs() - started)
                }.onFailure { fail(model.id, "texture") }
                building.remove(key)
                rebuild()
            }
        }
        return null
    }

    /** A model whose mesh or atlas failed: its items show the `PH_` box and its box's shadow from now on (FR-29). */
    private fun fail(typeId: String, reason: String) {
        if (failed.add(typeId)) GaiaLog.evt("model_failed", "type" to typeId, "reason" to reason)
        entities.values.filter { it.type.id == typeId }.forEach { entity ->
            listOfNotNull(entity.model, entity.glass, entity.transparent).forEach(Entity::destroy)
            entity.model = null
            entity.glass = null
            entity.transparent = null
        }
    }

    /** [block]'s result, or its failure; a cancellation still cancels, and running out of memory on a huge model only fails it. */
    private inline fun <T> attempt(block: () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } catch (e: OutOfMemoryError) {
            Result.failure(e)
        }

    private fun boxMeshFor(type: CatalogItem): MeshResource? {
        boxMeshes[type.id]?.let { return it }
        val key = "PH_${type.id}"
        if (building.add(key)) {
            scope.launch {
                boxMeshes[type.id] =
                    MeshFactory.offMain {
                        val data = BoxMeshBuilder.build(type.footprintW, type.heightM, type.footprintD, centerY = type.heightM / 2)
                        MeshFactory.resource(MeshFactory.model(data), key).also(MeshResource::toGlobal)
                    }
                building.remove(key)
                rebuild()
            }
        }
        return null
    }

    /** The palette material for the light mode, once its texture is made (D-26). */
    private fun paletteMaterial(): Material? {
        val current = input ?: return null
        val mode = current.lightMode
        materials.palette(mode)?.let { return it }
        val bitmap = (if (mode == LightMode.UNLIT_BAKED) current.library?.paletteBaked else current.library?.palette) ?: return null
        val key = "palette_$mode"
        if (building.add(key)) {
            scope.launch {
                materials.setPalette(mode, MeshFactory.offMain { TextureResource.create(bitmap) })
                building.remove(key)
                rebuild()
            }
        }
        return null
    }

    /** The model's bounding box, or the catalog's size for a `PH_` box, at least [GardenConfig.MIN_COLLIDER_M] per side, standing on the ground (FR-29, SP-12). */
    private fun shapeFor(type: CatalogItem): ShapeResource =
        shapes.getOrPut(type.id) {
            val meta = modelOf(type)?.meta
            val width = meta?.let { it.max.x - it.min.x } ?: type.footprintW
            val depth = meta?.let { it.max.z - it.min.z } ?: type.footprintD
            val height = max(meta?.heightM ?: type.heightM, GardenConfig.MIN_COLLIDER_M)
            ShapeResource.createBox(
                Vector3(
                    max(width, GardenConfig.MIN_COLLIDER_M).toFloat(),
                    height.toFloat(),
                    max(depth, GardenConfig.MIN_COLLIDER_M).toFloat(),
                ),
            ).offsetByTranslation(Vector3(0f, (height / 2).toFloat(), 0f)).also { it.toGlobal() }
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
        input?.items?.firstOrNull { it.uid == entity.uid }?.let { place(entity, it) }
    }

    fun dispose() {
        entities.keys.toList().forEach(::remove)
        modelMeshes.values.forEach {
            it.opaque?.close()
            it.glass?.close()
            it.transparent?.close()
        }
        modelMeshes.clear()
        boxMeshes.values.forEach { it.close() }
        boxMeshes.clear()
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
