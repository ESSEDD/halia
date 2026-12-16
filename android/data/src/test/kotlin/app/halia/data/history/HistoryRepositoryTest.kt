package app.halia.data.history

import androidx.room.Room
import app.halia.domain.history.Block
import app.halia.domain.history.HistoryEvent
import app.halia.domain.history.Stop
import app.halia.domain.history.Tally
import app.halia.domain.usage.DailyUsage
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HistoryRepositoryTest {

    private val database = Room
        .inMemoryDatabaseBuilder(
            RuntimeEnvironment.getApplication(),
            HistoryDatabase::class.java
        )
        .allowMainThreadQueries()
        .setQueryExecutor(Runnable::run)
        .setTransactionExecutor(Runnable::run)
        .build()
    private val dao = database.dao()

    private var zone = ZoneId.of("Europe/Madrid")
    private val monday: LocalDate = LocalDate.of(2026, 12, 14)
    private var now = at(monday, 10)

    @After
    fun close() = database.close()

    @Test
    fun `a new history starts now and remembers it`() = runTest {
        val start = now
        assertEquals(start, inProcess().history.value.sinceMs)
        now += HOUR
        assertEquals(start, inProcess().history.value.sinceMs)
    }

    @Test
    fun `an event is visible at once and survives the process`() = runTest {
        val first = inProcess()
        everyKind().forEach(first.history::record)
        val expected = first.history.day(monday)
        assertEquals(60, expected.apps.getValue(A).usageSeconds)
        first.end()
        assertEquals(expected, inProcess().history.day(monday))
    }

    @Test
    fun `every kind of event comes back as it was recorded`() = runTest {
        val process = inProcess()
        everyKind().forEach(process.history::record)
        process.end()
        assertEquals(everyKind(), dao.events().map(EventFormat::toEvent))
    }

    @Test
    fun `a kind of event from another version is skipped`() {
        val row = EventRow(atMs = now, app = A, kind = "SOMETHING_NEW")
        assertNull(EventFormat.toEvent(row))
        assertNull(EventFormat.toEvent(row.copy(kind = "BLOCKED", detail = "SOMETHING_NEW")))
        assertNull(EventFormat.toEvent(row.copy(kind = "WENT_IN", detail = null)))
    }

    @Test
    fun `old events are deleted when loading, but not the time used`() = runTest {
        val old = monday.minusDays(DailyUsage.KEEP_DAYS + 1L)
        val oldestKept = monday.minusDays(DailyUsage.KEEP_DAYS.toLong())
        dao.insert(EventFormat.toRow(HistoryEvent.Usage(A, at(old, 10), 100)))
        dao.insert(EventFormat.toRow(HistoryEvent.PauseShown(A, at(old, 10))))
        dao.insert(EventFormat.toRow(HistoryEvent.Usage(A, at(oldestKept, 6), 20)))

        val history = inProcess().history
        assertEquals(1, dao.events().size)
        assertEquals(Tally(), history.day(old).total)
        assertEquals(20, history.day(oldestKept).total.usageSeconds)
        assertEquals(mapOf(A to 120), history.value.lifetimeSeconds())
        assertEquals(mapOf(A to 120), inProcess().history.value.lifetimeSeconds())
    }

    @Test
    fun `old events are also deleted in a process that runs for months`() = runTest {
        val process = inProcess()
        process.history.record(HistoryEvent.Usage(A, now, 100))
        repeat(2) {
            now = at(monday.plusDays(DailyUsage.KEEP_DAYS + 1L + it), 10)
            process.history.record(HistoryEvent.Usage(A, now, 1))
            process.history.record(HistoryEvent.Usage(B, now, 5))
        }
        assertEquals(mapOf(A to 102, B to 10), process.history.value.lifetimeSeconds())
        assertEquals(Tally(), process.history.day(monday).total)
        process.end()
        assertEquals(4, dao.events().size)
        assertEquals(listOf(ArchivedUsageRow(A, 100)), dao.archivedUsage())
        assertEquals(mapOf(A to 102, B to 10), inProcess().history.value.lifetimeSeconds())
    }

    @Test
    fun `starting over leaves nothing behind`() = runTest {
        dao.insert(
            EventFormat.toRow(HistoryEvent.Usage(B, at(monday.minusYears(1), 10), 100))
        )
        val process = inProcess()
        process.history.record(HistoryEvent.Usage(A, now, 100))
        now += HOUR
        process.history.startOver()
        assertEquals(now, process.history.value.sinceMs)
        assertEquals(emptyMap<String, Int>(), process.history.value.lifetimeSeconds())
        process.end()
        val reloaded = inProcess().history.value
        assertEquals(now, reloaded.sinceMs)
        assertEquals(emptyMap<String, Int>(), reloaded.lifetimeSeconds())
        assertEquals(0, dao.events().size)
    }

    @Test
    fun `the stored events follow the phone to another time zone`() = runTest {
        // 08:00 in Madrid is 02:00 in New York
        val process = inProcess()
        process.history.record(HistoryEvent.PauseShown(A, at(monday, 8)))
        assertEquals(1, process.history.day(monday).total.opens)
        zone = ZoneId.of("America/New_York")
        assertEquals(0, process.history.day(monday).total.opens)
        assertEquals(1, process.history.day(monday.minusDays(1)).total.opens)
        process.end()
        assertEquals(1, inProcess().history.day(monday.minusDays(1)).total.opens)
    }

    @Test
    fun `a database that cannot be used does not stop Halia`() = runTest {
        database.openHelper.writableDatabase.execSQL("DROP TABLE event")
        val history = inProcess().history
        history.record(HistoryEvent.PauseShown(A, now))
        assertEquals(1, history.day(monday).total.opens)
    }

    @Test
    fun `a copy of the files on another phone has every event`() = runTest {
        // What a transfer copies: history.db and history.db-wal, with the last events in the latter
        val context = RuntimeEnvironment.getApplication()
        fun file(name: String) = context.getDatabasePath(name)
        val old = Room.databaseBuilder(context, HistoryDatabase::class.java, "old.db").build()
        everyKind().forEach { old.dao().insert(EventFormat.toRow(it)) }
        assertTrue(file("old.db-wal").length() > 0)
        listOf("", "-wal").forEach { file("old.db$it").copyTo(file("history.db$it")) }
        old.close()

        val new = Room.databaseBuilder(context, HistoryDatabase::class.java, "history.db").build()
        assertEquals(everyKind(), new.dao().events().map(EventFormat::toEvent))
        new.close()
    }

    @Test
    fun `using it before it is loaded is a bug, not a wrong answer`() {
        val history = HistoryRepository(dao, TestScope())
        assertThrows(IllegalStateException::class.java) { history.value }
        assertThrows(IllegalStateException::class.java) {
            history.record(HistoryEvent.PauseShown(A, now))
        }
    }

    private fun everyKind() = listOf(
        HistoryEvent.Usage(A, now, 60),
        HistoryEvent.ShortForm(A, now, 45),
        HistoryEvent.PauseShown(A, now),
        HistoryEvent.StayedOut(B, now),
        HistoryEvent.WentIn(A, now, Stop.OPENING, 5),
        HistoryEvent.WentIn(A, now, Stop.TIME_UP, null)
    ) + Block.entries.map { HistoryEvent.Blocked(B, now, it) }

    private class Process(val history: HistoryRepository, private val scope: CoroutineScope) {
        suspend fun end() = scope.coroutineContext.job.cancelAndJoin()
    }

    private suspend fun TestScope.inProcess(): Process {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        val history = HistoryRepository(dao, scope, { now }, { zone })
        history.awaitLoaded()
        return Process(history, scope)
    }

    private fun HistoryRepository.day(date: LocalDate) = value.days(date, date, zone).single()

    private fun at(date: LocalDate, hour: Int) =
        ZonedDateTime.of(date.atTime(hour, 0), zone).toInstant().toEpochMilli()

    private companion object {
        const val A = "app.a"
        const val B = "app.b"
        const val HOUR = 3_600_000L
    }
}
