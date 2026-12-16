package app.halia.domain.usage

/**
 * The daily goals, in minutes. Each app has its own or none, and the general one is the sum of
 * them: time in an app without a goal never counts towards it.
 */
object Goals {

    const val STEP = 5

    /** Steps of five minutes, from five minutes to four hours. */
    val MINUTES = STEP..240 step STEP

    /** For an app whose use is not known yet. */
    const val USUAL = 30

    /** No goal shorter than this is proposed. */
    private const val LEAST_PROPOSED = 10

    /** A bit less than now: a quarter off the [average] minutes a day. */
    fun proposal(average: Int): Int =
        toStep(average * 3 / 4f).coerceIn(LEAST_PROPOSED, MINUTES.last)

    /** For several apps whose use is not known: [USUAL] between all of them. */
    fun proposalAmong(apps: Int): Int =
        toStep(USUAL / apps.coerceAtLeast(1).toFloat()).coerceAtLeast(LEAST_PROPOSED)

    /**
     * Shares a [total] out in steps, according to the [use] of each app, so that it adds up. Apps
     * with too little for a step get nothing.
     */
    fun share(total: Int, use: Map<String, Int>): Map<String, Int> {
        val steps = (toStep(total.toFloat()) / STEP).coerceAtLeast(1)
        val all = use.values.sumOf { it.toLong() }
        if (all == 0L) return emptyMap()
        val whole = use.mapValues { (_, amount) -> (steps * amount.toLong() / all).toInt() }
        val rest = use.entries.sortedByDescending { (_, amount) -> steps * amount.toLong() % all }
            .take(steps - whole.values.sum())
            .map { it.key }
        return whole.mapValues { (app, count) -> (count + if (app in rest) 1 else 0) * STEP }
            .filterValues { it > 0 }
    }

    private fun toStep(minutes: Float) = Math.round(minutes / STEP) * STEP

    /** The minutes over the goal when there are that many, or 0. */
    fun over(usedMinutes: Int, goalMinutes: Int?): Int =
        if (goalMinutes == null) 0 else (usedMinutes - goalMinutes).coerceAtLeast(0)

    /** Whether the goal was reached with the last [added] seconds. */
    fun isReachedNow(usedSeconds: Int, added: Int, goalMinutes: Int): Boolean {
        val goal = goalMinutes * 60
        return usedSeconds >= goal && usedSeconds - added < goal
    }
}
