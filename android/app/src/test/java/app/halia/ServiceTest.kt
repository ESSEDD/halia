package app.halia

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
import android.content.Intent
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED
import android.view.accessibility.AccessibilityEvent.TYPE_VIEW_SCROLLED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
import android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
import android.view.accessibility.AccessibilityNodeInfo
import app.halia.data.settings.AppSettings
import app.halia.domain.history.HistoryEvent
import app.halia.domain.usage.HaliaDay
import java.time.Duration
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

private const val LAUNCHER = "com.example.launcher"

/** The accessibility service from end to end: events of Android in, what it does about them out. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [FindableNode::class], qualifiers = "w411dp-h918dp-420dpi")
class ServiceTest {

    private val data = (RuntimeEnvironment.getApplication() as HaliaApp).data
    private lateinit var phone: FakePhone

    @Before
    fun start() {
        runBlocking { data.awaitLoaded() }
        data.settings.update { it.copy(onboardingDone = true) }
        phone = FakePhone()
    }

    @After
    fun stop() = phone.stop()

    // --- Sessions ---

    @Test
    fun `an app without a session opens the pause`() {
        phone.open(AppTargets.YOUTUBE)
        assertEquals(TimePromptActivity::class.java.name, phone.openedPause()?.className)
    }

    @Test
    fun `an app with a session, without the pause or not supervised opens as usual`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        set(AppTargets.INSTAGRAM) { it.copy(pause = false) }
        phone.open(AppTargets.INSTAGRAM)
        phone.open(LAUNCHER)
        phone.wait(Duration.ofSeconds(2))
        assertNull(phone.openedPause())
    }

    @Test
    fun `Facebook has the pause and its time`() {
        set(AppTargets.FACEBOOK) { it.copy(pause = true) }
        phone.open(AppTargets.FACEBOOK)
        assertNotNull(phone.openedPause())
        data.sessions.startTimed(AppTargets.FACEBOOK, 10)
        phone.open(AppTargets.FACEBOOK)
        phone.wait(Duration.ofSeconds(125))
        assertEquals(120, usedSeconds(AppTargets.FACEBOOK))
    }

    @Test
    fun `turning the screen off ends the sessions`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        RuntimeEnvironment.getApplication().sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        phone.idle()
        assertTrue(!data.sessions.isActive(AppTargets.YOUTUBE))
    }

    @Test
    fun `a launch masked by the launcher is noticed shortly after`() {
        phone.open(LAUNCHER)
        phone.show(emptyScreen(AppTargets.YOUTUBE))
        assertNull(phone.openedPause())
        phone.wait(Duration.ofMillis(600))
        assertNotNull(phone.openedPause())
    }

    @Test
    fun `an app in a floating window is not open, and opening it again brings its pause`() {
        phone.open(AppTargets.YOUTUBE)
        assertNotNull(phone.openedPause())
        phone.openOwn()
        phone.wait(Duration.ofSeconds(8))
        phone.open(LAUNCHER) // the user stays out, and the video keeps playing over the home screen
        listOf(TYPE_WINDOW_STATE_CHANGED, TYPE_WINDOW_CONTENT_CHANGED).forEach {
            phone.wait(Duration.ofSeconds(3))
            phone.send(it, AppTargets.YOUTUBE)
        }
        phone.wait(Duration.ofSeconds(30))
        assertNull(phone.openedPause())
        assertEquals(0, usedSeconds(AppTargets.YOUTUBE))

        phone.open(AppTargets.YOUTUBE)
        assertNotNull(phone.openedPause())
    }

    private fun useUpTime() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        waitForTheEnd()
    }

    /** The timers of the test do not move the clock that sessions are stored with. */
    private fun waitForTheEnd() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 0)
        phone.wait(Duration.ofMillis(5 * 60_000L + 500))
    }

    @Test
    fun `when the time is over there is a card, then a chip, and nothing is cut`() {
        useUpTime()
        assertTrue("Tu tiempo en YouTube ha terminado." in phone.overlayTexts)
        phone.wait(Duration.ofSeconds(9))
        assertTrue("Tiempo cumplido" in phone.overlayTexts)
        assertTrue("5 minutos más" !in phone.overlayTexts)
        // Its own windows and whatever it shows are still the same stay
        phone.wait(Duration.ofMinutes(3))
        phone.open(AppTargets.YOUTUBE)
        phone.content(AppTargets.YOUTUBE)
        assertNull(phone.openedPause())
        assertEquals(emptyList<Int>(), phone.globalActions)
        assertTrue("Tiempo cumplido" in phone.overlayTexts)
    }

    @Test
    @Config(qualifiers = "w918dp-h411dp-land-420dpi")
    fun `in landscape there is only the chip`() {
        useUpTime()
        assertTrue("Tiempo cumplido" in phone.overlayTexts)
        assertTrue("5 minutos más" !in phone.overlayTexts)
    }

    @Test
    fun `once the app is left with the time over, the pause is back`() {
        useUpTime()
        phone.open(LAUNCHER)
        assertTrue("${phone.overlayTexts}", phone.overlayTexts.isEmpty())
        assertNull(phone.openedPause())
        phone.open(AppTargets.YOUTUBE)
        assertNotNull(phone.openedPause())
    }

    @Test
    fun `the card has a way out and 5 minutes more`() {
        useUpTime()
        phone.pressOverlay("5 minutos más")
        assertEquals(5 * 60L, data.sessions.remainingSeconds(AppTargets.YOUTUBE))
        assertTrue("Tiempo cumplido" !in phone.overlayTexts)
        waitForTheEnd()
        phone.pressOverlay("Salir de YouTube")
        assertEquals(listOf(GLOBAL_ACTION_HOME), phone.globalActions)
        assertTrue("${phone.overlayTexts}", phone.overlayTexts.isEmpty())
        assertEquals(1, today().getValue(AppTargets.YOUTUBE).sessions)
    }

    // --- Usage ---

    @Test
    fun `the time in a supervised app is recorded`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        phone.wait(Duration.ofSeconds(90))
        phone.open(LAUNCHER)
        phone.wait(Duration.ofSeconds(90))
        assertEquals(90, usedSeconds(AppTargets.YOUTUBE))
    }

    @Test
    fun `reaching the goal of the app is said once, without stopping anything`() {
        set(AppTargets.YOUTUBE) { it.copy(goalMinutes = 5) }
        data.sessions.startTimed(AppTargets.YOUTUBE, 10)
        phone.open(AppTargets.YOUTUBE)
        fun isSaid() = phone.overlayTexts.any { "Has llegado a tu meta de hoy en YouTube" in it }
        phone.wait(Duration.ofSeconds(299))
        assertFalse(isSaid())
        phone.wait(Duration.ofSeconds(2))
        assertTrue(isSaid())
        phone.wait(Duration.ofSeconds(60))
        assertFalse(isSaid())
        assertNull(phone.openedPause())
        assertEquals(emptyList<Int>(), phone.globalActions)
    }

    @Test
    fun `a window of the launcher while the app is still there does not stop the count`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        phone.send(TYPE_WINDOW_STATE_CHANGED, LAUNCHER)
        phone.wait(Duration.ofSeconds(30))
        phone.open(LAUNCHER)
        assertEquals(30, usedSeconds(AppTargets.YOUTUBE))
    }

    @Test
    fun `an exit that nobody told about is found within a minute and not counted`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        phone.show(emptyScreen(LAUNCHER))
        phone.wait(Duration.ofMinutes(10))
        assertEquals(0, usedSeconds(AppTargets.YOUTUBE))
    }

    @Test
    fun `time on the pause is not time in the app, though its window comes late`() {
        phone.open(AppTargets.YOUTUBE)
        assertNotNull(phone.openedPause())
        phone.openOwn()
        phone.wait(Duration.ofSeconds(2))
        phone.send(TYPE_WINDOW_STATE_CHANGED, AppTargets.YOUTUBE)
        repeat(7) {
            phone.content(AppTargets.YOUTUBE)
            phone.wait(Duration.ofSeconds(1))
        }
        assertNull("The pause opens once", phone.openedPause())
        phone.open(LAUNCHER)
        phone.wait(Duration.ofSeconds(2))
        assertEquals(0, usedSeconds(AppTargets.YOUTUBE))
    }

    @Test
    fun `nor is it when Android never tells about the window of the pause`() {
        phone.open(AppTargets.YOUTUBE)
        val pause = Robolectric.buildActivity(TimePromptActivity::class.java, phone.openedScreen())
            .create().start().resume()
        phone.show(emptyScreen("app.halia"))
        repeat(13) {
            phone.content(AppTargets.YOUTUBE)
            phone.wait(Duration.ofSeconds(1))
        }
        // The user goes in, and only from then on it counts
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.signals.send(ServiceSignal.SessionGranted(AppTargets.YOUTUBE))
        phone.show(emptyScreen(AppTargets.YOUTUBE))
        pause.pause().stop().destroy()
        phone.wait(Duration.ofSeconds(30))
        phone.open(LAUNCHER)
        val counted = usedSeconds(AppTargets.YOUTUBE)
        assertTrue("$counted", counted in 29..30)
    }

    @Test
    fun `nor is it when the app is still the active window for a moment`() {
        phone.open(AppTargets.YOUTUBE)
        phone.openOwn()
        phone.show(emptyScreen(AppTargets.YOUTUBE))
        phone.send(TYPE_WINDOW_STATE_CHANGED, AppTargets.YOUTUBE)
        phone.content(AppTargets.YOUTUBE)
        phone.show(emptyScreen("app.halia"))
        phone.wait(Duration.ofSeconds(8))
        phone.open(LAUNCHER)
        phone.wait(Duration.ofSeconds(2))
        assertEquals(0, usedSeconds(AppTargets.YOUTUBE))
    }

    @Test
    fun `after the pause the count starts, even if the app says nothing`() {
        set(AppTargets.X) { it.copy(pause = true) }
        listOf(AppTargets.YOUTUBE, AppTargets.X).forEach { app ->
            phone.open(app)
            phone.openOwn()
            phone.wait(Duration.ofSeconds(8))
            data.sessions.startTimed(app, 5)
            phone.signals.send(ServiceSignal.SessionGranted(app))
            phone.show(emptyScreen(app))
            phone.wait(Duration.ofSeconds(30))
            phone.open(LAUNCHER)
            assertTrue("$app ${usedSeconds(app)}", usedSeconds(app) in 29..30)
        }
    }

    // --- Reels and Shorts ---

    @Test
    fun `a tap on the Shorts tab goes back`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE, capturedScreen("youtube-home", AppTargets.YOUTUBE))
        val tab = node(
            JSONObject("""{"b":[266,2221,544,2347],"desc":"Shorts"}"""),
            AppTargets.YOUTUBE
        )
        phone.send(TYPE_VIEW_CLICKED, AppTargets.YOUTUBE, tab)
        phone.wait(Duration.ofMillis(200))
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
        assertTrue(phone.overlayTexts.any { "Shorts, escondidos" in it })
    }

    @Test
    fun `a tap on the cover of the Shorts tab says why, and is counted once`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE, capturedScreen("youtube-home", AppTargets.YOUTUBE))
        repeat(2) {
            phone.tapOverlay("Shorts, escondidos")
            val screen = phone.openedScreen()
            assertEquals(true, screen?.getBooleanExtra(TimePromptActivity.EXTRA_HIDDEN, false))
            // Back in the app, the cover is there again and there is no pause
            phone.openOwn()
            phone.wait(Duration.ofSeconds(5))
            phone.open(AppTargets.YOUTUBE, capturedScreen("youtube-home", AppTargets.YOUTUBE))
            assertNull(phone.openedPause())
        }
        assertEquals(1, today().getValue(AppTargets.YOUTUBE).blocks)
    }

    @Test
    fun `the Shorts shelf is covered`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE, capturedScreen("youtube-home-shelf", AppTargets.YOUTUBE))
        assertTrue("${phone.overlayTexts}", "Shorts, escondidos" in phone.overlayTexts)
        phone.open(LAUNCHER)
        assertTrue("${phone.overlayTexts}", "Shorts, escondidos" !in phone.overlayTexts)
    }

    @Test
    fun `the Explore grid is covered`() {
        data.sessions.startTimed(AppTargets.INSTAGRAM, 5)
        phone.open(AppTargets.INSTAGRAM, capturedScreen("instagram-explore", AppTargets.INSTAGRAM))
        assertTrue("${phone.overlayTexts}", "Explorar, escondido" in phone.overlayTexts)
    }

    @Test
    fun `a sent Reel can be watched, and scrolling to the next one goes back`() {
        data.sessions.startTimed(AppTargets.INSTAGRAM, 5)
        val reels = capturedScreen("instagram-reels", AppTargets.INSTAGRAM)
        phone.open(AppTargets.INSTAGRAM, reels)
        phone.wait(Duration.ofSeconds(20))
        assertEquals(emptyList<Int>(), phone.globalActions)

        scrollReels(reels)
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
        assertEquals(1, today().getValue(AppTargets.INSTAGRAM).blocks)
    }

    @Test
    fun `a Short opened by a link can be watched, and the next one goes back`() {
        openShort()
        phone.wait(Duration.ofSeconds(20))
        assertEquals(emptyList<Int>(), phone.globalActions)

        // YouTube says nothing when the video changes
        phone.show(shorts(handle = "@another"))
        phone.wait(Duration.ofMillis(1_100))
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
        assertEquals(1, today().getValue(AppTargets.YOUTUBE).blocks)
        assertTrue(phone.overlayTexts.any { "aquí paro" in it })
    }

    @Test
    fun `another link, opened from another app, is another choice`() {
        openShort()
        phone.wait(Duration.ofSeconds(5))
        phone.open(LAUNCHER)
        phone.wait(Duration.ofSeconds(5))
        // The first Short is still there for a moment
        phone.open(AppTargets.YOUTUBE, shorts(handle = "@sent"))
        phone.wait(Duration.ofMillis(500))
        phone.show(shorts(handle = "@another"))
        phone.wait(Duration.ofSeconds(20))
        assertNothingWasStopped(AppTargets.YOUTUBE)
        phone.show(shorts(handle = "@next"))
        phone.wait(Duration.ofMillis(1_100))
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
    }

    @Test
    fun `a sponsored Short, which has no handle, is let through but not the one after it`() {
        openShort()
        phone.wait(Duration.ofSeconds(5))
        phone.show(capturedScreen("youtube-shorts-ad", AppTargets.YOUTUBE))
        phone.wait(Duration.ofSeconds(5))
        assertEquals(emptyList<Int>(), phone.globalActions)
        phone.show(shorts(handle = "@another"))
        phone.wait(Duration.ofSeconds(2))
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
    }

    @Test
    fun `nobody looks at the Shorts viewer once it is closed, or when Shorts are allowed`() {
        openShort()
        phone.wait(Duration.ofSeconds(5))
        phone.show(capturedScreen("youtube-home", AppTargets.YOUTUBE))
        phone.wait(Duration.ofSeconds(2))
        phone.show(shorts(handle = "@another"))
        phone.wait(Duration.ofSeconds(5))
        assertEquals(emptyList<Int>(), phone.globalActions)

        set(AppTargets.YOUTUBE) { it.copy(blockShortForm = false) }
        openShort()
        phone.wait(Duration.ofSeconds(5))
        phone.show(shorts(handle = "@another"))
        phone.wait(Duration.ofSeconds(5))
        assertEquals(emptyList<Int>(), phone.globalActions)
    }

    /** Nine minutes and 50 seconds of the quota of today are gone. */
    private fun almostSpendQuota(app: String) {
        set(app) { it.copy(blockShortForm = true, shortFormQuota = true) }
        data.history.record(HistoryEvent.ShortForm(app, System.currentTimeMillis(), 590))
        data.sessions.startTimed(app, 30)
    }

    @Test
    fun `with quota left, Reels are there and one can go on to the next`() {
        almostSpendQuota(AppTargets.INSTAGRAM)
        phone.open(AppTargets.INSTAGRAM, capturedScreen("instagram-home", AppTargets.INSTAGRAM))
        assertTrue("Reels, cupo gastado" !in phone.overlayLabels)
        val reels = capturedScreen("instagram-reels", AppTargets.INSTAGRAM)
        phone.open(AppTargets.INSTAGRAM, reels)
        phone.wait(Duration.ofSeconds(5))
        scrollReels(reels)
        assertNothingWasStopped(AppTargets.INSTAGRAM)
    }

    @Test
    fun `the quota does not cut the Reel in progress, but there is no next one`() {
        almostSpendQuota(AppTargets.INSTAGRAM)
        val reels = capturedScreen("instagram-reels", AppTargets.INSTAGRAM)
        phone.open(AppTargets.INSTAGRAM, reels)
        phone.wait(Duration.ofSeconds(40))
        assertNothingWasStopped(AppTargets.INSTAGRAM)
        assertEquals(600, today().getValue(AppTargets.INSTAGRAM).shortFormSeconds)

        scrollReels(reels)
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
        phone.open(AppTargets.INSTAGRAM, capturedScreen("instagram-home", AppTargets.INSTAGRAM))
        assertTrue("${phone.overlayLabels}", "Reels, cupo gastado" in phone.overlayLabels)
    }

    @Test
    fun `YouTube, which says nothing when the Short changes, has no next one either`() {
        almostSpendQuota(AppTargets.YOUTUBE)
        phone.open(AppTargets.YOUTUBE, shorts(handle = "@one"))
        phone.wait(Duration.ofSeconds(5))
        phone.show(shorts(handle = "@two"))
        phone.wait(Duration.ofSeconds(30))
        assertNothingWasStopped(AppTargets.YOUTUBE)
        phone.show(shorts(handle = "@three"))
        phone.wait(Duration.ofMillis(1_100))
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
    }

    @Test
    fun `out of Reels and behind another app the quota does not run`() {
        almostSpendQuota(AppTargets.INSTAGRAM)
        phone.open(AppTargets.INSTAGRAM, capturedScreen("instagram-reels", AppTargets.INSTAGRAM))
        phone.wait(Duration.ofSeconds(4))
        phone.openOwn()
        phone.wait(Duration.ofMinutes(2))
        phone.open(AppTargets.INSTAGRAM, capturedScreen("instagram-home", AppTargets.INSTAGRAM))
        phone.wait(Duration.ofMinutes(2))
        phone.open(LAUNCHER)
        assertEquals(594, today().getValue(AppTargets.INSTAGRAM).shortFormSeconds)
    }

    private fun scrollReels(reels: AccessibilityNodeInfo) {
        val pager = reels.findAccessibilityNodeInfosByViewId(
            "com.instagram.android:id/clips_viewer_view_pager"
        ).single()
        phone.send(TYPE_VIEW_SCROLLED, AppTargets.INSTAGRAM, pager) { scrollDeltaY = 300 }
    }

    @Test
    fun `leaving a Short is not moving to the next one`() {
        // The feed says that it scrolled as it comes back, from where it was
        listOf(0 to 900, 40 to 0, 0 to 0).forEach { (deltaY, scrollY) ->
            openShort()
            phone.wait(Duration.ofMillis(1_200))
            val home = capturedScreen("youtube-home", AppTargets.YOUTUBE)
            phone.show(home)
            phone.scroll(AppTargets.YOUTUBE, home.byId("results"), deltaY, scrollY)
            phone.wait(Duration.ofSeconds(3))
        }
        assertNothingWasStopped(AppTargets.YOUTUBE)
    }

    @Test
    fun `the feed that comes back while the Short is still there is not its pager`() {
        openShort()
        phone.wait(Duration.ofMillis(1_200))
        val home = capturedScreen("youtube-home", AppTargets.YOUTUBE)
        phone.scroll(AppTargets.YOUTUBE, home.byId("results"), deltaY = 40, scrollY = 0)
        phone.show(home)
        phone.wait(Duration.ofSeconds(3))
        assertNothingWasStopped(AppTargets.YOUTUBE)
    }

    @Test
    fun `the pager of a viewer that closes also says that it scrolled, by nothing`() {
        openShort()
        phone.wait(Duration.ofMillis(1_200))
        val short = shorts(handle = "@sent")
        phone.scroll(AppTargets.YOUTUBE, short.byId("reel_recycler"), deltaY = 0, scrollY = 0)
        phone.show(capturedScreen("youtube-home", AppTargets.YOUTUBE))
        phone.wait(Duration.ofSeconds(3))
        assertNothingWasStopped(AppTargets.YOUTUBE)
    }

    @Test
    fun `leaving a sent Reel for the chat is not moving to the next one`() {
        data.sessions.startTimed(AppTargets.INSTAGRAM, 5)
        val reels = capturedScreen("instagram-reels", AppTargets.INSTAGRAM)
        phone.open(AppTargets.INSTAGRAM, reels)
        phone.wait(Duration.ofMillis(1_200))
        val home = capturedScreen("instagram-home", AppTargets.INSTAGRAM)
        phone.show(home)
        phone.scroll(AppTargets.INSTAGRAM, home.byId("list", "android"), deltaY = 40, scrollY = 0)
        phone.wait(Duration.ofSeconds(3))
        assertNothingWasStopped(AppTargets.INSTAGRAM)
    }

    @Test
    fun `a scroll of the Shorts pager goes back at once`() {
        openShort()
        phone.wait(Duration.ofMillis(1_200))
        val pager = shorts(handle = "@sent").byId("reel_recycler")
        phone.scroll(AppTargets.YOUTUBE, pager, deltaY = 300, scrollY = 0)
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
    }

    @Test
    fun `a scroll that does not say how much also goes back, if the viewer stays`() {
        openShort()
        phone.wait(Duration.ofMillis(1_200))
        val pager = shorts(handle = "@sent").byId("reel_recycler")
        phone.scroll(AppTargets.YOUTUBE, pager, deltaY = 0, scrollY = 0)
        phone.wait(Duration.ofMillis(300))
        assertEquals(listOf(GLOBAL_ACTION_BACK), phone.globalActions)
    }

    private fun assertNothingWasStopped(app: String) {
        assertEquals(emptyList<Int>(), phone.globalActions)
        assertEquals(0, today()[app]?.blocks ?: 0)
        assertTrue("${phone.overlayTexts}", phone.overlayTexts.none { "aquí paro" in it })
    }

    private fun AccessibilityNodeInfo.byId(id: String, owner: String = "$packageName") =
        findAccessibilityNodeInfosByViewId("$owner:id/$id").first()

    // --- TikTok ---

    @Test
    fun `strict mode leaves TikTok on the first scroll`() {
        set(AppTargets.TIKTOK_GLOBAL) { it.copy(blockShortForm = true) }
        data.sessions.startTimed(AppTargets.TIKTOK_GLOBAL, 5)
        phone.open(AppTargets.TIKTOK_GLOBAL)
        scrollTikTokTo(page = 1)
        assertEquals(listOf(GLOBAL_ACTION_HOME), phone.globalActions)
    }

    @Test
    fun `the video quota brings the pause back`() {
        set(AppTargets.TIKTOK_GLOBAL) { it.copy(pause = true, videosPerSession = 3) }
        data.sessions.startTimed(AppTargets.TIKTOK_GLOBAL, 5)
        phone.open(AppTargets.TIKTOK_GLOBAL)
        (1..2).forEach(::scrollTikTokTo)
        assertNull(phone.openedPause())
        scrollTikTokTo(page = 3)
        assertNotNull(phone.openedPause())
        assertTrue(!data.sessions.isActive(AppTargets.TIKTOK_GLOBAL))
    }

    // --- Signals ---

    @Test
    fun `the time left appears with the session and goes when the sessions are cleared`() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE)
        val withTimer = phone.overlayCount
        assertTrue(withTimer > 0)
        phone.signals.send(ServiceSignal.SessionsCleared)
        phone.idle()
        assertEquals(withTimer - 1, phone.overlayCount)
    }

    private fun openShort() {
        data.sessions.startTimed(AppTargets.YOUTUBE, 5)
        phone.open(AppTargets.YOUTUBE, shorts(handle = "@sent"))
    }

    private fun shorts(handle: String) = capturedScreen("youtube-shorts", AppTargets.YOUTUBE) {
        it.replace("@handle-2", handle)
    }

    private fun scrollTikTokTo(page: Int) {
        val height = 2_200
        val id = "${AppTargets.TIKTOK_GLOBAL}:id/viewpager"
        val pager = node(
            JSONObject("""{"b":[0,0,1080,$height],"id":"$id"}"""),
            AppTargets.TIKTOK_GLOBAL
        )
        phone.send(TYPE_VIEW_SCROLLED, AppTargets.TIKTOK_GLOBAL, pager) {
            scrollY = page * height
            scrollDeltaY = height
        }
    }

    private fun set(app: String, change: (AppSettings) -> AppSettings) = data.settings.update {
        it.copy(apps = it.apps + (app to change(it.apps[app] ?: AppSettings())))
    }

    private fun usedSeconds(app: String) = data.history.value.lifetimeSeconds()[app] ?: 0

    private fun today() = HaliaDay.of(System.currentTimeMillis(), ZoneId.systemDefault()).let {
        data.history.value.days(it, it, ZoneId.systemDefault()).single().apps
    }
}
