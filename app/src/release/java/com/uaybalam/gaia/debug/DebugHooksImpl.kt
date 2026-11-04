package com.uaybalam.gaia.debug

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
import com.uaybalam.gaia.platform.AppContainer
import com.uaybalam.gaia.platform.DebugHooks
import java.time.ZoneId

/** Release builds contain no probes, fakes or debug commands (TECH-03). */
class DebugHooksImpl : DebugHooks {
    override fun install(container: AppContainer) = Unit

    override fun gardenHost(): GardenHost? = null

    override fun hmdPoseSource(): HmdPoseSource? = null

    override fun anchorStore(): AnchorStore? = null

    override fun linkOpener(): LinkOpener? = null

    override fun sunZone(): ZoneId? = null

    override fun groundSource(): GroundSource? = null

    override fun exporter(): Exporter? = null

    override fun documentPicker(): DocumentPicker? = null

    override fun onWindowKey(code: Int, ctrl: Boolean, shift: Boolean) = Unit

    override fun onMapDrawn(nanos: Long, shapes: Int) = Unit

    override fun gestureSink(): GestureSink? = null

    override fun frameObserver(): FrameDriver.Observer? = null

    override fun onGardenAssembled(scene: GardenAssembler) = Unit

    override fun onGardenDisposed() = Unit

    override val hasProbes = false

    @Composable
    override fun DockProbes(modifier: Modifier) = Unit

    @Composable
    override fun plannerProbeShowing(): Boolean = false

    @Composable
    override fun PlannerProbe(modifier: Modifier) = Unit

    @Composable
    override fun volumeProbeShowing(): Boolean = false

    @Composable
    override fun VolumeProbe(modifier: Modifier) = Unit
}
