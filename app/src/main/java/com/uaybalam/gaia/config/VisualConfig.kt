package com.uaybalam.gaia.config

import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt

/**
 * The mockups' colors (UI-23, D-50) as app-owned tokens; text and fills on the window glass otherwise keep PicoTheme's
 * native roles. 3D colors are 0xAARRGGBB ints or RGBA floats converted in `:app`'s ECS layer.
 */
object VisualConfig {
    val accent = Color(0xFFB9E27F) // design-style: fixed-figma-color mockup prices and totals
    val primaryFill = Color(0xFFF4F6F1) // design-style: fixed-figma-color mockup primary button
    val onPrimaryFill = Color(0xFF17201A) // design-style: fixed-figma-color mockup primary button text
    val appMark = Color(0xFF5F9A3C) // design-style: fixed-figma-color mockup app mark
    val onAppMark = Color(0xFFFFFFFF) // design-style: fixed-figma-color mockup app mark glyph

    val white = Color(0xFFFFFFFF) // design-style: fixed-figma-color mockup white tints
    val inspectorFill = white.copy(alpha = 0.06f)
    val secondaryButton = white.copy(alpha = 0.08f)
    val selectedButton = white.copy(alpha = 0.22f)
    val alignChipFill = white.copy(alpha = 0.10f)
    val alignChipDot = white.copy(alpha = 0.60f)
    val mapRim = white.copy(alpha = 0.18f)
    val mapRing = white.copy(alpha = 0.07f)

    val cardFill = white.copy(alpha = 0.07f)
    val paneRowFill = white.copy(alpha = 0.05f)
    val countChipFill = white.copy(alpha = 0.10f)
    val countPillFill = white.copy(alpha = 0.12f)
    val swatchRing = white.copy(alpha = 0.25f)
    val armedFill = white.copy(alpha = 0.18f)
    val rowFill = white.copy(alpha = 0.06f)
    val buyRowFill = white.copy(alpha = 0.10f)
    val nudgeFill = white.copy(alpha = 0.10f)
    val nudgeRing = white.copy(alpha = 0.40f)
    val accentChipFill = accent.copy(alpha = 0.16f)
    val tile = Color(0xFFECE6D8) // design-style: fixed-figma-color mockup thumbnail tile
    val onTileDark = Color(0xFF17201A) // design-style: fixed-figma-color mockup dark initials on a light swatch
    val switchOn = Color(0xFF6FB04A) // design-style: fixed-figma-color mockup switch on
    val alignedDot = Color(0xFF6FD08C) // design-style: fixed-figma-color mockup aligned chip dot
    val alignedFill = alignedDot.copy(alpha = 0.16f)
    val alignedText = Color(0xFFC9F2D5) // design-style: fixed-figma-color mockup aligned chip text
    val staleDot = Color(0xFFF1C33D) // design-style: fixed-figma-color mockup check alignment
    val staleFill = staleDot.copy(alpha = 0.16f)
    val marker = Color(0xFF2EC4D6) // design-style: fixed-figma-color mockup site markers
    val onMarker = Color(0xFF0C0E0C) // design-style: fixed-figma-color mockup marker letters
    val selection = Color(0xFFFFCE54) // design-style: fixed-figma-color mockup selection
    val deleteFill = Color(0x2EE2543A) // design-style: fixed-figma-color mockup dock Delete, #e2543a at 18%
    val deleteIcon = Color(0xFFFFB3A3) // design-style: fixed-figma-color mockup Delete icon
    val mapFootprintEdge = Color(0x59000000) // design-style: fixed-figma-color mockup map footprint edge, black at 35%

    /** An item's swatch from the catalog (UI-23). */
    fun swatch(hex: String): Color = Color(hex.toColorInt())

    val gardenCardFill = Color(0x296FB04A) // design-style: fixed-figma-color mockup Garden card, #6fb04a at 16%
    val checklistAmber = Color(0xFFFFD36B) // design-style: fixed-figma-color mockup checklist amber
    val checklistDisc = checklistAmber.copy(alpha = 0.16f)
    val snackFill = Color(0xE00C0E0C) // design-style: fixed-figma-color mockup snackbar, #0c0e0c at 88%
    val noticeFill = Color(0xD10C0E0C) // design-style: fixed-figma-color mockup notice plate, #0c0e0c at 82%
    val mapDisc = Color(0xFF1F2A20) // design-style: fixed-figma-color mockup mini-map disc
    val anchorsSaved = Color(0xFF9BE0A9) // design-style: fixed-figma-color mockup anchors saved
    val bannerAmber = Color(0xFFF5C84C) // design-style: fixed-figma-color mockup dock banner
    val bannerFill = bannerAmber.copy(alpha = 0.16f)
    val bannerText = Color(0xFFFFE7A6) // design-style: fixed-figma-color mockup dock banner text
    val bannerButton = white.copy(alpha = 0.14f)
    val headerSelected = white.copy(alpha = 0.26f)
    val headerDivider = white.copy(alpha = 0.18f)
    val paneDangerFill = Color(0x24FF9B85) // design-style: fixed-figma-color mockup Plans pane Delete, #ff9b85 at 14%
    val planRowFill = white.copy(alpha = 0.06f)
    val probeFill = Color(0x33F1C33D) // design-style: fixed-figma-color debug Probes panel, #f1c33d at 20%
    val previewBackdrop =
        listOf(
            Color(0xFFA9D8EE), // design-style: fixed-figma-color mockup preview backdrop, top
            Color(0xFFCFE9E6), // design-style: fixed-figma-color mockup preview backdrop, middle
            Color(0xFFF5EAD2), // design-style: fixed-figma-color mockup preview backdrop, bottom
        )

    const val GRID_ALPHA = 0.35f
    const val SELECTION_3D = 0xFFFFCE54.toInt()
    const val MARKER_3D = 0xFF2EC4D6.toInt()
    const val WHITE_3D = 0xFFFFFFFF.toInt()
    const val BLACK_3D = 0xFF000000.toInt()
    const val ON_FLAG_3D = 0xFF0C0E0C.toInt()
    const val ITEM_ROUGHNESS = 0.85f
    const val SUN_COLOR = 0xFFFFF2D0.toInt()
    const val SUN_LUX = 2000f
    val SUN_FIXED_DIR = doubleArrayOf(0.4777, 0.7961, 0.3715)
}
