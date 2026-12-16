package app.halia.domain.story

import app.halia.domain.story.Equivalence.Measure
import app.halia.domain.story.Equivalence.Precision
import app.halia.domain.story.WeekStory.Change
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoryTest {

    private fun felt(minutes: Int) = Equivalence.of(minutes)?.let {
        Triple(it.measure, it.halves, it.precision)
    }

    @Test
    fun `time is compared with an episode, a film or a working day`() {
        assertNull(felt(19))
        assertEquals(Triple(Measure.EPISODE, 1, Precision.ALMOST), felt(20))
        assertEquals(Triple(Measure.EPISODE, 2, Precision.ABOUT), felt(50))
        assertEquals(Triple(Measure.EPISODE, 3, Precision.ABOUT), felt(74))
        assertEquals(Triple(Measure.EPISODE, 4, Precision.ABOUT), felt(100))
        assertEquals(Triple(Measure.FILM, 2, Precision.ALMOST), felt(101))
        assertEquals(Triple(Measure.FILM, 2, Precision.MORE_THAN), felt(130))
        assertEquals(Triple(Measure.WORKDAY, 1, Precision.ABOUT), felt(240))
        assertEquals(Triple(Measure.WORKDAY, 3, Precision.MORE_THAN), felt(765))
    }

    @Test
    fun `the minutes of the apps add up to the total`() {
        // Each one rounds up to 2, but together they are 4 and a half: 5
        val minutes = ShareOut.minutes(mapOf("a" to 90, "b" to 91, "c" to 92))
        assertEquals(mapOf("a" to 1, "b" to 2, "c" to 2), minutes)
        assertEquals(emptyMap<String, Int>(), ShareOut.minutes(emptyMap()))
        assertEquals(mapOf("a" to 1, "b" to 1), ShareOut.minutes(mapOf("a" to 80, "b" to 50)))
    }

    @Test
    fun `the half hours add up too, and can leave out an app`() {
        val halves = ShareOut.halfHours(mapOf("a" to 40, "b" to 44, "c" to 6))
        assertEquals(mapOf("a" to 1, "b" to 2, "c" to 0), halves)
    }

    @Test
    fun `the week tells the largest rise and the largest fall`() {
        val before = mapOf("a" to 100, "b" to 200, "c" to 300, "d" to 10)
        val now = mapOf("a" to 190, "b" to 240, "c" to 240, "d" to 5)
        assertEquals(
            listOf(Change.AlmostDoubled("a"), Change.Down("c", 20)),
            WeekStory.changes(before, now)
        )
    }

    @Test
    fun `small changes and new apps say nothing`() {
        assertEquals(
            emptyList<Change>(),
            WeekStory.changes(mapOf("a" to 400, "b" to 20), mapOf("a" to 435, "b" to 45, "c" to 90))
        )
    }

    @Test
    fun `how a rise is told`() {
        fun rise(to: Int) = WeekStory.changes(mapOf("a" to 100), mapOf("a" to to)).single()
        assertEquals(Change.Up("a", 79), rise(179))
        assertEquals(Change.AlmostDoubled("a"), rise(180))
        assertEquals(Change.Doubled("a"), rise(200))
        assertEquals(Change.Up("a", 130), rise(230))
        assertEquals(
            listOf(Change.Down("a", 100)),
            WeekStory.changes(mapOf("a" to 100), emptyMap())
        )
    }

    @Test
    fun `the three hours with the most use, when they stand out`() {
        fun hours(vararg used: Pair<Int, Int>) = List(24) { used.toMap()[it] ?: 0 }
        assertEquals(14, WeekStory.peakStart(hours(9 to 600, 14 to 1_800, 16 to 1_800)))
        assertEquals(21, WeekStory.peakStart(hours(23 to 7_200)))
        assertNull(WeekStory.peakStart(hours(14 to 3_599)))
        assertNull(WeekStory.peakStart(List(24) { 1_800 }))
    }
}
