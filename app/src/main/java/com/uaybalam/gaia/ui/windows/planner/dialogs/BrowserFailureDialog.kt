package com.uaybalam.gaia.ui.windows.planner.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.windows.AlertDialog
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** The browser refused the link (UI-13, F13): copy it and open it by hand. */
@Composable
fun BrowserFailureDialog(onCopy: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Text(text = stringResource(R.string.browser_failed_title), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline)
        },
        content = {
            Text(text = stringResource(R.string.browser_failed_body), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body)
        },
        buttons = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UiConfig.CHECKLIST_BUTTON_GAP),
            ) {
                Button(
                    onClick = onClose,
                    modifier = Modifier.weight(1f),
                    size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                    shape = GaiaButtons.pill,
                    colors = GaiaButtons.secondary(),
                ) {
                    Text(text = stringResource(R.string.close))
                }
                Button(
                    onClick = onCopy,
                    modifier = Modifier.weight(1f),
                    size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                    shape = GaiaButtons.pill,
                    colors = GaiaButtons.primary(),
                ) {
                    Text(text = stringResource(R.string.copy_link))
                }
            }
        },
    )
}
