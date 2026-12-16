package app.halia.domain.shortform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortFormClockTest {

    private val clock = ShortFormClock()

    @Test
    fun `only the time with the videos on screen counts`() {
        clock.look(isThere = false, nowMs = 1_000)
        clock.look(isThere = true, nowMs = 4_000)
        assertTrue(clock.isWatching)
        clock.look(isThere = true, nowMs = 5_500)
        clock.look(isThere = false, nowMs = 6_200)
        clock.look(isThere = false, nowMs = 9_000)
        assertFalse(clock.isWatching)
        assertEquals(2, clock.seconds)
    }

    @Test
    fun `what is taken does not count again, and what is left over is kept`() {
        clock.look(isThere = true, nowMs = 0)
        clock.look(isThere = true, nowMs = 1_700)
        assertEquals(1, clock.take())
        assertEquals(0, clock.seconds)
        clock.look(isThere = true, nowMs = 2_100)
        assertEquals(1, clock.take())
    }

    @Test
    fun `a phone that slept did not show them`() {
        clock.look(isThere = true, nowMs = 0)
        clock.look(isThere = true, nowMs = 600_000)
        assertEquals(5, clock.seconds)
    }

    @Test
    fun `after stopping, the time until the next look is nobody's`() {
        clock.look(isThere = true, nowMs = 0)
        clock.look(isThere = true, nowMs = 2_000)
        clock.stop()
        clock.look(isThere = true, nowMs = 4_000)
        assertEquals(2, clock.seconds)
    }
}
