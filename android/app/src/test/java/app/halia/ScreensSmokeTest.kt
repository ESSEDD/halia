package app.halia

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import app.halia.data.settings.CustomApp
import app.halia.data.settings.FocusSchedule
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.history.Stop
import kotlin.reflect.KClass
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Every screen of v1 opens, draws and shows what it is about, with an empty history and a full one. */
@RunWith(RobolectricTestRunner::class)
class ScreensSmokeTest {

    private val context = RuntimeEnvironment.getApplication() as HaliaApp
    private val data = context.data

    @Before
    fun load() = runBlocking { data.awaitLoaded() }

    @Test
    fun `first run - the app opens on the onboarding`() {
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val next = shadowOf(activity).nextStartedActivity
        assertTrue(next.component?.className == OnboardingActivity::class.java.name)
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `onboarding - every step`() = withAndWithoutData {
        listOf(
            "Recupera tu atención",
            "¿Dónde sientes",
            "YouTube",
            "pausa",
            "Servicio de Accesibilidad"
        ).forEachIndexed { step, text ->
            val state = Bundle().apply { putInt("step", step) }
            assertShows(OnboardingActivity::class, text, state = state)
        }
    }

    @Test
    fun `main - every tab`() = withAndWithoutData {
        data.settings.update { it.copy(onboardingDone = true) }
        mapOf(
            MainActivity.TAB_HOME to "Aplicaciones vigiladas",
            MainActivity.TAB_PROTECTION to "Cómo funciona",
            MainActivity.TAB_STATS to "Tu progreso hacia",
            MainActivity.TAB_SETTINGS to "Escudo Nocturno"
        ).forEach { (tab, text) ->
            assertShows(MainActivity::class, text, Intent().putExtra(MainActivity.EXTRA_TAB, tab))
        }
    }

    @Test
    fun `pause - on opening, when the time or the videos run out, in focus and as practice`() =
        withAndWithoutData {
            fun pause(app: String) = Intent().putExtra(TimePromptActivity.EXTRA_PACKAGE, app)
            assertShows(TimePromptActivity::class, "Abriendo X", pause(AppTargets.X))
            assertShows(
                TimePromptActivity::class,
                "Tiempo cumplido en YouTube",
                pause(AppTargets.YOUTUBE).putExtra(TimePromptActivity.EXTRA_IS_TIME_UP, true)
            )
            assertShows(
                TimePromptActivity::class,
                "Has visto 10 vídeos",
                pause(AppTargets.TIKTOK_GLOBAL)
                    .putExtra(TimePromptActivity.EXTRA_IS_TIME_UP, true)
                    .putExtra(TimePromptActivity.EXTRA_VIDEO_QUOTA, 10)
            )
            assertShows(
                TimePromptActivity::class,
                "Respira con el orbe",
                Intent().putExtra(TimePromptActivity.EXTRA_PRACTICE, true)
            )
        }

    @Test
    fun `pause - over the daily goal and blocked by a focus schedule`() {
        fillWithData()
        data.settings.update { it.copy(dailyGoalMinutes = 1, focusSchedules = emptyList()) }
        val pause = Intent().putExtra(TimePromptActivity.EXTRA_PACKAGE, AppTargets.YOUTUBE)
        assertShows(TimePromptActivity::class, "Límite alcanzado", pause)
        data.settings.update { it.copy(focusSchedules = listOf(allDay(block = true))) }
        assertShows(
            TimePromptActivity::class,
            "YouTube descansa",
            pause.putExtra(TimePromptActivity.EXTRA_FOCUS_BLOCK, true)
        )
    }

    @Test
    fun `summaries and the protection lock`() = withAndWithoutData {
        assertShows(NightRecapActivity::class, "Tu día en calma")
        assertShows(WeeklyRecapActivity::class, "Tu semana en datos reales")
        assertShows(
            ProtectionLockActivity::class,
            "Vas a desactivar el bloqueo",
            Intent().putExtra(ProtectionLockActivity.EXTRA_WHAT, "el bloqueo")
        )
    }

    @Test
    fun `focus schedules - the list, a new one and an existing one`() = withAndWithoutData {
        assertShows(FocusSchedulesActivity::class, "Tus franjas programadas")
        assertShows(FocusEditActivity::class, "09:00")
        data.settings.value.focusSchedules.forEach {
            assertShows(
                FocusEditActivity::class,
                "Eliminar",
                Intent().putExtra(FocusEditActivity.EXTRA_ID, it.id)
            )
        }
    }

    private fun withAndWithoutData(check: () -> Unit) {
        check()
        fillWithData()
        check()
    }

    private fun fillWithData() {
        val now = System.currentTimeMillis()
        val apps = listOf(AppTargets.INSTAGRAM, AppTargets.YOUTUBE, AppTargets.X)
        for (daysAgo in 0..9) {
            val at = now - daysAgo * 24 * 3_600_000L
            apps.forEach { app ->
                listOf(
                    HistoryEvent.PauseShown(app, at),
                    HistoryEvent.WentIn(app, at, Stop.OPENING, 5),
                    HistoryEvent.Usage(app, at, 600),
                    HistoryEvent.StayedOut(app, at),
                    HistoryEvent.Blocked(app, at, Block.TAB)
                ).forEach(data.history::record)
            }
        }
        apps.forEach { data.sessions.startTimed(it, 5) }
        data.settings.update {
            it.copy(
                userName = "Name",
                customApps = listOf(CustomApp("com.example.added", "Added")),
                night = it.night.copy(enabled = true),
                focusSchedules = listOf(allDay(block = false))
            )
        }
    }

    private fun allDay(block: Boolean) = FocusSchedule(
        id = "id",
        name = "Focus",
        days = 0b1111111,
        start = 0,
        end = 24 * 60,
        block = block,
        apps = setOf(AppTargets.YOUTUBE)
    )

    private fun <T : Activity> assertShows(
        screen: KClass<T>,
        text: String,
        intent: Intent = Intent(),
        state: Bundle? = null
    ) {
        intent.setClass(context, screen.java)
        val controller = Robolectric.buildActivity(screen.java, intent)
        if (state == null) controller.setup() else controller.setup(state)
        val root = controller.get().window.decorView
        root.draw(Canvas(Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)))
        val shown = root.texts().toList()
        assertTrue("${screen.simpleName}: no \"$text\" in $shown", shown.any { text in it })
        controller.pause().stop().destroy()
    }

    private fun View.texts(): Sequence<String> = sequence {
        if (this@texts is TextView) yield(text.toString())
        if (this@texts is ViewGroup) {
            for (i in 0 until childCount) yieldAll(getChildAt(i).texts())
        }
    }
}
