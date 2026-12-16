package app.halia.data.session

import androidx.datastore.core.DataStoreFactory
import app.halia.data.JsonSerializer
import app.halia.data.SnapshotStore
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class SessionRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val app = "com.instagram.android"
    private val other = "com.google.android.youtube"
    private var now = 1_765_000_000_000L

    @Test
    fun `without a session there is nothing running`() = test { sessions ->
        assertFalse(sessions.isActive(app))
        assertFalse(sessions.isOpen(app))
        assertEquals(0L, sessions.expiryMs(app))
        assertEquals(0L, sessions.remainingSeconds(app))
        assertEquals(0f, sessions.progress(app))
    }

    @Test
    fun `a timed session lasts the minutes chosen`() = test { sessions ->
        sessions.startTimed(app, 5)
        assertEquals(now + 5 * MINUTE, sessions.expiryMs(app))
        assertFalse(sessions.isOpen(app))
        now += 3 * MINUTE
        assertTrue(sessions.isActive(app))
        assertEquals(120L, sessions.remainingSeconds(app))
        assertEquals(0.6f, sessions.progress(app), 0.001f)
        now += 2 * MINUTE
        assertFalse(sessions.isActive(app))
    }

    @Test
    fun `an open session has no time limit until the user leaves`() = test { sessions ->
        sessions.startOpen(app)
        now += 60 * MINUTE
        assertTrue(sessions.isOpen(app))
        sessions.startTimed(app, 5)
        assertFalse(sessions.isOpen(app))
    }

    @Test
    fun `a short absence keeps the session`() = test { sessions ->
        sessions.startTimed(app, 5)
        sessions.markLeft(app)
        now += MINUTE - 1
        sessions.onReturn(app)
        assertTrue(sessions.isActive(app))
        // The absence is forgotten: being back in the app does not add up to it
        now += MINUTE
        sessions.onReturn(app)
        assertTrue(sessions.isActive(app))
    }

    @Test
    fun `a long absence ends the session`() = test { sessions ->
        sessions.startTimed(app, 5)
        sessions.markLeft(app)
        now += MINUTE
        sessions.onReturn(app)
        assertFalse(sessions.isActive(app))
    }

    @Test
    fun `leaving without a session is not remembered`() = test { sessions ->
        sessions.markLeft(app)
        sessions.startTimed(app, 5)
        now += 2 * MINUTE
        sessions.onReturn(app)
        assertTrue(sessions.isActive(app))
    }

    @Test
    fun `sessions, absences and open sessions survive the process being killed`() = runTest {
        val first = inProcess()
        first.sessions.startTimed(app, 10)
        first.sessions.startOpen(other)
        first.sessions.grantExtraRound(TIKTOK, 5)
        now += MINUTE
        first.sessions.markLeft(app)
        first.end()

        now += MINUTE / 2
        val second = inProcess().sessions
        assertEquals(8 * 60 + 30L, second.remainingSeconds(app))
        assertTrue(second.isOpen(other))
        assertEquals(5, second.extraQuota(TIKTOK))
        now += MINUTE / 2
        second.onReturn(app)
        assertFalse("away for a minute, across the restart", second.isActive(app))
    }

    @Test
    fun `ending a session keeps the rounds taken and the recent opens`() = test { sessions ->
        sessions.startTimed(app, 5)
        sessions.grantExtraRound(app, 3)
        sessions.registerOpen(app)
        sessions.end(app)
        assertFalse(sessions.isActive(app))
        assertEquals(3, sessions.extraQuota(app))
        assertEquals(1, sessions.extraRounds(app))
        assertEquals(2, sessions.registerOpen(app))
    }

    @Test
    fun `locking the screen ends every session`() = test { sessions ->
        sessions.startTimed(app, 5)
        sessions.startOpen(other)
        sessions.endAll()
        assertFalse(sessions.isActive(app))
        assertFalse(sessions.isActive(other))
    }

    @Test
    fun `extra rounds add up until they are reset`() = test { sessions ->
        sessions.grantExtraRound(app, 5)
        sessions.grantExtraRound(app, 3)
        assertEquals(3, sessions.extraQuota(app))
        assertEquals(2, sessions.extraRounds(app))
        sessions.resetExtraRounds(app)
        assertEquals(0, sessions.extraQuota(app))
        assertEquals(0, sessions.extraRounds(app))
    }

    @Test
    fun `opens count per app for ten minutes`() = test { sessions ->
        assertEquals(1, sessions.registerOpen(app))
        assertEquals(2, sessions.registerOpen(app))
        assertEquals(1, sessions.registerOpen(other))
        now += 10 * MINUTE
        assertEquals(1, sessions.registerOpen(app))
    }

    @Test
    fun `a removed app leaves nothing behind`() = test { sessions ->
        sessions.startTimed(app, 5)
        sessions.registerOpen(app)
        sessions.forget(app)
        assertFalse(sessions.isActive(app))
        assertEquals(1, sessions.registerOpen(app))
    }

    private class Process(val sessions: SessionRepository, private val scope: CoroutineScope) {
        suspend fun end() = scope.coroutineContext.job.cancelAndJoin()
    }

    private fun test(body: suspend TestScope.(SessionRepository) -> Unit) =
        runTest { body(inProcess().sessions) }

    private suspend fun TestScope.inProcess(): Process {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val format = MapSerializer(String.serializer(), AppSession.serializer())
        val store = SnapshotStore(
            DataStoreFactory.create(
                serializer = JsonSerializer(format, emptyMap()),
                scope = scope,
                produceFile = { File(folder.root, "sessions.json") }
            ),
            emptyMap(),
            scope
        )
        store.awaitLoaded()
        return Process(SessionRepository(store) { now }, scope)
    }

    private companion object {
        const val MINUTE = 60_000L
        const val TIKTOK = "com.zhiliaoapp.musically"
    }
}
