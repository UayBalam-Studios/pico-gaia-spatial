package com.uaybalam.gaia.ecs

import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.config.VisualConfig

/** The garden's shared materials (TECH-07). Created and used on the main thread. */
class MaterialSet {
    /** The ground grid: white at 35% (SP-03). */
    val grid: Material by lazy { unlit(Color4(1f, 1f, 1f, VisualConfig.GRID_ALPHA), transparent = true) }

    companion object {
        /** A flat color with no lighting, the look of every overlay (SP-05). */
        fun unlit(color: Color4, transparent: Boolean = false): UnlitMaterial =
            UnlitMaterial.create(if (transparent) BlendingMode.TRANSPARENT else BlendingMode.OPAQUE).apply {
                setBaseColor(color)
            }

        /** A 0xAARRGGBB color as the SDK's. */
        fun color(argb: Int, alpha: Float = (argb ushr 24 and 0xFF) / 255f): Color4 =
            Color4((argb shr 16 and 0xFF) / 255f, (argb shr 8 and 0xFF) / 255f, (argb and 0xFF) / 255f, alpha)
    }
}
