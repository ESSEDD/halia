package app.halia.domain.pause

/**
 * Counts how often an app was opened recently, to make the pause longer on repeated opens.
 * Rules as in v1. The history is a list of wall-clock timestamps (ms) per app.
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
}
