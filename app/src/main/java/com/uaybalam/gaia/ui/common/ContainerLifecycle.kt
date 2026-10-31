package com.uaybalam.gaia.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.uaybalam.gaia.log.GaiaLog

/**
 * Emits `lifecycle container=<name> state=foreground|background` from the container's lifecycle owner (SP-11).
 * [onShown] runs when the content enters composition and [onGone] when it leaves, which is how a closed container
 * (by the user, the app or the system) is noticed; [onForeground] and [onBackground] follow the lifecycle's start and
 * stop.
 */
@Composable
fun ContainerLifecycle(
    container: String,
    onShown: () -> Unit = {},
    onGone: () -> Unit = {},
    onForeground: () -> Unit = {},
    onBackground: () -> Unit = {},
) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, container) {
        onShown()
        val observer =
            LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        GaiaLog.evt("lifecycle", "container" to container, "state" to "foreground")
                        onForeground()
                    }
                    Lifecycle.Event.ON_STOP -> {
                        GaiaLog.evt("lifecycle", "container" to container, "state" to "background")
                        onBackground()
                    }
                    else -> Unit
                }
            }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            onGone()
        }
    }
}
