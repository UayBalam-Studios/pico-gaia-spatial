package com.uaybalam.gaia.platform

/** Spatial container ids (§5.4). */
object ContainerIds {
    /** Must match `pico.spatial.windowcontainer.id` on the launcher in AndroidManifest.xml (SP-01). */
    const val PLANNER = "planner"
    const val GARDEN = "garden"

    /** The Garden volume, the 3D preview's own container while the Settings switch is on. */
    const val GARDEN_VOLUME = "garden_volume"

    /** The volume always opens with this tag: a second open brings the same volume forward instead of opening another. */
    const val VOLUME_TAG = "garden"
}
