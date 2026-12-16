package app.halia.domain.usage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalsTest {

    @Test
    fun `the proposal is a quarter less, in steps of five and at least ten`() {
        val proposals = listOf(0, 6, 14, 24, 34, 60, 600).associateWith(Goals::proposal)
        assertEquals(
            mapOf(0 to 10, 6 to 10, 14 to 10, 24 to 20, 34 to 25, 60 to 45, 600 to 240),
            proposals
        )
    }

    @Test
    fun `without known use, half an hour between all of them`() {
        assertEquals(listOf(30, 30, 15, 10, 10), (0..4).map(Goals::proposalAmong))
    }

    @Test
    fun `sharing a goal out adds up, whatever the use`() {
        val use = mapOf("a" to 100, "b" to 61, "c" to 39, "d" to 1)
        for (total in Goals.MINUTES) {
            assertEquals(total, Goals.share(total, use).values.sum())
        }
        assertEquals(mapOf("a" to 30, "b" to 20, "c" to 10), Goals.share(60, use))
    }

    @Test
    fun `sharing out leaves apps with little use without a goal`() {
        assertEquals(mapOf("a" to 5), Goals.share(5, mapOf("a" to 90, "b" to 80)))
        assertEquals(mapOf("a" to 15, "b" to 15), Goals.share(30, mapOf("a" to 1, "b" to 1)))
        assertEquals(emptyMap<String, Int>(), Goals.share(30, mapOf("a" to 0)))
        assertEquals(emptyMap<String, Int>(), Goals.share(30, emptyMap()))
    }

    @Test
    fun `a goal that is not in steps goes to the nearest one`() {
        assertEquals(mapOf("a" to 35), Goals.share(33, mapOf("a" to 1)))
        assertEquals(mapOf("a" to 5), Goals.share(1, mapOf("a" to 1)))
    }

    @Test
    fun `without a goal nothing is ever over`() {
        assertEquals(0, Goals.over(500, null))
        assertEquals(0, Goals.over(30, 30))
        assertEquals(7, Goals.over(37, 30))
    }

    @Test
    fun `a goal is reached once`() {
        assertFalse(Goals.isReachedNow(usedSeconds = 599, added = 60, goalMinutes = 10))
        assertTrue(Goals.isReachedNow(usedSeconds = 600, added = 60, goalMinutes = 10))
        assertTrue(Goals.isReachedNow(usedSeconds = 659, added = 60, goalMinutes = 10))
        assertFalse(Goals.isReachedNow(usedSeconds = 660, added = 60, goalMinutes = 10))
    }
}
