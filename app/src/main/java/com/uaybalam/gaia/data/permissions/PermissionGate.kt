package com.uaybalam.gaia.data.permissions

/** A runtime permission the garden may need (§5.2), with its answer. */
data class GardenPermission(val name: String, val required: Boolean, val granted: Boolean)

/** Asks for the garden's runtime permissions on "Go to garden", never at launch (D-36, TECH-05). */
interface PermissionGate {
    /** What the garden needs, for `probe_permission`. */
    fun gardenPermissions(): List<GardenPermission>

    /** Asks for anything still missing and returns once the user answered. */
    suspend fun requestForGarden()
}
