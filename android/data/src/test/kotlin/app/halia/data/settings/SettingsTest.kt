package app.halia.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {

    private val app = "com.instagram.android"
    private val schedule = FocusSchedule("id", "Work", 0, 31, 540, 840, apps = setOf(app))

    @Test
    fun `turning an app off turns everything off and remembers what was chosen`() {
        val on = Settings().withApp(app) { it.copy(blockExplore = false) }
        val off = on.withApp(app) { it.copy(enabled = false) }

        assertEquals(AppSettings.OFF, off.app(app))
        assertFalse(off.app(app).pause || off.app(app).blockShortForm)
        assertTrue(off.chosen(app).blockShortForm)
        assertEquals(on.app(app), off.withApp(app) { it.copy(enabled = true) }.app(app))
    }

    @Test
    fun `a schedule does not apply to an app that is off nor to one it does not name`() {
        val settings = Settings().withSchedule(schedule)
        assertEquals(listOf(schedule), settings.schedules(app))
        assertEquals(emptyList<FocusSchedule>(), settings.schedules("org.example"))
        val off = settings.withApp(app) { it.copy(enabled = false) }
        assertEquals(emptyList<FocusSchedule>(), off.schedules(app))
    }

    @Test
    fun `saving a schedule again changes it in its place`() {
        val other = schedule.copy(id = "other")
        val changed = schedule.copy(name = "Study")
        val settings = Settings().withSchedule(schedule).withSchedule(other).withSchedule(changed)
        assertEquals(listOf(changed, other), settings.focusSchedules)
    }
}
