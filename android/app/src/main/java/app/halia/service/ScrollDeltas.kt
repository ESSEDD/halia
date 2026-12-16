package app.halia.service

import android.os.Build
import android.view.accessibility.AccessibilityEvent

/** How far a scroll moved, or 0 where Android does not say (before API 28). */
internal val AccessibilityEvent.deltaX: Int
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) scrollDeltaX else 0

internal val AccessibilityEvent.deltaY: Int
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) scrollDeltaY else 0
