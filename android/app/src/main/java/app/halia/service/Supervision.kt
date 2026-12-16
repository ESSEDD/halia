package app.halia.service

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import app.halia.BuildConfig
import app.halia.OwnScreens
import app.halia.ServiceSignal
import app.halia.domain.foreground.ForegroundTracker
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * What the accessibility service does with each event: works out which app is on screen, measures
 * it and leaves the rest to [AppGuard]. Exists only while the stored data is in memory.
 */
@ServiceScoped
class Supervision @Inject constructor(
    private val foreground: ForegroundTracker,
    private val screen: ActiveScreen,
    private val events: EventStream,
    private val overlays: ServiceOverlays,
    private val usage: UsageRecorder,
    private val ownScreens: OwnScreens,
    val guard: AppGuard
) {

    private val handler = Handler(Looper.getMainLooper())
    private val recheck = Runnable {
        foreground.onRecheck(screen.app, SystemClock.elapsedRealtime())?.let(::onForeground)
    }

    fun start() {
        events.onlyWindows()
        ownScreens.onChange = ::onOwnScreen
        ownScreens.name?.let(::onOwnScreen)
        // If the service (re)starts while a supervised app is already open, pick it up
        scheduleRecheck()
    }

    fun stop() {
        ownScreens.onChange = null
        handler.removeCallbacksAndMessages(null)
        usage.stop("service destroyed")
        guard.stop()
    }

    fun onEvent(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString().orEmpty()
        when {
            pkg.isEmpty() || ForegroundTracker.isSystem(pkg) -> Unit

            // Its screens come from [OwnScreens], and its overlays do not cover the app
            pkg == foreground.ownPackage -> Unit

            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> onWindow(pkg)

            foreground.isSupervised(pkg) -> onContent(pkg, event)
        }
    }

    fun onScreenOff() {
        usage.stop("screen off")
        guard.onScreenOff()
    }

    fun onSignal(signal: ServiceSignal) {
        // Apps do not always say that they are back after the pause
        if (signal is ServiceSignal.SessionGranted) scheduleRecheck()
        guard.onSignal(signal)
    }

    /** [name] of the screen of Halia in front, or null when it closes. */
    private fun onOwnScreen(name: String?) {
        if (name == null) {
            // What is there now does not always say so
            scheduleRecheck()
            return
        }
        foreground.onOwnScreen(SystemClock.elapsedRealtime())
        usage.stop("Halia screen $name")
        overlays.hideAll()
    }

    private fun onWindow(pkg: String) {
        if (BuildConfig.DEBUG) Log.d("Halia", "window: $pkg")
        val entry = foreground.onWindow(pkg, SystemClock.elapsedRealtime()) { screen.app }
        if (entry != null) onForeground(entry)
        if (entry == null || !foreground.isSupervised(pkg)) scheduleRecheck()
    }

    private fun onContent(pkg: String, event: AccessibilityEvent) {
        val entry = foreground.onContent(pkg, SystemClock.elapsedRealtime()) { screen.app }
        if (foreground.app != pkg) return // only in a floating window
        if (!foreground.isOwnScreenOpen) usage.start(pkg, "content event ${event.eventType}")
        guard.onContent(pkg, event, isEntry = entry != null)
    }

    /** Applies a (verified) foreground app change. */
    private fun onForeground(entry: ForegroundTracker.Entry) {
        val pkg = entry.app
        events.follow(pkg)
        if (foreground.isSupervised(pkg)) {
            usage.start(pkg, "window of $pkg")
        } else {
            usage.stop("foreground is ${usage.diagName(pkg)}")
        }
        guard.onForeground(entry)
    }

    /**
     * App launches can be masked by a launcher event fired during the opening animation.
     * Re-verify the real foreground app shortly after (package name only, two cheap checks).
     */
    private fun scheduleRecheck() {
        handler.removeCallbacks(recheck)
        RECHECK_MS.forEach { handler.postDelayed(recheck, it) }
    }

    private companion object {
        val RECHECK_MS = listOf(500L, 1_500L)
    }
}
