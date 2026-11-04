package com.uaybalam.gaia.ecs

import android.graphics.Bitmap
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.PortalComponent
import com.pico.spatial.core.ecs.PortalWorldComponent
import com.pico.spatial.core.ecs.light.ShadowProjectionType
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.PortalMaterial
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.config.PreviewConfig
import com.uaybalam.gaia.core.config.SunConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.LabelQuad
import com.uaybalam.gaia.core.mesh.LabelQuadBuilder
import com.uaybalam.gaia.core.mesh.MeshData
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.preview.DioramaTransform
import com.uaybalam.gaia.core.preview.PreviewLabel
import com.uaybalam.gaia.core.preview.PreviewScene
import com.uaybalam.gaia.core.preview.PreviewSceneBuilder
import com.uaybalam.gaia.core.preview.PreviewSceneInput
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.atan2
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the preview shows besides its view (FR-43): the scene's input, the items', and the light mode. */
class PreviewInput(val scene: PreviewSceneInput, val items: ItemsInput, val lightMode: LightMode)

/** The portal the diorama shows through (`PREVIEW_CLIP` PORTAL): the main area's size and corners, [z] meters in the view. */
class PortalSpec(val widthM: Double, val heightM: Double, val cornerM: Double, val z: Double)

/**
 * Where the labels face when it isn't the view's camera (the Garden volume): [towardViewer] in the view's space, tilted back
 * [tiltDeg], at [sizeScale] × their dp sizes.
 */
class LabelFacing(val towardViewer: Vec3, val tiltDeg: Double, val sizeScale: Double)

/**
 * The 3D preview's entities (FR-43, UI-11). PreviewRoot sits in the SpatialView, scaled and turned by the view; TargetOffset
 * moves the target to it; PlanFrame turns plan coordinates into the site frame and holds the scene, the items (through
 * [ItemAssembler], so the same models and `PH_` boxes as the garden), the ground's collider and the labels; the light hangs
 * in the site frame. A view change only rewrites transforms. The scene's meshes build off Main after content changes.
 * Resources are this preview's own: the knowledge base doesn't say one can be shared with the garden's Stage. Main thread.
 */
class PreviewAssembler(plans: PlanSession, private val clock: Clock, private val scope: CoroutineScope) {
    val root = Entity()
    private val targetOffset = Entity()
    private val planFrame = Entity()
    private val light = Entity()
    private val ground = Entity()
    private val materials = MaterialSet()
    private val items = ItemAssembler(planFrame, materials, plans, clock, scope, VisualConfig.PREVIEW_TEXTURE_SAMPLE)
    private val layers = LinkedHashMap<String, Entity>()
    private val meshes = HashMap<String, MeshResource>()
    private val physics by lazy { PhysicsMaterialResource().also { it.toGlobal() } }
    private var groundShape: ShapeResource? = null
    private val labelMaterial by lazy { UnlitMaterial.create(BlendingMode.TRANSPARENT).also { it.toGlobal() } }
    private val atlas = LabelAtlas()
    private var labelTexture: TextureResource? = null
    private var labelBitmap: Bitmap? = null
    private val labels = ArrayList<Pair<Entity, PreviewLabel>>()
    private val labelQuads = HashMap<String, MeshResource>()
    private var labelTexts: Set<String> = emptySet()

    private var pending: PreviewInput? = null
    private var job: Job? = null
    private var startedMs = 0L
    private var scene: PreviewScene? = null
    private var shownInput: PreviewInput? = null
    private var reported = true
    private var sceneBuilt = false
    private var itemsReady = false
    private var view: DioramaTransform? = null
    private var elevationDeg = PreviewConfig.DEFAULT_ELEV_DEG
    private var world: Entity? = null
    private var portal: Entity? = null
    private var castsShadows = true
    private var labelFacing: LabelFacing? = null

    /** The transform last written, for turning a hit back into the plan. */
    val shown: DioramaTransform? get() = view

    init {
        root.addChild(targetOffset)
        targetOffset.addChild(planFrame)
        targetOffset.addChild(light)
        ground.components.set(InteractableComponent())
        planFrame.addChild(ground)
        items.onBuilt = {
            itemsReady = true
            maybeReport()
        }
    }

    fun attach(content: SpatialViewContent, mode: LightMode, through: PortalSpec? = null) {
        if (through != null) castsShadows = PlatformConfig.PORTAL_SHADOWS
        light.components.set(
            DirectionalLightComponent(MaterialSet.color(SunConfig.COLOR), SunConfig.LUX, castsShadows && mode == LightMode.LIT_SHADOWS).apply {
                shadowProjectionType = ShadowProjectionType.Auto()
            },
        )
        // It shines along its local −Z: from site (9, 15, 7) toward the scene (UI-11).
        light.transform.setQuaternion(Quat.lookRotation(PreviewConfig.LIGHT_TOWARD.normalized() * -1.0).toSdk())
        light.enabled = mode != LightMode.UNLIT_BAKED
        if (through == null) content.addEntity(root) else showThrough(content, through)
    }

