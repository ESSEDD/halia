package app.halia.domain.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class FocusRulesTest {

    private data class Window(val name: String, val block: Boolean)

    private val pauseA = Window("a", block = false)
    private val pauseB = Window("b", block = false)
    private val blockA = Window("c", block = true)
    private val blockB = Window("d", block = true)

    private fun strongest(vararg w: Window) = FocusRules.strongest(w.toList()) { it.block }

    @Test
    fun `no active window`() {
        assertNull(strongest())
    }

    @Test
    fun `a total block wins over a long pause`() {
        assertSame(blockA, strongest(pauseA, blockA))
        assertSame(blockA, strongest(blockA, pauseA))
    }

    @Test
    fun `among equals the first one wins`() {
        assertSame(pauseA, strongest(pauseA, pauseB))
        assertSame(blockA, strongest(pauseA, blockA, blockB))
    }

    @Test
    fun `a window start within 12 hours is re-checked 1500 ms after it starts`() {
        assertEquals(1_500L, FocusRules.boundaryCheckDelay(0L))
        assertEquals(60_000L + 1_500L, FocusRules.boundaryCheckDelay(60_000L))
        assertEquals(12 * 3600_000L + 1_500L, FocusRules.boundaryCheckDelay(12 * 3600_000L))
    }

    @Test
    fun `no re-check without a start or beyond 12 hours`() {
        assertNull(FocusRules.boundaryCheckDelay(null))
        assertNull(FocusRules.boundaryCheckDelay(12 * 3600_000L + 1))
    }
}
