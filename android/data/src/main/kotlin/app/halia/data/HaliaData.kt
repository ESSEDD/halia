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
import app.halia.data.settings.AppSettings
import app.halia.data.settings.Settings
import app.halia.data.settings.withGoalPerApp
import app.halia.data.settings.withoutKnownAsAdded
import app.halia.domain.usage.HaliaDay
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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

    /** Everything is read and, the first time after an update, brought up to date. */
    private val loading = scope.launch {
        settings.awaitLoaded()
        sessions.store.awaitLoaded()
        history.awaitLoaded()
        if (settings.value.customApps.any { it.packageName in AppSettings.BUILT_IN }) {
            settings.update { it.withoutKnownAsAdded() }
        }
        if (settings.value.dailyGoalMinutes != null) {
            settings.update { it.withGoalPerApp(lastWeekSeconds()) }
        }
    }

    val isLoaded: Boolean get() = loading.isCompleted

    suspend fun awaitLoaded() = loading.join()

    private fun lastWeekSeconds(): Map<String, Int> {
        val zone = ZoneId.systemDefault()
        val today = HaliaDay.of(System.currentTimeMillis(), zone)
        return history.value.days(today.minusDays(DAYS_IN_A_WEEK - 1), today, zone)
            .flatMap { it.apps.entries }
            .groupBy({ it.key }, { it.value.usageSeconds })
            .mapValues { it.value.sum() }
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

    private companion object {
        const val DAYS_IN_A_WEEK = 7L
    }
}
