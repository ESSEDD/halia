package app.halia.domain.pause

/**
 * Counts how often an app was opened recently, to make the pause longer on repeated opens.
 * Rules as in v1.
 *
 * v1 stores the history per app as comma-separated wall-clock timestamps (ms).
 */
object RepeatOpens {

    /** Opens older than this no longer count. */
    const val WINDOW_MS = 10 * 60_000L

    /** At most this many timestamps are kept. */
    const val MAX_KEPT = 20

    /** Result of [register]: the history to store and the opens in the window, this one included. */
    data class Registered(val history: List<Long>, val count: Int)

    /** Registers an open at [nowMs] against the stored [history]. */
    fun register(history: List<Long>, nowMs: Long): Registered {
        val recent = history.filter { nowMs - it < WINDOW_MS } + nowMs
        return Registered(recent.takeLast(MAX_KEPT), recent.size)
    }

    /** Parses the stored history; malformed entries are skipped. */
    fun parse(stored: String): List<Long> = stored.split(',').mapNotNull { it.toLongOrNull() }

    /** Formats the history for storage. */
    fun format(history: List<Long>): String = history.joinToString(",")
}
