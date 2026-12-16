package app.halia.domain.usage

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class HaliaDayTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val monday: LocalDate = LocalDate.of(2026, 12, 14)

    @Test
    fun `the day starts at 6`() {
        assertEquals(monday.minusDays(1), HaliaDay.of(monday.atTime(5, 59, 59)))
        assertEquals(monday, HaliaDay.of(monday.atTime(6, 0)))
    }

    @Test
    fun `a late night belongs to the day being lived`() {
        assertEquals(monday, HaliaDay.of(monday.atTime(23, 59)))
        assertEquals(monday, HaliaDay.of(monday.plusDays(1).atTime(0, 0)))
        assertEquals(monday, HaliaDay.of(monday.plusDays(1).atTime(5, 59)))
        assertEquals(monday.plusDays(1), HaliaDay.of(monday.plusDays(1).atTime(6, 0)))
    }

    @Test
    fun `the day of the month and of the year roll over at 6 too`() {
        val newYear = LocalDate.of(2027, 1, 1)
        assertEquals(LocalDate.of(2026, 12, 31), HaliaDay.of(newYear.atTime(5, 59)))
        assertEquals(newYear, HaliaDay.of(newYear.atTime(6, 0)))
    }

    @Test
    fun `the day still starts at 6 when the clocks go forward`() {
        // 02:00 -> 03:00 on 29 March 2026
        assertBoundaryAt6(LocalDate.of(2026, 3, 29))
    }

    @Test
    fun `the day still starts at 6 when the clocks go back`() {
        // 03:00 -> 02:00 on 25 October 2026
        assertBoundaryAt6(LocalDate.of(2026, 10, 25))
    }

    @Test
    fun `both passes of a repeated hour belong to the day before`() {
        val night = LocalDate.of(2026, 10, 25)
        val firstPass = ZonedDateTime.of(night.atTime(2, 30), madrid).withEarlierOffsetAtOverlap()
        val secondPass = firstPass.plusHours(1)
        assertEquals(2, secondPass.hour)
        assertEquals(night.minusDays(1), HaliaDay.of(firstPass.toEpochMs(), madrid))
        assertEquals(night.minusDays(1), HaliaDay.of(secondPass.toEpochMs(), madrid))
    }

    @Test
    fun `after changing time zone the same moment is read in the new one`() {
        // 07:00 on Monday in Madrid is 01:00 in New York: there, still Sunday's night
        val at = ZonedDateTime.of(monday.atTime(7, 0), madrid).toEpochMs()
        assertEquals(monday, HaliaDay.of(at, madrid))
        assertEquals(monday.minusDays(1), HaliaDay.of(at, ZoneId.of("America/New_York")))
    }

    private fun assertBoundaryAt6(date: LocalDate) {
        val six = ZonedDateTime.of(date.atTime(6, 0), madrid)
        assertEquals(date.minusDays(1), HaliaDay.of(six.minusSeconds(1).toEpochMs(), madrid))
        assertEquals(date, HaliaDay.of(six.toEpochMs(), madrid))
        assertEquals(six.toEpochMs(), HaliaDay.startMs(date, madrid))
    }

    private fun ZonedDateTime.toEpochMs() = toInstant().toEpochMilli()
}
