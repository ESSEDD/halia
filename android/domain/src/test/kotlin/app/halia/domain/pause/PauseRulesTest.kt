package app.halia.domain.pause

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseRulesTest {

    @Test
    fun `the emergency skip is offered when enabled and outside focus windows`() {
        assertTrue(PauseRules.offersEmergencySkip(enabled = true, focusActive = false))
        assertFalse(PauseRules.offersEmergencySkip(enabled = true, focusActive = true))
        assertFalse(PauseRules.offersEmergencySkip(enabled = false, focusActive = false))
    }

    @Test
    fun `only the shorter session in focus and over the goal`() {
        assertFalse(PauseRules.onlyShort(focusActive = false, overGoal = false))
        assertTrue(PauseRules.onlyShort(focusActive = true, overGoal = false))
        assertTrue(PauseRules.onlyShort(focusActive = false, overGoal = true))
    }

    @Test
    fun `the pause is untimed only when the timer is off, outside focus`() {
        assertTrue(PauseRules.isUntimed(focusActive = false, sessionTimerEnabled = false))
        assertFalse(PauseRules.isUntimed(focusActive = false, sessionTimerEnabled = true))
        assertFalse(PauseRules.isUntimed(focusActive = true, sessionTimerEnabled = false))
    }

    @Test
    fun `the answer decides how long the session is`() {
        assertEquals(
            listOf(5, 10, 5),
            Purpose.offered(hasFriends = true).map { it.minutes }
        )
        assertEquals(
            listOf(Purpose.SOMETHING, Purpose.NOTHING),
            Purpose.offered(hasFriends = false)
        )
    }
}
