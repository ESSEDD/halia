package app.halia.capture

import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * The last events of the app in front: what it says when a video changes, which a capture cannot
 * show. Kinds, names of classes and resources, places and distances; never a text.
 */
class EventTrace(private val sanitizer: ScreenSanitizer = ScreenSanitizer()) {

    private val lines = ArrayDeque<String>()
    private var app = ""

    fun add(event: AccessibilityEvent) {
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg != app) lines.clear()
        app = pkg
        if (lines.size == MAX) lines.removeFirst()
        lines += line(event)
    }

    fun write(): String = lines.joinToString("\n", postfix = "\n")

    private fun line(event: AccessibilityEvent): String {
        val source = event.source
        val place = Rect().also { source?.getBoundsInScreen(it) }
        return listOfNotNull(
            event.eventTime,
            AccessibilityEvent.eventTypeToString(event.eventType),
            sanitizer.className(event.className?.toString()),
            sanitizer.viewId(source?.viewIdResourceName),
            "source=${if (source == null) "none" else place.toShortString()}",
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                null
            } else {
                "delta=${event.scrollDeltaX},${event.scrollDeltaY}"
            },
            "scroll=${event.scrollX},${event.scrollY}",
            "index=${event.fromIndex},${event.toIndex},${event.itemCount}",
            "changes=${event.contentChangeTypes}"
        ).joinToString(" ")
    }

    private companion object {
        const val MAX = 150
    }
}
