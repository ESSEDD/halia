package app.halia.domain.pause

/**
 * How long the pause before opening a supervised app lasts and what it offers. Rules as in v1.
 *
 * The pause is a breathing countdown; the entry options unlock when it ends (or at once with
 * the emergency skip, when offered).
 */
object PauseRules {

    /** Range of the configured base pause, in seconds. */
    const val MIN_BASE_SECONDS = 1
    const val MAX_BASE_SECONDS = 10

    /** No pause is longer than this, except that a focus window always waits this long. */
    const val MAX_SECONDS = 20

    /** Pause length during a focus window (long-pause mode). */
    const val FOCUS_SECONDS = 20

    /** Session lengths offered by the standard pause, in minutes. */
    val SESSION_MINUTES = listOf(5, 10, 15)

    /**
     * Base pause before escalation: the configured seconds clamped to 1..10, doubled inside the
     * night window when extended night friction is on.
     */
    fun baseSeconds(configuredSeconds: Int, isNight: Boolean, nightFriction: Boolean): Int {
        val base = configuredSeconds.coerceIn(MIN_BASE_SECONDS, MAX_BASE_SECONDS)
        return if (isNight && nightFriction) base * 2 else base
    }

    /**
     * Pause for an interception: [baseSeconds] plus escalation when the app was opened
     * [repeatCount] times in the repeat window (see [RepeatOpens]), at least 8 s once the daily
     * goal is exceeded, never more than [MAX_SECONDS].
     */
    fun interceptSeconds(baseSeconds: Int, repeatCount: Int, overGoal: Boolean): Int {
        val escalated = when {
            repeatCount >= 3 -> maxOf(baseSeconds + 8, 10)
            repeatCount == 2 -> maxOf(baseSeconds + 3, 5)
            else -> baseSeconds
        }
        return (if (overGoal) maxOf(escalated, 8) else escalated).coerceAtMost(MAX_SECONDS)
    }

    /** During a focus window the pause lasts at least [FOCUS_SECONDS]. */
    fun withFocus(seconds: Int, focusActive: Boolean): Int =
        if (focusActive) maxOf(seconds, FOCUS_SECONDS) else seconds

    /** The "I'm in a real hurry" skip is offered when enabled, but never during a focus window. */
    fun offersEmergencySkip(enabled: Boolean, focusActive: Boolean): Boolean =
        enabled && !focusActive

    /** Session lengths offered: only the shortest one during a focus window. */
    fun sessionMinutes(focusActive: Boolean): List<Int> =
        if (focusActive) SESSION_MINUTES.filter { it == 5 } else SESSION_MINUTES

    /**
     * The session timer is off for this app: the pause offers a single untimed entry.
     * Practice pauses and focus windows are never untimed.
     */
    fun isUntimed(practice: Boolean, focusActive: Boolean, sessionTimerEnabled: Boolean): Boolean =
        !practice && !focusActive && !sessionTimerEnabled

    /** Which pause screen to show. */
    enum class Screen {
        /** A focus window blocks the app: only a way out. */
        FOCUS_BLOCK,

        /** Daily goal exceeded: longer pause and only 5 minutes. */
        OVER_GOAL,

        /** Breathing pause with the usual options. */
        STANDARD
    }

    /** Over the goal with the session timer off still gets the standard (untimed) screen. */
    fun screen(focusBlock: Boolean, overGoal: Boolean, untimed: Boolean): Screen = when {
        focusBlock -> Screen.FOCUS_BLOCK
        overGoal && !untimed -> Screen.OVER_GOAL
        else -> Screen.STANDARD
    }
}
