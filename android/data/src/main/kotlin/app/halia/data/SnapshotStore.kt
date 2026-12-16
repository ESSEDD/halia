package app.halia.data

import android.util.Log
import androidx.datastore.core.DataStore
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A [DataStore] with its value kept in memory, so the accessibility service can read and change it
 * on the main thread without waiting for the disk.
 *
 * The file is read once, in the background, when this is created: wait for [awaitLoaded] before
 * anything else. From then on [value] is a plain memory read and [update] is visible at once; the
 * file follows in the background. If several changes pile up only the latest value is written. Like
 * `SharedPreferences.apply()`, a change made just before the process is killed can be lost.
 *
 * It must be the only writer of its file.
 */
class SnapshotStore<T : Any> internal constructor(
    private val file: DataStore<T>,
    private val default: T,
    scope: CoroutineScope
) {

    private val state = MutableStateFlow<T?>(null)
    private val changes = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            state.value = read()
            for (change in changes) write(value)
        }
    }

    val isLoaded: Boolean get() = state.value != null

    /** The current value. Only after [awaitLoaded]. */
    val value: T get() = checkNotNull(state.value) { "Read before awaitLoaded()" }

    /** The current value and every later one. */
    val values: Flow<T> = state.filterNotNull()

    suspend fun awaitLoaded() {
        values.first()
    }

    /** Changes the value, in memory first. Safe from any thread. Only after [awaitLoaded]. */
    fun update(change: (T) -> T) {
        val before = value
        state.update { change(checkNotNull(it)) }
        if (value != before) changes.trySend(Unit)
    }

    /** An unreadable file must not stop Halia: it starts from the defaults. */
    private suspend fun read(): T = try {
        file.data.first()
    } catch (e: IOException) {
        Log.w(TAG, "Could not read the store", e)
        default
    }

    /** A failed write is retried with the next change, which carries the whole value. */
    private suspend fun write(value: T) {
        try {
            file.updateData { value }
        } catch (e: IOException) {
            Log.w(TAG, "Could not write the store", e)
        }
    }

    private companion object {
        const val TAG = "HaliaData"
    }
}
