package app.halia.domain.shortform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortFormRulesTest {

    @Test
    fun `the quota of a day is 10 minutes`() {
        assertFalse(ShortFormRules.isQuotaSpent(seconds = 599))
        assertTrue(ShortFormRules.isQuotaSpent(seconds = 600))
    }

    @Test
    fun `the bottom navigation zone starts at 78 percent of the screen`() {
        assertEquals(1684, ShortFormRules.bottomNavTop(2160)) // 1684.8 truncated
        // 0.78f is slightly below 0.78, so an exact 1872 comes out as 1871.99… and truncates
        assertEquals(1871, ShortFormRules.bottomNavTop(2400))
    }

    @Test
    fun `a tab counts only inside the bottom zone`() {
        assertFalse(ShortFormRules.isInBottomNav(top = 1870, screenHeight = 2400))
        assertTrue(ShortFormRules.isInBottomNav(top = 1871, screenHeight = 2400))
        assertTrue(ShortFormRules.isInBottomNav(top = 2300, screenHeight = 2400))
        assertFalse("a Reels label in the feed", ShortFormRules.isInBottomNav(300, 2400))
    }
}
