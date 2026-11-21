package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.ListItemDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.PlotConfig
import com.uaybalam.gaia.core.geo.GeoPoint
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.geom.edgeLength
import com.uaybalam.gaia.core.plan.North
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlotShape
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.sun.SunClock
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.ui.common.LocationFields
import com.uaybalam.gaia.ui.common.edgeName
import com.uaybalam.gaia.ui.common.rememberDismissKeyboard
import com.uaybalam.gaia.ui.common.sourceLabel
import com.uaybalam.gaia.ui.stage.garden.dock.LengthField
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import kotlinx.coroutines.delay

/** What the Plot pane's controls do. */
class PlotActions(
    val onBack: () -> Unit,
    val onRect: (Double, Double) -> Unit,
    val onClear: () -> Unit,
    val onEdgeLength: (Int, Double) -> Unit,
    val onLocation: (GeoPoint?) -> Unit,
    val onNorth: (Double?) -> Unit,
    val onImportBoundary: () -> Unit,
)

/**
 * The Plot pane (UI-06): the shape, a rectangle's size or a boundary's sides to type, and the facts, sized in the site frame (FR-42),
 * with the imported file's name; Import boundary when there's a picker (FR-37); then the location and north the sun needs (FR-26),
 * and the D-42 note when the plot is far from this headset's time zone. No mockup draws it.
 */
@Composable
fun PlotPane(plan: Plan, zoneOffsetSeconds: Int, canImport: Boolean, actions: PlotActions, modifier: Modifier = Modifier) {
    val plot = plan.plot
    var shape by remember(plot.shape) { mutableStateOf(plot.shape) }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        PaneTitle(R.string.plot_title, actions.onBack)
        ShapeChoice(shape, plot.hasBoundary, onShape = { shape = it }, onClear = actions.onClear)
        when (shape) {
            PlotShape.RECT -> RectangleFields(plan, actions.onRect)
            PlotShape.POLYGON -> if (plot.hasBoundary) EdgeRows(plan, actions.onEdgeLength)
            PlotShape.NONE -> Unit
        }
        if (plot.hasBoundary) Facts(plan)
        if (canImport) {
            Button(
                onClick = actions.onImportBoundary,
                modifier = Modifier.fillMaxWidth(),
                size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.row(),
            ) {
                Text(text = stringResource(R.string.import_boundary), maxLines = 1)
            }
        }
        LocationRows(plan, zoneOffsetSeconds, actions.onLocation)
        NorthRows(plan, actions.onNorth)
    }
}

@Composable
private fun LocationRows(plan: Plan, zoneOffsetSeconds: Int, onLocation: (GeoPoint?) -> Unit) {
    val location = plan.plot.location
    Text(text = stringResource(R.string.location), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, fontWeight = FontWeight.Bold)
    LocationFields(location, UiConfig.BUTTON_DP, onLocation = { onLocation(it) }, onClear = { onLocation(null) })
    if (location != null && SunClock.zoneDiffers(location.lon, zoneOffsetSeconds)) Fact(stringResource(R.string.tz_note))
}

/** The bearing of the map's top (FR-26). Any number will do: the reducer normalizes it. */
@Composable
private fun NorthRows(plan: Plan, onNorth: (Double?) -> Unit) {
    val north = plan.plot.northBearingDeg
    var text by remember(north) { mutableStateOf(North.text(north).orEmpty()) }
    val dismiss = rememberDismissKeyboard()
    Row(
        horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP),
        verticalAlignment = Alignment.Bottom,
    ) {
        SizeField(R.string.north_field, text, Modifier.weight(1f), dismiss) { text = it }
        Button(
            onClick = {
                dismiss()
                text.trim().replace(',', '.').toDoubleOrNull()?.let(onNorth)
            },
            size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.primary(),
        ) {
            Text(text = stringResource(R.string.apply))
        }
        if (north != null) {
            Button(
                onClick = {
                    dismiss()
                    onNorth(null)
                },
                size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.row(),
            ) {
                Text(text = stringResource(R.string.clear))
            }
        }
    }
    Fact(stringResource(R.string.north_caption))
}

