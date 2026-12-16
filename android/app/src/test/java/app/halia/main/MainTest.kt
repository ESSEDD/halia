package app.halia.main

import android.content.Intent
import android.content.pm.PackageInfo
import android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.halia.AppTargets
import app.halia.HaliaApp
import app.halia.MainActivity
import app.halia.data.settings.CustomApp
import app.halia.data.settings.FocusSchedule
import app.halia.data.settings.Settings
import app.halia.data.settings.Theme
import app.halia.domain.history.HistoryEvent
import app.halia.domain.pause.Level
import java.time.Duration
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

/** Going around the app and changing things, as a user would. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-rES-w390dp-h844dp")
class MainTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as HaliaApp
    private val data = app.data
    private val settings get() = data.settings.value

    @Before
    fun load() = runBlocking {
        data.awaitLoaded()
        data.settings.update {
            Settings(onboardingDone = true, customApps = listOf(CustomApp(ADDED, "Added")))
        }
        data.history.record(HistoryEvent.Usage(ADDED, System.currentTimeMillis(), 600))
    }

    private fun open(intent: Intent = Intent()): MainActivity =
        Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()

    private fun isTab() = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)

    private fun openTab(name: String) = compose.onNode(hasText(name) and isTab()).performClick()

    private fun press(text: String) = compose.onNodeWithText(text).performScrollTo().performClick()

    private fun waitHalfAMinute() {
        compose.mainClock.autoAdvance = false
        repeat(2) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(31))
            compose.mainClock.advanceTimeBy(1_000)
        }
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun `every tab opens, also from a notification`() {
        open(Intent().putExtra(MainActivity.EXTRA_TAB, Tab.PROGRESS.ordinal))
        compose.onNodeWithText("Tu semana").assertIsDisplayed()
        openTab("Apps")
        compose.onNodeWithText("Añadir otra app").assertIsDisplayed()
        openTab("Ajustes")
        compose.onNodeWithText("Apariencia").assertIsDisplayed()
        openTab("Hoy")
        compose.onNodeWithText("En qué se ha ido").assertIsDisplayed()
    }

    @Test
    fun `while Halia is off, today leads to the accessibility settings`() {
        val activity = open()
        press("Volver a activar")
        assertEquals(ACTION_ACCESSIBILITY_SETTINGS, shadowOf(activity).nextStartedActivity.action)
    }

    @Test
    fun `turning an app off waits half a minute, and turning it on does not`() {
        open()
        openTab("Apps")
        val switch = hasContentDescription("Halia en Added")
        compose.waitForIdle()
        // The countdown draws all the time: the clock only moves when the test says so
        compose.mainClock.autoAdvance = false
        compose.onNode(switch).performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNode(hasText("Podrás apagarla", substring = true)).assertIsNotEnabled()
        assertTrue(settings.app(ADDED).enabled)

        press("Mejor la dejo activada")
        compose.mainClock.advanceTimeBy(500)
        compose.mainClock.autoAdvance = true
        assertTrue(settings.app(ADDED).enabled)

        compose.onNode(switch).performClick()
        waitHalfAMinute()
        press("Apagarla")
        assertFalse(settings.app(ADDED).enabled)

        compose.onNode(switch).performClick()
        assertTrue(settings.app(ADDED).enabled)
    }

    @Test
    fun `removing an app goes back to the list`() {
        open()
        openTab("Apps")
        press("Added")
        press("Quitar Added de Halia")
        waitHalfAMinute()
        press("Cambiarlo")
        assertEquals(emptyList<CustomApp>(), settings.customApps)
        compose.onNodeWithText("Añadir otra app").assertIsDisplayed()
    }

    @Test
    fun `raising the level is immediate and lowering it waits`() {
        open()
        openTab("Ajustes")
        press("Nivel de las pausas")
        press("Firme")
        assertEquals(Level.FIRM, settings.pause.level)
        press("Suave")
        assertEquals(Level.FIRM, settings.pause.level)
        waitHalfAMinute()
        press("Cambiarlo")
        assertEquals(Level.GENTLE, settings.pause.level)
    }

    @Test
    fun `an app can have its own level, and going back to a lower general one waits`() {
        open()
        openTab("Apps")
        press("Added")
        press("Nivel")
        press("Firme")
        assertEquals(Level.FIRM, settings.level(ADDED))
        assertEquals(Level.BALANCED, settings.pause.level)
        press("El general")
        assertEquals(Level.FIRM, settings.level(ADDED))
        waitHalfAMinute()
        press("Cambiarlo")
        assertEquals(Level.BALANCED, settings.level(ADDED))
        assertNull(settings.chosen(ADDED).level)
    }

    @Test
    fun `the challenge at night goes away in one app after the wait`() {
        open()
        openTab("Apps")
        press("Added")
        press("De noche, de 23:00 a 6:00")
        assertTrue(settings.hasNightChallenge(ADDED))
        waitHalfAMinute()
        press("Cambiarlo")
        assertFalse(settings.hasNightChallenge(ADDED))
        assertTrue(settings.hasNightChallenge(AppTargets.INSTAGRAM))
    }

    @Test
    fun `each app has its goal, or none, and the general one is their sum`() {
        open()
        openTab("Ajustes")
        compose.onNodeWithText("Ninguna app tiene meta").assertIsDisplayed()
        press("Meta general")
        press("Added")
        press("Con meta")
        assertEquals(30, settings.chosen(ADDED).goalMinutes)
        compose.onNode(hasContentDescription("5 minutos más")).performScrollTo().performClick()
        assertEquals(35, settings.chosen(ADDED).goalMinutes)
        compose.onNodeWithText("Es la única app que cuenta para tu meta general.").assertExists()
        press("Sin meta")
        assertNull(settings.chosen(ADDED).goalMinutes)
    }

    @Test
    fun `Reels get a daily quota after the wait, and are hidden again at once`() {
        shadowOf(RuntimeEnvironment.getApplication().packageManager)
            .installPackage(PackageInfo().apply { packageName = AppTargets.INSTAGRAM })
        fun reels() = settings.chosen(AppTargets.INSTAGRAM)
        open(Intent().putExtra(MainActivity.EXTRA_APP, AppTargets.INSTAGRAM))
        press("Un cupo al día")
        assertTrue(reels().alwaysHidesShortForm)
        waitHalfAMinute()
        press("Cambiarlo")
        assertTrue(reels().blockShortForm && reels().shortFormQuota)
        compose.onNodeWithText("A la vista").assertDoesNotExist()
        press("Escondidos")
        assertTrue(reels().alwaysHidesShortForm)
    }

    @Test
    fun `the theme changes at once`() {
        open()
        openTab("Ajustes")
        press("Oscuro")
        assertEquals(Theme.DARK, settings.theme)
    }

    @Test
    fun `a schedule is created, and asking for less while it applies waits`() {
        open()
        openTab("Ajustes")
        press("Horarios")
        press("Añadir un horario")
        press("Guardar")
        assertEquals("Trabajo", settings.focusSchedules.single().name)

        val always = settings.focusSchedules.single().copy(days = 127, start = 0, end = 1439)
        data.settings.update { it.copy(focusSchedules = listOf(always)) }
        press("Trabajo")
        press("Borrar este horario")
        assertEquals(listOf(always), settings.focusSchedules)
        waitHalfAMinute()
        press("Cambiarlo")
        assertEquals(emptyList<FocusSchedule>(), settings.focusSchedules)
        compose.onNodeWithText("Añadir un horario").assertIsDisplayed()
    }

    @Test
    fun `erasing everything starts again with the welcome`() {
        val activity = open()
        openTab("Ajustes")
        press("Borrar todo y empezar de cero")
        waitHalfAMinute()
        press("Borrar todo")
        compose.waitForIdle()
        assertEquals(Settings(), settings)
        assertEquals(emptyMap<String, Int>(), data.history.value.lifetimeSeconds())
        assertTrue(activity.isFinishing)
    }

    private companion object {
        const val ADDED = "org.example.added"
    }
}
