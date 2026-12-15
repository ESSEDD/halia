package app.halia.domain.pause

import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatOpensTest {

    private val now = 1_765_000_000_000L
    private val minute = 60_000L

    @Test
    fun `the first open counts as 1`() {
        val r = RepeatOpens.register(emptyList(), now)
        assertEquals(1, r.count)
        assertEquals(listOf(now), r.history)
    }

    @Test
    fun `opens within the last 10 minutes count, older ones are dropped`() {
        val history = listOf(
            now - 15 * minute,
            now - 10 * minute,
            now - 10 * minute + 1,
            now - minute
        )
        val r = RepeatOpens.register(history, now)
        assertEquals(3, r.count)
        assertEquals(listOf(now - 10 * minute + 1, now - minute, now), r.history)
    }

    @Test
    fun `opens in the future (clock moved back) still count`() {
        val r = RepeatOpens.register(listOf(now + 5 * minute), now)
        assertEquals(2, r.count)
    }

    @Test
    fun `at most 20 timestamps are kept but the count includes them all`() {
        val history = (1..25).map { now - it * 1000L }.reversed()
        val r = RepeatOpens.register(history, now)
        assertEquals(26, r.count)
        assertEquals(20, r.history.size)
        assertEquals(now, r.history.last())
        assertEquals(now - 19_000L, r.history.first())
    }

    @Test
    fun `stored history round-trips and skips malformed entries`() {
        assertEquals(emptyList<Long>(), RepeatOpens.parse(""))
        assertEquals(listOf(1L, 3L), RepeatOpens.parse("1,x,3,"))
        assertEquals("1,2,3", RepeatOpens.format(listOf(1L, 2L, 3L)))
        assertEquals(listOf(5L, 6L), RepeatOpens.parse(RepeatOpens.format(listOf(5L, 6L))))
    }
}
