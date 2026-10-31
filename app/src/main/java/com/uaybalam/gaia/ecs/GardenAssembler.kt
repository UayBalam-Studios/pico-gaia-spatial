package com.uaybalam.gaia.ecs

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
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.GridConfig
import com.uaybalam.gaia.core.geom.Quat
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.mesh.OverlayMeshBuilder
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The garden's entity tree (SP-03), in Stage coordinates and meters. Created with the Stage's composition and destroyed
 * with it: `GardenRoot` holds GroundCollider, GroundGrid, an empty PlanRoot (ItemsRoot, ShadowRoot, OverlayRoot), GuideRoot,
 * the SunLight, and the dock and notice panels. Main thread, except the mesh building it starts off it.
 */
class GardenAssembler(
    private val session: GardenSession,
    private val scope: CoroutineScope,
) : FrameDriver.Ticker {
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

    private var gridMesh: MeshResource? = null
    private var gridJob: Job? = null
    private var gridCenterX = Double.NaN
    private var gridCenterZ = Double.NaN
    private var groundY = 0.0

    /** The triangles in the scene (`garden_ready tris`). */
    var triangles = 0
        private set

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

        // The light shines along its entity's local −Z (knowledge base 6.1). DBG `probe_light` turns it on.
        val forward = Vec3(VisualConfig.SUN_FIXED_DIR[0], VisualConfig.SUN_FIXED_DIR[1], VisualConfig.SUN_FIXED_DIR[2]) * -1.0
        sunLight.transform.setQuaternion(Quat.lookRotation(forward).toSdk())
        sunLight.components.set(
            DirectionalLightComponent(MaterialSet.color(VisualConfig.SUN_COLOR), VisualConfig.SUN_LUX, true).apply {
                shadowProjectionType = ShadowProjectionType.Auto()
            }
        )
        sunLight.enabled = false
        root.addChild(sunLight)

        dockEntity.components.set(dock)
        root.addChild(dockEntity)
        noticeEntity.components.set(notice)
        noticeEntity.enabled = false
        root.addChild(noticeEntity)
        setGroundY(session.state.value.groundOffsetM)
    }

    /** Moves the ground collider's top and the grid to [y] (FR-08). */
    fun setGroundY(y: Double) {
        groundY = y
        groundCollider.setPosition(0.0, y - GROUND_COLLIDER_HALF_THICKNESS, 0.0)
        groundGrid.setPosition(0.0, y + GridConfig.LINE_LIFT_M, 0.0)
    }

    /** Shows or hides the grid; it builds around the user's feet the first time. */
    fun showGrid(show: Boolean) {
        groundGrid.enabled = show
        if (show) rebuildGridIfMoved()
    }

    /** The grid follows the user, rebuilt when they've moved more than [GridConfig.REBUILD_MOVE_M] while it shows. */
    override fun tick(nowMs: Long) {
        if (groundGrid.enabled) rebuildGridIfMoved()
    }

    private fun rebuildGridIfMoved() {
        val head = session.hmd
        val x = if (head.valid) head.x else 0.0
        val z = if (head.valid) head.z else 0.0
        if (!gridCenterX.isNaN() && hypot(x - gridCenterX, z - gridCenterZ) <= GridConfig.REBUILD_MOVE_M) return
        gridCenterX = x
        gridCenterZ = z
        buildGrid(x, z)
    }

    private fun buildGrid(x: Double, z: Double) {
        gridJob?.cancel()
        gridJob =
            scope.launch {
                val data =
                    withContext(Dispatchers.Default) {
                        OverlayMeshBuilder.grid(
                            x,
                            z,
                            GridConfig.GRID_RADIUS_M,
                            GridConfig.CHECK_GRID_STEP_M,
                            GridConfig.LINE_WIDTH_M,
                            0.0,
                        )
                    }
                val mesh = MeshFactory.offMain { MeshFactory.resource(MeshFactory.model(data), "ground_grid") }
                groundGrid.components.set(ModelComponent(mesh, materials.grid))
                gridMesh?.close()
                gridMesh = mesh
                triangles = data.triangleCount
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
        root.destroy()
        gridMesh?.close()
        gridMesh = null
    }

    private companion object {
        val GROUND_COLLIDER_SIZE = Vector3(400f, 0.02f, 400f)
        const val GROUND_COLLIDER_HALF_THICKNESS = 0.01
    }
}
