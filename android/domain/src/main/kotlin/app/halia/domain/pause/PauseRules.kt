package app.halia.domain.pause

/**
 * How long the pause before opening a supervised app lasts and what it offers.
 *
 * Going in is possible when the wait ends (or at once with the emergency skip, when offered).
 */
object PauseRules {

    /** Range of the configured base pause, in seconds. */
    const val MIN_BASE_SECONDS = 1
    const val MAX_BASE_SECONDS = 10

    /** No pause is longer than this, except that a focus window always waits this long. */
    const val MAX_SECONDS = 20

    /** Pause length during a focus window (long-pause mode). */
    const val FOCUS_SECONDS = 20

    /** The shorter session: for something quick, or with the goal exceeded. */
    const val SHORT_MINUTES = 5
    const val LONG_MINUTES = 10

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

    /** Only the shorter session during a focus window and once the goal is exceeded. */
    fun onlyShort(focusActive: Boolean, overGoal: Boolean): Boolean = focusActive || overGoal

    /** The session timer is off for this app. Focus windows are never untimed. */
    fun isUntimed(focusActive: Boolean, sessionTimerEnabled: Boolean): Boolean =
        !focusActive && !sessionTimerEnabled

    /** What the pause is about. */
    enum class Screen {
        /** A focus window blocks the app: only a way out. */
        FOCUS_BLOCK,

        /** Reels or Shorts, which the user chose to hide. Out of there, not out of the app. */
        HIDDEN,

        /** The videos of the session ran out. */
        QUOTA,
        TIME_UP,

        /** A long wait, with something to think about. */
        WAIT,

        /** The first open of the day: a greeting. */
        GREETING,

        /** What the user is here for. */
        QUESTION
    }

    /**
     * The screen for an opening. The wait is the long one ([Screen.WAIT]) when something made it
     * longer than configured: a focus window, the goal or opening the app again and again.
     *
     * @param opensToday this one included.
     */
    fun screenOnOpening(onlyShort: Boolean, repeatCount: Int, opensToday: Int): Screen = when {
        onlyShort || repeatCount >= 2 -> Screen.WAIT
        opensToday <= 1 -> Screen.GREETING
        else -> Screen.QUESTION
    }
}
