package com.uaybalam.gaia.data.ground

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.base.SemanticLabelType
import com.pico.spatial.sense.plane.PlaneAnchor
import com.pico.spatial.sense.plane.PlaneOrientation
import com.pico.spatial.sense.plane.PlaneTrackingManager
import com.uaybalam.gaia.core.config.GroundConfig
import com.uaybalam.gaia.core.geom.Hull
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.log.GaiaLog
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * `GROUND_MODE = PLANES` (FR-08): horizontal planes from plane tracking, which needs Full Space. Subscribing comes before
 * starting, and updates may arrive on any thread, so they go into a concurrent map and publish at most every
 * [GroundConfig.PLANES_REFRESH_MS] on [scope]. A plane's vertices are turned into Stage ground points and reduced to their hull,
 * because the docs don't say which local axes `boundingBoxSize` uses.
 */
class PlaneGroundSource(private val scope: CoroutineScope) : GroundSource {
    override val kind = "planes"

    private val anchors = ConcurrentHashMap<UUID, PlaneAnchor>()
    private val scheduled = AtomicBoolean(false)
    private val _planes = MutableStateFlow<List<StagePlane>>(emptyList())
    override val planes: StateFlow<List<StagePlane>> = _planes.asStateFlow()
    private var subscription: Cancellable? = null

    override var space: Entity? = null
        set(value) {
            field = value
            schedulePublish()
        }

    override fun start() {
        anchors.clear()
        val started =
            runCatching {
                subscription = PlaneTrackingManager.subscribeAnchorUpdate(::onUpdate)
                PlaneTrackingManager.start()
            }
        if (started.isFailure) GaiaLog.evt("ground_planes_failed", "reason" to started.exceptionOrNull()?.javaClass?.simpleName)
    }

    override fun stop() {
        subscription?.let { runCatching { it.cancel() } }
        subscription = null
        runCatching { PlaneTrackingManager.stop() }
        anchors.clear()
        _planes.value = emptyList()
    }

    private fun onUpdate(update: AnchorUpdate<PlaneAnchor>) {
        when (update.event) {
            AnchorUpdate.Event.REMOVED -> anchors.remove(update.anchor.anchorUUID)
            else -> anchors[update.anchor.anchorUUID] = update.anchor
        }
        schedulePublish()
    }

    private fun schedulePublish() {
        if (!scheduled.compareAndSet(false, true)) return
        scope.launch {
            delay(GroundConfig.PLANES_REFRESH_MS)
            scheduled.set(false)
            _planes.value = anchors.values.mapNotNull(::toStage)
        }
    }

    private fun toStage(anchor: PlaneAnchor): StagePlane? {
        val root = space ?: return null
        val floor = anchor.semantics == SemanticLabelType.FLOOR
        val up = anchor.planeOrientation == PlaneOrientation.HORIZONTAL_UPWARD
        if (!floor && !up) return null
        val rotation = anchor.transform.rotation.toQuat()
        val position = anchor.transform.position
        val points =
            anchor.vertices.map { vertex ->
                val turned = rotation.rotateVector(vertex)
                val world = Vector3(position.x + turned.x, position.y + turned.y, position.z + turned.z)
                val local = root.convertPositionFrom(world, null)
                Vec2(local.x.toDouble(), local.z.toDouble())
            }
        val outline = Hull.of(points)
        if (outline.size < MIN_RING) return null
        return StagePlane(outline, root.convertPositionFrom(position, null).y.toDouble(), floor, up)
    }

    private companion object {
        const val MIN_RING = 3
    }
}
