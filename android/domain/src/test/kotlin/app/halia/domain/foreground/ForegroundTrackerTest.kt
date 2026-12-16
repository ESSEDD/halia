package app.halia.domain.foreground

import app.halia.domain.foreground.ForegroundTracker.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HALIA = "halia"
private const val VIDEO = "video"
private const val SOCIAL = "social"
private const val LAUNCHER = "launcher"

class ForegroundTrackerTest {

    private val tracker = ForegroundTracker(HALIA) { it == VIDEO || it == SOCIAL }

    private fun window(app: String, active: String? = app, nowMs: Long = 0) =
        tracker.onWindow(app, nowMs) { active }
    private fun recheck(active: String?, nowMs: Long = 0) = tracker.onRecheck(active, nowMs)
    private fun content(app: String, nowMs: Long, active: String? = app) =
        tracker.onContent(app, nowMs) { active }

    @Test
    fun `an app opens, changes and closes`() {
        assertEquals(Entry(VIDEO, previous = ""), window(VIDEO))
        assertFalse(window(VIDEO)!!.isNew)
        assertEquals(Entry(SOCIAL, previous = VIDEO), window(SOCIAL))
        assertEquals(Entry(LAUNCHER, previous = SOCIAL), window(LAUNCHER))
        assertEquals(LAUNCHER, tracker.app)
    }

    @Test
    fun `a window of another app does not count while a supervised one is active`() {
        window(VIDEO)
        assertNull(window(LAUNCHER, active = VIDEO))
        assertEquals(VIDEO, tracker.app)
        // With no active window to compare with, the event is all there is
        assertEquals(Entry(LAUNCHER, previous = VIDEO), window(LAUNCHER, active = null))
    }

    @Test
    fun `the second look corrects a masked launch and a missed exit`() {
        window(LAUNCHER)
        assertEquals(Entry(VIDEO, previous = LAUNCHER), recheck(VIDEO))
        assertEquals(Entry(LAUNCHER, previous = VIDEO), recheck(LAUNCHER))
    }

    @Test
    fun `the second look changes nothing when there is nothing to correct`() {
        window(VIDEO)
        listOf(null, VIDEO, HALIA, "com.android.systemui", "some.inputmethod.latin").forEach {
            assertNull(it, recheck(it))
        }
        window(LAUNCHER)
        assertNull(recheck("another"))
    }

    @Test
    fun `content tells of an app whose window was missed`() {
        assertEquals(Entry(VIDEO, previous = ""), content(VIDEO, nowMs = 5_000))
        assertNull(content(VIDEO, nowMs = 5_001))
    }

    @Test
    fun `content tells when the user is back from a screen of Halia`() {
        window(VIDEO)
        tracker.onOwnScreen(nowMs = 3_000)
        content(VIDEO, nowMs = 4_000) // still opening: the active window is not to be trusted
        assertTrue(tracker.isOwnScreenOpen)
        content(VIDEO, nowMs = 5_000, active = HALIA)
        assertTrue(tracker.isOwnScreenOpen)
        content(VIDEO, nowMs = 5_900) // it looks once a second at most
        assertTrue(tracker.isOwnScreenOpen)
        content(VIDEO, nowMs = 6_001)
        assertFalse(tracker.isOwnScreenOpen)
    }

    @Test
    fun `a late window of the app behind the pause is not a return`() {
        window(VIDEO)
        tracker.onOwnScreen(nowMs = 1_000)
        assertNull(window(VIDEO, nowMs = 1_200)) // the pause is still opening
        assertNull(window(VIDEO, active = HALIA, nowMs = 9_000))
        assertNull(window(VIDEO, active = null, nowMs = 9_000))
        assertNull(recheck(HALIA, nowMs = 9_500))
        assertTrue(tracker.isOwnScreenOpen)
    }

    @Test
    fun `a window that is really active ends the pause`() {
        window(VIDEO)
        tracker.onOwnScreen(nowMs = 1_000)
        assertEquals(Entry(VIDEO, previous = VIDEO), window(VIDEO, nowMs = 9_000))
        assertFalse(tracker.isOwnScreenOpen)
        tracker.onOwnScreen(nowMs = 10_000)
        assertEquals(Entry(LAUNCHER, previous = VIDEO), window(LAUNCHER, nowMs = 19_000))
    }

    @Test
    fun `the second look ends the pause without any window`() {
        window(VIDEO)
        tracker.onOwnScreen(nowMs = 1_000)
        assertNull(recheck(VIDEO, nowMs = 1_500))
        assertEquals(Entry(VIDEO, previous = VIDEO), recheck(VIDEO, nowMs = 2_500))
        assertFalse(tracker.isOwnScreenOpen)
    }

    @Test
    fun `an app that is not the active window has not opened`() {
        window(LAUNCHER)
        assertNull(window(VIDEO, active = LAUNCHER))
        assertNull(content(VIDEO, nowMs = 1, active = LAUNCHER))
        assertEquals(LAUNCHER, tracker.app)
        // With no active window to compare with, the event is all there is
        assertEquals(Entry(VIDEO, previous = LAUNCHER), window(VIDEO, active = null))
    }
}
