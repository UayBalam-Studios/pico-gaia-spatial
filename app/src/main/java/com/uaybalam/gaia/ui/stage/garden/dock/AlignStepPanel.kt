package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.CircularProgressIndicator
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PinchPurpose
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlin.math.abs

/** What the alignment steps' buttons do. */
class AlignActions(
    val onRaise: () -> Unit,
    val onLower: () -> Unit,
    val onLooksRight: () -> Unit,
    val onHere: () -> Unit,
    val onBack: () -> Unit,
    val onLabel: (MarkerId, String) -> Unit,
    val onResidualTry: () -> Unit,
    val onResidualUse: () -> Unit,
    val onCancel: () -> Unit,
    val onPinchInstead: () -> Unit,
)

/** The current alignment step in the dock's content area (UI-18), which replaces the tool panels until it's done. */
@Composable
fun AlignStepPanel(
    align: AlignState,
    plan: Plan,
    canUseFeet: Boolean,
    actions: AlignActions,
    modifier: Modifier = Modifier,
) {
    when (val step = align.step) {
        AlignStep.LoadingAnchors -> FindingStep(actions, modifier)
        AlignStep.GroundCheck -> GroundCheckStep(actions, modifier)
        is AlignStep.PinchA ->
            if (step.purpose == PinchPurpose.NEW_MARKERS) {
                NewMarkerPinch(1, stringResource(R.string.new_markers_title), null, canUseFeet, align.fromAligned, actions, modifier)
            } else {
                MarkerPinch(MarkerId.A, plan, canUseFeet, align.fromAligned, actions, modifier)
            }
        is AlignStep.PinchB ->
            if (step.purpose == PinchPurpose.NEW_MARKERS) {
                NewMarkerPinch(
                    2,
                    stringResource(R.string.new_markers_second),
                    stringResource(R.string.notice_markers_short),
                    canUseFeet,
                    false,
                    actions,
                    modifier,
                )
            } else {
                MarkerPinch(MarkerId.B, plan, canUseFeet, false, actions, modifier)
            }
        is AlignStep.Labels -> LabelStep(step.marker, align, plan, actions, modifier)
        AlignStep.ResidualCheck -> ResidualStep(align.residualM, plan, actions, modifier)
        AlignStep.NotStarted, AlignStep.Aligned -> Unit
    }
}

/** Waiting for the anchors, up to 8 s (UI-18), with a way out for someone already standing at a marker. */
@Composable
private fun FindingStep(actions: AlignActions, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator()
            Text(text = stringResource(R.string.finding_garden), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
        }
        Spacer(Modifier.weight(1f))
        Button(
            onClick = actions.onPinchInstead,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.secondary(),
        ) {
            Text(text = stringResource(R.string.pinch_markers_instead))
        }
    }
}

@Composable
private fun GroundCheckStep(actions: AlignActions, modifier: Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                .background(VisualConfig.rowFill)
                .padding(UiConfig.DOCK_PANEL_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Text(
            text = stringResource(R.string.ground_check_title),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepButton(R.drawable.ic_gaia_raise, R.string.raise, actions.onRaise)
            StepButton(R.drawable.ic_gaia_lower, R.string.lower, actions.onLower)
            Button(
                onClick = actions.onLooksRight,
                modifier = Modifier.weight(1f),
                size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.primary(),
            ) {
                Text(text = stringResource(R.string.looks_right))
            }
        }
    }
}

@Composable
private fun StepButton(icon: Int, label: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
            colors = GaiaButtons.roundIcon(),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = stringResource(label),
                modifier = Modifier.size(UiConfig.DOCK_ICON),
            )
        }
        Text(text = stringResource(label), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.caption)
    }
}

/** Steps 1 and 2 of new markers. [hint] shows under the text on the second, which is where a short pair gets noticed. */
@Composable
private fun NewMarkerPinch(step: Int, text: String, hint: String?, canUseFeet: Boolean, cancels: Boolean, actions: AlignActions, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Text(text = stringResource(R.string.site_markers_step, step), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
        Text(text = text, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title)
        hint?.let { Text(text = it, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body) }
        Spacer(Modifier.weight(1f))
        PinchControls(canUseFeet, cancels, actions)
    }
}

/** Returning to a plan: stand by each marker and pinch at it (F6). */
@Composable
private fun MarkerPinch(id: MarkerId, plan: Plan, canUseFeet: Boolean, cancels: Boolean, actions: AlignActions, modifier: Modifier) {
    val label = plan.site.marker(id)?.label.orEmpty()
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Text(
            text = stringResource(R.string.pinch_marker, id.name, label),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        Spacer(Modifier.weight(1f))
        PinchControls(canUseFeet, cancels, actions)
    }
}

