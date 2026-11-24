package com.uaybalam.gaia.ui.tour

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.Slider
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.layout.offset
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.TourConfig
import com.uaybalam.gaia.core.tour.CalloutPlacement
import com.uaybalam.gaia.core.tour.ControlKind
import com.uaybalam.gaia.core.tour.Rect2
import com.uaybalam.gaia.core.tour.TourCondition
import com.uaybalam.gaia.core.tour.TourLayout
import com.uaybalam.gaia.core.tour.TourPractice
import com.uaybalam.gaia.core.tour.TourSignal
import com.uaybalam.gaia.core.tour.TourState
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlin.math.roundToInt

/** A tour card's sizes where it shows: PlannerWindow's (SP-12's 56 dp buttons) or the dock's (64 dp, D-51). */
data class TourMetrics(
    val cardWidth: Dp,
    val wideWidth: Dp,
    val padding: Dp,
    val targetGap: Dp,
    val button: Dp,
    val smallButton: Dp,
    val guide: GuidePlace,
    /** How far the card floats above the surface: the window's main area is a portal in front of it; the dock has none. */
    val cardLift: Dp,
) {
    companion object {
        val WINDOW =
            TourMetrics(
                UiConfig.TOUR_CARD_WIDTH,
                UiConfig.TOUR_CARD_WIDE,
                UiConfig.TOUR_CARD_PADDING,
                UiConfig.TOUR_TARGET_GAP,
                UiConfig.BUTTON_DP,
                UiConfig.MIN_TARGET_DP,
                GuidePlace.WINDOW,
                UiConfig.TOUR_LIFT,
            )
        val DOCK =
            TourMetrics(
                UiConfig.DOCK_TOUR_CARD_WIDTH,
                UiConfig.DOCK_TOUR_CARD_WIDE,
                UiConfig.DOCK_TOUR_CARD_PADDING,
                UiConfig.DOCK_TOUR_TARGET_GAP,
                UiConfig.DOCK_BUTTON_DP,
                UiConfig.DOCK_ROW_BUTTON,
                GuidePlace.GARDEN,
                0.dp,
            )
    }
}

/**
 * A tour step on screen: a scrim with a lit, ringed cut-out around the step's control, and the step's card beside it (or in the
 * middle). Only the card takes pinches: the scrim has no pointer input, so the control under the cut-out — and everything else —
 * still works, which is how "try it" steps are done. [targets] holds the tagged controls' bounds in this root. The scrim stays on
 * the surface: a lifted layer the window's size hides the window's own content behind it on the emulator, so only the card floats
 * ([TourMetrics.cardLift]), as the main area's toolbar does. The card is a dark plate with light text, whatever PicoTheme's text is.
 * A practice step's card holds the thing to practice on (a target to pinch, a slider to pinch and drag), and [onPractice] gets its
 * signal once the user has done it.
 */
@Composable
fun TourOverlay(
    state: TourState,
    context: Set<TourCondition>,
    targets: TourTargets,
    metrics: TourMetrics,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onPractice: (TourSignal) -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = state.step
    val density = LocalDensity.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    val spot: Rect? =
        if (step.layout == TourLayout.CALLOUT) {
            step.target?.let { targets.bounds[it] }?.translate(-origin)?.inflate(with(density) { UiConfig.TOUR_SPOT_PADDING.toPx() })
        } else {
            null
        }
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot() }) {
        Canvas(Modifier.matchParentSize()) {
            val corner = CornerRadius(UiConfig.TOUR_SPOT_CORNER.toPx())
            val scrim =
                Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(Offset.Zero, size))
                    spot?.let { addRoundRect(RoundRect(it, corner)) }
                }
            drawPath(scrim, VisualConfig.tourScrim)
            spot?.let {
                drawRoundRect(
                    color = VisualConfig.tourRing,
                    topLeft = it.topLeft,
                    size = it.size,
                    cornerRadius = corner,
                    style = Stroke(UiConfig.TOUR_RING.toPx()),
                )
            }
        }
        val (n, of) = state.position(context)
        Layout(
            // A new step is a new card, so its scroll starts at the top.
            content = { key(state.tour, state.index) { TourCard(state, n, of, metrics, onNext, onBack, onSkip, onPractice) } },
            modifier = Modifier.matchParentSize(),
        ) { measurables, constraints ->
            val margin = UiConfig.TOUR_MARGIN.roundToPx()
            val wanted = if (step.layout == TourLayout.CALLOUT) metrics.cardWidth else metrics.wideWidth
            val width = wanted.roundToPx().coerceAtMost((constraints.maxWidth - 2 * margin).coerceAtLeast(0))
            val card = measurables.first().measure(Constraints(width, width, 0, (constraints.maxHeight - 2 * margin).coerceAtLeast(0)))
            val place =
                CalloutPlacement.place(
                    width = card.width.toDouble(),
                    height = card.height.toDouble(),
                    overlayWidth = constraints.maxWidth.toDouble(),
                    overlayHeight = constraints.maxHeight.toDouble(),
                    target = spot?.let { Rect2(it.left.toDouble(), it.top.toDouble(), it.right.toDouble(), it.bottom.toDouble()) },
                    prefer = step.target?.let(CalloutPlacement::preferred).orEmpty(),
                    gap = metrics.targetGap.toPx().toDouble(),
                    margin = margin.toDouble(),
                )
            layout(constraints.maxWidth, constraints.maxHeight) { card.place(place.x.roundToInt(), place.y.roundToInt()) }
        }
    }
}

