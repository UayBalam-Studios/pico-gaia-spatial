package com.uaybalam.gaia.data.files

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.uaybalam.gaia.platform.ActivityTracker
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The system picker (FR-37): `ACTION_OPEN_DOCUMENT` with the any-type filter and the extra MIME types, read through the
 * content resolver on IO. The SDK ships `activity-compose` only at runtime, so this registers on the current activity's
 * `ActivityResultRegistry` (androidx.activity, which appcompat brings) instead of a Compose launcher.
 */
class SystemDocumentPicker(
    private val context: Context,
    private val activities: ActivityTracker,
    private val maxBytes: Int,
) : DocumentPicker {
    private var waiting = false

    override suspend fun pick(mimeTypes: List<String>): PickResult {
        val activity = activities.activity() as? ComponentActivity ?: return PickResult.Failed(NO_ACTIVITY)
        if (waiting) return PickResult.Failed(BUSY)
        waiting = true
        val picked = CompletableDeferred<Uri?>()
        val launcher = activity.activityResultRegistry.register(KEY, ActivityResultContracts.OpenDocument()) { picked.complete(it) }
        val uri =
            try {
                launcher.launch(mimeTypes.toTypedArray())
                picked.await()
            } catch (e: ActivityNotFoundException) {
                return PickResult.Failed(NO_PICKER)
            } finally {
                launcher.unregister()
                waiting = false
            }
        uri ?: return PickResult.Cancelled
        return withContext(Dispatchers.IO) { read(uri) }
    }

    private fun read(uri: Uri): PickResult {
        val resolver = context.contentResolver
        return try {
            var name = uri.lastPathSegment ?: DEFAULT_NAME
            var size = UNKNOWN_SIZE
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    if (!cursor.isNull(0)) name = cursor.getString(0)
                    if (!cursor.isNull(1)) size = cursor.getLong(1)
                }
            }
            if (size > maxBytes) return PickResult.Failed(DocumentPicker.TOO_LARGE)
            val stream = resolver.openInputStream(uri) ?: return PickResult.Failed(DocumentPicker.UNREADABLE)
            val bytes = stream.use { readCapped(it) } ?: return PickResult.Failed(DocumentPicker.TOO_LARGE)
            PickResult.Picked(PickedFile(name, resolver.getType(uri), bytes))
        } catch (e: IOException) {
            PickResult.Failed(DocumentPicker.UNREADABLE)
        } catch (e: SecurityException) {
            PickResult.Failed(DocumentPicker.UNREADABLE)
        }
    }

    /** Null when the stream holds more than [maxBytes]. */
    private fun readCapped(stream: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > maxBytes) return null
        }
        return out.toByteArray()
    }

    private companion object {
        const val KEY = "gaia_open_document"
        const val NO_ACTIVITY = "no_activity"
        const val NO_PICKER = "no_picker"
        const val BUSY = "busy"
        const val DEFAULT_NAME = "file"
        const val UNKNOWN_SIZE = -1L
        const val BUFFER_BYTES = 64 * 1024
    }
}
