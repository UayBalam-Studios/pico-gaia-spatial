package com.uaybalam.gaia.ui.windows.planner

import android.view.KeyEvent

/** What a key does in PlannerWindow (§5.5). */
enum class WindowShortcut {
    NUDGE_FORWARD,
    NUDGE_BACK,
    NUDGE_LEFT,
    NUDGE_RIGHT,
    ROTATE_CW,
    ROTATE_CCW,
    DUPLICATE,
    DELETE,
    UNDO,
    REDO,
    CANCEL,
}

/** §5.5's keyboard column for the window, from an Android key code and its modifiers. */
object WindowKeys {
    fun shortcut(keyCode: Int, ctrl: Boolean, shift: Boolean): WindowShortcut? =
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> WindowShortcut.NUDGE_FORWARD.unless(ctrl)
            KeyEvent.KEYCODE_DPAD_DOWN -> WindowShortcut.NUDGE_BACK.unless(ctrl)
            KeyEvent.KEYCODE_DPAD_LEFT -> WindowShortcut.NUDGE_LEFT.unless(ctrl)
            KeyEvent.KEYCODE_DPAD_RIGHT -> WindowShortcut.NUDGE_RIGHT.unless(ctrl)
            KeyEvent.KEYCODE_R -> (if (shift) WindowShortcut.ROTATE_CCW else WindowShortcut.ROTATE_CW).unless(ctrl)
            KeyEvent.KEYCODE_D -> if (ctrl && !shift) WindowShortcut.DUPLICATE else null
            KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.KEYCODE_DEL -> WindowShortcut.DELETE.unless(ctrl)
            KeyEvent.KEYCODE_Z -> if (!ctrl) null else if (shift) WindowShortcut.REDO else WindowShortcut.UNDO
            KeyEvent.KEYCODE_ESCAPE -> WindowShortcut.CANCEL
            else -> null
        }

    private fun WindowShortcut.unless(ctrl: Boolean): WindowShortcut? = if (ctrl) null else this
}
