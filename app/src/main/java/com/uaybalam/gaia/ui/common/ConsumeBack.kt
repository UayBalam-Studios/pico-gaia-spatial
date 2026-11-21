package com.uaybalam.gaia.ui.common

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.uaybalam.gaia.log.GaiaLog

/**
 * Takes the Back key while this composable is shown. PICO OS 6 sends the controllers' B and Y as `KEYCODE_BACK` (seen on the
 * headset, 2026-11-21), and an activity finishes on Back by default, which closed the garden whenever B or Y was pressed. [onBack]
 * runs instead (`back_pressed where`). activity-compose's `BackHandler` isn't on the compile classpath, so this registers an
 * `OnBackPressedCallback` on the hosting `ComponentActivity`.
 */
@Composable
fun ConsumeBack(where: String, onBack: () -> Unit = {}) {
    val activity = LocalContext.current.findComponentActivity() ?: return
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(activity) {
        val callback =
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    GaiaLog.evt("back_pressed", "where" to where)
                    latest()
                }
            }
        activity.onBackPressedDispatcher.addCallback(callback)
        onDispose { callback.remove() }
    }
}

private tailrec fun Context.findComponentActivity(): ComponentActivity? =
    when (this) {
        is ComponentActivity -> this
        is ContextWrapper -> baseContext.findComponentActivity()
        else -> null
    }
