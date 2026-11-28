package com.uaybalam.gaia.core.config

/** How a drag translation becomes a movement (FR-10). Phase 1's drag probe picks one. */
enum class DragMode { AS_REPORTED, HAND_SCALED }

/** Placing, moving, LOD, recenter and fade tunables for the garden (FR-09, FR-10, FR-29, FR-30, FR-33). */
object GardenConfig {
    const val PLACE_GAP_M = 1.0
    const val PLACE_MAX_DIST_M = 12.0

    /** A ray press and release this close together, with the controller this steady, count as a tap (`RayTap`, `GroundPress`). */
    const val RAY_TAP_MAX_MS = 700L
    /** 10° since the headset: a quick 99 ms trigger press turned the controller 7.6°; a real drag ran 733 ms and 10.2°. */
    const val RAY_TAP_MAX_TURN_DEG = 10.0

    /**
     * A hand's pinch (gaze and pinch, or a direct pinch) counts as a tap when its release comes this soon after the press. Hands
     * pinch more slowly than a trigger is pulled, and the spot is where the press landed, so a slow pinch still counts (`GroundPress`,
     * standard spatial input, 2026-11-23). Only the time counts: on the headset (2026-11-24) a gaze pinch's device pose read 94–98°
     * of turn and 0.41–0.56 m of travel between a press and its release 89–111 ms later, which no hand does.
     */
    const val HAND_TAP_MAX_MS = 1000L

    /**
     * Long pinch (2026-11-25, the human's ask): a press held on an item this long opens its quick menu, by any standard input
     * (`PressTracker.takeLongPress`), and its release is no tap. Shorter than [HAND_TAP_MAX_MS], so on an item a hand's tap is
     * a press under this.
     */
    const val LONG_PRESS_MS = 700L

    /**
     * The garden menu (2026-11-27, the human's ask: leaving the garden and closing Gaia took the dock and then the window): a press
     * held this long on empty ground opens it, by any standard input, in any step or tool. Longer than [RAY_TAP_MAX_MS] and
     * [HAND_TAP_MAX_MS], so it never takes a press that would have been a tap.
     */
    const val GROUND_MENU_MS = 1200L

    /** A ray's press is no long press once its drag has moved the item this far; a hand's once it has left its dead zone. */
    const val LONG_PRESS_RAY_MOVE_M = 0.10

    /** A two-hand twist this small, in degrees, was only a grab: it leaves the item's yaw alone. */
    const val TWIST_MIN_DEG = 2.0

    /**
     * Gaia's own press rule and the system's tap can both report one press. A second tap on the same target this soon after the
     * first (and, on the ground, this close to it) is the same press (`TapDedupe`).
     */
    const val TAP_DEDUPE_MS = 400L
    const val TAP_DEDUPE_M = 0.30

    /** A hand's drag on an item moves it only once the hand has travelled this far, so a pinch's wobble just selects (`DragSlop`). */
    const val HAND_DRAG_SLOP_M = 0.02

    /**
     * A hand's drag lands where the item was this long before the release: a hand jumps as its pinch opens, and the last moments of
     * a drag carry that jump (`ReleaseRewind`).
     */
    const val HAND_RELEASE_REWIND_MS = 80L

    /** A ray's reported hit this close to the ground is taken as the ground point (`RayTap`). */
    const val RAY_GROUND_EPS_M = 0.05

    /** A drag follows the ray's end only while the controller is at most this high above the ground (`RayTap.groundFromRay`). */
    const val RAY_ORIGIN_MAX_M = 3.0

    /** ...and while the ray comes down at least this much per meter. */
    const val RAY_MIN_DROP = 0.02

    const val YAW_ROUND_DEG = 15.0
    const val QUARTER_TURN_DEG = 90.0
    const val FACE_MIN_DIST_M = 0.30
    const val NUDGE_M = 0.10
    const val DY_STEP_M = 0.02
    const val DY_MAX_M = 0.50
    /** A ray's drag follows the ray's end on the ground; when it can't, its deltas move the item as reported. */
    val DRAG_MODE = DragMode.AS_REPORTED

    /**
     * How gaze and pinch moves an item (FR-10): as the system reports the drag, like PICO's own samples. Scaling it by the item's
     * distance (`HAND_SCALED`, 2026-11-23) made the tester's first pinch drag on the headset too quick and extreme (2026-11-24): a
     * corn 3.1 m away moved about 5 cm for each centimeter of the hand (`drag_input input=gaze gain=5.17`). DBG `hand_drag scaled`
     * tries the scaled one again.
     */
    val HAND_DRAG_MODE = DragMode.AS_REPORTED

    /** A pinch's drag moves the item by the hand's movement times this; below 1 is slower still. DBG `hand_drag <scale>` tries others. */
    const val HAND_DRAG_SCALE = 1.0

    /** A direct pinch or poke holds the item, so it moves with the hand. */
    val DIRECT_DRAG_MODE = DragMode.AS_REPORTED
    const val DRAG_REACH_M = 0.6
    const val DRAG_GAIN_MAX = 8.0
    const val DRAG_MIN_M = 0.01
    const val MIN_COLLIDER_M = 0.20
    const val RENDER_RADIUS_M = 60.0
    const val LOD_DIST_M = 25.0
    const val LOD_HYST_M = 2.0
    const val LOD_EVAL_HZ = 2
    const val RECENTER_JUMP_M = 0.75
    const val RECENTER_TURN_DEG = 45.0
    const val RECENTER_WINDOW_MS = 50L
    const val HMD_STALE_MS = 500L
    const val STAGE_FADE_MS = 300L
    const val ALIGN_FADE_MS = 300L
    const val PROX_FADE_M = 1.0
    const val HEAD_CLEAR_M = 0.40
    const val WALK_FADE_RADIUS_M = 4.0
    const val FADE_EVAL_HZ = 5
    const val FADE_HOLD_MS = 500L
}
