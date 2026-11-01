package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2

/** How the current alignment was made (`align_done source`). */
enum class AlignSource { START, MARKERS, ANCHORS, ANCHOR_ONE, CORNERS }

/** Why the flow wants two ground pinches (FR-06). This phase has MARKERS and NEW_MARKERS. */
enum class PinchPurpose { MARKERS, CORNERS, NEW_MARKERS, FIT }

/** A step of the alignment flow (FR-06). Corners arrive in Phase 4. */
sealed interface AlignStep {
    data object NotStarted : AlignStep

    /** Waiting for the plan's anchors, up to `ANCHOR_LOAD_TIMEOUT_MS`. */
    data object LoadingAnchors : AlignStep

    data object GroundCheck : AlignStep

    data class PinchA(val purpose: PinchPurpose) : AlignStep

    data class PinchB(val purpose: PinchPurpose) : AlignStep

    /** A label chip for a new marker. */
    data class Labels(val marker: MarkerId) : AlignStep

    data object ResidualCheck : AlignStep

    data object Aligned : AlignStep
}

/**
 * The flow's state for one garden visit (FR-06). [transform] is the current alignment, null until the first ALIGNED, so a
 * plan shows only once it's placed. [a] and [b] are the pinched points in Stage meters.
 *
 * [fromAligned] marks a step that began from ALIGNED: the plan stays shown, its colliders are off, and Cancel returns to the
 * alignment unchanged. [loadToken] identifies a load, so a late or replaced answer is ignored. [rebaseReason] is set while a
 * Rebase reloads anchors from ALIGNED: finding none leaves the alignment in place, stale. [anchorPoses] are the anchors behind
 * an ALIGNED(ANCHORS), for the refresh.
 */
data class AlignState(
    val step: AlignStep = AlignStep.NotStarted,
    val groundY: Double = 0.0,
    val transform: AlignTransform? = null,
    val source: AlignSource? = null,
    val residualM: Double = 0.0,
    val a: Vec2? = null,
    val b: Vec2? = null,
    val labelA: String? = null,
    val labelB: String? = null,
    val pendingFit: TwoPointFit? = null,
    val groundCheckFromAligned: Boolean = false,
    val stale: Boolean = false,
    val fromAligned: Boolean = false,
    val loadToken: Int = 0,
    val loadStartedAtMs: Long = 0L,
    val rebaseReason: String? = null,
    val anchorPoses: Map<MarkerId, AnchorPose> = emptyMap(),
)
