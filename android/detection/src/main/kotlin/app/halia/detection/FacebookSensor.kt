package app.halia.detection

/**
 * Facebook: Reels, as a tab and in the viewer.
 *
 * Nothing has an id of its own there, so the tab is told by its class and its label, and the viewer
 * by its shape: a list whose rows are videos from edge to edge. Facebook plays every
 * video it opens on its own in that viewer, Reels or not, and nothing on screen tells them apart.
 */
object FacebookSensor : ShortFormSensor(
    viewerIds = emptyList(),
    sheetIds = emptyList(),
    creatorIds = emptyList(),
    tabLabel = LABEL
) {

    /** The Reels tab when it is the one open. Covered by Halia it can say that it is not visible. */
    fun openTab(root: ScreenNode): ScreenNode? =
        reelsTabs(root).firstOrNull { it.isSelected && it.bounds.height > 0 }

    /** The first tab of the bar that [tab] is in: the home. */
    fun homeTab(tab: ScreenNode): ScreenNode? =
        tab.parent?.children?.filter { it.className == TAB }?.minByOrNull { it.bounds.left }

    /** The main screen of Facebook, with its tabs, even if the bar has slid away. */
    fun hasTabs(root: ScreenNode): Boolean = reelsTabs(root).isNotEmpty()

    /** The viewer that opens over the rest. The Reels tab has the same list: see [openTab]. */
    override fun isViewerVisible(root: ScreenNode): Boolean =
        !hasTabs(root) && root.findFilling(isIt = ::isVideoPager) != null

    /** The list of the viewer, or that of the Reels tab: one video in each row. */
    fun isVideoPager(node: ScreenNode): Boolean = node.className == PAGER &&
        node.children.any { row -> row.isVisible && row.findFilling(isIt = ::isVideo) != null }

    private fun isVideo(node: ScreenNode) = node.className == VIDEO &&
        node.isClickable &&
        node.trimmedDescription in VIDEO_LABELS

    /** Other things are called Reels too, and there [openTab] is enough to notice the tap. */
    override fun isTab(viewId: String?, description: String?, text: String?): Boolean = false

    override fun isTabId(id: String): Boolean = false

    override fun isPagerId(id: String): Boolean = false

    override fun tabCandidates(root: ScreenNode): Sequence<ScreenNode> =
        reelsTabs(root).asSequence()
}

private const val LABEL = "Reels"
private const val TAB = "android.app.ActionBar\$Tab"
private const val PAGER = "androidx.recyclerview.widget.RecyclerView"
private const val VIDEO = "android.widget.FrameLayout"

/** How Facebook names the video to a screen reader: in Spain, and in America and English. */
private val VIDEO_LABELS = listOf("Vídeo", "Video")
private const val MAX_DEPTH = 8

/** Goes down only through what takes up the whole of its parent, which is a short way. */
private fun ScreenNode.findFilling(
    depth: Int = MAX_DEPTH,
    isIt: (ScreenNode) -> Boolean
): ScreenNode? = when {
    isIt(this) -> this

    depth == 0 -> null

    else -> children.filter { it.isVisible && it.fills(this) }
        .firstNotNullOfOrNull { it.findFilling(depth - 1, isIt) }
}

private fun ScreenNode.fills(other: ScreenNode) = bounds.width == other.bounds.width &&
    bounds.height >= other.bounds.height * 0.8f

/** As the bar slides away its tabs stay, without height. Some labels go on: "Reels, 2 new". */
private fun reelsTabs(root: ScreenNode) = root.findByText(LABEL).filter {
    it.className == TAB && it.contentDescription?.substringBefore(',')?.trim() == LABEL
}
