package com.uaybalam.gaia.core.config

/** Garden overlay sizes in meters; `LIFT` is the height above the ground (SP-04, SP-05, SP-12). */
object OverlayConfig {
    const val RING_RADIUS_SCALE = 0.62
    const val RING_RADIUS_PAD_M = 0.12
    const val RING_INNER_RATIO = 0.80
    const val RING_SEGMENTS = 48
    const val RING_LIFT_M = 0.006
    const val OUTLINE_WIDTH_M = 0.03
    const val OUTLINE_LIFT_M = 0.005
    const val WARNING_OUTLINE_LIFT_M = 0.006

    const val RIBBON_WIDTH_M = 0.06
    const val RIBBON_LIFT_M = 0.006
    const val FLAG_POLE_W_M = 0.03
    const val FLAG_POLE_H_M = 0.90
    const val FLAG_W_M = 0.20
    const val FLAG_H_M = 0.14
    const val POST_POLE_W_M = 0.03
    const val POST_POLE_H_M = 0.45
    const val POST_PLATE_M = 0.10
    const val POST_PLUS_BAR_M = 0.025
    const val EDGE_LABEL_UP_M = 0.55
    const val EDGE_LABEL_OUT_M = 0.30

    const val WALK_WIDTH_M = 0.06
    const val WALK_LIFT_M = 0.006
    const val DASH_M = 0.30
    const val GAP_M = 0.20
    const val WALK_LABEL_UP_M = 0.40

    const val TAPE_WIDTH_M = 0.03
    const val TAPE_LIFT_M = 0.007
    const val TAPE_TICK_W_M = 0.06
    const val TAPE_TICK_D_M = 0.02
    const val TAPE_END_DISC_M = 0.06
    const val TAPE_LABEL_UP_M = 0.25

    const val CLEARANCE_WIDTH_M = 0.015
    const val CLEARANCE_LIFT_M = 0.008
    const val CLEARANCE_LABEL_UP_M = 0.20

    const val PIN_POLE_W_M = 0.02
    const val PIN_POLE_H_M = 1.20
    const val PIN_SPHERE_M = 0.05
    const val PIN_LABEL_UP_M = 1.35

    const val MARKER_DISC_M = 0.25
    const val MARKER_DISC_SEGMENTS = 32
    const val MARKER_LIFT_M = 0.004
    const val MARKER_POLE_W_M = 0.03
    const val MARKER_POLE_H_M = 1.20
    const val MARKER_LABEL_UP_M = 1.35

    const val GUIDE_DISC_M = 0.15
    const val GUIDE_LIFT_M = 0.004

    /** The ring around the first tap that shows how far the second saved spot is (2026-11-27): this wide, in this many quads. */
    const val GUIDE_RING_WIDTH_M = 0.05
    const val SEGMENTS_GUIDE_RING = 128
    const val GUIDE_LINE_WIDTH_M = 0.06
    const val GUIDE_LABEL_UP_M = 0.40
    const val GUIDE_REFRESH_MOVE_M = 0.05
    const val LIVE_LENGTH_ROUND_M = 0.1
    const val LIVE_LABEL_HZ = 2
    const val FLAG_THICK_M = 0.01
    const val MOVING_PULSE_HZ = 1.0
    const val MOVING_PULSE_MIN = 0.40
    const val RING_PULSE_RAD_S = 3.0
    const val RING_PULSE_MEAN = 0.86
    const val RING_PULSE_SWING = 0.14
    const val FADE_OPACITY = 0.50f
    const val FADE_OUTLINE_OPACITY = 0.40f
    const val SEGMENTS_GUIDE_DISC = 32
    const val POST_COLLIDER_M = 0.25
    const val MAX_Y_M = 2.5
}
