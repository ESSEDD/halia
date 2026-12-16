package app.halia.domain.foreground

/**
 * Knows which app is on screen. Android only says so through window events, and those can come
 * late, too early or for no reason, so some are checked against the window that is really active.
 * Rules as in v1. Packages are the only thing it looks at.
 *
 * Not thread-safe: the accessibility service calls it from the main thread only.
 */
class ForegroundTracker(val ownPackage: String, val isSupervised: (String) -> Boolean) {

    /** The app on screen, or the one behind Halia's own screen. Empty until known. */
    var app: String = ""
        private set

    /** One of Halia's screens (not its overlays) covers the app. */
    var isOwnScreenOpen: Boolean = false
        private set

    private var lastOwnCheckMs = 0L

    /** [app] is on screen, and [previous] was before. */
    data class Entry(val app: String, val previous: String) {
        val isNew: Boolean get() = app != previous
    }

    fun onOwnScreen() {
        isOwnScreenOpen = true
    }

    /**
     * A window of [window] opens.
     *
     * @param active reads the package of the active window (only called when needed).
     * @return null when the event is not to be trusted and has to be checked again shortly.
     */
    fun onWindow(window: String, active: () -> String?): Entry? {
        // Some launchers and system components send window events while a supervised app is still
        // on screen (e.g. rapid taps on the shield)
        val leaving = !isSupervised(window) && isSupervised(app)
        if (leaving && active()?.let(isSupervised) == true) return null
        return enter(window)
    }

    /**
     * Checks again some time after a doubtful event: an app launch can be masked by an event of
     * the launcher during the opening animation.
     *
     * @return null when nothing changes.
     */
    fun onRecheck(active: String?): Entry? {
        if (active == null || active == ownPackage || isSystem(active)) return null
        if (active == app || !(isSupervised(active) || isSupervised(app))) return null
        return enter(active)
    }

    /**
     * The content of [window], a supervised app, changes. Coming back from the pause does not
     * always open a window, so this can be the first sign of it.
     *
     * @return null unless the app was not known to be on screen.
     */
    fun onContent(window: String, nowMs: Long, active: () -> String?): Entry? {
        if (isOwnScreenOpen && nowMs - lastOwnCheckMs > OWN_CHECK_MS) {
            lastOwnCheckMs = nowMs
            if (active() == window) isOwnScreenOpen = false
        }
        if (window == app) return null
        return Entry(window, previous = app).also { app = window }
    }

    private fun enter(window: String): Entry {
        isOwnScreenOpen = false
        return Entry(window, previous = app).also { app = window }
    }

    companion object {
        private const val OWN_CHECK_MS = 1_000L

        /** System bars and keyboards open over an app without leaving it. */
        fun isSystem(window: String): Boolean =
            window == "com.android.systemui" || "inputmethod" in window
    }
}
