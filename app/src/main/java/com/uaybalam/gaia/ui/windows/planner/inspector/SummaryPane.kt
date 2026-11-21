package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.ListItem
import com.pico.spatial.ui.design.ListItemDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.money.MoneyFormat
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanTotals
import com.uaybalam.gaia.core.plan.TypeTotal
import com.uaybalam.gaia.core.rules.RulesResult
import com.uaybalam.gaia.core.units.Units
import com.uaybalam.gaia.domain.OpenSource
import com.uaybalam.gaia.ui.common.sourceLabel
import com.uaybalam.gaia.ui.common.statusColor
import com.uaybalam.gaia.ui.common.warningText
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import com.uaybalam.gaia.ui.windows.planner.GardenCard
import kotlinx.coroutines.delay

/**
 * The Inspector's Summary pane (UI-04, mockups 14–16): the compact Garden card (UI-03), the plan's title and count, its site facts,
 * one row per type in catalog order, each opening to its items, and the warnings. [scrollToWarnings] brings the warnings into view
 * (UI-14), then [onWarningsShown] clears it so coming back to this pane doesn't scroll again.
 */
@Composable
fun SummaryPane(
    plan: Plan,
    totals: PlanTotals,
    catalog: Catalog?,
    rules: RulesResult,
    loading: Boolean,
    scrollToWarnings: Boolean,
    onWarningsShown: () -> Unit,
    onSelect: (String) -> Unit,
    onClearItems: () -> Unit,
    onGoToGarden: (OpenSource) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        GardenCard(plan.site, plan.units, onGoToGarden)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.summary_title),
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.headline,
                modifier = Modifier.weight(1f),
            )
            CountChip(pluralStringResource(R.plurals.items_count, totals.count, totals.count))
        }
        // Near the top, where it's easy to find (tester feedback); it shows whenever there are items or pins to clear.
        if (!loading && (plan.items.isNotEmpty() || plan.pins.isNotEmpty())) ClearItemsButton(onClearItems)
        FactTiles(plan)
        when {
            loading ->
                Text(text = stringResource(R.string.loading), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.body)
            totals.rows.isEmpty() ->
                Text(text = stringResource(R.string.empty_plan), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body)
            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP)) {
                    totals.rows.forEach { row -> TypeRow(row, plan, onSelect) }
                }
                if (catalog != null) Warnings(plan, catalog, rules, scrollToWarnings, onWarningsShown, onSelect)
            }
        }
    }
}

/** FR-20's list: pinching a row selects the item. Status always comes with text (UI-23). */
@Composable
private fun Warnings(
    plan: Plan,
    catalog: Catalog,
    rules: RulesResult,
    scrollToWarnings: Boolean,
    onWarningsShown: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val warned = plan.items.filter { rules.status(it.uid).isWarning }
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(scrollToWarnings) {
        if (scrollToWarnings) {
            requester.bringIntoView()
            onWarningsShown()
        }
    }
    Column(
        modifier = Modifier.bringIntoViewRequester(requester),
        verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP),
    ) {
        for (item in warned) {
            val status = rules.status(item.uid)
            val text = warningText(item.uid, status, plan, catalog) ?: continue
            ListItem(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(UiConfig.ROW_DP)
                        .clip(RoundedCornerShape(UiConfig.PANE_ROW_CORNER))
                        .spatialHoverEffect()
                        .clickable { onSelect(item.uid) },
                colors = ListItemDefaults.listItemColors(backgroundColor = VisualConfig.paneRowFill),
                leadingContent = { Box(Modifier.size(UiConfig.WARNING_DOT).clip(CircleShape).background(statusColor(status))) },
                headlineContent = { Text(text = text, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, maxLines = 2) },
            )
        }
    }
}

@Composable
private fun CountChip(text: String) {
    Text(
        text = text,
        color = PicoTheme.colorScheme.labelPrimary,
        style = GaiaType.body,
        fontWeight = FontWeight.Bold,
        modifier =
            Modifier.clip(RoundedCornerShape(UiConfig.COUNT_CHIP_CORNER))
                .background(VisualConfig.countChipFill)
                .padding(horizontal = UiConfig.COUNT_CHIP_PADDING_H, vertical = UiConfig.COUNT_CHIP_PADDING_V),
    )
}

@Composable
private fun FactTiles(plan: Plan) {
    val markers = plan.site.markers
    Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
        FactTile(R.string.fact_boundary, boundaryFact(plan), Modifier.weight(1f))
        FactTile(
            R.string.fact_markers,
            if (markers.isEmpty()) stringResource(R.string.markers_not_set) else markers.joinToString(" · ") { it.label },
            Modifier.weight(1f),
        )
        FactTile(R.string.fact_pins, plan.pins.size.toString(), Modifier.weight(1f))
    }
}

