package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
import com.uaybalam.gaia.core.garden.AlignSource
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.tour.TourTarget
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.tour.tourTarget

/**
 * The dock's top bar (UI-15): the plan name, the alignment chip, the cost, Undo, Redo, Hide plan, Face me, Bring here (or Pin dock
 * when the dock follows the user) and Leave garden. Hide plan and Bring here came with the headset feedback of 2026-11-27.
 */
@Composable
fun DockTopBar(
    planName: String,
    align: AlignState,
    hasMarkers: Boolean,
    cost: String,
    canUndo: Boolean,
    canRedo: Boolean,
    pinned: Boolean,
    follows: Boolean,
    planHidden: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onTogglePin: () -> Unit,
    onBringDock: () -> Unit,
    onHidePlan: () -> Unit,
    onFaceMe: () -> Unit,
    onLeave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().height(UiConfig.DOCK_TOP_BAR),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = planName,
            modifier = Modifier.weight(1f, fill = false),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        AlignmentChip(align, hasMarkers, Modifier.tourTarget(TourTarget.DOCK_ALIGN_CHIP))
        Spacer(Modifier.weight(1f))
        Text(text = stringResource(R.string.est_price, cost), color = VisualConfig.accent, style = GaiaType.title, maxLines = 1)
        Row(Modifier.tourTarget(TourTarget.DOCK_UNDO_REDO), horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP)) {
            TopIcon(R.drawable.ic_gaia_undo, R.string.undo, canUndo, onUndo)
            TopIcon(R.drawable.ic_gaia_redo, R.string.redo, canRedo, onRedo)
        }
        TopIcon(
            if (planHidden) R.drawable.ic_gaia_eye_off else R.drawable.ic_gaia_eye,
            if (planHidden) R.string.show_plan else R.string.hide_plan,
            true,
            onHidePlan,
            selected = planHidden,
        )
        TopIcon(R.drawable.ic_gaia_face_me, R.string.face_me, true, onFaceMe)
        if (follows) {
            TopIcon(R.drawable.ic_gaia_pin, R.string.pin_dock, true, onTogglePin, selected = pinned, Modifier.tourTarget(TourTarget.DOCK_PIN))
        } else {
            TopIcon(R.drawable.ic_gaia_call_dock, R.string.bring_dock, true, onBringDock, modifier = Modifier.tourTarget(TourTarget.DOCK_PIN))
        }
        Button(
            onClick = onLeave,
            modifier = Modifier.tourTarget(TourTarget.DOCK_LEAVE),
            size = ButtonDefaults.buttonSize(width = UiConfig.DOCK_LEAVE_WIDTH, height = UiConfig.DOCK_BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_gaia_leave),
                    contentDescription = null,
                    modifier = Modifier.size(UiConfig.BUTTON_ICON),
                )
                Text(text = stringResource(R.string.leave_garden), maxLines = 1)
            }
        }
    }
}

@Composable
private fun TopIcon(
    icon: Int,
    description: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = IconButtonDefaults.iconButtonSize(UiConfig.DOCK_BUTTON_DP),
        colors = GaiaButtons.roundIcon(selected = selected),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            modifier = Modifier.size(UiConfig.DOCK_ICON),
        )
    }
}

/** The alignment chip (UI-15): a dot and text for where the flow stands; statuses always come with text (UI-23). */
@Composable
private fun AlignmentChip(align: AlignState, hasMarkers: Boolean, modifier: Modifier = Modifier) {
    val aligned = align.step == AlignStep.Aligned && hasMarkers
    val fill: Color
    val dot: Color
    val textColor: Color
    val text: Int
    when {
        align.step == AlignStep.NotStarted -> {
            fill = VisualConfig.alignChipFill
            dot = VisualConfig.alignChipDot
            textColor = PicoTheme.colorScheme.labelPrimary
            text = R.string.not_aligned
        }
        !aligned -> {
            fill = VisualConfig.alignChipFill
            dot = VisualConfig.alignChipDot
            textColor = PicoTheme.colorScheme.labelPrimary
            text = R.string.aligning
        }
        align.stale -> {
            fill = VisualConfig.staleFill
            dot = VisualConfig.staleDot
            textColor = VisualConfig.staleDot
            text = R.string.check_alignment
        }
        else -> {
            fill = VisualConfig.alignedFill
            dot = VisualConfig.alignedDot
            textColor = VisualConfig.alignedText
            text = alignedText(align.source)
        }
    }
    Row(
        modifier =
            modifier.height(UiConfig.DOCK_CHIP_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.DOCK_CHIP_HEIGHT))
                .background(fill)
                .padding(horizontal = UiConfig.DOCK_CHIP_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(UiConfig.DOCK_CHIP_DOT).clip(CircleShape).background(dot))
        Spacer(Modifier.width(UiConfig.BUTTON_ICON_GAP))
        Text(text = stringResource(text), color = textColor, style = GaiaType.caption, maxLines = 1)
    }
}

/** "Aligned · markers" also covers START once the markers are set (UI-15). */
fun alignedText(source: AlignSource?): Int =
    when (source) {
        AlignSource.ANCHORS -> R.string.aligned_anchors
        AlignSource.ANCHOR_ONE -> R.string.aligned_one_anchor
        AlignSource.CORNERS -> R.string.aligned_corners
        else -> R.string.aligned_markers
    }
