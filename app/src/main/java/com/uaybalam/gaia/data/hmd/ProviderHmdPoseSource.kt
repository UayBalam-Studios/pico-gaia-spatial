package com.uaybalam.gaia.data.hmd

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.DataProvider
import com.pico.spatial.tracking.hmd.HMDPose
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.HmdSample
import com.uaybalam.gaia.log.GaiaLog
import kotlin.math.abs

/**
 * Head pose from `HMDTrackingProvider` (6.1 knowledge base `spatial-sdk_tracking_hmd-tracking.md`): created with its
 * no-arg constructor, started when the garden opens and stopped when it closes. It only works in Full Space and
 * declares no permission. Poses are relative to the container and converted into the Stage content root's space.
 * Right after `start()`, `latestData` is still the all-zero default, so that pose counts as "no data yet".
 */
object ProviderHmdPoseSource : HmdPoseSource {
    override val kind = "provider"
    override var space: Entity? = null

    private var provider: HMDTrackingProvider? = null
    private var lastHeading = 0.0

    override fun start(): Boolean {
        val p = HMDTrackingProvider()
        val result = runCatching { p.start() }.getOrNull()
        val support = runCatching { p.supportState }.getOrNull()
        GaiaLog.evt("hmd_tracking", "start" to result, "support" to support)
        if (result == null || support in UNSUPPORTED) {
            runCatching { p.stop() }
            return false
        }
        provider = p
        return true
    }

    override fun stop() {
        provider?.let { runCatching { it.stop() } }
        provider = null
        space = null
    }

    override fun sample(into: HmdSample, nowMs: Long) {
        val pose = provider?.latestData?.hmdPose?.takeIf(::isReal)
        if (pose == null) {
            into.invalidate(nowMs)
            return
        }
        val base = space
        val position = base?.convertPositionFrom(pose.position, null) ?: pose.position
        val rotation = base?.convertRotationFrom(pose.rotation, null) ?: pose.rotation
        val forward = rotation.rotateVector(FORWARD)
        // Looking straight down has no heading of its own; keep the last one.
        if (abs(forward.x) + abs(forward.z) > MIN_HORIZONTAL) {
            lastHeading = AlignMath.headingOf(forward.x.toDouble(), forward.z.toDouble())
        }
        into.set(position.x.toDouble(), position.y.toDouble(), position.z.toDouble(), lastHeading, nowMs)
    }

    /** The provider's default before the first sample is position (0, 0, 0) with the identity rotation. */
    private fun isReal(pose: HMDPose): Boolean {
        val pos = pose.position
        val rot = pose.rotation
        return pos.x != 0f || pos.y != 0f || pos.z != 0f || rot.x != 0f || rot.y != 0f || rot.z != 0f
    }

    private val FORWARD = Vector3(0f, 0f, -1f)
    private const val MIN_HORIZONTAL = 0.01f
    private val UNSUPPORTED =
        setOf(
            DataProvider.SupportState.DEVICE_NOT_SUPPORTED,
            DataProvider.SupportState.NOT_IN_FULL_SPACE,
            DataProvider.SupportState.WITHOUT_PERMISSION,
        )
}
