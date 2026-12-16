package app.halia.welcome

import android.content.ComponentName
import android.content.pm.PackageInfo
import android.provider.Settings as AndroidSettings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.halia.AntiScrollAccessibilityService
import app.halia.AppTargets
import app.halia.HaliaApp
import app.halia.MainActivity
import app.halia.OnboardingActivity
import app.halia.data.settings.CustomApp
import app.halia.data.settings.Settings
import java.util.concurrent.TimeUnit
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
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es-rES-w390dp-h844dp")
class WelcomeTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private val app = RuntimeEnvironment.getApplication() as HaliaApp
    private val data = app.data
    private val settings get() = data.settings.value

    @Before
    fun load() = runBlocking {
        data.awaitLoaded()
        data.settings.update { Settings(customApps = listOf(CustomApp(ADDED, "Added"))) }
        install(AppTargets.TIKTOK_TRILL)
    }

    private fun install(app: String) = shadowOf(this.app.packageManager)
        .installPackage(PackageInfo().apply { packageName = app })

    private fun open() = Robolectric.buildActivity(OnboardingActivity::class.java).setup().get()

    private fun press(text: String) =
        compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()

    private fun turnAccessibilityOn() {
        AndroidSettings.Secure.putString(
            app.contentResolver,
            AndroidSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ComponentName(app, AntiScrollAccessibilityService::class.java).flattenToString()
        )
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitUntil(5_000) {
            ShadowLooper.idleMainLooper(
                1,
                TimeUnit.SECONDS
            )
            compose.onAllNodes(hasText("Ya puedo acompañarte", substring = true))
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `the whole way, with an app left out`() {
        val activity = open()
        press("Empezar")
        compose.onNodeWithText("2 elegidas. Lo cambias cuando quieras en Apps.").assertIsDisplayed()
        compose.onNode(hasText("Added") and isToggleable()).performClick()
        press("Seguir")

        press("Abrir Ajustes de Android")
        assertEquals(
            AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS,
            shadowOf(activity).nextStartedActivity.action
        )
        compose.onNodeWithText("Todavía no está activado.").assertIsDisplayed()
        turnAccessibilityOn()
        ShadowSettings.setCanDrawOverlays(false)
        press("Seguir sin esto")
        press("Ahora no")
        compose.onNodeWithText("Meta general: 30 min, la suma de las apps con meta.")
            .performScrollTo().assertIsDisplayed()
        press("TikTok")
        compose.onNode(hasContentDescription("5 minutos menos")).performScrollTo().performClick()
        press("Empezar con estas metas")

        assertTrue(settings.onboardingDone)
        assertFalse(settings.app(ADDED).enabled)
        assertEquals(25, settings.app(AppTargets.TIKTOK_GLOBAL).goalMinutes)
        assertTrue("picked, so it has a pause", settings.app(AppTargets.TIKTOK_GLOBAL).pause)
        assertEquals(
            MainActivity::class.java.name,
            shadowOf(activity).nextStartedActivity.component?.className
        )
        assertTrue(activity.isFinishing)
    }

    @Test
    fun `repeating it cannot turn an app off without the wait`() {
        data.settings.update { it.copy(onboardingDone = true) }
        open()
        press("Empezar")
        compose.onNode(hasText("Added") and isToggleable()).assertIsNotEnabled()
        press("Seguir")
        assertTrue(settings.app(ADDED).enabled)
        assertNull("no goal is put without asking", settings.app(ADDED).goalMinutes)
        assertFalse("as it was", settings.app(AppTargets.TIKTOK_GLOBAL).pause)
    }

    @Test
    fun `Facebook starts without its Reels, but who already had it keeps them`() {
        install(AppTargets.FACEBOOK)
        assertFalse(settings.app(AppTargets.FACEBOOK).blockShortForm)
        open()
        press("Empezar")
        press("Seguir")
        assertTrue(settings.app(AppTargets.FACEBOOK).blockShortForm)
    }

    private companion object {
        const val ADDED = "org.example.added"
    }
}
