package com.uaybalam.gaia.ui.windows.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * The header (UI-02) in Phase 2: the app mark, the name and plan, Undo, Redo and "Go to garden". A control whose phase hasn't
 * arrived isn't shown, so the plot chip and the pane buttons come later, and the name isn't a button yet.
 */
@Composable
fun Header(
    planName: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onGoToGarden: (OpenSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(UiConfig.HEADER_HEIGHT),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppMark()
        Spacer(Modifier.width(UiConfig.HEADER_GAP))
        Column {
            Text(
                text = stringResource(R.string.app_name),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.title,
            )
            Text(
                text = planName,
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
            )
        }
        Spacer(Modifier.weight(1f))
        HeaderIcon(R.drawable.ic_gaia_undo, R.string.undo, canUndo, onUndo)
        Spacer(Modifier.width(UiConfig.HEADER_ICON_GAP))
        HeaderIcon(R.drawable.ic_gaia_redo, R.string.redo, canRedo, onRedo)
        Spacer(Modifier.width(UiConfig.HEADER_GAP))
        Button(
            onClick = { onGoToGarden(OpenSource.BUTTON) },
            size = ButtonDefaults.buttonSize(width = UiConfig.GO_BUTTON_WIDTH, height = UiConfig.BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gaia_sprout),
                    contentDescription = null,
                    modifier = Modifier.size(UiConfig.BUTTON_ICON),
                )
                Text(text = stringResource(R.string.go_to_garden))
            }
        }
    }
}

@Composable
private fun HeaderIcon(icon: Int, description: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        size = IconButtonDefaults.iconButtonSize(UiConfig.BUTTON_DP),
        colors = GaiaButtons.roundIcon(),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            modifier = Modifier.size(UiConfig.BUTTON_ICON),
        )
    }
}

/** A `PH_` square of the app mark's color with its initial, until Phase 8's studio mark (UI-02). */
@Composable
private fun AppMark() {
    Box(
        modifier =
            Modifier.size(UiConfig.APP_MARK)
                .clip(RoundedCornerShape(UiConfig.APP_MARK_CORNER))
                .background(VisualConfig.appMark),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = stringResource(R.string.ph_app_mark), color = VisualConfig.onAppMark, style = GaiaType.title)
    }
}