/** None clears the boundary after a second tap (UI-06), and Custom needs a boundary to show. */
@Composable
private fun ShapeChoice(shape: PlotShape, hasBoundary: Boolean, onShape: (PlotShape) -> Unit, onClear: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(EditorConfig.CONFIRM_ARM_MS)
            armed = false
        }
    }
    val none = stringResource(if (armed) R.string.tap_again_none else R.string.shape_none)
    Segments(
        options =
            listOf(
                PlotShape.NONE to none,
                PlotShape.RECT to stringResource(R.string.shape_rect),
                PlotShape.POLYGON to stringResource(R.string.shape_custom),
            ),
        selected = shape,
        onSelect = { next ->
            when {
                next != PlotShape.NONE -> {
                    armed = false
                    if (next == PlotShape.RECT || hasBoundary) onShape(next)
                }
                !hasBoundary -> onShape(PlotShape.NONE)
                armed -> {
                    armed = false
                    onClear()
                }
                else -> armed = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Width and Depth with Apply (FR-25): a size outside 1–1,000 m is refused, with the range as the hint. */
@Composable
private fun RectangleFields(plan: Plan, onRect: (Double, Double) -> Unit) {
    val units = plan.units
    val size = SiteFrame.size(plan.plot)
    var width by remember(size.width, units) { mutableStateOf(startText(size.width, units)) }
    var depth by remember(size.depth, units) { mutableStateOf(startText(size.depth, units)) }
    var refused by remember { mutableStateOf(false) }
    val dismiss = rememberDismissKeyboard()
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
        SizeField(R.string.width, width, Modifier.weight(1f), dismiss) {
            width = it
            refused = false
        }
        SizeField(R.string.depth, depth, Modifier.weight(1f), dismiss) {
            depth = it
            refused = false
        }
    }
    if (refused) {
        Text(
            text = stringResource(R.string.range_hint, Units.length(PlotConfig.MIN_SIDE_M, units), Units.length(PlotConfig.MAX_SIDE_M, units)),
            color = PicoTheme.colorScheme.labelSecondary,
            style = GaiaType.caption,
        )
    }
    Button(
        onClick = {
            dismiss()
            val w = Units.parseLength(width, units)
            val d = Units.parseLength(depth, units)
            if (w == null || d == null || !inRange(w) || !inRange(d)) refused = true else onRect(w, d)
        },
        modifier = Modifier.fillMaxWidth(),
        size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.primary(),
    ) {
        Text(text = stringResource(R.string.apply))
    }
}

private fun startText(meters: Double, units: UnitSystem): String = if (meters > 0.0) Units.lengthInput(meters, units) else ""

private fun inRange(meters: Double): Boolean = meters >= PlotConfig.MIN_SIDE_M && meters <= PlotConfig.MAX_SIDE_M

@Composable
private fun SizeField(label: Int, value: String, modifier: Modifier, onDone: () -> Unit, onValue: (String) -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(UiConfig.FIELD_LABEL_GAP)) {
        Text(text = stringResource(label), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        TextField(
            value = value,
            onValueChange = onValue,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
        )
    }
}

/** One row per side (UI-06): pinch it to type its measured length. */
@Composable
private fun EdgeRows(plan: Plan, onEdgeLength: (Int, Double) -> Unit) {
    var typing by remember { mutableStateOf<Int?>(null) }
    val vertices = plan.plot.vertices
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP)) {
        for (edge in vertices.indices) {
            val length = vertices.edgeLength(edge)
            ListItem(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(UiConfig.ROW_DP)
                        .clip(RoundedCornerShape(UiConfig.PANE_ROW_CORNER))
                        .spatialHoverEffect()
                        .clickable { typing = edge.takeIf { typing != it } },
                colors = ListItemDefaults.listItemColors(backgroundColor = VisualConfig.paneRowFill),
                headlineContent = {
                    Text(
                        text = stringResource(R.string.edge_with_length, edgeName(edge, vertices.size), Units.length(length, plan.units)),
                        color = PicoTheme.colorScheme.labelPrimary,
                        style = GaiaType.body,
                        fontWeight = FontWeight.Bold,
                    )
                },
            )
            if (typing == edge) {
                LengthField(length, plan.units, UiConfig.BUTTON_DP) {
                    onEdgeLength(edge, it)
                    typing = null
                }
            }
        }
    }
}

@Composable
private fun Facts(plan: Plan) {
    val polygon = Polygon(plan.plot.vertices)
    val size = SiteFrame.size(plan.plot)
    Column {
        Fact(stringResource(R.string.fact_area, Units.area(polygon.area(), plan.units)))
        Fact(stringResource(R.string.fact_perimeter, Units.length(polygon.perimeter(), plan.units)))
        Fact(stringResource(R.string.fact_bbox, Units.lengthBare(size.width, plan.units), Units.length(size.depth, plan.units)))
        Fact(stringResource(R.string.fact_source, sourceLabel(plan.plot.source)))
        plan.plot.importInfo?.let { Fact(stringResource(R.string.imported_from, it.fileName)) }
    }
}

@Composable
private fun Fact(text: String) {
    Text(text = text, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
}
