package com.akshysasi.daylog.data

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "journal_entries")
data class JournalEntry(
    @PrimaryKey val date: String,
    val text: String,
    val updatedAt: Long = System.currentTimeMillis(),
    val mood: String? = null
)

@Entity(tableName = "routines")
data class Routine(@PrimaryKey(autoGenerate = true) val id: Long = 0, val title: String, val createdAt: Long = System.currentTimeMillis())

@Entity(tableName = "routine_completions", primaryKeys = ["routineId", "date"])
data class RoutineCompletion(val routineId: Long, val date: String, val completed: Boolean)

@Dao interface JournalDao {
    @Query("SELECT * FROM journal_entries WHERE date = :date") fun observe(date: String): Flow<JournalEntry?>
    @Query("SELECT * FROM journal_entries ORDER BY date DESC") fun observeAll(): Flow<List<JournalEntry>>
    @Query("SELECT * FROM journal_entries ORDER BY date DESC") suspend fun getAll(): List<JournalEntry>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun save(entry: JournalEntry)
    @Query("DELETE FROM journal_entries WHERE date = :date") suspend fun delete(date: String)
    @Query("DELETE FROM journal_entries") suspend fun deleteAll()
    @Query(
        "SELECT * FROM journal_entries " +
            "WHERE (text LIKE '%' || :query || '%' ESCAPE '\\' " +
            "OR date LIKE '%' || :query || '%' ESCAPE '\\' " +
            "OR mood LIKE '%' || :query || '%' ESCAPE '\\') " +
            "AND (:fromDate IS NULL OR date >= :fromDate) " +
            "AND (:toDate IS NULL OR date <= :toDate) " +
            "AND (:mood IS NULL OR mood = :mood) " +
            "ORDER BY date DESC"
    )
    fun search(query: String, fromDate: String?, toDate: String?, mood: String?): Flow<List<JournalEntry>>
}

@Dao interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY createdAt, id") fun observeAll(): Flow<List<Routine>>
    @Query("SELECT * FROM routine_completions WHERE date = :date") fun observeCompletions(date: String): Flow<List<RoutineCompletion>>
    @Insert suspend fun add(routine: Routine)
    @Query("UPDATE routines SET title = :title WHERE id = :id") suspend fun updateTitle(id: Long, title: String)
    @Query("DELETE FROM routines WHERE id = :id") suspend fun deleteRoutine(id: Long)
    @Query("DELETE FROM routine_completions WHERE routineId = :routineId") suspend fun deleteCompletionsFor(routineId: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setCompletion(completion: RoutineCompletion)
    @Query("SELECT * FROM routine_completions") fun observeAllCompletions(): Flow<List<RoutineCompletion>>
    @Query("SELECT * FROM routines ORDER BY createdAt, id") suspend fun getAllRoutines(): List<Routine>
    @Query("SELECT * FROM routine_completions") suspend fun getAllCompletions(): List<RoutineCompletion>
    @Insert suspend fun insertRoutine(routine: Routine): Long
    @Query("DELETE FROM routine_completions") suspend fun deleteAllCompletions()
    @Query("DELETE FROM routines") suspend fun deleteAllRoutines()
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // v0.3: optional mood on journal entries. Nullable column, so every
        // existing row stays valid with a null mood. No data is rewritten.
        db.execSQL("ALTER TABLE journal_entries ADD COLUMN mood TEXT")
    }
}

@Database(entities = [JournalEntry::class, Routine::class, RoutineCompletion::class], version = 2, exportSchema = false)
abstract class DaylogDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
    abstract fun routineDao(): RoutineDao
    companion object {
        @Volatile private var instance: DaylogDatabase? = null
        fun get(context: android.content.Context): DaylogDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DaylogDatabase::class.java, "daylog.db")
                .addMigrations(MIGRATION_1_2)
                .build().also { instance = it }
        }
    }
}
