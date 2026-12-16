package app.halia

import android.app.Activity
import android.app.Application
import android.os.Bundle
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells the accessibility service when one of Halia's screens is in front. They run in the same
 * process, so it comes from their lifecycle: Android can merge the window events of two apps that
 * open one after the other, and then nobody would say that the pause is there.
 */
@Singleton
class OwnScreens @Inject constructor() : Application.ActivityLifecycleCallbacks {

    /** The name of the screen in front, or null when it is no longer there. */
    var onChange: ((String?) -> Unit)? = null

    private var open: Activity? = null

    val name: String? get() = open?.javaClass?.simpleName

    override fun onActivityResumed(activity: Activity) {
        open = activity
        onChange?.invoke(name)
    }

    override fun onActivityPaused(activity: Activity) {
        if (open !== activity) return
        open = null
        onChange?.invoke(null)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
