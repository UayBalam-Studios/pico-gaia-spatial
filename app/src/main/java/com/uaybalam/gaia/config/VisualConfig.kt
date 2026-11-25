package com.uaybalam.gaia.config

import androidx.compose.ui.graphics.Color
import androidx.core.graphics.toColorInt
import com.uaybalam.gaia.core.map.MapPaint
import com.uaybalam.gaia.core.map.MapRole
import com.uaybalam.gaia.core.plan.PinKind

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
    val plotChipFill = white.copy(alpha = 0.10f)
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
    val snackFill = Color(0xE00C0E0C) // design-style: fixed-figma-color mockup snackbar, #0c0e0c at 88%
    val noticeFill = Color(0xD10C0E0C) // design-style: fixed-figma-color mockup notice plate, #0c0e0c at 82%

    /** The notice plate's text: fixed, like its plate, since PicoTheme's labels follow the system glass. */
    val noticeText = white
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

    val previewBase = Color(0xFFC4DC9B) // design-style: fixed-figma-color mockup preview area base
    val previewBar = Color(0x9E141815) // design-style: fixed-figma-color mockup preview toolbar and compass, #141815 at 62%
    val previewHint = Color(0x99141815) // design-style: fixed-figma-color mockup preview hint, #141815 at 60%
    val previewBarButton = white.copy(alpha = 0.10f)
    val previewBarDivider = white.copy(alpha = 0.20f)
    val labelPlate = Color(0x8C000000) // design-style: fixed-figma-color mockup preview labels, black at 55%
    val planMapBoundaryFill = Color(0x408CC154) // design-style: fixed-figma-color mockup 2D map boundary, #8cc154 at 25%
    val edging = Color(0xFFA9764A) // design-style: fixed-figma-color mockup soil bed edging

    // The first-time tours (TourOverlay): a scrim like the checklist's, the dock's panel color for the card, the selection ring.
    val tourScrim = Color(0x8C080A08) // design-style: fixed-figma-color tour scrim, #080a08 at 55%
    val tourCard = Color(0xF5161C17) // design-style: fixed-figma-color tour card, the dock's #161c17 at 96%
    val tourRing = selection
    val tourTryFill = accent.copy(alpha = 0.12f)
    val tourControlDisc = white.copy(alpha = 0.10f)
    val tourText = white
    val tourTextSecondary = white.copy(alpha = 0.72f)

    /** Overlap and too-close warnings (FR-20). */
    val caution = staleDot

    val walkCardFill = selection.copy(alpha = 0.12f)
    val walkCardRing = selection.copy(alpha = 0.40f)
    val edgeCardFill = selection.copy(alpha = 0.12f)
    val measure = Color(0xFF3D8BFD) // design-style: fixed-figma-color mockup measure tape
    val measureRowFill = measure.copy(alpha = 0.16f)
    val mapBoundaryFill = Color(0x298CC154) // design-style: fixed-figma-color mockup map boundary fill, #8cc154 at 16%
    val invalid = Color(0xFFE2543A) // design-style: fixed-figma-color mockup outside the boundary

    /** Clear all items and pins: solid red with white text, so it's easy to spot (tester feedback, 2026-11-21). */
    val dangerFill = invalid
    val onDangerFill = white
    val warningChipFill = staleDot.copy(alpha = 0.16f)
    val pinRowSelected = white.copy(alpha = 0.14f)
    val pinWater = Color(0xFF3F86B0) // design-style: fixed-figma-color mockup water pin
    val pinTree = Color(0xFF4D8531) // design-style: fixed-figma-color mockup tree pin
    val pinUtility = Color(0xFFE07F34) // design-style: fixed-figma-color mockup utility pin
    val pinGate = Color(0xFFB98A58) // design-style: fixed-figma-color mockup gate pin

    /** A pin kind's color (SP-05). */
    fun pinColor(kind: PinKind): Color =
        when (kind) {
            PinKind.WATER -> pinWater
            PinKind.POWER -> staleDot
            PinKind.TREE -> pinTree
            PinKind.UTILITY -> pinUtility
            PinKind.GATE -> pinGate
            PinKind.OTHER -> white
        }

    const val GRID_ALPHA = 0.35f
    const val SELECTION_3D = 0xFFFFCE54.toInt()
    const val BOUNDARY_ALPHA = 0.85f
    const val SELECTED_CORNER_3D = 0xFFFF8A3D.toInt()
    const val INVALID_3D = 0xFFE2543A.toInt()
    const val WARNING_3D = 0xFFF1C33D.toInt()
    const val MEASURE_3D = 0xFF3D8BFD.toInt()

    /** A 2D map shape's color (UI-11b), on the map and in the plan thumbnails. */
    fun mapColor(paint: MapPaint): Color =
        when (paint) {
            is MapPaint.Swatch -> swatch(paint.hex).copy(alpha = paint.alpha.toFloat())
            is MapPaint.PinColor -> pinColor(paint.kind)
            is MapPaint.Role ->
                when (paint.role) {
                    MapRole.BOUNDARY_FILL -> planMapBoundaryFill
                    MapRole.BOUNDARY_EDGE -> edging
                    MapRole.ITEM_EDGE -> mapFootprintEdge
                    MapRole.SELECTED -> selection
                    MapRole.OUTSIDE -> invalid
                    MapRole.CAUTION -> caution
                    MapRole.MEASURE -> measure
                    MapRole.CANDIDATE, MapRole.MARKER -> marker
                }
        }

    /** A pin kind's color on the ground (SP-05). */
    fun pin3d(kind: PinKind): Int =
        when (kind) {
            PinKind.WATER -> 0xFF3F86B0.toInt()
            PinKind.POWER -> WARNING_3D
            PinKind.TREE -> 0xFF4D8531.toInt()
            PinKind.UTILITY -> 0xFFE07F34.toInt()
            PinKind.GATE -> 0xFFB98A58.toInt()
            PinKind.OTHER -> WHITE_3D
        }

    const val MARKER_3D = 0xFF2EC4D6.toInt()
    const val WHITE_3D = 0xFFFFFFFF.toInt()
    const val BLACK_3D = 0xFF000000.toInt()
    const val ON_FLAG_3D = 0xFF0C0E0C.toInt()

    /** The dock's drag bar: a light pill, like a system window's. */
    const val DOCK_BAR_3D = 0xFFE4E8E1.toInt()
    const val ITEM_ROUGHNESS = 0.85f
    const val MODEL_ROUGHNESS = 0.92f
    const val GLASS_3D = 0xFFBFE6EA.toInt()
    const val GLASS_ALPHA = 0.26f

    // Imported models' own atlases (FR-29, the catalog editor).
    /** The largest atlas side the app decodes; a bigger one is sampled down by powers of two. */
    const val MODEL_TEXTURE_MAX_PX = 2048

    /** How many atlases decode and upload at once, so a plan full of new types doesn't hold every bitmap at the same time. */
    const val MODEL_TEXTURE_PARALLEL = 2

    /** The 3D preview's diorama is small, so it decodes atlases at 1/2 of their size. */
    const val PREVIEW_TEXTURE_SAMPLE = 2

    // The 3D preview (UI-11).
    const val LAWN_3D = 0xFF8CC154.toInt()
    const val SOIL_3D = 0xFF7A5335.toInt()
    const val EDGING_3D = 0xFFA9764A.toInt()
    const val ROWS_3D = 0xFF5F3F27.toInt()
    const val PREVIEW_LIGHT_3D = 0xFFFFF2D0.toInt()
    const val PREVIEW_CLEAR_3D = 0xFFCFE9E6.toInt()
    const val RING_ALPHA = 0.92f
    const val MARKER_DISC_ALPHA = 0.90f

    // The PNG plan sheet (FR-36).
    const val SHEET_PAPER = WHITE_3D
    const val SHEET_INK = 0xFF17201A.toInt()
    const val SHEET_MUTED = 0xFF5F6B62.toInt()
    const val SHEET_BOUNDARY = 0xFF8C6338.toInt()
}
