package com.akshysasi.daylog.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

enum class GoalCategory(val label: String) {
    PERSONAL("Personal"),
    LEARNING("Learning"),
    HEALTH("Health and Fitness"),
    CAREER("Career"),
    CREATIVE("Creative"),
    OTHER("Other");

    companion object {
        fun fromName(name: String?): GoalCategory? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

enum class GoalStatus { ACTIVE, COMPLETED }

enum class GoalProgressType { MANUAL, ROUTINE }

@Entity(tableName = "goals")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val category: String,
    val createdAt: Long = System.currentTimeMillis(),
    val targetDate: String? = null,
    val progressType: String,
    val manualTarget: Int? = null,
    val manualCurrent: Int = 0,
    val status: String = GoalStatus.ACTIVE.name,
    val completedAt: Long? = null
)

@Entity(tableName = "goal_routines", primaryKeys = ["goalId", "routineId"])
data class GoalRoutineLink(val goalId: Long, val routineId: Long)

@Entity(tableName = "reflection_responses")
data class ReflectionResponse(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val promptId: String,
    val promptText: String,
    val category: String,
    val responseText: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface GoalDao {
    @Query(
        "SELECT * FROM goals ORDER BY CASE status WHEN 'ACTIVE' THEN 0 ELSE 1 END, createdAt DESC, id DESC"
    )
    fun observeAll(): Flow<List<Goal>>

    @Query("SELECT * FROM goals ORDER BY createdAt, id")
    suspend fun getAll(): List<Goal>

    @Query("SELECT * FROM goals WHERE id = :id")
    suspend fun getById(id: Long): Goal?

    @Insert
    suspend fun insertGoal(goal: Goal): Long

    @Update
    suspend fun updateGoal(goal: Goal)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoal(id: Long)

    @Query("DELETE FROM goals")
    suspend fun deleteAllGoals()

    @Query("SELECT * FROM goal_routines")
    fun observeAllLinks(): Flow<List<GoalRoutineLink>>

    @Query("SELECT * FROM goal_routines")
    suspend fun getAllLinks(): List<GoalRoutineLink>

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun insertLink(link: GoalRoutineLink)

    @Query("DELETE FROM goal_routines WHERE goalId = :goalId AND routineId = :routineId")
    suspend fun deleteLink(goalId: Long, routineId: Long)

    @Query("DELETE FROM goal_routines WHERE goalId = :goalId")
    suspend fun deleteLinksForGoal(goalId: Long)

    @Query("DELETE FROM goal_routines WHERE routineId = :routineId")
    suspend fun deleteLinksForRoutine(routineId: Long)

    @Query("DELETE FROM goal_routines")
    suspend fun deleteAllLinks()
}

@Dao
interface ReflectionDao {
    @Query("SELECT * FROM reflection_responses WHERE date = :date ORDER BY createdAt, id")
    fun observeForDate(date: String): Flow<List<ReflectionResponse>>

    @Query("SELECT * FROM reflection_responses ORDER BY date DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<ReflectionResponse>>

    @Query("SELECT * FROM reflection_responses ORDER BY date, createdAt, id")
    suspend fun getAll(): List<ReflectionResponse>

    @Insert
    suspend fun insertReflection(response: ReflectionResponse): Long

    @Update
    suspend fun updateReflection(response: ReflectionResponse)

    @Query("DELETE FROM reflection_responses WHERE id = :id")
    suspend fun deleteReflection(id: Long)

    @Query("DELETE FROM reflection_responses")
    suspend fun deleteAllReflections()
}
