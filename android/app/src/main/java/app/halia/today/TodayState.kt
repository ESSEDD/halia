package app.halia.today

import androidx.compose.runtime.Immutable
import app.halia.design.AppLook
import app.halia.domain.history.DaySummary
import app.halia.domain.story.ShareOut
import app.halia.domain.usage.HaliaDay
import java.time.LocalDateTime

/** An app and the minutes in it. */
@Immutable
data class AppTime(val app: AppLook, val minutes: Int)

/** One open: the user went in or decided not to. */
@Immutable
data class Open(val app: AppLook, val wentIn: Boolean)

/** Halia is not running. [since] is null when nobody saw it stop. */
@Immutable
data class Stopped(val since: LocalDateTime?)

/**
 * @property apps in their fixed order, only those with time today. They add up to [minutes].
 * @property day the opens in each stretch of two hours, from 06:00.
 */
@Immutable
data class TodayState(
    val now: LocalDateTime,
    val apps: List<AppTime>,
    val goalMinutes: Int,
    val day: List<List<Open>>,
    val stopped: Stopped? = null
) {
    val minutes: Int = apps.sumOf { it.minutes }

    companion object {
        const val COLUMN_HOURS = 2

        fun of(
            now: LocalDateTime,
            today: DaySummary,
            looks: List<AppLook>,
            goalMinutes: Int,
            stopped: Stopped?
        ): TodayState {
            val minutes = ShareOut.minutes(today.apps.mapValues { it.value.usageSeconds })
            val hours = (0 until DaySummary.HOURS)
                .map { (it + HaliaDay.START_HOUR) % DaySummary.HOURS }
            return TodayState(
                now = now,
                apps = looks.map { AppTime(it, minutes[it.packageName] ?: 0) }
                    .filter { it.minutes > 0 },
                goalMinutes = goalMinutes,
                day = hours.chunked(COLUMN_HOURS) { column ->
                    column.flatMap { opens(today, it, looks) }
                },
                stopped = stopped
            )
        }

        private fun opens(today: DaySummary, hour: Int, looks: List<AppLook>): List<Open> =
            looks.flatMap { app ->
                val tally = today.hours[hour][app.packageName] ?: return@flatMap emptyList()
                // A pause can come up in one hour and be answered in the next
                val stayedOut = tally.stayedOut.coerceAtMost(tally.opens)
                List(tally.opens) { Open(app, wentIn = it < tally.opens - stayedOut) }
            }
    }
}
