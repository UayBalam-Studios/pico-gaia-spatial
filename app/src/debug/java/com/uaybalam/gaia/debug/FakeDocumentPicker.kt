package com.uaybalam.gaia.debug

import android.content.Context
import com.uaybalam.gaia.core.config.ImportConfig
import com.uaybalam.gaia.data.files.DocumentPicker
import com.uaybalam.gaia.data.files.PickResult
import com.uaybalam.gaia.data.files.PickedFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * DBG `picker fake` (FR-36, FR-37): "picks" `getExternalFilesDir("debug")/<path>`, the path DBG `import_file` or
 * `import_plan_file` set just before. With no path waiting, it's a cancel.
 */
class FakeDocumentPicker(private val context: Context) : DocumentPicker {
    var next: String? = null

    override suspend fun pick(mimeTypes: List<String>): PickResult {
        val path = next ?: return PickResult.Cancelled
        next = null
        return withContext(Dispatchers.IO) {
            val folder = context.getExternalFilesDir(FOLDER) ?: return@withContext PickResult.Failed(DocumentPicker.UNREADABLE)
            val file = File(folder, path)
            when {
                !file.isFile -> PickResult.Failed(DocumentPicker.UNREADABLE)
                file.length() > ImportConfig.MAX_BYTES -> PickResult.Failed(DocumentPicker.TOO_LARGE)
                else ->
                    try {
                        PickResult.Picked(PickedFile(file.name, null, file.readBytes()))
                    } catch (e: IOException) {
                        PickResult.Failed(DocumentPicker.UNREADABLE)
                    }
            }
        }
    }

    private companion object {
        const val FOLDER = "debug"
    }
}
