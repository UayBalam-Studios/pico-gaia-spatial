package com.uaybalam.gaia.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.uaybalam.gaia.data.anchors.AnchorStore
import com.uaybalam.gaia.data.export.Exporter
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.ground.GroundSource
import com.uaybalam.gaia.data.hmd.HmdPoseSource
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.domain.GardenHost
import com.uaybalam.gaia.ecs.FrameDriver
import com.uaybalam.gaia.ecs.GardenAssembler
import com.uaybalam.gaia.ecs.GestureSink
import java.time.ZoneId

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

    /** The store DBG `anchors` picked; null = the real one, on only if `ANCHORS_AVAILABLE`. */
    fun anchorStore(): AnchorStore?

    /** The fake or failing opener while DBG `link_opener` picked one; null = the browser. */
    fun linkOpener(): LinkOpener?

    /** The time zone DBG `sun_tz` set; null = the device's. */
    fun sunZone(): ZoneId?

    /** The source DBG `ground_mode` picked; null = what `GROUND_MODE` says. */
    fun groundSource(): GroundSource?

    /** The fake exporter while DBG `exporter fake` is on; null = what `EXPORT_MODE` says. */
    fun exporter(): Exporter?

    /** The fake picker while DBG `picker fake` is on; null = the system's, when `PICKER_AVAILABLE`. */
    fun documentPicker(): DocumentPicker?

    /** A key went down in PlannerWindow (Phase 6's key probe, `probe_key`). Main thread. */
    fun onWindowKey(code: Int, ctrl: Boolean, shift: Boolean)

    /** The 2D map drew [shapes] shapes in [nanos] (DBG `perf_map`'s `map_drawn`). Main thread. */
    fun onMapDrawn(nanos: Long, shapes: Int)

    /** The probes while their content is on: they take the garden's gestures. Null otherwise. */
    fun gestureSink(): GestureSink?

    /** Measures FrameDriver (`perf_frame`); null in release builds. */
    fun frameObserver(): FrameDriver.Observer?

    /** The garden's entity tree was built. Main thread. */
    fun onGardenAssembled(scene: GardenAssembler)

    /** The garden's entity tree is about to be destroyed. Main thread. */
    fun onGardenDisposed()

    /** Whether the dock shows the debug Probes tool. */
    val hasProbes: Boolean

    /** The dock's Probes panel; nothing in release builds. */
    @Composable
    fun DockProbes(modifier: Modifier)

    /** Whether the preview probe currently fills PlannerWindow's main area. */
    @Composable
    fun plannerProbeShowing(): Boolean

    /** The preview probe, in PlannerWindow's main area; nothing in release builds. */
    @Composable
    fun PlannerProbe(modifier: Modifier)

    /** Whether the volume probe fills the Garden volume. */
    @Composable
    fun volumeProbeShowing(): Boolean

    /** The volume probe, filling the Garden volume; nothing in release builds. */
    @Composable
    fun VolumeProbe(modifier: Modifier)
}
