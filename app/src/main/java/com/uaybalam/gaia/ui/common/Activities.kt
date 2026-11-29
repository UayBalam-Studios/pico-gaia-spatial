package com.uaybalam.gaia.ui.common

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper

/**
 * The Activity a container's content runs in. Its `isChangingConfigurations` tells a relaunch (the window's width or the language
 * changing) from a close.
 */
tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
