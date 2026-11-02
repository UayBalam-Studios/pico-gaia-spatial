package com.uaybalam.gaia.data.ground

import com.pico.spatial.core.ecs.Entity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** `GROUND_MODE = FLAT` (FR-08): no planes, so the ground is flat at groundY. */
object FlatGroundSource : GroundSource {
    override val kind = "flat"
    override val planes: StateFlow<List<StagePlane>> = MutableStateFlow(emptyList())
    override var space: Entity? = null

    override fun start() = Unit

    override fun stop() = Unit
}
