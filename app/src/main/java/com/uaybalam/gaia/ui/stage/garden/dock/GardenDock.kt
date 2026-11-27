package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.AlignConfig
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.garden.AlignSource
import com.uaybalam.gaia.core.garden.AlignState
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.garden.PinchPurpose
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.tour.TourId
import com.uaybalam.gaia.core.tour.TourTarget
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.platform.LocalAppContainer
import com.uaybalam.gaia.ui.common.clearanceText
import com.uaybalam.gaia.ui.common.statusColor
import com.uaybalam.gaia.ui.common.statusText
import com.uaybalam.gaia.ui.stage.garden.GardenUiState
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.tour.LocalTourTargets
import com.uaybalam.gaia.ui.tour.TourMetrics
import com.uaybalam.gaia.ui.tour.TourOverlay
import com.uaybalam.gaia.ui.tour.TourTargets
import com.uaybalam.gaia.ui.tour.tourTarget
import kotlin.math.abs

/**
 * The Garden Dock's frame (UI-15, SP-07): 16 + 96 + 544 + 352 + 16 = 1024 dp wide inside a 0.64 × 0.40 m panel. The panel
 * holds whatever dp the platform's length rule gives it, so the content is laid out at UI-15's 1024 × 640 dp under a
 * scaled density: the physical size and the column widths both hold. `probe_dock` reports the rule.
 */
@Composable
fun GardenDock(
    viewModel: GardenViewModel,
    hasProbes: Boolean,
    probes: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val user = viewModel.mapUser.collectAsStateWithLifecycle()
    val thumbs by viewModel.thumbs.collectAsStateWithLifecycle()
    val tours = LocalAppContainer.current.tours
    val tour by tours.state.collectAsStateWithLifecycle()
    val tourContext by tours.context.collectAsStateWithLifecycle()
    val tourTargets = remember { TourTargets() }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / DockConfig.W_DP
        viewModel.onDockMeasured(maxWidth.value)
        CompositionLocalProvider(
            LocalDensity provides Density(outer.density * scale, outer.fontScale),
            LocalTourTargets provides tourTargets,
        ) {
            // A pinch anywhere on the dock, the tour's card included, holds it still (FR-31). The material stays on this root: a
            // material on a child becomes its own layer, drawn over its siblings, which hid the tour's overlay.
            Box(
                modifier =
                    Modifier.requiredSize(UiConfig.DOCK_WIDTH, UiConfig.DOCK_HEIGHT)
                        .clip(RoundedCornerShape(UiConfig.DOCK_CORNER))
                        .backgroundMaterial(enable = true, style = Material.Regular)
                        .pointerInput(viewModel) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                viewModel.onDockPinched(true)
                                do {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                } while (event.changes.any { it.pressed })
                                viewModel.onDockPinched(false)
                            }
                        },
            ) {
                Column(
                    modifier =
                        Modifier.fillMaxSize()
                            .padding(UiConfig.DOCK_PADDING),
                ) {
                    DockTopBar(
                        planName = state.plan.name,
                        align = state.align,
                        hasMarkers = state.plan.site.hasMarkers,
                        cost = MoneyFormat.format(state.totals.total, state.plan.region),
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        pinned = state.dockPinned,
                        follows = state.dockFollows,
                        planHidden = state.planHidden,
                        onUndo = viewModel::onUndo,
                        onRedo = viewModel::onRedo,
                        onTogglePin = viewModel::onTogglePin,
                        onBringDock = viewModel::onBringDock,
                        onHidePlan = viewModel::onHidePlan,
                        onFaceMe = viewModel::onFaceDock,
                        onLeave = viewModel::onLeave,
                    )
                    val banner = bannerText(state)
                    if (banner != null) {
                        Spacer(Modifier.height(UiConfig.DOCK_BANNER_GAP))
                        DockBanner(banner, onLeave = viewModel::onLeave.takeIf { state.breakMinutes != null })
                        Spacer(Modifier.height(UiConfig.DOCK_BANNER_GAP))
                    } else {
                        Spacer(Modifier.height(UiConfig.DOCK_TOP_GAP))
                    }
                    Row(Modifier.fillMaxWidth().weight(1f)) {
                        ToolRail(
                            active = if (state.showsAlignStep) DockTool.SITE else state.tool,
                            hasProbes = hasProbes,
                            compact = banner != null,
                            walking = state.editor.mode is EditorMode.Walking,
                            onTool = viewModel::onTool,
                            modifier = Modifier.width(UiConfig.DOCK_RAIL_WIDTH).fillMaxHeight(),
                        )
                        DockContent(
                            state,
                            thumbs,
                            viewModel,
                            probes,
                            Modifier.width(UiConfig.DOCK_CONTENT_WIDTH).fillMaxHeight().tourTarget(TourTarget.DOCK_CONTENT),
                        )
                        MiniMap(
                            plan = state.plan,
                            catalog = state.catalog,
                            selectedUid = state.editor.selectedUid,
                            notice = state.notice,
                            breakMinutes = state.breakMinutes,
                            user = user,
                            walk = (state.editor.mode as? EditorMode.Walking)?.points,
                            highlight = highlightedCorners(state.align),
                            modifier = Modifier.width(UiConfig.DOCK_MAP_COLUMN).fillMaxHeight().tourTarget(TourTarget.DOCK_MAP),
                        )
                    }
                }
                tour?.takeIf { it.tour == TourId.GARDEN }?.let { running ->
                    TourOverlay(
                        state = running,
                        context = tourContext,
                        targets = tourTargets,
                        metrics = TourMetrics.DOCK,
                        onNext = tours::next,
                        onBack = tours::back,
                        onSkip = tours::skip,
                        onPractice = tours::practice,
                        modifier = Modifier.matchParentSize(),
                    )
                }
            }
        }
    }
}

