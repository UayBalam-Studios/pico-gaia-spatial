package com.uaybalam.gaia.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController

/**
 * Ends typing: hides the system keyboard and drops the field's focus. On PICO OS 6 the keyboard is its own panel, and it stayed up
 * after Done or Apply while the field kept its focus, so every field and its Apply button call this when they're done.
 */
@Composable
fun rememberDismissKeyboard(): () -> Unit {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    return remember(focus, keyboard) {
        {
            keyboard?.hide()
            focus.clearFocus(force = true)
        }
    }
}
