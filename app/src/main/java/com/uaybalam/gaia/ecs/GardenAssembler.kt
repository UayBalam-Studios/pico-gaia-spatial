package com.uaybalam.gaia.ecs

import android.content.Context
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Component
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.HoverEffectComponent
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelComponent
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
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.GardenMenuConfig
import com.uaybalam.gaia.core.config.QuickMenuConfig
import com.uaybalam.gaia.core.config.StepCardConfig
import com.uaybalam.gaia.core.config.GridConfig
import com.uaybalam.gaia.core.config.LabelConfig
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.Snap
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.AlignTransform
import com.uaybalam.gaia.core.garden.AlignmentFlow
import com.uaybalam.gaia.core.garden.BoundsSource
import com.uaybalam.gaia.core.garden.Clearance
import com.uaybalam.gaia.core.garden.GardenBounds
import com.uaybalam.gaia.core.garden.GardenBoundsRule
import com.uaybalam.gaia.core.garden.LabelPlacement
import com.uaybalam.gaia.core.garden.LodState
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PinchPurpose
import com.uaybalam.gaia.core.garden.ShadowCaster
import com.uaybalam.gaia.core.garden.ShadowMath
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.geom.edgeEnd
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.core.plan.Measurement
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PlacedItem
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.plan.SiteMarker
import com.uaybalam.gaia.core.rules.ItemStatus
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.data.catalog.CatalogSource
import com.uaybalam.gaia.data.models.ModelLibrary
import com.uaybalam.gaia.data.models.ModelSource
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.domain.GroundSession
import com.uaybalam.gaia.domain.PlanRules
import com.uaybalam.gaia.domain.PlanSession
import com.uaybalam.gaia.domain.RulesState
import com.uaybalam.gaia.domain.SunSession
import com.uaybalam.gaia.domain.SunState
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
 * with it: `GardenRoot` holds GroundCollider, GroundGrid, PlanRoot (ItemsRoot, ShadowRoot, OverlayRoot, BoundsOutline), GuideRoot,
 * the SunLight, and the dock, notice, quick menu, item picker and step card panels. It keeps the content assemblers in step with
 * the plan and the alignment. Main thread, except the mesh building it starts off it.
 *
 * Since 2026-11-27 (headset feedback): the placing grid keeps to the garden's bounds (`GardenBoundsRule`), built once for them
 * instead of following the user, with the markers' bounds outlined in dashes; and Hide plan turns PlanRoot and the grid off and back
 * on, with their colliders, rebuilding nothing.
 */
