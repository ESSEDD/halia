package app.halia.domain.story

import kotlin.math.abs

/** What is worth telling about a week: what changed and when the time goes. */
object WeekStory {

    sealed interface Change {
        val app: String

        data class AlmostDoubled(override val app: String) : Change

        data class Doubled(override val app: String) : Change

        data class Up(override val app: String, val percent: Int) : Change

        data class Down(override val app: String, val percent: Int) : Change
    }

    /** A change smaller than this, in minutes in the week or in percent, says nothing. */
    private const val LEAST_MINUTES = 30
    private const val LEAST_PERCENT = 10

    /** The app that grew the most and the one that fell the most, in minutes. Either can lack. */
    fun changes(before: Map<String, Int>, now: Map<String, Int>): List<Change> {
        val apps = (before.keys + now.keys).associateWith {
            now.getOrDefault(it, 0) - before.getOrDefault(it, 0)
        }.filter { (app, change) ->
            val percent = percent(change, before.getOrDefault(app, 0))
            abs(change) >= LEAST_MINUTES && percent != null && abs(percent) >= LEAST_PERCENT
        }
        val up = apps.filterValues { it > 0 }.maxByOrNull { it.value }?.key
        val down = apps.filterValues { it < 0 }.minByOrNull { it.value }?.key
        return listOfNotNull(up, down).map { change(it, before.getValue(it), now[it] ?: 0) }
    }

    private fun change(app: String, before: Int, now: Int): Change {
        val percent = percent(now - before, before) ?: 0
        return when {
            percent < 0 -> Change.Down(app, -percent)
            percent in 80..99 -> Change.AlmostDoubled(app)
            percent in 100..125 -> Change.Doubled(app)
            else -> Change.Up(app, percent)
        }
    }

    private fun percent(change: Int, before: Int): Int? =
        if (before == 0) null else Math.round(change * 100f / before)

    const val PEAK_HOURS = 3

    /**
     * The hour at which the three hours with the most use start, if they hold at least an hour and
     * a quarter of the time. They do not cross midnight.
     *
     * @param secondsByHour for each clock hour, 0 to 23.
     */
    fun peakStart(secondsByHour: List<Int>): Int? {
        fun at(start: Int) = secondsByHour.subList(start, start + PEAK_HOURS).sum()
        val start = (0..secondsByHour.size - PEAK_HOURS).maxBy(::at)
        val seconds = at(start)
        return start.takeIf { seconds >= 3_600 && seconds * 4 >= secondsByHour.sum() }
    }
}
