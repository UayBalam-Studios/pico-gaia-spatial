package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel

/**
 * The Garden Dock's frame (UI-15, SP-07): 16 + 96 + 544 + 352 + 16 = 1024 dp wide inside a 0.64 × 0.40 m panel. The panel
 * holds whatever dp the platform's length rule gives it, so the content is laid out at UI-15's 1024 × 640 dp under a
 * scaled density: the physical size and the column widths both hold. `probe_dock` reports the rule.
 */
@Composable
fun GardenDock(
    viewModel: GardenViewModel,
    probes: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / DockConfig.W_DP
        viewModel.onDockMeasured(maxWidth.value)
        CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
            Column(
                modifier =
                    Modifier.requiredSize(UiConfig.DOCK_WIDTH, UiConfig.DOCK_HEIGHT)
                        .clip(RoundedCornerShape(UiConfig.DOCK_CORNER))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .pointerInput(viewModel) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                viewModel.onDockPinched(true)
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                } while (event.changes.any { it.pressed })
                                viewModel.onDockPinched(false)
                            }
                        }
                        .padding(UiConfig.DOCK_PADDING),
            ) {
                DockTopBar(pinned = state.dockPinned, onTogglePin = viewModel::onTogglePin, onLeave = viewModel::onLeave)
                Spacer(Modifier.height(UiConfig.DOCK_TOP_GAP))
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    ToolRail(Modifier.width(UiConfig.DOCK_RAIL_WIDTH).fillMaxHeight())
                    Column(
                        modifier =
                            Modifier.width(UiConfig.DOCK_CONTENT_WIDTH)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                    ) {
                        AlignStepPanel(
                            groundChecked = state.groundChecked,
                            onRaise = viewModel::onRaise,
                            onLower = viewModel::onLower,
                            onLooksRight = viewModel::onLooksRight,
                            onGroundCheck = viewModel::onGroundCheck,
                        )
                        Spacer(Modifier.height(UiConfig.DOCK_PANEL_GAP))
                        probes(Modifier.fillMaxWidth())
                    }
                    MiniMap(notice = state.notice, modifier = Modifier.width(UiConfig.DOCK_MAP_COLUMN).fillMaxHeight())
                }
            }
        }
    }
}
