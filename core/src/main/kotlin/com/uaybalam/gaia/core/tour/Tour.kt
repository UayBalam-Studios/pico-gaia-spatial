package com.uaybalam.gaia.core.tour

/** The two guided tours: PlannerWindow's, and the garden's in the dock. */
enum class TourId(val key: String) {
    WINDOW("window"),
    GARDEN("garden"),
}

/**
 * A control a step points at. `:app` tags the composable with it (its bounds feed the spotlight); a step without a target, or whose
 * target isn't on screen, shows its card in the middle.
 */
enum class TourTarget {
    // PlannerWindow.
    PLAN_NAME,
    PLOT_CHIP,
    UNDO_REDO,
    ADD_ITEMS,
    SHOPPING,
    PLANS,
    SETTINGS,
    GO_TO_GARDEN,
    MAIN_AREA,
    VIEW_TOOLBAR,
    INSPECTOR,
    FOOTER,

    // The dock.
    DOCK_PIN,
    DOCK_LEAVE,
    DOCK_ALIGN_CHIP,
    DOCK_UNDO_REDO,
    DOCK_CONTENT,
    DOCK_MAP,
    RAIL_ADD,
    RAIL_SELECT,
    RAIL_MEASURE,
    RAIL_BOUNDARY,
    RAIL_PINS,
    RAIL_SUN,
    RAIL_SITE,
}

/**
 * The ways of acting a step's card shows, each with its own icon and words. A card shows at most one line per input, the hand's first
 * and the controller's beside it, so neither is left out (the human, 2026-11-24: the pinch tips had replaced the controller's).
 */
enum class ControlKind {
    /** Look at a button and pinch thumb and index finger: the welcome cards say it first, so the very first press is clear. */
    PINCH,

    /** Point a controller at it and pull the trigger: [PINCH]'s counterpart. */
    TRIGGER,

    /** Pinch, hold and move the hand to drag. */
    DRAG,

    /** Hold a controller's trigger and move it: [DRAG]'s counterpart. */
    TRIGGER_DRAG,

    /** The step's buttons work from where the user stands ("Place here", "Corner at my feet"). */
    FEET,
}

/** Something the user did that a "try it" step waits for. `:app` turns pane, tool and alignment changes into these. */
enum class TourSignal {
    PLANS_OPENED,
    PLOT_OPENED,
    ADD_OPENED,
    SHOPPING_OPENED,
    SETTINGS_OPENED,
    ALIGNED,
    TOOL_ADD,
    TOOL_SELECT,
    TOOL_MEASURE,
    TOOL_BOUNDARY,
    TOOL_PINS,
    TOOL_SUN,
    TOOL_SITE,

    /** The practice card's target was tapped: a pinch, a trigger pull or a click. */
    PRACTICE_TAP,

    /** The practice card's slider was dragged to its end. */
    PRACTICE_DRAG,
}

/**
 * Something a card lets the user try on the card itself, before any real control: a pinch on a target, or a pinch and drag along a
 * slider (the human's ask, 2026-11-24: onboarding with support for the pinch input). Each finishes its step with [signal].
 */
enum class TourPractice(val signal: TourSignal) {
    TAP(TourSignal.PRACTICE_TAP),
    DRAG(TourSignal.PRACTICE_DRAG),
}

/** What has to be true for a step to apply; a step whose conditions don't hold is passed over. */
enum class TourCondition {
    /** PlannerWindow shows its main area (the 3D preview or the 2D map). */
    MAIN_AREA,

    /** The 3D preview is in the Garden volume beside a narrow PlannerWindow. */
    VOLUME,

    /** The garden's plan isn't aligned with both markers yet. */
    NOT_ALIGNED,
}

/** What the app does as a step begins, so the step has something to show. */
enum class TourEffect {
    /** The Inspector goes back to Summary. */
    SHOW_SUMMARY,
}

/** How a step's card is laid out: a callout beside its target, or a wider card in the middle. */
enum class TourLayout {
    CALLOUT,
    CENTER,

    /** The middle card with the full controls guide. */
    CONTROLS,
}

/**
 * One step: its id (the strings' key and the EVT `step`), the control it points at, the controls its card shows, the signal that
 * finishes it early ("try it"), the conditions it needs, what the app does as it begins, and what the card lets the user practice.
 * A practice step waits for its practice's signal. Pure.
 */
data class TourStep(
    val id: String,
    val target: TourTarget? = null,
    val controls: List<ControlKind> = emptyList(),
    val await: TourSignal? = null,
    val requires: Set<TourCondition> = emptySet(),
    val effect: TourEffect? = null,
    val layout: TourLayout = if (target == null) TourLayout.CENTER else TourLayout.CALLOUT,
    val practice: TourPractice? = null,
) {
    fun appliesIn(context: Set<TourCondition>): Boolean = context.containsAll(requires)
}

/** A running tour: which one and the step index in its full list. */
data class TourState(val tour: TourId, val index: Int) {
    val steps: List<TourStep> get() = Tours.steps(tour)

    val step: TourStep get() = steps[index]

    /** This step's place among the steps that apply now, from 1, and how many apply. */
    fun position(context: Set<TourCondition>): Pair<Int, Int> {
        val shown = steps.withIndex().filter { (i, s) -> i == index || s.appliesIn(context) }
        return (shown.indexOfFirst { it.index == index } + 1) to shown.size
    }

    val isFirst: Boolean get() = index == 0

    val isLast: Boolean get() = index == steps.lastIndex
}

/** How a tour ended. */
enum class TourEnd(val key: String) {
    /** Next on the last step. */
    FINISHED("finished"),

    /** Skip tour, or "Not now" on the first card. */
    SKIPPED("skipped"),

    /** Another tour started, or the window tour's window went away for the garden. */
    REPLACED("replaced"),
}
