package com.akshysasi.daylog.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "journal_entries")
data class JournalEntry(@PrimaryKey val date: String, val text: String, val updatedAt: Long = System.currentTimeMillis())

@Entity(tableName = "routines")
data class Routine(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "routine_completions", primaryKeys = ["routineId", "date"])
data class RoutineCompletion(val routineId: Long, val date: String, val completed: Boolean)

@Dao interface JournalDao {
    @Query("SELECT * FROM journal_entries WHERE date = :date") fun observe(date: String): Flow<JournalEntry?>
    @Query("SELECT * FROM journal_entries ORDER BY date DESC") fun observeAll(): Flow<List<JournalEntry>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(entry: JournalEntry)
    @Query("DELETE FROM journal_entries WHERE date = :date") suspend fun delete(date: String)
}

@Dao interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY createdAt, id") fun observeAll(): Flow<List<Routine>>
    @Query("SELECT * FROM routine_completions WHERE date = :date") fun observeCompletions(date: String): Flow<List<RoutineCompletion>>
    @Insert suspend fun add(routine: Routine)
    @Query("UPDATE routines SET title = :title WHERE id = :id") suspend fun updateTitle(id: Long, title: String)
    @Query("DELETE FROM routines WHERE id = :id") suspend fun deleteRoutine(id: Long)
    @Query("DELETE FROM routine_completions WHERE routineId = :routineId") suspend fun deleteCompletionsFor(routineId: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setCompletion(completion: RoutineCompletion)
}

@Database(entities = [JournalEntry::class, Routine::class, RoutineCompletion::class], version = 1, exportSchema = false)
abstract class DaylogDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
    abstract fun routineDao(): RoutineDao
    companion object {
        @Volatile private var instance: DaylogDatabase? = null
        fun get(context: android.content.Context): DaylogDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DaylogDatabase::class.java, "daylog.db").build().also { instance = it }
        }
    }
}
