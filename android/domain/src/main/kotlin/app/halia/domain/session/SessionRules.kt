package app.halia.domain.session

/**
 * Timing of a session granted by the pause. Rules as in v1.
 *
 * A session is stored as absolute wall-clock times in milliseconds (`System.currentTimeMillis()`
 * in v1), with 0 meaning "not set". A timed session lasts the minutes chosen in the pause; an
 * open session (session timer off) has no visible limit but technically expires after
 * [OPEN_SESSION_MS]. Leaving the app for [AWAY_GRACE_MS] or more ends either kind.
 */
object SessionRules {

    /** Time away from the app after which the session ends. */
    const val AWAY_GRACE_MS = 60_000L

    /** Technical length of an open (untimed) session. */
    const val OPEN_SESSION_MS = 12 * 3600_000L

    /** Slack added to the expiry before the time-up check runs. */
    const val EXPIRY_CHECK_SLACK_MS = 250L

    /** Expiry of a timed session of [minutes] started at [nowMs]. */
    fun timedExpiry(nowMs: Long, minutes: Int): Long = nowMs + minutes * 60_000L

    /** Expiry of an open session started at [nowMs]. */
    fun openExpiry(nowMs: Long): Long = nowMs + OPEN_SESSION_MS

    /** A session is active strictly before its expiry. */
    fun isActive(expiryMs: Long, nowMs: Long): Boolean = expiryMs > nowMs

    /** An open session counts as such only while it is active. */
    fun isOpen(openFlag: Boolean, expiryMs: Long, nowMs: Long): Boolean =
        openFlag && isActive(expiryMs, nowMs)

    /** Leaving the app is only recorded while a session is active. */
    fun recordsLeave(expiryMs: Long, nowMs: Long): Boolean = isActive(expiryMs, nowMs)

    /** Whole seconds left, rounded up (0 once expired). */
    fun remainingSeconds(expiryMs: Long, nowMs: Long): Long {
        val remainingMs = expiryMs - nowMs
        return if (remainingMs > 0L) (remainingMs + 999L) / 1000L else 0L
    }

    /** Elapsed share of the session, 0..1 (0 when there is no valid session). */
    fun progress(startMs: Long, expiryMs: Long, nowMs: Long): Float {
        if (expiryMs <= 0L || expiryMs <= startMs) return 0f
        val total = (expiryMs - startMs).toFloat()
        val elapsed = (nowMs - startMs).toFloat().coerceIn(0f, total)
        return (elapsed / total).coerceIn(0f, 1f)
    }

    /** What coming back to the app does to the session. */
    enum class Return {
        /** No leave was recorded: nothing to do. */
        NOT_AWAY,

        /** Back within the grace period: forget the leave and keep the session. */
        RESUME,

        /** Away for the grace period or longer: the session ends. */
        EXPIRE
    }

    /** Decides the [Return] for a leave recorded at [leftAtMs] (0 = none). */
    fun onReturn(leftAtMs: Long, nowMs: Long, graceMs: Long = AWAY_GRACE_MS): Return {
        if (leftAtMs <= 0L) return Return.NOT_AWAY
        return if (nowMs - leftAtMs >= graceMs) Return.EXPIRE else Return.RESUME
    }

    /** When to check for the end of the session while the user is in the app. */
    sealed interface ExpiryCheck {
        /** Open session: it ends when the user leaves, nothing to schedule. */
        data object None : ExpiryCheck

        /** Already expired: time is up now. */
        data object DueNow : ExpiryCheck

        /** Check again after [delayMs]. */
        data class After(val delayMs: Long) : ExpiryCheck
    }

    /** Plans the [ExpiryCheck] for a session ([isOpen] as returned by [isOpen]). */
    fun expiryCheck(isOpen: Boolean, expiryMs: Long, nowMs: Long): ExpiryCheck {
        if (isOpen) return ExpiryCheck.None
        val remainingMs = expiryMs - nowMs
        if (remainingMs <= 0L) return ExpiryCheck.DueNow
        return ExpiryCheck.After(remainingMs + EXPIRY_CHECK_SLACK_MS)
    }
}
