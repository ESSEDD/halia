package app.halia.domain.session

import app.halia.domain.session.TimeGate.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeGateTest {

    @Test
    fun `the pause applies when enabled or when a focus window is active`() {
        assertTrue(TimeGate.isGated(pauseEnabled = true, focusActive = false))
        assertTrue(TimeGate.isGated(pauseEnabled = false, focusActive = true))
        assertTrue(TimeGate.isGated(pauseEnabled = true, focusActive = true))
        assertFalse(TimeGate.isGated(pauseEnabled = false, focusActive = false))
    }

    @Test
    fun `a blocking focus window wins, even with the pause off`() {
        assertEquals(
            Entry.FOCUS_BLOCK,
            TimeGate.onEntry(false, focusActive = true, focusBlocks = true)
        )
        assertEquals(
            Entry.FOCUS_BLOCK,
            TimeGate.onEntry(true, focusActive = true, focusBlocks = true)
        )
    }

    @Test
    fun `a long-pause focus window gates the app even with the pause off`() {
        assertEquals(
            Entry.NEEDS_SESSION,
            TimeGate.onEntry(false, focusActive = true, focusBlocks = false)
        )
    }

    @Test
    fun `without focus the app is gated only when its pause is on`() {
        assertEquals(
            Entry.NEEDS_SESSION,
            TimeGate.onEntry(true, focusActive = false, focusBlocks = false)
        )
        assertEquals(
            Entry.NOT_GATED,
            TimeGate.onEntry(false, focusActive = false, focusBlocks = false)
        )
    }

    @Test
    fun `a block flag without an active window is ignored`() {
        assertEquals(
            Entry.NOT_GATED,
            TimeGate.onEntry(false, focusActive = false, focusBlocks = true)
        )
        assertEquals(
            Entry.NEEDS_SESSION,
            TimeGate.onEntry(true, focusActive = false, focusBlocks = true)
        )
    }
}
