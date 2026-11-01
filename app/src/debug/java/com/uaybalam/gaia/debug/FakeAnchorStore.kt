package com.uaybalam.gaia.debug

import android.content.Context
import androidx.core.content.edit
import com.pico.spatial.core.ecs.Entity
import com.uaybalam.gaia.core.garden.AlignMath
import com.uaybalam.gaia.core.garden.AnchorNaming
import com.uaybalam.gaia.core.garden.AnchorPose
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.Vec3
import com.uaybalam.gaia.data.anchors.AnchorCreate
import com.uaybalam.gaia.data.anchors.AnchorLoad
import com.uaybalam.gaia.data.anchors.AnchorStore
import java.util.UUID
import kotlinx.coroutines.delay

/**
 * The debug anchor store (FR-07): anchors are id → name and pose in the `gaia_debug_anchors` preferences, so they survive process
 * death like real ones. DBG `anchor_mode`: `ok` creates and loads both, `one` creates both and loads only A's, `fail` creates both
 * and fails every load, `create_fail` fails every create, and `hold` (an addition) finds nothing until the deadline, so the Finding step can be seen. Poses
 * are kept as given, in the content root's space. Main thread.
 */
class FakeAnchorStore(context: Context, private val settings: DebugSettings) : AnchorStore {
    private val prefs = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    override val available = true
    override var space: Entity? = null

    override fun start() = Unit

    override fun stop() = Unit

    override suspend fun create(name: String, position: Vec3, yawDeg: Double): AnchorCreate {
        if (settings.anchorMode == MODE_CREATE_FAIL) return AnchorCreate.Failed(REASON_DEBUG)
        val axis = AnchorNaming.axisOf(yawDeg)
        val id = UUID.randomUUID().toString()
        prefs.edit { putString(id, encode(name, AnchorPose(position.x, position.y, position.z, axis.x, axis.z))) }
        return AnchorCreate.Created(id)
    }

    override suspend fun load(ids: Collection<String>, timeoutMs: Long): AnchorLoad {
        if (settings.anchorMode == MODE_FAIL) return AnchorLoad(emptyMap(), REASON_DEBUG)
        if (settings.anchorMode == MODE_HOLD) {
            delay(timeoutMs)
            return AnchorLoad(emptyMap(), REASON_TIMEOUT)
        }
        val loaded =
            ids.mapNotNull { id ->
                val (name, pose) = read(id) ?: return@mapNotNull null
                if (settings.anchorMode == MODE_ONE && !name.endsWith(":" + MarkerId.A.name)) return@mapNotNull null
                id to pose
            }.toMap()
        return AnchorLoad(loaded, if (loaded.size < ids.size) REASON_NOT_FOUND else null)
    }

    override suspend fun remove(id: String): Boolean {
        prefs.edit { remove(id) }
        return true
    }

    override fun poses(ids: Collection<String>): Map<String, AnchorPose> =
        ids.mapNotNull { id -> read(id)?.let { id to it.second } }.toMap()

    /**
     * DBG `recenter`: the Stage frame moved, so every anchor's Stage pose moves with the head, from [head] to [nextHead] and
     * turned by [turnDeg] clockwise.
     */
    fun moveWithHead(head: Vec2, nextHead: Vec2, turnDeg: Double) {
        val moved =
            prefs.all.keys.mapNotNull { id ->
                val (name, pose) = read(id) ?: return@mapNotNull null
                val at = nextHead + AlignMath.rotate(turnDeg, Vec2(pose.x, pose.z) - head)
                val axis = AlignMath.rotate(turnDeg, Vec2(pose.axisX, pose.axisZ))
                id to encode(name, AnchorPose(at.x, pose.y, at.z, axis.x, axis.z))
            }
        prefs.edit { moved.forEach { (id, value) -> putString(id, value) } }
    }

    private fun read(id: String): Pair<String, AnchorPose>? {
        val parts = prefs.getString(id, null)?.split(SEP) ?: return null
        if (parts.size != FIELDS) return null
        val values = parts.drop(1).mapNotNull(String::toDoubleOrNull)
        if (values.size != FIELDS - 1) return null
        return parts[0] to AnchorPose(values[0], values[1], values[2], values[3], values[4])
    }

    private fun encode(name: String, pose: AnchorPose): String =
        listOf(name, pose.x, pose.y, pose.z, pose.axisX, pose.axisZ).joinToString(SEP)

    companion object {
        const val MODE_OK = "ok"
        const val MODE_ONE = "one"
        const val MODE_FAIL = "fail"
        const val MODE_CREATE_FAIL = "create_fail"
        const val MODE_HOLD = "hold"
        private const val NAME = "gaia_debug_anchors"
        private const val REASON_DEBUG = "debug"
        private const val REASON_NOT_FOUND = "not_found"
        private const val REASON_TIMEOUT = "timeout"
        private const val SEP = "|"
        private const val FIELDS = 6
    }
}
