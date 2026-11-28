package com.uaybalam.gaia.domain

/** What hosts the garden session (FR-30, TECH-05): the real Stage, or the debug headless host with no entities. */
interface GardenHost {
    /** The `garden_host` keyword: stage or headless. */
    val kind: String

    /** Opens the garden. [onFailed] gets the reason when it can't; success arrives as `GardenSession.onGardenShown`. */
    fun open(session: GardenSession, onFailed: (String) -> Unit)

    /** Closes the garden; `GardenSession.onGardenGone` follows. */
    fun close(session: GardenSession)

    /** Minimizes PlannerWindow while the garden is open; true when the platform agreed. */
    fun minimizeWindow(): Boolean

    /** Brings PlannerWindow back; true when the platform agreed. */
    fun restoreWindow(): Boolean

    /** Close Gaia (2026-11-27): closes the app's windows, the Garden volume and PlannerWindow, once the garden is closed. */
    fun closeApp()
}
