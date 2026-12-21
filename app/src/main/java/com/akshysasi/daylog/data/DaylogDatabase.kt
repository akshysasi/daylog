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
    val mood: String? = null,
    val emotionalScore: Int? = null,
    val emotionalScoreAt: Long? = null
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

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // v0.5: personal goals, goal-routine links and guided reflection
        // responses. New tables only; every existing row is untouched.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `targetDate` TEXT, `progressType` TEXT NOT NULL, " +
                "`manualTarget` INTEGER, `manualCurrent` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                "`completedAt` INTEGER)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal_routines` (`goalId` INTEGER NOT NULL, " +
                "`routineId` INTEGER NOT NULL, PRIMARY KEY(`goalId`, `routineId`))"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reflection_responses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` TEXT NOT NULL, `promptId` TEXT NOT NULL, `promptText` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `responseText` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)"
        )
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // v0.6: diary emotional score (nullable; existing entries keep null)
        // plus gratitude, dreams, music, vocabulary, wisdom and person tables.
        // New tables only except the two nullable ALTERs; existing rows untouched.
        db.execSQL("ALTER TABLE journal_entries ADD COLUMN emotionalScore INTEGER")
        db.execSQL("ALTER TABLE journal_entries ADD COLUMN emotionalScoreAt INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `gratitude_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`date` TEXT NOT NULL, `promptId` TEXT NOT NULL, `promptText` TEXT NOT NULL, " +
                "`responseText` TEXT NOT NULL, `emotionalScore` INTEGER, `emotionalScoreAt` INTEGER, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_gratitude_entries_date` ON `gratitude_entries` (`date`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `dreams` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `description` TEXT NOT NULL, `date` TEXT NOT NULL, " +
                "`emotions` TEXT NOT NULL, `tags` TEXT NOT NULL, `interpretation` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `music_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT, `artworkUrl` TEXT, " +
                "`date` TEXT NOT NULL, `emotionalScore` INTEGER, `feeling` TEXT, `notes` TEXT NOT NULL, " +
                "`favourite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `vocabulary_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`word` TEXT NOT NULL, `definition` TEXT NOT NULL, `exampleSentence` TEXT, " +
                "`language` TEXT NOT NULL, `pronunciation` TEXT, `notes` TEXT NOT NULL, " +
                "`favourite` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `wisdom_bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`wisdomId` TEXT NOT NULL, `reflectionText` TEXT, `isFavourite` INTEGER NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_wisdom_bookmarks_wisdomId` ON `wisdom_bookmarks` (`wisdomId`)")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `person_reflections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`personId` TEXT NOT NULL, `weekStartDate` TEXT NOT NULL, `reflectionText` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_person_reflections_personId_weekStartDate` " +
                "ON `person_reflections` (`personId`, `weekStartDate`)"
        )
    }
}

private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // v0.7 (SOHO): user-chosen weekly person selections + custom people.
        // New tables only; existing person reflections are preserved untouched
        // and no historical selections are invented.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `custom_people` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `biography` TEXT NOT NULL, `field` TEXT NOT NULL, " +
                "`contributions` TEXT NOT NULL, `admiration` TEXT NOT NULL, `researchTopics` TEXT NOT NULL, " +
                "`imageUrl` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `person_selections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`personKey` TEXT NOT NULL, `weekStartDate` TEXT NOT NULL, " +
                "`selectedAt` INTEGER NOT NULL, `source` TEXT NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_person_selections_weekStartDate` " +
                "ON `person_selections` (`weekStartDate`)"
        )
    }
}

private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // Reflections (spontaneous thought journal): new table only.
        // No existing table is altered and no data is rewritten.
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `reflections` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT, `content` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, " +
                "`updatedAt` INTEGER NOT NULL)"
        )
    }
}

@Database(
    entities = [
        JournalEntry::class,
        Routine::class,
        RoutineCompletion::class,
        Goal::class,
        GoalRoutineLink::class,
        ReflectionResponse::class,
        GratitudeEntry::class,
        DreamEntry::class,
        MusicEntry::class,
        VocabularyEntry::class,
        WisdomBookmark::class,
        PersonReflection::class,
        CustomPerson::class,
        PersonSelection::class,
        ReflectionEntry::class
    ],
    version = 6,
    exportSchema = false
)
abstract class DaylogDatabase : RoomDatabase() {
    abstract fun journalDao(): JournalDao
    abstract fun routineDao(): RoutineDao
    abstract fun goalDao(): GoalDao
    abstract fun reflectionDao(): ReflectionDao
    abstract fun gratitudeDao(): GratitudeDao
    abstract fun dreamDao(): DreamDao
    abstract fun musicDao(): MusicDao
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun wisdomDao(): WisdomDao
    abstract fun personDao(): PersonDao
    abstract fun customPersonDao(): CustomPersonDao
    abstract fun personSelectionDao(): PersonSelectionDao
    abstract fun reflectionJournalDao(): ReflectionJournalDao
    companion object {
        @Volatile private var instance: DaylogDatabase? = null
        fun get(context: android.content.Context): DaylogDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, DaylogDatabase::class.java, "daylog.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build().also { instance = it }
        }
    }
}
