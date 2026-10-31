package com.uaybalam.gaia.data.permissions

import android.app.Application

/**
 * Knowledge base 6.1 lists no runtime permission for world anchors, planes, mesh, HMD or hands; the tracking providers
 * only report `SupportState.WITHOUT_PERMISSION`. So nothing is declared and nothing is asked. `probe_permission` and
 * the providers' support states record it, and a permission the headset turns out to need gets added here.
 */
class SystemPermissionGate(@Suppress("unused") private val app: Application) : PermissionGate {
    override fun gardenPermissions(): List<GardenPermission> =
        DOCUMENTED.map { GardenPermission(name = it, required = false, granted = true) }

    override suspend fun requestForGarden() = Unit

    private companion object {
        val DOCUMENTED = listOf("world_anchors", "planes", "hmd", "hands")
    }
}
