package app.halia.data.settings

import app.halia.domain.pause.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `an app follows the general level unless it has its own`() {
        val firm = Settings(pause = PauseSettings(Level.FIRM))
        assertEquals(Level.FIRM, firm.level(app))
        val own = firm.withApp(app) { it.copy(level = Level.GENTLE) }
        assertEquals(Level.GENTLE, own.level(app))
        assertEquals(Level.FIRM, own.level("org.example"))
    }

    @Test
    fun `the challenge at night depends on the hours, on the app and on its level`() {
        val on = Settings()
        assertTrue(on.hasNightChallenge(app))
        assertFalse(on.copy(night = NightSettings(enabled = false)).hasNightChallenge(app))
        assertFalse(on.withApp(app) { it.copy(nightChallenge = false) }.hasNightChallenge(app))
        assertFalse(on.withApp(app) { it.copy(level = Level.GENTLE) }.hasNightChallenge(app))
    }

    @Test
    fun `only apps that are on and have a goal count`() {
        val settings = Settings()
            .withApp(app) { it.copy(goalMinutes = 20) }
            .withApp("off") { it.copy(goalMinutes = 10, enabled = false) }
        assertEquals(mapOf(app to 20), settings.goals(listOf(app, "off", "none")))
    }

    private val old = Settings(dailyGoalMinutes = 60)

    private fun goals(settings: Settings) = settings.goals(settings.apps.keys)

    @Test
    fun `the old goal is shared out by use and adds up to the same`() {
        val use =
            mapOf(app to 3_000, YOUTUBE to 2_000, TIKTOK to 1_000, "com.reddit.frontpage" to 0)
        val new = old.withGoalPerApp(use)
        assertEquals(mapOf(app to 30, YOUTUBE to 20, TIKTOK to 10), goals(new))
        assertNull(new.dailyGoalMinutes)
        assertEquals("only once", new, new.withGoalPerApp(mapOf(app to 1)))
    }

    @Test
    fun `apps that are off or no longer in Halia get no goal`() {
        val off = old.withApp(YOUTUBE) { it.copy(enabled = false) }
        val new = off.withGoalPerApp(mapOf(app to 10, YOUTUBE to 90, "org.example.gone" to 50))
        assertEquals(mapOf(app to 60), goals(new))
        assertFalse("org.example.gone" in new.apps)
    }

    @Test
    fun `without recorded use the old goal goes to the apps with a pause`() {
        val added = old.copy(customApps = listOf(CustomApp("org.example", "Example")))
        val new = added.withGoalPerApp(emptyMap())
        assertEquals(mapOf(app to 20, YOUTUBE to 20, "org.example" to 20), goals(new))
    }

    @Test
    fun `an app the user had added goes on as it was when Halia gets to know it`() {
        val notes = CustomApp("org.example", "Example")
        val old = Settings(customApps = listOf(CustomApp(FACEBOOK, "Facebook"), notes))
            .copy(apps = emptyMap())
        val new = old.withoutKnownAsAdded()
        assertEquals(listOf(notes), new.customApps)
        assertEquals(AppSettings(), new.app(FACEBOOK))
        assertFalse(old.copy(customApps = emptyList()).app(FACEBOOK).pause)

        val mine = AppSettings(pause = false, goalMinutes = 15)
        val changed = old.copy(apps = mapOf(FACEBOOK to mine)).withoutKnownAsAdded()
        assertEquals(mine, changed.app(FACEBOOK))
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

    private companion object {
        const val YOUTUBE = "com.google.android.youtube"
        const val FACEBOOK = "com.facebook.katana"
        const val TIKTOK = "com.zhiliaoapp.musically"
    }
}
