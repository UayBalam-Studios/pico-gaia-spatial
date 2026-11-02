package com.uaybalam.gaia.core.config

import com.uaybalam.gaia.core.geom.Vec3

/** The sun tool and the garden's light (FR-27, FR-28, D-42, UI-21). */
object SunConfig {
    const val LUX = 2000f
    const val COLOR = 0xFFFFF2D0.toInt()
    const val SLIDER_MIN_MINUTE = 240
    const val SLIDER_MAX_MINUTE = 1380
    const val SLIDER_STEP_MIN = 15
    const val TZ_WARN_DEG = 30.0
    val FIXED_DIR = Vec3(0.4777, 0.7961, 0.3715)
    const val NOW_REFRESH_S = 60L
}
