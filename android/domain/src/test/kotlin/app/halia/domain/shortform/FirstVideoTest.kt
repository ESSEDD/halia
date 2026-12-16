package app.halia.domain.shortform

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The figures are those of the events that Facebook 590 sent. */
class FirstVideoTest {

    private val first = FirstVideo()

    private fun assertStays(vararg scrolls: Triple<Int, Int, Int>) = scrolls.forEach {
        assertFalse("$it", first.isGone(it.first, it.second, it.third))
    }

    @Test
    fun `opening the viewer is not a move`() = assertStays(Triple(-1, -1, 0), Triple(0, 1, 0))

    @Test
    fun `a swipe that goes back to the first video is not a move`() {
        assertStays(Triple(0, 1, 0), Triple(1, 2, 676), Triple(1, 2, -378), Triple(1, 2, -254))
        assertStays(Triple(1, 2, -41), Triple(1, 1, -2))
    }

    @Test
    fun `the first video has gone once only another one is on screen`() {
        assertStays(Triple(0, 1, 0), Triple(1, 2, 625), Triple(1, 2, 844))
        assertTrue(first.isGone(2, 2, 560))
        assertTrue("until it is left", first.isGone(2, 3, 100))
    }

    @Test
    fun `going to the one before is a move too`() {
        first.reset()
        assertStays(Triple(4, 4, 0), Triple(3, 4, -500))
        assertTrue(first.isGone(3, 3, -1_600))
    }

    @Test
    fun `when the opening was missed, a swipe tells which was the first`() {
        assertStays(Triple(1, 2, 625))
        assertTrue(first.isGone(2, 2, 1_400))
    }

    @Test
    fun `half of a swipe back does not tell, and nothing is said`() {
        assertStays(Triple(1, 2, -378), Triple(1, 2, 0), Triple(1, 1, -2))
        assertTrue(first.isGone(2, 2, 0))
    }

    @Test
    fun `a quick swipe tells only where it ends`() = assertTrue(first.isGone(2, 2, 3))

    @Test
    fun `another viewer has another first video`() {
        assertStays(Triple(0, 1, 0))
        first.reset()
        assertStays(Triple(5, 5, 0), Triple(5, 6, 0))
        assertTrue(first.isGone(6, 6, 0))
    }
}
