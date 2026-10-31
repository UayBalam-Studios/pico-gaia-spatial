package com.uaybalam.gaia.debug.probes

import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.mesh.MeshTrackingManager
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneOrientation
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.uaybalam.gaia.core.config.GroundConfig
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Phase 1's plane, mesh and tracking probes (task 9). `probe_planes` starts `PlaneTrackingManager` and, every 2 s for
 * 60 s, logs the FLOOR or upward-facing planes within 0.30 m of groundY (→ `GROUND_MODE`). Updates may arrive on any
 * thread, so they go into a concurrent map. `probe_mesh` and `probe_tracking` only report state. Main thread.
 */
class PlaneProbe(private val session: GardenSession, private val scope: CoroutineScope) {
    private val planes = ConcurrentHashMap<UUID, PlaneAnchor>()
    private var job: Job? = null
    private var subscription: Cancellable? = null

    fun runPlanes() {
        stop()
        planes.clear()
        job =
            scope.launch {
                val started =
                    runCatching {
                        // Subscribe before start() (Conjure: loadAllAnchors returns nothing until RUNNING).
                        subscription = PlaneTrackingManager.subscribeAnchorUpdate(::onUpdate)
                        PlaneTrackingManager.start()
                    }
                if (started.isFailure) {
                    GaiaLog.evt("probe_planes", "state" to "failed", "reason" to started.exceptionOrNull()?.javaClass?.simpleName)
                    return@launch
                }
                repeat(REPORTS) {
                    report()
                    delay(REPORT_MS)
                }
                stop()
            }
    }

    fun stop() {
        job?.cancel()
        job = null
        subscription?.let { runCatching { it.cancel() } }
        subscription = null
        runCatching { PlaneTrackingManager.stop() }
    }

    fun runMesh() {
        val state = runCatching { MeshTrackingManager.state.name }.getOrElse { it.javaClass.simpleName }
        GaiaLog.evt("probe_mesh", "state" to state)
    }

    /** The SDK documents no tracking state for the head pose; the provider's support state is the nearest thing. */
    fun runTracking() {
        GaiaLog.evt("probe_tracking", "state" to if (session.hmd.valid) "pose_valid" else "no_pose", "documented" to false)
    }

    private fun onUpdate(update: AnchorUpdate<PlaneAnchor>) {
        when (update.event) {
            AnchorUpdate.Event.REMOVED -> planes.remove(update.anchor.anchorUUID)
            else -> planes[update.anchor.anchorUUID] = update.anchor
        }
    }

    private fun report() {
        val groundY = session.state.value.groundOffsetM
        val state = runCatching { PlaneTrackingManager.state.name }.getOrElse { it.javaClass.simpleName }
        val floors =
            planes.values.filter { plane ->
                plane.semantics == SemanticLabelType.FLOOR ||
                    (
                        plane.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD &&
                            abs(plane.transform.position.y - groundY) <= GroundConfig.PLANE_FLOOR_MAX_DY_M
                    )
            }
        val area = floors.maxOfOrNull { (it.boundingBoxSize.x * it.boundingBoxSize.y).toDouble() }
        GaiaLog.evt(
            "probe_planes",
            "state" to state,
            "floors" to floors.size,
            "min_y" to floors.minOfOrNull { it.transform.position.y },
            "max_y" to floors.maxOfOrNull { it.transform.position.y },
            "area" to area,
            "all" to planes.size,
        )
    }

    private companion object {
        const val REPORTS = 31
        const val REPORT_MS = 2000L
    }
}
