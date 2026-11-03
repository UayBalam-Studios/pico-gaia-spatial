package com.uaybalam.gaia.core.config

/** Plan and boundary imports (FR-36, FR-37). */
object ImportConfig {
    /** Larger files can't be read ("Couldn't read this file."); `BoundaryParser` enforces the same limit on its input. */
    const val MAX_BYTES = 5_000_000

    /** The picker's extra MIME types for boundary files, beside the intent's any-type filter (FR-37). */
    val BOUNDARY_MIME_TYPES =
        listOf(
            "application/vnd.google-earth.kml+xml",
            "application/geo+json",
            "application/json",
            "application/gpx+xml",
            "text/csv",
            "text/plain",
        )

    /** The picker's extra MIME types for plan files (FR-36). */
    val PLAN_MIME_TYPES = listOf("application/json", "text/plain", "application/octet-stream")

    /** A last point within this many degrees of the first, on both axes, closes the ring and is dropped. */
    const val CLOSE_EPS_DEG = 1e-7

    /** After projection, consecutive points closer than this merge, and so does a last point this close to the first. */
    const val MERGE_M = 0.05

    /** More points than this are simplified (FR-37). */
    const val MAX_POINTS = 64

    /** Douglas–Peucker's first tolerance; it doubles until the ring has at most [MAX_POINTS]. */
    const val SIMPLIFY_TOLERANCE_M = 0.10
}
