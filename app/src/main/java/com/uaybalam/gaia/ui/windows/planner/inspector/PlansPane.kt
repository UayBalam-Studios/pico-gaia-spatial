package com.uaybalam.gaia.ui.windows.planner.inspector

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.ButtonDefaults
import com.pico.spatial.ui.design.Icon
import com.pico.spatial.ui.design.IconButton
import com.pico.spatial.ui.design.IconButtonDefaults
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
import com.uaybalam.gaia.core.plan.Snapshot
import com.uaybalam.gaia.ui.common.SwatchTile
import com.uaybalam.gaia.ui.common.rememberDismissKeyboard
import com.uaybalam.gaia.ui.stage.garden.dock.GaiaSwitch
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
    val onSaveSnapshot: () -> Unit,
    val onRestoreSnapshot: (String) -> Unit,
    val onDeleteSnapshot: (String) -> Unit,
    val onExport: () -> Unit,
    val onIncludeLocation: (Boolean) -> Unit,
    val onImportPlan: () -> Unit,
)

/** The Plans pane's export and import row (FR-36): each button shows only where it can work. */
class PlanFilesState(val canExport: Boolean, val canImport: Boolean, val includeLocation: Boolean, val exporting: Boolean)

/**
 * The Plans pane (UI-07, mockup 19): the open plan's name; New, Duplicate and Delete; Save snapshot and the plan's snapshots, each
 * with Restore and delete (two taps each, SP-13); Export, Import plan and "Include location"; and the other plans. A snapshot still
 * named for its time shows only its count under the name, as the mockup's second row does.
 */
@Composable
fun PlansPane(
    plan: Plan,
    index: PlanIndex,
    catalog: Catalog?,
    thumbs: Map<String, ImageBitmap>,
    snapshots: List<Snapshot>,
    hasDefaultName: (Snapshot) -> Boolean,
    files: PlanFilesState,
    actions: PlansActions,
    modifier: Modifier = Modifier,
) {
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
        SaveSnapshotButton(enabled = snapshots.size < SaveConfig.MAX_SNAPSHOTS, actions.onSaveSnapshot)
        CapsLabel(R.string.snapshots_caps)
        if (snapshots.isEmpty()) {
            Text(text = stringResource(R.string.no_snapshots), color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
                snapshots.forEach { snapshot ->
                    key(snapshot.id) {
                        SnapshotRow(
                            snapshot = snapshot,
                            defaultName = hasDefaultName(snapshot),
                            onRestore = { actions.onRestoreSnapshot(snapshot.id) },
                            onDelete = { actions.onDeleteSnapshot(snapshot.id) },
                        )
                    }
                }
            }
        }
        if (files.canExport || files.canImport) {
            CapsLabel(R.string.export_import_caps)
            ExportImportRow(files, actions)
        }
        if (others.isNotEmpty()) {
            CapsLabel(R.string.other_plans_caps)
            Column(verticalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP)) {
                others.forEach { PlanRow(it, catalog, thumbs[it.id]) { actions.onOpen(it.id) } }
            }
        }
    }
}

/** The system keyboard's Done renames (UI-07). An invalid name changes nothing, and the field shows the plan's name again. */
@Composable
private fun NameField(name: String, onRename: (String) -> Unit) {
    var text by remember(name) { mutableStateOf(name) }
    val dismiss = rememberDismissKeyboard()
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
                        dismiss()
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

/** Export and Import plan, 56 dp, with "Include location" on the same row (UI-07). */
@Composable
private fun ExportImportRow(files: PlanFilesState, actions: PlansActions) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (files.canExport) {
            Button(
                onClick = actions.onExport,
                enabled = !files.exporting,
                size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.row(),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_gaia_export),
                        contentDescription = null,
                        modifier = Modifier.size(UiConfig.BUTTON_ICON),
                    )
                    Text(text = stringResource(R.string.export), maxLines = 1)
                }
            }
        }
        if (files.canImport) {
            Button(
                onClick = actions.onImportPlan,
                size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
                shape = GaiaButtons.pill,
                colors = GaiaButtons.row(),
            ) {
                Text(text = stringResource(R.string.import_plan), maxLines = 1)
            }
        }
        if (files.canExport) {
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.include_location),
                color = PicoTheme.colorScheme.labelSecondary,
                style = GaiaType.caption,
                maxLines = 1,
            )
            GaiaSwitch(checked = files.includeLocation, onCheckedChange = actions.onIncludeLocation)
        }
    }
}

