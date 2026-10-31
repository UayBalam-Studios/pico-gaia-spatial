package com.uaybalam.gaia.ecs

import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.foundation.gesture.SpatialDragValue
import com.pico.spatial.ui.foundation.gesture.SpatialTapValue
import com.uaybalam.gaia.core.geom.Vec3

/**
 * One pinch in the garden. [pxX], [pxY], [pxZ] are the SDK's raw position: pixels in the SpatialView's local view space
 * (the API reference; +y down). [stage] is that point converted with `convertPosition(…, ViewCoordinateSpace.Local,
 * localSpatialCoordinateSpace)`, in Stage meters, or the synthetic hit of a debug command. Null when there's no
 * conversion. [target] is the entity under the pinch.
 */
class TapSample(val pxX: Float, val pxY: Float, val pxZ: Float, val stage: Vec3?, val target: Entity?)

/** One drag event: the per-event delta in raw pixels and in meters (+y up), and what's being dragged. */
class DragSample(
    val pxX: Float,
    val pxY: Float,
    val pxZ: Float,
    val dxM: Double,
    val dyM: Double,
    val dzM: Double,
    val target: Entity?,
)

/** Receives the garden's raw gestures: the probes in Phase 1, `GardenViewModel` from Phase 2. Main thread. */
interface GestureSink {
    fun onTap(sample: TapSample)

    fun onDragStart()

    fun onDrag(sample: DragSample)

    fun onDragEnd(cancelled: Boolean)

    object None : GestureSink {
        override fun onTap(sample: TapSample) = Unit

        override fun onDragStart() = Unit

        override fun onDrag(sample: DragSample) = Unit

        override fun onDragEnd(cancelled: Boolean) = Unit
    }
}

/**
 * Converts GardenStage's spatial tap and drag callbacks (SP-06) into [GestureSink] calls. App-scoped, so DBG commands
 * reach the same path on the headless host. [pxToMeters] comes from the Stage's density and length converter.
 */
class GardenGestures(private val sink: () -> GestureSink) {
    var content: SpatialViewContent? = null
    var pxToMeters: (Float) -> Double = { 0.0 }

    fun onTap(value: SpatialTapValue) {
        val p = value.position
        val stage =
            content?.let { c ->
                runCatching {
                    c.convertPosition(Vector3(p.x, p.y, p.z), ViewCoordinateSpace.Local, c.localSpatialCoordinateSpace)
                }.getOrNull()
            }
        val hit = stage?.let { Vec3(it.x.toDouble(), it.y.toDouble(), it.z.toDouble()) }
        sink().onTap(TapSample(p.x, p.y, p.z, hit, value.targetEntity))
    }

    /** A hit at a Stage point through the same path as a real tap, for debug commands. */
    fun onSyntheticHit(x: Double, y: Double, z: Double) {
        sink().onTap(TapSample(0f, 0f, 0f, Vec3(x, y, z), null))
    }

    fun onDragStart() = sink().onDragStart()

    fun onDrag(value: SpatialDragValue) {
        val d = value.dragAmount
        // View space is +y down; Stage space is +y up.
        sink().onDrag(DragSample(d.x, d.y, d.z, pxToMeters(d.x), -pxToMeters(d.y), pxToMeters(d.z), value.targetEntity))
    }

    fun onDragEnd(cancelled: Boolean) = sink().onDragEnd(cancelled)
}
