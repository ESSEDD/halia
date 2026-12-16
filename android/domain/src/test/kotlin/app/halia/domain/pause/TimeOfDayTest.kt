package app.halia.domain.pause

import org.junit.Assert.assertEquals
import org.junit.Test

class TimeOfDayTest {

    @Test
    fun `the sky changes at six, twelve, eighteen and twenty-one`() {
        val changes = (0..23).filter { it == 0 || TimeOfDay.of(it) != TimeOfDay.of(it - 1) }
        assertEquals(listOf(0, 6, 12, 18, 21), changes)
        assertEquals(TimeOfDay.NIGHT, TimeOfDay.of(0))
        assertEquals(TimeOfDay.MORNING, TimeOfDay.of(6))
        assertEquals(TimeOfDay.AFTERNOON, TimeOfDay.of(12))
        assertEquals(TimeOfDay.SUNSET, TimeOfDay.of(18))
        assertEquals(TimeOfDay.NIGHT, TimeOfDay.of(21))
    }
}
