package app.halia.detection

import app.halia.detection.ShortFormSensor.TabButton
import app.halia.domain.shortform.ShortFormRules

/**
 * Checks that an element really is a tab of the bottom navigation, and measures it.
 *
 * @param isCovered see [ShortFormSensor.findTab].
 * @param unlabelledIconCenterY see [ShortFormSensor.iconCenterY].
 */
internal class TabValidator(
    private val screen: ScreenSize,
    private val isCovered: (Bounds) -> Boolean,
    private val unlabelledIconCenterY: (tab: Bounds, half: Int, density: Float) -> Int
) {

    private val navTop = ShortFormRules.bottomNavTop(screen.height)
    private val maxWidth = (screen.width * 0.36f).toInt()

    /** The tab [node] belongs to, or null when it does not look like one. */
    fun validate(node: ScreenNode): TabButton? {
        val tab = clickableContainer(node)
        val bounds = tab.bounds
        val looksLikeTab = bounds.top >= navTop &&
            bounds.width in MIN_TAB_SIDE..maxWidth &&
            bounds.height in MIN_TAB_SIDE..(screen.height / 5)
        val isOnScreen = bounds.left >= 0 && bounds.right <= screen.width + 10
        if (!looksLikeTab || !isOnScreen) return null

        // Top edge flush with the tab; sealed at the bottom all the way to the screen edge
        val area = Bounds(
            (bounds.left - 4).coerceAtLeast(0),
            bounds.top,
            (bounds.right + 4).coerceAtMost(screen.width),
            screen.height
        )
        if (!node.isVisible && !tab.isVisible && !isCovered(area)) return null
        return TabButton(area, findIcon(tab))
    }

    /** The label may sit inside the actual button: use the button when it is also tab-sized. */
    private fun clickableContainer(node: ScreenNode): ScreenNode {
        if (node.isClickable) return node
        val parent = node.parent ?: return node
        val isTab = parent.isClickable &&
            parent.bounds.top >= navTop &&
            parent.bounds.width <= maxWidth
        return if (isTab) parent else node
    }

    /**
     * Finds the icon inside a tab: the first small, roughly square descendant (max depth 3).
     * Bounded and cheap: only walks the few children of one nav button.
     */
    private fun findIcon(tab: ScreenNode): Bounds {
        val minSide = (12 * screen.density).toInt()
        val sides = minSide..(40 * screen.density).toInt()
        fun isIcon(b: Bounds) = b.width in sides &&
            b.height in sides &&
            kotlin.math.abs(b.width - b.height) <= minSide &&
            b in tab.bounds

        fun search(node: ScreenNode, depth: Int): Bounds? {
            if (depth > 3) return null
            return node.children.firstNotNullOfOrNull { child ->
                child.bounds.takeIf(::isIcon) ?: search(child, depth + 1)
            }
        }
        return search(tab, 1) ?: guessIcon(tab)
    }

    /**
     * The icon is "not important for accessibility" in some apps, so it isn't exposed (we
     * deliberately don't request flagIncludeNotImportantViews: battery + privacy). Fall back to
     * each app's measured layout: a 24dp icon.
     */
    private fun guessIcon(tab: ScreenNode): Bounds {
        val bounds = tab.bounds
        val half = (12 * screen.density).toInt()
        val labelTop = tab.children.firstOrNull { !it.text.isNullOrBlank() }?.bounds?.top
        val centerY = if (labelTop != null && labelTop - half * 2 > bounds.top) {
            // Labelled tab: the icon sits right above its text
            labelTop - (2 * screen.density).toInt() - half
        } else {
            unlabelledIconCenterY(bounds, half, screen.density)
        }
        return Bounds(
            bounds.centerX - half,
            centerY - half,
            bounds.centerX + half,
            centerY + half
        )
    }

    private companion object {
        const val MIN_TAB_SIDE = 24
    }
}
