package app.halia.data.history

import android.database.SQLException
import android.util.Log
import app.halia.domain.history.History
import app.halia.domain.history.HistoryEvent
import app.halia.domain.usage.DailyUsage
import app.halia.domain.usage.HaliaDay
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * What happened, as events in a database and added up in memory.
 *
 * Like `SnapshotStore`: the database is read once, in the background, and from then on [record] is
 * visible at once in [value] and is written later, in order. Neither waits for the disk.
 */
class HistoryRepository internal constructor(
    private val dao: HistoryDao,
    scope: CoroutineScope,
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault
) {

    private val state = MutableStateFlow<History?>(null)
    private val writes = Channel<suspend HistoryDao.() -> Unit>(Channel.UNLIMITED)

    /** The last day on which old events were archived. */
    private var archivedOn: LocalDate? = null

    init {
        scope.launch {
            state.value = load()
            for (write in writes) {
                // A lost event is better than a stopped service
                orNull { dao.write() }
            }
        }
    }

    val isLoaded: Boolean get() = state.value != null

    /** The current history. Only after [awaitLoaded]. */
    val value: History get() = checkNotNull(state.value) { "Read before awaitLoaded()" }

    /** The current history and every later one. */
    val values: Flow<History> = state.filterNotNull()

    suspend fun awaitLoaded() {
        values.first()
    }

    /** Only after [awaitLoaded], from the main thread. */
    fun record(event: HistoryEvent) {
        check(isLoaded) { "Recorded before awaitLoaded()" }
        state.update { it?.plus(event) }
        writes.trySend { insert(EventFormat.toRow(event)) }
        if (today() != archivedOn) {
            val cutoff = cutoffMs()
            state.update { it?.archivedBefore(cutoff) }
            writes.trySend { archiveBefore(cutoff) }
        }
    }

    /** Deletes everything and starts recording again. */
    fun startOver() {
        val now = nowMs()
        state.value = History(now)
        writes.trySend { startOver(now) }
    }

    private suspend fun load(): History = orNull {
        val since = dao.sinceMs() ?: nowMs().also { dao.insert(RecordingRow(it)) }
        dao.archiveBefore(cutoffMs())
        val archived = dao.archivedUsage().associate { it.app to it.seconds }
        History(since, archived) + dao.events().mapNotNull(EventFormat::toEvent)
    } ?: History(nowMs())

    /** Start of the oldest day whose events are kept. */
    private fun cutoffMs(): Long {
        val today = today()
        archivedOn = today
        return HaliaDay.startMs(DailyUsage.pruneCutoff(today), zone())
    }

    private fun today() = HaliaDay.of(nowMs(), zone())

    private suspend fun <T> orNull(access: suspend () -> T): T? = try {
        access()
    } catch (e: SQLException) {
        Log.w("HaliaData", "The history could not be read or written", e)
        null
    }
}
