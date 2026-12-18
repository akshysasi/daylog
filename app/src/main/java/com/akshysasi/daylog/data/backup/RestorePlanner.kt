package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.Goal
import com.akshysasi.daylog.data.GoalRoutineLink
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.ReflectionResponse
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion

enum class RestoreMode { MERGE, REPLACE }

data class RestorePlan(
    val entriesToInsert: List<JournalEntry>,
    val entriesSkipped: Int,
    /** Final local routine entities to insert (already carrying their final ids). */
    val routinesToInsert: List<Routine>,
    /** backup routine id -> local routine id to reference in completions. */
    val routineIdMap: Map<Long, Long>,
    val completionsToInsert: List<RoutineCompletion>,
    val completionsSkipped: Int,
    val reflectionsToInsert: List<ReflectionResponse> = emptyList(),
    val reflectionsSkipped: Int = 0,
    val goalsToInsert: List<Goal> = emptyList(),
    val goalsSkipped: Int = 0,
    val linksToInsert: List<GoalRoutineLink> = emptyList()
)

/**
 * Pure restore planning: decides exactly which rows to insert and how backup
 * routine ids map onto local ids, without touching the database. The caller
 * executes the plan inside a single Room transaction.
 *
 * Merge rules:
 * - Journal entries insert only when their date is new locally; existing
 *   entries are preserved (never overwritten).
 * - A backup routine reuses a local row when title+createdAt match (same
 *   routine backed up before), else keeps its id when that id is free, else
 *   is inserted under a fresh id. Completions always follow the mapping.
 * - Completion records insert only when their (routine, date) key is new.
 * Replace rules: everything is inserted as-is (ids preserved) into an
 * emptied database; the caller clears the tables in the same transaction.
 */
object RestorePlanner {

