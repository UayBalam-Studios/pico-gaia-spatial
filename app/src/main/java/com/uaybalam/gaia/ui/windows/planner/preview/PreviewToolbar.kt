package com.uaybalam.gaia.ui.windows.planner.preview

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.uaybalam.gaia.R
import com.uaybalam.gaia.ui.windows.planner.MainToolbar
import com.uaybalam.gaia.ui.windows.planner.ToolbarButton

/** The preview's buttons (FR-43, D-48). */
class PreviewActions(
    val onZoomIn: () -> Unit,
    val onZoomOut: () -> Unit,
    val onTurnLeft: () -> Unit,
    val onTurnRight: () -> Unit,
    val onReset: () -> Unit,
    val onNorth: () -> Unit,
)

/** UI-11's toolbar, "3D view": Zoom in, Zoom out | Turn the view left, Turn the view right | Reset view. */
@Composable
fun PreviewToolbar(actions: PreviewActions, modifier: Modifier = Modifier) {
    MainToolbar(
        name = R.string.preview_toolbar,
        groups =
            listOf(
                listOf(
                    ToolbarButton(R.drawable.ic_gaia_zoom_in, R.string.zoom_in, actions.onZoomIn),
                    ToolbarButton(R.drawable.ic_gaia_zoom_out, R.string.zoom_out, actions.onZoomOut),
                ),
                listOf(
                    ToolbarButton(R.drawable.ic_gaia_rotate_left, R.string.turn_left, actions.onTurnLeft),
                    ToolbarButton(R.drawable.ic_gaia_rotate_right, R.string.turn_right, actions.onTurnRight),
                ),
                listOf(ToolbarButton(R.drawable.ic_gaia_fit, R.string.reset_view, actions.onReset)),
            ),
        modifier = modifier,
    )
}
