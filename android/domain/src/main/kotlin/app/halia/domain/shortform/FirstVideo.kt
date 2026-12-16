package app.halia.domain.shortform

/**
 * The video a viewer opens with, for viewers that number their videos: each scroll tells which are
 * on screen. A swipe that goes back to the first one is not a move, however long it was.
 */
class FirstVideo {

    private var index = IN_VIEWER

    /**
     * The next video to open is the first one of a viewer. Its number is known beforehand, since a
     * quick swipe can tell only where it ends.
     */
    fun openViewer() {
        index = IN_VIEWER
    }

    /** It will be whichever is on screen with the next scroll. */
    fun reset() {
        index = UNKNOWN
    }

    /**
     * The viewer says that it scrolled, or that it has just opened.
     *
     * @param from the first one on screen, even in part, and [to] the last. Negative if not said.
     * @param deltaY how far it moved, or 0 if not said.
     * @return true when the first video is not on screen any more.
     */
    fun isGone(from: Int, to: Int, deltaY: Int): Boolean {
        if (from < 0 || to < from) return false
        if (index == UNKNOWN) index = first(from, to, deltaY)
        return index != UNKNOWN && index !in from..to
    }

    /** There is a header of one pixel over the first video, that counts as one more. */
    private fun first(from: Int, to: Int, deltaY: Int) = when {
        from == to || from == 0 -> to
        deltaY > 0 -> from
        else -> UNKNOWN
    }

    private companion object {
        const val UNKNOWN = -1
        const val IN_VIEWER = 1
    }
}
