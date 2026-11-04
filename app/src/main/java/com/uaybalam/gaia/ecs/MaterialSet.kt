package com.uaybalam.gaia.ecs

import android.graphics.Bitmap
import androidx.core.graphics.toColorInt
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.uaybalam.gaia.config.LightMode
import com.uaybalam.gaia.config.PlatformConfig
import com.uaybalam.gaia.config.VisualConfig
import com.uaybalam.gaia.core.catalog.CatalogItem
import com.uaybalam.gaia.core.config.OverlayConfig
import com.uaybalam.gaia.core.config.ShadowConfig
import com.uaybalam.gaia.core.plan.PinKind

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
    val contactShadow: UnlitMaterial by lazy {
        own(unlit(color(VisualConfig.BLACK_3D, ShadowConfig.CONTACT_ALPHA), transparent = true))
    }

    /** Contact shadows are lighter while sun shadows show (FR-28). */
    fun setContactAlpha(alpha: Float) = contactShadow.setBaseColor(color(VisualConfig.BLACK_3D, alpha))

    /** Sun shadows on the real ground (FR-28). */
    val sunShadow: Material by lazy { own(unlit(color(VisualConfig.BLACK_3D, ShadowConfig.ALPHA), transparent = true)) }

    /** The boundary's ribbon on the ground: yellow at 85% (SP-05). */
    val boundary: Material by lazy { own(unlit(color(VisualConfig.SELECTION_3D, VisualConfig.BOUNDARY_ALPHA), transparent = true)) }

    /** The walk's line and its live side (SP-05). */
    val walkLine: Material by lazy { own(unlit(color(VisualConfig.SELECTION_3D))) }

    /** Corner flag and "+" post poles (SP-05). */
    val pole: Material by lazy { own(unlit(color(VisualConfig.WHITE_3D))) }

    /** The "+" on a post. */
    val plusPlate: Material by lazy { own(unlit(color(VisualConfig.SELECTION_3D))) }

    /** Measuring tapes (SP-05). */
    val measure: Material by lazy { own(unlit(color(VisualConfig.MEASURE_3D))) }

    /** Clearance lines (SP-05). */
    val clearance: Material by lazy { own(unlit(color(VisualConfig.WHITE_3D))) }

    /** An OUTSIDE item's footprint (FR-20). */
    val outsideOutline: Material by lazy { own(unlit(color(VisualConfig.INVALID_3D))) }

    /** An OVERLAP or TOO_CLOSE item's footprint (FR-20). */
    val warningOutline: Material by lazy { own(unlit(color(VisualConfig.WARNING_3D))) }

    private val pins = HashMap<PinKind, Material>()

    /** A pin in its kind's color (SP-05). */
    fun pin(kind: PinKind): Material = pins.getOrPut(kind) { own(unlit(color(VisualConfig.pin3d(kind)))) }

    private val items = HashMap<Pair<String, Boolean>, Material>()

    /** A `PH_` box's swatch color, lit or not per the light mode (D-26). */
    fun item(type: CatalogItem, mode: LightMode): Material =
        items.getOrPut(type.id to (mode == LightMode.UNLIT_BAKED)) {
            val swatch = color(type.swatch.toColorInt())
            own(
                if (mode == LightMode.UNLIT_BAKED) {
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

    private val solids = HashMap<Pair<Int, Boolean>, Material>()

    /** A flat color that's lit unless the light mode is `UNLIT_BAKED`: the preview's lawn, soil, edging and rows (UI-11). */
    fun solid(argb: Int, mode: LightMode): Material =
        solids.getOrPut(argb to (mode == LightMode.UNLIT_BAKED)) {
            own(
                if (mode == LightMode.UNLIT_BAKED) {
                    unlit(color(argb))
                } else {
                    PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
                        setBaseColor(color(argb))
                        setRoughness(VisualConfig.ITEM_ROUGHNESS)
                        setMetallic(0f)
                    }
                },
            )
        }

    private val tints = HashMap<Pair<Int, Float>, Material>()

    /** A see-through flat color with no lighting: the preview's ring and marker discs (UI-11). */
    fun tint(argb: Int, alpha: Float): Material = tints.getOrPut(argb to alpha) { own(unlit(color(argb, alpha), transparent = true)) }

    private val palettes = HashMap<Boolean, Material>()
    private val glasses = HashMap<Boolean, Material>()
    private val textures = ArrayList<TextureResource>()

    /** The material every model's opaque parts share (FR-29), once [setPalette] has its texture. */
    fun palette(mode: LightMode): Material? = palettes[mode == LightMode.UNLIT_BAKED]

    /** [texture] is `palette_baked.png` for `UNLIT_BAKED`, where the shading is in the texture, and `palette.png` otherwise (D-26). */
    fun setPalette(mode: LightMode, texture: TextureResource) {
        texture.toGlobal()
        textures += texture
        palettes[mode == LightMode.UNLIT_BAKED] =
            own(
                if (mode == LightMode.UNLIT_BAKED) {
                    UnlitMaterial.create(BlendingMode.OPAQUE).apply { setBaseColorTexture(texture) }
                } else {
                    PhysicallyBasedMaterial.create(BlendingMode.OPAQUE).apply {
                        setBaseColorTexture(texture)
                        setRoughness(VisualConfig.MODEL_ROUGHNESS)
                        setMetallic(0f)
                    }
                },
            )
    }

    private class ModelTexture(val texture: TextureResource, val bitmap: Bitmap?)

    private data class TexturedKey(val name: String, val unlit: Boolean, val transparent: Boolean)

    private val modelTextures = HashMap<String, ModelTexture>()
    private val textured = HashMap<TexturedKey, Material>()

    /** Whether the imported model atlas [name] has its texture yet. */
    fun hasModelTexture(name: String): Boolean = name in modelTextures

    /**
     * Keeps an imported model's atlas [name] for [textured]: persistent, with its [bitmap] kept alive alongside unless
     * `KEEP_TEXTURE_BITMAPS` says the texture doesn't need it.
     */
    fun setModelTexture(name: String, texture: TextureResource, bitmap: Bitmap) {
        if (name in modelTextures) return
        texture.toGlobal()
        val kept = if (PlatformConfig.KEEP_TEXTURE_BITMAPS) bitmap else null
        if (kept == null) bitmap.recycle()
        modelTextures[name] = ModelTexture(texture, kept)
    }

    /**
     * An imported model's material for its atlas [name] (FR-29): lit unless the light mode is `UNLIT_BAKED`, blended for its
     * see-through part, with the model's own [roughness] and [metallic] when it sets them. Null until [setModelTexture].
     */
    fun textured(name: String, mode: LightMode, transparent: Boolean, roughness: Double?, metallic: Double?): Material? {
        val texture = modelTextures[name]?.texture ?: return null
        return textured.getOrPut(TexturedKey(name, mode == LightMode.UNLIT_BAKED, transparent)) {
            val blending = if (transparent) BlendingMode.TRANSPARENT else BlendingMode.OPAQUE
            own(
                if (mode == LightMode.UNLIT_BAKED) {
                    UnlitMaterial.create(blending).apply { setBaseColorTexture(texture) }
                } else {
                    PhysicallyBasedMaterial.create(blending).apply {
                        setBaseColorTexture(texture)
                        setRoughness(roughness?.toFloat() ?: VisualConfig.MODEL_ROUGHNESS)
                        setMetallic(metallic?.toFloat() ?: 0f)
                        if (transparent) setOpacity(1f)
                    }
                },
            )
        }
    }

    /** The greenhouse's and shed's glass (FR-29). */
    fun glass(mode: LightMode): Material =
        glasses.getOrPut(mode == LightMode.UNLIT_BAKED) {
            own(
                if (mode == LightMode.UNLIT_BAKED) {
                    unlit(color(VisualConfig.GLASS_3D, VisualConfig.GLASS_ALPHA), transparent = true)
                } else {
                    PhysicallyBasedMaterial.create(BlendingMode.TRANSPARENT).apply {
                        setBaseColor(color(VisualConfig.GLASS_3D))
                        setOpacity(VisualConfig.GLASS_ALPHA)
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
        textured.clear()
        textures.forEach { it.close() }
        textures.clear()
        modelTextures.values.forEach {
            it.texture.close()
            it.bitmap?.recycle()
        }
        modelTextures.clear()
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
