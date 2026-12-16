package app.halia.detection

import app.halia.detection.ShortFormSensor.ScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ID = "com.instagram.android:id"

/** Shapes written by hand from the v1 rules. */
class InstagramSensorTest {

    private val screen = ScreenSize(width = 1080, height = 2400, density = 2.5f)
    private val never: (Bounds) -> Boolean = { false }

    private fun root(vararg kids: String) =
        node("""{"b":[0,0,1080,2400],"kids":[${kids.joinToString()}]}""")

    private fun findTab(vararg kids: String, isCovered: (Bounds) -> Boolean = never) =
        InstagramSensor.findTab(root(*kids), screen, isCovered)

    // --- Viewer and sheets ---

    @Test
    fun `the viewer is recognised by either of its ids, when visible`() {
        assertTrue(
            InstagramSensor.isViewerVisible(
                root("""{"b":[0,0,9,9],"id":"$ID/clips_ufi_component"}""")
            )
        )
        assertFalse(
            InstagramSensor.isViewerVisible(
                root("""{"b":[0,0,9,9],"id":"$ID/clips_viewer_view_pager","hidden":true}""")
            )
        )
        // The Remix fallback is YouTube's only
        assertFalse(InstagramSensor.isViewerVisible(root("""{"b":[0,0,9,9],"text":"Remix"}""")))
    }

    @Test
    fun `a sheet counts as open only when visible and larger than 200 x 250`() {
        fun sheet(bounds: String, extra: String = "") = InstagramSensor.isSheetOpen(
            root("""{"b":$bounds,"id":"$ID/bottom_sheet_container"$extra}""")
        )
        assertTrue(sheet("[0,1000,1080,2400]"))
        assertTrue(sheet("[0,0,201,251]"))
        assertFalse(sheet("[0,0,201,250]"))
        assertFalse(sheet("[0,0,200,251]"))
        assertFalse(sheet("[0,1000,1080,2400]", ""","hidden":true"""))
    }

    // --- Creator ---

    @Test
    fun `the creator is the first visible name of 2 to 40 characters`() {
        fun creator(vararg texts: String) = InstagramSensor.creator(
            root(
                *texts.map {
                    """{"b":[0,0,9,9],"id":"$ID/clips_author_username","text":"$it"}"""
                }.toTypedArray()
            )
        )
        assertEquals("someone", creator("x", " someone "))
        assertNull(creator("x", "y".repeat(41)))
        // Handles are only looked for on YouTube
        assertNull(InstagramSensor.creator(root("""{"b":[0,0,9,9],"text":"@someone"}""")))
    }

    @Test
    fun `the second creator id is used when the first has no usable text`() {
        val root = root(
            """{"b":[0,0,9,9],"id":"$ID/clips_author_info_component","text":"fallback"}""",
            """{"b":[0,0,9,9],"id":"$ID/clips_author_username","text":"hidden","hidden":true}"""
        )
        assertEquals("fallback", InstagramSensor.creator(root))
    }

    // --- Tab taps ---

    @Test
    fun `a tap is on the tab by id, description or text`() {
        assertTrue(InstagramSensor.isTab("$ID/clips_tab", null, null))
        assertTrue(InstagramSensor.isTab(null, " REELS ", null))
        assertTrue(InstagramSensor.isTab(null, null, "reels"))
        assertFalse(InstagramSensor.isTab(null, "Reels de alguien", "Shorts"))
        assertFalse(InstagramSensor.isTab(null, null, null))
    }

    // --- Tab lookup ---

    @Test
    fun `the tab area is sealed to the screen edge with a 4 px margin`() {
        val tab = findTab("""{"b":[216,2200,432,2330],"id":"$ID/clips_tab","click":true}""")
        assertEquals(Bounds(212, 2200, 436, 2400), tab?.area)
        // No icon exposed and no label: centred, 24dp
        assertEquals(Bounds(294, 2235, 354, 2295), tab?.icon)
    }

    @Test
    fun `the margin never leaves the screen`() {
        val tab = findTab("""{"b":[2,2200,200,2330],"id":"$ID/clips_tab","click":true}""")
        assertEquals(0, tab?.area?.left)
        val last = findTab("""{"b":[880,2200,1080,2330],"id":"$ID/clips_tab","click":true}""")
        assertEquals(1080, last?.area?.right)
    }

    @Test
    fun `elements that do not fit a navigation tab are rejected`() {
        fun tab(bounds: String) = findTab("""{"b":$bounds,"id":"$ID/clips_tab","click":true}""")
        assertNull("above the nav zone", tab("[216,1870,432,2000]"))
        assertNull("too wide", tab("[0,2200,389,2330]"))
        assertNull("too narrow", tab("[216,2200,239,2330]"))
        assertNull("too short", tab("[216,2200,432,2223]"))
        assertNull("too tall", tab("[216,1900,432,2381]"))
        assertNull("off the left edge", tab("[-1,2200,200,2330]"))
        assertNull("off the right edge", tab("[900,2200,1091,2330]"))
    }

    @Test
    fun `the label is used when the id is missing, and resolves to its clickable parent`() {
        val tab = findTab(
            """{"b":[216,2200,432,2330],"click":true,"kids":[
                {"b":[280,2290,360,2320],"text":"Reels"}]}"""
        )
        assertEquals(Bounds(212, 2200, 436, 2400), tab?.area)
        // Labelled: the icon sits 2dp above the text
        assertEquals(Bounds(294, 2225, 354, 2285), tab?.icon)
    }

