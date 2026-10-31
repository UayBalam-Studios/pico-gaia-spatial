package com.uaybalam.gaia.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.GestureSink

/** A debug broadcast command (`DBG <cmd> [arg]`), handled exactly like a UI intent or gesture (TECH-03). */
data class DebugCommand(val cmd: String, val arg: String?)

/**
 * Debug-only extension points (TECH-03). `app/src/debug` installs the receiver, probes and fakes; `app/src/release`
 * installs a no-op, so release builds contain none of the probe code.
 */
interface DebugHooks {
    fun install(container: AppContainer)

    /** The headless host while DBG `garden_host headless` is on; null = the Stage. */
    fun gardenHost(): GardenHost?

    /** The fake pose while DBG `hmd fake` is on; null = HMD tracking. */
    fun hmdPoseSource(): HmdPoseSource?

    /** Probe code that receives the garden's raw gestures. */
    fun gestureSink(): GestureSink

    /** Measures FrameDriver (`perf_frame`); null in release builds. */
    fun frameObserver(): FrameDriver.Observer?

    /** The garden's entity tree was built. Main thread. */
    fun onGardenAssembled(scene: GardenAssembler)

    /** The garden's entity tree is about to be destroyed. Main thread. */
    fun onGardenDisposed()

    /** The dock's Probes panel; nothing in release builds. */
    @Composable
    fun DockProbes(modifier: Modifier)

    /** Whether the preview probe currently fills PlannerWindow's main area. */
    @Composable
    fun plannerProbeShowing(): Boolean

    /** The preview probe, in PlannerWindow's main area; nothing in release builds. */
    @Composable
    fun PlannerProbe(modifier: Modifier)
}
