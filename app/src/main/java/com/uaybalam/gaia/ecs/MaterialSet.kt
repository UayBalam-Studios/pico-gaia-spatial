package com.uaybalam.gaia.ecs

import androidx.core.graphics.toColorInt
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.config.ShadowConfig

/**
 * The garden's shared materials (TECH-07). The SDK releases a resource when its last user is destroyed, so these are made
 * persistent to outlive any one entity, and [dispose] gives them up with the Stage. Created and used on the main thread.
 */
class MaterialSet {
    private val owned = ArrayList<Material>()

    /** The ground grid: white at 35% (SP-03). */
    val grid: Material by lazy { own(unlit(Color4(1f, 1f, 1f, VisualConfig.GRID_ALPHA), transparent = true)) }

    /** The selection ring (SP-04); its opacity pulses, so it's blended. */
    val selectionRing: Material by lazy { own(unlit(color(VisualConfig.SELECTION_3D), transparent = true)) }

    /** The selected item's footprint outline (SP-04). */
    val outline: Material by lazy { own(unlit(color(VisualConfig.WHITE_3D), transparent = true)) }

    /** A faded item's outline with `FADE_MODE = OUTLINES`: white at 40% (SP-04). */
    val fadedOutline: Material by lazy {
        own(unlit(color(VisualConfig.WHITE_3D, OverlayConfig.FADE_OUTLINE_OPACITY), transparent = true))
    }

    /** Site markers and alignment guides (SP-03, SP-05). */
    val marker: Material by lazy { own(unlit(color(VisualConfig.MARKER_3D))) }

    /** Contact shadows on the real ground (FR-28). */
    val contactShadow: Material by lazy {
        own(unlit(color(VisualConfig.BLACK_3D, ShadowConfig.CONTACT_ALPHA), transparent = true))
    }

    private val items = HashMap<String, Material>()

    /** A `PH_` box's swatch color, lit or not per `LIGHT_MODE` (D-26). */
    fun item(type: CatalogItem): Material =
        items.getOrPut(type.id) {
            val swatch = color(type.swatch.toColorInt())
            own(
                if (PlatformConfig.LIGHT_MODE == LightMode.UNLIT_BAKED) {
                    unlit(swatch)
                } else {
                    PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
                        setBaseColor(swatch)
                        setRoughness(VisualConfig.ITEM_ROUGHNESS)
                        setMetallic(0f)
                    }
                },
            )
        }

    private fun <T : Material> own(material: T): T {
        material.toGlobal()
        owned += material
        return material
    }

    fun dispose() {
        owned.forEach { it.close() }
        owned.clear()
    }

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
