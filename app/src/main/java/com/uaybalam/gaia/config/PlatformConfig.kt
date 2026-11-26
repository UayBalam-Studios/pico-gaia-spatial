package com.uaybalam.gaia.config

import com.pico.spatial.ui.foundation.gesture.data.InteractionKind
import com.pico.spatial.ui.platform.ability.UpperLimbRenderMode
import com.uaybalam.gaia.core.garden.PressInput

/** Where `SpatialTapValue.position` arrives and how it reaches Stage space. */
enum class TapSpace { STAGE, VIEW_LOCAL }

enum class LightMode { LIT_SHADOWS, LIT, UNLIT_BAKED }

/** How items near the user fade (FR-33): see-through, as outlines, or not at all. */
enum class FadeMode { OPACITY, OUTLINES, NONE }

enum class AnchorPersist { NONE, SESSION, RESTART, REBOOT }

enum class GroundMode { FLAT, PLANES }

enum class PreviewMode { SPATIAL_VIEW, MAP_2D }

enum class PreviewAttach { ATTACHMENTS, QUADS }

enum class PreviewBg { TRANSPARENT, OPAQUE }

/**
 * How the 3D preview keeps to the main area (Phase 6): a SpatialView doesn't clip its 3D content to its bounds, so PORTAL shows
 * the diorama through a portal the main area's size (behind the window's surface, like a shadow box), and NONE leaves it in front
 * of the surface within `PREVIEW_DEPTH_M`, where zooming spills past the main area.
 */
enum class PreviewClip { PORTAL, NONE }

enum class BuyFromStage { DIRECT, LEAVE }

/** Which side of PlannerWindow the Garden volume opens on; SYSTEM leaves it to the system. */
enum class VolumeSide { LEFT, RIGHT, TOP, BOTTOM, SYSTEM }