/** The corners a CORNERS or FIT step is asking for (F7). */
private fun highlightedCorners(align: AlignState): List<Int> {
    val purpose = (align.step as? AlignStep.PinchA)?.purpose ?: (align.step as? AlignStep.PinchB)?.purpose
    return if (purpose == PinchPurpose.CORNERS || purpose == PinchPurpose.FIT) listOf(align.cornerI, align.cornerJ) else emptyList()
}

/** What the banner row says, or null: the break reminder, else a residual the taps came out with (UI-15). */
@Composable
private fun bannerText(state: GardenUiState): String? {
    val minutes = state.breakMinutes
    val align = state.align
    return when {
        minutes != null -> stringResource(R.string.break_reminder, minutes)
        align.step == AlignStep.Aligned && abs(align.residualM) > AlignConfig.RESIDUAL_WARN_M && align.source == AlignSource.MARKERS ->
            stringResource(
                if (align.residualM > 0) R.string.residual_far else R.string.residual_near,
                Units.length(abs(align.residualM), state.plan.units),
            )
        align.step == AlignStep.Aligned && abs(align.residualM) > AlignConfig.RESIDUAL_WARN_M && align.source == AlignSource.CORNERS ->
            stringResource(
                if (align.residualM > 0) R.string.residual_corners_far else R.string.residual_corners_near,
                Units.length(abs(align.residualM), state.plan.units),
            )
        else -> null
    }
}

