package com.uaybalam.gaia.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.design.PicoTheme
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.garden.Clearance
import com.uaybalam.gaia.core.garden.ClearanceTarget
import com.uaybalam.gaia.core.geom.Polygon
import com.uaybalam.gaia.core.money.Region
import com.uaybalam.gaia.core.plan.Corners
import com.uaybalam.gaia.core.plan.PinKind
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.Plot
import com.uaybalam.gaia.core.plan.PlotSource
import com.uaybalam.gaia.core.plan.SiteFrame
import com.uaybalam.gaia.core.rules.ItemStatus
import com.uaybalam.gaia.core.units.UnitSystem
import com.uaybalam.gaia.core.units.Units

/** A side's name: "A → B" (D-54). */
@Composable
fun edgeName(edge: Int, corners: Int): String =
    stringResource(R.string.edge_pair, Corners.letter(edge), Corners.letter((edge + 1) % corners))

/** A region's storefront by name: "Amazon México" (FR-38). */
@Composable
fun storeName(region: Region): String =
    when (region) {
        Region.MX -> stringResource(R.string.store_name_mx)
        Region.US -> stringResource(R.string.store_name_us)
        Region.UK -> stringResource(R.string.store_name_uk)
    }

/** A pin kind's name, which a new pin is called until it's renamed (FR-23). */
fun pinLabel(kind: PinKind): Int =
    when (kind) {
        PinKind.WATER -> R.string.pin_water
        PinKind.POWER -> R.string.pin_power
        PinKind.TREE -> R.string.pin_tree
        PinKind.UTILITY -> R.string.pin_utility
        PinKind.GATE -> R.string.pin_gate
        PinKind.OTHER -> R.string.pin_other
    }

/** How a boundary came to be (D-15). */
@Composable
fun sourceLabel(source: PlotSource): String =
    when (source) {
        PlotSource.TYPED -> stringResource(R.string.source_typed)
        PlotSource.EDITED -> stringResource(R.string.source_edited)
        PlotSource.IMPORTED -> stringResource(R.string.source_imported)
        PlotSource.WALKED -> stringResource(R.string.source_walked)
        PlotSource.NONE -> ""
    }

/** The plot chip (UI-02): "15.65 × 21.70 m · 340 m² · Walked", in the site frame (FR-42), or "No boundary yet". */
@Composable
fun plotChipText(plot: Plot, units: UnitSystem): String {
    if (!plot.hasBoundary) return stringResource(R.string.no_boundary)
    val size = SiteFrame.size(plot)
    return stringResource(
        R.string.plot_chip,
        Units.lengthBare(size.width, units),
        Units.length(size.depth, units),
        Units.area(Polygon(plot.vertices).area(), units),
        sourceLabel(plot.source),
    )
}

/** An item's name in a clearance line: numbered in placement order when the plan has more than one of its type (FR-22). */
@Composable
private fun numberedName(uid: String, plan: Plan, catalog: Catalog): String {
    val item = plan.item(uid) ?: return ""
    val name = catalog[item.typeId]?.name.orEmpty()
    val sameType = plan.items.filter { it.typeId == item.typeId }
    return if (sameType.size > 1) stringResource(R.string.item_row, name, sameType.indexOfFirst { it.uid == uid } + 1) else name
}

private fun plainName(uid: String, plan: Plan, catalog: Catalog): String =
    plan.item(uid)?.let { catalog[it.typeId]?.name }.orEmpty()

/** The status line (UI-05, UI-17): the warning, or which container a plant is in. Null for a plain OK. */
@Composable
fun statusText(status: ItemStatus, plan: Plan, catalog: Catalog): String? =
    when (status) {
        ItemStatus.Ok -> null
        ItemStatus.Outside -> stringResource(R.string.status_outside)
        is ItemStatus.InContainer -> stringResource(R.string.status_in_container, plainName(status.containerUid, plan, catalog))
        is ItemStatus.TooClose -> stringResource(R.string.status_too_close, plainName(status.otherUid, plan, catalog))
        is ItemStatus.Overlap -> stringResource(R.string.status_overlap, plainName(status.otherUid, plan, catalog))
    }

/** Statuses always come with text (UI-23); the color only adds to it. */
@Composable
fun statusColor(status: ItemStatus): Color =
    when {
        status == ItemStatus.Outside -> VisualConfig.invalid
        status.isWarning -> VisualConfig.staleDot
        else -> PicoTheme.colorScheme.labelSecondary
    }

/** A warning in the Summary pane's list (FR-20), or null without one. */
@Composable
fun warningText(uid: String, status: ItemStatus, plan: Plan, catalog: Catalog): String? {
    val name = plainName(uid, plan, catalog)
    return when (status) {
        ItemStatus.Outside -> stringResource(R.string.warning_outside, name)
        is ItemStatus.TooClose -> stringResource(R.string.warning_too_close, name, plainName(status.otherUid, plan, catalog))
        is ItemStatus.Overlap -> stringResource(R.string.warning_overlap, name, plainName(status.otherUid, plan, catalog))
        else -> null
    }
}

/** A clearance line in the Item card and pane (FR-22): "0.85 m to the boundary (A → B)", "1.20 m to Chicken coop". */
@Composable
fun clearanceText(line: Clearance, plan: Plan, catalog: Catalog): String {
    val length = Units.length(line.distance, plan.units)
    return when (val target = line.target) {
        is ClearanceTarget.Edge -> {
            val edge = edgeName(target.index, plan.plot.vertices.size)
            if (line.overlaps) stringResource(R.string.clear_overlaps_boundary, edge) else stringResource(R.string.clear_to_boundary, length, edge)
        }
        is ClearanceTarget.Item -> {
            val name = numberedName(target.uid, plan, catalog)
            if (line.overlaps) stringResource(R.string.status_overlap, name) else stringResource(R.string.clear_to_item, length, name)
        }
    }
}
