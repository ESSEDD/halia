package app.halia.service

import android.os.SystemClock
import app.halia.AppTargets
import app.halia.Days
import app.halia.Recorder
import app.halia.data.HaliaData
import app.halia.detection.FacebookSensor
import app.halia.detection.ScreenNode
import app.halia.detection.ShortFormSensor
import app.halia.domain.history.History
import app.halia.domain.history.HistoryEvent
import app.halia.domain.shortform.ShortFormClock
import app.halia.domain.shortform.ShortFormRules
import dagger.hilt.android.scopes.ServiceScoped
import java.time.LocalDate
import javax.inject.Inject

/** The daily quota of Reels or Shorts: measures it and says when they have to be hidden. */
@ServiceScoped
class ShortFormTime @Inject constructor(
    private val data: HaliaData,
    private val protections: Protections,
    private val recorder: Recorder,
    private val days: Days
) {

    private class Recorded(
        val history: History,
        val day: LocalDate,
        val app: String,
        val seconds: Int
    )

    private val clock = ShortFormClock()
    private var watched = AppTargets.INSTAGRAM
    private var recorded: Recorded? = null

    /** They are on screen, and the quota is running. */
    val isWatching: Boolean get() = clock.isWatching

    /** The user wants them hidden, or has spent the quota of today. */
    fun isHidden(pkg: String): Boolean {
        val chosen = protections.of(pkg)
        return chosen.alwaysHidesShortForm ||
            (chosen.blockShortForm && ShortFormRules.isQuotaSpent(secondsToday(pkg)))
    }

    /** A look at the screen of [pkg]. The comments of a video are part of it. */
    fun look(pkg: String, sensor: ShortFormSensor, root: ScreenNode) {
        val isThere = sensor.isViewerVisible(root) ||
            (isWatching && sensor.isSheetOpen(root)) ||
            (sensor == FacebookSensor && FacebookSensor.openTab(root) != null)
        if (pkg != watched) stop()
        watched = pkg
        clock.look(isThere, SystemClock.elapsedRealtime())
        if (!isThere || clock.seconds >= CHUNK_SECONDS) record()
    }

    /** The app is not on screen, or the quota has been spent. */
    fun stop() {
        clock.stop()
        record()
    }

    private fun record() {
        val seconds = clock.take()
        if (seconds == 0) return
        recorder.record(watched) { app, atMs ->
            HistoryEvent.ShortForm(app, atMs - seconds * 1_000L, seconds)
        }
    }

    /** Asked on every scroll: added up only when something has been recorded. */
    private fun secondsToday(pkg: String): Int {
        val history = data.history.value
        val day = days.current()
        val known = recorded?.takeIf { it.history === history && it.day == day && it.app == pkg }
            ?: Recorded(history, day, pkg, days.today().apps[pkg]?.shortFormSeconds ?: 0)
        recorded = known
        return known.seconds + if (pkg == watched) clock.seconds else 0
    }

    private companion object {
        const val CHUNK_SECONDS = 60
    }
}
