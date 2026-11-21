package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.common.rememberDismissKeyboard
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlinx.coroutines.delay

/** A dock button the panel's main action uses: full width, with its icon (UI-19, UI-20). */
@Composable
internal fun DockPrimaryButton(icon: Int?, text: String, onClick: () -> Unit, modifier: Modifier = Modifier, primary: Boolean = true) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = if (primary) GaiaButtons.primary() else GaiaButtons.row(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon?.let {
                Icon(painter = painterResource(it), contentDescription = null, modifier = Modifier.size(UiConfig.DOCK_ICON))
            }
            Text(text = text, maxLines = 1)
        }
    }
}

/** A secondary dock button. */
@Composable
internal fun DockRowButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, selected: Boolean = false) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = if (selected) GaiaButtons.primary() else GaiaButtons.row(),
    ) {
        Text(text = text, maxLines = 2, textAlign = TextAlign.Center)
    }
}

/** Two taps (SP-13): the first arms it for `CONFIRM_ARM_MS`, and the second acts. */
@Composable
internal fun DockTwoTapButton(text: String, armedText: String, onConfirm: () -> Unit, modifier: Modifier = Modifier) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(EditorConfig.CONFIRM_ARM_MS)
            armed = false
        }
    }
    DockRowButton(
        text = if (armed) armedText else text,
        onClick = {
            if (armed) {
                armed = false
                onConfirm()
            } else {
                armed = true
            }
        },
        modifier = modifier,
    )
}

/**
 * Typing a measured length (FR-25, D-41): meters or decimal feet, "," or "." as the separator. A value outside the field's range is
 * refused, with the range as the hint.
 */
@Composable
internal fun LengthField(start: Double, units: UnitSystem, buttonHeight: Dp = UiConfig.DOCK_BUTTON_DP, onLength: (Double) -> Unit) {
    var text by remember(start, units) { mutableStateOf(Units.lengthInput(start, units)) }
    var refused by remember { mutableStateOf(false) }
    val dismiss = rememberDismissKeyboard()
    fun apply() {
        dismiss()
        val meters = Units.parseLength(text, units)
        if (meters == null || meters < PlotConfig.MIN_EDGE_M || meters > PlotConfig.MAX_EDGE_M) {
            refused = true
        } else {
            onLength(meters)
        }
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = text,
            onValueChange = {
                text = it
                refused = false
            },
            modifier = Modifier.weight(1f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { apply() }),
        )
        Button(
            onClick = ::apply,
            size = ButtonDefaults.buttonSize(height = buttonHeight),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Text(text = stringResource(R.string.apply))
        }
    }
    if (refused) {
        Text(
            text = stringResource(R.string.range_hint, Units.length(PlotConfig.MIN_EDGE_M, units), Units.length(PlotConfig.MAX_EDGE_M, units)),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.caption,
        )
    }
}
