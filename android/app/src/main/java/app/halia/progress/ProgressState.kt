package app.halia.progress

import androidx.compose.runtime.Immutable
import app.halia.design.AppLook
import app.halia.domain.history.DaySummary
import app.halia.domain.story.ShareOut
import app.halia.domain.story.WeekStory
import java.time.LocalDate

/** The minutes in an app this week and the week before, which is null when it is not all there. */
@Immutable
data class AppWeek(val app: AppLook, val minutes: Int, val before: Int?)

/** @property peakStart the hour at which the three hours with the most use start. */
@Immutable
data class ProgressState(
    val first: LocalDate,
    val last: LocalDate,
    val apps: List<AppWeek>,
    val changes: List<WeekStory.Change>,
    val peakStart: Int?,
    /** False when a schedule already makes the pause longer at those hours. */
    val canExtendPause: Boolean
) {
    val minutes: Int = apps.sumOf { it.minutes }

    /** How many minutes more than the week before. */
    val difference: Int? =
        if (apps.any { it.before == null }) null else minutes - apps.sumOf { it.before ?: 0 }

    companion object {
        const val DAYS = 7

        /**
         * @param days the last 14 days: a week ending today and the one before.
         * @param since when Halia started recording.
         */
        fun of(
            days: List<DaySummary>,
            since: LocalDate,
            looks: List<AppLook>,
            isExtended: (startHour: Int) -> Boolean
        ): ProgressState {
            val week = days.takeLast(DAYS)
            val minutes = minutes(week)
            val before =
                if (since <= days.first().date) minutes(days.dropLast(DAYS)) else null
            val peak = WeekStory.peakStart(
                (0 until DaySummary.HOURS).map { hour ->
                    week.sumOf { day -> day.hours[hour].values.sumOf { it.usageSeconds } }
                }
            )
            return ProgressState(
                first = week.first().date,
                last = week.last().date,
                apps = looks.map {
                    val app = it.packageName
                    AppWeek(it, minutes[app] ?: 0, before?.let { week -> week[app] ?: 0 })
                }.filter { it.minutes > 0 || (it.before ?: 0) > 0 },
                changes = before?.let { WeekStory.changes(it, minutes) }.orEmpty(),
                peakStart = peak,
                canExtendPause = peak != null && !isExtended(peak)
            )
        }

        private fun minutes(days: List<DaySummary>): Map<String, Int> = ShareOut.minutes(
            days.flatMap { it.apps.entries }.groupBy({ it.key }, { it.value.usageSeconds })
                .mapValues { it.value.sum() }
        )
    }
}
