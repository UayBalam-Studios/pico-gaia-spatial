package com.uaybalam.gaia.core.volume

/** Why the Garden volume closed, as `volume_closed reason` logs it. */
enum class VolumeCloseReason(val evt: String) {
    /** The Settings switch went off. */
    SETTING("setting"),

    /** PlannerWindow closed, so its companion closes too; the switch stays on. */
    PLANNER("planner"),

    /** The garden's Stage opened and minimizing the volume failed, or the volume went while the Stage was open. */
    GARDEN("garden"),

    /** Gaia didn't ask: the volume's own close button, which turns the switch off (the human's answer). */
    USER("user"),

    /** Opening it failed, which turns the switch off too. */
    FAILED("failed"),
}

/** What the Garden volume's host does on the platform. */
sealed interface VolumeCommand {
    /** Opens the volume with its tag; on a volume that's already there it brings it forward. */
    data object Open : VolumeCommand

    data class Close(val reason: VolumeCloseReason) : VolumeCommand

    data object Minimize : VolumeCommand

    data object Restore : VolumeCommand

    /** Turns the Settings switch off, so PlannerWindow widens again. */
    data object SwitchOff : VolumeCommand
}

/** What the host hears. */
sealed interface VolumeEvent {
    data class Switch(val on: Boolean) : VolumeEvent

    /** PlannerWindow's content entered composition. */
    data object PlannerShown : VolumeEvent

    /** PlannerWindow's content left: the window closed. */
    data object PlannerGone : VolumeEvent

    /** The volume's content entered composition. */
    data object Shown : VolumeEvent

    /** The volume's content left: it closed, by Gaia or not. */
    data object Gone : VolumeEvent

    /** The garden's Stage opened (when PlannerWindow minimizes). */
    data object GardenOpened : VolumeEvent

    /** The garden is about to close: restoring works only while a Stage is open. */
    data object GardenClosing : VolumeEvent

    /** The garden's Stage closed. */
    data object GardenClosed : VolumeEvent

    data class Minimized(val ok: Boolean) : VolumeEvent

    data class Restored(val ok: Boolean) : VolumeEvent

    /** The open call threw. */
    data object OpenFailed : VolumeEvent
}

/**
 * The Garden volume's host state. [shown] is the volume's content in composition; [opening] an open asked for and not shown
 * yet; [closing] the reason Gaia gave for a close until the volume is gone; [minimized] minimized for the garden;
 * [closedForGarden] closed for the garden, so it opens again after.
 */
data class VolumeState(
    val switchOn: Boolean = false,
    val plannerUp: Boolean = false,
    val inGarden: Boolean = false,
    val shown: Boolean = false,
    val opening: Boolean = false,
    val closing: VolumeCloseReason? = null,
    val minimized: Boolean = false,
    val closedForGarden: Boolean = false,
) {
    /** The volume belongs on screen: the switch is on, PlannerWindow is up and the garden isn't open. */
    val wanted: Boolean get() = switchOn && plannerUp && !inGarden
}

/** One step: the next state, what to do, and the reason when the volume just closed (`volume_closed`). */
data class VolumeStep(val state: VolumeState, val commands: List<VolumeCommand> = emptyList(), val closed: VolumeCloseReason? = null)

/**
 * When the Garden volume opens, closes, minimizes and restores (after Phase 8): open while the switch is on and PlannerWindow
 * is up; closed when either goes; minimized with PlannerWindow while the garden is open, or closed and opened again after it
 * when minimizing fails; and the switch off when the volume closes without Gaia asking. Pure.
 */
object VolumeRules {
    fun reduce(state: VolumeState, event: VolumeEvent): VolumeStep =
        when (event) {
            is VolumeEvent.Switch -> settle(state.copy(switchOn = event.on))
            VolumeEvent.PlannerShown -> settle(state.copy(plannerUp = true))
            VolumeEvent.PlannerGone -> settle(state.copy(plannerUp = false))
            VolumeEvent.Shown -> shown(state)
            VolumeEvent.Gone -> gone(state)
            VolumeEvent.GardenOpened -> gardenOpened(state)
            is VolumeEvent.Minimized -> minimized(state, event.ok)
            VolumeEvent.GardenClosing ->
                VolumeStep(state, if (state.minimized && state.shown) listOf(VolumeCommand.Restore) else emptyList())
            is VolumeEvent.Restored -> VolumeStep(if (event.ok) state.copy(minimized = false) else state)
            VolumeEvent.GardenClosed -> gardenClosed(state)
            VolumeEvent.OpenFailed ->
                VolumeStep(state.copy(opening = false, switchOn = false), listOf(VolumeCommand.SwitchOff), VolumeCloseReason.FAILED)
        }

    private fun shown(state: VolumeState): VolumeStep {
        val next = state.copy(shown = true, opening = false)
        // A close asked for while it was still opening may have found nothing to close.
        val pending = next.closing
        return if (pending != null) VolumeStep(next, listOf(VolumeCommand.Close(pending))) else settle(next)
    }

    private fun gone(state: VolumeState): VolumeStep {
        val reason = state.closing ?: if (state.inGarden) VolumeCloseReason.GARDEN else VolumeCloseReason.USER
        val next =
            state.copy(
                shown = false,
                opening = false,
                closing = null,
                minimized = false,
                closedForGarden = state.closedForGarden || (reason == VolumeCloseReason.GARDEN && state.switchOn),
                switchOn = state.switchOn && reason != VolumeCloseReason.USER,
            )
        if (reason == VolumeCloseReason.USER) return VolumeStep(next, listOf(VolumeCommand.SwitchOff), reason)
        val settled = settle(next)
        return settled.copy(closed = reason)
    }

    private fun gardenOpened(state: VolumeState): VolumeStep {
        val next = state.copy(inGarden = true)
        return if (state.shown && state.closing == null) VolumeStep(next, listOf(VolumeCommand.Minimize)) else VolumeStep(next)
    }

    private fun minimized(state: VolumeState, ok: Boolean): VolumeStep =
        if (ok) {
            VolumeStep(state.copy(minimized = true))
        } else {
            val next = state.copy(closing = VolumeCloseReason.GARDEN, closedForGarden = true)
            VolumeStep(next, listOf(VolumeCommand.Close(VolumeCloseReason.GARDEN)))
        }

    private fun gardenClosed(state: VolumeState): VolumeStep {
        val next = state.copy(inGarden = false, closedForGarden = false)
        if (!state.minimized) return settle(next)
        // Restoring before the close failed: opening with the tag brings the minimized volume forward.
        val forward = next.copy(minimized = false)
        return if (forward.wanted) VolumeStep(forward, listOf(VolumeCommand.Open)) else settle(forward)
    }

    private fun settle(state: VolumeState): VolumeStep {
        val present = state.shown || state.opening
        return when {
            state.wanted && !present -> VolumeStep(state.copy(opening = true), listOf(VolumeCommand.Open))
            !state.wanted && !state.inGarden && present && state.closing == null -> {
                val reason = if (!state.switchOn) VolumeCloseReason.SETTING else VolumeCloseReason.PLANNER
                VolumeStep(state.copy(closing = reason), listOf(VolumeCommand.Close(reason)))
            }
            else -> VolumeStep(state)
        }
    }
}
