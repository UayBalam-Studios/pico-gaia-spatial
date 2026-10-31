package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.math.Quat as SdkQuat
import com.pico.spatial.core.math.Vector3
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.core.geom.Quat

/**
 * The TransformComponent every Entity is created with. Setting a new one replaces it, but the SDK's Scene Inspector
 * logs each replacement at error level, so Gaia updates this one in place. Main thread.
 */
val Entity.transform: TransformComponent
    get() = components[TransformComponent::class.java] ?: TransformComponent().also { components.set(it) }

fun Quat.toSdk() = SdkQuat(x.toFloat(), y.toFloat(), z.toFloat(), w.toFloat())

/** Moves the entity. Main thread. */
fun Entity.setPosition(x: Double, y: Double, z: Double) {
    transform.setPosition(Vector3(x.toFloat(), y.toFloat(), z.toFloat()))
}

/**
 * Turns the entity by [yawDeg], clockwise seen from above (D-07), then tilts it back by [tiltDeg]. This assumes SDK
 * rotations about +Y turn counterclockwise seen from above; `PlatformConfig.YAW_SIGN` flips every entity yaw if the
 * Phase 1 probe finds otherwise (FR-05). Main thread.
 */
fun Entity.setYaw(yawDeg: Double, tiltDeg: Double = 0.0) {
    var rotation = Quat.fromYawClockwise(yawDeg * PlatformConfig.YAW_SIGN)
    if (tiltDeg != 0.0) rotation *= Quat.aboutX(-Math.toRadians(tiltDeg))
    transform.setQuaternion(rotation.toSdk())
}