    /**
     * The diorama in a portal world, seen only through a plane the main area's size (knowledge base 6.1, rendering/portal): so it
     * keeps to the main area at every zoom. Nothing crosses the portal, and nothing is cut at its plane.
     */
    private fun showThrough(content: SpatialViewContent, spec: PortalSpec) {
        val world = Entity().apply { components.set(PortalWorldComponent()) }
        world.addChild(root)
        // The sky behind the diorama: the portal's own background is black.
        val sky =
            Entity().apply {
                val size = PreviewConfig.BACKDROP_SIZE_M.toFloat()
                components.set(ModelComponent(MeshResource.createPlane(size, size), materials.solid(VisualConfig.PREVIEW_CLEAR_3D, LightMode.UNLIT_BAKED)))
            }
        sky.setPosition(0.0, 0.0, spec.z - PreviewConfig.BACKDROP_DEPTH_M)
        world.addChild(sky)
        content.addEntity(world)
        val mesh = MeshResource.createPlane(spec.widthM.toFloat(), spec.heightM.toFloat(), spec.cornerM.toFloat())
        val material = PortalMaterial()
        val entity =
            Entity().apply {
                components.set(ModelComponent(mesh, material))
                // Masked to the portal's outline, not cut where the lawn comes in front of its plane.
                components.set(PortalComponent(world, true, false, false, false))
            }
        entity.setPosition(0.0, 0.0, spec.z)
        content.addEntity(entity)
        this.world = world
        this.portal = entity
    }

    /** The item a hit landed on, or null for the ground and everything else. */
    fun uidOf(entity: Entity?): String? = entity?.let(items::uidOf)

    /**
     * Writes the view: PreviewRoot's place, turn and scale, TargetOffset's move, PlanFrame's turn, and the labels' facing and
     * size, which follow the view so their text stays at UI-11's dp sizes.
     */
    fun setTransform(t: DioramaTransform, elevation: Double) {
        view = t
        elevationDeg = elevation
        root.setPosition(t.rootOffset.x, t.rootOffset.y, t.rootOffset.z)
        root.transform.setQuaternion(Quat.fromRows(t.basis.r, t.basis.u, t.basis.c).toSdk())
        val s = t.scale.toFloat()
        root.transform.setScaleVector(Vector3(s, s, s))
        targetOffset.setPosition(-t.target.x, -t.target.y, -t.target.z)
        planFrame.setYaw(-t.psi0Deg)
        orientLabels()
    }

    /** Turns the labels toward [facing] instead of the camera; null goes back to the camera. */
    fun faceLabels(facing: LabelFacing?) {
        labelFacing = facing
        orientLabels()
    }

    /** New content: the items follow at once; the scene's meshes rebuild off Main and `preview_built` reports when all show. */
    fun sync(input: PreviewInput) {
        light.enabled = input.lightMode != LightMode.UNLIT_BAKED
        light.components[DirectionalLightComponent::class.java]?.castsShadowEnabled = castsShadows && input.lightMode == LightMode.LIT_SHADOWS
        val sameScene = shownInput?.scene?.let { same(it, input.scene) } == true && shownInput?.lightMode == input.lightMode
        if (!sameScene) {
            itemsReady = false
            sceneBuilt = false
        }
        items.sync(input.items)
        if (sameScene) return
        pending = input
        if (job?.isActive == true) return
        job =
            scope.launch {
                while (true) {
                    val next = pending ?: break
                    pending = null
                    startedMs = clock.elapsedMs()
                    reported = false
                    sceneBuilt = false
                    build(next)
                }
            }
    }

    private fun same(a: PreviewSceneInput, b: PreviewSceneInput): Boolean =
        a.plan == b.plan && a.catalog === b.catalog && a.rules === b.rules && a.selectedUid == b.selectedUid && a.candidate == b.candidate &&
            a.ground == b.ground

    private suspend fun build(input: PreviewInput) {
        val built = withContext(Dispatchers.Default) { PreviewSceneBuilder.build(input.scene) }
        val made = layerMeshes(built)
        val texts = labelMeshes(built.labels)
        show(made, input.lightMode)
        showLabels(built.labels, texts)
        setGround(built)
        scene = built
        shownInput = input
        orientLabels()
        sceneBuilt = pending == null
        maybeReport()
    }

