package app.halia.data

import androidx.datastore.dataStoreFile
import app.halia.data.settings.Settings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class HaliaDataTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `a new installation starts from the defaults, with nothing running`() = runBlocking {
        val data = HaliaData(context)
        data.awaitLoaded()
        assertTrue(data.isLoaded)
        assertEquals(Settings(), data.settings.value)
        assertFalse(data.sessions.isActive("com.instagram.android"))
        assertTrue(data.history.value.lifetimeSeconds().isEmpty())
    }

    @Test
    fun `an old file, with one goal for everything, is brought up to date`() = runBlocking {
        context.dataStoreFile("settings.json").apply { parentFile?.mkdirs() }
            .writeText(
                """{"onboardingDone":true,"dailyGoalMinutes":40,"pause":{"seconds":4},
                    "apps":{"com.instagram.android":{}},
                    "customApps":[{"packageName":"com.facebook.katana","label":"Facebook"}]}"""
            )
        val data = HaliaData(context)
        data.awaitLoaded()
        val settings = data.settings.value
        assertTrue(settings.onboardingDone)
        assertNull(settings.dailyGoalMinutes)
        assertTrue(settings.customApps.isEmpty() && settings.app("com.facebook.katana").pause)
        assertEquals(40, settings.goals(settings.apps.keys).values.sum())
    }

    @Test
    fun `damaged files do not stop Halia`() = runBlocking {
        listOf("settings.json", "sessions.json").forEach { name ->
            context.dataStoreFile(name).apply { parentFile?.mkdirs() }.writeText("{oops")
        }
        val data = HaliaData(context)
        data.awaitLoaded()
        assertEquals(Settings(), data.settings.value)
        assertFalse(data.sessions.isActive("com.instagram.android"))
    }
}
