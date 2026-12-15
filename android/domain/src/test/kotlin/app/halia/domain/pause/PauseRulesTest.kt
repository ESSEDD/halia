package app.halia.domain.pause

import app.halia.domain.pause.PauseRules.Screen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseRulesTest {

    @Test
    fun `the configured pause is clamped to 1-10 seconds`() {
        assertEquals(1, PauseRules.baseSeconds(0, isNight = false, nightFriction = true))
        assertEquals(1, PauseRules.baseSeconds(-5, isNight = false, nightFriction = true))
        assertEquals(2, PauseRules.baseSeconds(2, isNight = false, nightFriction = true))
        assertEquals(10, PauseRules.baseSeconds(10, isNight = false, nightFriction = true))
        assertEquals(10, PauseRules.baseSeconds(60, isNight = false, nightFriction = true))
    }

    @Test
    fun `the pause doubles at night only with extended night friction`() {
        assertEquals(4, PauseRules.baseSeconds(2, isNight = true, nightFriction = true))
        assertEquals(2, PauseRules.baseSeconds(2, isNight = true, nightFriction = false))
        assertEquals(20, PauseRules.baseSeconds(15, isNight = true, nightFriction = true))
    }

    @Test
    fun `first and second open in the window`() {
        assertEquals(2, PauseRules.interceptSeconds(2, repeatCount = 1, overGoal = false))
        assertEquals(5, PauseRules.interceptSeconds(2, repeatCount = 2, overGoal = false))
        assertEquals(9, PauseRules.interceptSeconds(6, repeatCount = 2, overGoal = false))
    }

    @Test
    fun `third and later opens in the window`() {
        assertEquals(10, PauseRules.interceptSeconds(2, repeatCount = 3, overGoal = false))
        assertEquals(12, PauseRules.interceptSeconds(4, repeatCount = 3, overGoal = false))
        assertEquals(14, PauseRules.interceptSeconds(6, repeatCount = 21, overGoal = false))
    }

    @Test
    fun `a repeat count of 0 or less is treated as a first open`() {
        assertEquals(2, PauseRules.interceptSeconds(2, repeatCount = 0, overGoal = false))
        assertEquals(2, PauseRules.interceptSeconds(2, repeatCount = -1, overGoal = false))
    }

    @Test
    fun `over the goal the pause lasts at least 8 seconds`() {
        assertEquals(8, PauseRules.interceptSeconds(2, repeatCount = 1, overGoal = true))
        assertEquals(8, PauseRules.interceptSeconds(2, repeatCount = 2, overGoal = true))
        assertEquals(10, PauseRules.interceptSeconds(2, repeatCount = 3, overGoal = true))
        assertEquals(9, PauseRules.interceptSeconds(9, repeatCount = 1, overGoal = true))
    }

    @Test
    fun `the pause never exceeds 20 seconds`() {
        assertEquals(20, PauseRules.interceptSeconds(20, repeatCount = 1, overGoal = false))
        assertEquals(20, PauseRules.interceptSeconds(20, repeatCount = 3, overGoal = true))
        assertEquals(20, PauseRules.interceptSeconds(14, repeatCount = 3, overGoal = false))
        assertEquals(20, PauseRules.interceptSeconds(40, repeatCount = 1, overGoal = false))
    }

    @Test
    fun `the longest night pause on a third open is capped at 20`() {
        val base = PauseRules.baseSeconds(10, isNight = true, nightFriction = true)
        assertEquals(20, PauseRules.interceptSeconds(base, repeatCount = 3, overGoal = true))
    }

    @Test
    fun `a focus window always waits exactly 20 seconds (v1 quirk)`() {
        // The intercept pause is capped at 20 and focus raises it to at least 20, so escalation,
        // night and the configured length make no difference during a focus window.
        for (base in 1..20) {
            for (repeat in 1..4) {
                val seconds = PauseRules.interceptSeconds(base, repeat, overGoal = false)
                assertEquals(20, PauseRules.withFocus(seconds, focusActive = true))
            }
        }
    }

    @Test
    fun `without focus the pause is unchanged`() {
        assertEquals(2, PauseRules.withFocus(2, focusActive = false))
        assertEquals(25, PauseRules.withFocus(25, focusActive = true))
    }

    @Test
    fun `the emergency skip is offered when enabled and outside focus windows`() {
        assertTrue(PauseRules.offersEmergencySkip(enabled = true, focusActive = false))
        assertFalse(PauseRules.offersEmergencySkip(enabled = true, focusActive = true))
        assertFalse(PauseRules.offersEmergencySkip(enabled = false, focusActive = false))
    }

    @Test
    fun `session lengths offered`() {
        assertEquals(listOf(5, 10, 15), PauseRules.sessionMinutes(focusActive = false))
        assertEquals(listOf(5), PauseRules.sessionMinutes(focusActive = true))
    }

    @Test
    fun `the pause is untimed only when the timer is off, outside practice and focus`() {
        assertTrue(PauseRules.isUntimed(false, focusActive = false, sessionTimerEnabled = false))
        assertFalse(PauseRules.isUntimed(false, focusActive = false, sessionTimerEnabled = true))
        assertFalse(PauseRules.isUntimed(false, focusActive = true, sessionTimerEnabled = false))
        assertFalse(PauseRules.isUntimed(true, focusActive = false, sessionTimerEnabled = false))
    }

    @Test
    fun `a focus block wins over everything`() {
        assertEquals(Screen.FOCUS_BLOCK, PauseRules.screen(true, overGoal = true, untimed = true))
        assertEquals(Screen.FOCUS_BLOCK, PauseRules.screen(true, overGoal = false, untimed = false))
    }

    @Test
    fun `over the goal shows the over-goal screen unless the session is untimed`() {
        assertEquals(Screen.OVER_GOAL, PauseRules.screen(false, overGoal = true, untimed = false))
        assertEquals(Screen.STANDARD, PauseRules.screen(false, overGoal = true, untimed = true))
        assertEquals(Screen.STANDARD, PauseRules.screen(false, overGoal = false, untimed = false))
    }
}
