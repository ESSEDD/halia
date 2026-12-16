package app.halia.capture

import android.view.accessibility.AccessibilityEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EventTraceTest {

    private val trace = EventTrace()

    private fun send(app: String, index: Int = 0) = trace.add(
        @Suppress("DEPRECATION") // the replacement needs API 30
        AccessibilityEvent.obtain(AccessibilityEvent.TYPE_VIEW_SCROLLED).apply {
            packageName = app
            className = "android.view.ViewGroup"
            contentDescription = "Ana López"
            text += "A post of Ana"
            fromIndex = index
        }
    )

    @Test
    fun `it says what happened, never a text`() {
        send("com.example.one", index = 7)
        val written = trace.write()
        assertTrue(written, "TYPE_VIEW_SCROLLED android.view.ViewGroup" in written)
        assertTrue(written, "index=7," in written)
        assertFalse(written, "Ana" in written)
    }

    @Test
    fun `it keeps the last events of one app`() {
        send("com.example.one")
        repeat(200) { send("com.example.two", index = it) }
        val lines = trace.write().trim().lines()
        assertEquals(150, lines.size)
        assertTrue("index=50," in lines.first())
    }
}
