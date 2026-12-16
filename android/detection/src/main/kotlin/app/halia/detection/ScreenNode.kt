package app.halia.detection

/**
 * One element of another app's screen, as the sensors see it.
 *
 * The service implements it over the live accessibility tree; tests build it from JSON.
 * Nodes are views on demand, not a copy of the tree: [parent], [children], [findByViewId] and
 * [findByText] can cost a call into the other app, so sensors look ids up instead of walking,
 * and bound the few walks they need. The other properties are already in memory.
 */
interface ScreenNode {
    /** Full resource name, e.g. `com.instagram.android:id/clips_tab`. */
    val viewId: String?
    val className: String?
    val text: String?
    val contentDescription: String?

    /** Position on screen, in pixels. */
    val bounds: Bounds
    val isVisible: Boolean
    val isClickable: Boolean

    /** The tab that is open, among others. */
    val isSelected: Boolean
    val parent: ScreenNode?

    /** Direct children, fetched one by one as the sequence is consumed. */
    val children: Sequence<ScreenNode>

    /** Nodes of this subtree whose [viewId] is exactly [id]. */
    fun findByViewId(id: String): List<ScreenNode>

    /** Nodes of this subtree whose text or description contains [text], ignoring case. */
    fun findByText(text: String): List<ScreenNode>
}

/** The first visible node with this [id]. */
internal fun ScreenNode.firstVisible(id: String): ScreenNode? =
    findByViewId(id).firstOrNull { it.isVisible }