class GardenAssembler(
    private val session: GardenSession,
    private val plans: PlanSession,
    private val catalogs: CatalogSource,
    private val rules: PlanRules,
    private val models: ModelSource,
    private val sun: SunSession,
    private val ground: GroundSession,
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

    /** The bar under the dock that drags it, like a system window's (2026-11-24, the human's ask). */
    val dockBar = Entity()
    val noticeEntity = Entity()

    /** An item's quick menu, which a long pinch opens (2026-11-25); `QuickMenuPlacer` places and hides it. */
    val quickMenuEntity = Entity()

    /** The item picker (2026-11-27); `ItemPickerPlacer` places and hides it. */
    val pickerEntity = Entity()

    /** The step card (2026-11-27); `StepCardPlacer` places and hides it. */
    val stepCardEntity = Entity()

    /** The garden menu (2026-11-27); `GardenMenuPlacer` places and hides it. */
    val gardenMenuEntity = Entity()

    /** The markers' bounds, dashed, when the plan has no boundary to show them (2026-11-27). */
    private val boundsOutline = Entity()
    private var boundsMesh: MeshResource? = null
    private var boundsJob: Job? = null
    private var boundsShown: GardenBounds? = null
    val materials = MaterialSet()

    /** Whether the garden itself wants the SunLight on (D-26). */
    val lightOn: Boolean get() = session.state.value.lightMode != LightMode.UNLIT_BAKED

    private val items = ItemAssembler(itemsRoot, materials, plans, clock, scope)
    private val shadows = ShadowAssembler(shadowRoot, materials, clock, scope)
    private val light = SunLightAssembler(sunLight)
    private val overlays = OverlayAssembler(overlayRoot, materials, session, scope)
    private val labels = LabelAssembler(overlayRoot, guideRoot, session, scope, setOf(context.getString(R.string.clear_overlaps)))
    private val mapping = MappingOverlays(overlayRoot, materials, session, clock, scope, labels::setLiveLabels)
    private val guides = GuideAssembler(guideRoot, materials, context, scope, labels::setGuideLabels)

    private var gridMesh: MeshResource? = null
    private var gridJob: Job? = null
    private var gridMode = GridMode.OFF
    private var gridStepM = GridConfig.CHECK_GRID_STEP_M
    private var gridCenterX = Double.NaN
    private var gridCenterZ = Double.NaN
    private var gridPsi0Deg = 0.0

    /** The bounds the placing grid keeps to, or null when it follows the user; and what it was last built for. */
    private var gridBounds: GardenBounds? = null
    private var builtPolygon: List<Vec2>? = null
    private var builtStepM = Double.NaN
    private var builtPsi0Deg = Double.NaN
    private var planHidden = false
    private var lastLabelInput: LabelInput? = null
    private var groundY = 0.0
    private var transform: AlignTransform? = null
    private var alignedAtMs = 0L
    private var planVisibleReported = false
    private var input: SceneInput? = null

    /** The triangles in the scene (`garden_ready tris`). */
    val triangles: Int get() = gridTriangles + items.triangles

    private var gridTriangles = 0

    /** Adds the tree to the Stage's content. */
    fun attach(
        content: SpatialViewContent,
        dock: Component,
        notice: Component,
        quickMenu: Component,
        picker: Component,
        stepCard: Component,
        gardenMenu: Component,
    ) {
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
        boundsOutline.enabled = false
        planRoot.addChild(boundsOutline)
        root.addChild(planRoot)
        root.addChild(guideRoot)

        light.attach(root, session.state.value.lightMode)

        dockEntity.components.set(dock)
        attachDockBar()
        root.addChild(dockEntity)
        noticeEntity.components.set(notice)
        noticeEntity.enabled = false
        root.addChild(noticeEntity)
        quickMenuEntity.components.set(quickMenu)
        quickMenuEntity.enabled = false
        quickMenuEntity.setPosition(0.0, QuickMenuConfig.HIDDEN_Y_M, 0.0)
        root.addChild(quickMenuEntity)
        pickerEntity.components.set(picker)
        pickerEntity.enabled = false
        pickerEntity.setPosition(0.0, QuickMenuConfig.HIDDEN_Y_M, 0.0)
        root.addChild(pickerEntity)
        stepCardEntity.components.set(stepCard)
        stepCardEntity.enabled = false
        stepCardEntity.setPosition(0.0, StepCardConfig.HIDDEN_Y_M, 0.0)
        root.addChild(stepCardEntity)
        gardenMenuEntity.components.set(gardenMenu)
        gardenMenuEntity.enabled = false
        gardenMenuEntity.setPosition(0.0, GardenMenuConfig.HIDDEN_Y_M, 0.0)
        root.addChild(gardenMenuEntity)
        setGroundY(session.state.value.groundOffsetM)
        items.onBuilt = ::reportPlanVisible
    }

    /**
     * A light pill below the dock's bottom edge, in the dock's tilted plane, with a larger box to aim at. Any standard input drags
     * it (`GardenSession`); it lights up where the user looks or points, as items do.
     */
    private fun attachDockBar() {
        val mesh = MeshResource.createPlane(DockConfig.BAR_W_M.toFloat(), DockConfig.BAR_H_M.toFloat(), (DockConfig.BAR_H_M / 2).toFloat())
        dockBar.components.set(ModelComponent(mesh, materials.solid(VisualConfig.DOCK_BAR_3D, LightMode.UNLIT_BAKED)))
        val hit = ShapeResource.createBox(Vector3(DockConfig.BAR_HIT_W_M.toFloat(), DockConfig.BAR_HIT_H_M.toFloat(), DockConfig.BAR_HIT_D_M.toFloat()))
        dockBar.components.set(CollisionComponent(listOf(hit), PhysicsMaterialResource()))
        dockBar.components.set(InteractableComponent())
        if (PlatformConfig.ITEM_HOVER) dockBar.components.set(HoverEffectComponent())
        dockBar.setPosition(0.0, -(DockConfig.H_M / 2 + DockConfig.BAR_GAP_M + DockConfig.BAR_H_M / 2), 0.0)
        dockEntity.addChild(dockBar)
    }

    /**
     * Whether a pointer event's entity can be the ground: its collider or grid, or anything that answers as the ground, but never the
     * dock or the notice, whose presses are their own.
     */
    fun isGround(entity: Entity): Boolean =
        entity == groundCollider ||
            entity == groundGrid ||
            (
                entity != dockEntity && entity != noticeEntity && entity != quickMenuEntity && entity != pickerEntity &&
                    entity != stepCardEntity && entity != gardenMenuEntity && resolve(entity) == TapTarget.Ground
            )

    /** While a two-hand twist runs, its item shows at the twist's live yaw without touching the plan. */
    private fun twisted(items: List<PlacedItem>, mode: EditorMode): List<PlacedItem> {
        val twist = mode as? EditorMode.Twisting ?: return items
        return items.map { if (it.uid == twist.uid) it.copy(yawDeg = twist.live()) else it }
    }

    /** What a pinch landed on (SP-06). */
    fun resolve(entity: Entity): TapTarget {
        if (entity == dockBar) return TapTarget.DockBar
        items.uidOf(entity)?.let { return TapTarget.Item(it) }
        overlays.markerOf(entity)?.let { return TapTarget.Marker(it) }
        mapping.cornerOf(entity)?.let { return TapTarget.Corner(it) }
        mapping.postOf(entity)?.let { return TapTarget.Post(it) }
        mapping.pinOf(entity)?.let { return TapTarget.Pin(it) }
        return TapTarget.Ground
    }

    /** The tickers this scene adds to [FrameDriver]. */
    val tickers: List<FrameDriver.Ticker> get() = listOf(this, overlays, mapping, labels)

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
        val dockBlockers: Set<String>,
        val showLabels: Boolean,
        val labelScale: Double,
        val revealedMarker: MarkerId?,
        val align: AlignState,
        val grid: GridMode,
        val gridStepM: Double,
        val psi0Deg: Double,
        val mode: EditorMode,
        val corners: List<Vec2>,
        val selectedCorner: Int?,
        val selectedPinUid: String?,
        val measurements: List<Measurement>,
        val pins: List<Pin>,
        val rules: RulesState,
        val lod: Map<String, LodState>,
        val autoDy: Map<String, Double>,
        val library: ModelLibrary?,
        val forcePh: Boolean,
        val modelsMissing: Set<String>,
        val lightMode: LightMode,
        val sun: SunState,
        val bounds: GardenBounds?,
        val hidden: Boolean,
    )

    /** What comes from outside the plan and the session, grouped because `combine` takes five flows at most. */
    private data class Surroundings(val library: ModelLibrary?, val sun: SunState, val autoDy: Map<String, Double>)

    /** Everything the plan's labels depend on, so they rebuild only when one of these changes. */
    private data class LabelInput(
        val markers: List<SiteMarker>,
        val units: UnitSystem,
        val showLabels: Boolean,
        val inStep: Boolean,
        val walking: List<Vec2>?,
        val revealedMarker: MarkerId?,
        val selectedUid: String?,
        val selectedPinUid: String?,
        val dragAt: Vec2?,
        val selectedItem: PlacedItem?,
        val selectedBase: Double,
        val catalog: Catalog?,
        val corners: List<Vec2>,
        val measurements: List<Measurement>,
        val pins: List<Pin>,
        val clearances: List<Clearance>,
    )

    /** Keeps the entities in step until the Stage's scope ends. */
    fun observe() {
        scope.launch {
            val surroundings = combine(models.state, sun.state, ground.state) { library, sun, floors -> Surroundings(library, sun, floors.autoDy) }
            combine(session.state, plans.state, catalogs.state, rules.state, surroundings) { garden, plan, catalog, ruled, around ->
                val mode = plan.editor.mode
                val dragging = mode as? EditorMode.Dragging
                val psi0 = SiteFrame.psi0(plan.plan.plot)
                val placing =
                    AlignmentFlow.canEdit(garden.align, plan.plan) &&
                        (mode is EditorMode.Armed || mode is EditorMode.Moving || mode is EditorMode.Dragging)
                SceneInput(
                    items = twisted(plan.plan.items, mode),
                    catalog = (catalog as? CatalogState.Ready)?.catalog,
                    markers = plan.plan.site.markers,
                    units = plan.plan.units,
                    selectedUid = plan.editor.selectedUid,
                    moving = mode is EditorMode.Moving,
                    dragUid = dragging?.uid,
                    dragAt = dragging?.live(),
                    faded = garden.faded,
                    dockBlockers = garden.dockBlockers,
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
                    psi0Deg = psi0,
                    mode = mode,
                    corners = plan.plan.plot.vertices,
                    selectedCorner = plan.editor.selectedCorner,
                    selectedPinUid = plan.editor.selectedPinUid,
                    measurements = plan.plan.measurements,
                    pins = plan.plan.pins,
                    rules = ruled,
                    lod = garden.lod,
                    autoDy = around.autoDy,
                    library = around.library,
                    forcePh = garden.forcePh,
                    modelsMissing = garden.modelsMissing,
                    lightMode = garden.lightMode,
                    sun = around.sun,
                    bounds = GardenBoundsRule.of(plan.plan),
                    hidden = garden.planHidden,
                )
            }.distinctUntilChanged().collect(::apply)
        }
    }

    private fun apply(next: SceneInput) {
        val previous = input
        input = next
        if (previous?.align?.groundY != next.align.groundY) setGroundY(next.align.groundY)
        if (previous?.align?.transform != next.align.transform) setAlignment(next.align.transform)
        if (previous?.hidden != next.hidden) setPlanHidden(next.hidden)
        applyPickable(next)
        items.sync(
            ItemsInput(
                next.items,
                next.catalog,
                next.dragUid,
                next.dragAt,
                next.faded,
                next.rules.result,
                next.autoDy,
                next.lod,
                next.library,
                next.forcePh,
                next.modelsMissing,
                next.lightMode,
                next.dockBlockers,
            ),
        )
        light.update(next.sun, next.align.transform, next.lightMode)
        updateShadows(next, previous)
        overlays.setMarkers(next.markers)
        updateSelection(next)
        mapping.update(mappingInput(next))
        if (previous?.align != next.align || previous.units != next.units || previous.markers != next.markers || previous.corners != next.corners) {
            guides.update(next.align, next.units, ringM(next))
        }
        if (next.psi0Deg != gridPsi0Deg) setGridTurn(next.psi0Deg)
        gridBounds = next.bounds
        setGrid(next.grid, next.gridStepM)
        showBounds(next.bounds?.takeIf { it.source == BoundsSource.MARKERS })
        labels.scale = next.labelScale
        val labelInput = labelInput(next)
        if (labelInput != lastLabelInput) {
            lastLabelInput = labelInput
            labels.setPlanLabels(planLabels(next))
        }
    }

    /**
     * During alignment steps a pinch means the real ground, so nothing else takes it (FR-06). Otherwise each kind of thing answers
     * only in the modes where SP-06 gives it a job, and elsewhere the pinch goes through to the ground beneath it.
     */
    private fun applyPickable(next: SceneInput) {
        // A hidden plan takes no pinches either (2026-11-27).
        val aligned = next.align.step == AlignStep.Aligned && !next.hidden
        val mode = next.mode
        val idle = mode == EditorMode.Idle
        val measuring = mode is EditorMode.Measuring
        items.setCollidersOn(aligned)
        overlays.setCollidersOn(aligned && (idle || measuring))
        mapping.setPickable(
            corners = aligned && (idle || measuring || mode is EditorMode.MovingCorner),
            posts = aligned && idle,
            pins = aligned && (idle || measuring),
        )
    }

    /**
     * How far apart the saved spots being found are, while the second is still to come (2026-11-27): the markers for MARKERS, the two
     * corners for CORNERS and FIT. Null in other steps.
     */
    private fun ringM(next: SceneInput): Double? {
        val purpose = (next.align.step as? AlignStep.PinchB)?.purpose ?: return null
        return when (purpose) {
            PinchPurpose.MARKERS -> {
                val a = next.markers.firstOrNull { it.id == MarkerId.A } ?: return null
                val b = next.markers.firstOrNull { it.id == MarkerId.B } ?: return null
                Vec2(a.x, a.z).distanceTo(Vec2(b.x, b.z))
            }
            PinchPurpose.CORNERS, PinchPurpose.FIT -> {
                val i = next.corners.getOrNull(next.align.cornerI) ?: return null
                val j = next.corners.getOrNull(next.align.cornerJ) ?: return null
                i.distanceTo(j)
            }
            PinchPurpose.NEW_MARKERS -> null
        }
    }

    private fun mappingInput(next: SceneInput): MappingInput {
        val catalog = next.catalog
        val walk = (next.mode as? EditorMode.Walking)?.points
        val outside = ArrayList<Obb>()
        val warnings = ArrayList<Obb>()
        if (catalog != null) {
            for (item in next.items) {
                // A selected item shows its white outline, and a dragged one's status isn't known until it lands (SP-04).
                if (item.uid == next.selectedUid || item.uid == next.dragUid) continue
                val status = next.rules.result.status(item.uid)
                if (!status.isWarning) continue
                val type = catalog[item.typeId] ?: continue
                if (status == ItemStatus.Outside) outside += item.footprint(type) else warnings += item.footprint(type)
            }
        }
        return MappingInput(
            corners = if (walk == null) next.corners else emptyList(),
            selectedCorner = next.selectedCorner,
            walk = walk,
            measurements = next.measurements,
            pendingA = (next.mode as? EditorMode.Measuring)?.pendingA,
            pins = next.pins,
            clearances = if (next.dragUid == null && next.rules.clearanceUid == next.selectedUid) next.rules.clearances else emptyList(),
            outside = outside,
            warnings = warnings,
            units = next.units,
        )
    }

    private fun labelInput(next: SceneInput): LabelInput {
        val selected = next.selectedUid?.let { uid -> next.items.firstOrNull { it.uid == uid } }
        return LabelInput(
            markers = next.markers,
            units = next.units,
            showLabels = next.showLabels,
            inStep = next.align.step != AlignStep.Aligned,
            walking = (next.mode as? EditorMode.Walking)?.points,
            revealedMarker = next.revealedMarker,
            selectedUid = next.selectedUid,
            selectedPinUid = next.selectedPinUid,
            dragAt = next.dragAt,
            selectedItem = selected,
            selectedBase = selected?.let { baseOf(it, next) } ?: 0.0,
            catalog = next.catalog,
            corners = next.corners,
            measurements = next.measurements,
            pins = next.pins,
            clearances = next.rules.clearances.takeIf { next.dragUid == null && next.rules.clearanceUid == next.selectedUid }.orEmpty(),
        )
    }

    /** An item's base above the ground (FR-08). */
    private fun baseOf(item: PlacedItem, next: SceneInput): Double = next.rules.result.baseM(item) + (next.autoDy[item.uid] ?: 0.0)

    private fun updateShadows(next: SceneInput, previous: SceneInput?) {
        val catalog = next.catalog ?: return
        val footprintsChanged =
            previous == null || previous.items != next.items || previous.dragAt != next.dragAt || previous.catalog != next.catalog
        if (footprintsChanged) shadows.updateContact(next.items.mapNotNull { footprintOf(it, next, catalog) })
        val castersChanged =
            footprintsChanged || previous?.rules?.result != next.rules.result || previous?.autoDy != next.autoDy ||
                hiddenIn(previous?.lod) != hiddenIn(next.lod) || previous?.library !== next.library ||
                previous?.forcePh != next.forcePh || previous?.modelsMissing != next.modelsMissing
        val sunChanged = previous?.sun?.planDir != next.sun.planDir || previous?.sun?.shadows != next.sun.shadows
        if (!castersChanged && !sunChanged) return
        val dir = next.sun.planDir.takeIf { next.sun.shadows }
        shadows.updateSun(if (dir != null) castersOf(next, catalog) else emptyList(), dir, debounce = !castersChanged)
    }

    /** A model and its box cast the same shadow, so only an item hiding or coming back changes them. */
    private fun hiddenIn(lod: Map<String, LodState>?): Set<String> = lod.orEmpty().filterValues { it == LodState.HIDDEN }.keys

    private fun footprintOf(item: PlacedItem, next: SceneInput, catalog: Catalog): Obb? {
        val type = catalog[item.typeId] ?: return null
        val at = if (item.uid == next.dragUid) next.dragAt ?: item.position else item.position
        return item.footprint(type).copy(center = at)
    }

    /** Every item not hidden by distance, with its model's hull, or its `PH_` box's corners when it has no model (FR-28). */
    private fun castersOf(next: SceneInput, catalog: Catalog): List<ShadowCaster> =
        next.items.mapNotNull { item ->
            if (next.lod[item.uid] == LodState.HIDDEN) return@mapNotNull null
            val type = catalog[item.typeId] ?: return@mapNotNull null
            val footprint = footprintOf(item, next, catalog) ?: return@mapNotNull null
            val hull =
                items.modelOf(type)?.meta?.hull.takeUnless { next.forcePh }
                    ?: ShadowMath.boxHull(type.footprintW, type.heightM, type.footprintD)
            ShadowCaster(hull, baseOf(item, next), footprint)
        }

    private fun updateSelection(next: SceneInput) {
        val item = next.selectedUid?.let { uid -> next.items.firstOrNull { it.uid == uid } }
        val type = item?.let { next.catalog?.get(it.typeId) }
        val at = item?.let { if (it.uid == next.dragUid) next.dragAt ?: it.position else it.position }
        overlays.setSelection(type, at, item?.yawDeg ?: 0.0, next.moving)
    }

    /** The map's labels and the selected item's (SP-04, SP-05). "Labels" off hides them, except during alignment and boundary steps. */
    private fun planLabels(next: SceneInput): List<LabelSpec> {
        val specs = ArrayList<LabelSpec>()
        val walk = (next.mode as? EditorMode.Walking)?.points
        val inStep = next.align.step != AlignStep.Aligned || walk != null
        if (walk != null) {
            for (i in 0 until walk.size - 1) specs += edgeLabel(walk[i], walk[i + 1], next.units)
        } else if (next.showLabels || inStep) {
            for (i in next.corners.indices) specs += edgeLabel(next.corners[i], next.corners.edgeEnd(i), next.units)
        }
        for (pin in next.pins) {
            if (next.showLabels || pin.uid == next.selectedPinUid) {
                val at = Vec3(pin.x, OverlayConfig.PIN_LABEL_UP_M, pin.z)
                specs += LabelSpec(pin.label, LabelConfig.PIN_TEXT_M) { at }
            }
        }
        if (next.showLabels) {
            for (tape in next.measurements) {
                val middle = (tape.a + tape.b) * HALF
                val at = Vec3(middle.x, OverlayConfig.TAPE_LABEL_UP_M, middle.z)
                specs += LabelSpec(Units.length(tape.length, next.units), LabelConfig.TEXT_M) { at }
            }
            if (next.dragUid == null && next.rules.clearanceUid == next.selectedUid) {
                for (line in next.rules.clearances) {
                    val middle = (line.from + line.to) * HALF
                    val at = Vec3(middle.x, OverlayConfig.CLEARANCE_LABEL_UP_M, middle.z)
                    val text = if (line.overlaps) context.getString(R.string.clear_overlaps) else Units.length(line.distance, next.units)
                    specs += LabelSpec(text, LabelConfig.TEXT_M) { at }
                }
            }
        }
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
            val top = baseOf(item, next) + type.heightM
            specs += LabelSpec(text, LabelConfig.TEXT_M) { viewer -> LabelPlacement.item(center, top, type.footprintW, type.footprintD, viewer) }
        }
        return specs
    }

    /** A side's length, 0.55 m up and 0.30 m outside its middle (SP-05). */
    private fun edgeLabel(a: Vec2, b: Vec2, units: UnitSystem): LabelSpec {
        val length = a.distanceTo(b)
        val along = if (length > 0.0) (b - a) * (1 / length) else Vec2.ZERO
        val middle = (a + b) * HALF + Vec2(along.z, -along.x) * OverlayConfig.EDGE_LABEL_OUT_M
        val at = Vec3(middle.x, OverlayConfig.EDGE_LABEL_UP_M, middle.z)
        return LabelSpec(Units.length(length, units), LabelConfig.EDGE_TEXT_M) { at }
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
        planRoot.enabled = !planHidden
        placeGrid()
        if (gridMode == GridMode.PLACE) gridCenterX = Double.NaN
        if (first) {
            alignedAtMs = clock.elapsedMs()
            planVisibleReported = false
        }
    }

    /**
     * Hide plan (2026-11-27): PlanRoot and the grid go off and come back exactly as they were, with nothing rebuilt; their colliders
     * follow in [applyPickable]. The alignment's guides stay, since a set-up step's taps still count while it's hidden.
     */
    private fun setPlanHidden(hidden: Boolean) {
        planHidden = hidden
        planRoot.enabled = transform != null && !hidden
        groundGrid.enabled = gridMesh != null && gridShows()
    }

    /** The grid shows in its modes; Hide plan hides the placing grid, but never the ground check's, which a set-up step needs. */
    private fun gridShows(): Boolean = gridMode != GridMode.OFF && !(planHidden && gridMode == GridMode.PLACE)

    /**
     * The markers' bounds as a dashed outline on the ground, in the markers' cyan, so the user sees where the garden ends; built when
     * they change. A boundary shows itself, so it needs none.
     */
    private fun showBounds(bounds: GardenBounds?) {
        if (bounds == boundsShown) return
        boundsShown = bounds
        boundsJob?.cancel()
        if (bounds == null) {
            boundsOutline.enabled = false
            return
        }
        val polygon = bounds.polygon
        boundsJob =
            scope.launch {
                val mesh =
                    MeshFactory.offMain {
                        val edges = polygon.indices.map { polygon[it] to polygon[(it + 1) % polygon.size] }
                        val data =
                            OverlayMeshBuilder.dashes(
                                edges,
                                GridConfig.BOUNDS_LINE_WIDTH_M,
                                GridConfig.BOUNDS_DASH_M,
                                GridConfig.BOUNDS_GAP_M,
                                GridConfig.BOUNDS_LIFT_M,
                            )
                        MeshFactory.resource(MeshFactory.model(data), "garden_bounds")
                    }
                val current = boundsOutline.components[ModelComponent::class.java]
                if (current == null) boundsOutline.components.set(ModelComponent(mesh, materials.marker)) else current.mesh = mesh
                boundsOutline.enabled = true
                boundsMesh?.close()
                boundsMesh = mesh
                GaiaLog.evt("garden_bounds", "source" to BoundsSource.MARKERS.evt, "corners" to polygon.size)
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
        builtPolygon = null
        groundGrid.enabled = false
        placeGrid()
        rebuildGridIfMoved()
    }

    /** A boundary change turned the site frame: the grid's lines follow it (FR-24). */
    private fun setGridTurn(psi0Deg: Double) {
        gridPsi0Deg = psi0Deg
        placeGrid()
        if (gridMode == GridMode.PLACE) {
            gridCenterX = Double.NaN
            builtPolygon = null
        }
    }

    /** In the ground check the grid is in the Stage frame; while placing, in the site frame, so it lines up with the snap points. */
    private fun placeGrid() {
        val plan = transform
        if (gridMode == GridMode.PLACE && plan != null) {
            groundGrid.setPosition(plan.tx, groundY + GridConfig.LINE_LIFT_M, plan.tz)
            groundGrid.setYaw(plan.psiDeg + gridPsi0Deg)
        } else {
            groundGrid.setPosition(0.0, groundY + GridConfig.LINE_LIFT_M, 0.0)
            groundGrid.setYaw(0.0)
        }
    }

    /**
     * The ground check's grid follows the user, rebuilt when they've moved more than [GridConfig.REBUILD_MOVE_M] while it shows, and
     * so does the placing grid of a plan with no bounds. A placing grid with bounds is built once for them (2026-11-27).
     */
    override fun tick(nowMs: Long) {
        if (gridMode != GridMode.OFF) rebuildGridIfMoved()
    }

    private fun rebuildGridIfMoved() {
        val bounds = gridBounds
        if (gridMode == GridMode.PLACE && bounds != null) {
            if (bounds.polygon == builtPolygon && gridStepM == builtStepM && gridPsi0Deg == builtPsi0Deg) return
            builtPolygon = bounds.polygon
            builtStepM = gridStepM
            builtPsi0Deg = gridPsi0Deg
            buildGrid(Vec2.ZERO, bounds.polygon.map { SiteFrame.toSite(it, gridPsi0Deg) })
            return
        }
        builtPolygon = null
        val center = gridCenter() ?: return
        if (!gridCenterX.isNaN() && hypot(center.x - gridCenterX, center.z - gridCenterZ) <= GridConfig.REBUILD_MOVE_M) return
        gridCenterX = center.x
        gridCenterZ = center.z
        buildGrid(center, null)
    }

    private fun gridCenter(): Vec2? =
        when (gridMode) {
            GridMode.OFF -> null
            GridMode.CHECK -> session.userGround() ?: Vec2.ZERO
            GridMode.PLACE -> SiteFrame.toSite(session.userPose()?.position ?: Vec2.ZERO, gridPsi0Deg)
        }

    /** The grid around [center], or kept to [bounds] (site frame) when there are bounds to keep to. */
    private fun buildGrid(center: Vec2, bounds: List<Vec2>?) {
        val mode = gridMode
        val step = gridStepM
        gridJob?.cancel()
        gridJob =
            scope.launch {
                val data =
                    withContext(Dispatchers.Default) {
                        if (bounds != null) {
                            OverlayMeshBuilder.clippedGrid(bounds, step, GridConfig.LINE_WIDTH_M, 0.0, GridConfig.MAX_LINES_PER_AXIS)
                        } else if (mode == GridMode.PLACE) {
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
                val current = groundGrid.components[ModelComponent::class.java]
                if (current == null) groundGrid.components.set(ModelComponent(mesh, materials.grid)) else current.mesh = mesh
                groundGrid.enabled = gridShows()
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
        boundsJob?.cancel()
        boundsMesh?.close()
        boundsMesh = null
        GaiaLog.evt("garden_disposed")
        items.onBuilt = null
        items.dispose()
        shadows.dispose()
        overlays.dispose()
        mapping.dispose()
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
        const val HALF = 0.5
    }
}
