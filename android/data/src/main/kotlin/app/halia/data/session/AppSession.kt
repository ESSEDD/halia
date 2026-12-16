package app.halia.data.session

import kotlinx.serialization.Serializable

/**
 * What Halia remembers about the time granted in one app. Times are wall-clock milliseconds and
 * 0 means "not set" (see `SessionRules`), so a session goes on after the process is killed.
 */
@Serializable
internal data class AppSession(
    val startMs: Long = 0,
    val expiryMs: Long = 0,
    /** When the user left the app with the session running. */
    val leftAtMs: Long = 0,
    /** Session without a time limit. */
    val open: Boolean = false,
    /** Videos granted in the current extra round. */
    val extraQuota: Int = 0,
    val extraRounds: Int = 0,
    /** Opens in the last minutes (see `RepeatOpens`). */
    val recentOpensMs: List<Long> = emptyList()
) {
    /** Ends the session; the rounds taken and the recent opens outlive it. */
    fun ended() = copy(startMs = 0, expiryMs = 0, leftAtMs = 0, open = false)
}
