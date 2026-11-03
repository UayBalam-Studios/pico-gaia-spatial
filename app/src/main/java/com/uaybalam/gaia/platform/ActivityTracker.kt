package com.uaybalam.gaia.platform

import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Bundle
import java.lang.ref.WeakReference

/** Remembers the most recently started Activity so container and link calls can use an Activity context. */
class ActivityTracker : Application.ActivityLifecycleCallbacks {
    private var current: WeakReference<Activity>? = null

    fun contextOr(fallback: Context): Context = current?.get() ?: fallback

    /** The most recently started Activity, if it's still alive: the system picker registers on it (FR-37). */
    fun activity(): Activity? = current?.get()

    override fun onActivityStarted(activity: Activity) {
        current = WeakReference(activity)
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (current?.get() === activity) current = null
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivityStopped(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
