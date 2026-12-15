package app.halia.domain.shortform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionCooldownTest {

    private val t0 = 50_000_000L

    @Test
    fun `the first action is allowed`() {
        assertTrue(ActionCooldown().tryAcquire(t0, ActionCooldown.EXIT_MS))
    }

    @Test
    fun `a repeat within the interval is refused, at the interval it is allowed`() {
        val c = ActionCooldown()
        c.tryAcquire(t0, ActionCooldown.EXIT_MS)
        assertFalse(c.tryAcquire(t0 + 1_299, ActionCooldown.EXIT_MS))
        assertTrue(c.tryAcquire(t0 + 1_300, ActionCooldown.EXIT_MS))
    }

    @Test
    fun `a refused attempt does not restart the cooldown`() {
        val c = ActionCooldown()
        c.tryAcquire(t0, ActionCooldown.PROMPT_MS)
        assertFalse(c.tryAcquire(t0 + 1_000, ActionCooldown.PROMPT_MS))
        assertTrue(c.tryAcquire(t0 + 1_500, ActionCooldown.PROMPT_MS))
    }

    @Test
    fun `a shared cooldown is checked with each action's own interval`() {
        val c = ActionCooldown()
        c.tryAcquire(t0, ActionCooldown.EXIT_MS)
        // 1.25 s later: a tab tap (1.2 s) may go back, an exit (1.3 s) may not
        assertFalse(c.tryAcquire(t0 + 1_250, ActionCooldown.EXIT_MS))
        assertTrue(c.tryAcquire(t0 + 1_250, ActionCooldown.TAB_TAP_MS))
    }

    @Test
    fun `right after boot the first action waits for the interval (v1 quirk)`() {
        // The last action time starts at 0 on a clock that starts at boot
        val c = ActionCooldown()
        assertFalse(c.tryAcquire(1_000L, ActionCooldown.EXIT_MS))
        assertTrue(c.tryAcquire(1_300L, ActionCooldown.EXIT_MS))
    }
}
