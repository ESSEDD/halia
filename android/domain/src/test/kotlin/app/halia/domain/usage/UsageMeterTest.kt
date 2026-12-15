package app.halia.domain.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageMeterTest {

    @Test
    fun `a regular one-minute chunk is recorded whole`() {
        val f = UsageMeter.flush(60_000L)
        assertEquals(60, f.recordedSeconds)
        assertEquals(0L, f.carryMs)
        assertFalse(f.capped)
    }

    @Test
    fun `the sub-second remainder is carried to the next chunk`() {
        val f = UsageMeter.flush(60_999L)
        assertEquals(60, f.recordedSeconds)
        assertEquals(999L, f.carryMs)
    }

    @Test
    fun `less than a second records nothing and carries everything`() {
        val f = UsageMeter.flush(400L)
        assertEquals(0, f.recordedSeconds)
        assertEquals(400L, f.carryMs)
    }

    @Test
    fun `carried remainders add up over flushes`() {
        // Three flushes of 60.4 s: 0.4 + 0.4 + 0.4 = 1.2 s carried into later chunks
        var carry = 0L
        var total = 0
        repeat(3) {
            val f = UsageMeter.flush(60_400L + carry)
            total += f.recordedSeconds
            carry = f.carryMs
        }
        assertEquals(181, total)
        assertEquals(200L, carry)
    }

    @Test
    fun `exactly 120 seconds is not capped`() {
        val f = UsageMeter.flush(120_999L)
        assertEquals(120, f.recordedSeconds)
        assertFalse(f.capped)
    }

    @Test
    fun `a stalled chunk is capped at 120 seconds and the rest is dropped`() {
        val f = UsageMeter.flush(3_600_500L)
        assertEquals(3600, f.measuredSeconds)
        assertEquals(120, f.recordedSeconds)
        assertTrue(f.capped)
        assertEquals(500L, f.carryMs)
    }
}
