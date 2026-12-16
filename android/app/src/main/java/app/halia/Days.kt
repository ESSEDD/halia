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

    /** The day Halia started recording. */
    fun since(): LocalDate = HaliaDay.of(history.value.sinceMs, zone)

    /** Every day kept. */
    fun all(): List<DaySummary> {
        val today = current()
        val first = maxOf(since(), DailyUsage.pruneCutoff(today))
        return last(DailyUsage.recordedSpanDays(first, today), today)
    }
}
