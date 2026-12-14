package app.halia.domain.quota

import app.halia.domain.quota.FeedVideoCounter.Outcome
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedVideoCounterTest {

    private val counter = FeedVideoCounter()

    /** Scrolls the feed pager to [page] (a full-height pager on a 2400 px screen). */
    private fun scrollTo(
        page: Int,
        deltaY: Int = 1,
        quota: Int = 10,
        strict: Boolean = false,
        offset: Int = 0
    ): Outcome = counter.onPagerScrolled(
        strictMode = strict,
        quota = quota,
        scrollY = page * PAGE + offset,
        deltaY = deltaY,
        pageHeight = PAGE,
        screenHeight = SCREEN
    )

    @Test
    fun `the first forward swipe counts one video`() {
        // The baseline is set one page behind the first forward swipe, then advanced
        assertEquals(Outcome.None, scrollTo(1))
        assertEquals(1, counter.maxPage)
        assertEquals(1, counter.videosThisSession)
    }

    @Test
    fun `the first event without a forward delta only sets the baseline`() {
        scrollTo(3, deltaY = 0)
        assertEquals(3, counter.maxPage)
        assertEquals(0, counter.videosThisSession)

        val backwards = FeedVideoCounter()
        backwards.onPagerScrolled(false, 10, 3 * PAGE, -5, PAGE, SCREEN)
        assertEquals(3, backwards.maxPage)
        assertEquals(0, backwards.videosThisSession)
    }

    @Test
    fun `only new, never-seen pages count`() {
        scrollTo(1)
        scrollTo(2)
        scrollTo(1, deltaY = -1)
        scrollTo(2)
        scrollTo(3)
        assertEquals(3, counter.videosThisSession)
        assertEquals(3, counter.maxPage)
    }

    @Test
    fun `a coalesced jump of several pages counts every page`() {
        scrollTo(1)
        scrollTo(4)
        assertEquals(4, counter.videosThisSession)
    }

    @Test
    fun `the page is rounded to the nearest one`() {
        scrollTo(1)
        // Just under half a page past page 1: still page 1
        scrollTo(1, offset = PAGE / 2 - 1)
        assertEquals(1, counter.videosThisSession)
        // Half a page past page 1: page 2
        scrollTo(1, offset = PAGE / 2)
        assertEquals(2, counter.videosThisSession)
    }

    @Test
    fun `back at the top after page 2 is a refresh and sets a new baseline`() {
        scrollTo(1)
        scrollTo(2)
        assertEquals(Outcome.None, scrollTo(0, deltaY = -1))
        assertEquals(0, counter.maxPage)
        scrollTo(1)
        assertEquals(3, counter.videosThisSession)
    }

    @Test
    fun `back at the top after only page 1 is not a refresh (v1 quirk)`() {
        scrollTo(1)
        scrollTo(0, deltaY = -1)
        assertEquals(1, counter.maxPage)
        // Page 1 was already seen, so the first video after the refresh is not counted
        scrollTo(1)
        assertEquals(1, counter.videosThisSession)
        scrollTo(2)
        assertEquals(2, counter.videosThisSession)
    }

    @Test
    fun `the horizontal tab pager is ignored`() {
        // No vertical delta and no vertical offset: Following / For you tabs
        assertEquals(Outcome.None, scrollTo(0, deltaY = 0))
        assertEquals(FeedVideoCounter.UNKNOWN, counter.maxPage)
    }

    @Test
    fun `a pager smaller than half the screen is ignored`() {
        val small = SCREEN / 2 - 1
        counter.onPagerScrolled(false, 10, 5 * small, 1, small, SCREEN)
        assertEquals(FeedVideoCounter.UNKNOWN, counter.maxPage)

        val half = SCREEN / 2
        counter.onPagerScrolled(false, 10, 2 * half, 1, half, SCREEN)
        assertEquals(2, counter.maxPage)
        assertEquals(1, counter.videosThisSession)
    }

    @Test
    fun `the quota is reached at exactly the quota`() {
        for (page in 1..9) assertEquals(Outcome.None, scrollTo(page, quota = 10))
        assertEquals(Outcome.QuotaReached(10), scrollTo(10, quota = 10))
    }

    @Test
    fun `a jump past the quota reports every video seen`() {
        for (page in 1..8) scrollTo(page)
        assertEquals(Outcome.QuotaReached(11), scrollTo(11))
    }

    @Test
    fun `counting goes on until the stop is acted on`() {
        for (page in 1..10) scrollTo(page, quota = 10)
        assertEquals(Outcome.QuotaReached(11), scrollTo(11, quota = 10))
        counter.onQuotaStop()
        assertEquals(0, counter.videosThisSession)
        assertEquals(FeedVideoCounter.UNKNOWN, counter.maxPage)
    }

    @Test
    fun `strict mode blocks on every new video and counts nothing`() {
        assertEquals(Outcome.BlockFeed, scrollTo(1, strict = true, quota = 0))
        assertEquals(0, counter.videosThisSession)
        assertEquals(1, counter.maxPage)
    }

    @Test
    fun `strict mode wins over the quota`() {
        for (page in 1..9) scrollTo(page)
        assertEquals(Outcome.BlockFeed, scrollTo(10, strict = true, quota = 10))
        assertEquals(9, counter.videosThisSession)
    }

    @Test
    fun `a block skipped by the cooldown keeps the page as seen`() {
        assertEquals(Outcome.BlockFeed, scrollTo(1, strict = true))
        // The service did not act (cooldown), so the same page does not block again
        assertEquals(Outcome.None, scrollTo(1, strict = true))
        counter.onFeedBlocked()
        assertEquals(FeedVideoCounter.UNKNOWN, counter.maxPage)
        assertEquals(Outcome.BlockFeed, scrollTo(1, strict = true))
    }

    @Test
    fun `nothing is tracked when neither strict mode nor a quota applies`() {
        assertEquals(Outcome.None, scrollTo(3, quota = 0))
        assertEquals(FeedVideoCounter.UNKNOWN, counter.maxPage)
        assertEquals(0, counter.videosThisSession)
    }

    @Test
    fun `entering the app forgets the pages and keeps the count only within an active session`() {
        scrollTo(1)
        scrollTo(2)
        counter.onAppEntered(sessionActive = true)
        assertEquals(FeedVideoCounter.UNKNOWN, counter.maxPage)
        assertEquals(2, counter.videosThisSession)

        counter.onAppEntered(sessionActive = false)
        assertEquals(0, counter.videosThisSession)
    }

    @Test
    fun `a granted session restarts the count but not the pages`() {
        scrollTo(1)
        scrollTo(2)
        counter.onSessionGranted()
        assertEquals(0, counter.videosThisSession)
        assertEquals(2, counter.maxPage)
    }

    @Test
    fun `an extra round of 3 stops after 3 more videos`() {
        for (page in 1..10) scrollTo(page)
        counter.onQuotaStop()
        counter.onSessionGranted()
        assertEquals(Outcome.None, scrollTo(11, quota = 3))
        assertEquals(Outcome.None, scrollTo(12, quota = 3))
        assertEquals(Outcome.QuotaReached(3), scrollTo(13, quota = 3))
    }

    private companion object {
        const val SCREEN = 2400
        const val PAGE = 2000
    }
}
