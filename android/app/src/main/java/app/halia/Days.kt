package app.halia

import app.halia.data.HaliaData
import app.halia.domain.history.DaySummary
import app.halia.domain.usage.DailyUsage
import app.halia.domain.usage.HaliaDay
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** The recorded days, in the phone's time zone. */
class Days @Inject constructor(data: HaliaData) {

    private val history = data.history
    private val zone get() = ZoneId.systemDefault()

    /** The day it is now for Halia: until 06:00, still yesterday's date. */
    fun current(): LocalDate = HaliaDay.of(System.currentTimeMillis(), zone)

    fun today(): DaySummary = last(1).single()

    /** The last [count] days until [until], oldest first. */
    fun last(count: Int, until: LocalDate = current()): List<DaySummary> =
        history.value.days(until.minusDays(count - 1L), until, zone)

    /** Minutes a day in each app over the last seven whole days; empty until there are seven. */
    fun lastWeekAverages(): Map<String, Int> {
        val yesterday = current().minusDays(1)
        if (since() > yesterday.minusDays(WEEK - 1L)) return emptyMap()
        return last(WEEK, yesterday)
            .flatMap { it.apps.entries }
            .groupBy({ it.key }, { it.value.usageSeconds })
            .mapValues { DailyUsage.roundedMinutes(it.value.sum() / WEEK) }
            .filterValues { it > 0 }
    }

    /** The day Halia started recording. */
    fun since(): LocalDate = HaliaDay.of(history.value.sinceMs, zone)

    /** Every day kept. */
    fun all(): List<DaySummary> {
        val today = current()
        val first = maxOf(since(), DailyUsage.pruneCutoff(today))
        return last(DailyUsage.recordedSpanDays(first, today), today)
    }

    private companion object {
        const val WEEK = 7
    }
}
