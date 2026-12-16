package app.halia.pause

import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import app.halia.AppTargets
import app.halia.Recorder
import app.halia.ServiceSignal
import app.halia.ServiceSignals
import app.halia.data.HaliaData
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.history.Stop
import app.halia.domain.pause.TimeOfDay
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalTime
import javax.inject.Inject

/** One pause at a time: the last one asked for. */
@HiltViewModel
class PauseViewModel @Inject constructor(
    private val data: HaliaData,
    private val reader: PauseReader,
    private val recorder: Recorder,
    private val signals: ServiceSignals
) : ViewModel() {

    private var request: PauseRequest? = null

    /** Null until there is something to show. */
    var state by mutableStateOf<PauseState?>(null)
        private set

    /** What is said after deciding not to go in, if it is late. */
    var goodNight by mutableStateOf<GoodNight?>(null)
        private set

    /** When the wait started, on the clock of `SystemClock.elapsedRealtime`. */
    var startMs = 0L
        private set

    /** The sky does not change while it is being looked at. */
    var time = TimeOfDay.MORNING
        private set

    /** @param isNew false when Android brings back one that was already recorded. */
    fun open(request: PauseRequest, isNew: Boolean) {
        this.request = request
        val app = request.app
        val repeatCount = when {
            !isNew -> 1

            request.isBlocked -> {
                recorder.record(app) { key, at -> HistoryEvent.Blocked(key, at, Block.FOCUS) }
                1
            }

            request.isOpening -> {
                recorder.record(app, HistoryEvent::PauseShown)
                data.sessions.registerOpen(AppTargets.canonicalKey(app))
            }

            // Running out of time is not opening the app
            else -> 1
        }
        goodNight = null
        startMs = SystemClock.elapsedRealtime()
        time = TimeOfDay.of(LocalTime.now().hour)
        state = reader.read(request, repeatCount)
    }

    /** Lets the user in for some [minutes], or without a limit if null. */
    fun goIn(minutes: Int?) {
        val app = key() ?: return
        // A regular session starts the quota again
        if (AppTargets.hasQuota(app)) data.sessions.resetExtraRounds(app)
        if (minutes ==
            null
        ) {
            data.sessions.startOpen(app)
        } else {
            data.sessions.startTimed(app, minutes)
        }
        letIn(minutes)
    }

    /** Another round of videos. The quota decides, not the clock, but there is always a limit. */
    fun goOn(videos: Int) {
        val app = key() ?: return
        data.sessions.grantExtraRound(app, videos)
        if (state?.isTimed == false) {
            data.sessions.startOpen(app)
        } else {
            data.sessions.startTimed(app, ROUND_MINUTES)
        }
        letIn(minutes = null)
    }

    private fun letIn(minutes: Int?) {
        val request = request ?: return
        val after = when {
            request.videos > 0 -> Stop.QUOTA
            request.isTimeUp -> Stop.TIME_UP
            else -> Stop.OPENING
        }
        recorder.record(request.app) { app, at -> HistoryEvent.WentIn(app, at, after, minutes) }
        signals.send(ServiceSignal.SessionGranted(request.app))
    }

    /** Returns false if there is still something to say before leaving. */
    fun leave(now: LocalTime = LocalTime.now()): Boolean {
        val request = request ?: return true
        if (goodNight != null || !request.isOpening) return true
        recorder.record(request.app, HistoryEvent::StayedOut)
        if (now.hour !in LATE) return true
        goodNight = reader.goodNight()
        return false
    }

    private fun key() = request?.let { AppTargets.canonicalKey(it.app) }

    private companion object {
        const val ROUND_MINUTES = 10

        /** Until Halia's day ends. */
        val LATE = setOf(23, 0, 1, 2, 3, 4, 5)
    }
}
