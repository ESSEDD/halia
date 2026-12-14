package app.halia.domain.quota

/**
 * How many units (TikTok videos) a session allows before Halia interrupts it, and which extra
 * rounds the pause offers once the quota is spent. Rules as in v1.
 *
 * The quota is per session, not per day: every newly granted session starts counting from zero.
 */
object VideoQuota {

    /**
     * Units allowed before the next interruption (0 = no quota).
     *
     * [baseQuota] is the configured quota for the app (0 when the app has none) and
     * [extraQuota] the size of the extra round currently granted (0 = none).
     */
    fun effective(baseQuota: Int, extraQuota: Int): Int {
        if (baseQuota <= 0) return 0
        return if (extraQuota > 0) extraQuota else baseQuota
    }

    /** The quota only applies while the app's pause is enabled. */
    fun forSession(pauseEnabled: Boolean, effectiveQuota: Int): Int =
        if (pauseEnabled) effectiveQuota else 0

    /** The feed is watched when strict mode is on or a quota applies. */
    fun isWatching(strictMode: Boolean, quota: Int): Boolean = strictMode || quota > 0

    /**
     * Extra rounds offered after a quota stop, in display order.
     *
     * First stop: a small and a big round; second: only the small one; then none.
     * Text feeds (screens of scroll) use 5 / 10, video feeds 3 / 5.
     */
    fun extraRoundOptions(roundsTaken: Int, textFeed: Boolean): List<Int> {
        val small = smallRound(textFeed)
        val big = bigRound(textFeed)
        return when (roundsTaken) {
            0 -> listOf(small, big)
            1 -> listOf(small)
            else -> emptyList()
        }
    }

    /** Size of the small extra round (also the size of the last one). */
    fun smallRound(textFeed: Boolean): Int = if (textFeed) 5 else 3

    /** Size of the big extra round, only offered on the first stop. */
    fun bigRound(textFeed: Boolean): Int = if (textFeed) 10 else 5
}
