package app.halia.screens

import androidx.compose.runtime.Composable
import app.halia.Samples
import app.halia.Screenshots
import app.halia.apps.AppState
import app.halia.design.Sky
import app.halia.settings.Permissions
import app.halia.welcome.AppGoal
import app.halia.welcome.AppsStep
import app.halia.welcome.BatteryStep
import app.halia.welcome.GoalsStep
import app.halia.welcome.HelloStep
import app.halia.welcome.PermissionsStep
import app.halia.welcome.Pick
import org.junit.Test

class WelcomeScreenshots : Screenshots() {

    private val picks = Samples.apps.map { app ->
        val settings = Samples.settings.chosen(app.packageName).copy(enabled = true)
        val state = AppState(app, 0, 0, 0, settings, isAdded = app == Samples.forum)
        Pick(state, isPicked = app != Samples.reddit)
    }

    private fun step(name: String, content: @Composable () -> Unit) {
        app("welcome-$name") { Sky(content = content) }
        app("welcome-$name-large-text", fontScale = 2f) { Sky(content = content) }
    }

    @Composable
    private fun Access(accessibility: Boolean, overlay: Boolean = false) =
        PermissionsStep(Permissions(accessibility, overlay, false, false), {}, {}, {})

    @Test
    fun `what Halia is`() = step("1-hello") { HelloStep {} }

    @Test
    fun `which apps`() = step("2-apps") { AppsStep(picks, { _, _ -> }, {}, {}) }

    @Test
    fun accessibility() = step("3-access") { Access(accessibility = false) }

    @Test
    fun `back from turning accessibility on`() = step("4-overlay") { Access(accessibility = true) }

    @Test
    fun `both permissions`() = step("5-done") { Access(accessibility = true, overlay = true) }

    @Test
    fun battery() = step("6-battery") { BatteryStep(isUnrestricted = false, {}, {}) }

    @Test
    fun goals() {
        val goals = listOf(
            AppGoal(Samples.instagram, 25, average = 34),
            AppGoal(Samples.youtube, null, average = 52),
            AppGoal(Samples.tikTok, 10, average = 12),
            AppGoal(Samples.forum, 15, average = 15)
        )
        step("7-goals") { GoalsStep(goals, isFirst = false, { _, _ -> }, {}) }
        app("welcome-7-goals-first", height = 1_000) {
            val first = goals.map { it.copy(minutes = 10, average = null) }
            Sky {
                GoalsStep(first, isFirst = true, { _, _ -> }, {}, Samples.tikTok.packageName)
            }
        }
    }
}
