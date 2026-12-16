package app.halia.domain.shortform

/**
 * Measures the time in front of Reels or Shorts from looks at the screen, a few seconds apart at
 * most. Times come from a monotonic clock in milliseconds.
 */
class ShortFormClock {

    private var countedMs = 0L
    private var lastMs = 0L

    var isWatching = false
        private set

    /** Whole seconds counted and not taken yet. */
    val seconds: Int get() = (countedMs / 1_000).toInt()

    /** A look at the screen: the time since the last one counts if the videos were there. */
    fun look(isThere: Boolean, nowMs: Long) {
        if (isWatching) countedMs += (nowMs - lastMs).coerceIn(0, MAX_GAP_MS)
        isWatching = isThere
        lastMs = nowMs
    }

    /** The videos are no longer on screen, or nobody knows: the time since the last look is lost. */
    fun stop() {
        isWatching = false
    }

    /** The [seconds], which start again from zero. */
    fun take(): Int = seconds.also { countedMs -= it * 1_000L }

    private companion object {
        /** Looks further apart than this mean that the phone was asleep. */
        const val MAX_GAP_MS = 5_000L
    }
}
