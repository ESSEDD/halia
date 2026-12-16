package app.halia.domain.history

import java.time.LocalDate

/** What happened in one app over a stretch of time. */
data class Tally(
    val usageSeconds: Int = 0,
    /** Times the pause came up on opening the app. */
    val opens: Int = 0,
    /** Times the user decided not to go in. */
    val stayedOut: Int = 0,
    val sessions: Int = 0,
    /** Minutes chosen in the pause, added up. */
    val grantedMinutes: Int = 0,
    val blocks: Int = 0,
    /** In front of Reels or Shorts, while there is a quota. */
    val shortFormSeconds: Int = 0
) {
    operator fun plus(other: Tally) = Tally(
        usageSeconds + other.usageSeconds,
        opens + other.opens,
        stayedOut + other.stayedOut,
        sessions + other.sessions,
        grantedMinutes + other.grantedMinutes,
        blocks + other.blocks,
        shortFormSeconds + other.shortFormSeconds
    )

    companion object {
        fun of(event: HistoryEvent): Tally = when (event) {
            is HistoryEvent.Usage -> Tally(usageSeconds = event.seconds)
            is HistoryEvent.ShortForm -> Tally(shortFormSeconds = event.seconds)
            is HistoryEvent.PauseShown -> Tally(opens = 1)
            is HistoryEvent.StayedOut -> Tally(stayedOut = 1)
            is HistoryEvent.WentIn -> Tally(sessions = 1, grantedMinutes = event.minutes ?: 0)
            is HistoryEvent.Blocked -> Tally(blocks = 1)
        }
    }
}

/**
 * One of Halia's days (see `HaliaDay`).
 *
 * @property apps by package name; apps with nothing to tell are missing.
 * @property hours the same for each clock hour, 0 to 23.
 */
data class DaySummary(
    val date: LocalDate,
    val apps: Map<String, Tally> = emptyMap(),
    val hours: List<Map<String, Tally>> = List(HOURS) { emptyMap() }
) {
    /** All the apps together. */
    val total: Tally = apps.values.fold(Tally(), Tally::plus)

    /** Opens in each clock hour. */
    val opensByHour: List<Int> get() = hours.map { apps -> apps.values.sumOf { it.opens } }

    companion object {
        const val HOURS = 24
    }
}
