package com.uaybalam.gaia.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.foundation.dsl.DefaultWindowContainer
import com.pico.spatial.ui.foundation.dsl.Immersion
import com.pico.spatial.ui.foundation.dsl.SpatialAppScope
import com.pico.spatial.ui.foundation.dsl.Stage
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.ui.stage.garden.GardenStage
import com.uaybalam.gaia.ui.windows.planner.PlannerWindow

/** Declares Gaia's containers (§5.4): PlannerWindow, and the Stage `garden` it opens. */
fun mainApp(scope: SpatialAppScope) =
    with(scope) {
        val container = (context.applicationContext as GaiaApp).container

        // PlannerWindow (SP-01): id, Planar, 1280×800 dp, ContentSize and the glass are on the launcher in
        // AndroidManifest.xml; the constraints pin it (min = max).
        DefaultWindowContainer {
            AppRoot(container) {
                PlannerWindow(
                    modifier =
                        Modifier.windowConstraints(
                            minWidth = UiConfig.WINDOW_WIDTH,
                            maxWidth = UiConfig.WINDOW_WIDTH,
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
    }

@Composable
private fun AppRoot(container: AppContainer, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppContainer provides container) { PicoTheme(content = content) }
}
