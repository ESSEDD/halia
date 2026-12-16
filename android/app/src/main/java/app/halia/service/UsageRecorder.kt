package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.halia.DiagLog
import app.halia.Recorder
import app.halia.SupervisedApps
import app.halia.domain.history.HistoryEvent
import app.halia.domain.usage.UsageMeter
import dagger.hilt.android.scopes.ServiceScoped
import javax.inject.Inject

/** Measures how long each supervised app is really on screen, and records it every minute. */
@ServiceScoped
class UsageRecorder @Inject constructor(
    private val service: AccessibilityService,
    private val screen: ActiveScreen,
    private val recorder: Recorder,
    private val supervised: SupervisedApps,
    private val goal: GoalNotice
) {

    private val handler = Handler(Looper.getMainLooper())
    private var measured: String? = null
    private var startMs: Long = 0L

    /** Seconds recorded in the current measuring run (for the diagnostic log only). */
    private var runSeconds: Int = 0

    private val everyMinute = object : Runnable {
        override fun run() {
            val pkg = measured ?: return
            // Never trust the last event blindly: confirm (package name only, once a minute) that
            // the measured app is really still on screen. Otherwise a missed exit event (PiP,
            // mini-player, background notification) keeps counting for hours.
            val active = screen.app
            if (active != pkg && active != service.packageName) {
                // The last minute can't be attributed reliably: discard it rather than guess
                stop("verify: foreground is ${diagName(active)}", record = false)
                return
            }
            goal.onUsed(pkg, flush())
            handler.postDelayed(this, CHUNK_MS)
        }
    }

    fun start(pkg: String, reason: String) {
        if (measured == pkg) return
        stop("switch to $pkg")
        measured = pkg
        startMs = SystemClock.elapsedRealtime()
        runSeconds = 0
        DiagLog.log(service, "START $pkg ($reason)")
        handler.postDelayed(everyMinute, CHUNK_MS)
    }

    /** Ends the current measuring run; [record] = false discards what is not recorded yet. */
    fun stop(reason: String, record: Boolean = true) {
        val pkg = measured ?: return
        if (record) flush()
        val discarded = if (record) "" else ", last chunk discarded"
        DiagLog.log(service, "STOP  $pkg after ${runSeconds}s ($reason$discarded)")
        measured = null
        handler.removeCallbacks(everyMinute)
    }

    /** For the diagnostic log: supervised apps by name, anything else anonymised (privacy). */
    fun diagName(pkg: String?): String = when {
        pkg == null -> "none"
        pkg in supervised -> pkg
        else -> "other app"
    }

    /** Records the time since the last flush, in seconds, and keeps measuring. */
    private fun flush(): Int {
        val pkg = measured ?: return 0
        val now = SystemClock.elapsedRealtime()
        // Chunks are flushed every minute, so anything much longer means the process was frozen
        // or the timer stalled: cap it instead of inventing time, and leave a trace.
        val flush = UsageMeter.flush(elapsedMs = now - startMs)
        if (flush.capped) {
            DiagLog.log(
                service,
                "CAP   $pkg chunk ${flush.measuredSeconds}s -> ${UsageMeter.MAX_CHUNK_SEC}s"
            )
        }
        val seconds = flush.recordedSeconds
        if (seconds > 0) {
            recorder.record(pkg) { app, atMs ->
                HistoryEvent.Usage(app, atMs - seconds * 1_000L, seconds)
            }
        }
        runSeconds += seconds
        startMs = now - flush.carryMs
        return seconds
    }

    private companion object {
        const val CHUNK_MS = 60_000L
    }
}
