package app.halia.domain.history

import app.halia.domain.usage.HaliaDay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The recorded events, added up so they fit in memory and can be asked about at any moment.
 * Immutable: adding something gives a new history.
 *
 * They are grouped in quarters of an hour of absolute time, not in days. Every UTC offset in use is
 * a multiple of 15 minutes, so 06:00 falls between two quarters in any time zone, and the days can
 * be worked out when asking: travelling or a DST change needs no recalculation.
 *
 * @property sinceMs when Halia started recording.
 */
class History private constructor(
    val sinceMs: Long,
    /** Quarter of an hour since the epoch -> app -> what happened. */
    private val quarters: Map<Long, Map<String, Tally>>,
    /** Seconds per app from the events that are no longer kept one by one. */
    private val archivedSeconds: Map<String, Int>
) {
    constructor(sinceMs: Long, archivedSeconds: Map<String, Int> = emptyMap()) :
        this(sinceMs, emptyMap(), archivedSeconds)

    operator fun plus(event: HistoryEvent): History = plus(listOf(event))

    operator fun plus(events: Iterable<HistoryEvent>): History {
        val all = quarters.toMutableMap()
        for (event in events) {
            val quarter = Math.floorDiv(event.atMs, QUARTER_MS)
            val apps = all[quarter].orEmpty()
            val tally = (apps[event.app] ?: Tally()) + Tally.of(event)
            all[quarter] = apps + (event.app to tally)
        }
        return History(sinceMs, all, archivedSeconds)
    }

    /** The days from [first] to [last], both included, oldest first and without gaps. */
    fun days(first: LocalDate, last: LocalDate, zone: ZoneId): List<DaySummary> {
        val fromMs = HaliaDay.startMs(first, zone)
        val untilMs = HaliaDay.startMs(last.plusDays(1), zone)
        val byDay = quarters.entries
            .filter { it.key * QUARTER_MS in fromMs until untilMs }
            .groupBy { HaliaDay.of(it.key * QUARTER_MS, zone) }
        return generateSequence(first) { it.plusDays(1) }
            .takeWhile { it <= last }
            .map { summary(it, byDay[it].orEmpty(), zone) }
            .toList()
    }

    /** Seconds per app since [sinceMs], whatever is left of the events. */
    fun lifetimeSeconds(): Map<String, Int> {
        val seconds = archivedSeconds.toMutableMap()
        for (apps in quarters.values) {
            for ((app, tally) in apps) seconds.merge(app, tally.usageSeconds, Int::plus)
        }
        return seconds.filterValues { it > 0 }
    }

    /** Forgets what happened before [cutoffMs], the start of a day, except the time per app. */
    fun archivedBefore(cutoffMs: Long): History {
        val (old, kept) = quarters.entries.partition { it.key * QUARTER_MS < cutoffMs }
        if (old.isEmpty()) return this
        val archived = History(sinceMs, old.associate { it.toPair() }, archivedSeconds)
        return History(sinceMs, kept.associate { it.toPair() }, archived.lifetimeSeconds())
    }

    private fun summary(
        date: LocalDate,
        quarters: List<Map.Entry<Long, Map<String, Tally>>>,
        zone: ZoneId
    ): DaySummary {
        val apps = mutableMapOf<String, Tally>()
        val hours = List(DaySummary.HOURS) { mutableMapOf<String, Tally>() }
        for ((quarter, tallies) in quarters) {
            val hour = Instant.ofEpochMilli(quarter * QUARTER_MS).atZone(zone).hour
            for ((app, tally) in tallies) {
                apps.merge(app, tally, Tally::plus)
                hours[hour].merge(app, tally, Tally::plus)
            }
        }
        return DaySummary(date, apps, hours)
    }

    private companion object {
        const val QUARTER_MS = 15 * 60_000L
    }
}
