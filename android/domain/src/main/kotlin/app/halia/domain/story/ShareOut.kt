package app.halia.domain.story

import app.halia.domain.usage.DailyUsage

/** Rounding that adds up. */
object ShareOut {

    /**
     * The seconds of each app in whole minutes that add up to the rounded total. Rounding each on
     * its own can leave the sum one or two minutes off, and figures side by side have to add up.
     */
    fun minutes(seconds: Map<String, Int>): Map<String, Int> =
        wholes(seconds, unit = 60, total = DailyUsage.roundedMinutes(seconds.values.sum()))

    /** The minutes of each app in half hours, that add up to the half hours of the total. */
    fun halfHours(minutes: Map<String, Int>): Map<String, Int> =
        wholes(minutes, unit = 30, total = (minutes.values.sum() + 15) / 30)

    /** Everyone gets their whole units; those left over go to the largest remainders. */
    private fun wholes(amounts: Map<String, Int>, unit: Int, total: Int): Map<String, Int> {
        val left = total - amounts.values.sumOf { it / unit }
        val rounded = amounts.entries.sortedByDescending { it.value % unit }
            .take(left.coerceAtLeast(0)).map { it.key }.toSet()
        return amounts.mapValues { (app, amount) -> amount / unit + if (app in rounded) 1 else 0 }
    }
}
