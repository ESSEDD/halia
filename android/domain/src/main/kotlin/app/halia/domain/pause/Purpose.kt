package app.halia.domain.pause

/**
 * What the user says they are here for. It has consequences: how long the session is.
 *
 * Reels, Shorts and Explore stay hidden whatever the answer.
 */
enum class Purpose(val minutes: Int) {
    MESSAGE(PauseRules.SHORT_MINUTES),
    FRIENDS(PauseRules.LONG_MINUTES),

    /** For the apps that are not about people one knows. */
    SOMETHING(PauseRules.LONG_MINUTES),
    NOTHING(PauseRules.SHORT_MINUTES);

    companion object {
        /** In the order they are offered, always the same. */
        fun offered(hasFriends: Boolean): List<Purpose> =
            if (hasFriends) listOf(MESSAGE, FRIENDS, NOTHING) else listOf(SOMETHING, NOTHING)
    }
}
