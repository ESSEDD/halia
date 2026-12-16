package app.halia.pause

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import app.halia.AppTargets
import app.halia.HaliaApp
import app.halia.MainActivity
import app.halia.TimePromptActivity
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.PauseSettings
import app.halia.data.settings.Settings
import app.halia.domain.history.HistoryEvent
import java.time.Duration
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock

/** The pause as the service opens it, and what each button does. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-rES-w390dp-h844dp")
class PauseTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val data = (RuntimeEnvironment.getApplication() as HaliaApp).data

    @Before
    fun load() = runBlocking {
        data.awaitLoaded()
        data.settings.update { Settings(onboardingDone = true, pause = PauseSettings(seconds = 2)) }
        // The countdown draws all the time: the clock only moves when the test says so
        compose.mainClock.autoAdvance = false
    }

    private fun open(app: String = APP, reason: Intent.() -> Unit = {}): TimePromptActivity {
        val intent = Intent().putExtra(TimePromptActivity.EXTRA_PACKAGE, app).apply(reason)
        val activity = Robolectric.buildActivity(TimePromptActivity::class.java, intent)
        return activity.setup().get().also { compose.mainClock.advanceTimeBy(500) }
    }

    private fun openedBefore(times: Int) = repeat(times) {
        data.history.record(HistoryEvent.PauseShown(APP, System.currentTimeMillis()))
    }

    private fun timeUp(videos: Int = 0): Intent.() -> Unit = {
        putExtra(TimePromptActivity.EXTRA_IS_TIME_UP, true)
        putExtra(TimePromptActivity.EXTRA_VIDEO_QUOTA, videos)
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.mainClock.advanceTimeBy(500)
    }

    private fun waitFor(seconds: Long) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
        compose.mainClock.advanceTimeBy(500)
    }

    private fun minutesLeft(app: String = APP) =
        ((data.sessions.remainingSeconds(app) + 59) / 60).toInt()

    private fun isShown(text: String) =
        compose.onNode(hasText(text, substring = true)).assertIsDisplayed()

    private fun schedule(block: Boolean) = data.settings.update {
        val allDay = FocusSchedule(
            id = "id",
            name = "Trabajo",
            days = 0b1111111,
            start = 0,
            end = 24 * 60,
            block = block,
            apps = setOf(APP)
        )
        it.copy(focusSchedules = listOf(allDay))
    }

    @Test
    fun `the first open of the day is a greeting, and going in waits`() {
        val activity = open()
        isShown("Primera vez hoy en YouTube. Adelante.")
        compose.onNodeWithText("Podrás entrar en 2 s").assertIsNotEnabled()
        waitFor(2)
        press("Entrar")
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
        assertEquals(10, minutesLeft())
    }

    @Test
    fun `later it asks what for, and then says until when`() {
        openedBefore(times = 2)
        val activity = open()
        isShown("Tercera vez hoy")
        press("Algo en concreto")
        isShown("Para algo en concreto")
        isShown("hasta las")
        compose.onNodeWithText("Mejor solo 5 min").assertIsNotEnabled()
        waitFor(2)
        press("Mejor solo 5 min")
        assertTrue(activity.isFinishing)
        assertEquals(5, minutesLeft())
    }

    @Test
    fun `not going in leads to the home screen`() {
        val activity = open()
        press("Ahora no")
        // Late at night there is something to say first
        if (!activity.isFinishing) press("Cerrar")
        assertTrue(activity.isFinishing)
        assertTrue(shadowOf(activity).nextStartedActivity.hasCategory(Intent.CATEGORY_HOME))
        assertEquals(0, minutesLeft())
    }

    @Test
    fun `late at night, not going in ends with a good night`() {
        val activity = open()
        val viewModel = ViewModelProvider(activity)[PauseViewModel::class.java]
        assertFalse(viewModel.leave(LocalTime.of(23, 30)))
        compose.mainClock.advanceTimeBy(500)
        isShown("Mañana empieza de cero.")
        isShown("has decidido no entrar hoy")
        press("Cerrar")
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `opening it again and again makes the wait longer, unless in a hurry`() {
        data.settings.update { it.copy(pause = PauseSettings(seconds = 2, emergencySkip = true)) }
        repeat(2) { data.sessions.registerOpen(APP) }
        openedBefore(times = 2)
        open()
        isShown("Mientras esperas")
        compose.onNodeWithText("Podrás entrar en 10 s").assertIsNotEnabled()
        press("Tengo prisa: entrar ya")
        compose.onNodeWithText("Entrar 10 min").assertIsEnabled()
        compose.onNodeWithText("Tengo prisa: entrar ya").assertDoesNotExist()
    }

    @Test
    fun `past the goal there are only 5 minutes`() {
        data.settings.update { it.copy(dailyGoalMinutes = 10) }
        data.history.record(HistoryEvent.Usage(APP, System.currentTimeMillis(), 900))
        open()
        isShown("Llevas 15 min hoy aquí")
        isShown("Has pasado tu meta de hoy")
        compose.onNodeWithText("Mejor solo 5 min").assertDoesNotExist()
        waitFor(8)
        press("Entrar 5 min")
        assertEquals(5, minutesLeft())
    }

    @Test
    fun `a schedule that only makes the pause longer waits 20 seconds for 5 minutes`() {
        schedule(block = false)
        open()
        isShown("Es tu horario «Trabajo»")
        compose.onNodeWithText("Podrás entrar en 20 s").assertIsNotEnabled()
        waitFor(19)
        compose.onNodeWithText("Podrás entrar en 1 s").assertIsNotEnabled()
        waitFor(1)
        press("Entrar 5 min")
        assertEquals(5, minutesLeft())
    }

    @Test
    fun `a schedule that blocks only has a way out`() {
        schedule(block = true)
        val activity = open { putExtra(TimePromptActivity.EXTRA_FOCUS_BLOCK, true) }
        isShown("YouTube descansa hasta las")
        waitFor(60)
        compose.onNode(hasText("Entrar", substring = true)).assertDoesNotExist()
        press("Salir de YouTube")
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `when the time is up there can be 5 minutes more`() {
        open(reason = timeUp())
        isShown("Tu tiempo en YouTube ha terminado.")
        waitFor(2)
        press("5 minutos más")
        assertEquals(5, minutesLeft())
    }

    @Test
    fun `when the videos run out there can be some more, but not forever`() {
        open(AppTargets.TIKTOK_GLOBAL, timeUp(videos = 10))
        isShown("Cupo gastado")
        isShown("Has visto 10 vídeos.")
        waitFor(2)
        press("5 vídeos más")
        assertEquals(1, data.sessions.extraRounds(AppTargets.TIKTOK_GLOBAL))
        assertEquals(10, minutesLeft(AppTargets.TIKTOK_GLOBAL))
        repeat(2) { data.sessions.grantExtraRound(AppTargets.TIKTOK_GLOBAL, 3) }
        open(AppTargets.TIKTOK_GLOBAL, timeUp(videos = 3))
        isShown("Ya has usado las tandas extra")
    }

    @Test
    fun `an app without a timer has no limit`() {
        data.settings.update { it.withApp(APP) { app -> app.copy(sessionTimer = false) } }
        openedBefore(times = 1)
        open()
        waitFor(2)
        press("Entrar")
        assertTrue(data.sessions.isOpen(APP))
    }

    @Test
    fun `it explains itself and leads to the app in Halia`() {
        val activity = open()
        compose.onNodeWithContentDescription("¿Por qué veo esto?").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Ahora no").assertDoesNotExist()
        isShown("1.ª apertura de YouTube")
        press("Entendido")
        compose.onNodeWithText("Ahora no").assertIsDisplayed()

        compose.onNodeWithContentDescription("¿Por qué veo esto?").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithText("Ajustar YouTube").performScrollTo()
        press("Ajustar YouTube")
        val next = shadowOf(activity).nextStartedActivity
        assertEquals(MainActivity::class.java.name, next.component?.className)
        assertEquals(APP, next.getStringExtra(MainActivity.EXTRA_APP))
    }

    @Test
    fun `where Reels would open, leaving goes back to Instagram`() {
        val activity = open(AppTargets.INSTAGRAM) {
            putExtra(TimePromptActivity.EXTRA_HIDDEN, true)
        }
        isShown("Reels, escondidos")
        press("Salir de Reels")
        assertTrue(activity.isFinishing)
        assertNull(shadowOf(activity).nextStartedActivity)
    }

    @Test
    fun `where Reels would open, its setting is one tap away`() {
        val activity = open(AppTargets.INSTAGRAM) {
            putExtra(TimePromptActivity.EXTRA_HIDDEN, true)
        }
        press("Ajustar Instagram")
        val next = shadowOf(activity).nextStartedActivity
        assertEquals(AppTargets.INSTAGRAM, next.getStringExtra(MainActivity.EXTRA_APP))
    }

    private companion object {
        const val APP = AppTargets.YOUTUBE
    }
}
