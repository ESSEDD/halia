package app.halia.screens

import androidx.compose.runtime.Composable
import app.halia.Samples
import app.halia.Screenshots
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.NightSettings
import app.halia.design.Sky
import app.halia.domain.pause.Level
import app.halia.settings.AboutPage
import app.halia.settings.AppLevelPage
import app.halia.settings.GoalPage
import app.halia.settings.LevelPage
import app.halia.settings.NightPage
import app.halia.settings.PageActions
import app.halia.settings.Permissions
import app.halia.settings.SchedulePage
import app.halia.settings.SchedulesPage
import app.halia.settings.SettingsLinks
import app.halia.settings.SettingsScreen
import app.halia.settings.SettingsState
import org.junit.Test

class SettingsScreenshots : Screenshots() {

    private val work = FocusSchedule(
        id = "1",
        name = "Trabajo",
        days = 0b0011111,
        start = 9 * 60,
        end = 14 * 60,
        apps = setOf(Samples.instagram.packageName, Samples.forum.packageName)
    )
    private val afternoon =
        work.copy(id = "2", name = "La tarde", days = 0b0010101, block = false, enabled = false)
    private val settings = Samples.settings.copy(
        night = NightSettings(enabled = true),
        focusSchedules = listOf(work, afternoon)
    )
    private val actions = PageActions({}, {}, {})

    private fun page(name: String, height: Int = 844, content: @Composable () -> Unit) =
        app(name, height) { Sky(content = content) }

    @Composable
    private fun All() = Sky {
        val links = SettingsLinks({}, {}, {}, {}, {}, {}, {}, {}, {})
        val permissions = Permissions(
            accessibility = true,
            overlay = true,
            battery = false,
            notifications = true
        )
        SettingsScreen(SettingsState(settings, permissions, Samples.apps), links, {}, {})
    }

    @Test
    fun `all the settings`() {
        app("settings", height = 1_520) { All() }
        app("settings-large-text", height = 2_900, fontScale = 2f) { All() }
    }

    @Test
    fun level() {
        page("settings-level", 1_240) { LevelPage(settings, actions) }
        app("settings-level-large-text", height = 2_400, fontScale = 2f) {
            Sky { LevelPage(settings, actions) }
        }
    }

    @Test
    fun `the level of an app`() = page("settings-level-app") {
        val firm = settings.withLevel(Samples.instagram.packageName, Level.FIRM)
        AppLevelPage(firm, Samples.instagram, actions)
    }

    @Test
    fun night() = page("settings-night") { NightPage(settings, actions) }

    @Test
    fun goal() = page("settings-goal") { GoalPage(settings, Samples.apps, {}, {}) }

    @Test
    fun schedules() = page("settings-schedules") { SchedulesPage(settings, actions, {}, {}) }

    @Test
    fun `a schedule`() {
        page("settings-schedule", 1_280) { SchedulePage(work, false, Samples.apps, {}, {}) }
        app("settings-schedule-large-text", height = 2_000, fontScale = 2f) {
            Sky { SchedulePage(work, false, Samples.apps, {}, {}) }
        }
    }

    @Test
    fun about() = page("settings-about") { AboutPage("2.0", {}) }
}