    /** Every layer's mesh, made in parallel off Main (Phase 4's finding: each creation waits for a frame). */
    private suspend fun layerMeshes(scene: PreviewScene): Map<String, MeshResource?> {
        val data =
            linkedMapOf<String, MeshData?>(
                LAWN to scene.lawn,
                SOIL to scene.soil,
                EDGING to scene.edgingMesh,
                ROWS to scene.rowsMesh,
                RING to scene.ring,
                OUTLINE to scene.outline,
                OUTSIDE to scene.outsideOutlines,
                CAUTION to scene.cautionOutlines,
                CONTACT to scene.contactShadows,
                MARKERS to scene.markers,
                CANDIDATE to scene.candidate,
            )
        PinKind.entries.forEach { data[PIN_PREFIX + it.name] = scene.pins[it] }
        return coroutineScope {
            data.map { (name, mesh) ->
                async { name to mesh?.let { MeshFactory.offMain { MeshFactory.resource(MeshFactory.model(it), "preview_$name") } } }
            }.awaitAll().toMap()
        }
    }

    private fun show(made: Map<String, MeshResource?>, mode: LightMode) {
        for ((name, mesh) in made) {
            val entity = layers.getOrPut(name) { Entity().also(planFrame::addChild) }
            val previous = meshes.remove(name)
            if (mesh == null) {
                entity.enabled = false
                entity.components.remove(ModelComponent::class.java)
            } else {
                mesh.toGlobal()
                val component = entity.components[ModelComponent::class.java]
                if (component == null) entity.components.set(ModelComponent(mesh, materialFor(name, mode))) else component.mesh = mesh
                meshes[name] = mesh
                entity.enabled = true
            }
            previous?.close()
        }
        // The light mode changed: each layer takes its new material.
        if (shownInput != null && shownInput?.lightMode != mode) {
            for ((name, entity) in layers) {
                val mesh = meshes[name] ?: continue
                entity.components[ModelComponent::class.java]?.let { entity.components.remove(ModelComponent::class.java) }
                entity.components.set(ModelComponent(mesh, materialFor(name, mode)))
            }
        }
    }

    private fun materialFor(name: String, mode: LightMode): Material =
        when (name) {
            LAWN -> materials.solid(VisualConfig.LAWN_3D, mode)
            SOIL -> materials.solid(VisualConfig.SOIL_3D, mode)
            EDGING -> materials.solid(VisualConfig.EDGING_3D, mode)
            ROWS -> materials.solid(VisualConfig.ROWS_3D, mode)
            RING -> materials.tint(VisualConfig.SELECTION_3D, VisualConfig.RING_ALPHA)
            OUTLINE -> materials.outline
            OUTSIDE -> materials.outsideOutline
            CAUTION -> materials.warningOutline
            CONTACT -> materials.contactShadow
            MARKERS -> materials.tint(VisualConfig.MARKER_3D, VisualConfig.MARKER_DISC_ALPHA)
            CANDIDATE -> materials.marker
            else -> materials.pin(PinKind.valueOf(name.removePrefix(PIN_PREFIX)))
        }

    /** The ground's collider: a thin box over the lawn, its top at the soil's, so a pinch anywhere on it reaches the plan. */
    private fun setGround(scene: PreviewScene) {
        val bounds = scene.lawnBounds
        val width = (bounds.maxX - bounds.minX).toFloat()
        val depth = (bounds.maxZ - bounds.minZ).toFloat()
        val shape = ShapeResource.createBox(Vector3(width, GROUND_THICKNESS_M.toFloat(), depth)).also { it.toGlobal() }
        ground.components.remove(CollisionComponent::class.java)
        ground.components.set(CollisionComponent(listOf(shape), physics))
        groundShape?.close()
        groundShape = shape
        ground.setPosition((bounds.minX + bounds.maxX) / 2, PreviewConfig.SOIL_TOP_M - GROUND_THICKNESS_M / 2, (bounds.minZ + bounds.maxZ) / 2)
    }

    /**
     * The labels' atlas and one unit-high quad facing +Z per distinct text, off Main, made in parallel since each creation waits
     * for a frame (Phase 4); labels with the same text share their quad. Null when the texts haven't changed, so the atlas,
     * texture and quads stay and only the labels move.
     */
    private suspend fun labelMeshes(specs: List<PreviewLabel>): LabelBuild? {
        val texts = specs.mapTo(LinkedHashSet()) { it.text }
        if (texts == labelTexts && labelTexture != null) return null
        val drawn = MeshFactory.offMain { atlas.draw(texts) }
        val texture = MeshFactory.offMain { TextureResource.create(drawn.bitmap) }
        val quads =
            coroutineScope {
                texts.map { text ->
                    async {
                        text to
                            drawn.cells[text]?.let { cell ->
                                val aspect = (cell.u1 - cell.u0) / (cell.v1 - cell.v0).toDouble()
                                val quad = LabelQuadBuilder.build(listOf(LabelQuad(0.0, 0.0, 0.0, 0.0, 1.0, aspect, 1.0, cell)))
                                MeshFactory.offMain { MeshFactory.resource(MeshFactory.model(quad), "preview_label") }
                            }
                    }
                }.awaitAll().toMap()
            }
        return LabelBuild(texts, drawn.bitmap, texture, quads)
    }

