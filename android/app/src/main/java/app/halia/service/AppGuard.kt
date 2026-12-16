package app.halia.service

import android.content.res.Configuration
import android.view.accessibility.AccessibilityEvent
import app.halia.AppTargets
import app.halia.ServiceSignal
import app.halia.SupervisedApps
import app.halia.data.HaliaData
import app.halia.domain.foreground.ForegroundTracker
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** Applies to the app on screen the protections it has: the pause, Reels and Shorts, TikTok. */
@ServiceScoped
class AppGuard @Inject constructor(
    private val data: HaliaData,
    private val supervised: SupervisedApps,
    private val overlays: ServiceOverlays,
    private val gate: SessionGate,
    private val timeUp: TimeUp,
    private val shortForm: ShortFormGuard,
    private val tikTok: TikTokGuard
) {

    fun onForeground(entry: ForegroundTracker.Entry) {
        val pkg = entry.app
        if (entry.isNew && entry.previous in supervised) {
            data.sessions.markLeft(AppTargets.canonicalKey(entry.previous))
        }
        if (pkg !in supervised) {
            overlays.hideAll()
            gate.onLeft()
            shortForm.reset()
            return
        }
        if (entry.isNew) {
            gate.onLeft()
            overlays.hideBlockers()
            shortForm.reset()
            if (AppTargets.isTikTok(pkg)) tikTok.onEntered(pkg)
        }
        gate.onEntry(pkg)
        shortForm.scan(pkg, force = true)
    }

    /** Something changes inside [pkg]. [isEntry]: it was not known to be on screen. */
    fun onContent(pkg: String, event: AccessibilityEvent, isEntry: Boolean) {
        if (isEntry) gate.onEntry(pkg) else gate.onStillOpen(pkg)
        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                shortForm.onClick(pkg, event)
                shortForm.scan(pkg, force = false)
            }

            AccessibilityEvent.TYPE_VIEW_SCROLLED ->
                if (AppTargets.isTikTok(pkg)) {
                    tikTok.onScroll(pkg, event)
                } else {
                    shortForm.onScroll(pkg, event)
                }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> shortForm.scan(pkg, force = false)
        }
    }

    fun onSignal(signal: ServiceSignal) {
        when (signal) {
            is ServiceSignal.SessionGranted -> {
                if (AppTargets.isTikTok(signal.app)) tikTok.onSessionGranted()
                gate.scheduleExpiry(signal.app)
            }

            ServiceSignal.IndicatorStyleChanged -> overlays.timer.hide()

            ServiceSignal.SessionsCleared -> {
                gate.cancelExpiry()
                overlays.timer.hide()
            }
        }
    }

    fun onConfigurationChanged(config: Configuration) {
        overlays.timer.onOrientationChanged()
        timeUp.onOrientationChanged()
        if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            overlays.hideBlockers()
        } else {
            shortForm.rescan()
        }
    }

    fun onInterrupt() = overlays.hideAll()

    fun onScreenOff() {
        data.sessions.endAll()
        overlays.hideAll()
        gate.onLeft()
        shortForm.reset()
    }

    /** Ends for good, with the service. */
    fun stop() {
        gate.onLeft()
        shortForm.stop()
        overlays.hideAll()
    }
}
