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

    private fun window(app: String, active: String? = app) = tracker.onWindow(app) { active }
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
        assertEquals(Entry(VIDEO, previous = LAUNCHER), tracker.onRecheck(VIDEO))
        assertEquals(Entry(LAUNCHER, previous = VIDEO), tracker.onRecheck(LAUNCHER))
    }

    @Test
    fun `the second look changes nothing when there is nothing to correct`() {
        window(VIDEO)
        listOf(null, VIDEO, HALIA, "com.android.systemui", "some.inputmethod.latin").forEach {
            assertNull(it, tracker.onRecheck(it))
        }
        window(LAUNCHER)
        assertNull(tracker.onRecheck("another"))
    }

    @Test
    fun `content tells of an app whose window was missed`() {
        assertEquals(Entry(VIDEO, previous = ""), content(VIDEO, nowMs = 5_000))
        assertNull(content(VIDEO, nowMs = 5_001))
    }

    @Test
    fun `content tells when the user is back from a screen of Halia`() {
        window(VIDEO)
        tracker.onOwnScreen()
        content(VIDEO, nowMs = 5_000, active = HALIA)
        assertTrue(tracker.isOwnScreenOpen)
        content(VIDEO, nowMs = 5_900) // it looks once a second at most
        assertTrue(tracker.isOwnScreenOpen)
        content(VIDEO, nowMs = 6_001)
        assertFalse(tracker.isOwnScreenOpen)
    }
}