@Composable
private fun boundaryFact(plan: Plan): String =
    if (plan.plot.hasBoundary) {
        stringResource(R.string.boundary_fact, sourceLabel(plan.plot.source), Units.area(Polygon(plan.plot.vertices).area(), plan.units))
    } else {
        stringResource(R.string.no_boundary)
    }

@Composable
private fun FactTile(label: Int, value: String, modifier: Modifier) {
    Column(
        modifier =
            modifier.height(UiConfig.TILE_HEIGHT)
                .clip(RoundedCornerShape(UiConfig.TILE_CORNER))
                .background(VisualConfig.cardFill)
                .padding(horizontal = UiConfig.TILE_PADDING_H, vertical = UiConfig.TILE_PADDING_V),
    ) {
        Text(text = stringResource(label), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.label, maxLines = 1)
        Text(text = value, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, fontWeight = FontWeight.ExtraBold, maxLines = 2)
    }
}

/** A type's row, which opens to its items in placement order; pinching one selects it (UI-04). */
@Composable
private fun TypeRow(row: TypeTotal, plan: Plan, onSelect: (String) -> Unit) {
    var open by remember(row.type.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(UiConfig.PANE_ROW_CORNER)
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.ROW_GAP)) {
        ListItem(
            modifier =
                Modifier.fillMaxWidth()
                    .height(UiConfig.ROW_DP)
                    .clip(shape)
                    .spatialHoverEffect()
                    .clickable { open = !open },
            colors = ListItemDefaults.listItemColors(backgroundColor = VisualConfig.paneRowFill),
            leadingContent = { SwatchDot(row.type.swatch) },
            headlineContent = {
                Text(text = row.type.name, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.body, fontWeight = FontWeight.Bold, maxLines = 1)
            },
            trailingContent = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(UiConfig.HEADER_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CountPill(row.count)
                    Text(
                        text = MoneyFormat.format(row.subtotal, plan.region),
                        color = PicoTheme.colorScheme.labelSecondary,
                        style = GaiaType.body,
                        textAlign = TextAlign.End,
                        modifier = Modifier.width(UiConfig.SUBTOTAL_WIDTH),
                        maxLines = 1,
                    )
                }
            },
        )
        if (open) {
            row.uids.forEachIndexed { index, uid ->
                ListItem(
                    modifier =
                        Modifier.fillMaxWidth()
                            .height(UiConfig.ROW_DP)
                            .padding(start = UiConfig.ITEM_ROW_INDENT)
                            .clip(shape)
                            .spatialHoverEffect()
                            .clickable { onSelect(uid) },
                    colors = ListItemDefaults.listItemColors(backgroundColor = VisualConfig.paneRowFill),
                    headlineContent = {
                        Text(
                            text = stringResource(R.string.item_row, row.type.name, index + 1),
                            color = PicoTheme.colorScheme.labelPrimary,
                            style = GaiaType.body,
                            maxLines = 1,
                        )
                    },
                )
            }
        }
    }
}

/** A 16 dp swatch dot in a thin white ring, as two circles: app-authored borders fail the design-style verifier (R10). */
@Composable
private fun SwatchDot(hex: String) {
    Box(
        Modifier.size(UiConfig.SWATCH_DOT).clip(CircleShape).background(VisualConfig.swatchRing),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(UiConfig.SWATCH_DOT_INNER).clip(CircleShape).background(VisualConfig.swatch(hex)))
    }
}

@Composable
private fun CountPill(count: Int) {
    Box(
        Modifier.width(UiConfig.COUNT_PILL_W)
            .height(UiConfig.COUNT_PILL_H)
            .clip(RoundedCornerShape(UiConfig.COUNT_PILL_H))
            .background(VisualConfig.countPillFill),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = count.toString(), color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.caption, fontWeight = FontWeight.ExtraBold)
    }
}

/** Clear all items and pins, in red. Two taps (SP-13): the first arms it for `CONFIRM_ARM_MS`, and the second clears. */
@Composable
private fun ClearItemsButton(onClear: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) {
        if (armed) {
            delay(EditorConfig.CONFIRM_ARM_MS)
            armed = false
        }
    }
    Button(
        onClick = {
            if (armed) {
                armed = false
                onClear()
            } else {
                armed = true
            }
        },
        modifier = Modifier.fillMaxWidth(),
        size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.danger(),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_gaia_delete),
            contentDescription = null,
            modifier = Modifier.size(UiConfig.BUTTON_ICON),
        )
        Spacer(Modifier.width(UiConfig.BUTTON_ICON_GAP))
        Text(text = stringResource(if (armed) R.string.tap_again_clear else R.string.clear_items), fontWeight = FontWeight.Bold)
    }
}
