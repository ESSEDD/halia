package app.halia.domain.pause

import app.halia.domain.pause.PauseRules.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelTest {

    private fun Level.day(opens: IntRange = 1..12) =
        opens.map { screen(it, isNight = false) }.groupingBy { it }.eachCount()

    @Test
    fun `gentle greets and then asks, always`() {
        assertEquals(mapOf(Screen.GREETING to 1, Screen.QUESTION to 11), Level.GENTLE.day())
    }

    @Test
    fun `balanced waits from the 6th open and has a challenge from the 11th`() {
        val level = Level.BALANCED
        assertEquals(Screen.GREETING, level.screen(1, isNight = false))
        (2..5).forEach { assertEquals(Screen.QUESTION, level.screen(it, isNight = false)) }
        (6..10).forEach { assertEquals(Screen.WAIT, level.screen(it, isNight = false)) }
        (11..40).forEach { assertEquals(Screen.CHALLENGE, level.screen(it, isNight = false)) }
    }

    @Test
    fun `firm waits from the 3rd open and has a challenge from the 6th`() {
        assertEquals(Screen.QUESTION, Level.FIRM.screen(2, isNight = false))
        (3..5).forEach { assertEquals(Screen.WAIT, Level.FIRM.screen(it, isNight = false)) }
        assertEquals(Screen.CHALLENGE, Level.FIRM.screen(6, isNight = false))
    }

    @Test
    fun `at night there is a challenge from the first open, except in gentle`() {
        assertEquals(Screen.CHALLENGE, Level.BALANCED.screen(1, isNight = true))
        assertEquals(Screen.CHALLENGE, Level.FIRM.screen(1, isNight = true))
        assertEquals(Screen.GREETING, Level.GENTLE.screen(1, isNight = true))
        assertEquals(Screen.QUESTION, Level.GENTLE.screen(20, isNight = true))
    }

    @Test
    fun `an open that was not counted is the first one`() {
        assertEquals(Screen.GREETING, Level.BALANCED.screen(0, isNight = false))
    }

    @Test
    fun `the wait grows with each open, up to 20 seconds`() {
        assertEquals(listOf(10, 12, 14, 16, 18), (6..10).map(Level.BALANCED::waitSeconds))
        assertEquals(listOf(10, 12, 14), (3..5).map(Level.FIRM::waitSeconds))
        assertEquals(20, Level.FIRM.waitSeconds(40))
        assertEquals(10, Level.GENTLE.waitSeconds(40))
    }

    @Test
    fun `the steps cover the whole day without gaps`() {
        Level.entries.forEach { level ->
            val steps = level.steps
            assertEquals(1, steps.first().from)
            steps.zipWithNext { a, b -> assertEquals(a.to!! + 1, b.from) }
            assertEquals(null, steps.last().to)
        }
    }

    @Test
    fun `they go from less to more`() {
        assertTrue(Level.GENTLE < Level.BALANCED && Level.BALANCED < Level.FIRM)
        assertFalse(Level.GENTLE.hasChallenge)
    }
}
