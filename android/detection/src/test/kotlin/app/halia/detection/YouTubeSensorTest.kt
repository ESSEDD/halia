package app.halia.detection

import app.halia.detection.ShortFormSensor.ScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ID = "com.google.android.youtube:id"

/** Shapes written by hand from the v1 rules. */
class YouTubeSensorTest {

    private val screen = ScreenSize(width = 1000, height = 2000, density = 2.5f)

    private fun root(vararg kids: String) =
        node("""{"b":[0,0,1000,2000],"kids":[${kids.joinToString()}]}""")

    // --- Viewer and sheets ---

    @Test
    fun `the viewer is recognised by id or by its Remix button`() {
        assertTrue(
            YouTubeSensor.isViewerVisible(root("""{"b":[0,0,9,9],"id":"$ID/reel_recycler"}"""))
        )
        assertTrue(YouTubeSensor.isViewerVisible(root("""{"b":[0,0,9,9],"desc":"Remix"}""")))
        assertTrue(YouTubeSensor.isViewerVisible(root("""{"b":[0,0,9,9],"text":"Remezclar"}""")))
        assertFalse(
            YouTubeSensor.isViewerVisible(root("""{"b":[0,0,9,9],"text":"Remix","hidden":true}"""))
        )
        assertFalse(YouTubeSensor.isViewerVisible(root()))
    }

    @Test
    fun `the engagement panel is a sheet`() {
        assertTrue(
            YouTubeSensor.isSheetOpen(
                root("""{"b":[0,800,1000,2000],"id":"$ID/engagement_panel_content"}""")
            )
        )
        assertFalse(YouTubeSensor.isSheetOpen(root()))
    }

    // --- Creator ---

    @Test
    fun `the channel name wins over a handle`() {
        val handle = """{"b":[0,0,9,9],"text":"@handle"}"""
        val name = """{"b":[0,0,9,9],"id":"$ID/reel_player_channel_name","text":"Channel"}"""
        assertEquals("Channel", YouTubeSensor.creator(root(handle, name)))
        assertEquals("@handle", YouTubeSensor.creator(root(handle)))
    }

    @Test
    fun `only a bare visible handle is a creator`() {
        fun creator(text: String, extra: String = "") =
            YouTubeSensor.creator(root("""{"b":[0,0,9,9],"text":"$text"$extra}"""))
        assertNull(creator("by @handle"))
        assertNull(creator("@handle and more"))
        assertNull(creator("@"))
        assertNull(creator("@" + "x".repeat(40)))
        assertNull(creator("@handle", ""","hidden":true"""))
    }

    private fun page(bottom: Int, vararg kids: String) =
        """{"b":[0,0,1080,$bottom],"id":"$ID/reel_player_page_container",
            "kids":[{"b":[0,0,9,9],"kids":[${kids.joinToString()}]}]}"""

    @Test
    fun `inside the video's page the handle can be a description`() {
        val handle = """{"b":[0,0,9,9],"desc":"@handle"}"""
        val button = """{"b":[0,0,9,9],"desc":"Subscribe to @handle"}"""
        assertEquals("@handle", YouTubeSensor.creator(root(page(2000, button, handle))))
        // Elsewhere it can be anybody's
        assertNull(YouTubeSensor.creator(root(page(2000, button), handle)))
        assertNull(YouTubeSensor.creator(root(handle)))
    }

    @Test
    fun `between two videos, the creator is that of the one that shows most`() {
        val leaving = page(600, """{"b":[0,0,9,9],"desc":"@leaving"}""")
        val coming = page(1400, """{"b":[0,0,9,9],"desc":"@coming"}""")
        assertEquals("@coming", YouTubeSensor.creator(root(leaving, coming)))
    }

    @Test
    fun `the search for the handle is bounded`() {
        val others = Array(100) { """{"b":[0,0,9,9],"desc":"text"}""" }
        val handle = """{"b":[0,0,9,9],"desc":"@handle"}"""
        assertNull(YouTubeSensor.creator(root(page(2000, *others, handle))))
    }

    // --- Tab ---

    @Test
    fun `a tap is on the tab by id, description or text`() {
        assertTrue(YouTubeSensor.isTab("$ID/pivot_bar_shorts_button", null, null))
        assertTrue(YouTubeSensor.isTab(null, "Shorts", null))
        assertTrue(YouTubeSensor.isTab(null, null, "SHORTS"))
        assertFalse(YouTubeSensor.isTab("$ID/clips_tab", "Reels", null))
    }

    @Test
    fun `an unlabelled tab has its icon 4dp above the bottom edge`() {
        val tab = YouTubeSensor.findTab(
            root("""{"b":[200,1800,400,1920],"desc":"Shorts","click":true}"""),
            screen
        ) { false }
        assertEquals(Bounds(196, 1800, 404, 2000), tab?.area)
        assertEquals(Bounds(270, 1850, 330, 1910), tab?.icon)
    }

    // --- Scroll sources ---

