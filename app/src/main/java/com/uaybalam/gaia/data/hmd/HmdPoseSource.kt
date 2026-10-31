package com.uaybalam.gaia.data.hmd

import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.garden.HmdSample

/** Where the headset pose comes from (FR-30, TECH-05). Main thread. */
interface HmdPoseSource {
    /** The `hmd_pose_source` keyword: provider or fake. */
    val kind: String

    /** The Stage's content root, which poses are converted into; null without entities. */
    var space: Entity?

    /** Starts tracking; false when it isn't available. */
    fun start(): Boolean

    fun stop()

    /** Refills [into] with the latest pose, or marks it invalid. Runs every frame. */
    fun sample(into: HmdSample, nowMs: Long)
}
