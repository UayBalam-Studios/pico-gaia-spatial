package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.GardenConfig
import com.uaybalam.gaia.core.geom.Obb
import com.uaybalam.gaia.core.geom.Vec2
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/** Why items are fading (`items_faded reason`). */
enum class FadeReason(val evt: String) { NEAR("near"), WALKING("walking"), MANUAL("manual") }

/** An item as the fades see it: its footprint and how high it reaches above the ground, in plan meters. */
class FadeItem(val uid: String, val footprint: Obb, val baseM: Double, val topM: Double)

/** Who should be faded now. [changed] is true when the count differs from the previous evaluation. */
class FadeResult(val faded: Set<String>, val reason: FadeReason, val changed: Boolean)

/**
 * The automatic fades (FR-33), evaluated at [GardenConfig.FADE_EVAL_HZ]. An item fades while the user is within its grown
 * footprint or its bounds come close to the head, and, while walking, when it's within [GardenConfig.WALK_FADE_RADIUS_M].
 * It returns [GardenConfig.FADE_HOLD_MS] after its condition ends. Pure apart from those hold times.
 */
class FadePlanner {
    private val lastTrueMs = HashMap<String, Long>()
    private var lastCount = 0
    private var lastReason = FadeReason.NEAR

    fun evaluate(
        items: List<FadeItem>,
        user: Vec2,
        headHeightM: Double,
        speedMps: Double,
        fadeWhileWalking: Boolean,
        manual: Boolean,
        nowMs: Long,
    ): FadeResult {
        val walking = fadeWhileWalking && speedMps > DockConfig.WALK_SPEED_MPS
        val faded = HashSet<String>()
        var anyNear = false
        var anyWalking = false
        for (item in items) {
            val near = isNear(item, user, headHeightM)
            val walkFade = walking && item.footprint.center.distanceTo(user) <= GardenConfig.WALK_FADE_RADIUS_M
            if (near) anyNear = true
            if (walkFade && !near) anyWalking = true
            if (manual || near || walkFade) {
                lastTrueMs[item.uid] = nowMs
                faded += item.uid
            } else {
                val last = lastTrueMs[item.uid]
                if (last != null && nowMs - last < GardenConfig.FADE_HOLD_MS) faded += item.uid
            }
        }
        lastTrueMs.keys.retainAll(items.mapTo(HashSet()) { it.uid })
        // Items only holding keep the reason they faded for, and so does the line that reports them gone.
        val reason =
            when {
                manual -> FadeReason.MANUAL
                anyWalking -> FadeReason.WALKING
                anyNear -> FadeReason.NEAR
                else -> lastReason
            }
        val changed = faded.size != lastCount
        lastCount = faded.size
        lastReason = reason
        return FadeResult(faded, reason, changed)
    }

    fun reset() {
        lastTrueMs.clear()
        lastCount = 0
        lastReason = FadeReason.NEAR
    }

    private fun isNear(item: FadeItem, user: Vec2, headHeightM: Double): Boolean {
        val grown = item.footprint.grown(GardenConfig.PROX_FADE_M)
        return grown.contains(user) || distanceToBounds(item, user, headHeightM) <= GardenConfig.HEAD_CLEAR_M
    }

    /** The head's distance to the item's box: zero when it's inside. */
    private fun distanceToBounds(item: FadeItem, user: Vec2, headHeightM: Double): Double {
        val footprint = item.footprint
        val d = user - footprint.center
        val dx = max(abs(d.dot(footprint.xAxis)) - footprint.halfW, 0.0)
        val dz = max(abs(d.dot(footprint.zAxis)) - footprint.halfD, 0.0)
        val dy = max(max(item.baseM - headHeightM, headHeightM - item.topM), 0.0)
        return sqrt(dx * dx + dy * dy + dz * dz)
    }
}
