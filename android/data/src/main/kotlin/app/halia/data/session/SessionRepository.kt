package app.halia.data.session

import app.halia.data.SnapshotStore
import app.halia.domain.pause.RepeatOpens
import app.halia.domain.session.SessionRules

/**
 * The sessions granted by the pause, by package name. It remembers; `SessionRules` decides.
 */
@Suppress("TooManyFunctions") // one line each: what can happen to a session and be asked about it
class SessionRepository internal constructor(
    internal val store: SnapshotStore<Map<String, AppSession>>,
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    private fun session(app: String): AppSession = store.value[app] ?: AppSession()

    private fun change(app: String, change: (AppSession) -> AppSession) =
        store.update { all -> all + (app to change(all[app] ?: AppSession())) }

    fun startTimed(app: String, minutes: Int) {
        val now = nowMs()
        val expiry = SessionRules.timedExpiry(now, minutes)
        change(app) { it.ended().copy(startMs = now, expiryMs = expiry) }
    }

    /** Session without a time limit: it lasts while the user stays in the app. */
    fun startOpen(app: String) {
        val now = nowMs()
        val expiry = SessionRules.openExpiry(now)
        change(app) { it.ended().copy(startMs = now, expiryMs = expiry, open = true) }
    }

    fun isActive(app: String): Boolean = SessionRules.isActive(session(app).expiryMs, nowMs())

    fun isOpen(app: String): Boolean =
        session(app).let { SessionRules.isOpen(it.open, it.expiryMs, nowMs()) }

    fun expiryMs(app: String): Long = session(app).expiryMs

    fun remainingSeconds(app: String): Long =
        SessionRules.remainingSeconds(session(app).expiryMs, nowMs())

    fun progress(app: String): Float =
        session(app).let { SessionRules.progress(it.startMs, it.expiryMs, nowMs()) }

    /** The user left the app: the session survives a short absence. */
    fun markLeft(app: String) {
        val now = nowMs()
        if (SessionRules.recordsLeave(session(app).expiryMs, now)) {
            change(app) { it.copy(leftAtMs = now) }
        }
    }

    /** The user is back in the app: ends the session if they were away for too long. */
    fun onReturn(app: String) {
        when (SessionRules.onReturn(session(app).leftAtMs, nowMs())) {
            SessionRules.Return.NOT_AWAY -> Unit
            SessionRules.Return.EXPIRE -> end(app)
            SessionRules.Return.RESUME -> change(app) { it.copy(leftAtMs = 0) }
        }
    }

    fun end(app: String) = change(app) { it.ended() }

    fun endAll() = store.update { all -> all.mapValues { it.value.ended() } }

    /** Forgets everything about an app that Halia no longer supervises. */
    fun forget(app: String) = store.update { it - app }

    /** Size of the extra round being played (0 = none). */
    fun extraQuota(app: String): Int = session(app).extraQuota

    /** Extra rounds taken since the last regular session. */
    fun extraRounds(app: String): Int = session(app).extraRounds

    fun grantExtraRound(app: String, amount: Int) =
        change(app) { it.copy(extraQuota = amount, extraRounds = it.extraRounds + 1) }

    fun resetExtraRounds(app: String) = change(app) { it.copy(extraQuota = 0, extraRounds = 0) }

    /** Registers an open and returns how many there were in the last minutes, this one included. */
    fun registerOpen(app: String): Int {
        val registered = RepeatOpens.register(session(app).recentOpensMs, nowMs())
        change(app) { it.copy(recentOpensMs = registered.history) }
        return registered.count
    }
}
