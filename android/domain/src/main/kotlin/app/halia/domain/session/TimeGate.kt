package app.halia.domain.session

/**
 * Whether opening a supervised app goes through the pause. Rules as in v1.
 *
 * The pause applies when the user enabled it for the app or a focus window currently covers
 * the app. A focus window with a total block wins over everything: no session can be granted.
 */
object TimeGate {

    /** The pause applies to the app right now. */
    fun isGated(pauseEnabled: Boolean, focusActive: Boolean): Boolean = pauseEnabled || focusActive

    /** What happens when the user is (back) in a supervised app. */
    enum class Entry {
        /** A focus window blocks the app: end any session and show the block. */
        FOCUS_BLOCK,

        /** No pause for this app: no session, no timer. */
        NOT_GATED,

        /** Gated: keep the session if it is still valid, otherwise show the pause. */
        NEEDS_SESSION
    }

    fun onEntry(pauseEnabled: Boolean, focusActive: Boolean, focusBlocks: Boolean): Entry = when {
        focusActive && focusBlocks -> Entry.FOCUS_BLOCK
        !isGated(pauseEnabled, focusActive) -> Entry.NOT_GATED
        else -> Entry.NEEDS_SESSION
    }
}
