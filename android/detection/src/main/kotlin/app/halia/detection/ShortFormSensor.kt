package app.halia.detection

/**
 * Recognises an app's short-form videos (Reels, Shorts): the tab that leads to them and the
 * viewer that plays them. Reads ids, classes, bounds and a few fixed labels; the only content it
 * reads is the creator's name, to tell one video from the next. Rules as in v1.
 *
 * @param viewerIds views that only exist while the viewer is open.
 * @param sheetIds comments, share and other sheets that open over the viewer.
 * @param creatorIds views that show the creator of the current video.
 * @param tabLabel fixed label of the navigation tab, in any language.
 */
abstract class ShortFormSensor internal constructor(
    private val viewerIds: List<String>,
    private val sheetIds: List<String>,
    private val creatorIds: List<String>,
    private val tabLabel: String
) {

    /** What a scroll event comes from. */
    enum class ScrollSource {
        /** Not the viewer: comments, a share sheet, a small list... */
        OTHER,

        /** Looks like the viewer's pager, by its id or by being a tall one with the viewer in it. */
        LIKELY_PAGER,

        /** The viewer's own pager: any scroll of it changes the video. */
        VIEWER_PAGER
    }

    /** The navigation tab: the area to cover (down to the screen edge) and its icon. */
    data class TabButton(val area: Bounds, val icon: Bounds)

    /** Every id the sensor looks up. Captures ask for them one by one: see `ScreenWriter`. */
    open val lookupIds: List<String> get() = viewerIds + sheetIds + creatorIds

    open fun isViewerVisible(root: ScreenNode): Boolean =
        viewerIds.any { id -> root.findByViewId(id).any { it.isVisible } }

    fun isSheetOpen(root: ScreenNode): Boolean = sheetIds.any { id ->
        root.findByViewId(id).any {
            it.isVisible && it.bounds.height > MIN_SHEET_HEIGHT && it.bounds.width > MIN_SHEET_WIDTH
        }
    }

    /** The creator of the video on screen, or null when the app does not expose it. */
    open fun creator(root: ScreenNode): String? = creatorIds.firstNotNullOfOrNull { id ->
        root.findByViewId(id).filter { it.isVisible }.map { it.trimmedText }
            .firstOrNull { it.length in CREATOR_LENGTH }
    }

    /** Is this tapped element the short-form tab? The caller checks that it is in the nav bar. */
    open fun isTab(viewId: String?, description: String?, text: String?): Boolean =
        isTabId(viewId.orEmpty().lowercase()) ||
            description.orEmpty().trim().equals(tabLabel, ignoreCase = true) ||
            text.orEmpty().trim().equals(tabLabel, ignoreCase = true)

    /**
     * Finds the short-form tab in the bottom navigation.
     *
     * @param isCovered whether Halia already covers an area: its own shield can make the tab
     *   report itself as not visible.
     */
    fun findTab(root: ScreenNode, screen: ScreenSize, isCovered: (Bounds) -> Boolean): TabButton? {
        val validator = TabValidator(screen, isCovered, ::iconCenterY)
        return tabCandidates(root).firstNotNullOfOrNull(validator::validate)
    }

    /**
     * Classifies the source of a scroll event. A list without a known id only counts with the viewer
     * inside: as the viewer closes, the feed or the chat under it says that it scrolled too.
     *
     * @param className the source's class, or the event's when there is no source.
     */
    fun scrollSource(source: ScreenNode?, className: String?, screenHeight: Int): ScrollSource {
        val id = source?.viewId.orEmpty().lowercase()
        if (NOT_VIDEO_IDS.any { it in id }) return ScrollSource.OTHER
        val isTall = source != null && source.bounds.height >= screenHeight * 0.50f
        val isPager = isPagerId(id) ||
            (
                isTall &&
                    PAGER_CLASSES.any { it in className.orEmpty().lowercase() } &&
                    isViewerVisible(source)
                )
        return when {
            !isPager -> ScrollSource.OTHER
            VIEWER_PAGER_IDS.any { it in id } -> ScrollSource.VIEWER_PAGER
            else -> ScrollSource.LIKELY_PAGER
        }
    }

    /** [id] comes in lower case. */
    protected abstract fun isTabId(id: String): Boolean

    /** [id] comes in lower case. */
    protected abstract fun isPagerId(id: String): Boolean

    /** Nodes that could be the tab, best guess first. Lazy: later lookups only run if needed. */
    protected open fun tabCandidates(root: ScreenNode): Sequence<ScreenNode> = sequence {
        yieldAll(
            root.findByText(tabLabel).filter {
                it.trimmedText.equals(tabLabel, ignoreCase = true) ||
                    it.contentDescription.orEmpty().trim().equals(tabLabel, ignoreCase = true)
            }
        )
    }

    /** Vertical centre of the icon in a [tab] without label; [half] is half the icon's side. */
    protected open fun iconCenterY(tab: Bounds, half: Int, density: Float): Int = tab.centerY

    protected companion object {
        /** Anything outside this length is not a name (an empty view, a caption...). */
        val CREATOR_LENGTH = 2..40

        val ScreenNode.trimmedText: String get() = text.orEmpty().trim()

        val ScreenNode.trimmedDescription: String get() = contentDescription.orEmpty().trim()

        private const val MIN_SHEET_HEIGHT = 250
        private const val MIN_SHEET_WIDTH = 200
        private val NOT_VIDEO_IDS = listOf("comment", "share", "direct", "engagement_panel")
        private val PAGER_CLASSES = listOf("viewpager", "recyclerview")
        private val VIEWER_PAGER_IDS = listOf("reel_recycler", "clips_viewer_view_pager")
    }
}
