package com.uaybalam.gaia.core.config

import com.uaybalam.gaia.core.geom.Vec3

/** PlannerWindow's 3D preview (FR-43, UI-11, D-48). Lengths in plan meters unless named dp; angles in degrees. */
object PreviewConfig {
    const val MAX_ZOOM = 4
    const val ZOOM_STEP = 1.5
    const val MIN_ELEV_DEG = 12.0
    const val MAX_ELEV_DEG = 78.0
    const val DEFAULT_AZIM_DEG = 52.0
    const val DEFAULT_ELEV_DEG = 33.0
    const val TARGET_Y_M = 1.0
    const val FIT_HEIGHT_M = 2.0
    const val EMPTY_EXTENT_M = 10.0
    const val PAD_DP = 24.0
    const val TOP_DP = 96.0
    const val FOCUS_ZOOM = 2
    const val TURN_STEP_DEG = 45.0
    const val TURN_DEG_PER_DP = 0.25
    const val TILT_DEG_PER_DP = 0.20
    const val ANIM_MS = 300L
    const val MAX_TRIS = 250_000

    /** PreviewRoot sits this far below the view's center: the middle of the area under the toolbar. */
    const val ROOT_DOWN_DP = 36.0

    /** The lawn's farthest edge stays this far in front of the window's surface, where content is clipped (Phase 6). */
    const val SURFACE_GAP_M = 0.005

    /** The portal plane's distance in front of the window's surface, so the window doesn't clip it (`PREVIEW_CLIP` PORTAL). */
    const val PORTAL_GAP_M = 0.003

    /** The sky behind a portal's diorama: a square this wide, this far behind the portal, past the deepest zoom's content. */
    const val BACKDROP_SIZE_M = 60.0
    const val BACKDROP_DEPTH_M = 12.0

    // UI-11's scene.
    const val LAWN_RADIUS_FACTOR = 0.6

    /** Through a portal the lawn reaches a horizon, as in mockups 14–17, since the portal keeps it to the main area. */
    const val PORTAL_LAWN_RADIUS_FACTOR = 3.0
    const val LAWN_FADE = 0.20
    const val LAWN_SEGMENTS = 48
    const val SOIL_TOP_M = 0.07

    /** With no boundary, the soil is the fit box's rectangle grown by this much. */
    const val SOIL_GROW_M = 1.0
    const val EDGING_W_M = 0.12
    const val EDGING_H_M = 0.14

    /** Each board runs this much past the edge's ends. */
    const val EDGING_OVERHANG_M = 0.06
    const val ROW_STEP_M = 1.0

    /** The first row lies this far inside the boundary's lowest site Z. */
    const val ROW_START_M = 0.5
    const val ROW_INSET_M = 0.20
    const val ROW_W_M = 0.04
    const val ROW_H_M = 0.012

    /** Clipped pieces of a row shorter than this are left out. */
    const val ROW_MIN_M = 0.01

    /**
     * The inset grows by this much when clipping, so a row lying on the inset's edge is left out. On the §6.8 plan the
     * 22nd row sits 0.08 mm inside it at one corner, because the walked boundary isn't quite square.
     */
    const val ROW_EDGE_TOL_M = 0.001
    const val OUTLINE_W_M = 0.05

    /** Outlines sit this far above the soil. */
    const val OUTLINE_LIFT_M = 0.004
    const val MARKER_DISC_R_M = 0.25
    const val MARKER_POLE_W_M = 0.05
    const val PIN_POLE_W_M = 0.04
    const val POLE_H_M = 1.2
    const val PIN_BALL_M = 0.09
    const val CANDIDATE_RIBBON_M = 0.10

    /** UI-11's light shines toward site (9, 15, 7), before normalizing. */
    val LIGHT_TOWARD = Vec3(9.0, 15.0, 7.0)

    // FR-43's labels.
    const val EDGE_LABEL_UP_M = 0.55
    const val EDGE_LABEL_OUT_M = 0.60
    const val MARK_LABEL_UP_M = 0.40
    const val ITEM_LABEL_UP_M = 0.45
    const val EDGE_LABEL_DP = 13.0
    const val MARK_LABEL_DP = 12.0
    const val ITEM_LABEL_DP = 14.0

    // FR-43's thumbnails (DATA-04).
    const val THUMB_MAX_HEIGHT_M = 2.0
    const val THUMB_PAD_PX = 12.0

    /** A box's sides are drawn this much darker than its top. */
    const val THUMB_SIDE_SHADE = 0.72
}
