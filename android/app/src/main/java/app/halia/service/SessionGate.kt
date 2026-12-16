package app.halia.service

import android.os.Handler
import android.os.Looper
import app.halia.AppTargets
import app.halia.FocusNow
import app.halia.data.HaliaData
import app.halia.domain.foreground.ForegroundTracker
import app.halia.domain.schedule.FocusRules
import app.halia.domain.session.SessionRules
import app.halia.domain.session.TimeGate
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/**
 * Opens the pause when a supervised app has no session: on entering and when a focus schedule starts. Shows the time left while there is one, and says when it is over.
 */
@ServiceScoped
class SessionGate @Inject constructor(
    data: HaliaData,
    private val protections: Protections,
    private val focusNow: FocusNow,
    private val foreground: ForegroundTracker,
    private val overlays: ServiceOverlays,
    private val pause: PauseOpener,
    private val timeUp: TimeUp
) {

    private val sessions = data.sessions
    private val key = AppTargets::canonicalKey
    private val handler = Handler(Looper.getMainLooper())

    /** The app whose session has a timer set for its end. */
    private var expiringApp: String? = null
    private val expiry = Runnable {
        val pkg = expiringApp ?: return@Runnable
        expiringApp = null
        if (foreground.app == pkg && isGated(pkg) && !sessions.isActive(key(pkg))) {
            timeUp.start(pkg)
        }
    }

    /** The app with a focus schedule coming: one timer at its start, no polling. */
    private var focusApp: String? = null
    private val focusStart = Runnable {
        val pkg = focusApp ?: return@Runnable
        if (foreground.app == pkg) onEntry(pkg)
    }

    /** [pkg] is on screen: let it be, or open the pause. */
    fun onEntry(pkg: String) {
        scheduleFocusStart(pkg)
        val focus = focusNow.on(pkg)
        val entry = TimeGate.onEntry(
            pauseEnabled = protections.hasPause(pkg),
            focusActive = focus != null,
            focusBlocks = focus?.block == true
        )
        when (entry) {
            TimeGate.Entry.FOCUS_BLOCK -> {
                // Total block: no session can be granted during the window
                endSession(pkg)
                pause.open(pkg, focusBlock = true)
            }

            TimeGate.Entry.NOT_GATED -> {
                overlays.timer.hide()
                timeUp.stop()
            }

            TimeGate.Entry.NEEDS_SESSION -> {
                sessions.onReturn(key(pkg))
                when {
                    sessions.isActive(key(pkg)) -> showTimeLeft(pkg)

                    timeUp.isFinishing(pkg) -> timeUp.remind(pkg)

                    else -> {
                        overlays.timer.hide()
                        pause.open(pkg)
                    }
                }
            }
        }
    }

    /** [pkg] is still on screen, maybe after the pause: the time left has to be too. */
    fun onStillOpen(pkg: String) {
        timeUp.remind(pkg)
        if (isGated(pkg) && sessions.isActive(key(pkg)) && !overlays.timer.isShowingFor(pkg)) {
            showTimeLeft(pkg)
        }
    }

    /** The app that was on screen is not there any more. */
    fun onLeft() {
        timeUp.stop()
        handler.removeCallbacks(focusStart)
        cancelExpiry()
    }

    /** The session of [pkg] is over because of the [videos] watched, whatever its time. */
    fun onQuotaReached(pkg: String, videos: Int) {
        endSession(pkg)
        pause.open(pkg, videoQuota = videos)
    }

    fun scheduleExpiry(pkg: String) {
        val check = SessionRules.expiryCheck(
            isOpen = sessions.isOpen(key(pkg)),
            expiryMs = sessions.expiryMs(key(pkg)),
            nowMs = System.currentTimeMillis()
        )
        when (check) {
            // Session without timer: nothing to schedule, it ends when the user leaves the app
            SessionRules.ExpiryCheck.None -> if (expiringApp == pkg) cancelExpiry()

            SessionRules.ExpiryCheck.DueNow -> if (foreground.app == pkg && isGated(pkg)) {
                timeUp.start(pkg)
            }

            is SessionRules.ExpiryCheck.After -> if (expiringApp != pkg) {
                cancelExpiry()
                expiringApp = pkg
                handler.postDelayed(expiry, check.delayMs)
            }
        }
    }

    fun cancelExpiry() {
        handler.removeCallbacks(expiry)
        expiringApp = null
    }

    /** The pause applies if the user enabled it, or a focus window currently covers this app. */
    private fun isGated(pkg: String): Boolean = TimeGate.isGated(
        pauseEnabled = protections.hasPause(pkg),
        focusActive = focusNow.on(pkg) != null
    )

    private fun showTimeLeft(pkg: String) {
        overlays.timer.showFor(pkg)
        scheduleExpiry(pkg)
    }

    private fun endSession(pkg: String) {
        timeUp.stop()
        sessions.end(key(pkg))
        cancelExpiry()
        overlays.timer.hide()
    }

    private fun scheduleFocusStart(pkg: String) {
        handler.removeCallbacks(focusStart)
        val delayMs = FocusRules.boundaryCheckDelay(focusNow.millisUntilNext(pkg)) ?: return
        focusApp = pkg
        handler.postDelayed(focusStart, delayMs)
    }
}
