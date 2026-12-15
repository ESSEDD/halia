package app.halia.domain.usage

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyUsageTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 14)

    @Test
    fun `the day changes at midnight, not at 6`() {
        assertEquals(today, DailyUsage.dayOf(LocalDateTime.of(2026, 12, 14, 0, 0)))
        assertEquals(today, DailyUsage.dayOf(LocalDateTime.of(2026, 12, 14, 5, 59)))
        assertEquals(today, DailyUsage.dayOf(LocalDateTime.of(2026, 12, 14, 23, 59, 59)))
        assertEquals(today.plusDays(1), DailyUsage.dayOf(LocalDateTime.of(2026, 12, 15, 0, 0)))
    }

    @Test
    fun `the day follows local wall-clock time across DST changes`() {
        val madrid = ZoneId.of("Europe/Madrid")
        // Spring forward: 02:00 -> 03:00 on 29 March 2026. Still the same day on both sides.
        val before = ZonedDateTime.of(2026, 3, 29, 1, 59, 0, 0, madrid)
        val after = before.plusMinutes(1)
        assertEquals(3, after.hour)
        assertEquals(
            DailyUsage.dayOf(before.toLocalDateTime()),
            DailyUsage.dayOf(after.toLocalDateTime())
        )
        // The hour slot jumps from 1 to 3: nothing is ever counted in slot 2 that day
        assertEquals(1, DailyUsage.hourOf(before.toLocalDateTime()))
        assertEquals(3, DailyUsage.hourOf(after.toLocalDateTime()))
    }

    @Test
    fun `the hour slot is the local hour`() {
        assertEquals(0, DailyUsage.hourOf(LocalDateTime.of(2026, 12, 14, 0, 30)))
        assertEquals(23, DailyUsage.hourOf(LocalDateTime.of(2026, 12, 14, 23, 59)))
    }

    @Test
    fun `minutes are rounded to the nearest minute`() {
        assertEquals(0, DailyUsage.roundedMinutes(0))
        assertEquals(0, DailyUsage.roundedMinutes(29))
        assertEquals(1, DailyUsage.roundedMinutes(30))
        assertEquals(1, DailyUsage.roundedMinutes(89))
        assertEquals(2, DailyUsage.roundedMinutes(90))
        assertEquals(60, DailyUsage.roundedMinutes(3600))
    }

    @Test
    fun `the goal is exceeded only strictly over it`() {
        assertFalse(DailyUsage.isOverGoal(usedMinutes = 29, goalMinutes = 30))
        assertFalse(DailyUsage.isOverGoal(usedMinutes = 30, goalMinutes = 30))
        assertTrue(DailyUsage.isOverGoal(usedMinutes = 31, goalMinutes = 30))
    }

    @Test
    fun `a 0 minute goal is exceeded by the first rounded minute`() {
        assertFalse(DailyUsage.isOverGoal(DailyUsage.roundedMinutes(29), 0))
        assertTrue(DailyUsage.isOverGoal(DailyUsage.roundedMinutes(30), 0))
    }

    @Test
    fun `exit rate`() {
        assertNull(DailyUsage.exitRate(resists = 0, prompts = 0))
        assertNull(DailyUsage.exitRate(resists = 3, prompts = 0))
        assertEquals(0, DailyUsage.exitRate(resists = 0, prompts = 10))
        assertEquals(2, DailyUsage.exitRate(resists = 5, prompts = 223))
        assertEquals(33, DailyUsage.exitRate(resists = 1, prompts = 3))
        assertEquals(100, DailyUsage.exitRate(resists = 3, prompts = 3))
    }

    @Test
    fun `exit rate is capped at 100 when there are more resists than prompts`() {
        assertEquals(100, DailyUsage.exitRate(resists = 5, prompts = 2))
    }

    private fun streak(first: LocalDate, goal: Int, used: Map<LocalDate, Int>) =
        DailyUsage.streakDays(today, first, goal) { used[it] ?: 0 }

    @Test
    fun `the streak counts back from today until a day over the goal`() {
        val used = mapOf(
            today to 10,
            today.minusDays(1) to 30,
            today.minusDays(2) to 25,
            today.minusDays(3) to 31
        )
        assertEquals(3, streak(today.minusDays(30), goal = 30, used = used))
    }

    @Test
    fun `today over the goal means no streak`() {
        assertEquals(0, streak(today.minusDays(30), goal = 30, used = mapOf(today to 31)))
    }

    @Test
    fun `the streak stops at the first recorded day`() {
        assertEquals(1, streak(today, goal = 30, used = emptyMap()))
        assertEquals(5, streak(today.minusDays(4), goal = 30, used = emptyMap()))
    }

    @Test
    fun `days without data count as within the goal`() {
        val used = mapOf(today.minusDays(6) to 90)
        assertEquals(6, streak(today.minusDays(30), goal = 30, used = used))
    }

    @Test
    fun `a first day in the future gives no streak`() {
        assertEquals(0, streak(today.plusDays(1), goal = 30, used = emptyMap()))
    }

    @Test
    fun `the streak is capped at 120 days`() {
        assertEquals(120, streak(today.minusDays(400), goal = 30, used = emptyMap()))
    }

    @Test
    fun `the recorded span runs from the first day to today, within 1 to 120`() {
        assertEquals(1, DailyUsage.recordedSpanDays(today, today))
        assertEquals(7, DailyUsage.recordedSpanDays(today.minusDays(6), today))
        assertEquals(120, DailyUsage.recordedSpanDays(today.minusDays(119), today))
        assertEquals(120, DailyUsage.recordedSpanDays(today.minusDays(500), today))
        assertEquals(1, DailyUsage.recordedSpanDays(today.plusDays(3), today))
    }

    @Test
    fun `days before the cutoff are pruned, 120 days back`() {
        assertEquals(LocalDate.of(2026, 8, 16), DailyUsage.pruneCutoff(today))
    }
}
