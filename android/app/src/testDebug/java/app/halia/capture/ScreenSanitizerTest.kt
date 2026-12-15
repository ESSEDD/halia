package app.halia.capture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenSanitizerTest {

    private val sanitizer = ScreenSanitizer()

    @Test
    fun `texts become numbered placeholders`() {
        assertEquals("text-1", sanitizer.text("Ana López"))
        assertEquals("text-2", sanitizer.text("12 likes"))
        assertNull(sanitizer.text(null))
        assertEquals("", sanitizer.text("  "))
        assertEquals("-", sanitizer.text("7"))
    }

    @Test
    fun `only the fixed labels survive, alone or inside a longer text`() {
        assertEquals("Shorts", sanitizer.text(" shorts "))
        assertEquals("text-1 Reels", sanitizer.text("Reels de ana.lopez"))
    }

    @Test
    fun `handles keep their shape, not their name`() {
        assertEquals("@handle-1", sanitizer.text("@ana.lopez"))
        assertEquals("text-2 @", sanitizer.text("by @ana.lopez"))
    }

    @Test
    fun `long texts stay too long to be a name`() {
        val long = sanitizer.text("@" + "a".repeat(40)).orEmpty()
        assertEquals(41, long.length)
        assertFalse("aa" in long)
    }

    @Test
    fun `only resource names and class names pass`() {
        assertEquals("com.app:id/clips_tab", sanitizer.viewId("com.app:id/clips_tab"))
        assertNull(sanitizer.viewId("story_ana.lopez"))
        assertNull(sanitizer.viewId("com.app:id/user_12345678"))
        assertEquals("android.widget.Button", sanitizer.className("android.widget.Button"))
        assertNull(sanitizer.className("Ana López"))
    }
}
