package app.halia

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.halia.detection.Bounds
import app.halia.detection.ScreenNode

/**
 * Lets the sensors read the live accessibility tree. It wraps nodes instead of copying them:
 * nothing is fetched until a sensor asks, and every lookup is the framework's own.
 */
class AccessibilityScreenNode(val info: AccessibilityNodeInfo) : ScreenNode {
    override val viewId: String? get() = info.viewIdResourceName
    override val className: String? get() = info.className?.toString()
    override val text: String? get() = info.text?.toString()
    override val contentDescription: String? get() = info.contentDescription?.toString()
    override val bounds: Bounds by lazy(LazyThreadSafetyMode.NONE) {
        val rect = Rect().also { info.getBoundsInScreen(it) }
        Bounds(rect.left, rect.top, rect.right, rect.bottom)
    }
    override val isVisible: Boolean get() = info.isVisibleToUser
    override val isClickable: Boolean get() = info.isClickable
    override val isSelected: Boolean get() = info.isSelected
    override val parent: ScreenNode? get() = info.parent?.let(::AccessibilityScreenNode)
    override val children: Sequence<ScreenNode>
        get() = (0 until info.childCount).asSequence()
            .mapNotNull { info.getChild(it) }
            .map(::AccessibilityScreenNode)

    override fun findByViewId(id: String): List<ScreenNode> =
        info.findAccessibilityNodeInfosByViewId(id).map(::AccessibilityScreenNode)

    override fun findByText(text: String): List<ScreenNode> =
        info.findAccessibilityNodeInfosByText(text).map(::AccessibilityScreenNode)
}
