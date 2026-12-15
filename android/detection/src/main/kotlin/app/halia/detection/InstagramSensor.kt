package app.halia.detection

/** Instagram: Reels (the tab and the viewer) and the Explore grid. */
object InstagramSensor : ShortFormSensor(
    viewerIds = listOf("$ID/clips_viewer_view_pager", "$ID/clips_ufi_component"),
    sheetIds = listOf(
        "$ID/layout_comment_thread_edittext",
        "$ID/comment_composer_parent",
        "$ID/direct_share_sheet_grid_view_pager",
        "$ID/bottom_sheet_container"
    ),
    creatorIds = listOf("$ID/clips_author_username", "$ID/clips_author_info_component"),
    tabLabel = "Reels"
) {

    private const val TAB = "$ID/clips_tab"
    private const val SEARCH_HINT = "$ID/action_bar_search_hints_text_layout"
    private const val GRID_CARD = "$ID/grid_card_layout_container"
    private const val GRID_PLAY_COUNT = "$ID/play_count_container"
    private const val TAB_BAR = "$ID/tab_bar"

    override val lookupIds: List<String>
        get() = super.lookupIds + listOf(TAB, SEARCH_HINT, GRID_CARD, GRID_PLAY_COUNT, TAB_BAR)

    override fun isTabId(id: String): Boolean = "clips_tab" in id

    override fun isPagerId(id: String): Boolean =
        "clips_viewer_view_pager" in id || "clips_video" in id

    override fun tabCandidates(root: ScreenNode): Sequence<ScreenNode> = sequence {
        yieldAll(root.findByViewId(TAB))
        yieldAll(super.tabCandidates(root))
    }

    /**
     * Area of the Explore recommendation grid, between the search bar and the tab bar, or null
     * when it is not on screen. As soon as the user types a search, the hint disappears.
     */
    fun exploreGrid(root: ScreenNode, screen: ScreenSize): Bounds? {
        val hint = root.firstVisible(SEARCH_HINT) ?: return null
        root.firstVisible(GRID_CARD)
            ?: root.firstVisible(GRID_PLAY_COUNT)
            ?: return null
        val tabTop = root.firstVisible(TAB_BAR)?.bounds?.top
            ?: (screen.height * 0.9f).toInt()
        val top = hint.bounds.bottom + (12 * screen.density).toInt()
        return Bounds(0, top, screen.width, tabTop)
    }
}

private const val ID = "com.instagram.android:id"
