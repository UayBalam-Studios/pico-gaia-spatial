package com.uaybalam.gaia.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/**
 * Latitude and longitude with Apply (FR-26, UI-06, UI-21), and Clear when [onClear] is given and there's a location to clear. The
 * keyboard is the full one, because a numeric pad has no minus sign and half the world's coordinates need it. A value out of
 * range is refused, with the range as the hint.
 */
@Composable
fun LocationFields(location: GeoPoint?, buttonHeight: Dp, onLocation: (GeoPoint) -> Unit, onClear: (() -> Unit)? = null) {
    var lat by remember(location) { mutableStateOf(location?.lat?.toString().orEmpty()) }
    var lon by remember(location) { mutableStateOf(location?.lon?.toString().orEmpty()) }
    var refused by remember { mutableStateOf(false) }
    val dismiss = rememberDismissKeyboard()
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
        Field(R.string.latitude, lat, Modifier.weight(1f), dismiss) {
            lat = it
            refused = false
        }
        Field(R.string.longitude, lon, Modifier.weight(1f), dismiss) {
            lon = it
            refused = false
        }
    }
    if (refused) {
        Text(text = stringResource(R.string.location_range), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
        Button(
            onClick = {
                dismiss()
                val point = GeoPoint.parse(lat, lon)
                if (point == null) refused = true else onLocation(point)
            },
            modifier = Modifier.weight(1f),
            size = ButtonDefaults.buttonSize(height = buttonHeight),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Text(text = stringResource(R.string.apply))
        }
        if (onClear != null && location != null) {
            Button(
                onClick = {
                    dismiss()
                    onClear()
                },
                modifier = Modifier.weight(1f),
                size = ButtonDefaults.buttonSize(height = buttonHeight),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.row(),
            ) {
                Text(text = stringResource(R.string.clear))
            }
        }
    }
}

@Composable
private fun Field(label: Int, value: String, modifier: Modifier, onDone: () -> Unit, onValue: (String) -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(UiConfig.FIELD_LABEL_GAP)) {
        Text(text = stringResource(label), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        TextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
    }
}
