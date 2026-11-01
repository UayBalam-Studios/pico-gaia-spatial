package com.uaybalam.gaia.data.anchors

import android.os.SystemClock
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Transform
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.world.WorldAnchor
import com.pico.spatial.sense.world.WorldTrackingManager
import com.pico.spatial.sense.world.WorldTrackingResult
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.garden.AnchorError
import com.uaybalam.gaia.core.garden.AnchorNaming
import com.uaybalam.gaia.core.garden.AnchorPose
import com.uaybalam.gaia.core.geom.Vec3
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * World anchors from `WorldTrackingManager` (knowledge base 6.1 `…spatial-anchor.md`, sense 6.1.9): Full Space only, no
 * permission. The SDK's transforms are in the platform's Stage space, so positions go to and from the content root like head
 * poses. A load asks for all of the app's anchors and keeps the wanted ones, because a UUID batch fails as a whole when any is
 * missing; it asks again until the deadline, since anchors localize as the user looks around. [available] is
 * `ANCHORS_AVAILABLE`, or true for DBG `anchors real`. Main thread.
 */
class WorldAnchorStore(override val available: Boolean, private val scope: CoroutineScope) : AnchorStore {
    private val spaces = MutableStateFlow<Entity?>(null)

    override var space: Entity?
        get() = spaces.value
        set(value) {
            spaces.value = value
        }

    /** The anchors this visit knows. Update callbacks may arrive on another thread. */
    private val held = ConcurrentHashMap<String, WorldAnchor>()
    private var subscription: Cancellable? = null

    override fun start() {
        if (!available || subscription != null) return
        subscription =
            runCatching {
                WorldTrackingManager.subscribeAnchorUpdate { update ->
                    if (update.event == AnchorUpdate.Event.UPDATED || update.event == AnchorUpdate.Event.LOADED) {
                        val anchor = update.anchor
                        held[anchor.anchorUUID.toString()] = anchor
                    }
                }
            }.getOrNull()
    }

    override fun stop() {
        subscription?.let { runCatching { it.cancel() } }
        subscription = null
        held.clear()
    }

