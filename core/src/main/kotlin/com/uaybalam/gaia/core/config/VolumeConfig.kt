package com.uaybalam.gaia.core.config

/**
 * The Garden volume: the 3D preview in its own Volumetric WindowContainer beside a narrow PlannerWindow, behind the Settings
 * switch "Garden in its own volume" (after Phase 8). Lengths in meters of the room unless named plan meters.
 */
object VolumeConfig {
    /** The volume's size. Volumes clip what crosses their bounds, so everything it shows stays inside these. */
    const val WIDTH_M = 0.80
    const val HEIGHT_M = 0.50
    const val DEPTH_M = 0.80

    /** The slab reaches past the fit box by this share of the box's longer side, and at least `SLAB_MARGIN_MIN_M` plan meters. */
    const val SLAB_MARGIN_FACTOR = 0.08
    const val SLAB_MARGIN_MIN_M = 1.0

    /** The slab's diagonal fills this share of the volume's smaller floor side, so it stays inside at any turn. */
    const val FILL = 0.92

    /** The slab's thickness, and its underside's height above the volume's floor. */
    const val SLAB_THICK_M = 0.03
    const val FLOOR_GAP_M = 0.02

    /** Room kept above the tallest item for poles and labels. */
    const val TOP_BAND_M = 0.08

    /** The height fit assumes a scene at least this tall, in plan meters, so a plan of low beds isn't drawn huge. */
    const val MIN_TALL_M = 2.0

    /** The toolbar's center: this far in from the side the viewer stands on, and this high above the volume's floor. */
    const val TOOLBAR_INSET_M = 0.03
    const val TOOLBAR_Y_M = 0.035

    /** A pinch-drag off the selected item turns the plan this much per meter the hand moves across, like the window's drag. */
    const val TURN_DEG_PER_M = 300.0

    /** A pinch-drag's vertical travel moves an item this much toward or away from the viewer. The headset settles it. */
    const val DRAG_Y_TO_DEPTH = 1.0

    /** The volume's labels against the window's, which `LabelConfig` sizes in dp. */
    const val LABEL_SCALE = 1.0

    /** The labels lean back this far toward a standing viewer looking down at the volume. The headset settles it. */
    const val LABEL_TILT_DEG = 30.0
}
