package app.halia.domain.history

import app.halia.domain.usage.HaliaDay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val newYork = ZoneId.of("America/New_York")
    private val monday: LocalDate = LocalDate.of(2026, 12, 14)
    private val start = History(sinceMs = ms(monday.atTime(8, 0)))

    @Test
    fun `an empty history has empty days`() {
        val days = start.days(monday.minusDays(1), monday, madrid)
        assertEquals(listOf(monday.minusDays(1), monday), days.map { it.date })
        assertTrue(days.all { it.apps.isEmpty() && it.total == Tally() })
        assertEquals(24, days.first().opensByHour.size)
        assertEquals(emptyMap<String, Int>(), start.lifetimeSeconds())
    }

    @Test
    fun `each kind of event counts as what it is, in its app`() {
        val at = ms(monday.atTime(10, 0))
        val history = start +
            listOf(
                HistoryEvent.PauseShown(A, at),
                HistoryEvent.WentIn(A, at, Stop.OPENING, minutes = 5),
                HistoryEvent.Usage(A, at, seconds = 60),
                HistoryEvent.Usage(A, at + 60_000, seconds = 30),
                HistoryEvent.WentIn(A, at, Stop.QUOTA, minutes = null),
                HistoryEvent.Blocked(A, at, Block.QUOTA),
                HistoryEvent.PauseShown(B, at),
                HistoryEvent.StayedOut(B, at),
                HistoryEvent.Blocked(B, at, Block.TAB)
            )
        val day = history.day(monday)
        assertEquals(
            Tally(90, opens = 1, stayedOut = 0, sessions = 2, grantedMinutes = 5, blocks = 1),
            day.apps[A]
        )
        assertEquals(Tally(opens = 1, stayedOut = 1, blocks = 1), day.apps[B])
        assertEquals(
            Tally(90, opens = 2, stayedOut = 1, sessions = 2, grantedMinutes = 5, blocks = 2),
            day.total
        )
    }

    @Test
    fun `a late night belongs to the day before, and its hours are clock hours`() {
        val history = start + opensAt(
            monday.atTime(5, 59),
            monday.atTime(6, 0),
            monday.atTime(23, 30),
            monday.plusDays(1).atTime(0, 30),
            monday.plusDays(1).atTime(5, 59),
            monday.plusDays(1).atTime(6, 0)
        )
        val opens = history.days(monday.minusDays(1), monday.plusDays(1), madrid)
            .map { it.total.opens }
        assertEquals(listOf(1, 4, 1), opens)
        val hours = history.day(monday).opensByHour
        assertEquals(setOf(0, 5, 6, 23), hours.indices.filter { hours[it] == 1 }.toSet())
    }

    @Test
    fun `changing time zone moves the days without losing anything`() {
        // 07:00 and 13:00 on Monday in Madrid are 01:00 and 07:00 in New York
        val history = start + opensAt(monday.atTime(7, 0), monday.atTime(13, 0))
        assertEquals(2, history.day(monday).total.opens)
        val there = history.days(monday.minusDays(1), monday, newYork)
        assertEquals(listOf(1, 1), there.map { it.total.opens })
        assertEquals(1, there.first().opensByHour[1])
    }

    @Test
    fun `days keep starting at 6 in zones with an odd offset`() {
        listOf("Asia/Kathmandu", "Asia/Kolkata", "America/St_Johns", "Pacific/Chatham").forEach {
            val zone = ZoneId.of(it)
            val six = HaliaDay.startMs(monday, zone)
            val history = start +
                listOf(HistoryEvent.PauseShown(A, six - 1), HistoryEvent.PauseShown(A, six))
            val opens = history.days(monday.minusDays(1), monday, zone)
                .map { day -> day.total.opens }
            assertEquals(it, listOf(1, 1), opens)
        }
    }

    @Test
    fun `nothing is lost or counted twice when the clocks change`() {
        for (night in listOf(LocalDate.of(2026, 3, 29), LocalDate.of(2026, 10, 25))) {
            val from = HaliaDay.startMs(night.minusDays(1), madrid)
            val until = HaliaDay.startMs(night, madrid)
            val hours = ((until - from) / 3_600_000).toInt()
            val history = start +
                (0 until hours).map { HistoryEvent.PauseShown(A, from + it * 3_600_000L) }
            val day = history.day(night.minusDays(1))
            assertEquals(hours, day.total.opens)
            // Spring: nothing at 2, an hour that did not exist. Autumn: 2 o'clock happened twice
            assertEquals(hours - 23, day.opensByHour[2])
        }
    }

    @Test
    fun `old events are forgotten but their time stays in the total`() {
        val history = History(start.sinceMs, mapOf(A to 100)) +
            listOf(
                HistoryEvent.Usage(A, ms(monday.atTime(10, 0)), 60),
                HistoryEvent.PauseShown(B, ms(monday.atTime(10, 0))),
                HistoryEvent.Usage(A, ms(monday.plusDays(1).atTime(10, 0)), 30)
            )
        assertEquals(mapOf(A to 190), history.lifetimeSeconds())

        val kept = history.archivedBefore(HaliaDay.startMs(monday.plusDays(1), madrid))
        assertEquals(Tally(), kept.day(monday).total)
        assertEquals(30, kept.day(monday.plusDays(1)).total.usageSeconds)
        assertEquals(mapOf(A to 190), kept.lifetimeSeconds())
        assertEquals(history.sinceMs, kept.sinceMs)
    }

    @Test
    fun `archiving with nothing old changes nothing`() {
        val history = start + opensAt(monday.atTime(10, 0))
        assertSame(history, history.archivedBefore(HaliaDay.startMs(monday, madrid)))
    }

    private fun History.day(date: LocalDate) = days(date, date, madrid).single()

    private fun opensAt(vararg times: LocalDateTime) =
        times.map { HistoryEvent.PauseShown(A, ms(it)) }

    private fun ms(at: LocalDateTime) = at.atZone(madrid).toInstant().toEpochMilli()

    private companion object {
        const val A = "app.a"
        const val B = "app.b"
    }
}
