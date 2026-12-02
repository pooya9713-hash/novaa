package com.nova.assistant.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "commands")
data class CustomCommand(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phrase: String,
    val type: String,          // SMS | CALL | OPEN_APP
    val contact: String = "",  // contact name or app name
    val text: String = "",
    val enabled: Boolean = true,
)

@Entity(tableName = "history")
data class HistoryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long,
    val kind: String,
    val detail: String,
)

@Dao
interface CommandDao {
    @Query("SELECT * FROM commands ORDER BY id DESC") fun all(): Flow<List<CustomCommand>>
    @Query("SELECT * FROM commands WHERE enabled = 1") suspend fun enabled(): List<CustomCommand>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(c: CustomCommand)
    @Delete suspend fun delete(c: CustomCommand)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY time DESC LIMIT 200") fun all(): Flow<List<HistoryEntry>>
    @Insert suspend fun insert(h: HistoryEntry)
    @Query("DELETE FROM history") suspend fun clear()
}

@Database(entities = [CustomCommand::class, HistoryEntry::class], version = 1, exportSchema = false)
abstract class NovaDb : RoomDatabase() {
    abstract fun commands(): CommandDao
    abstract fun history(): HistoryDao
}
