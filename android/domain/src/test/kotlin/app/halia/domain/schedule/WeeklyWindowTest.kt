package app.halia.domain.schedule

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyWindowTest {

    private val hour = 3600_000L
    private val weekdays = 0b0011111
    private val mondayOnly = 0b0000001
    private val sundayOnly = 0b1000000

    /** 14 December 2026 is a Monday. */
    private fun mon(h: Int, m: Int = 0, s: Int = 0) = LocalDateTime.of(2026, 12, 14, h, m, s)
    private fun day(offset: Long, h: Int, m: Int = 0) = mon(h, m).plusDays(offset)

    private val work = WeeklyWindow(days = weekdays, start = 9 * 60, end = 14 * 60)
    private val night = WeeklyWindow(days = mondayOnly, start = 22 * 60, end = 6 * 60)

    @Test
    fun `fixtures start on a Monday`() {
        assertEquals(DayOfWeek.MONDAY, mon(0).dayOfWeek)
    }

    @Test
    fun `days are bits from Monday to Sunday`() {
        assertTrue(work.hasDay(0))
        assertTrue(work.hasDay(4))
        assertFalse(work.hasDay(5))
        assertFalse(work.hasDay(6))
    }

    @Test
    fun `a daytime window is active from start (inclusive) to end (exclusive)`() {
        assertFalse(work.isActiveAt(mon(8, 59)))
        assertTrue(work.isActiveAt(mon(9)))
        assertTrue(work.isActiveAt(mon(13, 59, 59)))
        assertFalse(work.isActiveAt(mon(14)))
    }

    @Test
    fun `a daytime window is inactive on days not selected`() {
        assertTrue(work.isActiveAt(day(4, 10)))
        assertFalse(work.isActiveAt(day(5, 10)))
        assertFalse(work.isActiveAt(day(6, 10)))
    }

    @Test
    fun `a window crossing midnight belongs to the day it starts on`() {
        assertTrue(night.isActiveAt(mon(22)))
        assertTrue(night.isActiveAt(mon(23, 59)))
        assertTrue(night.isActiveAt(day(1, 0)))
        assertTrue(night.isActiveAt(day(1, 5, 59)))
        assertFalse(night.isActiveAt(day(1, 6)))
    }

    @Test
    fun `the early part of a crossing window needs the previous day selected`() {
        // Monday 05:00 belongs to Sunday night, and Sunday is not selected
        assertFalse(night.isActiveAt(mon(5)))
        // Tuesday 22:00 is a Tuesday start, and Tuesday is not selected
        assertFalse(night.isActiveAt(day(1, 22)))
    }

    @Test
    fun `empty, day-less and disabled windows are never active`() {
        val sameTimes = WeeklyWindow(days = weekdays, start = 9 * 60, end = 9 * 60)
        val noDays = work.copy(days = 0)
        val disabled = work.copy(enabled = false)
        for (h in 0..23) {
            assertFalse(sameTimes.isActiveAt(mon(h)))
            assertFalse(noDays.isActiveAt(mon(h)))
            assertFalse(disabled.isActiveAt(mon(h)))
        }
        assertNull(sameTimes.millisUntilNextStart(mon(0)))
        assertNull(noDays.millisUntilNextStart(mon(0)))
        assertNull(disabled.millisUntilNextStart(mon(0)))
    }

    @Test
    fun `next start later today`() {
        assertEquals(hour, work.millisUntilNextStart(mon(8)))
        assertEquals(1_000L, work.millisUntilNextStart(mon(8, 59, 59)))
    }

    @Test
    fun `a start exactly now is not next, the next one is`() {
        assertEquals(24 * hour, work.millisUntilNextStart(mon(9)))
    }

    @Test
    fun `next start is reported even while the window is active`() {
        assertEquals(23 * hour, work.millisUntilNextStart(mon(10)))
    }

    @Test
    fun `next start skips days not selected`() {
        // Friday 15:00 -> Monday 09:00
        assertEquals(66 * hour, work.millisUntilNextStart(day(4, 15)))
    }

    @Test
    fun `next start can be a week away`() {
        val sunday = WeeklyWindow(days = sundayOnly, start = 9 * 60, end = 10 * 60)
        // Sunday 10:00 -> next Sunday 09:00
        assertEquals(7 * 24 * hour - hour, sunday.millisUntilNextStart(day(6, 10)))
    }

    @Test
    fun `next start is measured in wall-clock time across DST (v1 quirk)`() {
        val madrid = ZoneId.of("Europe/Madrid")
        val daily = WeeklyWindow(days = 0b1111111, start = 12 * 60, end = 13 * 60)
        // Saturday 28 March 2026 12:00; clocks go forward that night
        val now = LocalDateTime.of(2026, 3, 28, 12, 0)
        assertEquals(24 * hour, daily.millisUntilNextStart(now))
        // The real time until the next start is only 23 hours
        val real = ZonedDateTime.of(now.plusDays(1), madrid).toInstant().toEpochMilli() -
            ZonedDateTime.of(now, madrid).toInstant().toEpochMilli()
        assertEquals(23 * hour, real)
    }
}
