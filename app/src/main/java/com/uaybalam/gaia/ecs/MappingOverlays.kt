package com.uaybalam.gaia.ecs

import android.graphics.Bitmap
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.config.BoundaryWalkConfig
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.garden.Clearance
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.BoundaryMeshBuilder
import com.uaybalam.gaia.core.mesh.MeshData
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.Measurement
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.roundToLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What the map's layers draw, in plan meters (SP-05). [corners] is empty while a walk replaces the boundary. */
data class MappingInput(
    val corners: List<Vec2> = emptyList(),
    val selectedCorner: Int? = null,
    val walk: List<Vec2>? = null,
    val measurements: List<Measurement> = emptyList(),
    val pendingA: Vec2? = null,
    val pins: List<Pin> = emptyList(),
    val clearances: List<Clearance> = emptyList(),
    val outside: List<Obb> = emptyList(),
    val warnings: List<Obb> = emptyList(),
    val units: UnitSystem = UnitSystem.METRIC,
)

/**
 * The map in the garden (SP-05): the boundary ribbon, flags and "+" posts, the walk's line and its live side, tapes, clearance
 * lines, pins and warning outlines. Each layer is one mesh, built off the main thread and swapped in, so a 64-corner boundary is a
 * handful of draw calls (PERF-08). What can be pinched is a pool of plain collider entities beside them (SP-12), and a mode that
 * ignores a pinch turns its colliders off, so the pinch reaches the ground (SP-06). A [FrameDriver] ticker, for the live side only.
 * Main thread.
 */
