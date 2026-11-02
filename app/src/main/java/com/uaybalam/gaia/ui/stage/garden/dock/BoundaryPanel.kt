package com.uaybalam.gaia.ui.stage.garden.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.FenceConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.editor.EditorMode
import com.uaybalam.gaia.core.editor.EditorState
import com.uaybalam.gaia.core.editor.FenceEdge
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.Vec2
import com.uaybalam.gaia.core.geom.edgeLength
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.plan.Corners
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.common.edgeName
import com.uaybalam.gaia.ui.common.sourceLabel
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlinx.coroutines.delay

/** What the Boundary panel's controls do. */
class BoundaryActions(
    val onWalk: () -> Unit,
    val onCornerAtFeet: () -> Unit,
    val onUndoCorner: () -> Unit,
    val onFinish: () -> Unit,
    val onCancelWalk: () -> Unit,
    val onSelectEdge: (Int) -> Unit,
    val onEdgeLength: (Int, Double) -> Unit,
    val onFence: (Int) -> Unit,
    val onMoveCorner: () -> Unit,
    val onDeleteCorner: () -> Unit,
    val onFit: () -> Unit,
)

/** The dock's Boundary panel (UI-19, mockups 05, 06): a walk under way, the boundary's sides, or the way to start one. */
@Composable
fun BoundaryPanel(
    plan: Plan,
    editor: EditorState,
    catalog: Catalog?,
    canUseFeet: Boolean,
    paused: Boolean,
    actions: BoundaryActions,
    modifier: Modifier = Modifier,
) {
    val mode = editor.mode
    when {
        mode is EditorMode.Walking -> WalkState(mode, plan, canUseFeet, paused, actions, modifier)
        plan.plot.hasBoundary -> EdgesState(plan, editor, catalog, actions, modifier)
        else -> StartState(actions, modifier)
    }
}

@Composable
private fun StartState(actions: BoundaryActions, modifier: Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP)) {
        DockPrimaryButton(null, stringResource(R.string.walk_line), actions.onWalk)
        Text(text = stringResource(R.string.walk_hint), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
    }
}

@Composable
private fun WalkState(
    mode: EditorMode.Walking,
    plan: Plan,
    canUseFeet: Boolean,
    paused: Boolean,
    actions: BoundaryActions,
    modifier: Modifier,
) {
    val corners = mode.points
    val corner = UiConfig.DOCK_PANEL_CORNER
    val ring = VisualConfig.walkCardRing
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_GAP)) {
        Text(text = stringResource(R.string.walk_header), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label)
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .heightIn(min = UiConfig.DOCK_WALK_CARD)
                    .clip(RoundedCornerShape(corner))
                    .background(VisualConfig.walkCardFill)
                    .drawWithContent {
                        drawContent()
                        val radius = corner.toPx()
                        drawRoundRect(color = ring, cornerRadius = CornerRadius(radius, radius), style = Stroke(UiConfig.DOCK_WALK_RING.toPx()))
                    }
                    .padding(horizontal = UiConfig.DOCK_PANEL_PADDING),
            verticalArrangement = Arrangement.Center,
        ) {
            Text(text = walkStatus(corners, plan), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.headline, maxLines = 1)
        }
        Text(
            text = stringResource(if (paused) R.string.walk_paused else R.string.walk_hint),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.body,
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP),
        ) {
            for (side in 0 until corners.size - 1) {
                WalkedSide(side, corners[side].distanceTo(corners[side + 1]), plan)
            }
        }
        if (canUseFeet) DockPrimaryButton(R.drawable.ic_gaia_feet, stringResource(R.string.corner_at_feet), actions.onCornerAtFeet)
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_LABEL_CHIP_GAP)) {
            DockRowButton(stringResource(R.string.undo_corner), actions.onUndoCorner, Modifier.weight(1f))
            DockRowButton(stringResource(R.string.finish), actions.onFinish, Modifier.weight(1f))
            CancelWalkButton(mode, actions.onCancelWalk, Modifier.weight(1f))
        }
    }
}

@Composable
private fun walkStatus(corners: List<Vec2>, plan: Plan): String =
    if (corners.size < 2) {
        stringResource(R.string.corner_label, (corners.size + 1).toString())
    } else {
        stringResource(R.string.walk_status, corners.size + 1, Units.length(corners[corners.size - 2].distanceTo(corners.last()), plan.units))
    }

@Composable
private fun WalkedSide(side: Int, length: Double, plan: Plan) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.DOCK_WALK_ROW)
                .clip(RoundedCornerShape(UiConfig.DOCK_WALK_ROW_CORNER))
                .background(VisualConfig.rowFill)
                .padding(horizontal = UiConfig.DOCK_ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.edge_pair, Corners.letter(side), Corners.letter(side + 1)),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(text = Units.length(length, plan.units), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
    }
}

/** Cancel asks again once there are two corners, because they took real walking (FR-17). The reducer keeps time; this shows it. */
@Composable
private fun CancelWalkButton(mode: EditorMode.Walking, onCancel: () -> Unit, modifier: Modifier) {
    var showArmed by remember { mutableStateOf(false) }
    LaunchedEffect(mode.cancelArmedAtMs) {
        showArmed = mode.cancelArmedAtMs != null
        if (showArmed) {
            delay(EditorConfig.CONFIRM_ARM_MS)
            showArmed = false
        }
    }
    DockRowButton(
        text = if (showArmed) stringResource(R.string.tap_again_discard, mode.points.size) else stringResource(R.string.cancel),
        onClick = onCancel,
        modifier = modifier,
    )
}

