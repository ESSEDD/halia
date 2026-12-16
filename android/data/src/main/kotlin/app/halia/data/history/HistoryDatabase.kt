package app.halia.data.history

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction

/** One event. All kinds share the table, so a new kind needs no migration. */
@Entity(tableName = "event", indices = [Index("at_ms")])
internal data class EventRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("at_ms") val atMs: Long,
    /** Package name. */
    val app: String,
    /** One of [EventFormat]'s kinds. */
    val kind: String,
    /** What was blocked or what had stopped the user, depending on [kind]. */
    val detail: String? = null,
    /** Seconds of use or minutes granted, depending on [kind]. */
    val amount: Int? = null
)

/** Time used in the events that are no longer kept, so the total since the start stays whole. */
@Entity(tableName = "archived_usage")
internal data class ArchivedUsageRow(@PrimaryKey val app: String, val seconds: Int)

/** When recording started. A single row. */
@Entity(tableName = "recording")
internal data class RecordingRow(
    @ColumnInfo("since_ms") val sinceMs: Long,
    @PrimaryKey val id: Int = 0
)

@Dao
internal interface HistoryDao {

    @Insert
    suspend fun insert(event: EventRow)

    @Query("SELECT * FROM event")
    suspend fun events(): List<EventRow>

    @Query("SELECT * FROM archived_usage")
    suspend fun archivedUsage(): List<ArchivedUsageRow>

    @Query("SELECT since_ms FROM recording")
    suspend fun sinceMs(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(recording: RecordingRow)

    /** Deletes the events before [cutoffMs], keeping the time used in each app. */
    @Transaction
    suspend fun archiveBefore(cutoffMs: Long) {
        addToArchivedUsage(cutoffMs)
        deleteEventsBefore(cutoffMs)
    }

    /** Forgets everything and starts recording at [sinceMs]. */
    @Transaction
    suspend fun startOver(sinceMs: Long) {
        deleteEventsBefore(Long.MAX_VALUE)
        deleteArchivedUsage()
        insert(RecordingRow(sinceMs))
    }

    @Query(
        """
        INSERT OR REPLACE INTO archived_usage (app, seconds)
        SELECT event.app, SUM(event.amount) + IFNULL(MAX(archived.seconds), 0)
        FROM event LEFT JOIN archived_usage AS archived ON archived.app = event.app
        WHERE event.kind = '${EventFormat.USAGE}' AND event.at_ms < :cutoffMs
        GROUP BY event.app
        """
    )
    suspend fun addToArchivedUsage(cutoffMs: Long)

    @Query("DELETE FROM event WHERE at_ms < :cutoffMs")
    suspend fun deleteEventsBefore(cutoffMs: Long)

    @Query("DELETE FROM archived_usage")
    suspend fun deleteArchivedUsage()
}

@Database(
    entities = [EventRow::class, ArchivedUsageRow::class, RecordingRow::class],
    version = 1
)
internal abstract class HistoryDatabase : RoomDatabase() {
    abstract fun dao(): HistoryDao
}
