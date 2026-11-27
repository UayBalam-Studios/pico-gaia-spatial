package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.plan.Plan

/** One step of setting up the site, as the step card's progress row names it (2026-11-27). */
enum class SetupStepKind {
    FINDING,
    GROUND,
    FIRST_SPOT,
    SECOND_SPOT,
    NAMES,
    MARKER_A,
    MARKER_B,
    CORNER_1,
    CORNER_2,
    SIDE,
}

/** The steps of the set-up under way, and which one is current. */
data class SetupProgress(val steps: List<SetupStepKind>, val current: Int)

/**
 * The step card's progress row (headset feedback, 2026-11-27: setting the markers was confusing), so the user always sees how many
 * steps there are and which one they're on. The ground check comes first unless the steps began from an aligned plan (Re-align,
 * Change markers), and naming the markers comes last for new ones. Null once aligned. Pure.
 */
object SetupSteps {
    fun of(align: AlignState, plan: Plan): SetupProgress? =
        when (val step = align.step) {
            AlignStep.NotStarted, AlignStep.Aligned -> null
            AlignStep.LoadingAnchors -> SetupProgress(listOf(SetupStepKind.FINDING), 0)
            AlignStep.GroundCheck ->
                if (align.groundCheckFromAligned) {
                    SetupProgress(listOf(SetupStepKind.GROUND), 0)
                } else {
                    SetupProgress(listOf(SetupStepKind.GROUND) + flow(purposeFor(plan)), 0)
                }
            is AlignStep.PinchA -> at(align, step.purpose, 0)
            is AlignStep.PinchB -> at(align, step.purpose, 1)
            is AlignStep.Labels -> at(align, PinchPurpose.NEW_MARKERS, 2)
            AlignStep.SideOffer -> {
                val steps = prefix(align) + flow(PinchPurpose.CORNERS) + SetupStepKind.SIDE
                SetupProgress(steps, steps.size - 1)
            }
        }

    /** What the taps after a first visit's ground check are for: the markers, else the boundary's corners, else new markers. */
    private fun purposeFor(plan: Plan): PinchPurpose =
        when {
            plan.site.hasMarkers -> PinchPurpose.MARKERS
            plan.plot.hasBoundary -> PinchPurpose.CORNERS
            else -> PinchPurpose.NEW_MARKERS
        }

    private fun at(align: AlignState, purpose: PinchPurpose, index: Int): SetupProgress {
        val before = prefix(align)
        return SetupProgress(before + flow(purpose), before.size + index)
    }

    private fun prefix(align: AlignState): List<SetupStepKind> = if (align.fromAligned) emptyList() else listOf(SetupStepKind.GROUND)

    private fun flow(purpose: PinchPurpose): List<SetupStepKind> =
        when (purpose) {
            PinchPurpose.NEW_MARKERS -> listOf(SetupStepKind.FIRST_SPOT, SetupStepKind.SECOND_SPOT, SetupStepKind.NAMES)
            PinchPurpose.MARKERS -> listOf(SetupStepKind.MARKER_A, SetupStepKind.MARKER_B)
            PinchPurpose.CORNERS, PinchPurpose.FIT -> listOf(SetupStepKind.CORNER_1, SetupStepKind.CORNER_2)
        }
}
