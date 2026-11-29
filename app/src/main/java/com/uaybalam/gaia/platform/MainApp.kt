package com.uaybalam.gaia.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Form
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.PlacementContext
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.pico.spatial.ui.foundation.dsl.VolumeAlignment
import com.pico.spatial.ui.foundation.dsl.WindowContainer
import com.pico.spatial.ui.foundation.dsl.WindowContainerSize
import com.pico.spatial.ui.foundation.dsl.WorldScale
import com.pico.spatial.ui.platform.LengthUnit
import com.pico.spatial.ui.platform.LocalPhysicalLengthConverter
import com.pico.spatial.ui.platform.resize.CaptionBarType
import com.pico.spatial.ui.platform.resize.ContainerResizeType
import com.pico.spatial.ui.platform.resize.VolumeBasePanelType
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VolumeSide
import com.uaybalam.gaia.core.config.VolumeConfig
import com.uaybalam.gaia.domain.IndoorDisplay
import com.uaybalam.gaia.log.GaiaLog
import com.uaybalam.gaia.ui.stage.garden.GardenStage
import com.uaybalam.gaia.ui.volume.GardenVolume
import com.uaybalam.gaia.ui.windows.planner.PlannerWindow

/**
 * Declares Gaia's containers (§5.4): PlannerWindow, the Stage `garden` it opens, and the Garden volume, which opens only while
 * the Settings switch "Garden in its own volume" is on.
 */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        val container = (context.applicationContext as GaiaApp).container

        // PlannerWindow (SP-01): id, Planar, 1280×800 dp, ContentSize and the glass are on the launcher in
        // AndroidManifest.xml; the constraints pin it (min = max). With the garden in its own volume it's 640 wide: under
        // ContentSize a change of the constraints resizes the window.
        DefaultWindowContainer {
            AppRoot(container) {
                val inVolume by container.indoorDisplay.inVolume.collectAsStateWithLifecycle()
                val width = if (inVolume) UiConfig.NARROW_WINDOW_WIDTH else UiConfig.WINDOW_WIDTH
                PlannerWindow(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = width,
                            maxWidth = width,
                            minHeight = UiConfig.WINDOW_HEIGHT,
                            maxHeight = UiConfig.WINDOW_HEIGHT,
                        )
                )
            }
        }

        // GardenStage (SP-02): Full Space; the Mixed style and the upper-limb mode are passed to openStage.
        Stage(id = ContainerIds.GARDEN, immersion = Immersion.Default) {
            AppRoot(container) { GardenStage() }
        }

        // The Garden volume: level with the floor, no glass, its physical size fixed, opened to PlannerWindow's left.
        WindowContainer(
            id = ContainerIds.GARDEN_VOLUME,
            form = Form.Volumetric,
            defaultSize =
                WindowContainerSize(
                    VolumeConfig.WIDTH_M.toFloat(),
                    VolumeConfig.HEIGHT_M.toFloat(),
                    VolumeConfig.DEPTH_M.toFloat(),
                    LengthUnit.Meters,
                ),
            resizeType = ContainerResizeType.ContentSize,
            enableMaterialBackground = false,
            volumeAlignment = VolumeAlignment.Gravity,
            defaultVolumeBasePanelType = VolumeBasePanelType.Default,
            defaultCaptionBarType = CaptionBarType.Default,
            placement = besidePlanner(container.indoorDisplay),
            worldScale = WorldScale.Fixed,
        ) {
            AppRoot(container) {
                val converter = LocalPhysicalLengthConverter.current
                GardenVolume(
                    modifier =
                        Modifier.windowConstraints(
                            width = converter.lengthToDp(VolumeConfig.WIDTH_M.toFloat(), LengthUnit.Meters),
                            height = converter.lengthToDp(VolumeConfig.HEIGHT_M.toFloat(), LengthUnit.Meters),
                            depth = converter.lengthToDp(VolumeConfig.DEPTH_M.toFloat(), LengthUnit.Meters),
                        )
                )
            }
        }
    }

/**
 * Beside PlannerWindow on the side `VOLUME_SIDE` names (the mockup's left); where the system puts it when PlannerWindow isn't
 * open. Logs `volume_placement side planner`.
 */
private fun besidePlanner(display: IndoorDisplay): (PlacementContext) -> Placement = { context ->
    val planner = context.containers.firstOrNull { it.id == ContainerIds.PLANNER }
    val side = display.volumeSide.value
    val orientation =
        when (side) {
            VolumeSide.LEFT -> Placement.Orientation.Left
            VolumeSide.RIGHT -> Placement.Orientation.Right
            VolumeSide.TOP -> Placement.Orientation.Top
            VolumeSide.BOTTOM -> Placement.Orientation.Bottom
            VolumeSide.SYSTEM -> null
        }
    GaiaLog.evt("volume_placement", "side" to side.name.lowercase(), "planner" to (planner != null), "containers" to context.containers.size)
    if (planner == null || orientation == null) Placement.none() else Placement.placement(planner, orientation)
}

@Composable
private fun AppRoot(container: AppContainer, content: @Composable () -> Unit) {
    // Whatever language the strings came out in, the catalog's text follows it.
    val tag = stringResource(R.string.language_tag)
    LaunchedEffect(tag) { container.languages.onShown(tag) }
    CompositionLocalProvider(LocalAppContainer provides container) { PicoTheme(content = content) }
}