    fun plan(
        mode: RestoreMode,
        backup: DaylogBackupFile,
        existingEntries: List<JournalEntry>,
        existingRoutines: List<Routine>,
        existingCompletions: List<RoutineCompletion>,
        nowMillis: Long,
        existingReflections: List<ReflectionResponse> = emptyList(),
        existingGoals: List<Goal> = emptyList(),
        existingLinks: List<GoalRoutineLink> = emptyList()
    ): RestorePlan {
        val data = checkNotNull(backup.data) { "Backup has no data section." }
        val backupEntries = data.journalEntries.orEmpty().map { it.toEntity(nowMillis) }
        val backupRoutines = data.routines.orEmpty()
        val backupCompletions = data.routineCompletions.orEmpty()

        val effectiveExistingRoutines = if (mode == RestoreMode.REPLACE) emptyList() else existingRoutines
        val effectiveExistingEntries = if (mode == RestoreMode.REPLACE) emptyList() else existingEntries
        val effectiveExistingCompletions = if (mode == RestoreMode.REPLACE) emptyList() else existingCompletions

        // Journal entries
        val existingDates = effectiveExistingEntries.map { it.date }.toSet()
        val entriesToInsert = backupEntries.filter { it.date !in existingDates }
        val entriesSkipped = backupEntries.size - entriesToInsert.size

        // Routine id mapping
        val routineIdMap = mutableMapOf<Long, Long>()
        val routinesToInsert = mutableListOf<Routine>()
        val takenIds = effectiveExistingRoutines.map { it.id }.toMutableSet()
        var nextFreshId = (takenIds.maxOrNull() ?: 0L) + 1

        backupRoutines.forEach { backupRoutine ->
            val backupId = checkNotNull(backupRoutine.id)
            val title = backupRoutine.title.orEmpty()
            val createdAt = backupRoutine.createdAt ?: 0L

            val sameRoutineLocally = effectiveExistingRoutines.firstOrNull {
                it.title == title && it.createdAt == createdAt
            }
            when {
                sameRoutineLocally != null -> {
                    routineIdMap[backupId] = sameRoutineLocally.id
                }
                backupId !in takenIds -> {
                    takenIds.add(backupId)
                    routineIdMap[backupId] = backupId
                    routinesToInsert.add(backupRoutine.toEntity(backupId))
                }
                else -> {
                    while (nextFreshId in takenIds) nextFreshId++
                    takenIds.add(nextFreshId)
                    routineIdMap[backupId] = nextFreshId
                    routinesToInsert.add(backupRoutine.toEntity(nextFreshId))
                    nextFreshId++
                }
            }
        }

        // Completions (remapped, deduplicated against local keys)
        val existingKeys = effectiveExistingCompletions.map { it.routineId to it.date }.toSet()
        val seenKeys = mutableSetOf<Pair<Long, String>>()
        val completionsToInsert = mutableListOf<RoutineCompletion>()
        var completionsSkipped = 0
        backupCompletions.forEach { backupCompletion ->
            val localRoutineId = routineIdMap[backupCompletion.routineId]
            val date = backupCompletion.date
            val completed = backupCompletion.completed
            if (localRoutineId == null || date == null || completed == null) {
                completionsSkipped++
                return@forEach
            }
            val key = localRoutineId to date
            if (key in existingKeys || !seenKeys.add(key)) {
                completionsSkipped++
                return@forEach
            }
            completionsToInsert.add(
                RoutineCompletion(routineId = localRoutineId, date = date, completed = completed)
            )
        }

        // Reflections (v0.5): merge inserts only responses whose id is new locally.
        val effectiveExistingReflections = if (mode == RestoreMode.REPLACE) emptyList() else existingReflections
        val existingReflectionIds = effectiveExistingReflections.map { it.id }.toSet()
        val seenReflectionIds = mutableSetOf<Long>()
        val reflectionsToInsert = mutableListOf<ReflectionResponse>()
        var reflectionsSkipped = 0
        data.reflectionResponses.orEmpty().forEach { backupResponse ->
            val entity = backupResponse.toEntity(nowMillis)
            if (entity.id in existingReflectionIds || !seenReflectionIds.add(entity.id)) {
                reflectionsSkipped++
            } else {
                reflectionsToInsert.add(entity)
            }
        }

        // Goals (v0.5): merge inserts only goals whose id is new locally.
        val effectiveExistingGoals = if (mode == RestoreMode.REPLACE) emptyList() else existingGoals
        val existingGoalIds = effectiveExistingGoals.map { it.id }.toSet()
        val goalsToInsert = mutableListOf<Goal>()
        val insertedGoalIds = mutableSetOf<Long>()
        var goalsSkipped = 0
        data.goals.orEmpty().forEach { backupGoal ->
            val entity = backupGoal.toEntity(nowMillis)
            if (entity.id in existingGoalIds) {
                goalsSkipped++
            } else {
                goalsToInsert.add(entity)
                insertedGoalIds.add(entity.id)
            }
        }

        // Goal-routine links: only for goals inserted by this restore, with
        // routine ids remapped exactly like completions.
        val effectiveExistingLinks = if (mode == RestoreMode.REPLACE) emptyList() else existingLinks
        val existingLinkKeys = effectiveExistingLinks.map { it.goalId to it.routineId }.toSet()
        val seenLinkKeys = mutableSetOf<Pair<Long, Long>>()
        val linksToInsert = mutableListOf<GoalRoutineLink>()
        data.goalRoutineLinks.orEmpty().forEach { backupLink ->
            val goalId = backupLink.goalId
            val mappedRoutineId = routineIdMap[backupLink.routineId]
            if (goalId == null || goalId !in insertedGoalIds || mappedRoutineId == null) return@forEach
            val key = goalId to mappedRoutineId
            if (key in existingLinkKeys || !seenLinkKeys.add(key)) return@forEach
            linksToInsert.add(GoalRoutineLink(goalId = goalId, routineId = mappedRoutineId))
        }

        return RestorePlan(
            entriesToInsert = entriesToInsert,
            entriesSkipped = entriesSkipped,
            routinesToInsert = routinesToInsert,
            routineIdMap = routineIdMap,
            completionsToInsert = completionsToInsert,
            completionsSkipped = completionsSkipped,
            reflectionsToInsert = reflectionsToInsert,
            reflectionsSkipped = reflectionsSkipped,
            goalsToInsert = goalsToInsert,
            goalsSkipped = goalsSkipped,
            linksToInsert = linksToInsert
        )
    }
}
