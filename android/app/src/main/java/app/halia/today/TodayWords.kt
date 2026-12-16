package app.halia.today

import android.content.res.Resources
import app.halia.R
import app.halia.domain.usage.DailyUsage
import app.halia.words.clock
import app.halia.words.duration
import app.halia.words.longDate

/** What Halia says about the day. */
fun Resources.dayLine(state: TodayState): String {
    val left = state.goalMinutes - state.minutes
    return when {
        state.minutes == 0 -> getString(R.string.today_nothing)
        DailyUsage.isOverGoal(state.minutes, state.goalMinutes) ->
            getString(R.string.today_over, duration(-left))

        left == 0 -> getString(R.string.today_at_goal)
        else -> getString(R.string.today_within, duration(left))
    }
}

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
