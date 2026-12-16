package app.halia

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED
import android.view.accessibility.AccessibilityNodeInfo
import app.halia.AppTargets.FACEBOOK
import app.halia.data.settings.AppSettings
import app.halia.domain.history.HistoryEvent
import app.halia.domain.usage.HaliaDay
import java.time.Duration
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Facebook's Reels, with the screens and the scrolls that Facebook 590 sent. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [FindableNode::class], qualifiers = "w411dp-h918dp-420dpi")
class FacebookTest {

    private val data = (RuntimeEnvironment.getApplication() as HaliaApp).data
    private lateinit var phone: FakePhone

    @Before
    fun start() {
        runBlocking { data.awaitLoaded() }
        choose(AppSettings(blockShortForm = true))
        data.sessions.startTimed(FACEBOOK, 30)
        phone = FakePhone()
    }

    @After
    fun stop() = phone.stop()

    private fun choose(settings: AppSettings) =
        data.settings.update { it.copy(onboardingDone = true, apps = mapOf(FACEBOOK to settings)) }

    private fun screen(name: String) = capturedScreen("facebook-$name", FACEBOOK)

    private fun AccessibilityNodeInfo.all(): List<AccessibilityNodeInfo> =
        listOf(this) + List(childCount) { getChild(it) }.flatMap { it.all() }

    private fun scroll(screen: AccessibilityNodeInfo, vararg moves: Triple<Int, Int, Int>) {
        val pager = screen.all().last {
            it.className == "androidx.recyclerview.widget.RecyclerView"
        }
        moves.forEach { (from, to, delta) ->
            phone.send(TYPE_VIEW_SCROLLED, FACEBOOK, pager) {
                fromIndex = from
                toIndex = to
                scrollDeltaY = delta
            }
            phone.wait(Duration.ofMillis(110))
        }
    }

    private fun openVideo() = screen("video").also {
        phone.open(FACEBOOK, it)
        scroll(it, OPENING)
        phone.wait(Duration.ofSeconds(3))
    }

    private fun assertNothingWasStopped() {
        assertEquals(emptyList<Int>(), phone.globalActions)
        assertNull(phone.openedPause())
    }

    private fun wasSentHome(reels: AccessibilityNodeInfo) =
        AccessibilityNodeInfo.ACTION_CLICK in shadowOf(
            reels.all().first { it.className == "android.app.ActionBar\$Tab" }
        ).performedActions

    @Test
    fun `the Reels tab is covered until its bar slides away`() {
        phone.open(FACEBOOK, screen("home"))
        assertTrue("Reels, escondidos" in phone.overlayLabels)
        val scrolled = screen("home-scrolled")
        phone.show(scrolled)
        scroll(scrolled, Triple(2, 4, 145))
        phone.wait(Duration.ofSeconds(1))
        assertTrue("Reels, escondidos" !in phone.overlayLabels)
        assertNothingWasStopped()
    }

    @Test
    fun `opening on the Reels tab says why and leaves it for the home`() {
        val reels = screen("reels")
        phone.open(FACEBOOK, reels)
        val opened = phone.openedScreen()
        assertTrue(opened?.getBooleanExtra(TimePromptActivity.EXTRA_HIDDEN, false) == true)
        assertTrue(wasSentHome(reels))
        val today = HaliaDay.of(System.currentTimeMillis(), ZoneId.systemDefault())
        val days = data.history.value.days(today, today, ZoneId.systemDefault())
        assertEquals(1, days.single().apps.getValue(FACEBOOK).blocks)
    }

    @Test
    fun `without a session the pause goes first`() {
        data.sessions.end(FACEBOOK)
        phone.open(FACEBOOK, screen("reels"))
        val opened = phone.openedScreen()
        assertTrue(opened?.getBooleanExtra(TimePromptActivity.EXTRA_HIDDEN, false) == false)
        assertNull(phone.openedScreen())
    }

    @Test
    fun `the video that is opened plays, also after a swipe that goes back to it`() {
        val video = openVideo()
        scroll(video, Triple(1, 2, 676), Triple(1, 2, -378), Triple(1, 2, -254))
        scroll(video, Triple(1, 2, -41), Triple(1, 1, -2))
        phone.wait(Duration.ofSeconds(5))
        assertNothingWasStopped()
        // Back in the home nothing is left of the viewer
        phone.open(FACEBOOK, screen("home"))
        scroll(screen("home"), Triple(3, 4, 300))
        assertNothingWasStopped()
    }

    @Test
    fun `the next video goes back`() {
        scroll(openVideo(), *NEXT)
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
    }

    @Test
    fun `with Reels in sight nothing is covered or stopped`() {
        choose(AppSettings())
        phone.open(FACEBOOK, screen("home"))
        assertTrue("Reels, escondidos" !in phone.overlayLabels)
        phone.open(FACEBOOK, screen("reels"))
        scroll(openVideo(), *NEXT)
        assertNothingWasStopped()
    }

    @Test
    fun `the quota runs in the tab and lets the last video end`() {
        choose(AppSettings(blockShortForm = true, shortFormQuota = true))
        data.history.record(HistoryEvent.ShortForm(FACEBOOK, System.currentTimeMillis(), 590))
        val reels = screen("reels")
        phone.open(FACEBOOK, reels)
        phone.wait(Duration.ofSeconds(5))
        scroll(reels, *NEXT)
        phone.wait(Duration.ofSeconds(30))
        assertNothingWasStopped()
        scroll(reels, Triple(2, 3, 800), Triple(3, 3, 1_200))
        assertTrue(wasSentHome(reels))
        assertEquals(TimePromptActivity::class.java.name, phone.openedPause()?.className)
    }

    private companion object {
        val OPENING = Triple(0, 1, 0)
        val NEXT = arrayOf(Triple(1, 2, 625), Triple(1, 2, 844), Triple(2, 2, 560))
    }
}
