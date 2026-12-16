package app.halia.screens

import androidx.compose.runtime.Composable
import app.halia.Samples
import app.halia.Screenshots
import app.halia.apps.AddAppScreen
import app.halia.apps.AppActions
import app.halia.apps.AppScreen
import app.halia.apps.AppState
import app.halia.apps.AppsScreen
import app.halia.apps.GeneralGoal
import app.halia.data.settings.AppSettings
import app.halia.data.settings.CustomApp
import app.halia.design.AppLook
import app.halia.design.Sky
import app.halia.domain.history.Tally
import app.halia.domain.pause.Level
import app.halia.wait.Lowering
import app.halia.wait.WaitContent
import org.junit.Test

class AppsScreenshots : Screenshots() {

    private val apps = Samples.apps.map { app ->
        val tally = Samples.day.apps[app.packageName] ?: Tally()
        AppState(
            app = app,
            minutes = tally.usageSeconds / 60,
            opens = tally.opens,
            stayedOut = tally.stayedOut,
            settings = Samples.settings.chosen(app.packageName),
            night = Samples.settings.night,
            generalGoal = GeneralGoal(50, listOf("Instagram", "TikTok", "Foro")),
            isAdded = app == Samples.forum,
            hasSession = app == Samples.forum
        )
    }

    private fun state(app: AppLook) = apps.single { it.app == app }

    @Composable
    private fun Apps() = Sky { AppsScreen(apps, {}, {}, {}, {}) }

    @Composable
    private fun One(state: AppState) = Sky { AppScreen(state, AppActions({}, {}, {}, {}, {})) }

    @Test
    fun `the list of apps`() {
        app("apps") { Apps() }
        app("apps-large-text", height = 2_000, fontScale = 2f) { Apps() }
    }

    @Test
    fun `an app with Reels and Explore`() {
        app("app-instagram", height = 1_600) { One(state(Samples.instagram)) }
        app("app-instagram-large-text", height = 3_700, fontScale = 2f) {
            One(state(Samples.instagram))
        }
    }

    @Test
    fun `Reels with a quota, or always there from before`() {
        val instagram = state(Samples.instagram)
        app("app-instagram-quota", height = 1_600) {
            One(instagram.copy(settings = instagram.settings.copy(shortFormQuota = true)))
        }
        app("app-instagram-shown", height = 1_600) {
            One(instagram.copy(settings = instagram.settings.copy(blockShortForm = false)))
        }
    }

    @Test
    fun `an app with a quota of videos`() = app("app-tiktok", height = 1_850) {
        One(state(Samples.tikTok).let { it.copy(settings = it.settings.copy(pause = true)) })
    }

    @Test
    fun `Facebook, with its Reels hidden, and in sight for who already had it`() {
        val settings = AppSettings(goalMinutes = 10, blockShortForm = true)
        val general = GeneralGoal(35, listOf("Instagram", "Facebook"))
        val facebook = AppState(Samples.facebook, 4, 1, 0, settings, generalGoal = general)
        app("app-facebook", height = 1_500) { One(facebook) }
        app("app-facebook-large-text", height = 2_400, fontScale = 2f) { One(facebook) }
        app("app-facebook-shown", height = 1_600) {
            One(facebook.copy(settings = settings.copy(blockShortForm = false)))
        }
    }

    @Test
    fun `an app the user added`() = app("app-added", height = 1_250) { One(state(Samples.forum)) }

    @Test
    fun `an app that is off`() = app("app-off") { One(state(Samples.reddit)) }

    @Test
    fun `adding an app`() = app("app-add") {
        val found = listOf("Ajedrez", "Cocina", "Foro", "Noticias", "Recetas")
        Sky { AddAppScreen(found.map { CustomApp("org.example.$it", it) }, {}, {}) }
    }

    @Test
    fun `waiting to turn an app off`() {
        val turnOff = Lowering.TurnOff(Samples.instagram)
        app("wait") { WaitContent(turnOff, 18_000, {}, {}) }
        app("wait-over") {
            WaitContent(Lowering.LowerLevel(null, Level.GENTLE, Level.GENTLE), 0, {}, {})
        }
        app("wait-large-text", fontScale = 2f) { WaitContent(turnOff, 18_000, {}, {}) }
    }
}
