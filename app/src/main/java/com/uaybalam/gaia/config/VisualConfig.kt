package com.uaybalam.gaia.config

import androidx.compose.ui.graphics.Color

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

    val gardenCardFill = Color(0x296FB04A) // design-style: fixed-figma-color mockup Garden card, #6fb04a at 16%
    val checklistAmber = Color(0xFFFFD36B) // design-style: fixed-figma-color mockup checklist amber
    val checklistDisc = checklistAmber.copy(alpha = 0.16f)
    val snackFill = Color(0xE00C0E0C) // design-style: fixed-figma-color mockup snackbar, #0c0e0c at 88%
    val noticeFill = Color(0xD10C0E0C) // design-style: fixed-figma-color mockup notice plate, #0c0e0c at 82%
    val mapDisc = Color(0xFF1F2A20) // design-style: fixed-figma-color mockup mini-map disc
    val probeFill = Color(0x33F1C33D) // design-style: fixed-figma-color debug Probes panel, #f1c33d at 20%
    val previewBackdrop =
        listOf(
            Color(0xFFA9D8EE), // design-style: fixed-figma-color mockup preview backdrop, top
            Color(0xFFCFE9E6), // design-style: fixed-figma-color mockup preview backdrop, middle
            Color(0xFFF5EAD2), // design-style: fixed-figma-color mockup preview backdrop, bottom
        )

    const val GRID_ALPHA = 0.35f
    const val SUN_COLOR = 0xFFFFF2D0.toInt()
    const val SUN_LUX = 2000f
    val SUN_FIXED_DIR = doubleArrayOf(0.4777, 0.7961, 0.3715)
}
