package com.uaybalam.gaia.ui.tour

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

/**
 * Which controls a guide lists: PlannerWindow's or the garden's, each with hands, then a controller.
 * Every standard spatial input works, and hands come first (the client's ask, 2026-11-23).
 */
enum class GuidePlace { WINDOW, GARDEN }

/**
 * The controls guide: one card per way of acting, each with what tapping and dragging look like (§5.5). [onDark] is for the tour's
 * dark card, with light text; otherwise it follows PicoTheme, as in the Controls dialog. [withButtons] adds the controller's
 * buttons under the garden's cards, full width: the Controls dialog has room for them, and the garden tour gives them a card of
 * their own, so its controls card fits without scrolling.
 */
@Composable
fun ControlsGuide(place: GuidePlace, modifier: Modifier = Modifier, onDark: Boolean = false, withButtons: Boolean = false) {
    val colors =
        if (onDark) {
            GuideColors(VisualConfig.cardFill, VisualConfig.tourControlDisc, VisualConfig.accent, VisualConfig.tourText, VisualConfig.tourTextSecondary)
        } else {
            GuideColors(
                PicoTheme.colorScheme.fillTertiary,
                VisualConfig.gardenCardFill,
                VisualConfig.appMark,
                PicoTheme.colorScheme.labelPrimary,
                PicoTheme.colorScheme.labelSecondary,
            )
        }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(UiConfig.GUIDE_GAP)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(UiConfig.GUIDE_GAP),
        ) {
            val card = Modifier.weight(1f).fillMaxHeight()
            when (place) {
                GuidePlace.WINDOW -> {
                    GuideCard(R.drawable.ic_gaia_hand, R.string.guide_hands, listOf(R.string.guide_hands_press, R.string.guide_hands_drag), colors, card)
                    GuideCard(
                        R.drawable.ic_gaia_controller,
                        R.string.guide_controller,
                        listOf(R.string.guide_controller_press, R.string.guide_controller_drag),
                        colors,
                        card,
                    )
                }
                GuidePlace.GARDEN -> {
                    GuideCard(
                        R.drawable.ic_gaia_hand,
                        R.string.guide_hands,
                        listOf(R.string.guide_garden_hands_press, R.string.guide_garden_hands_drag, R.string.guide_garden_hands_more),
                        colors,
                        card,
                    )
                    GuideCard(
                        R.drawable.ic_gaia_controller,
                        R.string.guide_garden_controller,
                        listOf(
                            R.string.guide_garden_controller_press,
                            R.string.guide_garden_controller_hold,
                            R.string.guide_garden_controller_note,
                        ),
                        colors,
                        card,
                    )
                }
            }
        }
        if (place == GuidePlace.GARDEN && withButtons) {
            GuideCard(
                R.drawable.ic_gaia_controller,
                R.string.guide_buttons,
                listOf(R.string.guide_buttons_plain, R.string.guide_buttons_trigger, R.string.guide_buttons_grip, R.string.guide_buttons_stick),
                colors,
                Modifier.fillMaxWidth(),
            )
        }
    }
}

/** A guide card's fill, its icon's disc and tint, and its text colors. */
private data class GuideColors(val fill: Color, val disc: Color, val icon: Color, val title: Color, val line: Color)

@Composable
private fun GuideCard(icon: Int, title: Int, lines: List<Int>, colors: GuideColors, modifier: Modifier) {
    Column(
        modifier =
            modifier.clip(RoundedCornerShape(UiConfig.GUIDE_CARD_CORNER))
                .background(colors.fill)
                .padding(UiConfig.GUIDE_CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.TOUR_CARD_GAP),
    ) {
        // The icon sits above the title, so a narrow column (the Controls dialog's) keeps "Controller" on one line.
        Box(
            modifier = Modifier.size(UiConfig.GUIDE_ICON_DISC).clip(CircleShape).background(colors.disc),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = colors.icon,
                modifier = Modifier.size(UiConfig.GUIDE_ICON),
            )
        }
        Text(text = stringResource(title), color = colors.title, style = GaiaType.title, fontWeight = FontWeight.Bold, maxLines = 1)
        lines.forEach { line ->
            Text(text = stringResource(line), color = colors.line, style = GaiaType.body)
        }
    }
}

/** Settings → Help → Controls: both guides, the window's and the garden's, with Close. */
@Composable
fun ControlsDialog(onClose: () -> Unit) {
    AlertDialog(
        modifier = Modifier.width(UiConfig.CONTROLS_DIALOG_WIDTH),
        cornerRadius = UiConfig.CONTROLS_DIALOG_CORNER,
        onDismissRequest = onClose,
        title = {
            Text(text = stringResource(R.string.controls_title), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline)
        },
        content = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(UiConfig.GUIDE_GAP),
            ) {
                Text(text = stringResource(R.string.controls_window_caps), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
                ControlsGuide(GuidePlace.WINDOW)
                Text(text = stringResource(R.string.controls_garden_caps), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
                ControlsGuide(GuidePlace.GARDEN, withButtons = true)
            }
        },
        buttons = {
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                size = ButtonDefaults.buttonSize(height = UiConfig.DIALOG_BUTTON),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.primary(),
            ) {
                Text(text = stringResource(R.string.close))
            }
        },
    )
}
