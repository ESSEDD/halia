package app.halia.domain.shortform

/**
 * Keeps Halia from repeating an action (going back, going home, opening the pause) in quick
 * succession, as v1 does. Times come from a monotonic clock in milliseconds.
 *
 * One cooldown can be shared by several actions with different intervals: v1 uses a single
 * "last back action" time for the Reels / Shorts and TikTok exits.
 */
class ActionCooldown {

    private var lastMs: Long = 0L

    /** Allows the action and starts a new cooldown unless the last one was under [intervalMs] ago. */
    fun tryAcquire(nowMs: Long, intervalMs: Long): Boolean {
        if (nowMs - lastMs < intervalMs) return false
        lastMs = nowMs
        return true
    }

    companion object {
        /** Leaving a Reel / Short / the TikTok feed. */
        const val EXIT_MS = 1_300L

        /** Going back after a tap on the Reels / Shorts tab. */
        const val TAB_TAP_MS = 1_200L

        /** Opening the pause screen. */
        const val PROMPT_MS = 1_500L
    }
}