@Composable
private fun PinchControls(canUseFeet: Boolean, cancels: Boolean, actions: AlignActions) {
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP)) {
        // Without a head pose, "at my feet" is hidden (FR-30).
        if (canUseFeet) {
            Button(
                onClick = actions.onHere,
                modifier = Modifier.fillMaxWidth(),
                size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.primary(),
            ) {
                Text(text = stringResource(R.string.here_at_my_feet))
            }
        }
        // The first pinch of a step started from ALIGNED has nothing to go back to: it returns to the alignment.
        if (cancels) StepButton(R.string.cancel, actions.onCancel) else BackButton(actions.onBack)
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) = StepButton(R.string.back, onClick)

@Composable
private fun StepButton(text: Int, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.secondary(),
    ) {
        Text(text = stringResource(text))
    }
}

/** Step 3 of new markers (UI-18, mockup 02): a card listing A and B, and the label chips. Other opens the keyboard. */
@Composable
private fun LabelStep(marker: MarkerId, align: AlignState, plan: Plan, actions: AlignActions, modifier: Modifier) {
    val a = align.a
    val b = align.b
    val apart = if (a != null && b != null) Units.length(a.distanceTo(b), plan.units) else ""
    val chosen = if (marker == MarkerId.A) align.labelA else align.labelB
    var typing by remember(marker) { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
    ) {
        Text(text = stringResource(R.string.site_markers_step, 3), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
        Text(text = stringResource(R.string.what_is_marker, marker.name), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline)
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                .background(VisualConfig.rowFill),
        ) {
            LabelRow(MarkerId.A, align.labelA, null)
            LabelRow(MarkerId.B, align.labelB, stringResource(R.string.markers_apart, apart))
        }
        val chips =
            listOf(
                R.string.label_fence_post,
                R.string.label_gate,
                R.string.label_house_corner,
                R.string.label_tree,
                R.string.label_stake,
            ).map { stringResource(it) }
        val other = stringResource(R.string.label_other)
        for (row in (chips + other).chunked(CHIPS_PER_ROW)) {
            Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_LABEL_CHIP_GAP)) {
                for (chip in row) {
                    LabelChip(chip, selected = chip == chosen) {
                        if (chip == other) typing = true else actions.onLabel(marker, chip)
                    }
                }
            }
        }
        if (typing) OtherLabelField(other) { actions.onLabel(marker, it) }
        Spacer(Modifier.weight(1f))
        BackButton(actions.onBack)
    }
}

@Composable
private fun LabelRow(id: MarkerId, label: String?, trailing: String?) {
    Row(
        modifier = Modifier.fillMaxWidth().height(UiConfig.DOCK_LABEL_ROW).padding(horizontal = UiConfig.DOCK_PANEL_GAP),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(UiConfig.DOCK_LETTER).clip(CircleShape).background(VisualConfig.marker),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = id.name, color = VisualConfig.onMarker, style = GaiaType.label, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            text = label ?: stringResource(R.string.pick_a_name),
            color = if (label == null) PicoTheme.colorScheme.labelSecondary else PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        if (trailing != null) Text(text = trailing, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption, maxLines = 1)
        if (label != null) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_check),
                contentDescription = null,
                tint = VisualConfig.alignedDot,
                modifier = Modifier.size(UiConfig.DOCK_CHECK_ICON),
            )
        }
    }
}

@Composable
private fun LabelChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier.width(UiConfig.DOCK_LABEL_CHIP_W)
                .height(UiConfig.DOCK_LABEL_CHIP_H)
                .clip(CircleShape)
                .spatialHoverEffect()
                .clickable(onClick = onClick)
                .background(if (selected) VisualConfig.primaryFill else VisualConfig.secondaryButton),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) VisualConfig.onPrimaryFill else PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            maxLines = 1,
        )
    }
}

/** Nothing in the garden requires typing (D-41): an empty field just means "Other". */
@Composable
private fun OtherLabelField(fallback: String, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    fun finish() = onDone(text.trim().ifEmpty { fallback })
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

/** F6: the two pinches came out farther apart or closer together than the stored markers. */
@Composable
private fun ResidualStep(residual: Double, plan: Plan, actions: AlignActions, modifier: Modifier) {
    val amount = Units.length(abs(residual), plan.units)
    Column(
        modifier = modifier.fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP),
    ) {
        Text(
            text = stringResource(if (residual > 0) R.string.residual_far else R.string.residual_near, amount),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
        )
        Spacer(Modifier.weight(1f))
        Button(
            onClick = actions.onResidualTry,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Text(text = stringResource(R.string.try_again))
        }
        Button(
            onClick = actions.onResidualUse,
            modifier = Modifier.fillMaxWidth(),
            size = ButtonDefaults.buttonSize(height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.secondary(),
        ) {
            Text(text = stringResource(R.string.use_anyway))
        }
    }
}

private const val CHIPS_PER_ROW = 3
