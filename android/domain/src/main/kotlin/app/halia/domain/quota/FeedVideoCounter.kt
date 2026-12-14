package app.halia.domain.quota

/**
 * Counts the new videos seen in TikTok's vertical feed and decides when to act. Rules as in v1.
 *
 * The feed pager reports its vertical scroll offset in whole pages (one page = one video). Only
 * new, never-seen positions count; going back up or refreshing the feed does not.
 *
 * Not thread-safe: the accessibility service calls it from the main thread only.
 */
class FeedVideoCounter {

    /** Highest page seen in the current visit, or [UNKNOWN] before the first scroll. */
    var maxPage: Int = UNKNOWN
        private set

    /** New videos counted in the current session. */
    var videosThisSession: Int = 0
        private set

    /** What the service has to do after a scroll of the feed pager. */
    sealed interface Outcome {
        /** Nothing to do. */
        data object None : Outcome

        /** Strict mode and the user moved to a new video: leave the feed. */
        data object BlockFeed : Outcome

        /** The session quota is spent after [videos] new videos. */
        data class QuotaReached(val videos: Int) : Outcome
    }

    /**
     * Handles a scroll of the feed pager.
     *
     * @param strictMode the feed is blocked outright.
     * @param quota videos allowed in this session (0 = no quota), see [VideoQuota.forSession].
     * @param scrollY the pager's vertical scroll offset, in pixels.
     * @param deltaY the scroll delta of this event (0 when the platform does not report it).
     * @param pageHeight height of the pager on screen, in pixels.
     * @param screenHeight height of the screen, in pixels.
     */
    fun onPagerScrolled(
        strictMode: Boolean,
        quota: Int,
        scrollY: Int,
        deltaY: Int,
        pageHeight: Int,
        screenHeight: Int
    ): Outcome {
        if (!VideoQuota.isWatching(strictMode, quota)) return Outcome.None
        val advanced = advance(scrollY, deltaY, pageHeight, screenHeight)
        if (advanced <= 0) return Outcome.None
        if (strictMode) return Outcome.BlockFeed
        videosThisSession += advanced
        if (videosThisSession < quota) return Outcome.None
        return Outcome.QuotaReached(videosThisSession)
    }

    /** The user opened the app (coming from another one). */
    fun onAppEntered(sessionActive: Boolean) {
        maxPage = UNKNOWN
        if (!sessionActive) videosThisSession = 0
    }

    /** A new session (regular or extra round) was granted. */
    fun onSessionGranted() {
        videosThisSession = 0
    }

    /** Strict mode actually took the user out of the feed. */
    fun onFeedBlocked() {
        maxPage = UNKNOWN
    }

    /** The quota stop was acted on (the pause is shown). */
    fun onQuotaStop() {
        videosThisSession = 0
        maxPage = UNKNOWN
    }

    /** Pages advanced past [maxPage] by this scroll (0 = nothing new). */
    private fun advance(scrollY: Int, deltaY: Int, pageHeight: Int, screenHeight: Int): Int {
        if (deltaY == 0 && scrollY <= 0) return 0 // horizontal tab pager (Following / For you)
        if (pageHeight < screenHeight / 2) return 0
        val page = (scrollY + pageHeight / 2) / pageHeight

        if (page == 0 && maxPage > 1) {
            maxPage = 0 // feed refreshed: new baseline
            return 0
        }
        if (maxPage < 0) {
            // Scroll events are coalesced, so the first one we see already reflects a swipe:
            // a forward delta means the user just moved to a new video.
            maxPage = if (deltaY > 0) page - 1 else page
        }
        if (page <= maxPage) return 0
        val advanced = page - maxPage
        maxPage = page
        return advanced
    }

    companion object {
        /** No page seen yet in this visit. */
        const val UNKNOWN = -1
    }
}
