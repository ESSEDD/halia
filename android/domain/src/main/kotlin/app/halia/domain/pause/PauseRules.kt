package app.halia.domain.pause

/** What the pause before opening a supervised app offers. How it grows is in [Level]. */
object PauseRules {

    /** No wait is longer than this. */
    const val MAX_SECONDS = 20

    /** The wait during a focus window that does not block. */
    const val FOCUS_SECONDS = 20

    /** Before going on when the time or the videos ran out. */
    const val GO_ON_SECONDS = 2

    /** The shorter session: for something quick, or with the goal exceeded. */
    const val SHORT_MINUTES = 5
    const val LONG_MINUTES = 10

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
        QUESTION,

        /** Something that cannot be done without paying attention (see [Challenge]). */
        CHALLENGE
    }
}
