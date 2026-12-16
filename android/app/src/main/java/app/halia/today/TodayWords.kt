package app.halia.today

import android.content.res.Resources
import app.halia.R
import app.halia.words.clock
import app.halia.words.longDate

fun Resources.missingTime(stopped: Stopped, state: TodayState): String {
    val since = stopped.since ?: return getString(R.string.stopped_missing_unknown)
    return if (since.toLocalDate() == state.now.toLocalDate()) {
        getString(R.string.stopped_missing, clock(since))
    } else {
        getString(R.string.stopped_missing_day, longDate(since.toLocalDate()))
    }
}

fun Resources.stoppedSince(stopped: Stopped, state: TodayState): String {
    val since = stopped.since ?: return getString(R.string.stopped_title)
    return if (since.toLocalDate() == state.now.toLocalDate()) {
        getString(R.string.stopped_title_since, clock(since))
    } else {
        getString(R.string.stopped_title_since_day, longDate(since.toLocalDate()))
    }
}
