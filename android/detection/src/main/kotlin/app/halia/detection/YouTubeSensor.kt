package app.halia.detection

/** YouTube: Shorts, as a tab, as a viewer and as a shelf inside the feeds. */
object YouTubeSensor : ShortFormSensor(
    viewerIds = listOf(
        "$ID/reel_recycler",
        "$ID/reel_watch_fragment_root",
        "$ID/reel_player_page_container",
        "$ID/reel_watch_player",
        "$ID/reel_watch_player_view",
        "$ID/reel_player_overlay_container",
        "$ID/reel_dyn_remix",
        "$ID/reel_progress_bar",
        "$ID/shorts_player_view"
    ),
    sheetIds = listOf("$ID/engagement_panel_content", "$ID/engagement_panel_wrapper"),
    creatorIds = listOf("$ID/reel_player_channel_name", "$ID/channel_name"),
    tabLabel = "Shorts"
) {

    /** A Shorts shelf on screen: the [feed] it scrolls with and the area to cover. */
    data class Shelf(val feed: ScreenNode, val area: Bounds)

    private const val FEED = "$ID/results"
    private const val TOP_TABS = "$ID/home_tabs_bar"
    private const val BOTTOM_BAR = "$ID/pivot_bar"

    override val lookupIds: List<String>
        get() = super.lookupIds + listOf(FEED, TOP_TABS, BOTTOM_BAR)

    // Newer players (Litho UI) have no static view ids, but only Shorts have a Remix button
    private val REMIX_LABELS = listOf("Remix", "Remezclar")

    override fun isViewerVisible(root: ScreenNode): Boolean = super.isViewerVisible(root) ||
        REMIX_LABELS.any { label -> root.findByText(label).any { it.isVisible } }

    /** Without view ids either, channel handles always start with "@". */
    override fun creator(root: ScreenNode): String? = super.creator(root)
        ?: root.findByText("@").filter { it.isVisible }.map { it.trimmedText }
            .firstOrNull { it.startsWith("@") && it.length in CREATOR_LENGTH && " " !in it }

    override fun isTabId(id: String): Boolean = "pivot_bar_shorts" in id

    override fun isPagerId(id: String): Boolean = "reel_" in id || "shorts" in id

    /** YouTube's tab has no label: the icon is pinned ~4dp above the button's bottom edge. */
    override fun iconCenterY(tab: Bounds, half: Int, density: Float): Int =
        tab.bottom - (4 * density).toInt() - half

    /** The Shorts shelf in the feed on screen (home, subscriptions, search), or null. */
    fun shortsShelf(root: ScreenNode, screen: ScreenSize): Shelf? {
        val feed = root.firstVisible(FEED) ?: return null
        val shelf = ShortsShelfFinder(screen).find(feed) ?: return null
        // YouTube draws edge-to-edge when its header collapses: then cover up to the very top
        val topLimit = root.firstVisible(TOP_TABS)?.bounds?.bottom ?: 0
        val bottomLimit = root.firstVisible(BOTTOM_BAR)?.bounds?.top
            ?: (screen.height * 0.9f).toInt()
        val area = Bounds(
            0,
            maxOf(shelf.top, topLimit),
            screen.width,
            minOf(shelf.bottom, bottomLimit)
        )
        return if (area.height > 0) Shelf(feed, area) else null
    }
}

private const val ID = "com.google.android.youtube:id"
