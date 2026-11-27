package com.uaybalam.gaia.data.controller

import android.os.SystemClock
import com.pico.spatial.tracking.controller.ControllerActionData
import com.pico.spatial.tracking.controller.ControllerTrackingProvider
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.garden.ControllerMap
import com.uaybalam.gaia.core.garden.PadCommand
import com.uaybalam.gaia.log.GaiaLog

/**
 * The controllers' buttons from `ControllerTrackingProvider` (6.1 knowledge base `spatial-sdk_tracking_controller-tracking.md`): a
 * snapshot of A/B/X/Y, triggers, grips and thumbsticks (pushed and pressed in) per frame, in Full Space only, so in the garden. The listener runs on the
 * provider's thread: it keeps the latest snapshot and when each trigger last went down; [commands] reads the snapshot on the main
 * thread. The right trigger is left to the system's ray; the left trigger and the left grip are `ControllerMap`'s modifiers.
 */
class ProviderPadSource : PadSource {
    private var provider: ControllerTrackingProvider? = null

    @Volatile private var latest: ControllerActionData? = null

    @Volatile private var leftDownMs = 0L

    @Volatile private var rightDownMs = 0L

    @Volatile private var leftUpMs = 0L

    @Volatile private var leftHeld = false

    private var leftWas = false
    private var rightWas = false

    private val listener =
        ControllerTrackingProvider.ControllerActionListener { data ->
            latest = data
            val left = data.left?.let(::triggerDown) == true
            val right = data.right?.let(::triggerDown) == true
            if (left && !leftWas) leftDownMs = SystemClock.uptimeMillis()
            if (!left && leftWas) leftUpMs = SystemClock.uptimeMillis()
            if (right && !rightWas) rightDownMs = SystemClock.uptimeMillis()
            leftWas = left
            leftHeld = left
            rightWas = right
        }

    override fun start(): Boolean {
        val p = ControllerTrackingProvider()
        val result =
            runCatching {
                p.addControllerActionListener(listener)
                p.start()
            }.getOrNull()
        val support = runCatching { p.supportState }.getOrNull()
        GaiaLog.evt("pad_tracking", "start" to result, "support" to support)
        // DEVICE_NOT_SUPPORTED (no controller yet) or NOT_IN_FULL_SPACE can recover by themselves, so only a failed start gives up.
        if (result == null) {
            stop(p)
            return false
        }
        provider = p
        return true
    }

    override fun stop() {
        provider?.let(::stop)
        provider = null
        latest = null
    }

    private fun stop(p: ControllerTrackingProvider) {
        runCatching { p.removeControllerActionListener(listener) }
        runCatching { p.stop() }
    }

    override fun commands(map: ControllerMap, nowMs: Long): List<PadCommand> {
        val data = latest ?: return emptyList()
        val left = data.left
        val right = data.right
        val stick = right?.thumbstickValue
        return map.update(
            a = right?.aButtonPressed == true,
            b = right?.bButtonPressed == true,
            x = left?.xButtonPressed == true,
            y = left?.yButtonPressed == true,
            leftTrigger = left?.let(::triggerDown) == true,
            leftGrip = left?.gripPressed == true,
            stickX = stick?.x?.toDouble() ?: 0.0,
            stickY = (stick?.y?.toDouble() ?: 0.0) * PlatformConfig.STICK_UP_SIGN,
            nowMs = nowMs,
            // Pressing a stick in (2026-11-27): the left hides or shows the plan, the right brings the dock.
            leftStickPress = left?.thumbstickPressed == true,
            rightStickPress = right?.thumbstickPressed == true,
        )
    }

    /**
     * Only while the left trigger is held, or was let go a moment ago (its release can reach Gaia just before the ray's): once the
     * controllers are set down, a hand's ray (`RayBasedPinch`) must never read as the left trigger from a press long past.
     */
    override fun leftTriggerLast(): Boolean =
        leftDownMs > rightDownMs && (leftHeld || SystemClock.uptimeMillis() - leftUpMs <= PlatformConfig.LEFT_TRIGGER_GRACE_MS)

    private fun triggerDown(action: com.pico.spatial.tracking.controller.ControllerAction): Boolean =
        action.triggerPressed || action.triggerValue >= PlatformConfig.TRIGGER_DOWN
}
