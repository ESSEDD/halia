package app.halia.domain.pause

import app.halia.domain.pause.PauseRules.Screen

/**
 * How much the pause grows along the day, with each open of the same app. From less to more. The
 * names are stored: do not rename them.
 *
 * @property waitFrom the open of the day from which there is a wait, and [challengeFrom] the one
 *   from which there is a challenge; null for never.
 */
enum class Level(val waitFrom: Int?, val challengeFrom: Int?) {
    GENTLE(null, null),
    BALANCED(6, 11),
    FIRM(3, 6);

    /** What there is between one open of the day and another, or from one on without [to]. */
    data class Step(val screen: Screen, val from: Int, val to: Int?)

    val steps: List<Step>
        get() = listOfNotNull(
            Step(Screen.GREETING, 1, 1),
            Step(Screen.QUESTION, 2, waitFrom?.minus(1)),
            waitFrom?.let { Step(Screen.WAIT, it, challengeFrom?.minus(1)) },
            challengeFrom?.let { Step(Screen.CHALLENGE, it, null) }
        )

    /** Gentle never asks for a challenge, not even at night. */
    val hasChallenge: Boolean get() = challengeFrom != null

    /**
     * The screen for an opening.
     *
     * @param opensToday this one included.
     * @param isNight inside the hours in which the user wants a challenge whatever the open.
     */
    fun screen(opensToday: Int, isNight: Boolean): Screen = if (isNight && hasChallenge) {
        Screen.CHALLENGE
    } else {
        steps.last { opensToday >= it.from || it.from == 1 }.screen
    }

    /** The wait grows a little with each open: it never becomes a habit. */
    fun waitSeconds(opensToday: Int): Int {
        val later = opensToday - (waitFrom ?: opensToday)
        return (FIRST_WAIT + later * WAIT_STEP).coerceIn(FIRST_WAIT, PauseRules.MAX_SECONDS)
    }

    private companion object {
        const val FIRST_WAIT = 10
        const val WAIT_STEP = 2
    }
}
