package com.uaybalam.gaia.core.sheet

import com.uaybalam.gaia.core.config.ExportConfig
import java.util.Locale

/** Export file names (FR-36): `gaia-<slug>-<yyyyMMdd-HHmm>.png|.json`. */
object Slug {
    /** The name lowercased, runs outside [a-z0-9] turned into "-", trimmed of "-", at most 40 characters; "plan" if empty. */
    fun of(name: String): String =
        name.lowercase(Locale.ROOT)
            .replace(OUTSIDE, "-")
            .trim('-')
            .take(ExportConfig.SLUG_MAX_CHARS)
            .trimEnd('-')
            .ifEmpty { ExportConfig.SLUG_EMPTY }

    /** [stamp] is the local time already formatted as `yyyyMMdd-HHmm`. */
    fun fileName(planName: String, stamp: String, extension: String): String = "${ExportConfig.FILE_PREFIX}-${of(planName)}-$stamp.$extension"

    private val OUTSIDE = Regex("[^a-z0-9]+")
}