@Composable
private fun SaveSnapshotButton(enabled: Boolean, onSave: () -> Unit) {
    Button(
        onClick = onSave,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        size = ButtonDefaults.buttonSize(height = UiConfig.BUTTON_DP),
        shape = GaiaButtons.pill,
        colors = GaiaButtons.primary(),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(UiConfig.BUTTON_ICON_GAP),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_snapshot),
                contentDescription = null,
                modifier = Modifier.size(UiConfig.BUTTON_ICON),
            )
            Text(text = stringResource(R.string.save_snapshot), maxLines = 1)
        }
    }
}

/** A snapshot's row (UI-07): its name and "Oct 24, 09:12 · 21 items", Restore and delete, each two taps (SP-13). */
@Composable
private fun SnapshotRow(snapshot: Snapshot, defaultName: Boolean, onRestore: () -> Unit, onDelete: () -> Unit) {
    val count = snapshot.itemCount
    val meta =
        if (defaultName) {
            pluralStringResource(R.plurals.items_count, count, count)
        } else {
            val time = SNAPSHOT_TIME.format(Instant.ofEpochMilli(snapshot.createdAtMs).atZone(ZoneId.systemDefault()))
            pluralStringResource(R.plurals.snapshot_meta, count, time, count)
        }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .height(UiConfig.SNAP_ROW)
                .clip(RoundedCornerShape(UiConfig.SNAP_ROW_CORNER))
                .background(VisualConfig.planRowFill)
                .padding(start = UiConfig.SNAP_ROW_PADDING_START, end = UiConfig.SNAP_ROW_PADDING_END),
        horizontalArrangement = Arrangement.spacedBy(UiConfig.TILE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = snapshot.name,
                color = PicoTheme.colorScheme.labelPrimary,
                style = GaiaType.body,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = meta, color = PicoTheme.colorScheme.labelSecondary, style = GaiaType.caption, maxLines = 1)
        }
        val restoreArmed = rememberArmed()
        Button(
            onClick = { if (restoreArmed.value) onRestore().also { restoreArmed.value = false } else restoreArmed.value = true },
            size = ButtonDefaults.buttonSize(height = UiConfig.SNAP_BUTTON),
            shape = GaiaButtons.pill,
            colors = GaiaButtons.row(),
        ) {
            Text(text = stringResource(if (restoreArmed.value) R.string.tap_again_restore else R.string.restore), maxLines = 1)
        }
        val deleteArmed = rememberArmed()
        IconButton(
            onClick = { if (deleteArmed.value) onDelete().also { deleteArmed.value = false } else deleteArmed.value = true },
            size = IconButtonDefaults.iconButtonSize(UiConfig.SNAP_BUTTON),
            colors = if (deleteArmed.value) GaiaButtons.dangerIcon() else GaiaButtons.roundIcon(),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_gaia_delete),
                contentDescription =
                    if (deleteArmed.value) stringResource(R.string.tap_again_delete) else stringResource(R.string.delete_snapshot_cd, snapshot.name),
                modifier = Modifier.size(UiConfig.BUTTON_ICON),
            )
        }
    }
}

/** A two-tap button's first tap, which lapses after `CONFIRM_ARM_MS` (SP-13). */
@Composable
private fun rememberArmed(): MutableState<Boolean> {
    val armed = remember { mutableStateOf(false) }
    LaunchedEffect(armed.value) {
        if (armed.value) {
            delay(EditorConfig.CONFIRM_ARM_MS)
            armed.value = false
        }
    }
    return armed
}

/** A plan's row: its thumbnail, or its first swatch until it has one; pinch to open it (UI-07, DATA-04). */
@Composable
private fun PlanRow(entry: PlanIndexEntry, catalog: Catalog?, thumb: ImageBitmap?, onOpen: () -> Unit) {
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
        if (thumb != null) {
            Image(
                bitmap = thumb,
                contentDescription = null,
                modifier = Modifier.size(UiConfig.PLAN_TILE).clip(RoundedCornerShape(UiConfig.PLAN_TILE_CORNER)),
            )
        } else if (first != null) {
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

private val SNAPSHOT_TIME = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.US)
