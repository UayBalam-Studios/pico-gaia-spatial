package com.uaybalam.gaia.ecs

import android.graphics.Bitmap
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.mesh.AtlasCell
import com.uaybalam.gaia.core.mesh.LabelQuad
import com.uaybalam.gaia.core.mesh.LabelQuadBuilder
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** One label: its text, its text height, and where it goes given where the viewer stands in the same frame. */
class LabelSpec(val text: String, val textM: Double, val at: (viewer: Vec2) -> Vec3)

/**
 * The garden's labels (SP-05): one atlas, and one mesh each for OverlayRoot (plan frame) and GuideRoot (Stage frame). Each
 * label turns about +Y to face the user, so the meshes rebuild off the main thread when the user has moved or turned enough,
 * and swap on Main. A [FrameDriver] ticker. Main thread.
 */
class LabelAssembler(
    planParent: Entity,
    guideParent: Entity,
    private val session: GardenSession,
    private val scope: CoroutineScope,
    amber: Set<String>,
) : FrameDriver.Ticker {
    private val atlas = LabelAtlas(amber)
    private val planEntity = Entity().also { it.enabled = false; planParent.addChild(it) }
    private val guideEntity = Entity().also { it.enabled = false; guideParent.addChild(it) }
    private val material by lazy { UnlitMaterial.create(BlendingMode.TRANSPARENT) }

    private var planLabels = emptyList<LabelSpec>()
    private var liveLabels = emptyList<LabelSpec>()
    private var guideLabels = emptyList<LabelSpec>()
    private var planMesh: MeshResource? = null
    private var guideMesh: MeshResource? = null
    private var texture: TextureResource? = null
    private var bitmap: Bitmap? = null
    private var cells = emptyMap<String, AtlasCell>()
    private var job: Job? = null
    private var dirty = false
    private var builtX = Double.NaN
    private var builtZ = Double.NaN
    private var builtHeading = 0.0
    private var atlasFull = false

    /** Settings' label size (UI-25). */
    var scale = 1.0
        set(value) {
            if (field == value) return
            field = value
            requestBuild()
        }

    fun setPlanLabels(labels: List<LabelSpec>) {
        planLabels = labels
        requestBuild()
    }

    /** The walk's live length, which changes on its own schedule (SP-05). */
    fun setLiveLabels(labels: List<LabelSpec>) {
        liveLabels = labels
        requestBuild()
    }

    fun setGuideLabels(labels: List<LabelSpec>) {
        guideLabels = labels
        requestBuild()
    }

    override fun tick(nowMs: Long) {
        if (planLabels.isEmpty() && liveLabels.isEmpty() && guideLabels.isEmpty()) return
        val head = session.hmd
        if (!head.valid) return
        val moved = builtX.isNaN() || hypot(head.x - builtX, head.z - builtZ) > LabelConfig.REFRESH_MOVE_M
        if (moved || Angles.between(head.headingDeg, builtHeading) > LabelConfig.REFRESH_TURN_DEG) requestBuild()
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

    private class Built(
        val plan: MeshResource?,
        val guide: MeshResource?,
        val drawn: LabelAtlas.Drawn?,
        val texture: TextureResource?,
        val full: Boolean,
    )

    private suspend fun build() {
        val head = session.hmd
        builtX = head.x
        builtZ = head.z
        builtHeading = head.headingDeg
        val stageViewer = if (head.valid) Vec2(head.x, head.z) else Vec2.ZERO
        val transform = session.state.value.align.transform
        val planViewer = transform?.let { AlignMath.toPlan(it, stageViewer) } ?: stageViewer
        // Nearest first: when the atlas is full, the labels farthest from the user are the ones left out (SP-05).
        val plan =
            (planLabels + liveLabels)
                .map { it to it.at(planViewer).let { p -> Vec2(p.x, p.z).distanceTo(planViewer) } }
                .filter { (_, distance) -> distance <= LabelConfig.LABEL_MAX_DIST_M }
                .sortedBy { (_, distance) -> distance }
                .map { (label, _) -> label }
        val guide = guideLabels
        val previousCells = cells
        val built =
            MeshFactory.offMain {
                val strings = (plan + guide).mapTo(LinkedHashSet()) { it.text }
                val drawn = if (previousCells.keys.containsAll(strings)) null else drawAtlas(strings, previousCells.keys)
                val current = drawn?.cells ?: previousCells
                Built(
                    plan = mesh(plan, planViewer, current, "labels_plan"),
                    guide = mesh(guide, stageViewer, current, "labels_guide"),
                    drawn = drawn,
                    texture = drawn?.let { TextureResource.create(it.bitmap) },
                    full = drawn != null && drawn.cells.size < strings.size,
                )
            }
        swap(built)
    }

    /** Keeps the strings already drawn when they fit, so selecting a type seen before needs no new texture. */
    private fun drawAtlas(strings: Set<String>, previous: Set<String>): LabelAtlas.Drawn {
        val kept = atlas.draw(strings + previous)
        if (kept.cells.keys.containsAll(strings)) return kept
        kept.bitmap.recycle()
        return atlas.draw(strings)
    }

    private fun mesh(labels: List<LabelSpec>, viewer: Vec2, cells: Map<String, AtlasCell>, name: String): MeshResource? {
        val quads = labels.mapNotNull { quad(it, viewer, cells) }
        if (quads.isEmpty()) return null
        return MeshFactory.resource(MeshFactory.model(LabelQuadBuilder.build(quads)), name)
    }

    private fun quad(label: LabelSpec, viewer: Vec2, cells: Map<String, AtlasCell>): LabelQuad? {
        val cell = cells[label.text] ?: return null
        val at = label.at(viewer)
        val toViewer = viewer - Vec2(at.x, at.z)
        val length = toViewer.length()
        val facing = if (length > 0.0) toViewer * (1 / length) else Vec2(0.0, 1.0)
        val height = label.textM * scale * LabelConfig.CELL_HEIGHT_PX / LabelConfig.TEXT_PX
        val aspect = (cell.u1 - cell.u0) / (cell.v1 - cell.v0)
        return LabelQuad(at.x, at.y, at.z, facing.x, facing.z, height * aspect, height, cell)
    }

    private fun swap(built: Built) {
        built.drawn?.let { drawn ->
            material.setBaseColorTexture(built.texture ?: return@let)
            texture?.close()
            bitmap?.recycle()
            texture = built.texture
            bitmap = drawn.bitmap
            cells = drawn.cells
        }
        planMesh = show(planEntity, built.plan, planMesh)
        guideMesh = show(guideEntity, built.guide, guideMesh)
        if (built.full && !atlasFull) GaiaLog.evt("label_atlas_full")
        atlasFull = built.full
    }

    private fun show(entity: Entity, mesh: MeshResource?, previous: MeshResource?): MeshResource? {
        if (mesh == null) {
            entity.enabled = false
        } else {
            val current = entity.components[ModelComponent::class.java]
            if (current == null) entity.components.set(ModelComponent(mesh, material)) else current.mesh = mesh
            entity.enabled = true
        }
        previous?.close()
        return mesh
    }

    fun dispose() {
        job?.cancel()
        planMesh?.close()
        guideMesh?.close()
        texture?.close()
        bitmap?.recycle()
        planMesh = null
        guideMesh = null
        texture = null
        bitmap = null
    }
}
