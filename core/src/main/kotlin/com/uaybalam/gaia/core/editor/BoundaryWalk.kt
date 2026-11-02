package com.uaybalam.gaia.core.editor

import com.uaybalam.gaia.core.config.BoundaryWalkConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.geom.Vec2

/** What a new corner does to a walk (FR-17). */
sealed interface WalkStep {
    /** The corner joined the walk, rounded to 0.01 m. */
    data class Added(val corner: Vec2) : WalkStep

    /** The corner didn't count, for `boundary_corner_ignored reason`. */
    data class Ignored(val reason: String) : WalkStep

    /** The corner came back to the first one, so the walk finishes without it. */
    data object Closes : WalkStep
}

/** Walking the property line (FR-17), pure: what each pinch or "Corner at my feet" means. */
object BoundaryWalk {
    const val TOO_CLOSE = "too_close"
    const val TOO_MANY = "too_many"

    fun add(corners: List<Vec2>, at: Vec2): WalkStep {
        val corner = Snap.rounded(at)
        if (corners.size >= MIN_TO_CLOSE && corner.distanceTo(corners.first()) <= BoundaryWalkConfig.CLOSE_M) return WalkStep.Closes
        if (corners.isNotEmpty() && corner.distanceTo(corners.last()) <= BoundaryWalkConfig.MIN_STEP_M) return WalkStep.Ignored(TOO_CLOSE)
        if (corners.size >= PlotConfig.MAX_VERTICES) return WalkStep.Ignored(TOO_MANY)
        return WalkStep.Added(corner)
    }

    private const val MIN_TO_CLOSE = 3
}