    @Test
    fun `a label that only contains Reels is not the tab`() {
        assertNull(findTab("""{"b":[216,2200,432,2330],"text":"Reels de alguien","click":true}"""))
    }

    @Test
    fun `a clickable parent that is not tab-sized is ignored`() {
        val tab = findTab(
            """{"b":[0,2200,1080,2330],"click":true,"kids":[{"b":[216,2210,432,2320],"desc":"Reels"}]}"""
        )
        assertEquals(Bounds(212, 2210, 436, 2400), tab?.area)
    }

    @Test
    fun `an invisible tab is accepted only under Halia's own shield`() {
        val hidden = """{"b":[216,2200,432,2330],"id":"$ID/clips_tab","click":true,"hidden":true}"""
        assertNull(findTab(hidden))
        val area = Bounds(212, 2200, 436, 2400)
        assertEquals(area, findTab(hidden, isCovered = { it == area })?.area)
    }

    @Test
    fun `the icon is the first small square inside the tab, up to three levels down`() {
        fun icon(kids: String) = findTab(
            """{"b":[216,2200,432,2330],"id":"$ID/clips_tab","click":true,"kids":[$kids]}"""
        )?.icon
        val glyph = """{"b":[290,2230,350,2290]}"""
        val expected = Bounds(290, 2230, 350, 2290)
        val centred = Bounds(294, 2235, 354, 2295)
        assertEquals(expected, icon("""{"b":[216,2200,432,2330],"kids":[$glyph]}"""))
        assertEquals(
            centred,
            icon(
                """{"b":[0,0,0,0],"kids":[{"b":[0,0,0,0],"kids":[{"b":[0,0,0,0],"kids":[$glyph]}]}]}"""
            )
        )
        assertEquals("not square", centred, icon("""{"b":[220,2230,315,2262]}"""))
        assertEquals("outside the tab", centred, icon("""{"b":[290,2150,350,2210]}"""))
    }

    // --- Scroll sources ---

    private val video = """{"b":[0,0,1080,1200],"id":"$ID/clips_ufi_component"}"""

    private fun scroll(
        id: String?,
        className: String? = null,
        height: Int = 2400,
        kids: String = video
    ) = InstagramSensor.scrollSource(
        node(
            """{"b":[0,0,1080,$height],"kids":[$kids]${id?.let { ""","id":"$it"""" }.orEmpty()}}"""
        ),
        className,
        screen.height
    )

    @Test
    fun `scroll sources are classified by id`() {
        assertEquals(ScrollSource.VIEWER_PAGER, scroll("$ID/clips_viewer_view_pager"))
        assertEquals(ScrollSource.LIKELY_PAGER, scroll("$ID/clips_video_container"))
        assertEquals(ScrollSource.OTHER, scroll("$ID/feed"))
    }

    @Test
    fun `pagers and lists count from half the screen height`() {
        val list = "androidx.recyclerview.widget.RecyclerView"
        assertEquals(ScrollSource.LIKELY_PAGER, scroll(null, list, height = 1200))
        assertEquals(ScrollSource.OTHER, scroll(null, list, height = 1199))
        assertEquals(ScrollSource.LIKELY_PAGER, scroll(null, "androidx.viewpager.widget.ViewPager"))
        assertEquals(ScrollSource.OTHER, scroll(null, "android.widget.ScrollView"))
        assertEquals(ScrollSource.OTHER, InstagramSensor.scrollSource(null, list, screen.height))
    }

    @Test
    fun `a tall list without the viewer inside is the feed or the chat`() {
        val list = "androidx.recyclerview.widget.RecyclerView"
        assertEquals(ScrollSource.OTHER, scroll("android:id/list", list, kids = ""))
        assertEquals(ScrollSource.OTHER, scroll(null, list, kids = ""))
    }

    @Test
    fun `comments, share sheets and direct messages are never the viewer`() {
        val list = "androidx.recyclerview.widget.RecyclerView"
        assertEquals(ScrollSource.OTHER, scroll("$ID/comment_list", list))
        assertEquals(ScrollSource.OTHER, scroll("$ID/share_grid", list))
        assertEquals(ScrollSource.OTHER, scroll("$ID/direct_thread", list))
    }

    // --- Explore ---

    private val hint =
        """{"b":[40,150,1040,250],"id":"$ID/action_bar_search_hints_text_layout"}"""
    private val card = """{"b":[0,300,500,900],"id":"$ID/grid_card_layout_container"}"""
    private val tabBar = """{"b":[0,2200,1080,2330],"id":"$ID/tab_bar"}"""

    @Test
    fun `the Explore grid goes from under the search bar to the tab bar`() {
        assertEquals(
            Bounds(0, 280, 1080, 2200),
            InstagramSensor.exploreGrid(root(hint, card, tabBar), screen)
        )
    }

    @Test
    fun `without a tab bar the grid ends at 90 percent of the screen`() {
        val reel = """{"b":[0,300,500,900],"id":"$ID/play_count_container"}"""
        assertEquals(
            Bounds(0, 280, 1080, 2160),
            InstagramSensor.exploreGrid(root(hint, reel), screen)
        )
    }

    @Test
    fun `a typed search or a screen without grid is not Explore`() {
        assertNull(InstagramSensor.exploreGrid(root(card, tabBar), screen))
        assertNull(InstagramSensor.exploreGrid(root(hint, tabBar), screen))
    }
}
