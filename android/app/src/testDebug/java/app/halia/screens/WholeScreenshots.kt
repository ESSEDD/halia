package app.halia.screens

import androidx.compose.runtime.Composable
import app.halia.Samples
import app.halia.Screenshots
import app.halia.apps.AppState
import app.halia.apps.AppsScreen
import app.halia.design.Sky
import app.halia.domain.history.Tally
import app.halia.main.Tab
import app.halia.main.TabsFrame
import app.halia.progress.ProgressScreen
import app.halia.progress.ProgressState
import app.halia.settings.Permissions
import app.halia.settings.SettingsLinks
import app.halia.settings.SettingsScreen
import app.halia.settings.SettingsState
import app.halia.today.TodayScreen
import app.halia.today.TodayState
import org.junit.Test

/** Each tab as it is seen on a phone, with the bar under it. */
class WholeScreenshots : Screenshots() {

    private fun tab(name: String, tab: Tab, content: @Composable () -> Unit) =
        app(name) { Sky { TabsFrame(tab, {}, content) } }

    @Test
    fun today() = tab("tab-today", Tab.TODAY) {
        TodayScreen(
            TodayState.of(Samples.now, Samples.day, Samples.apps, Samples.goalsByApp, null)
        ) {
        }
    }

    @Test
    fun progress() = tab("tab-progress", Tab.PROGRESS) {
        val since = Samples.date.minusDays(60)
        ProgressScreen(ProgressState.of(Samples.weeks, since, Samples.apps) { false }) {}
    }

    @Test
    fun apps() = tab("tab-apps", Tab.APPS) {
        val apps = Samples.apps.map { app ->
            val tally = Samples.day.apps[app.packageName] ?: Tally()
            val settings = Samples.settings.chosen(app.packageName)
            AppState(app, tally.usageSeconds / 60, tally.opens, tally.stayedOut, settings)
        }
        AppsScreen(apps, {}, {}, {}, {})
    }

    @Test
    fun settings() = tab("tab-settings", Tab.SETTINGS) {
        val links = SettingsLinks({}, {}, {}, {}, {}, {}, {}, {}, {})
        val permissions = Permissions(true, true, true, true)
        SettingsScreen(SettingsState(Samples.settings, permissions, Samples.apps), links, {}, {})
    }
}
