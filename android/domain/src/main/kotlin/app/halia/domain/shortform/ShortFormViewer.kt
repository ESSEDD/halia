package app.halia.domain.shortform

import kotlin.math.abs

/**
 * Tracks a Reels / Shorts viewer opened from a message or a link, and decides when the user
 * moves past the video they were sent. Rules as in v1.
 *
 * The sent video plays; moving to the next one (scrolling the viewer, or a different creator
 * on screen) leaves the viewer. Times come from a monotonic clock in milliseconds.
 *
 * Not thread-safe: the accessibility service calls it from the main thread only.
 */
class ShortFormViewer {

    /** The viewer is on screen and being tracked. */
    var isInViewer: Boolean = false
        private set

    private var enteredMs: Long = 0L

    /** Index reported by the first scroll inside the viewer, or [NO_INDEX]. */
    var initialScrollIndex: Int = NO_INDEX
        private set

    /** Creator of the first video seen, or null until known. */
    var initialCreator: String? = null
        private set

    /** Forget the viewer (left the app, left the viewer, or acted on a block). */
    fun reset() {
        isInViewer = false
        enteredMs = 0L
        initialScrollIndex = NO_INDEX
        initialCreator = null
    }

    /**
     * A scan of the screen.
     *
     * @param readCreator reads the creator shown in the viewer (only called when needed).
     * @return true when another creator's video is on screen: the user moved past the sent one.
     */
    fun onScan(
        viewerVisible: Boolean,
        sheetOpen: Boolean,
        nowMs: Long,
        readCreator: () -> String?
    ): Boolean {
        if (!viewerVisible) {
            // Comments or a share sheet can hide the viewer for a moment: keep tracking it
            if (!sheetOpen) reset()
            return false
        }
        if (!isInViewer) {
            isInViewer = true
            enteredMs = nowMs
            initialScrollIndex = NO_INDEX
            initialCreator = null
            return false
        }
        if (sheetOpen || nowMs - enteredMs <= CREATOR_SETTLE_MS) return false
        val creator = readCreator()
        if (creator.isNullOrBlank()) return false
        if (initialCreator == null) {
            initialCreator = creator
            return false
        }
        return creator != initialCreator
    }

    /**
     * A scroll event arrives.
     *
     * @param viewerVisible checks whether the viewer is on screen (only called when needed).
     * @param fromIndex the event's first visible item index, or a negative value.
     * @return true when the scroll should be judged with [isMoveToNextVideo]; false while the
     *   viewer is not on screen or during its first [SCROLL_GRACE_MS].
     */
    fun onScroll(viewerVisible: () -> Boolean, nowMs: Long, fromIndex: Int): Boolean {
        if (!isInViewer) {
            if (!viewerVisible()) return false
            // Found by a scroll: it has been on screen for a while already, judge right away
            isInViewer = true
            enteredMs = nowMs - FOUND_BY_SCROLL_AGE_MS
        }
        if (nowMs - enteredMs < SCROLL_GRACE_MS) {
            if (initialScrollIndex == NO_INDEX && fromIndex >= 0) initialScrollIndex = fromIndex
            return false
        }
        return true
    }

    /**
     * Does a scroll of the viewer's pager move to another video?
     *
     * @param exactPager the source is the viewer's own pager (any scroll of it counts).
     */
    fun isMoveToNextVideo(
        exactPager: Boolean,
        deltaX: Int,
        deltaY: Int,
        scrollY: Int,
        fromIndex: Int
    ): Boolean {
        if (deltaX != 0 && deltaY == 0) return false // horizontal only
        val indexChanged = initialScrollIndex >= 0 &&
            fromIndex >= 0 &&
            fromIndex != initialScrollIndex
        val verticalScrolled = abs(deltaY) > MIN_VERTICAL_DELTA || scrollY > 0
        return exactPager || verticalScrolled || indexChanged
    }

    /**
     * The viewer's own pager says that it scrolled by nothing. It does so when the video changes,
     * but also when the viewer closes: see if it is still there after [CLOSING_MS].
     */
    fun isUnclear(deltaX: Int, deltaY: Int, fromIndex: Int): Boolean =
        deltaX == 0 && deltaY == 0 && (initialScrollIndex < 0 || fromIndex == initialScrollIndex)

    companion object {
        const val NO_INDEX = -1

        /** The creator is read only after the viewer has been on screen this long. */
        const val CREATOR_SETTLE_MS = 900L

        /** Scrolls in the viewer's first moments are the opening animation, not the user. */
        const val SCROLL_GRACE_MS = 650L

        /** A viewer first noticed by a scroll is treated as this old (past the grace). */
        const val FOUND_BY_SCROLL_AGE_MS = 700L

        /** A viewer that is closing is gone after this long. */
        const val CLOSING_MS = 250L

        /** Vertical deltas up to this many pixels are jitter. */
        const val MIN_VERTICAL_DELTA = 5
    }
}
