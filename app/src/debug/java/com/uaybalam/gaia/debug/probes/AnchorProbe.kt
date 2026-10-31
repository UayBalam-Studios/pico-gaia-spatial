package com.uaybalam.gaia.debug.probes

import android.os.SystemClock
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.resource.Resource
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.world.WorldAnchor
import com.pico.spatial.sense.world.WorldTrackingManager
import com.pico.spatial.sense.world.WorldTrackingResult
import com.uaybalam.gaia.core.geom.Angles
import com.uaybalam.gaia.debug.DebugSettings
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.MaterialSet
import com.uaybalam.gaia.log.GaiaLog
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Phase 1's anchor probe (task 8). `create` puts an anchor 1 m in front of the user on the ground with yaw 30°, reads its
 * pose back and shows a cyan pole there; its id stays in `gaia_debug`. `load` brings it back after a reopen, a restart or
 * a reboot; `remove` removes it. Runs on Main: GlobeHop and Conjure's calls ran there, and the SDK's suspend calls don't
 * block it. Every result code goes in the log. Main thread.
 */
class AnchorProbe(
    private val session: GardenSession,
    private val settings: DebugSettings,
    private val scope: CoroutineScope,
) {
    private var scene: GardenAssembler? = null
    private var pole: Entity? = null
    private val resources = mutableListOf<Resource>()

    fun attach(scene: GardenAssembler) {
        this.scene = scene
    }

    fun detach() {
        removePole()
        scene = null
    }

    fun run(op: String?) {
        scope.launch {
            try {
                when (op) {
                    "create" -> create()
                    "load" -> load()
                    "remove" -> remove()
                    else -> GaiaLog.evt("probe_anchor", "op" to op, "ok" to false, "reason" to "unknown_op")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                GaiaLog.evt("probe_anchor", "op" to op, "ok" to false, "reason" to e.javaClass.simpleName)
            }
        }
    }

    private suspend fun create() {
        val head = session.hmd
        val heading = Math.toRadians(if (head.valid) head.headingDeg else FACING_MINUS_Z)
        val x = (if (head.valid) head.x else 0.0) + FRONT_M * cos(heading)
        val z = (if (head.valid) head.z else 0.0) + FRONT_M * sin(heading)
        val y = session.state.value.groundOffsetM
        val started = SystemClock.elapsedRealtime()
        val result =
            WorldTrackingManager.createAnchor(
                Vector3(x.toFloat(), y.toFloat(), z.toFloat()),
                EulerAngles(0f, YAW_DEG, 0f),
                NAME,
            )
        val ms = SystemClock.elapsedRealtime() - started
        when (result) {
            is WorldTrackingResult.Success -> {
                val anchor = result.data
                if (anchor == null) {
                    GaiaLog.evt("probe_anchor", "op" to "create", "ok" to false, "ms" to ms, "reason" to "no_data")
                    return
                }
                settings.probeAnchorId = anchor.anchorUUID.toString()
                val t = anchor.transform
                val dx = t.position.x - x
                val dy = t.position.y - y
                val dz = t.position.z - z
                GaiaLog.evt(
                    "probe_anchor",
                    "op" to "create",
                    "ok" to true,
                    "ms" to ms,
                    "dpos" to sqrt(dx * dx + dy * dy + dz * dz),
                    "dyaw" to Angles.between(t.rotation.yaw.toDouble(), YAW_DEG.toDouble()),
                )
                showPole(anchor)
                watchTransform(anchor)
            }
            is WorldTrackingResult.Error -> fail("create", ms, result.errorCode, result.errorMessage)
        }
    }

    /** `ANCHOR_TRANSFORM_LIVE`: does a held anchor's `transform` change after creation? */
    private suspend fun watchTransform(anchor: WorldAnchor) {
        val first = anchor.transform.position
        delay(LIVE_CHECK_MS)
        val later = anchor.transform.position
        val dx = (later.x - first.x).toDouble()
        val dy = (later.y - first.y).toDouble()
        val dz = (later.z - first.z).toDouble()
        GaiaLog.evt("probe_anchor", "op" to "live", "ok" to true, "dpos" to sqrt(dx * dx + dy * dy + dz * dz))
    }

    private suspend fun load() {
        val id = settings.probeAnchorId
        if (id == null) {
            GaiaLog.evt("probe_anchor", "op" to "load", "ok" to false, "reason" to "no_saved_id")
            return
        }
        val started = SystemClock.elapsedRealtime()
        val result = WorldTrackingManager.loadAnchor(arrayOf(UUID.fromString(id)))
        val ms = SystemClock.elapsedRealtime() - started
        when (result) {
            is WorldTrackingResult.Success -> {
                val anchor = result.data?.firstOrNull()
                GaiaLog.evt("probe_anchor", "op" to "load", "ok" to (anchor != null), "ms" to ms)
                anchor?.let(::showPole)
            }
            is WorldTrackingResult.Error -> fail("load", ms, result.errorCode, result.errorMessage)
        }
    }

    private suspend fun remove() {
        val id = settings.probeAnchorId
        if (id == null) {
            GaiaLog.evt("probe_anchor", "op" to "remove", "ok" to false, "reason" to "no_saved_id")
            return
        }
        val started = SystemClock.elapsedRealtime()
        val result = WorldTrackingManager.removeAnchor(UUID.fromString(id))
        val ms = SystemClock.elapsedRealtime() - started
        when (result) {
            is WorldTrackingResult.Success -> {
                settings.probeAnchorId = null
                GaiaLog.evt("probe_anchor", "op" to "remove", "ok" to true, "ms" to ms)
                removePole()
            }
            is WorldTrackingResult.Error -> fail("remove", ms, result.errorCode, result.errorMessage)
        }
    }

    private fun fail(op: String, ms: Long, code: Any?, message: String?) {
        GaiaLog.evt("probe_anchor", "op" to op, "ok" to false, "ms" to ms, "code" to code, "message" to message)
    }

    private fun showPole(anchor: WorldAnchor) {
        removePole()
        val root = scene?.guideRoot ?: return
        val t = anchor.transform
        val entity =
            ProbeShapes.box(
                POLE_W_M,
                POLE_H_M,
                POLE_W_M,
                MaterialSet.unlit(Color4(CYAN_R, CYAN_G, CYAN_B, 1f)),
                t.position.x.toDouble(),
                t.position.y + POLE_H_M / 2,
                t.position.z.toDouble(),
                "PH_probe_anchor",
                resources,
            )
        root.addChild(entity)
        pole = entity
    }

    private fun removePole() {
        pole?.destroy()
        pole = null
        resources.forEach { runCatching { it.close() } }
        resources.clear()
    }

    private companion object {
        const val NAME = "gaia:probe"
        const val FRONT_M = 1.0
        const val YAW_DEG = 30f
        const val FACING_MINUS_Z = 270.0
        const val LIVE_CHECK_MS = 5000L
        const val POLE_W_M = 0.03
        const val POLE_H_M = 1.20
        const val CYAN_R = 0.180f
        const val CYAN_G = 0.769f
        const val CYAN_B = 0.839f
    }
}
