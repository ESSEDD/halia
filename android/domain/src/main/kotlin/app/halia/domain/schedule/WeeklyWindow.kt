package app.halia.domain.schedule

import java.time.Duration
import java.time.LocalDateTime

/**
 * A weekly time window, as used by focus schedules. Rules as in v1.
 *
 * @property days bit i = day i, Monday = 0 … Sunday = 6.
 * @property start minutes from midnight, inclusive.
 * @property end minutes from midnight, exclusive. `end < start` means the window crosses
 *   midnight; its part after midnight belongs to the day it started on.
 * @property enabled a disabled window is never active.
 *
 * Times are local wall-clock times: on a DST change the window follows the clock.
 */
data class WeeklyWindow(val days: Int, val start: Int, val end: Int, val enabled: Boolean = true) {

    fun hasDay(day: Int): Boolean = days and (1 shl day) != 0

    /** A window that can never be active: disabled, empty (start == end) or without days. */
    private val isEmpty: Boolean get() = !enabled || start == end || days == 0

    /** Is the window active at [now]? */
    fun isActiveAt(now: LocalDateTime): Boolean {
        if (isEmpty) return false
        val day = now.dayOfWeek.value - 1
        val prev = (day + 6) % 7
        val m = now.hour * 60 + now.minute
        return if (start < end) {
            hasDay(day) && m >= start && m < end
        } else {
            (hasDay(day) && m >= start) || (hasDay(prev) && m < end)
        }
    }

    /**
     * Milliseconds from [now] until the window next starts (strictly after [now], within the
     * next 7 days), or null. Measured in wall-clock time.
     */
    fun millisUntilNextStart(now: LocalDateTime): Long? {
        if (isEmpty) return null
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            if (!hasDay(date.dayOfWeek.value - 1)) continue
            val startAt = date.atStartOfDay().plusMinutes(start.toLong())
            if (startAt.isAfter(now)) return Duration.between(now, startAt).toMillis()
        }
        return null
    }
}