    private class LabelBuild(val texts: Set<String>, val bitmap: Bitmap, val texture: TextureResource, val quads: Map<String, MeshResource?>)

    /** Moves the label entities to [specs], reusing them by position in the list; a new atlas swaps their quads first. */
    private fun showLabels(specs: List<PreviewLabel>, built: LabelBuild?) {
        val retired = if (built != null) HashMap(labelQuads) else emptyMap()
        if (built != null) {
            built.texture.toGlobal()
            labelMaterial.setBaseColorTexture(built.texture)
            labelTexture?.close()
            labelBitmap?.recycle()
            labelTexture = built.texture
            labelBitmap = built.bitmap
            labelQuads.clear()
            built.quads.forEach { (text, mesh) -> mesh?.let { labelQuads[text] = it.also(MeshResource::toGlobal) } }
            labelTexts = built.texts
        }
        val shown = specs.filter { labelQuads[it.text] != null }
        while (labels.size > shown.size) labels.removeAt(labels.lastIndex).first.destroy()
        shown.forEachIndexed { i, spec ->
            val mesh = labelQuads.getValue(spec.text)
            val entity =
                if (i < labels.size) {
                    labels[i].first.also { it.components[ModelComponent::class.java]?.mesh = mesh }
                } else {
                    Entity().apply { components.set(ModelComponent(mesh, labelMaterial)) }.also(planFrame::addChild)
                }
            entity.setPosition(spec.x, spec.y, spec.z)
            if (i < labels.size) labels[i] = entity to spec else labels += entity to spec
        }
        // Every entity holds its new quad now, so the old ones can go.
        retired.values.forEach { it.close() }
    }

    /**
     * Each label faces the viewer, tilted back by the elevation, and is sized so its text is its dp size at the view's S; with a
     * [LabelFacing] they face its viewer instead, at its tilt and size.
     */
    private fun orientLabels() {
        val t = view ?: return
        val facing = labelFacing
        val towardSite = facing?.let { t.basis.fromView(it.towardViewer) } ?: t.basis.c
        val toViewer = AlignMath.rotate(t.psi0Deg, Vec2(towardSite.x, towardSite.z))
        val length = hypot(toViewer.x, toViewer.z)
        if (length == 0.0) return
        val yaw = Math.toDegrees(atan2(-toViewer.x / length, toViewer.z / length))
        val dpPerPlanMeter = t.scale * PlatformConfig.WINDOW_DP_PER_M
        val tilt = facing?.tiltDeg ?: elevationDeg
        val sizeScale = facing?.sizeScale ?: 1.0
        for ((entity, spec) in labels) {
            entity.setYaw(yaw, tilt)
            val height = (sizeScale * spec.sizeDp * LabelConfig.CELL_HEIGHT_PX / LabelConfig.TEXT_PX / dpPerPlanMeter).toFloat()
            entity.transform.setScaleVector(Vector3(height, height, height))
        }
    }

    /** `preview_built ms tris models ph` once the scene's meshes and every item show. */
    private fun maybeReport() {
        if (reported || !sceneBuilt || !itemsReady) return
        val built = scene ?: return
        val input = shownInput ?: return
        reported = true
        val shownItems = built.items
        val models = shownItems.count { it.model }
        val itemTriangles = shownItems.sumOf { if (it.model) input.scene.trianglesOf(it.typeId) ?: BOX_TRIANGLES else BOX_TRIANGLES }
        GaiaLog.evt(
            "preview_built",
            "ms" to clock.elapsedMs() - startedMs,
            "tris" to built.sceneTriangles + itemTriangles,
            "models" to models,
            "ph" to shownItems.size - models,
        )
    }

    fun dispose() {
        job?.cancel()
        items.dispose()
        labels.forEach { it.first.destroy() }
        labels.clear()
        labelQuads.values.forEach { it.close() }
        labelQuads.clear()
        labelTexture?.close()
        labelBitmap?.recycle()
        meshes.values.forEach { it.close() }
        meshes.clear()
        groundShape?.close()
        materials.dispose()
        root.destroy()
        portal?.destroy()
        world?.destroy()
    }

    private companion object {
        const val LAWN = "lawn"
        const val SOIL = "soil"
        const val EDGING = "edging"
        const val ROWS = "rows"
        const val RING = "ring"
        const val OUTLINE = "outline"
        const val OUTSIDE = "outside"
        const val CAUTION = "caution"
        const val CONTACT = "contact"
        const val MARKERS = "markers"
        const val CANDIDATE = "candidate"
        const val PIN_PREFIX = "pin_"
        const val BOX_TRIANGLES = 12
        const val GROUND_THICKNESS_M = 0.02
    }
}
