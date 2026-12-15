package app.halia.domain.schedule

/**
 * How focus schedules combine and when the service re-checks them. Rules as in v1.
 */
object FocusRules {

    /** Window starts further away than this are not scheduled (checked again on the next open). */
    const val BOUNDARY_HORIZON_MS = 12 * 3600_000L

    /** Slack added after a window start before re-checking the open app. */
    const val BOUNDARY_SLACK_MS = 1_500L

    /**
     * Among the windows active right now, the one that applies: a total block wins over a long
     * pause; among equals, the first in the list.
     */
    fun <T> strongest(active: List<T>, blocks: (T) -> Boolean): T? =
        active.maxByOrNull { if (blocks(it)) 1 else 0 }

    /**
     * Delay before re-checking an open app for a window that starts in [msUntilNextStart], or
     * null when there is none within [BOUNDARY_HORIZON_MS].
     */
    fun boundaryCheckDelay(msUntilNextStart: Long?): Long? {
        if (msUntilNextStart == null || msUntilNextStart > BOUNDARY_HORIZON_MS) return null
        return msUntilNextStart + BOUNDARY_SLACK_MS
    }
}
