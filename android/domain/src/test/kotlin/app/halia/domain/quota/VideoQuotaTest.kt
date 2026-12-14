package app.halia.domain.quota

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoQuotaTest {

    @Test
    fun `no base quota means no quota, even with an extra round granted`() {
        assertEquals(0, VideoQuota.effective(baseQuota = 0, extraQuota = 0))
        assertEquals(0, VideoQuota.effective(baseQuota = 0, extraQuota = 5))
        assertEquals(0, VideoQuota.effective(baseQuota = -3, extraQuota = 5))
    }

    @Test
    fun `base quota applies when no extra round is granted`() {
        assertEquals(10, VideoQuota.effective(baseQuota = 10, extraQuota = 0))
        assertEquals(10, VideoQuota.effective(baseQuota = 10, extraQuota = -1))
    }

    @Test
    fun `an extra round replaces the base quota, it does not add to it`() {
        assertEquals(3, VideoQuota.effective(baseQuota = 10, extraQuota = 3))
        assertEquals(5, VideoQuota.effective(baseQuota = 10, extraQuota = 5))
        assertEquals(20, VideoQuota.effective(baseQuota = 10, extraQuota = 20))
    }

    @Test
    fun `the quota only applies while the pause is enabled`() {
        assertEquals(10, VideoQuota.forSession(pauseEnabled = true, effectiveQuota = 10))
        assertEquals(0, VideoQuota.forSession(pauseEnabled = false, effectiveQuota = 10))
    }

    @Test
    fun `the feed is watched in strict mode or with a positive quota`() {
        assertTrue(VideoQuota.isWatching(strictMode = true, quota = 0))
        assertTrue(VideoQuota.isWatching(strictMode = false, quota = 1))
        assertTrue(VideoQuota.isWatching(strictMode = true, quota = 10))
        assertFalse(VideoQuota.isWatching(strictMode = false, quota = 0))
        assertFalse(VideoQuota.isWatching(strictMode = false, quota = -1))
    }

    @Test
    fun `video feeds offer 3 or 5 more, then only 3, then nothing`() {
        assertEquals(listOf(3, 5), VideoQuota.extraRoundOptions(roundsTaken = 0, textFeed = false))
        assertEquals(listOf(3), VideoQuota.extraRoundOptions(roundsTaken = 1, textFeed = false))
        assertEquals(
            emptyList<Int>(),
            VideoQuota.extraRoundOptions(roundsTaken = 2, textFeed = false)
        )
        assertEquals(
            emptyList<Int>(),
            VideoQuota.extraRoundOptions(roundsTaken = 7, textFeed = false)
        )
    }

    @Test
    fun `text feeds offer 5 or 10 more screens, then only 5, then nothing`() {
        assertEquals(listOf(5, 10), VideoQuota.extraRoundOptions(roundsTaken = 0, textFeed = true))
        assertEquals(listOf(5), VideoQuota.extraRoundOptions(roundsTaken = 1, textFeed = true))
        assertEquals(
            emptyList<Int>(),
            VideoQuota.extraRoundOptions(roundsTaken = 2, textFeed = true)
        )
    }

    @Test
    fun `a negative round count offers no extra round`() {
        // v1 stores the count as a plain Int and matches only 0 and 1 explicitly.
        assertEquals(
            emptyList<Int>(),
            VideoQuota.extraRoundOptions(roundsTaken = -1, textFeed = false)
        )
    }

    @Test
    fun `round sizes`() {
        assertEquals(3, VideoQuota.smallRound(textFeed = false))
        assertEquals(5, VideoQuota.bigRound(textFeed = false))
        assertEquals(5, VideoQuota.smallRound(textFeed = true))
        assertEquals(10, VideoQuota.bigRound(textFeed = true))
    }
}
