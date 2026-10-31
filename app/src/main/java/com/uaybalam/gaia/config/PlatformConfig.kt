package com.uaybalam.gaia.config

import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode

/** Where `SpatialTapValue.position` arrives and how it reaches Stage space. */
enum class TapSpace { STAGE, VIEW_LOCAL }

enum class LightMode { LIT_SHADOWS, LIT, UNLIT_BAKED }

enum class FadeMode { OPACITY, OUTLINES }

enum class AnchorPersist { NONE, SESSION, RESTART, REBOOT }

enum class GroundMode { FLAT, PLANES }

enum class PreviewMode { SPATIAL_VIEW, MAP_2D }

enum class PreviewAttach { ATTACHMENTS, QUADS }

enum class PreviewBg { TRANSPARENT, OPAQUE }

enum class BuyFromStage { DIRECT, LEAVE }

/**
 * The answers to the Phase 1 probes (FR-41). Phase 1 starts from the PRD's defaults; CLAUDE.md records what the
 * emulator and the headset showed, and which of these are still waiting for the headset.
 */
object PlatformConfig {
    const val YAW_SIGN = 1.0

    /** SP-02: the documented mode that keeps the user's real hands and arms visible over virtual content. */
    val UPPER_LIMB_MODE = UpperLimbRenderMode.Visible
    const val MINIMIZE_OK = false

    /** The API reference says tap positions are px in view-local space; GardenGestures converts them to Stage meters. */
    val TAP_SPACE = TapSpace.VIEW_LOCAL
    val LIGHT_MODE = LightMode.LIT_SHADOWS

    /**
     * The runtime samples `MeshModel.uv0` with a bottom-left origin, which the knowledge base doesn't document: with
     * false, the emulator drew the probe labels upside down and swapped the palette's rows. The headset confirms.
     */
    const val FLIP_V = true
    const val WINDING_CCW = true
    const val ITEM_HOVER = false
    val FADE_MODE = FadeMode.OUTLINES
    const val ANCHORS_AVAILABLE = false
    val ANCHOR_PERSIST = AnchorPersist.NONE
    const val ANCHOR_TRANSFORM_LIVE = false
    val GROUND_MODE = GroundMode.FLAT

    /**
     * The dock's layout units per meter: GardenDock scales its density so 1024 units fill the 0.64 m panel, whatever dp
     * the platform's rule gives it (1250 dp/m on the emulator).
     */
    const val DOCK_DP_PER_M = 1600.0
    val PREVIEW_MODE = PreviewMode.MAP_2D

    /** `PhysicalLengthConverter`'s rule for a window's SpatialView on the emulator. The headset's bars confirm it. */
    const val WINDOW_DP_PER_M = 1250.0
    const val PREVIEW_DEPTH_M = 0.20
    val PREVIEW_ATTACH = PreviewAttach.QUADS
    val PREVIEW_BG = PreviewBg.OPAQUE
    val BUY_FROM_STAGE = BuyFromStage.LEAVE
    const val STAGE_FADE = false
    const val TRACKING_STATE_AVAILABLE = false
    val INTENT_FLAGS = emptyList<Int>()
}
