package app.halia.domain.usage

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * The day boundary, the daily goal and the history window. Rules as in v1.
 *
 * v1's day is the calendar day in the phone's current time zone: it starts at midnight.
 * (v2 has decided on a 06:00–06:00 day; that change belongs to a later phase.)
 *
 * The daily goal is a single number of minutes compared with the real time measured in all
 * supervised apps together.
 */
object DailyUsage {

    /** Days of daily history kept. */
    const val KEEP_DAYS = 120

    /** The stats day that [now] (local date and time) belongs to. */
    fun dayOf(now: LocalDateTime): LocalDate = now.toLocalDate()

    /** The hour slot (0..23) an event at [now] is counted in. */
    fun hourOf(now: LocalDateTime): Int = now.hour

    /** Seconds to minutes, rounded to the nearest minute (half a minute rounds up). */
    fun roundedMinutes(seconds: Int): Int = (seconds + 30) / 60

    /** The daily goal is exceeded only when the minutes used are strictly over it. */
    fun isOverGoal(usedMinutes: Int, goalMinutes: Int): Boolean = usedMinutes > goalMinutes

    /** Share of intercepted opens where the user chose to leave (0..100), or null without opens. */
    fun exitRate(resists: Int, prompts: Int): Int? =
        if (prompts > 0) (resists * 100 / prompts).coerceAtMost(100) else null

    /**
     * Consecutive days, ending [today] and going back no further than [firstDay], whose measured
     * use stayed within [goalMinutes]. Today counts while it is within the goal so far, and days
     * without data count as within the goal. At most [KEEP_DAYS].
     */
    fun streakDays(
        today: LocalDate,
        firstDay: LocalDate,
        goalMinutes: Int,
        usedMinutesOn: (LocalDate) -> Int
    ): Int {
        var date = today
        var streak = 0
        while (!date.isBefore(firstDay) && streak < KEEP_DAYS) {
            if (isOverGoal(usedMinutesOn(date), goalMinutes)) break
            streak++
            date = date.minusDays(1)
        }
        return streak
    }

    /** Number of days of history to show, from [firstDay] to [today], within 1..[KEEP_DAYS]. */
    fun recordedSpanDays(firstDay: LocalDate, today: LocalDate): Int =
        (ChronoUnit.DAYS.between(firstDay, today) + 1).toInt().coerceIn(1, KEEP_DAYS)

    /** Days before this date are pruned from the history. */
    fun pruneCutoff(today: LocalDate): LocalDate = today.minusDays(KEEP_DAYS.toLong())
}
