package app.halia.domain.story

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * An amount of time as something people can feel: "an episode and a half of a series".
 *
 * @property halves how many of [measure], in halves: 3 is one and a half.
 */
data class Equivalence(val measure: Measure, val halves: Int, val precision: Precision) {

    enum class Measure(val minutes: Int) { EPISODE(50), FILM(120), WORKDAY(480) }

    enum class Precision { ALMOST, ABOUT, MORE_THAN }

    companion object {
        /** Less than this is not compared with anything. */
        private const val SHORTEST = 20

        /** Further than this from a round number, it says "almost" or "more than". */
        private const val CLOSE = 0.05

        fun of(minutes: Int): Equivalence? {
            val measure = when {
                minutes < SHORTEST -> return null
                minutes <= 100 -> Measure.EPISODE
                minutes < 240 -> Measure.FILM
                else -> Measure.WORKDAY
            }
            val halves = (minutes * 2.0 / measure.minutes).roundToInt().coerceAtLeast(1)
            val off = minutes * 2.0 / measure.minutes / halves - 1
            val precision = when {
                abs(off) <= CLOSE -> Precision.ABOUT
                off < 0 -> Precision.ALMOST
                else -> Precision.MORE_THAN
            }
            return Equivalence(measure, halves, precision)
        }
    }
}