/** The step's card: where it is in the tour and Skip, the words, how to do it, what to practice on, "try it", then Back and Next. */
@Composable
private fun TourCard(
    state: TourState,
    n: Int,
    of: Int,
    metrics: TourMetrics,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onSkip: () -> Unit,
    onPractice: (TourSignal) -> Unit,
) {
    val step = state.step
    val texts = TourTexts.of(step)
    val centered = step.layout != TourLayout.CALLOUT
    val lift = if (metrics.cardLift > 0.dp) Modifier.offset(z = metrics.cardLift) else Modifier
    Column(
        modifier =
            lift.clip(RoundedCornerShape(UiConfig.TOUR_CARD_CORNER))
                .background(VisualConfig.tourCard)
                .padding(metrics.padding),
        verticalArrangement = Arrangement.spacedBy(UiConfig.TOUR_CARD_GAP),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = stringResource(R.string.tour_count, n, of), color = VisualConfig.tourTextSecondary, style = GaiaType.label)
            Spacer(Modifier.weight(1f))
            if (!state.isFirst && !state.isLast) {
                Button(
                    onClick = onSkip,
                    size = ButtonDefaults.buttonSize(height = metrics.smallButton),
                    shape = GaiaButtons.pill,
                    colors = GaiaButtons.onPlate(),
                    contentPadding = PaddingValues(horizontal = UiConfig.TOUR_SKIP_PADDING),
                ) {
                    Text(text = stringResource(R.string.tour_skip), maxLines = 1)
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(UiConfig.TOUR_CARD_GAP),
        ) {
            Text(
                text = stringResource(texts.title),
                color = VisualConfig.tourText,
                style = if (centered) GaiaType.headline else GaiaType.title,
                fontWeight = FontWeight.Bold,
            )
            Text(text = stringResource(texts.body), color = VisualConfig.tourText, style = GaiaType.body)
            if (step.layout == TourLayout.CONTROLS) {
                ControlsGuide(metrics.guide, onDark = true)
            } else {
                if (step.controls.isNotEmpty()) {
                    Text(text = stringResource(R.string.tour_controls_caps), color = VisualConfig.tourTextSecondary, style = GaiaType.label)
                    step.controls.forEach { kind -> ControlLine(kind) }
                }
            }
            when (val practice = step.practice) {
                TourPractice.TAP -> PracticeTap { onPractice(practice.signal) }
                TourPractice.DRAG -> PracticeDrag { onPractice(practice.signal) }
                null -> Unit
            }
            texts.tryIt?.let { TryLine(it) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(UiConfig.TOUR_CARD_GAP)) {
            val first = state.isFirst
            TourButton(if (first) R.string.not_now else R.string.back, primary = false, metrics, if (first) onSkip else onBack, Modifier.weight(1f))
            val next =
                when {
                    first -> R.string.tour_start
                    state.isLast -> R.string.tour_finish
                    else -> R.string.tour_next
                }
            TourButton(next, primary = true, metrics, onNext, Modifier.weight(1f))
        }
    }
}

/** One way of doing the step: its icon in a disc, then the words. */
@Composable
private fun ControlLine(kind: ControlKind) {
    val (words, icon) = TourTexts.control(kind)
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.TOUR_CONTROL_GAP), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(UiConfig.TOUR_CONTROL_DISC).clip(CircleShape).background(VisualConfig.tourControlDisc),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = VisualConfig.accent,
                modifier = Modifier.size(UiConfig.TOUR_CONTROL_ICON),
            )
        }
        Text(text = stringResource(words), color = VisualConfig.tourTextSecondary, style = GaiaType.body, modifier = Modifier.weight(1f))
    }
}

/**
 * The pinch practice: a sprout in a large disc that lights up where the user looks (`spatialHoverEffect`), so they see what a pinch
 * will press before pressing it. A tap of any kind (a pinch, a trigger pull, a click) is [onDone].
 */
@Composable
private fun PracticeTap(onDone: () -> Unit) {
    val description = stringResource(R.string.tour_practice_target)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier =
                Modifier.size(UiConfig.TOUR_PRACTICE_TARGET)
                    .clip(CircleShape)
                    .spatialHoverEffect()
                    .clickable(onClick = onDone)
                    .semantics { contentDescription = description }
                    .background(VisualConfig.tourControlDisc),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_sprout),
                contentDescription = null,
                tint = VisualConfig.accent,
                modifier = Modifier.size(UiConfig.TOUR_PRACTICE_ICON),
            )
        }
    }
}

/**
 * The drag practice: a SpatialUI slider from its start, done when it's let go at least [TourConfig.PRACTICE_DRAG_DONE] along. A
 * pinch and drag, a held trigger or a mouse drag all move it.
 */
@Composable
private fun PracticeDrag(onDone: () -> Unit) {
    var value by remember { mutableFloatStateOf(0f) }
    Slider(
        value = value,
        onValueChange = { value = it },
        onValueChangeFinished = { if (value >= TourConfig.PRACTICE_DRAG_DONE) onDone() },
        modifier = Modifier.fillMaxWidth().padding(vertical = UiConfig.TOUR_PRACTICE_SLIDER_PADDING),
    )
}

/** "TRY IT" and what to do, on the accent's tint. */
@Composable
private fun TryLine(text: Int) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(UiConfig.TOUR_TRY_CORNER))
                .background(VisualConfig.tourTryFill)
                .padding(UiConfig.TOUR_TRY_PADDING),
    ) {
        Text(text = stringResource(R.string.tour_try_caps), color = VisualConfig.accent, style = GaiaType.label)
        Text(text = stringResource(text), color = VisualConfig.tourText, style = GaiaType.body, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TourButton(text: Int, primary: Boolean, metrics: TourMetrics, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        size = ButtonDefaults.buttonSize(height = metrics.button),
        shape = GaiaButtons.pill,
        colors = if (primary) GaiaButtons.primary() else GaiaButtons.onPlate(),
    ) {
        Text(text = stringResource(text), maxLines = 1)
    }
}