/** The banner row (UI-15, mockup 11). [onLeave] is the break reminder's own Leave garden. */
@Composable
private fun DockBanner(text: String, onLeave: (() -> Unit)?) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.DOCK_BANNER_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.DOCK_BANNER_CORNER))
                .background(VisualConfig.bannerFill)
                .padding(start = UiConfig.DOCK_BANNER_PADDING_START, end = UiConfig.DOCK_BANNER_PADDING_END),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gaia_sun),
            contentDescription = null,
            tint = VisualConfig.bannerAmber,
            modifier = Modifier.size(UiConfig.DOCK_BANNER_ICON),
        )
        Text(
            text = text,
            color = VisualConfig.bannerText,
            style = GaiaType.body,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (onLeave != null) {
            // A Button's own padding leaves "Leave garden" no room at 131 dp.
            Box(
                modifier =
                    Modifier.size(UiConfig.DOCK_BANNER_LEAVE_W, UiConfig.DOCK_BANNER_LEAVE_H)
                        .clip(CircleShape)
                        .spatialHoverEffect()
                        .clickable(onClick = onLeave)
                        .background(VisualConfig.bannerButton),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.leave_garden),
                    color = PicoTheme.colorScheme.labelPrimary,
                    style = GaiaType.body,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The active tool's panel, or the current alignment step, which replaces them until the plan is aligned (UI-15). */
@Composable
private fun DockContent(
    state: GardenUiState,
    thumbs: Map<String, ImageBitmap>,
    viewModel: GardenViewModel,
    probes: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    when {
        state.tool == DockTool.PROBES ->
            Column(modifier.verticalScroll(rememberScrollState())) { probes(Modifier.fillMaxWidth()) }
        // The steps are on the step card in front of the user (2026-11-27); the dock says so, and can call the card.
        state.showsAlignStep -> SetupOnCard(onShowHere = viewModel::onBringStepCard, modifier = modifier)
        state.tool == DockTool.ADD ->
            AddPanel(
                catalog = state.catalog,
                catalogFailed = state.catalogFailed,
                region = state.plan.region,
                armedType = (state.editor.mode as? EditorMode.Armed)?.typeId,
                keepPlacing = state.editor.keepPlacing,
                canPlaceHere = state.hasHeadPose,
                atLimit = state.plan.items.size >= PlacementConfig.MAX_ITEMS,
                thumbs = thumbs,
                onArm = viewModel::onArm,
                onPlaceHere = viewModel::onHere,
                onKeepPlacing = viewModel::onKeepPlacing,
                onCancel = viewModel::onCancel,
                modifier = modifier,
            )
        state.tool == DockTool.SELECT -> SelectContent(state, thumbs, viewModel, modifier)
        state.tool == DockTool.MEASURE ->
            MeasurePanel(state.plan.measurements, state.plan.units, state.hasHeadPose, viewModel.measureActions, modifier)
        state.tool == DockTool.BOUNDARY ->
            BoundaryPanel(
                plan = state.plan,
                editor = state.editor,
                catalog = state.catalog,
                canUseFeet = state.hasHeadPose,
                paused = state.align.stale,
                actions = viewModel.boundaryActions,
                modifier = modifier,
            )
        state.tool == DockTool.PINS -> PinPanel(state.plan.pins, state.editor, viewModel.pinActions, modifier)
        state.tool == DockTool.SUN -> SunPanel(state.plan, state.sun, viewModel.sunActions, modifier)
        else -> SiteContent(state, viewModel, modifier)
    }
}

@Composable
private fun SelectContent(state: GardenUiState, thumbs: Map<String, ImageBitmap>, viewModel: GardenViewModel, modifier: Modifier) {
    val selected = state.editor.selectedUid?.let(state.plan::item)
    val type = selected?.let { state.catalog?.get(it.typeId) }
    val catalog = state.catalog
    if (selected != null && type != null && catalog != null) {
        val status = state.rules.result.status(selected.uid)
        ItemPanel(
            type = type,
            thumb = thumbs[type.id],
            region = state.plan.region,
            units = state.plan.units,
            moving = state.editor.mode is EditorMode.Moving,
            canBringHere = state.hasHeadPose,
            status = statusText(status, state.plan, catalog),
            statusColor = statusColor(status),
            clearances =
                if (state.rules.clearanceUid == selected.uid) {
                    state.rules.clearances.map { clearanceText(it, state.plan, catalog) }
                } else {
                    emptyList()
                },
            canSquare = state.plan.plot.hasBoundary,
            actions = viewModel.itemActions,
            modifier = modifier,
        )
    } else {
        val count = state.totals.count
        val cost = MoneyFormat.format(state.totals.total, state.plan.region)
        SelectPanel(
            summary =
                stringResource(
                    R.string.items_cost,
                    pluralStringResource(R.plurals.items_count, count, count),
                    stringResource(R.string.est_price, cost),
                ),
            fadeItems = state.fadeManual,
            showLabels = state.showLabels,
            onFadeItems = viewModel::onFadeItems,
            onShowLabels = viewModel::onShowLabels,
            modifier = modifier,
        )
    }
}

@Composable
private fun SiteContent(state: GardenUiState, viewModel: GardenViewModel, modifier: Modifier) {
    val a = state.plan.site.marker(MarkerId.A)
    val b = state.plan.site.marker(MarkerId.B)
    val apart = if (a != null && b != null) Units.length(kotlin.math.hypot(b.x - a.x, b.z - a.z), state.plan.units) else ""
    SitePanel(
        source = stringResource(alignedText(state.align.source)),
        residual = stringResource(R.string.residual_fact, Units.length(abs(state.align.residualM), state.plan.units)),
        markers = stringResource(R.string.site_markers_fact, MarkerId.A.name, a?.label.orEmpty(), MarkerId.B.name, b?.label.orEmpty(), apart),
        anchors =
            when {
                a?.anchorId != null && b?.anchorId != null -> AnchorsState.SAVED
                state.anchorsUnsaved -> AnchorsState.COULD_NOT_SAVE
                else -> AnchorsState.NOT_SAVED
            },
        hasBoundary = state.plan.plot.hasBoundary,
        canDetect = state.ground.canDetect,
        detect = state.ground.detect,
        actions = viewModel.siteActions,
        modifier = modifier,
    )
}
