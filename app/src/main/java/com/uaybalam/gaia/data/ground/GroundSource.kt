package com.uaybalam.gaia.data.ground

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.geom.Vec2
import kotlinx.coroutines.flow.StateFlow

/** A detected plane in the Stage (FR-08): its outline on the ground, and its height. */
class StagePlane(val outline: List<Vec2>, val y: Double, val semanticFloor: Boolean, val facesUp: Boolean)

/** Where floor planes come from (FR-08). */
interface GroundSource {
    /** The `ground_mode` keyword. */
    val kind: String

    val planes: StateFlow<List<StagePlane>>

    /** The Stage's content root, which plane poses are converted into; null without entities. */
    var space: Entity?

    fun start()

    fun stop()
}
