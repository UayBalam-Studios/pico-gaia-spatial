package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.design.TextField
import com.pico.spatial.ui.foundation.hover.spatialHoverEffect
import com.uaybalam.gaia.R
import com.uaybalam.gaia.config.UiConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.Catalog
import com.uaybalam.gaia.core.config.EditorConfig
import com.uaybalam.gaia.core.config.SaveConfig
import com.uaybalam.gaia.core.plan.Plan
import com.uaybalam.gaia.core.plan.PlanIndex
import com.uaybalam.gaia.core.plan.PlanIndexEntry
import com.uaybalam.gaia.ui.common.SwatchTile
import com.uaybalam.gaia.ui.theme.GaiaButtons
import com.uaybalam.gaia.ui.theme.GaiaType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

/** What the Plans pane's controls do. */
class PlansActions(
    val onBack: () -> Unit,
    val onRename: (String) -> Unit,
    val onNew: () -> Unit,
    val onDuplicate: () -> Unit,
    val onDelete: (String) -> Unit,
    val onOpen: (String) -> Unit,
)

/**
 * The Plans pane (UI-07 in Phase 3, mockup 19): the open plan's name, New, Duplicate and Delete, and the other plans. Snapshots,
 * export and import arrive with Phase 6, and until then a plan's tile is its first swatch.
 */
@Composable
fun PlansPane(plan: Plan, index: PlanIndex, catalog: Catalog?, actions: PlansActions, modifier: Modifier = Modifier) {
    val others = index.plans.filter { it.id != plan.id }.sortedByDescending { it.updatedAtMs }
    val room = index.plans.size < SaveConfig.MAX_PLANS
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(UiConfig.PANE_GAP),
    ) {
        PaneTitle(R.string.plans_title, actions.onBack)
        NameField(plan.name, actions.onRename)
        Row(horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
            RowButton(R.string.new_plan, room, actions.onNew, Modifier.weight(1f))
            RowButton(R.string.duplicate, room, actions.onDuplicate, Modifier.weight(1f))
            DeleteButton(onDelete = { actions.onDelete(plan.id) }, Modifier.weight(1f))
        }
        if (others.isNotEmpty()) {
            CapsLabel(R.string.other_plans_caps)
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
                others.forEach { PlanRow(it, catalog) { actions.onOpen(it.id) } }
            }
        }
    }
}

/** The system keyboard's Done renames (UI-07). An invalid name changes nothing, and the field shows the plan's name again. */
@Composable
private fun NameField(name: String, onRename: (String) -> Unit) {
    var text by remember(name) { mutableStateOf(name) }
    Column(verticalArrangement = Arrangement.spacedBy(UiConfig.FIELD_LABEL_GAP)) {
        Text(text = stringResource(R.string.plan_name_label), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        TextField(
            value = text,
            onValueChange = { text = it.take(SaveConfig.MAX_NAME_CHARS) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions =
                KeyboardActions(
                    onDone = {
                        onRename(text)
                        if (text.isBlank()) text = name
                    },
                ),
        )
    }
}

@Composable
private fun RowButton(text: Int, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.row(),
    ) {
        Text(text = stringResource(text), maxLines = 1)
    }
}

/** Two taps (SP-13): the first arms it for `CONFIRM_ARM_MS`, and the second deletes. */
@Composable
private fun DeleteButton(onDelete: () -> Unit, modifier: Modifier) {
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
                onDelete()
            } else {
                armed = true
            }
        },
        modifier = modifier,
        size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.dangerRow(),
    ) {
        Text(text = stringResource(if (armed) R.string.tap_again_delete else R.string.delete), maxLines = 1)
    }
}

/** A plan's row: pinch to open it (UI-07). */
@Composable
private fun PlanRow(entry: PlanIndexEntry, catalog: Catalog?, onOpen: () -> Unit) {
    val date = UPDATED.format(Instant.ofEpochMilli(entry.updatedAtMs).atZone(ZoneId.systemDefault()))
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.PLAN_ROW)
                .clip(RoundedCornerShape(UiConfig.PLAN_ROW_CORNER))
                .spatialHoverEffect()
                .clickable(onClick = onOpen)
                .background(VisualConfig.planRowFill)
                .padding(start = UiConfig.PLAN_ROW_PADDING_START, end = UiConfig.PLAN_ROW_PADDING_END),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.PLAN_ROW_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val first = entry.firstType?.let { catalog?.get(it) }
        if (first != null) {
            SwatchTile(first, UiConfig.PLAN_TILE, UiConfig.PLAN_TILE_CORNER, UiConfig.PLAN_SWATCH)
        } else {
            Box(Modifier.size(UiConfig.PLAN_TILE).clip(RoundedCornerShape(UiConfig.PLAN_TILE_CORNER)).background(VisualConfig.tile))
        }
        Column(Modifier.weight(1f)) {
            Text(text = entry.name, color = PicoTheme.colorScheme.labelPrimary, style = GaiaType.title, maxLines = 1)
            Text(
                text = pluralStringResource(R.plurals.plan_meta, entry.itemCount, date, entry.itemCount),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
                maxLines = 1,
            )
        }
    }
}

private val UPDATED = DateTimeFormatter.ofPattern("MMM d", Locale.US)
