package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.geom.Vec2

/** How the current alignment was made (`align_done source`). */
enum class AlignSource { START, MARKERS, ANCHORS, ANCHOR_ONE, CORNERS }

/** Why the flow wants two ground pinches (FR-06). This phase has MARKERS and NEW_MARKERS. */
enum class PinchPurpose { MARKERS, CORNERS, NEW_MARKERS, FIT }

/** A step of the alignment flow (FR-06). Anchors and corners arrive in Phases 3 and 4. */
sealed interface AlignStep {
    data object NotStarted : AlignStep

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
)
