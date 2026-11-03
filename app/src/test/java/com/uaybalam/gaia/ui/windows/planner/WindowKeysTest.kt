package com.uaybalam.gaia.ui.windows.planner

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** §5.5's window shortcuts. */
class WindowKeysTest {
    @Test
    fun `arrows nudge and R rotates`() {
        assertEquals(WindowShortcut.NUDGE_FORWARD, WindowKeys.shortcut(KeyEvent.KEYCODE_DPAD_UP, ctrl = false, shift = false))
        assertEquals(WindowShortcut.NUDGE_LEFT, WindowKeys.shortcut(KeyEvent.KEYCODE_DPAD_LEFT, ctrl = false, shift = true))
        assertEquals(WindowShortcut.ROTATE_CW, WindowKeys.shortcut(KeyEvent.KEYCODE_R, ctrl = false, shift = false))
        assertEquals(WindowShortcut.ROTATE_CCW, WindowKeys.shortcut(KeyEvent.KEYCODE_R, ctrl = false, shift = true))
        assertNull(WindowKeys.shortcut(KeyEvent.KEYCODE_R, ctrl = true, shift = false))
    }

    @Test
    fun `control keys duplicate, undo and redo`() {
        assertEquals(WindowShortcut.DUPLICATE, WindowKeys.shortcut(KeyEvent.KEYCODE_D, ctrl = true, shift = false))
        assertNull(WindowKeys.shortcut(KeyEvent.KEYCODE_D, ctrl = false, shift = false))
        assertEquals(WindowShortcut.UNDO, WindowKeys.shortcut(KeyEvent.KEYCODE_Z, ctrl = true, shift = false))
        assertEquals(WindowShortcut.REDO, WindowKeys.shortcut(KeyEvent.KEYCODE_Z, ctrl = true, shift = true))
        assertNull(WindowKeys.shortcut(KeyEvent.KEYCODE_Z, ctrl = false, shift = false))
    }

    @Test
    fun `delete, backspace and escape`() {
        assertEquals(WindowShortcut.DELETE, WindowKeys.shortcut(KeyEvent.KEYCODE_FORWARD_DEL, ctrl = false, shift = false))
        assertEquals(WindowShortcut.DELETE, WindowKeys.shortcut(KeyEvent.KEYCODE_DEL, ctrl = false, shift = false))
        assertEquals(WindowShortcut.CANCEL, WindowKeys.shortcut(KeyEvent.KEYCODE_ESCAPE, ctrl = false, shift = false))
        assertNull(WindowKeys.shortcut(KeyEvent.KEYCODE_A, ctrl = false, shift = false))
    }
}