/** Where exports go (FR-36): MediaStore's `Pictures/Gaia` and `Documents/Gaia`, the app's external files, or nowhere. */
enum class ExportMode { MEDIASTORE, APP_EXTERNAL, NONE }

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

    /**
     * The kinds that aim with a ray. The knowledge base calls `RayBasedPinch` "Tap with ray", which is what a controller's ray gives
     * (and a hand's ray); `Pointer` gets the same rules. `SpatialTapValue` doesn't say which controller tapped, so either one works.
     * `align_pinch kind` and `ground_press kind` show what the headset reports.
     */
    val RAY_KINDS: Set<InteractionKind> = setOf(InteractionKind.RayBasedPinch, InteractionKind.Pointer)

    /**
     * The hand's kinds where it holds what it pinches: it's at the spot. Gaze and pinch (`GazePinch`) is the other hand kind. Every
     * standard spatial input works in every view (the client's ask, 2026-11-23); the kind only picks the tap and drag rules
     * (`:core` `PressInput`).
     */
    val DIRECT_KINDS: Set<InteractionKind> = setOf(InteractionKind.DirectPinch, InteractionKind.Poke)

    /** How [kind] aims, for its tap and drag rules. An `Unknown` kind keeps a ray's strict rule. */
    fun inputOf(kind: InteractionKind): PressInput =
        when (kind) {
            InteractionKind.GazePinch -> PressInput.GAZE
            in DIRECT_KINDS -> PressInput.DIRECT
            else -> PressInput.RAY
        }

    /** A trigger counts as down from this far in, for the left trigger's role as a modifier (`ProviderPadSource`). */
    const val TRIGGER_DOWN = 0.6f

    /** A ray's press still counts as the left trigger's this long after that trigger was let go (`ProviderPadSource`). */
    const val LEFT_TRIGGER_GRACE_MS = 500L

    /**
     * The right thumbstick's y pushed up, as `ControllerMap` wants it (+y up). The knowledge base says the direction may vary by
     * device; on a headset where pushing up lowers the item (`pad_command cmd=lower`), set -1.
     */
    const val STICK_UP_SIGN = 1.0
    val LIGHT_MODE = LightMode.LIT_SHADOWS

    /**
     * The runtime samples `MeshModel.uv0` with a bottom-left origin, which the knowledge base doesn't document: with
     * false, the emulator drew the probe labels upside down and swapped the palette's rows. The headset confirms.
     */
    const val FLIP_V = true
    const val WINDING_CCW = true

    /**
     * Whether an imported model's atlas keeps its Bitmap for as long as its texture lives. The knowledge base doesn't say whether
     * `TextureResource.create` copies the pixels, so this keeps them, as the labels and palettes do. If the headset shows
     * textures survive a recycle, false saves the Bitmaps' memory.
     */
    const val KEEP_TEXTURE_BITMAPS = true

    /**
     * Items, flags, posts and pins light up where the user looks or points (`HoverEffectComponent`). On since 2026-11-23: with gaze
     * and pinch there's no ray to show what a pinch will land on, and the knowledge base calls this feedback crucial for it. The
     * ground has none. The headset judges whether it's subtle and pleasant.
     */
    const val ITEM_HOVER = true
    /**
     * NONE since the headset feedback (2026-11-20): items always show in full. With OUTLINES a near item's model was switched
     * off, so items vanished as the tester came close, and a gradual OPACITY fade felt slow and cost frame time. NONE skips the
     * fade evaluation and hides the fade switches; OPACITY and OUTLINES still work for a later probe.
     */
    val FADE_MODE = FadeMode.NONE

    /** Whether anything fades (FR-33): the evaluation runs, and the dock and Settings show their fade switches. */
    val FADES_ON: Boolean get() = FADE_MODE != FadeMode.NONE

    /** The 3D preview's lawn has a solid rim. It followed `FADE_MODE = OUTLINES` until the garden's fade changed. */
    const val PREVIEW_SOLID_LAWN = true
    const val ANCHORS_AVAILABLE = false
    val ANCHOR_PERSIST = AnchorPersist.NONE
    const val ANCHOR_TRANSFORM_LIVE = false
    val GROUND_MODE = GroundMode.FLAT

    /**
     * The dock's layout units per meter: GardenDock scales its density so 1024 units fill the 0.64 m panel, whatever dp
     * the platform's rule gives it (1250 dp/m on the emulator).
     */
    const val DOCK_DP_PER_M = 1600.0

    /**
     * Which way a two-hand twist turns an item (2026-11-25): +1 adds the system's rotation about the vertical axis to the item's yaw
     * as reported, -1 the other way. Twisting clockwise, seen from above, should turn the item clockwise. On the headset (2026-11-26)
     * +1 turned items against the hands, in both directions, so it's -1.
     */
    const val TWIST_YAW_SIGN = -1.0

    /**
     * The 3D preview, by the human's choice on 2026-11-03, ahead of the headset's preview probe. If pinches and drags don't reach
     * the diorama through its portal there (R-16), set `MAP_2D` back and restore the map copy in docs/store.
     */
    val PREVIEW_MODE = PreviewMode.SPATIAL_VIEW

    /** `PhysicalLengthConverter`'s rule for a window's SpatialView on the emulator. The headset's bars confirm it. */
    const val WINDOW_DP_PER_M = 1250.0
    const val PREVIEW_DEPTH_M = 0.20

    /**
     * On the emulator a portal draws the diorama behind the window's surface, kept to the main area at every zoom, and the window
     * doesn't clip what lies behind its surface there, so `PREVIEW_DEPTH_M` doesn't apply through it. The headset confirms, and
     * checks that pinches reach the diorama through the portal.
     */
    val PREVIEW_CLIP = PreviewClip.PORTAL

    /**
     * Whether the preview's light casts shadows through a portal: on the emulator its shadow map darkened a rectangle of the
     * diorama there. Contact shadows stay either way. The headset confirms.
     */
    const val PORTAL_SHADOWS = false
    val PREVIEW_ATTACH = PreviewAttach.QUADS
    val PREVIEW_BG = PreviewBg.OPAQUE
    val BUY_FROM_STAGE = BuyFromStage.LEAVE
    const val STAGE_FADE = false
    const val TRACKING_STATE_AVAILABLE = false
    val INTENT_FLAGS = emptyList<Int>()

    /** Phase 6's picker probe: true once a picked file came back. Until then Import stays hidden (OQ-03). */
    const val PICKER_AVAILABLE = false

    /** Phase 6's export probe: on the emulator MediaStore took the PNG and the JSON. The headset confirms. */
    val EXPORT_MODE = ExportMode.MEDIASTORE

    /**
     * Phase 6's key probe: on the emulator, Esc, Delete, Backspace, R, the arrows and Ctrl+Z all reached PlannerWindow
     * through `input keyevent`. A keyboard paired with the headset confirms.
     */
    const val KEY_EVENTS = true

    /**
     * The mockup opens the Garden volume to PlannerWindow's left. On the emulator the fixed camera can't see that side, so DBG
     * `volume_side` tries the others; the headset confirms the left suits.
     */
    val VOLUME_SIDE = VolumeSide.LEFT

    /**
     * Which way the Garden volume's viewpoints turn: +1 if `ViewPoint.Right` (value 1) means the viewer stands at the volume's +X.
     * The emulator's fixed camera only reports Front, so the headset settles it.
     */
    const val VIEWPOINT_YAW_SIGN = 1.0
}
