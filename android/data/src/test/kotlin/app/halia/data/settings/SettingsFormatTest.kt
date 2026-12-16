package app.halia.data.settings

import androidx.datastore.core.CorruptionException
import app.halia.data.JsonSerializer
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The stored format: what later versions must be able to read. */
class SettingsFormatTest {

    private val serializer = JsonSerializer(Settings.serializer(), Settings())

    private val everything = Settings(
        onboardingDone = true,
        theme = Theme.DARK,
        stoppedAtMs = 1_000,
        userName = "Name",
        profileTitle = "Descanso Protegido",
        attentionPatterns = setOf(0, 2),
        dailyGoalMinutes = 45,
        pause = PauseSettings(6, false, 2, "Respira", false),
        night = NightSettings(true, 60, 420, false),
        timerIndicator = 1,
        summaries = true,
        protectionLock = false,
        apps = mapOf("org.example" to AppSettings(false, false, false, true, true, 5)),
        customApps = listOf(CustomApp("org.example", "Example")),
        focusSchedules = listOf(
            FocusSchedule("id", "Work", 1, 31, 540, 840, false, setOf("org.example"), false)
        )
    )

    @Test
    fun `everything comes back as it was stored`() = runTest {
        val stored = ByteArrayOutputStream()
        serializer.writeTo(everything, stored)
        assertEquals(everything, read(stored.toString()))
    }

    @Test
    fun `a file from another version loads - missing fields get defaults, unknown ones go`() =
        runTest {
            val stored = """{"userName":"Name","apps":{"a":{"pause":false}},"fromTheFuture":1}"""
            val settings = read(stored)
            assertEquals("Name", settings.userName)
            assertEquals(30, settings.dailyGoalMinutes)
            assertEquals(AppSettings(pause = false), settings.app("a"))
        }

    @Test
    fun `a damaged file is reported as such`() = runTest {
        try {
            read("""{"userName":"Na""")
            fail("It should not load")
        } catch (_: CorruptionException) {
            // The store starts from the defaults (see HaliaData)
        }
    }

    @Test
    fun `defaults are the v1 ones`() {
        val settings = Settings()
        with(settings.app("com.instagram.android")) {
            assertTrue(pause && blockShortForm && blockExplore && sessionTimer)
        }
        with(settings.app("com.google.android.youtube")) {
            assertTrue(pause && blockShortForm && sessionTimer)
        }
        with(settings.app("com.zhiliaoapp.musically")) {
            assertFalse(pause || blockShortForm)
            assertEquals(10, videosPerSession)
        }
        assertFalse(settings.app("com.twitter.android").pause)
        assertFalse(settings.app("com.reddit.frontpage").pause)
        assertEquals(NightSettings(false, 23 * 60, 8 * 60, true), settings.night)
        assertEquals(PauseSettings(2, true, 0, "", true), settings.pause)
    }

    @Test
    fun `an app without settings of its own gets the general protections`() {
        with(Settings().app("org.example")) {
            assertTrue(pause && sessionTimer)
            assertFalse(blockShortForm || blockExplore)
            assertEquals(0, videosPerSession)
        }
    }

    @Test
    fun `changing one app leaves the others alone`() {
        val changed = Settings().withApp("com.twitter.android") { it.copy(pause = true) }
        assertTrue(changed.app("com.twitter.android").pause)
        assertEquals(Settings().apps - "com.twitter.android", changed.apps - "com.twitter.android")
    }

    @Test
    fun `a focus schedule follows its weekly window`() {
        val monday = LocalDateTime.of(2026, 12, 14, 8, 59)
        val work = FocusSchedule("id", "Work", 0, 0b0011111, 540, 840, true, setOf("a"))
        assertTrue(work.hasDay(0))
        assertFalse(work.hasDay(6))
        assertFalse(work.isActiveAt(monday))
        assertTrue(work.isActiveAt(monday.plusMinutes(1)))
        assertEquals(60_000L, work.millisUntilNextStart(monday))
        assertNull(work.copy(enabled = false).millisUntilNextStart(monday))
    }

    private suspend fun read(json: String) = serializer.readFrom(json.byteInputStream())
}
