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

/** A user-added person. Contributions/research topics are stored one per line. */
@Entity(tableName = "custom_people")
data class CustomPerson(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val biography: String = "",
    val field: String = "",
    val contributions: String = "",
    val admiration: String = "",
    val researchTopics: String = "",
    val imageUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    /** Stable selection key used everywhere else ("custom:<id>"). */
    val personKey: String get() = "custom:$id"
}

/** The user-chosen person for one week. Never auto-assigned; one row per week at most. */
@Entity(tableName = "person_selections", indices = [Index(value = ["weekStartDate"], unique = true)])
data class PersonSelection(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personKey: String,
    val weekStartDate: String,
    val selectedAt: Long = System.currentTimeMillis(),
    val source: String // "BUNDLED" or "CUSTOM"
)

@Dao
interface CustomPersonDao {
    @Query("SELECT * FROM custom_people ORDER BY name COLLATE NOCASE ASC, id ASC")
    fun observeAll(): Flow<List<CustomPerson>>

    @Query("SELECT * FROM custom_people ORDER BY name COLLATE NOCASE ASC, id ASC")
    suspend fun getAll(): List<CustomPerson>

    @Query("SELECT * FROM custom_people WHERE id = :id")
    suspend fun getById(id: Long): CustomPerson?

    @Insert
    suspend fun insert(person: CustomPerson): Long

    @Update
    suspend fun update(person: CustomPerson)

    @Query("DELETE FROM custom_people WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM custom_people")
    suspend fun deleteAll()
}

@Dao
interface PersonSelectionDao {
    @Query("SELECT * FROM person_selections ORDER BY weekStartDate DESC, id DESC")
    fun observeAll(): Flow<List<PersonSelection>>

    @Query("SELECT * FROM person_selections ORDER BY weekStartDate, id")
    suspend fun getAll(): List<PersonSelection>

    @Query("SELECT * FROM person_selections WHERE weekStartDate = :weekStartDate")
    fun observeForWeek(weekStartDate: String): Flow<PersonSelection?>

    @Query("SELECT * FROM person_selections WHERE weekStartDate = :weekStartDate")
    suspend fun getForWeek(weekStartDate: String): PersonSelection?

    /** Replace-on-conflict keyed by the unique week index: re-selecting a week replaces its row. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSelection(selection: PersonSelection): Long

    @Query("DELETE FROM person_selections WHERE weekStartDate = :weekStartDate")
    suspend fun deleteForWeek(weekStartDate: String)

    @Query("DELETE FROM person_selections WHERE personKey = :personKey")
    suspend fun deleteForPerson(personKey: String)

    @Query("DELETE FROM person_selections")
    suspend fun deleteAll()
}
