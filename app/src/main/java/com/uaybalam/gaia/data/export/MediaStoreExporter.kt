package com.uaybalam.gaia.data.export

import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * `EXPORT_MODE` MEDIASTORE (FR-36): PNGs into `Pictures/Gaia/` and JSON into `Documents/Gaia/`. An app can add its own
 * files to these collections without a permission. The file stays pending until its bytes are written.
 */
class MediaStoreExporter(private val context: Context) : Exporter {
    override val mode = "mediastore"

    override suspend fun write(kind: ExportKind, fileName: String, bytes: ByteArray): ExportResult =
        withContext(Dispatchers.IO) {
            val resolver = context.contentResolver
            val values =
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, kind.mime)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, folderFor(kind))
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            val uri =
                try {
                    resolver.insert(collectionFor(kind), values)
                } catch (e: IllegalArgumentException) {
                    return@withContext ExportResult.Failed("insert_refused")
                } catch (e: SecurityException) {
                    return@withContext ExportResult.Failed("insert_refused")
                } ?: return@withContext ExportResult.Failed("insert_failed")
            try {
                val stream = resolver.openOutputStream(uri) ?: throw IOException("no stream")
                stream.use { it.write(bytes) }
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
                ExportResult.Done(uri.toString(), folderFor(kind), bytes.size)
            } catch (e: IOException) {
                resolver.delete(uri, null, null)
                ExportResult.Failed("write_failed")
            } catch (e: SecurityException) {
                resolver.delete(uri, null, null)
                ExportResult.Failed("write_refused")
            }
        }

    private fun collectionFor(kind: ExportKind) =
        when (kind) {
            ExportKind.PNG -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            ExportKind.JSON -> MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }

    private fun folderFor(kind: ExportKind) =
        when (kind) {
            ExportKind.PNG -> "${Environment.DIRECTORY_PICTURES}/$FOLDER"
            ExportKind.JSON -> "${Environment.DIRECTORY_DOCUMENTS}/$FOLDER"
        }

    private companion object {
        const val FOLDER = "Gaia"
    }
}
