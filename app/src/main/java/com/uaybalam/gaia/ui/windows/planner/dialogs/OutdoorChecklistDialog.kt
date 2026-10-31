package com.uaybalam.gaia.ui.windows.planner.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.AlertDialog
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** The outdoor checklist (UI-12, mockup 16): shows before the Stage opens on the first visit of the day (FR-33). */
@Composable
fun OutdoorChecklistDialog(onReady: () -> Unit, onNotNow: () -> Unit) {
    AlertDialog(
        modifier = Modifier.width(UiConfig.CHECKLIST_WIDTH),
        cornerRadius = UiConfig.CHECKLIST_CORNER,
        onDismissRequest = onNotNow,
        icon = {
            Box(
                modifier =
                    Modifier.size(UiConfig.CHECKLIST_ICON_DISC)
                        .clip(CircleShape)
                        .background(VisualConfig.checklistDisc),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gaia_sun),
                    contentDescription = null,
                    tint = VisualConfig.checklistAmber,
                    modifier = Modifier.size(UiConfig.CHECKLIST_ICON),
                )
            }
        },
        title = {
            Text(
                text = stringResource(R.string.checklist_title),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.headline,
            )
        },
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.CHECKLIST_LINE_GAP)) {
                ChecklistLine(R.string.checklist_sun)
                ChecklistLine(R.string.checklist_lenses)
                ChecklistLine(R.string.checklist_area)
                ChecklistLine(R.string.checklist_obstacles)
            }
        },
        buttons = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UiConfig.CHECKLIST_BUTTON_GAP),
            ) {
                Button(
                    onClick = onNotNow,
                    modifier = Modifier.weight(1f),
                    size = ButtonDefaults.buttonSize(height = UiConfig.CHECKLIST_BUTTON),
                    shape = GaiaButtons.pill,
                    colors = GaiaButtons.secondary(),
                ) {
                    Text(text = stringResource(R.string.not_now))
                }
                Button(
                    onClick = onReady,
                    modifier = Modifier.weight(1f),
                    size = ButtonDefaults.buttonSize(height = UiConfig.CHECKLIST_BUTTON),
                    shape = GaiaButtons.pill,
                    colors = GaiaButtons.primary(),
                ) {
                    Text(text = stringResource(R.string.im_ready))
                }
            }
        },
    )
}

@Composable
private fun ChecklistLine(text: Int) {
    Row {
        Box(
            modifier =
                Modifier.padding(top = UiConfig.CHECKLIST_BULLET_TOP)
                    .size(UiConfig.CHECKLIST_BULLET)
                    .clip(CircleShape)
                    .background(VisualConfig.checklistAmber),
        )
        Spacer(Modifier.width(UiConfig.CHECKLIST_BULLET_GAP))
        Text(text = stringResource(text), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body)
    }
}
