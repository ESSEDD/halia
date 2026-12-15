package app.halia.detection

import app.halia.detection.ShortFormSensor.ScrollSource
import app.halia.detection.ShortFormSensor.TabButton
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sensors against real screens, captured on a real phone in Spanish with
 * Instagram 458, YouTube 21.49 and TikTok 48.1, and sanitised on the phone. When an app changes,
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
    fun `youtube - the creator of a Short is not found (v1 quirk)`() {
        // The handle is on screen, but as a description, and v1 only reads texts
        val shorts = screen("youtube-shorts")
        assertTrue(
            shorts.findByText("@").any { it.contentDescription.orEmpty().startsWith("@handle") }
        )
        assertNull(YouTubeSensor.creator(shorts))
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

    // --- TikTok ---

    @Test
    fun `tiktok - the feed pager is recognised and fills most of the screen`() {
        val pagers = screen("tiktok-feed").findByViewId("com.zhiliaoapp.musically:id/viewpager")
        assertTrue(pagers.isNotEmpty())
        assertTrue(pagers.all(TikTokSensor::isFeedPager))
        assertTrue(pagers.all { it.bounds.height > phone.height / 2 })
    }
}
