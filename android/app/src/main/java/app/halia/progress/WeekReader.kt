package app.halia.progress

import app.halia.AppLooks
import app.halia.Days
import app.halia.data.HaliaData
import app.halia.domain.story.WeekStory
import javax.inject.Inject

/** The last seven days next to the seven before, for the screen and the notification. */
class WeekReader @Inject constructor(
    private val data: HaliaData,
    private val days: Days,
    private val looks: AppLooks
) {

    fun read(): ProgressState {
        val weeks = days.last(2 * ProgressState.DAYS)
        val used = weeks.flatMap { it.apps.keys }.toSet()
        return ProgressState.of(weeks, days.since(), looks.withUsed(used), ::isExtended)
    }

    private fun isExtended(startHour: Int) = data.settings.value.focusSchedules.any {
        it.enabled &&
            it.start == startHour * 60 &&
            it.end == (startHour + WeekStory.PEAK_HOURS) % 24 * 60
    }
}
