package com.uaybalam.gaia.debug

import com.uaybalam.gaia.data.export.ExportKind
import com.uaybalam.gaia.data.export.ExportResult
import com.uaybalam.gaia.data.export.Exporter
import com.uaybalam.gaia.log.GaiaLog

/**
 * DBG `exporter fake` (FR-36): writes nothing and reports what the JSON would carry, without its coordinates
 * (`export_captured`: whether `plot.location` is null and how many anchor ids aren't).
 */
class FakeExporter : Exporter {
    override val mode = "fake"

    override suspend fun write(kind: ExportKind, fileName: String, bytes: ByteArray): ExportResult {
        if (kind == ExportKind.JSON) {
            val text = bytes.decodeToString()
            GaiaLog.evt(
                "export_captured",
                "kind" to kind.evt,
                "bytes" to bytes.size,
                "location" to if (text.contains(NULL_LOCATION)) "null" else "set",
                "anchor_ids" to ANCHOR_ID.findAll(text).count(),
            )
        } else {
            GaiaLog.evt("export_captured", "kind" to kind.evt, "bytes" to bytes.size)
        }
        return ExportResult.Done("$SCHEME${kind.evt}", mode, bytes.size)
    }

    private companion object {
        const val NULL_LOCATION = "\"location\":null"
        const val SCHEME = "fake://"

        /** An anchor id that isn't null. */
        val ANCHOR_ID = Regex("\"anchorId\":\"")
    }
}
