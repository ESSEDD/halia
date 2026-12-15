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

    override fun isTabId(id: String): Boolean = "clips_tab" in id

    override fun isPagerId(id: String): Boolean =
        "clips_viewer_view_pager" in id || "clips_video" in id

    override fun tabCandidates(root: ScreenNode): Sequence<ScreenNode> = sequence {
        yieldAll(root.findByViewId("$ID/clips_tab"))
        yieldAll(super.tabCandidates(root))
    }

    /**
     * Area of the Explore recommendation grid, between the search bar and the tab bar, or null
     * when it is not on screen. As soon as the user types a search, the hint disappears.
     */
    fun exploreGrid(root: ScreenNode, screen: ScreenSize): Bounds? {
        val hint = root.firstVisible("$ID/action_bar_search_hints_text_layout") ?: return null
        root.firstVisible("$ID/grid_card_layout_container")
            ?: root.firstVisible("$ID/play_count_container")
            ?: return null
        val tabTop = root.firstVisible("$ID/tab_bar")?.bounds?.top
            ?: (screen.height * 0.9f).toInt()
        val top = hint.bounds.bottom + (12 * screen.density).toInt()
        return Bounds(0, top, screen.width, tabTop)
    }
}

private const val ID = "com.instagram.android:id"
