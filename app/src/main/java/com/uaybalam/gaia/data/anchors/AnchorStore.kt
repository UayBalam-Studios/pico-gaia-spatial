package com.uaybalam.gaia.data.anchors

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.garden.AnchorPose
import com.uaybalam.gaia.core.geom.Vec3

/** The outcome of creating one anchor: its id, or an EVT reason. */
sealed interface AnchorCreate {
    data class Created(val id: String) : AnchorCreate

    data class Failed(val reason: String) : AnchorCreate
}

/** What a load found by its deadline: the anchors' poses by id, and why some are missing, when that's known. */
class AnchorLoad(val poses: Map<String, AnchorPose>, val reason: String? = null)

/**
 * World anchors (FR-07, TECH-05): `WorldAnchorStore`, or `FakeAnchorStore` in debug builds. Positions and poses are in the
 * Stage content root's space, like head poses. Anchor calls need Full Space, so outside a Stage they fail. Main thread.
 */
interface AnchorStore {
    /** False: the garden works without anchors, and the markers are pinched each visit. */
    val available: Boolean

    /** The Stage's content root, which positions and poses are converted through. Null outside a Stage. */
    var space: Entity?

    /** The Stage opened. */
    fun start()

    /** The Stage closed. */
    fun stop()

    suspend fun create(name: String, position: Vec3, yawDeg: Double): AnchorCreate

    /** The anchors in [ids] that are found within [timeoutMs]. It keeps looking until then. */
    suspend fun load(ids: Collection<String>, timeoutMs: Long): AnchorLoad

    /** True when the anchor is gone: removed now, or not found. */
    suspend fun remove(id: String): Boolean

    /** The current poses of anchors this visit has loaded or created (FR-07's refresh). */
    fun poses(ids: Collection<String>): Map<String, AnchorPose>
}