class MappingOverlays(
    private val root: Entity,
    private val materials: MaterialSet,
    private val session: GardenSession,
    private val clock: Clock,
    private val scope: CoroutineScope,
    private val onLiveLabels: (List<LabelSpec>) -> Unit,
) : FrameDriver.Ticker {
    private class Layer(parent: Entity, val name: String, private val material: () -> Material) {
        private val entity = Entity().also { it.enabled = false; parent.addChild(it) }
        private var mesh: MeshResource? = null

        fun show(next: MeshResource?) {
            if (next != null) {
                val current = entity.components[ModelComponent::class.java]
                if (current == null) entity.components.set(ModelComponent(next, material())) else current.mesh = next
            }
            entity.enabled = next != null
            mesh?.close()
            mesh = next
        }

        fun dispose() {
            mesh?.close()
            mesh = null
        }
    }

    /** Colliders for one kind of thing, reused as its count changes. */
    private inner class Colliders(private val heightM: Double) {
        private val entities = ArrayList<Entity>()
        private val indices = HashMap<Entity, Int>()
        private var shown = 0
        private var on = true
        private var shape: ShapeResource? = null

        fun indexOf(entity: Entity): Int? = indices[entity]

        fun sync(points: List<Vec2>) {
            for (i in points.indices) {
                val entity = entities.getOrNull(i) ?: create()
                entity.setPosition(points[i].x, 0.0, points[i].z)
                entity.enabled = true
                if (i >= shown) apply(entity, on)
            }
            for (i in points.size until shown) {
                entities[i].enabled = false
                apply(entities[i], false)
            }
            shown = points.size
        }

        fun setOn(value: Boolean) {
            if (on == value) return
            on = value
            for (i in 0 until shown) apply(entities[i], value)
        }

        private fun create(): Entity {
            val entity =
                Entity().apply {
                    components.set(InteractableComponent())
                    if (PlatformConfig.ITEM_HOVER) components.set(HoverEffectComponent())
                }
            indices[entity] = entities.size
            entities += entity
            root.addChild(entity)
            return entity
        }

        /** `enabled` only stops rendering as far as the docs say, so a hidden collider also goes. */
        private fun apply(entity: Entity, collide: Boolean) {
            if (collide) {
                entity.components.set(CollisionComponent(listOf(shape()), physics))
            } else {
                entity.components.remove(CollisionComponent::class.java)
            }
        }

        private fun shape(): ShapeResource =
            shape ?: ShapeResource.createBox(
                Vector3(OverlayConfig.POST_COLLIDER_M.toFloat(), heightM.toFloat(), OverlayConfig.POST_COLLIDER_M.toFloat()),
            ).offsetByTranslation(Vector3(0f, (heightM / 2).toFloat(), 0f)).also {
                it.toGlobal()
                shape = it
            }

        fun dispose() {
            shape?.close()
            shape = null
        }
    }

    private val physics by lazy { PhysicsMaterialResource().also { it.toGlobal() } }
    private val ribbon = Layer(root, "boundary_ribbon") { materials.boundary }
    private val walkLine = Layer(root, "walk_line") { materials.walkLine }
    private val liveSide = Entity().also { it.enabled = false; root.addChild(it) }
    private val poles = Layer(root, "boundary_poles") { materials.pole }
    private val plates = Layer(root, "boundary_plates") { materials.plusPlate }
    private val flags = Layer(root, "boundary_flags") { flagMaterial ?: materials.pole }
    private val tapes = Layer(root, "tapes") { materials.measure }
    private val clearanceLines = Layer(root, "clearance_lines") { materials.clearance }
    private val outsideOutlines = Layer(root, "outside_outlines") { materials.outsideOutline }
    private val warningOutlines = Layer(root, "warning_outlines") { materials.warningOutline }
    private val pinLayers = PinKind.entries.associateWith { kind -> Layer(root, "pins") { materials.pin(kind) } }

    private val cornerColliders = Colliders(OverlayConfig.FLAG_POLE_H_M)
    private val postColliders = Colliders(OverlayConfig.POST_POLE_H_M)
    private val pinColliders = Colliders(OverlayConfig.PIN_POLE_H_M)
    private var pinUids = emptyList<String>()

    private var flagMaterial: UnlitMaterial? = null
    private var flagTexture: TextureResource? = null
    private var flagBitmap: Bitmap? = null

    private var latest = MappingInput()
    private var built = MappingInput()
    private var job: Job? = null
    private var dirty = false

    private var liveMesh: MeshResource? = null
    private var liveJob: Job? = null
    private var liveFromX = Double.NaN
    private var liveFromZ = Double.NaN
    private var liveToX = Double.NaN
    private var liveToZ = Double.NaN
    private var lastLiveMs = 0L
    private var lastLabelMs = 0L
    private var liveText = ""

    fun cornerOf(entity: Entity): Int? = cornerColliders.indexOf(entity)

    fun postOf(entity: Entity): Int? = postColliders.indexOf(entity)

    fun pinOf(entity: Entity): String? = pinColliders.indexOf(entity)?.let(pinUids::getOrNull)

    fun update(next: MappingInput) {
        if (next == latest) return
        val previous = latest
        latest = next
        if (next.corners != previous.corners) {
            cornerColliders.sync(next.corners)
            postColliders.sync(BoundaryMeshBuilder.postSpots(next.corners))
        }
        if (next.pins != previous.pins) {
            pinUids = next.pins.map { it.uid }
            pinColliders.sync(next.pins.map { it.position })
        }
        if (next.walk == null && previous.walk != null) hideLive()
        requestBuild()
    }

    /** What the current mode answers to (SP-06). The rest lets a pinch through to the ground. */
    fun setPickable(corners: Boolean, posts: Boolean, pins: Boolean) {
        cornerColliders.setOn(corners)
        postColliders.setOn(posts)
        pinColliders.setOn(pins)
    }

    private fun requestBuild() {
        if (job?.isActive == true) {
            dirty = true
            return
        }
        job =
            scope.launch {
                do {
                    dirty = false
                    build()
                } while (dirty)
            }
    }

    private suspend fun build() {
        val next = latest
        val previous = built
        val started = clock.elapsedMs()
        val flagSpots = next.walk ?: next.corners
        val previousSpots = previous.walk ?: previous.corners
        if (flagSpots.isNotEmpty() && flagMaterial == null) loadFlagAtlas()
        val changed = ArrayList<Pair<Layer, () -> MeshData?>>()
        fun layer(layer: Layer, differs: Boolean, data: () -> MeshData?) {
            if (differs) changed += layer to data
        }
        layer(ribbon, next.corners != previous.corners) {
            OverlayMeshBuilder.polyline(next.corners, true, OverlayConfig.RIBBON_WIDTH_M, OverlayConfig.RIBBON_LIFT_M)
        }
        layer(walkLine, next.walk != previous.walk) {
            next.walk?.let { OverlayMeshBuilder.polyline(it, false, OverlayConfig.WALK_WIDTH_M, OverlayConfig.WALK_LIFT_M) }
        }
        val posts = BoundaryMeshBuilder.postSpots(next.corners)
        layer(poles, next.corners != previous.corners || flagSpots != previousSpots) { BoundaryMeshBuilder.poles(flagSpots, posts) }
        layer(plates, next.corners != previous.corners) { BoundaryMeshBuilder.plusPlates(posts) }
        layer(flags, flagSpots != previousSpots || next.selectedCorner != previous.selectedCorner) {
            BoundaryMeshBuilder.flags(flagSpots) { FlagAtlas.cell(it, it == next.selectedCorner) }
        }
        layer(tapes, next.measurements != previous.measurements || next.pendingA != previous.pendingA) {
            OverlayMeshBuilder.tapes(next.measurements, next.pendingA)
        }
        layer(clearanceLines, next.clearances != previous.clearances) {
            OverlayMeshBuilder.dashes(
                next.clearances.map { it.from to it.to },
                OverlayConfig.CLEARANCE_WIDTH_M,
                OverlayConfig.DASH_M,
                OverlayConfig.GAP_M,
                OverlayConfig.CLEARANCE_LIFT_M,
            )
        }
        layer(outsideOutlines, next.outside != previous.outside) {
            OverlayMeshBuilder.outlines(next.outside, OverlayConfig.OUTLINE_WIDTH_M, OverlayConfig.WARNING_OUTLINE_LIFT_M)
        }
        layer(warningOutlines, next.warnings != previous.warnings) {
            OverlayMeshBuilder.outlines(next.warnings, OverlayConfig.OUTLINE_WIDTH_M, OverlayConfig.WARNING_OUTLINE_LIFT_M)
        }
        for ((kind, pinLayer) in pinLayers) {
            val spots = next.pins.filter { it.kind == kind }.map { it.position }
            val before = previous.pins.filter { it.kind == kind }.map { it.position }
            layer(pinLayer, spots != before) { OverlayMeshBuilder.pins(spots) }
        }
        // Creating a mesh waits for a frame here, so layers made one after another would take a frame each.
        val swaps =
            coroutineScope {
                changed.map { (layer, data) -> async { layer to meshFor(layer, data) } }.awaitAll()
            }
        swaps.forEach { (layer, mesh) -> layer.show(mesh) }
        built = next
        if (swaps.isNotEmpty()) GaiaLog.evt("overlays_built", "ms" to clock.elapsedMs() - started, "layers" to swaps.size)
    }

    private suspend fun meshFor(layer: Layer, data: () -> MeshData?): MeshResource? =
        MeshFactory.offMain {
            data()?.takeIf { it.triangleCount > 0 }?.let { MeshFactory.resource(MeshFactory.model(it), layer.name) }
        }

    private suspend fun loadFlagAtlas() {
        val (bitmap, texture) =
            MeshFactory.offMain {
                val drawn = FlagAtlas.draw()
                drawn to TextureResource.create(drawn)
            }
        flagBitmap = bitmap
        flagTexture = texture
        flagMaterial =
            UnlitMaterial.create(BlendingMode.OPAQUE).apply {
                setBaseColorTexture(texture)
                toGlobal()
            }
    }

    /** The side still being walked: dashes from the last corner to the user's feet, with its length (FR-17). */
    override fun tick(nowMs: Long) {
        val walk = latest.walk ?: return
        val from = walk.lastOrNull()
        val to = if (from == null) null else session.userPose()?.position
        if (from == null || to == null) {
            hideLive()
            return
        }
        if (nowMs - lastLiveMs >= MS_PER_S / BoundaryWalkConfig.LIVE_HZ) {
            lastLiveMs = nowMs
            updateLive(from, to)
        }
        if (nowMs - lastLabelMs >= MS_PER_S / OverlayConfig.LIVE_LABEL_HZ) {
            lastLabelMs = nowMs
            publishLiveLabel(from, to)
        }
    }

    private fun updateLive(from: Vec2, to: Vec2) {
        val same =
            !liveToX.isNaN() && from.x == liveFromX && from.z == liveFromZ &&
                to.distanceTo(Vec2(liveToX, liveToZ)) < OverlayConfig.GUIDE_REFRESH_MOVE_M
        if (same) return
        liveFromX = from.x
        liveFromZ = from.z
        liveToX = to.x
        liveToZ = to.z
        liveJob?.cancel()
        liveJob =
            scope.launch {
                val mesh =
                    MeshFactory.offMain {
                        val data =
                            OverlayMeshBuilder.dashedLine(
                                from.x,
                                from.z,
                                to.x,
                                to.z,
                                OverlayConfig.WALK_WIDTH_M,
                                OverlayConfig.DASH_M,
                                OverlayConfig.GAP_M,
                                OverlayConfig.WALK_LIFT_M,
                            )
                        if (data.triangleCount == 0) null else MeshFactory.resource(MeshFactory.model(data), "walk_live")
                    }
                if (mesh == null) {
                    liveSide.enabled = false
                    return@launch
                }
                val current = liveSide.components[ModelComponent::class.java]
                if (current == null) liveSide.components.set(ModelComponent(mesh, materials.walkLine)) else current.mesh = mesh
                liveSide.enabled = latest.walk != null
                liveMesh?.close()
                liveMesh = mesh
            }
    }

    private fun publishLiveLabel(from: Vec2, to: Vec2) {
        val rounded = (from.distanceTo(to) / OverlayConfig.LIVE_LENGTH_ROUND_M).roundToLong() * OverlayConfig.LIVE_LENGTH_ROUND_M
        val text = Units.length(rounded, latest.units)
        val middle = (from + to) * HALF
        val at = Vec3(middle.x, OverlayConfig.WALK_LABEL_UP_M, middle.z)
        liveText = text
        onLiveLabels(listOf(LabelSpec(text, LabelConfig.TEXT_M) { at }))
    }

    private fun hideLive() {
        liveJob?.cancel()
        liveSide.enabled = false
        liveToX = Double.NaN
        if (liveText.isNotEmpty()) {
            liveText = ""
            onLiveLabels(emptyList())
        }
    }

    fun dispose() {
        job?.cancel()
        liveJob?.cancel()
        liveMesh?.close()
        listOf(ribbon, walkLine, poles, plates, flags, tapes, clearanceLines, outsideOutlines, warningOutlines).forEach { it.dispose() }
        pinLayers.values.forEach { it.dispose() }
        cornerColliders.dispose()
        postColliders.dispose()
        pinColliders.dispose()
        physics.close()
        flagMaterial?.close()
        flagTexture?.close()
        flagBitmap?.recycle()
    }

    private companion object {
        const val MS_PER_S = 1000L
        const val HALF = 0.5
    }
}
