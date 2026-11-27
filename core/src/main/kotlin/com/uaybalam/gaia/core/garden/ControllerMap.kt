package com.uaybalam.gaia.core.garden

import com.uaybalam.gaia.core.config.ControllerConfig
import kotlin.math.abs
import kotlin.math.max

/** What a controller button or stick asks the garden to do (`pad_command cmd`). */
enum class PadCommand(val evt: String) {
    TURN_LEFT("turn_left"),
    TURN_RIGHT("turn_right"),
    TURN_QUARTER("turn_quarter"),
    RAISE("raise"),
    LOWER("lower"),
    NUDGE_FORWARD("nudge_forward"),
    NUDGE_BACK("nudge_back"),
    NUDGE_LEFT("nudge_left"),
    NUDGE_RIGHT("nudge_right"),

    /** A: places the armed item in front of the user, or starts moving the selected one. */
    PRIMARY("primary"),

    /** B: lets the selected item go, ends a tool's mode, or steps back in the site set-up. */
    CANCEL("cancel"),
    DUPLICATE("duplicate"),
    DELETE("delete"),
    BRING_HERE("bring_here"),
    UNDO("undo"),
    REDO("redo"),

    /** Left stick pressed: hides the plan, or shows it again (2026-11-27). */
    HIDE_PLAN("hide_plan"),

    /** Right stick pressed: brings the dock to the user's front-left (2026-11-27). */
    CALL_DOCK("call_dock"),
}

/**
 * The garden's controller mapping (the tester's, 2026-11-21: A, B, X and Y with the triggers), pure. The right controller aims, and
 * its trigger selects and places through the system's ray. The left trigger and the left grip are held as modifiers:
 *
 * | Button | Alone | Left trigger held | Left grip held |
 * | --- | --- | --- | --- |
 * | A | [PadCommand.PRIMARY] (move, or place the picked item) | duplicate | raise |
 * | B | [PadCommand.CANCEL] (let go, cancel, back) | delete | lower |
 * | X | turn 15° left | undo | turn 90° |
 * | Y | turn 15° right | redo | bring here |
 *
 * The right thumbstick nudges in the direction it's pushed. Pressing a stick in (2026-11-27): the left one hides the plan or shows
 * it again ([PadCommand.HIDE_PLAN]), the right one brings the dock ([PadCommand.CALL_DOCK]), whatever modifier is held; a stick
 * pressed while it's pushed over still nudges. Buttons act once per press, with the modifiers held at that moment. The
 * stick acts when pushed past [ControllerConfig.STICK_ON] along its main axis, repeats while held after
 * [ControllerConfig.REPEAT_DELAY_MS], and counts as let go below [ControllerConfig.STICK_OFF]. Up is +y. Allocates nothing on a frame
 * with no command.
 */
class ControllerMap {
    private var lastA = false
    private var lastB = false
    private var lastX = false
    private var lastY = false
    private var lastLeftStick = false
    private var lastRightStick = false
    private var stick = NONE
    private var nextRepeatMs = 0L

    fun update(
        a: Boolean,
        b: Boolean,
        x: Boolean,
        y: Boolean,
        leftTrigger: Boolean,
        leftGrip: Boolean,
        stickX: Double,
        stickY: Double,
        nowMs: Long,
        leftStickPress: Boolean = false,
        rightStickPress: Boolean = false,
    ): List<PadCommand> {
        var out: MutableList<PadCommand>? = null
        fun add(command: PadCommand) {
            (out ?: ArrayList<PadCommand>(2).also { out = it }).add(command)
        }
        val modifier = if (leftTrigger) TRIGGER else if (leftGrip) GRIP else PLAIN
        if (a && !lastA) add(pick(modifier, PadCommand.PRIMARY, PadCommand.DUPLICATE, PadCommand.RAISE))
        if (b && !lastB) add(pick(modifier, PadCommand.CANCEL, PadCommand.DELETE, PadCommand.LOWER))
        if (x && !lastX) add(pick(modifier, PadCommand.TURN_LEFT, PadCommand.UNDO, PadCommand.TURN_QUARTER))
        if (y && !lastY) add(pick(modifier, PadCommand.TURN_RIGHT, PadCommand.REDO, PadCommand.BRING_HERE))
        if (leftStickPress && !lastLeftStick) add(PadCommand.HIDE_PLAN)
        if (rightStickPress && !lastRightStick) add(PadCommand.CALL_DOCK)
        lastA = a
        lastB = b
        lastX = x
        lastY = y
        lastLeftStick = leftStickPress
        lastRightStick = rightStickPress
        stickCommand(stickX, stickY, nowMs)?.let(::add)
        return out ?: emptyList()
    }

    private fun pick(modifier: Int, plain: PadCommand, trigger: PadCommand, grip: PadCommand): PadCommand =
        when (modifier) {
            TRIGGER -> trigger
            GRIP -> grip
            else -> plain
        }

    /** The stick's nudge this frame: on a new push, or as a repeat while it's held. */
    private fun stickCommand(sx: Double, sy: Double, nowMs: Long): PadCommand? {
        val magnitude = max(abs(sx), abs(sy))
        if (stick != NONE && magnitude < ControllerConfig.STICK_OFF) {
            stick = NONE
            return null
        }
        if (magnitude < ControllerConfig.STICK_ON) return if (stick != NONE) repeat(nowMs) else null
        val direction = if (abs(sx) >= abs(sy)) (if (sx < 0) LEFT else RIGHT) else (if (sy > 0) UP else DOWN)
        if (direction != stick) {
            stick = direction
            nextRepeatMs = nowMs + ControllerConfig.REPEAT_DELAY_MS
            return nudge(direction)
        }
        return repeat(nowMs)
    }

    private fun repeat(nowMs: Long): PadCommand? {
        if (nowMs < nextRepeatMs) return null
        nextRepeatMs = nowMs + ControllerConfig.REPEAT_MS
        return nudge(stick)
    }

    private fun nudge(direction: Int): PadCommand =
        when (direction) {
            LEFT -> PadCommand.NUDGE_LEFT
            RIGHT -> PadCommand.NUDGE_RIGHT
            UP -> PadCommand.NUDGE_FORWARD
            else -> PadCommand.NUDGE_BACK
        }

    /** Forgets what was held, as when the garden opens: a button already down doesn't count as a new press. */
    fun reset(a: Boolean = false, b: Boolean = false, x: Boolean = false, y: Boolean = false) {
        lastA = a
        lastB = b
        lastX = x
        lastY = y
        lastLeftStick = false
        lastRightStick = false
        stick = NONE
    }

    private companion object {
        const val PLAIN = 0
        const val TRIGGER = 1
        const val GRIP = 2
        const val NONE = 0
        const val LEFT = 1
        const val RIGHT = 2
        const val UP = 3
        const val DOWN = 4
    }
}
