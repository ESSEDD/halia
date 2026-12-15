package app.halia.domain.pause

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NightWindowTest {

    private fun m(hour: Int, minute: Int = 0) = NightWindow.minuteOfDay(hour, minute)

    /** v1 defaults: 23:00 to 08:00. */
    private val defaults = NightWindow(enabled = true, startMinutes = m(23), endMinutes = m(8))

    @Test
    fun `minute of day`() {
        assertEquals(0, m(0))
        assertEquals(1439, m(23, 59))
        assertEquals(510, m(8, 30))
    }

    @Test
    fun `a window crossing midnight covers both sides of it`() {
        assertTrue(defaults.contains(m(23)))
        assertTrue(defaults.contains(m(23, 59)))
        assertTrue(defaults.contains(m(0)))
        assertTrue(defaults.contains(m(7, 59)))
    }

    @Test
    fun `start is inclusive and end exclusive`() {
        assertFalse(defaults.contains(m(22, 59)))
        assertTrue(defaults.contains(m(23)))
        assertFalse(defaults.contains(m(8)))
    }

    @Test
    fun `daytime is outside the default window`() {
        assertFalse(defaults.contains(m(12)))
        assertFalse(defaults.contains(m(8, 1)))
    }

    @Test
    fun `a window within one day`() {
        val w = NightWindow(enabled = true, startMinutes = m(1), endMinutes = m(5))
        assertFalse(w.contains(m(0, 59)))
        assertTrue(w.contains(m(1)))
        assertTrue(w.contains(m(4, 59)))
        assertFalse(w.contains(m(5)))
        assertFalse(w.contains(m(23)))
    }

    @Test
    fun `a disabled window contains nothing`() {
        val off = defaults.copy(enabled = false)
        assertFalse(off.contains(m(23)))
        assertFalse(off.contains(m(0)))
    }

    @Test
    fun `a window with the same start and end is never active (v1 quirk)`() {
        val w = NightWindow(enabled = true, startMinutes = m(22), endMinutes = m(22))
        for (minute in 0 until 1440) assertFalse(w.contains(minute))
    }

    @Test
    fun `a window starting at midnight`() {
        val w = NightWindow(enabled = true, startMinutes = 0, endMinutes = m(6))
        assertTrue(w.contains(0))
        assertTrue(w.contains(m(5, 59)))
        assertFalse(w.contains(m(6)))
        assertFalse(w.contains(m(23, 59)))
    }
}
