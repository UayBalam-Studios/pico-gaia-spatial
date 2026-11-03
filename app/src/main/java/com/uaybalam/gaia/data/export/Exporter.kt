package com.uaybalam.gaia.data.export

/** What an export writes (FR-36). */
enum class ExportKind(val evt: String, val mime: String, val extension: String) {
    PNG("png", "image/png", "png"),
    JSON("json", "application/json", "json"),
}

sealed interface ExportResult {
    /**
     * [uri] is the content URI, or the folder's file URI, never the file's name (PRIV-02); [folder] is where the user finds it,
     * for "Saved to …"; [bytes] is the size written.
     */
    data class Done(val uri: String, val folder: String, val bytes: Int) : ExportResult

    data class Failed(val reason: String) : ExportResult
}

/** Writes an export file where `EXPORT_MODE` says (FR-36). Implementations do their I/O off Main. */
interface Exporter {
    /** The EVT name of where this writes: mediastore, app_external or fake. */
    val mode: String

    suspend fun write(kind: ExportKind, fileName: String, bytes: ByteArray): ExportResult
}