    @Test
    fun `scroll sources are classified by id`() {
        fun scroll(id: String) = YouTubeSensor.scrollSource(
            node("""{"b":[0,0,9,9],"id":"$ID/$id"}"""),
            null,
            screen.height
        )
        assertEquals(ScrollSource.VIEWER_PAGER, scroll("reel_recycler"))
        assertEquals(ScrollSource.LIKELY_PAGER, scroll("reel_watch_player"))
        assertEquals(ScrollSource.LIKELY_PAGER, scroll("shorts_player_view"))
        assertEquals(ScrollSource.OTHER, scroll("engagement_panel_reel_list"))
        assertEquals(ScrollSource.OTHER, scroll("results"))
    }

    // --- Shorts shelf ---

    private val header = """{"b":[0,490,1000,590]}"""
    private val left = """{"b":[10,600,490,1400]}"""
    private val right = """{"b":[510,600,990,1400]}"""
    private val tabsBar = """{"b":[0,100,1000,200],"id":"$ID/home_tabs_bar"}"""
    private val navBar = """{"b":[0,1850,1000,1950],"id":"$ID/pivot_bar"}"""

    /** The feed holds [tiles]; the bars are outside it, as on the real screen. */
    private fun shelf(vararg tiles: String, bars: List<String> = listOf(tabsBar, navBar)) =
        YouTubeSensor.shortsShelf(
            root(
                """{"b":[0,100,1000,1900],"id":"$ID/results","kids":[${tiles.joinToString()}]}""",
                *bars.toTypedArray()
            ),
            screen
        )?.area

    @Test
    fun `the shelf covers its tiles and header across the whole width`() {
        assertEquals(Bounds(0, 490, 1000, 1400), shelf(header, left, right))
    }

    @Test
    fun `regular videos are not a shelf`() {
        val video = """{"b":[0,600,1000,1300]}"""
        assertNull(shelf(header, video))
        assertNull(shelf())
        assertNull(YouTubeSensor.shortsShelf(root(left, right), screen))
    }

    @Test
    fun `a single portrait tile is not a shelf`() {
        assertNull(shelf(header, left))
    }

    @Test
    fun `invisible tiles do not count`() {
        assertNull(shelf(left.replace("}", ""","hidden":true}"""), right))
    }

    @Test
    fun `a header further than 16 px is left uncovered`() {
        val far = """{"b":[0,480,1000,583]}"""
        assertEquals(600, shelf(far, left, right)?.top)
        val near = """{"b":[0,480,1000,584]}"""
        assertEquals(480, shelf(near, left, right)?.top)
    }

    @Test
    fun `a row cut by the edge of the screen is still a shelf`() {
        assertEquals(
            Bounds(0, 1500, 1000, 1850),
            shelf("""{"b":[10,1500,490,1900]}""", """{"b":[510,1500,990,1900]}""")
        )
    }

    @Test
    fun `cut tiles that are not aligned are not a row`() {
        assertNull(shelf("""{"b":[10,1500,490,1900]}""", """{"b":[510,1509,990,1900]}"""))
    }

    @Test
    fun `cut tiles stacked next to the shelf are covered too, one after another`() {
        val below = """{"b":[10,1420,490,1600]}"""
        val furtherBelow = """{"b":[10,1610,490,1700]}"""
        val apart = """{"b":[10,1750,490,1840]}"""
        assertEquals(Bounds(0, 600, 1000, 1700), shelf(furtherBelow, apart, left, right, below))
    }

    @Test
    fun `the shelf is clamped between the top tabs and the bottom bar`() {
        val tall = arrayOf("""{"b":[10,150,490,1900]}""", """{"b":[510,150,990,1900]}""")
        assertEquals(Bounds(0, 200, 1000, 1850), shelf(*tall))
        // Header collapsed: up to the very top; no bottom bar: 90 % of the screen
        assertEquals(Bounds(0, 150, 1000, 1800), shelf(*tall, bars = emptyList()))
    }

    @Test
    fun `a shelf entirely behind the bars is not covered`() {
        assertNull(shelf("""{"b":[10,110,490,180]}""", """{"b":[510,110,990,180]}"""))
    }

    @Test
    fun `the walk stops nine levels down`() {
        fun nested(levels: Int) = (1..levels).fold("$left,$right") { inner, _ ->
            """{"b":[0,0,0,0],"kids":[$inner]}"""
        }
        assertNotNull(shelf(nested(8)))
        assertNull(shelf(nested(9)))
    }

    @Test
    fun `the walk stops after 500 nodes`() {
        val filler = """{"b":[0,0,0,0]}"""
        // The feed itself is the first node
        assertNotNull(shelf(*Array(497) { filler }, left, right))
        assertNull(shelf(*Array(498) { filler }, left, right))
    }

    @Test
    fun `the feed comes with the shelf, to scroll it`() {
        val shelf = YouTubeSensor.shortsShelf(
            root("""{"b":[0,100,1000,1900],"id":"$ID/results","kids":[$left,$right]}"""),
            screen
        )
        assertEquals("$ID/results", shelf?.feed?.viewId)
    }
}
