package com.akshysasi.daylog.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A spontaneous thought captured at any moment. Independent of the diary,
 * gratitude and guided reflection responses: no date key, no schedule,
 * multiple entries per day allowed. Timestamps are epoch milliseconds.
 */
@Entity(tableName = "reflections")
data class ReflectionEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String? = null,
    val content: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface ReflectionJournalDao {
    @Query("SELECT * FROM reflections ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<ReflectionEntry>>

    @Query("SELECT COUNT(*) FROM reflections")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM reflections ORDER BY createdAt ASC, id ASC")
    suspend fun getAll(): List<ReflectionEntry>

    @Query("SELECT * FROM reflections WHERE id = :id")
    fun observeById(id: Long): Flow<ReflectionEntry?>

    @Query("SELECT * FROM reflections WHERE id = :id")
    suspend fun getById(id: Long): ReflectionEntry?

    @Query(
        "SELECT * FROM reflections " +
            "WHERE title LIKE '%' || :query || '%' ESCAPE '\\' " +
            "OR content LIKE '%' || :query || '%' ESCAPE '\\' " +
            "ORDER BY createdAt DESC, id DESC"
    )
    fun search(query: String): Flow<List<ReflectionEntry>>

    @Insert
    suspend fun insert(entry: ReflectionEntry): Long

    @androidx.room.Update
    suspend fun update(entry: ReflectionEntry)

    @Query("DELETE FROM reflections WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM reflections")
    suspend fun deleteAll()
}
