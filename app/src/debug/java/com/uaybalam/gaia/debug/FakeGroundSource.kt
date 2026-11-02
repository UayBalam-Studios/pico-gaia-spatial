package com.uaybalam.gaia.debug

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.data.ground.GroundSource
import com.uaybalam.gaia.data.ground.StagePlane
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** DBG `ground_mode fake`: the floors DBG `fake_floor` adds, as rectangles in Stage meters. */
class FakeGroundSource : GroundSource {
    override val kind = "fake"

    private val _planes = MutableStateFlow<List<StagePlane>>(emptyList())
    override val planes: StateFlow<List<StagePlane>> = _planes.asStateFlow()
    override var space: Entity? = null

    override fun start() = Unit

    override fun stop() {
        _planes.value = emptyList()
    }

    /** A floor plane centered at ([x], [z]), [w] × [d] m, [y] above the Stage's origin. */
    fun add(x: Double, z: Double, w: Double, d: Double, y: Double) {
        val outline = listOf(Vec2(x - w / 2, z - d / 2), Vec2(x + w / 2, z - d / 2), Vec2(x + w / 2, z + d / 2), Vec2(x - w / 2, z + d / 2))
        _planes.value = _planes.value + StagePlane(outline, y, semanticFloor = true, facesUp = true)
    }
}
