package com.uaybalam.gaia.debug.probes

import android.content.Context
import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import android.view.KeyEvent
import androidx.compose.ui.graphics.toArgb
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.data.export.AppExternalExporter
import com.uaybalam.gaia.data.export.ExportKind
import com.uaybalam.gaia.data.export.ExportResult
import com.uaybalam.gaia.data.export.Exporter
import com.uaybalam.gaia.data.export.MediaStoreExporter
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.files.PickResult
import com.uaybalam.gaia.data.links.LinkOpener
import com.uaybalam.gaia.data.permissions.PermissionGate
import com.uaybalam.gaia.domain.GardenSession
import com.uaybalam.gaia.log.GaiaLog
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The platform probes (FR-41). Phase 1 (task 11): what happens to the Stage when the browser opens from it
 * (→ `BUY_FROM_STAGE`), and which runtime permissions the garden needs. Phase 6 (task 1): the system picker
 * (→ `PICKER_AVAILABLE`), where exports can be written (→ `EXPORT_MODE`) and which keys reach PlannerWindow
 * (→ `KEY_EVENTS`). Main thread.
 */
class PlatformProbes(
    private val session: GardenSession,
    private val links: LinkOpener,
    private val permissions: PermissionGate,
    private val context: () -> Context,
    private val files: Context,
    private val picker: DocumentPicker,
    private val scope: CoroutineScope,
) {
    /** While on, every key that goes down in PlannerWindow logs `probe_key`. Off by default: typed text stays out of the log. */
    var keysOn = false

    /** With the Stage closed, this is task 11's check from PlannerWindow: only `probe_browser_open` applies. */
    fun runBrowserFromStage() {
        val stageOpen = session.state.value.stageOpen
        val result = links.open(context(), BROWSER_URL)
        GaiaLog.evt("probe_browser_open", "ok" to result.ok, "handler" to result.handler, "reason" to result.reason)
        if (!stageOpen) return
        if (!result.ok) {
            GaiaLog.evt("probe_browser_stage", "outcome" to if (result.reason == NO_HANDLER) NO_HANDLER else "blocked")
            return
        }
        scope.launch {
            delay(SETTLE_MS)
            GaiaLog.evt("probe_browser_stage", "outcome" to if (session.state.value.stageOpen) "coexists" else "stage_closed")
        }
    }

    fun runPermissions() {
        permissions.gardenPermissions().forEach {
            GaiaLog.evt("probe_permission", "name" to it.name, "required" to it.required, "granted" to it.granted)
        }
    }

    /** `probe_picker ok mime bytes reason`, once a file comes back or the picker closes. Never the file's name. */
    fun runPicker() {
        GaiaLog.evt("probe_picker_open", "mime_types" to ImportConfig.BOUNDARY_MIME_TYPES.size)
        scope.launch {
            when (val result = picker.pick(ImportConfig.BOUNDARY_MIME_TYPES)) {
                is PickResult.Picked -> GaiaLog.evt("probe_picker", "ok" to true, "mime" to result.file.mime, "bytes" to result.file.bytes.size)
                PickResult.Cancelled -> GaiaLog.evt("probe_picker", "ok" to false, "reason" to "cancelled")
                is PickResult.Failed -> GaiaLog.evt("probe_picker", "ok" to false, "reason" to result.reason)
            }
        }
    }

    /** `probe_export mode ok uri reason`: MediaStore first, then the app's external files if it fails. */
    fun runExport() {
        scope.launch {
            val png = withContext(Dispatchers.Default) { probePng() }
            val json = PROBE_JSON.toByteArray(Charsets.UTF_8)
            if (writeBoth(MediaStoreExporter(files), png, json)) return@launch
            writeBoth(AppExternalExporter(files), png, json)
        }
    }

    fun onKey(code: Int, ctrl: Boolean, shift: Boolean) {
        if (!keysOn) return
        GaiaLog.evt("probe_key", "code" to code, "key" to KeyEvent.keyCodeToString(code), "ctrl" to ctrl, "shift" to shift)
    }

    private suspend fun writeBoth(exporter: Exporter, png: ByteArray, json: ByteArray): Boolean {
        val image = exporter.write(ExportKind.PNG, PROBE_PNG_NAME, png)
        val text = exporter.write(ExportKind.JSON, PROBE_JSON_NAME, json)
        val ok = image is ExportResult.Done && text is ExportResult.Done
        GaiaLog.evt(
            "probe_export",
            "mode" to exporter.mode,
            "ok" to ok,
            "uri" to (image as? ExportResult.Done)?.uri,
            "json_uri" to (text as? ExportResult.Done)?.uri,
            "reason" to ((image as? ExportResult.Failed) ?: (text as? ExportResult.Failed))?.reason,
        )
        return ok
    }

    private fun probePng(): ByteArray {
        val bitmap = createBitmap(PROBE_PX, PROBE_PX)
        bitmap.eraseColor(VisualConfig.appMark.toArgb())
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    private companion object {
        const val BROWSER_URL = "https://www.amazon.com.mx/s?k=planta+de+tomate"
        const val NO_HANDLER = "no_handler"
        const val SETTLE_MS = 3000L
        const val PROBE_PNG_NAME = "probe.png"
        const val PROBE_JSON_NAME = "probe.json"
        const val PROBE_JSON = "{\"probe\":\"gaia\",\n\"ok\":true}\n"
        const val PROBE_PX = 64
        const val PNG_QUALITY = 100
    }
}
