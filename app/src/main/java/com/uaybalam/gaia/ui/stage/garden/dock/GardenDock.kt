package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pico.spatial.ui.foundation.material.backgroundMaterial
import com.pico.spatial.ui.platform.Material
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.core.config.DockConfig
import com.uaybalam.gaia.core.config.PlacementConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.garden.AlignStep
import com.uaybalam.gaia.core.garden.MarkerId
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.DockTool
import com.uaybalam.gaia.ui.stage.garden.GardenUiState
import com.uaybalam.gaia.ui.stage.garden.GardenViewModel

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
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val outer = LocalDensity.current
        val scale = maxWidth.value / DockConfig.W_DP
        viewModel.onDockMeasured(maxWidth.value)
        CompositionLocalProvider(LocalDensity provides Density(outer.density * scale, outer.fontScale)) {
            Column(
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
                        }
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
                    onUndo = viewModel::onUndo,
                    onRedo = viewModel::onRedo,
                    onTogglePin = viewModel::onTogglePin,
                    onLeave = viewModel::onLeave,
                )
                Spacer(Modifier.height(UiConfig.DOCK_TOP_GAP))
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    ToolRail(
                        active = if (state.showsAlignStep) DockTool.SITE else state.tool,
                        hasProbes = hasProbes,
                        onTool = viewModel::onTool,
                        modifier = Modifier.width(UiConfig.DOCK_RAIL_WIDTH).fillMaxHeight(),
                    )
                    DockContent(state, viewModel, probes, Modifier.width(UiConfig.DOCK_CONTENT_WIDTH).fillMaxHeight())
                    MiniMap(
                        plan = state.plan,
                        catalog = state.catalog,
                        selectedUid = state.editor.selectedUid,
                        notice = state.notice,
                        user = user,
                        modifier = Modifier.width(UiConfig.DOCK_MAP_COLUMN).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/** The active tool's panel, or the current alignment step, which replaces them until the plan is aligned (UI-15). */
@Composable
private fun DockContent(
    state: GardenUiState,
    viewModel: GardenViewModel,
    probes: @Composable (Modifier) -> Unit,
    modifier: Modifier,
) {
    when {
        state.tool == DockTool.PROBES ->
            Column(modifier.verticalScroll(rememberScrollState())) { probes(Modifier.fillMaxWidth()) }
        state.showsAlignStep ->
            AlignStepPanel(state.align, state.plan, state.hasHeadPose, viewModel.alignActions, modifier)
        state.tool == DockTool.ADD ->
            AddPanel(
                catalog = state.catalog,
                catalogFailed = state.catalogFailed,
                region = state.plan.region,
                armedType = (state.editor.mode as? EditorMode.Armed)?.typeId,
                keepPlacing = state.editor.keepPlacing,
                canPlaceHere = state.hasHeadPose,
                atLimit = state.plan.items.size >= PlacementConfig.MAX_ITEMS,
                onArm = viewModel::onArm,
                onPlaceHere = viewModel::onHere,
                onKeepPlacing = viewModel::onKeepPlacing,
                onCancel = viewModel::onCancel,
                modifier = modifier,
            )
        state.tool == DockTool.SELECT -> SelectContent(state, viewModel, modifier)
        else -> SiteContent(state, viewModel, modifier)
    }
}

@Composable
private fun SelectContent(state: GardenUiState, viewModel: GardenViewModel, modifier: Modifier) {
    val selected = state.editor.selectedUid?.let(state.plan::item)
    val type = selected?.let { state.catalog?.get(it.typeId) }
    if (type != null) {
        ItemPanel(
            type = type,
            region = state.plan.region,
            units = state.plan.units,
            moving = state.editor.mode is EditorMode.Moving,
            canBringHere = state.hasHeadPose,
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
        residual = stringResource(R.string.residual_fact, Units.length(kotlin.math.abs(state.align.residualM), state.plan.units)),
        markers = stringResource(R.string.site_markers_fact, MarkerId.A.name, a?.label.orEmpty(), MarkerId.B.name, b?.label.orEmpty(), apart),
        onGroundCheck = viewModel::onGroundCheck,
        modifier = modifier,
    )
}
