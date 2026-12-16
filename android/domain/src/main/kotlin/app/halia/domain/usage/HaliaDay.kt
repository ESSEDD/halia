package app.halia.domain.usage

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Halia's day: it runs from 06:00 to 06:00 local time, so a late night belongs to the day being
 * lived. This is the only place that knows the boundary.
 *
 * The boundary is wall-clock time: across a DST change the day is an hour shorter or longer, but
 * it still starts at 06:00. What happened is stored as timestamps and the day is worked out when
 * reading, in the phone's current time zone.
 */
object HaliaDay {

    /** Hour the day starts at. */
    const val START_HOUR = 6

    /** The day that the local date and time [at] belongs to. */
    fun of(at: LocalDateTime): LocalDate = at.minusHours(START_HOUR.toLong()).toLocalDate()

    /** The day that the timestamp [atMs] belongs to in [zone]. */
    fun of(atMs: Long, zone: ZoneId): LocalDate =
        of(LocalDateTime.ofInstant(Instant.ofEpochMilli(atMs), zone))

    /** The moment [day] starts in [zone]. */
    fun startMs(day: LocalDate, zone: ZoneId): Long =
        day.atTime(START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
}
