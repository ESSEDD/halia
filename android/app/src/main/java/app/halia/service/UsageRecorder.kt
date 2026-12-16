package app.halia.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import app.halia.Recorder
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
    private val goal: GoalNotice
) {

    private val handler = Handler(Looper.getMainLooper())
    private var measured: String? = null
    private var startMs: Long = 0L

    private val everyMinute = object : Runnable {
        override fun run() {
            val pkg = measured ?: return
            // Never trust the last event blindly: confirm (package name only, once a minute) that
            // the measured app is really still on screen. Otherwise a missed exit event (PiP,
            // mini-player, background notification) keeps counting for hours.
            val active = screen.app
            if (active != pkg && active != service.packageName) {
                // The last minute can't be attributed reliably: discard it rather than guess
                stop(record = false)
                return
            }
            goal.onUsed(pkg, flush())
            handler.postDelayed(this, CHUNK_MS)
        }
    }

    fun start(pkg: String) {
        if (measured == pkg) return
        stop()
        measured = pkg
        startMs = SystemClock.elapsedRealtime()
        handler.postDelayed(everyMinute, CHUNK_MS)
    }

    /** Ends the current measuring run; [record] = false discards what is not recorded yet. */
    fun stop(record: Boolean = true) {
        if (measured == null) return
        if (record) flush()
        measured = null
        handler.removeCallbacks(everyMinute)
    }

    /** Records the time since the last flush, in seconds, and keeps measuring. */
    private fun flush(): Int {
        val pkg = measured ?: return 0
        val now = SystemClock.elapsedRealtime()
        // Chunks are flushed every minute, so anything much longer means the process was frozen
        // or the timer stalled: cap it instead of inventing time.
        val flush = UsageMeter.flush(elapsedMs = now - startMs)
        val seconds = flush.recordedSeconds
        if (seconds > 0) {
            recorder.record(pkg) { app, atMs ->
                HistoryEvent.Usage(app, atMs - seconds * 1_000L, seconds)
            }
        }
        startMs = now - flush.carryMs
        return seconds
    }

    private companion object {
        const val CHUNK_MS = 60_000L
    }
}
