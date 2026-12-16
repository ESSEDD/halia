package app.halia.detection

import app.halia.detection.ShortFormSensor.ScrollSource
import app.halia.detection.ShortFormSensor.TabButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sensors against real screens, captured in Spanish with Instagram 458, YouTube 21.49, TikTok
 * 48.1 and Facebook 590.1, and sanitised on the phone. When an app changes,
 * add a new capture next to the old one: see "New captures" in AGENTS.md.
 */
class CapturedScreensTest {

    private val phone = ScreenSize(width = 1080, height = 2410, density = 2.625f)

    private fun InstagramSensor.tab(screen: String) = findTab(screen(screen), phone) { false }
    private fun YouTubeSensor.tab(screen: String) = findTab(screen(screen), phone) { false }

    // --- Instagram ---

    @Test
    fun `instagram - the Reels tab is found on every screen with navigation`() {
        val expected = TabButton(
            area = Bounds(249, 2211, 448, 2410),
            icon = Bounds(317, 2243, 379, 2305)
        )
        assertEquals(expected, InstagramSensor.tab("instagram-home"))
        assertEquals(expected, InstagramSensor.tab("instagram-explore"))
        assertEquals(expected, InstagramSensor.tab("instagram-reels"))
    }

    @Test
    fun `instagram - the Reels viewer is told apart from the feed and Explore`() {
        assertTrue(InstagramSensor.isViewerVisible(screen("instagram-reels")))
        assertFalse(InstagramSensor.isViewerVisible(screen("instagram-home")))
        assertFalse(InstagramSensor.isViewerVisible(screen("instagram-explore")))
    }

    @Test
    fun `instagram - no sheet is open over these screens`() {
        listOf("instagram-home", "instagram-explore", "instagram-reels").forEach {
            assertFalse(it, InstagramSensor.isSheetOpen(screen(it)))
        }
    }

    @Test
    fun `instagram - the creator of a Reel is read`() {
        val creator = InstagramSensor.creator(screen("instagram-reels"))
        assertTrue("$creator", creator.orEmpty().startsWith("text-"))
        assertNull(InstagramSensor.creator(screen("instagram-home")))
    }

    @Test
    fun `instagram - the Reels pager is the viewer's`() {
        val pager = screen("instagram-reels")
            .findByViewId("com.instagram.android:id/clips_viewer_view_pager").single()
        assertEquals(
            ScrollSource.VIEWER_PAGER,
            InstagramSensor.scrollSource(pager, pager.className, phone.height)
        )
    }

    @Test
    fun `instagram - the Explore grid is covered only in Explore`() {
        assertEquals(
            Bounds(0, 331, 1080, 2179),
            InstagramSensor.exploreGrid(screen("instagram-explore"), phone)
        )
        // Both keep the grid loaded off screen
        assertNull(InstagramSensor.exploreGrid(screen("instagram-home"), phone))
        assertNull(InstagramSensor.exploreGrid(screen("instagram-reels"), phone))
    }

    // --- YouTube ---

    @Test
    fun `youtube - the Shorts tab is found, not the Shorts title of the shelf`() {
        val expected = TabButton(
            area = Bounds(266, 2221, 544, 2410),
            icon = Bounds(374, 2275, 436, 2337)
        )
        listOf("youtube-home", "youtube-home-shelf", "youtube-home-shelf-cut").forEach {
            assertEquals(it, expected, YouTubeSensor.tab(it))
        }
    }

    @Test
    fun `youtube - the Shorts viewer is told apart from the home feed`() {
        assertTrue(YouTubeSensor.isViewerVisible(screen("youtube-shorts")))
        // A sponsored Short has no Remix button
        assertTrue(YouTubeSensor.isViewerVisible(screen("youtube-shorts-ad")))
        listOf("youtube-home", "youtube-home-shelf", "youtube-home-shelf-cut").forEach {
            assertFalse(it, YouTubeSensor.isViewerVisible(screen(it)))
        }
    }

