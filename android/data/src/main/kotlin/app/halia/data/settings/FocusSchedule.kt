package app.halia.data.settings

import app.halia.domain.schedule.WeeklyWindow
import java.time.LocalDateTime
import kotlinx.serialization.Serializable

/**
 * A weekly time window (e.g. Work, Mon–Fri 09:00–14:00) in which [apps] are either blocked or
 * behind a long pause. [days], [start] and [end] are those of [WeeklyWindow].
 */
@Serializable
data class FocusSchedule(
    val id: String,
    val name: String,
    /** Position in the list of icons offered. */
    val icon: Int = 0,
    val days: Int,
    val start: Int,
    val end: Int,
    /** true = no way in, false = long pause. */
    val block: Boolean = true,
    /** Package names. */
    val apps: Set<String>,
    val enabled: Boolean = true
) {
    private fun window() = WeeklyWindow(days, start, end, enabled)

    fun hasDay(day: Int): Boolean = window().hasDay(day)

    /** Is this window active at [now]? */
    fun isActiveAt(now: LocalDateTime): Boolean = window().isActiveAt(now)

    /** Milliseconds until this window next starts (within 7 days), or null. */
    fun millisUntilNextStart(now: LocalDateTime): Long? = window().millisUntilNextStart(now)
}
