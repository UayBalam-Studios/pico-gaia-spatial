package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.plan.Pin
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.ui.common.rememberDismissKeyboard
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType

/** What the Pins panel's controls do. */
class PinActions(
    val onKind: (PinKind) -> Unit,
    val onSelect: (String) -> Unit,
    val onRename: (String, String) -> Unit,
    val onDelete: (String) -> Unit,
)

/** The dock's Pins panel (UI-20, mockup 13): the six kinds, which arm it, and the pins with Rename and Delete. */
@Composable
fun PinPanel(pins: List<Pin>, editor: EditorState, actions: PinActions, modifier: Modifier = Modifier) {
    val chosen = (editor.mode as? EditorMode.Pinning)?.kind
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP)) {
        Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_LABEL_CHIP_GAP)) {
            for (row in PinKind.entries.chunked(CHIPS_PER_ROW)) {
                Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_LABEL_CHIP_GAP)) {
                    for (kind in row) KindChip(kind, kind == chosen) { actions.onKind(kind) }
                }
            }
        }
        Text(
            text = stringResource(if (pins.isEmpty() && chosen == null) R.string.pin_empty else R.string.pin_hint),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.body,
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP),
        ) {
            pins.forEach { PinRow(it, it.uid == editor.selectedPinUid, actions) }
        }
    }
}

private fun chipLabel(kind: PinKind): Int =
    when (kind) {
        PinKind.WATER -> R.string.pin_water
        PinKind.POWER -> R.string.pin_power
        PinKind.TREE -> R.string.pin_tree
        PinKind.UTILITY -> R.string.pin_utility
        PinKind.GATE -> R.string.pin_gate
        PinKind.OTHER -> R.string.pin_other
    }

@Composable
private fun KindChip(kind: PinKind, chosen: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.width(UiConfig.DOCK_LABEL_CHIP_W)
                .height(UiConfig.DOCK_LABEL_CHIP_H)
                .clip(CircleShape)
                .spatialHoverEffect()
                .clickable(onClick = onClick)
                .background(if (chosen) VisualConfig.primaryFill else VisualConfig.secondaryButton),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PIN_CHIP_GAP, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KindDot(kind)
        Text(
            text = stringResource(chipLabel(kind)),
            color = if (chosen) VisualConfig.onPrimaryFill else PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
private fun KindDot(kind: PinKind) {
    Box(Modifier.size(UiConfig.DOCK_PIN_DOT).clip(CircleShape).background(VisualConfig.pinColor(kind)))
}

/** A pin's row: pinch it to select the pin. Rename opens the keyboard (D-41). */
@Composable
private fun PinRow(pin: Pin, selected: Boolean, actions: PinActions) {
    var renaming by remember(pin.uid) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP)) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(UiConfig.DOCK_PIN_ROW)
                    .clip(RoundedCornerShape(UiConfig.DOCK_ROW_CORNER))
                    .spatialHoverEffect()
                    .clickable { actions.onSelect(pin.uid) }
                    .background(if (selected) VisualConfig.pinRowSelected else VisualConfig.rowFill)
                    .padding(start = UiConfig.DOCK_ROW_PADDING, end = UiConfig.DOCK_EDGE_CARD_PADDING),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KindDot(pin.kind)
            Text(
                text = pin.label,
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.title,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            RowButton(R.string.rename) { renaming = !renaming }
            RowButton(R.string.delete) { actions.onDelete(pin.uid) }
        }
        if (renaming) {
            RenameField(pin.label) {
                actions.onRename(pin.uid, it)
                renaming = false
            }
        }
    }
}

@Composable
private fun RowButton(text: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_ROW_BUTTON),
        shape = CircleShape,
        colors = GaiaButtons.row(),
    ) {
        Text(text = stringResource(text), maxLines = 1)
    }
}

@Composable
private fun RenameField(start: String, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(start) }
    val dismiss = rememberDismissKeyboard()
    fun finish() {
        dismiss()
        onDone(text)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it.take(PlacementConfig.MAX_LABEL_CHARS) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { finish() }),
        )
        Button(
            onClick = ::finish,
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Text(text = stringResource(R.string.apply))
        }
    }
}

private const val CHIPS_PER_ROW = 3
