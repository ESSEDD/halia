package app.halia.data

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.room.Room
import app.halia.data.history.HistoryDatabase
import app.halia.data.history.HistoryRepository
import app.halia.data.session.AppSession
import app.halia.data.session.SessionRepository
import app.halia.data.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/**
 * Everything Halia stores, all of it on this phone. One instance per process: the screens and the
 * accessibility service share it.
 *
 * Creating it starts loading in the background. Nothing can be read until [awaitLoaded] returns;
 * afterwards no read or write touches the disk on the caller's thread.
 */
class HaliaData(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val settings = snapshotStore("settings.json", Settings.serializer(), Settings())

    /** Apart from [settings]: it changes every time an app is opened or left. */
    val sessions = SessionRepository(
        snapshotStore(
            "sessions.json",
            MapSerializer(String.serializer(), AppSession.serializer()),
            emptyMap()
        )
    )

    val history = HistoryRepository(
        Room.databaseBuilder(context, HistoryDatabase::class.java, "history.db").build().dao(),
        scope
    )

    val isLoaded: Boolean
        get() = settings.isLoaded && sessions.store.isLoaded && history.isLoaded

    suspend fun awaitLoaded() {
        settings.awaitLoaded()
        sessions.store.awaitLoaded()
        history.awaitLoaded()
    }

    private fun <T : Any> snapshotStore(name: String, serializer: KSerializer<T>, default: T) =
        SnapshotStore(
            DataStoreFactory.create(
                serializer = JsonSerializer(serializer, default),
                corruptionHandler = ReplaceFileCorruptionHandler { default },
                scope = scope,
                produceFile = { context.dataStoreFile(name) }
            ),
            default,
            scope
        )
}
