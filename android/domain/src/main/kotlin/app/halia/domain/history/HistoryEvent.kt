package app.halia.domain.history

/**
 * Something that happened, as it is stored: which app (package name) and when (wall-clock
 * milliseconds). Only facts about Halia and the app being open, never what was on the screen.
 */
sealed interface HistoryEvent {
    val app: String
    val atMs: Long

    /** The app was on screen for [seconds], starting at [atMs]. A long stay is many of these. */
    data class Usage(override val app: String, override val atMs: Long, val seconds: Int) :
        HistoryEvent

    /** [seconds] of them in front of Reels or Shorts, with a daily quota. They are in [Usage] too. */
    data class ShortForm(override val app: String, override val atMs: Long, val seconds: Int) :
        HistoryEvent

    /** The app was opened and the pause came up. */
    data class PauseShown(override val app: String, override val atMs: Long) : HistoryEvent

    /** The user decided not to go in. */
    data class StayedOut(override val app: String, override val atMs: Long) : HistoryEvent

    /**
     * The user went in, or kept going.
     *
     * @property after what had stopped them.
     * @property minutes time they chose, or null when there was none to choose: a session without
     *   a timer or an extra round of videos.
     */
    data class WentIn(
        override val app: String,
        override val atMs: Long,
        val after: Stop,
        val minutes: Int?
    ) : HistoryEvent

    /** Halia blocked something. */
    data class Blocked(override val app: String, override val atMs: Long, val what: Block) :
        HistoryEvent
}

/** Why a pause was on screen. The names are stored: do not rename them. */
enum class Stop { OPENING, TIME_UP, QUOTA }

/** What was blocked. The names are stored: do not rename them. */
enum class Block {
    /** A tap on the covered Reels or Shorts tab. */
    TAB,

    /** Moving on to another short video. */
    NEXT_VIDEO,

    /** The whole feed, in TikTok's strict mode. */
    FEED,

    /** The session's video quota ran out. */
    QUOTA,

    /** Opening the app during a focus schedule. */
    FOCUS
}