    override suspend fun create(name: String, position: Vec3, yawDeg: Double): AnchorCreate {
        val local = Vector3(position.x.toFloat(), position.y.toFloat(), position.z.toFloat())
        val base = space
        val stage = base?.convertPositionTo(local, null) ?: local
        val axis = AnchorNaming.axisOf(yawDeg)
        val aheadLocal = Vector3(local.x + axis.x.toFloat(), local.y, local.z + axis.z.toFloat())
        val ahead = base?.convertPositionTo(aheadLocal, null) ?: aheadLocal
        val yaw = Math.toDegrees(atan2(-(ahead.z - stage.z).toDouble(), (ahead.x - stage.x).toDouble())) * PlatformConfig.YAW_SIGN
        return try {
            when (val result = WorldTrackingManager.createAnchor(stage, EulerAngles(0f, yaw.toFloat(), 0f), name)) {
                is WorldTrackingResult.Success -> {
                    val anchor = result.data ?: return AnchorCreate.Failed(REASON_NO_DATA)
                    val id = anchor.anchorUUID.toString()
                    held[id] = anchor
                    AnchorCreate.Created(id)
                }
                is WorldTrackingResult.Error -> AnchorCreate.Failed(AnchorError.reason(result.errorCode))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AnchorCreate.Failed(e.javaClass.simpleName)
        }
    }

    override suspend fun load(ids: Collection<String>, timeoutMs: Long): AnchorLoad {
        val wanted = ids.toSet()
        val started = SystemClock.elapsedRealtime()
        fun left() = timeoutMs - (SystemClock.elapsedRealtime() - started)
        // The Stage hands over its content root just after it opens, and poses can't be converted before that.
        withTimeoutOrNull(timeoutMs) { spaces.first { it != null } }
        val found = HashMap<String, WorldAnchor>()
        var reason: String? = null
        while (found.size < wanted.size) {
            val remaining = left()
            if (remaining <= 0) break
            val running = scope.async { pass(wanted) }
            // Its own task, so a call the SDK doesn't let go of still can't hold the load past the deadline.
            val result = withTimeoutOrNull(remaining) { running.await() }
            if (result == null) {
                running.cancel()
                reason = REASON_TIMEOUT
                break
            }
            found += result.anchors
            reason = result.reason
            if (result.final || found.size == wanted.size) break
            delay(min(AlignConfig.ANCHOR_RETRY_MS, left().coerceAtLeast(0L)))
        }
        held.putAll(found)
        return AnchorLoad(found.mapValues { poseOf(it.value.transform) }, reason)
    }

    /** One look. [Pass.final] means asking again wouldn't help. */
    private suspend fun pass(wanted: Set<String>): Pass =
        try {
            when (val all = WorldTrackingManager.loadAnchor()) {
                is WorldTrackingResult.Success -> {
                    val anchors = all.data.orEmpty().associateBy { it.anchorUUID.toString() }.filterKeys { it in wanted }
                    Pass(anchors, if (anchors.size < wanted.size) REASON_NOT_FOUND else null, final = false)
                }
                is WorldTrackingResult.Error -> passOneByOne(wanted, all.errorCode)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Pass(emptyMap(), e.javaClass.simpleName, final = true)
        }

    private suspend fun passOneByOne(wanted: Set<String>, firstCode: Int): Pass {
        val anchors = HashMap<String, WorldAnchor>()
        var code = firstCode
        for (id in wanted) {
            val uuid = runCatching { UUID.fromString(id) }.getOrNull() ?: continue
            when (val one = WorldTrackingManager.loadAnchor(arrayOf(uuid))) {
                is WorldTrackingResult.Success -> one.data?.firstOrNull()?.let { anchors[id] = it }
                is WorldTrackingResult.Error -> code = one.errorCode
            }
        }
        return Pass(anchors, AnchorError.reason(code), final = !AnchorError.worthRetrying(code))
    }

    override suspend fun remove(id: String): Boolean {
        val uuid = runCatching { UUID.fromString(id) }.getOrNull() ?: return true
        return try {
            when (val result = WorldTrackingManager.removeAnchor(uuid)) {
                is WorldTrackingResult.Success -> true
                is WorldTrackingResult.Error -> result.errorCode == AnchorError.NOT_FOUND
            }.also { gone -> if (gone) held.remove(id) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    override fun poses(ids: Collection<String>): Map<String, AnchorPose> =
        ids.mapNotNull { id -> held[id]?.let { id to poseOf(it.transform) } }.toMap()

    /** A pose in the content root's space, with its local +X axis on the ground. */
    private fun poseOf(transform: Transform): AnchorPose {
        val position = transform.position
        val axis = transform.quaternion.rotateVector(LOCAL_X)
        val aheadStage = Vector3(position.x + axis.x, position.y + axis.y, position.z + axis.z)
        val base = space
        val at = base?.convertPositionFrom(position, null) ?: position
        val ahead = base?.convertPositionFrom(aheadStage, null) ?: aheadStage
        val dx = (ahead.x - at.x).toDouble()
        val dz = (ahead.z - at.z).toDouble()
        val length = hypot(dx, dz)
        return if (length > 0.0) {
            AnchorPose(at.x.toDouble(), at.y.toDouble(), at.z.toDouble(), dx / length, dz / length)
        } else {
            AnchorPose(at.x.toDouble(), at.y.toDouble(), at.z.toDouble(), 1.0, 0.0)
        }
    }

    private class Pass(val anchors: Map<String, WorldAnchor>, val reason: String?, val final: Boolean)

    private companion object {
        const val REASON_NO_DATA = "no_data"
        const val REASON_NOT_FOUND = "not_found"
        const val REASON_TIMEOUT = "timeout"
        val LOCAL_X = Vector3(1f, 0f, 0f)
    }
}
