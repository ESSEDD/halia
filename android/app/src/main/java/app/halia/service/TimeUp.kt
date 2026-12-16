package app.halia.service

import android.accessibilityservice.AccessibilityService
import app.halia.AppTargets
import app.halia.Recorder
import app.halia.ServiceSignal
import app.halia.ServiceSignals
import app.halia.SupervisedApps
import app.halia.data.HaliaData
import app.halia.domain.foreground.ForegroundTracker
import app.halia.domain.history.HistoryEvent
import app.halia.domain.history.Stop
import app.halia.domain.pause.PauseRules
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * The time chosen ran out with the app on screen. What is being watched is not cut: until the app
 * is left there is only a notice, and the next time it opens there is a pause again.
 */
@ServiceScoped
class TimeUp @Inject constructor(
    private val service: AccessibilityService,
    private val data: HaliaData,
    private val supervised: SupervisedApps,
    private val foreground: ForegroundTracker,
    private val overlays: ServiceOverlays,
    private val recorder: Recorder,
    private val signals: ServiceSignals
) {

    /** The app that is being finished calmly. */
    private var finishing: String? = null

    init {
        overlays.timeUp.onMore = ::goOn
        overlays.timeUp.onLeave = {
            stop()
            service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        }
    }

    fun isFinishing(pkg: String): Boolean = finishing == pkg

    fun start(pkg: String) {
        if (isFinishing(pkg)) return
        finishing = pkg
        overlays.timer.hide()
        // Over a screen of Halia it would be in the way: there is a reminder on going back
        if (foreground.isOwnScreenOpen) return
        val minutes = data.sessions.minutes(AppTargets.canonicalKey(pkg))
        overlays.timeUp.showCard(supervised.displayName(pkg), minutes)
    }

    /** Still in [pkg]: the notice has to be there too. */
    fun remind(pkg: String) {
        if (isFinishing(pkg) && !overlays.timeUp.isShowing) {
            overlays.timeUp.showChip(supervised.displayName(pkg))
        }
    }

    /** The app was left, or there is time again. */
    fun stop() {
        finishing = null
        overlays.timeUp.hide()
    }

    fun onOrientationChanged() {
        finishing?.let { overlays.timeUp.onOrientationChanged(supervised.displayName(it)) }
    }

    private fun goOn() {
        val pkg = finishing ?: return
        val key = AppTargets.canonicalKey(pkg)
        val minutes = PauseRules.SHORT_MINUTES
        stop()
        if (AppTargets.hasQuota(key)) data.sessions.resetExtraRounds(key)
        data.sessions.startTimed(key, minutes)
        recorder.record(pkg) { app, at -> HistoryEvent.WentIn(app, at, Stop.TIME_UP, minutes) }
        overlays.timer.showFor(pkg)
        signals.send(ServiceSignal.SessionGranted(pkg))
    }
}
