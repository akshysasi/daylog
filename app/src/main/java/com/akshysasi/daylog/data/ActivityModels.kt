package com.akshysasi.daylog.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One gratitude entry per date (unique index on date). Emotional score is the "after" score. */
@Entity(tableName = "gratitude_entries", indices = [Index(value = ["date"], unique = true)])
data class GratitudeEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val promptId: String,
    val promptText: String,
    val responseText: String,
    val emotionalScore: Int? = null,
    val emotionalScoreAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "dreams")
data class DreamEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val date: String,
    val emotions: String = "",
    val tags: String = "",
    val interpretation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "music_entries")
data class MusicEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val artist: String,
    val album: String? = null,
    val artworkUrl: String? = null,
    val date: String,
    val emotionalScore: Int? = null,
    val feeling: String? = null,
    val notes: String = "",
    val favourite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vocabulary_entries")
data class VocabularyEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val definition: String,
    val exampleSentence: String? = null,
    val language: String = "English",
    val pronunciation: String? = null,
    val notes: String = "",
    val favourite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Favourite flag and/or a personal reflection for a bundled wisdom entry. */
@Entity(tableName = "wisdom_bookmarks", indices = [Index(value = ["wisdomId"], unique = true)])
data class WisdomBookmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wisdomId: String,
    val reflectionText: String? = null,
    val isFavourite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "person_reflections",
    indices = [Index(value = ["personId", "weekStartDate"], unique = true)]
)
data class PersonReflection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: String,
    val weekStartDate: String,
    val reflectionText: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface GratitudeDao {
    @Query("SELECT * FROM gratitude_entries ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<GratitudeEntry>>

    @Query("SELECT * FROM gratitude_entries ORDER BY date, id")
    suspend fun getAll(): List<GratitudeEntry>

    @Query("SELECT * FROM gratitude_entries WHERE date = :date")
    fun observeForDate(date: String): Flow<GratitudeEntry?>

    @Query("SELECT * FROM gratitude_entries WHERE date = :date")
    suspend fun getForDate(date: String): GratitudeEntry?

    @Insert
    suspend fun insert(entry: GratitudeEntry): Long

    @Update
    suspend fun update(entry: GratitudeEntry)

    @Query("DELETE FROM gratitude_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM gratitude_entries")
    suspend fun deleteAll()
}

@Dao
interface DreamDao {
    @Query("SELECT * FROM dreams ORDER BY date DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<DreamEntry>>

    @Query("SELECT * FROM dreams ORDER BY date, createdAt, id")
    suspend fun getAll(): List<DreamEntry>

    @Insert
    suspend fun insert(entry: DreamEntry): Long

    @Update
    suspend fun update(entry: DreamEntry)

    @Query("DELETE FROM dreams WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM dreams")
    suspend fun deleteAll()
}

@Dao
interface MusicDao {
    @Query("SELECT * FROM music_entries ORDER BY date DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<MusicEntry>>

    @Query("SELECT * FROM music_entries ORDER BY date, createdAt, id")
    suspend fun getAll(): List<MusicEntry>

    @Insert
    suspend fun insert(entry: MusicEntry): Long

    @Update
    suspend fun update(entry: MusicEntry)

    @Query("DELETE FROM music_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM music_entries")
    suspend fun deleteAll()
}

@Dao
interface VocabularyDao {
    @Query("SELECT * FROM vocabulary_entries ORDER BY word COLLATE NOCASE ASC, id ASC")
    fun observeAll(): Flow<List<VocabularyEntry>>

    @Query("SELECT * FROM vocabulary_entries ORDER BY word COLLATE NOCASE ASC, id ASC")
    suspend fun getAll(): List<VocabularyEntry>

    @Insert
    suspend fun insert(entry: VocabularyEntry): Long

    @Update
    suspend fun update(entry: VocabularyEntry)

    @Query("DELETE FROM vocabulary_entries WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM vocabulary_entries")
    suspend fun deleteAll()
}

@Dao
interface WisdomDao {
    @Query("SELECT * FROM wisdom_bookmarks ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<WisdomBookmark>>

    @Query("SELECT * FROM wisdom_bookmarks ORDER BY wisdomId, id")
    suspend fun getAll(): List<WisdomBookmark>

    @Query("SELECT * FROM wisdom_bookmarks WHERE wisdomId = :wisdomId")
    suspend fun getForWisdom(wisdomId: String): WisdomBookmark?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: WisdomBookmark): Long

    @Query("DELETE FROM wisdom_bookmarks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM wisdom_bookmarks")
    suspend fun deleteAll()
}

@Dao
interface PersonDao {
    @Query("SELECT * FROM person_reflections ORDER BY weekStartDate DESC, id DESC")
    fun observeAll(): Flow<List<PersonReflection>>

    @Query("SELECT * FROM person_reflections ORDER BY weekStartDate, id")
    suspend fun getAll(): List<PersonReflection>

    @Query("SELECT * FROM person_reflections WHERE personId = :personId AND weekStartDate = :weekStartDate")
    suspend fun getForWeek(personId: String, weekStartDate: String): PersonReflection?

    @Query("SELECT * FROM person_reflections WHERE personId = :personId AND weekStartDate = :weekStartDate")
    fun observeForWeek(personId: String, weekStartDate: String): Flow<PersonReflection?>

    @Insert
    suspend fun insert(entry: PersonReflection): Long

    @Update
    suspend fun update(entry: PersonReflection)

    @Query("DELETE FROM person_reflections WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM person_reflections")
    suspend fun deleteAll()
}
