package com.uaybalam.gaia.domain

import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.core.ids.Clock
import com.uaybalam.gaia.core.importing.BoundaryParser
import com.uaybalam.gaia.core.importing.ImportError
import com.uaybalam.gaia.core.importing.ImportResult
import com.uaybalam.gaia.core.plan.ImportInfo
import com.uaybalam.gaia.core.plan.PlanAction
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.files.PickResult
import com.uaybalam.gaia.log.GaiaLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A parsed boundary waiting in the main area (FR-37's preview): the file's name for the card, never for EVT lines. */
class BoundaryPreview(val fileName: String, val result: ImportResult.Ok)

/**
 * Plot pane → Import boundary (FR-37): the picker, parsing off Main, the preview in the main area (a cyan ribbon on the 3D soil or
 * a cyan outline on the map, with the facts, "Use this boundary" and Cancel), and applying it as one undo step with the file's
 * location and north 0 (`ReplaceBoundary`). The preview is held here rather than as an editor mode, so the main area keeps
 * working under it. File names never reach EVT lines (PRIV-02). Main thread.
 */
class BoundaryImport(
    private val picker: () -> DocumentPicker?,
    private val plans: PlanSession,
    private val coordinator: SessionCoordinator,
    private val clock: Clock,
    private val scope: CoroutineScope,
) {
    private val _preview = MutableStateFlow<BoundaryPreview?>(null)
    private val _failed = MutableStateFlow<ImportError?>(null)
    private var busy = false

    val preview: StateFlow<BoundaryPreview?> = _preview.asStateFlow()

    /** Why the last import failed, until the window has said so (F13). */
    val failed: StateFlow<ImportError?> = _failed.asStateFlow()

    fun available(): Boolean = picker() != null

    /** Import boundary: the picker, then the preview or a failure. */
    fun start() {
        val source = picker() ?: return
        if (busy) return
        busy = true
        GaiaLog.evt("boundary_import_started")
        scope.launch {
            try {
                when (val picked = source.pick(ImportConfig.BOUNDARY_MIME_TYPES)) {
                    is PickResult.Picked -> parse(picked.file.name, picked.file.bytes)
                    PickResult.Cancelled -> GaiaLog.evt("boundary_import_cancelled")
                    is PickResult.Failed -> fail(ImportError.UNREADABLE)
                }
            } finally {
                busy = false
            }
        }
    }

    private suspend fun parse(fileName: String, bytes: ByteArray) {
        val started = clock.elapsedMs()
        val current = plans.state.value.plan.plot.vertices
        when (val result = withContext(Dispatchers.Default) { BoundaryParser.parse(bytes, fileName, current) }) {
            is ImportResult.Ok -> {
                GaiaLog.evt(
                    "boundary_parsed",
                    "format" to result.format.evt,
                    "points" to result.points,
                    "area" to result.areaM2,
                    "ms" to clock.elapsedMs() - started,
                )
                _preview.value = BoundaryPreview(fileName, result)
            }
            is ImportResult.Failed -> fail(result.error)
        }
    }

    /** "Use this boundary": the boundary, its location and north 0 as one undo step (FR-37). */
    fun apply() {
        val shown = _preview.value ?: return
        val result = shown.result
        val action = PlanAction.ReplaceBoundary(result.vertices, ImportInfo(result.format.evt, shown.fileName, result.points), result.origin)
        val applied = coordinator.applyPlot(action)
        _preview.value = null
        if (applied.rejection == null) {
            GaiaLog.evt("boundary_applied", "format" to result.format.evt, "points" to result.points, "area" to result.areaM2)
        }
    }

    fun cancel() {
        if (_preview.value == null) return
        _preview.value = null
        GaiaLog.evt("boundary_import_cancelled")
    }

    fun onFailureShown() {
        _failed.value = null
    }

    private fun fail(error: ImportError) {
        GaiaLog.evt("boundary_import_failed", "reason" to error.name)
        _failed.value = error
    }
}
