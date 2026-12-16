package app.halia.pause

import android.content.Intent
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.ViewModelProvider
import app.halia.AppTargets
import app.halia.HaliaApp
import app.halia.MainActivity
import app.halia.R
import app.halia.TimePromptActivity
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.NightSettings
import app.halia.data.settings.Settings
import app.halia.domain.history.HistoryEvent
import app.halia.domain.pause.Level
import java.time.Duration
import java.time.LocalTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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

    /** The tests also run at night. */
    private val day = Settings(onboardingDone = true, night = NightSettings(enabled = false))

    private val data = (RuntimeEnvironment.getApplication() as HaliaApp).data

    @Before
    fun load() = runBlocking {
        data.awaitLoaded()
        data.settings.update { day }
        // The countdown draws all the time: the clock only moves when the test says so
        compose.mainClock.autoAdvance = false
    }

    private fun open(app: String = APP, reason: Intent.() -> Unit = {}): TimePromptActivity {
        val intent = Intent().putExtra(TimePromptActivity.EXTRA_PACKAGE, app).apply(reason)
        val activity = Robolectric.buildActivity(TimePromptActivity::class.java, intent)
        return activity.setup().get().also { settle() }
    }

    private fun openedBefore(times: Int) = repeat(times) {
        data.history.record(HistoryEvent.PauseShown(APP, System.currentTimeMillis()))
    }

    private fun timeUp(videos: Int = 0): Intent.() -> Unit = {
        putExtra(TimePromptActivity.EXTRA_IS_TIME_UP, true)
        putExtra(TimePromptActivity.EXTRA_VIDEO_QUOTA, videos)
    }

    /** Without a countdown on the screen nothing else asks for the next frame. */
    private fun settle() {
        Snapshot.sendApplyNotifications()
        compose.mainClock.advanceTimeBy(500)
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        settle()
    }

    private fun waitFor(seconds: Long) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
        settle()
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
    fun `the first open of the day is a greeting, and going in is immediate`() {
        val activity = open()
        isShown("Primera vez hoy en YouTube. Adelante.")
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
        settle()
        isShown("Mañana empieza de cero.")
        isShown("has decidido no entrar hoy")
        press("Cerrar")
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `from the 6th open there is a wait, unless in a hurry`() {
        openedBefore(times = 6)
        open()
        isShown("Séptima vez hoy")
        isShown("Mientras esperas")
        compose.onNodeWithText("Podrás entrar en 12 s").assertIsNotEnabled()
        compose.onNodeWithText("Mejor solo 5 min").assertIsNotEnabled()
        press("Tengo prisa: entrar ya")
        compose.onNodeWithText("Entrar 10 min").assertIsEnabled()
        compose.onNodeWithText("Tengo prisa: entrar ya").assertDoesNotExist()
    }

    @Test
    fun `the level of the app decides`() {
        openedBefore(times = 11)
        data.settings.update { it.withLevel(APP, Level.GENTLE) }
        open()
        isShown("12.ª vez hoy")
        isShown("Algo en concreto")
        data.settings.update { it.withLevel(APP, Level.FIRM) }
        open()
        isShown("Para entrar, dime para qué en tres palabras.")
    }

    private fun type(text: String) {
        compose.onNodeWithTag("field").performTextClearance()
        compose.onNodeWithTag("field").performTextInput(text)
        press("Comprobar y entrar")
    }

    @Test
    fun `the challenge keeps the word after a miss and gives another one after two`() {
        openedBefore(times = 11)
        val activity = open()
        isShown("Para entrar, escribe esta palabra al revés:")
        val words = activity.resources.getStringArray(R.array.challenge_words)
        fun word() = words.single {
            compose.onAllNodesWithContentDescription(it).fetchSemanticsNodes().isNotEmpty()
        }

        val first = word()
        type("x" + first.reversed().drop(1))
        isShown("Casi: revisa una letra.")
        assertEquals(first, word())
        type("nada")
        isShown("No coincide. Prueba con esta otra.")
        assertNotEquals(first, word())
        assertFalse(activity.isFinishing)

        type(word().reversed().uppercase())
        assertTrue(activity.isFinishing)
        assertEquals(5, minutesLeft())
    }

    @Test
    fun `three words are enough for the other challenge`() {
        openedBefore(times = 10)
        val activity = open()
        type("contestar a")
        isShown("2 de 3")
        isShown("Faltan palabras")
        assertFalse(activity.isFinishing)
        type("contestar a todos")
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `at night there is a challenge from the first open`() {
        val allDay = NightSettings(startMinutes = 0, endMinutes = 24 * 60)
        data.settings.update { it.copy(night = allDay) }
        open()
        isShown("1.ª vez hoy")
        isShown("Mejor me voy a dormir")
        compose.onNodeWithContentDescription("¿Por qué veo esto?").performClick()
        settle()
        isShown("Halia te pide un pequeño reto")
    }

    @Test
    fun `past the goal there are only 5 minutes`() {
        data.settings.update { it.withApp(APP) { app -> app.copy(goalMinutes = 10) } }
        data.history.record(HistoryEvent.Usage(APP, System.currentTimeMillis(), 900))
        open()
        isShown("Has pasado tu meta de hoy en YouTube")
        press("Entrar")
        assertEquals(5, minutesLeft())
    }

    @Test
    fun `the goal of another app, or having none, changes nothing`() {
        data.settings.update {
            it.withApp(AppTargets.INSTAGRAM) { app -> app.copy(goalMinutes = 5) }
        }
        listOf(APP, AppTargets.INSTAGRAM).forEach {
            data.history.record(HistoryEvent.Usage(it, System.currentTimeMillis(), 900))
        }
        open()
        press("Entrar")
        assertEquals(10, minutesLeft())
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
        press("Entrar")
        assertTrue(data.sessions.isOpen(APP))
    }

    @Test
    fun `it explains itself and leads to the app in Halia`() {
        val activity = open()
        compose.onNodeWithContentDescription("¿Por qué veo esto?").performClick()
        settle()
        compose.onNodeWithText("Ahora no").assertDoesNotExist()
        isShown("1.ª apertura de YouTube")
        press("Entendido")
        compose.onNodeWithText("Ahora no").assertIsDisplayed()

        compose.onNodeWithContentDescription("¿Por qué veo esto?").performClick()
        settle()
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
    fun `with the quota spent, it says when Reels are back`() {
        data.settings.update { all ->
            all.withApp(AppTargets.INSTAGRAM) { it.copy(shortFormQuota = true) }
        }
        open(AppTargets.INSTAGRAM) { putExtra(TimePromptActivity.EXTRA_HIDDEN, true) }
        isShown("Reels, cupo gastado")
        isShown("Hoy ya has visto tus 10 min de Reels.")
        press("¿Por qué?")
        isShown(
            "Elegiste un cupo de 10 min al día de Reels en Instagram, y el de hoy está gastado. " +
                "La pestaña queda tapada hasta las 6:00. Los vídeos que te mandan sí se ven."
        )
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