    @Test
    fun `youtube - no sheet is open over the Shorts viewer`() {
        assertFalse(YouTubeSensor.isSheetOpen(screen("youtube-shorts")))
    }

    @Test
    fun `youtube - the creator of a Short is read, and a sponsored one has none`() {
        assertEquals("@handle-2", YouTubeSensor.creator(screen("youtube-shorts")))
        assertNull(YouTubeSensor.creator(screen("youtube-shorts-ad")))
    }

    @Test
    fun `youtube - the shelf is covered from its title down to the bottom bar`() {
        assertEquals(
            Bounds(0, 469, 1080, 2221),
            YouTubeSensor.shortsShelf(screen("youtube-home-shelf"), phone)?.area
        )
        assertEquals(
            Bounds(0, 1399, 1080, 2221),
            YouTubeSensor.shortsShelf(screen("youtube-home-shelf-cut"), phone)?.area
        )
    }

    @Test
    fun `youtube - a feed of regular videos has no shelf`() {
        assertNull(YouTubeSensor.shortsShelf(screen("youtube-home"), phone))
        assertNull(YouTubeSensor.shortsShelf(screen("youtube-shorts"), phone))
    }

    // --- Facebook ---

    private fun FacebookSensor.tab(screen: String) = findTab(screen(screen), phone) { false }

    @Test
    fun `facebook - the Reels tab is found while its bar is there, and not once it slides away`() {
        val expected = TabButton(
            area = Bounds(176, 2200, 364, 2410),
            icon = Bounds(239, 2242, 301, 2304)
        )
        assertEquals(expected, FacebookSensor.tab("facebook-home"))
        assertNull(FacebookSensor.tab("facebook-home-scrolled"))
        assertNull(FacebookSensor.tab("facebook-video"))
    }

    @Test
    fun `facebook - the Reels tab is known to be open`() {
        listOf("facebook-reels", "facebook-reels-next").forEach {
            val tab = FacebookSensor.openTab(screen(it))
            assertEquals(it, "Inicio", FacebookSensor.homeTab(tab!!)?.contentDescription)
        }
        listOf("facebook-home", "facebook-home-scrolled", "facebook-video").forEach {
            assertNull(it, FacebookSensor.openTab(screen(it)))
        }
    }

    @Test
    fun `facebook - the viewer is told apart from the home and from the Reels tab`() {
        listOf("facebook-video", "facebook-video-swiped-back").forEach {
            assertTrue(it, FacebookSensor.isViewerVisible(screen(it)))
        }
        listOf("facebook-home", "facebook-home-scrolled", "facebook-reels").forEach {
            assertFalse(it, FacebookSensor.isViewerVisible(screen(it)))
        }
    }

    @Test
    fun `facebook - only the list of videos is a pager of videos`() {
        fun pagers(screen: String) = lists(screen(screen)).filter(FacebookSensor::isVideoPager)
        listOf("facebook-video", "facebook-video-swiped-back", "facebook-reels-next").forEach {
            assertEquals(it, 1, pagers(it).size)
        }
        listOf("facebook-home", "facebook-home-scrolled").forEach {
            assertTrue(it, lists(screen(it)).isNotEmpty() && pagers(it).isEmpty())
        }
    }

    private fun lists(node: ScreenNode): List<ScreenNode> =
        listOf(node).filter { "RecyclerView" in it.className.orEmpty() } +
            node.children.flatMap(::lists)

    @Test
    fun `facebook - what is called Reels without being the tab is not the tab`() {
        assertFalse(FacebookSensor.isTab(null, "Reels", "Reels"))
    }

    // --- TikTok ---

    @Test
    fun `tiktok - the feed pager is recognised and fills most of the screen`() {
        val pagers = screen("tiktok-feed").findByViewId("com.zhiliaoapp.musically:id/viewpager")
        assertTrue(pagers.isNotEmpty())
        assertTrue(pagers.all(TikTokSensor::isFeedPager))
        assertTrue(pagers.all { it.bounds.height > phone.height / 2 })
    }
}
