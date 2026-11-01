package com.uaybalam.gaia.domain

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.AlignTransform
import com.uaybalam.gaia.core.garden.AnchorNaming
import com.uaybalam.gaia.core.garden.AnchorPose
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.core.plan.OrphanAnchor
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.data.anchors.AnchorCreate
import com.uaybalam.gaia.data.anchors.AnchorStore
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What a load found, by marker. */
class MarkerLoad(val poses: Map<MarkerId, AnchorPose>, val reason: String?)

/**
 * The plan's world anchors (FR-07), for `AlignmentFlow`'s requests: creates and removals run one at a time, in order, and store
 * their ids on the plan that asked. An anchor that can't be removed now (anchor calls need Full Space) goes to [orphaned], so a
 * later garden visit can try again. Main thread.
 */
class SiteAnchors(
    private val storeFor: () -> AnchorStore,
    private val plans: PlanSession,
    private val coordinator: SessionCoordinator,
) {
    private val lock = Mutex()

    /** Remembers anchors still to remove; `PlanLibrary` keeps them in the index. */
    var orphaned: suspend (List<OrphanAnchor>) -> Unit = {}

    val available: Boolean get() = storeFor().available

    fun start() = storeFor().start()

    fun stop() = storeFor().stop()

    fun setSpace(space: Entity?) {
        storeFor().space = space
    }

    /** Waits at most `ANCHOR_LOAD_TIMEOUT_MS`, and doesn't wait for creates or removals still running. */
    suspend fun load(ids: Map<MarkerId, String>): MarkerLoad {
        val found = storeFor().load(ids.values, AlignConfig.ANCHOR_LOAD_TIMEOUT_MS)
        return MarkerLoad(markersOf(ids, found.poses), found.reason)
    }

    fun poses(ids: Map<MarkerId, String>): Map<MarkerId, AnchorPose> = markersOf(ids, storeFor().poses(ids.values))

    /** After `SetMarkers` or a pinched alignment: the old anchors go, and two new ones replace them. True if both were saved. */
    suspend fun replaceBoth(planId: String, transform: AlignTransform, old: Map<MarkerId, String>): Boolean {
        if (!available) return false
        return lock.withLock {
            val failed = removeEach(old.map { (marker, id) -> OrphanAnchor(marker, id) })
            if (failed.isNotEmpty()) orphaned(failed)
            val idA = create(planId, MarkerId.A, transform)
            val idB = create(planId, MarkerId.B, transform)
            store(planId, idA, idB)
            idA != null && idB != null
        }
    }

    /** After an ALIGNED(ANCHOR_ONE): only the one that didn't load is new. True if it was saved. */
    suspend fun createMissing(planId: String, transform: AlignTransform, marker: MarkerId): Boolean {
        if (!available) return false
        return lock.withLock {
            val id = create(planId, marker, transform)
            val plan = plans.state.value.plan
            val idA = if (marker == MarkerId.A) id else plan.site.marker(MarkerId.A)?.anchorId
            val idB = if (marker == MarkerId.B) id else plan.site.marker(MarkerId.B)?.anchorId
            store(planId, idA, idB)
            id != null
        }
    }

    /** Removes [anchors], logging each, and returns the ones that couldn't be removed yet. */
    suspend fun removeAll(anchors: List<OrphanAnchor>): List<OrphanAnchor> = lock.withLock { removeEach(anchors) }

    private suspend fun removeEach(anchors: List<OrphanAnchor>): List<OrphanAnchor> =
        anchors.filterNot { anchor ->
            val ok = storeFor().remove(anchor.id)
            GaiaLog.evt("anchor_removed", "marker" to anchor.marker, "ok" to ok)
            ok
        }

    private suspend fun create(planId: String, marker: MarkerId, transform: AlignTransform): String? {
        val plan = plans.state.value.plan.takeIf { it.id == planId } ?: return null
        val at = stagePoint(plan, marker, transform)
        val a = stagePoint(plan, MarkerId.A, transform)
        val b = stagePoint(plan, MarkerId.B, transform)
        if (at == null || a == null || b == null) return null
        val position = Vec3(at.x, transform.groundY, at.z)
        return when (val result = storeFor().create(AnchorNaming.name(planId, marker), position, AnchorNaming.yawDeg(a, b))) {
            is AnchorCreate.Created -> {
                GaiaLog.evt("anchor_created", "marker" to marker, "ok" to true, "reason" to null)
                result.id
            }
            is AnchorCreate.Failed -> {
                GaiaLog.evt("anchor_created", "marker" to marker, "ok" to false, "reason" to result.reason)
                null
            }
        }
    }

    private fun stagePoint(plan: Plan, marker: MarkerId, transform: AlignTransform): Vec2? =
        plan.site.marker(marker)?.let { AlignMath.toStage(transform, Vec2(it.x, it.z)) }

    /** The ids go on the plan they were made for. If another plan has opened since, they're not needed. */
    private suspend fun store(planId: String, idA: String?, idB: String?) {
        if (plans.state.value.plan.id == planId) {
            coordinator.apply(PlanAction.SetMarkerAnchors(idA, idB))
            return
        }
        val strays = listOfNotNull(idA?.let { OrphanAnchor(MarkerId.A, it) }, idB?.let { OrphanAnchor(MarkerId.B, it) })
        val failed = removeEach(strays)
        if (failed.isNotEmpty()) orphaned(failed)
    }

    private fun markersOf(ids: Map<MarkerId, String>, poses: Map<String, AnchorPose>): Map<MarkerId, AnchorPose> =
        ids.mapNotNull { (marker, id) -> poses[id]?.let { marker to it } }.toMap()
}