@Composable
private fun EdgesState(plan: Plan, editor: EditorState, catalog: Catalog?, actions: BoundaryActions, modifier: Modifier) {
    val plot = plan.plot
    val polygon = Polygon(plot.vertices)
    Column(modifier = modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_PANEL_ROW_GAP)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.boundary_header, sourceLabel(plot.source).uppercase()),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.label,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.area_perimeter, Units.area(polygon.area(), plan.units), Units.length(polygon.perimeter(), plan.units)),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.body,
                maxLines = 1,
            )
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP),
        ) {
            editor.selectedCorner?.let { CornerCard(it, editor, plot.vertices.size, actions) }
            for (edge in plot.vertices.indices) {
                if (edge == editor.selectedEdge) {
                    SelectedEdge(edge, plan, catalog, actions)
                } else {
                    EdgeRow(edge, plan) { actions.onSelectEdge(edge) }
                }
            }
            Text(text = stringResource(R.string.edge_type_hint), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        }
        val canFit = plan.site.hasMarkers && (plot.source == PlotSource.TYPED || plot.source == PlotSource.EDITED || plot.source == PlotSource.IMPORTED)
        if (canFit) DockRowButton(stringResource(R.string.fit_boundary), actions.onFit, Modifier.fillMaxWidth())
        DockTwoTapButton(
            text = stringResource(R.string.walk_again),
            armedText = stringResource(R.string.tap_again_walk),
            onConfirm = actions.onWalk,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun EdgeRow(edge: Int, plan: Plan, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.DOCK_ROW_DP)
                .clip(RoundedCornerShape(UiConfig.DOCK_ROW_CORNER))
                .spatialHoverEffect()
                .clickable(onClick = onClick)
                .background(VisualConfig.rowFill)
                .padding(horizontal = UiConfig.DOCK_ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = edgeName(edge, plan.plot.vertices.size),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = Units.length(plan.plot.vertices.edgeLength(edge), plan.units),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.body,
        )
    }
}

/** The selected side (UI-19): an amber card with its Fence button. Pinching its length types a measured one. */
@Composable
private fun SelectedEdge(edge: Int, plan: Plan, catalog: Catalog?, actions: BoundaryActions) {
    var typing by remember(edge) { mutableStateOf(false) }
    val length = plan.plot.vertices.edgeLength(edge)
    val corner = UiConfig.DOCK_PANEL_CORNER
    val ring = VisualConfig.selection
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(corner))
                .background(VisualConfig.edgeCardFill)
                .drawWithContent {
                    drawContent()
                    val radius = corner.toPx()
                    drawRoundRect(color = ring, cornerRadius = CornerRadius(radius, radius), style = Stroke(UiConfig.DOCK_EDGE_RING.toPx()))
                }
                .padding(UiConfig.DOCK_EDGE_CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP),
    ) {
        Row(
            modifier =
                Modifier.fillMaxWidth()
                    .height(UiConfig.DOCK_EDGE_CARD_ROW)
                    .clickable { typing = !typing }
                    .padding(horizontal = UiConfig.DOCK_EDGE_CARD_PADDING),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = edgeName(edge, plan.plot.vertices.size),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.body,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = Units.length(length, plan.units),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.body,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        if (typing) {
            LengthField(length, plan.units) {
                actions.onEdgeLength(edge, it)
                typing = false
            }
        }
        val panel = catalog?.get(FenceConfig.TYPE_ID)
        if (panel != null) {
            val count = FenceEdge.panelCount(length, panel.footprintW)
            val cost = MoneyFormat.format(count * panel.price.inRegion(plan.region), plan.region)
            DockPrimaryButton(
                R.drawable.ic_gaia_fence,
                pluralStringResource(R.plurals.fence_edge, count, count, cost),
                { actions.onFence(edge) },
            )
        }
    }
}

/** A selected flag's actions (UI-19). A boundary keeps at least 3 corners. */
@Composable
private fun CornerCard(corner: Int, editor: EditorState, corners: Int, actions: BoundaryActions) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(UiConfig.DOCK_PANEL_CORNER))
                .background(VisualConfig.walkCardFill)
                .padding(UiConfig.DOCK_EDGE_CARD_PADDING),
        verticalArrangement = Arrangement.spacedBy(UiConfig.DOCK_ROW_GAP),
    ) {
        Text(
            text = stringResource(R.string.corner_label, Corners.letter(corner)),
            color = PicoTheme.colorScheme.labelPrimary,
            style = GaiaType.body,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = UiConfig.DOCK_EDGE_CARD_PADDING),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.DOCK_LABEL_CHIP_GAP)) {
            DockRowButton(
                stringResource(R.string.move_corner),
                actions.onMoveCorner,
                Modifier.weight(1f),
                selected = editor.mode is EditorMode.MovingCorner,
            )
            DockRowButton(
                stringResource(R.string.delete_corner),
                actions.onDeleteCorner,
                Modifier.weight(1f),
                enabled = corners > PlotConfig.MIN_VERTICES,
            )
        }
    }
}
