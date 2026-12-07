package app.mycar.platform

import android.app.Activity
import android.app.Application
import android.os.Bundle

internal class ForegroundActivities : Application.ActivityLifecycleCallbacks {
    private val resumed = mutableSetOf<Activity>()
    private val listeners = mutableSetOf<() -> Unit>()

    fun isForegroundOn(displayId: Int): Boolean = resumed.any { it.display?.displayId == displayId }

    fun observe(listener: () -> Unit): AutoCloseable {
        listeners += listener
        return AutoCloseable { listeners -= listener }
    }

    override fun onActivityResumed(activity: Activity) {
        if (resumed.add(activity)) publish()
    }

    override fun onActivityPaused(activity: Activity) {
        if (resumed.remove(activity)) publish()
    }

    override fun onActivityDestroyed(activity: Activity) {
        if (resumed.remove(activity)) publish()
    }

    private fun publish() = listeners.toList().forEach { it() }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
}
