package com.uaybalam.gaia.ecs

import android.content.Context
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.DirectionalLightComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.light.ShadowProjectionType
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.catalog.CatalogState
import com.uaybalam.gaia.core.config.GridConfig
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.AlignTransform
import com.uaybalam.gaia.core.garden.AlignmentFlow
import com.uaybalam.gaia.core.garden.LabelPlacement
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.SiteMarker
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The garden's entity tree (SP-03), in Stage coordinates and meters. Created with the Stage's composition and destroyed
 * with it: `GardenRoot` holds GroundCollider, GroundGrid, PlanRoot (ItemsRoot, ShadowRoot, OverlayRoot), GuideRoot, the
 * SunLight, and the dock and notice panels. It keeps the content assemblers in step with the plan and the alignment. Main
 * thread, except the mesh building it starts off it.
 */
class GardenAssembler(
    private val session: GardenSession,
    private val plans: PlanSession,
    private val catalogs: CatalogSource,
    private val clock: Clock,
    private val context: Context,
    private val scope: CoroutineScope,
) : FrameDriver.Ticker {
    /** What the ground grid shows (FR-24): the ground check's, or the snap points while placing. */
    private enum class GridMode { OFF, CHECK, PLACE }

    val root = Entity()
    val groundCollider = Entity()
    val groundGrid = Entity()
    val planRoot = Entity()
    val itemsRoot = Entity()
    val shadowRoot = Entity()
    val overlayRoot = Entity()
    val guideRoot = Entity()
    val sunLight = Entity()
    val dockEntity = Entity()
    val noticeEntity = Entity()
    val materials = MaterialSet()

    /** Whether the garden itself wants the SunLight on (D-26). */
    val lightOn: Boolean = PlatformConfig.LIGHT_MODE != LightMode.UNLIT_BAKED

    private val items = ItemAssembler(itemsRoot, materials, plans, clock, scope)
    private val shadows = ShadowAssembler(shadowRoot, materials, scope)
    private val overlays = OverlayAssembler(overlayRoot, materials, session, scope)
    private val labels = LabelAssembler(overlayRoot, guideRoot, session, scope)
    private val guides = GuideAssembler(guideRoot, materials, session, context, scope, labels::setGuideLabels)

    private var gridMesh: MeshResource? = null
    private var gridJob: Job? = null
    private var gridMode = GridMode.OFF
    private var gridStepM = GridConfig.CHECK_GRID_STEP_M
    private var gridCenterX = Double.NaN
    private var gridCenterZ = Double.NaN
    private var groundY = 0.0
    private var transform: AlignTransform? = null
    private var alignedAtMs = 0L
    private var planVisibleReported = false
    private var input: SceneInput? = null

    /** The triangles in the scene (`garden_ready tris`). */
    val triangles: Int get() = gridTriangles + items.triangles

    private var gridTriangles = 0

    /** Adds the tree to the Stage's content. */
    fun attach(content: SpatialViewContent, dock: Component, notice: Component) {
        content.addEntity(root)
        val shape = ShapeResource.createBox(GROUND_COLLIDER_SIZE)
        groundCollider.components.set(CollisionComponent(listOf(shape), PhysicsMaterialResource()))
        groundCollider.components.set(InteractableComponent())
        root.addChild(groundCollider)
        root.addChild(groundGrid)

        planRoot.enabled = false
        planRoot.addChild(itemsRoot)
        planRoot.addChild(shadowRoot)
        planRoot.addChild(overlayRoot)
        root.addChild(planRoot)
        root.addChild(guideRoot)

        // The light shines along its entity's local −Z (knowledge base 6.1), in FR-28's fixed direction until Phase 5's sun.
        val forward = Vec3(VisualConfig.SUN_FIXED_DIR[0], VisualConfig.SUN_FIXED_DIR[1], VisualConfig.SUN_FIXED_DIR[2]) * -1.0
        sunLight.transform.setQuaternion(Quat.lookRotation(forward).toSdk())
        sunLight.components.set(
            DirectionalLightComponent(
                MaterialSet.color(VisualConfig.SUN_COLOR),
                VisualConfig.SUN_LUX,
                PlatformConfig.LIGHT_MODE == LightMode.LIT_SHADOWS,
            ).apply {
                shadowProjectionType = ShadowProjectionType.Auto()
            }
        )
        sunLight.enabled = lightOn
        root.addChild(sunLight)

        dockEntity.components.set(dock)
        root.addChild(dockEntity)
        noticeEntity.components.set(notice)
        noticeEntity.enabled = false
        root.addChild(noticeEntity)
        setGroundY(session.state.value.groundOffsetM)
        items.onBuilt = ::reportPlanVisible
    }

    /** What a pinch landed on (SP-06). */
    fun resolve(entity: Entity): TapTarget {
        items.uidOf(entity)?.let { return TapTarget.Item(it) }
        overlays.markerOf(entity)?.let { return TapTarget.Marker(it) }
        return TapTarget.Ground
    }

    /** The tickers this scene adds to [FrameDriver]. */
    val tickers: List<FrameDriver.Ticker> get() = listOf(this, overlays, guides, labels)

    /** Everything the entities show, from the plan, the editor and the alignment. */
    private data class SceneInput(
        val items: List<PlacedItem>,
        val catalog: Catalog?,
        val markers: List<SiteMarker>,
        val units: UnitSystem,
        val selectedUid: String?,
        val moving: Boolean,
        val dragUid: String?,
        val dragAt: Vec2?,
        val faded: Set<String>,
        val showLabels: Boolean,
        val labelScale: Double,
        val revealedMarker: MarkerId?,
        val align: AlignState,
        val grid: GridMode,
        val gridStepM: Double,
    )

    /** Keeps the entities in step until the Stage's scope ends. */
    fun observe() {
        scope.launch {
            combine(session.state, plans.state, catalogs.state) { garden, plan, catalog ->
                val mode = plan.editor.mode
                val dragging = mode as? EditorMode.Dragging
                val placing =
                    AlignmentFlow.canEdit(garden.align, plan.plan) &&
                        (mode is EditorMode.Armed || mode is EditorMode.Moving || mode is EditorMode.Dragging)
                SceneInput(
                    items = plan.plan.items,
                    catalog = (catalog as? CatalogState.Ready)?.catalog,
                    markers = plan.plan.site.markers,
                    units = plan.plan.units,
                    selectedUid = plan.editor.selectedUid,
                    moving = mode is EditorMode.Moving,
                    dragUid = dragging?.uid,
                    dragAt = dragging?.candidate(plan.snap),
                    faded = garden.faded,
                    showLabels = garden.showLabels,
                    labelScale = garden.labelScale,
                    revealedMarker = garden.revealedMarker,
                    align = garden.align,
                    grid =
                        when {
                            garden.align.step == AlignStep.GroundCheck -> GridMode.CHECK
                            placing -> GridMode.PLACE
                            else -> GridMode.OFF
                        },
                    gridStepM = Snap.lineStep(plan.snap.stepM),
                )
            }.distinctUntilChanged().collect(::apply)
        }
    }

    private fun apply(next: SceneInput) {
        val previous = input
        input = next
        if (previous?.align?.groundY != next.align.groundY) setGroundY(next.align.groundY)
        if (previous?.align?.transform != next.align.transform) setAlignment(next.align.transform)
        items.setCollidersOn(next.align.step == AlignStep.Aligned)
        overlays.setCollidersOn(next.align.step == AlignStep.Aligned)
        items.sync(next.items, next.catalog, next.dragUid, next.dragAt, next.faded)
        updateShadows(next, previous)
        overlays.setMarkers(next.markers)
        updateSelection(next)
        if (previous?.align != next.align || previous.units != next.units) guides.update(next.align, next.units)
        setGrid(next.grid, next.gridStepM)
        labels.scale = next.labelScale
        labels.setPlanLabels(planLabels(next))
    }

    private fun updateShadows(next: SceneInput, previous: SceneInput?) {
        if (previous != null && previous.items == next.items && previous.dragAt == next.dragAt && previous.catalog == next.catalog) return
        val catalog = next.catalog ?: return
        shadows.update(
            next.items.mapNotNull { item ->
                val type = catalog[item.typeId] ?: return@mapNotNull null
                val at = if (item.uid == next.dragUid) next.dragAt ?: item.position else item.position
                item.footprint(type).copy(center = at)
            },
        )
    }

    private fun updateSelection(next: SceneInput) {
        val item = next.selectedUid?.let { uid -> next.items.firstOrNull { it.uid == uid } }
        val type = item?.let { next.catalog?.get(it.typeId) }
        val at = item?.let { if (it.uid == next.dragUid) next.dragAt ?: it.position else it.position }
        overlays.setSelection(type, at, item?.yawDeg ?: 0.0, next.moving)
    }

    /** The selected item's label and the markers' (SP-04, SP-05). */
    private fun planLabels(next: SceneInput): List<LabelSpec> {
        val specs = ArrayList<LabelSpec>()
        val inStep = next.align.step != AlignStep.Aligned
        for (marker in next.markers) {
            if (next.showLabels || inStep || marker.id == next.revealedMarker) {
                val text = context.getString(R.string.label_marker, marker.id.name, marker.label)
                val at = Vec3(marker.x, OverlayConfig.MARKER_LABEL_UP_M, marker.z)
                specs += LabelSpec(text, LabelConfig.EDGE_TEXT_M) { at }
            }
        }
        val catalog = next.catalog
        val item = next.selectedUid?.let { uid -> next.items.firstOrNull { it.uid == uid } }
        val type = item?.let { catalog?.get(it.typeId) }
        if (item != null && type != null && next.showLabels) {
            val text =
                context.getString(
                    R.string.label_item,
                    type.name,
                    Units.lengthBare(type.footprintW, next.units),
                    Units.length(type.footprintD, next.units),
                )
            val center = if (item.uid == next.dragUid) next.dragAt ?: item.position else item.position
            val top = item.dy + type.heightM
            specs += LabelSpec(text, LabelConfig.TEXT_M) { viewer -> LabelPlacement.item(center, top, type.footprintW, type.footprintD, viewer) }
        }
        return specs
    }

    /** Moves the ground collider's top and the grid to [y] (FR-08). */
    private fun setGroundY(y: Double) {
        groundY = y
        groundCollider.setPosition(0.0, y - GROUND_COLLIDER_HALF_THICKNESS, 0.0)
        placeGrid()
    }

    /** PlanRoot sits at (tx, groundY, tz) with rotation −ψ about +Y, and shows from the first ALIGNED on (SP-03, FR-05). */
    private fun setAlignment(next: AlignTransform?) {
        val first = transform == null && next != null
        transform = next
        if (next == null) {
            planRoot.enabled = false
            return
        }
        planRoot.setPosition(next.tx, next.groundY, next.tz)
        planRoot.setYaw(next.psiDeg)
        planRoot.enabled = true
        placeGrid()
        if (gridMode == GridMode.PLACE) gridCenterX = Double.NaN
        if (first) {
            alignedAtMs = clock.elapsedMs()
            planVisibleReported = false
        }
    }

    private fun reportPlanVisible() {
        if (transform == null || planVisibleReported) return
        planVisibleReported = true
        GaiaLog.evt("plan_visible", "ms" to clock.elapsedMs() - alignedAtMs)
    }

    private fun setGrid(mode: GridMode, stepM: Double) {
        if (mode == gridMode && (mode != GridMode.PLACE || stepM == gridStepM)) return
        gridMode = mode
        gridStepM = stepM
        gridCenterX = Double.NaN
        groundGrid.enabled = false
        placeGrid()
        rebuildGridIfMoved()
    }

    /** In the ground check the grid is in the Stage frame; while placing, in the plan frame, so it lines up with the snap points. */
    private fun placeGrid() {
        val plan = transform
        if (gridMode == GridMode.PLACE && plan != null) {
            groundGrid.setPosition(plan.tx, groundY + GridConfig.LINE_LIFT_M, plan.tz)
            groundGrid.setYaw(plan.psiDeg)
        } else {
            groundGrid.setPosition(0.0, groundY + GridConfig.LINE_LIFT_M, 0.0)
            groundGrid.setYaw(0.0)
        }
    }

    /** The grid follows the user, rebuilt when they've moved more than [GridConfig.REBUILD_MOVE_M] while it shows. */
    override fun tick(nowMs: Long) {
        if (gridMode != GridMode.OFF) rebuildGridIfMoved()
    }

    private fun rebuildGridIfMoved() {
        val center = gridCenter() ?: return
        if (!gridCenterX.isNaN() && hypot(center.x - gridCenterX, center.z - gridCenterZ) <= GridConfig.REBUILD_MOVE_M) return
        gridCenterX = center.x
        gridCenterZ = center.z
        buildGrid(center)
    }

    private fun gridCenter(): Vec2? =
        when (gridMode) {
            GridMode.OFF -> null
            GridMode.CHECK -> session.userGround() ?: Vec2.ZERO
            GridMode.PLACE -> session.userPose()?.position ?: Vec2.ZERO
        }

    private fun buildGrid(center: Vec2) {
        val mode = gridMode
        val step = gridStepM
        gridJob?.cancel()
        gridJob =
            scope.launch {
                val data =
                    withContext(Dispatchers.Default) {
                        if (mode == GridMode.PLACE) {
                            OverlayMeshBuilder.alignedGrid(center.x, center.z, GridConfig.GRID_RADIUS_M, step, GridConfig.LINE_WIDTH_M, 0.0)
                        } else {
                            OverlayMeshBuilder.grid(
                                center.x,
                                center.z,
                                GridConfig.GRID_RADIUS_M,
                                GridConfig.CHECK_GRID_STEP_M,
                                GridConfig.LINE_WIDTH_M,
                                0.0,
                            )
                        }
                    }
                val mesh = MeshFactory.offMain { MeshFactory.resource(MeshFactory.model(data), "ground_grid") }
                groundGrid.components.set(ModelComponent(mesh, materials.grid))
                groundGrid.enabled = gridMode != GridMode.OFF
                gridMesh?.close()
                gridMesh = mesh
                gridTriangles = data.triangleCount
                onGridReady?.invoke()
                onGridReady = null
            }
    }

    /** Runs [action] once the first grid is on screen, or now if it already is. */
    fun whenGridReady(action: () -> Unit) {
        if (gridMesh != null) action() else onGridReady = action
    }

    private var onGridReady: (() -> Unit)? = null

    fun dispose() {
        gridJob?.cancel()
        GaiaLog.evt("garden_disposed")
        items.onBuilt = null
        items.dispose()
        shadows.dispose()
        overlays.dispose()
        guides.dispose()
        labels.dispose()
        root.destroy()
        gridMesh?.close()
        gridMesh = null
        materials.dispose()
    }

    private companion object {
        val GROUND_COLLIDER_SIZE = Vector3(400f, 0.02f, 400f)
        const val GROUND_COLLIDER_HALF_THICKNESS = 0.01
    }
}
