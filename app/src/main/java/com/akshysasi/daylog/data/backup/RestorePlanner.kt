package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.JournalEntry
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
    val completionsSkipped: Int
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
        nowMillis: Long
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

        return RestorePlan(
            entriesToInsert = entriesToInsert,
            entriesSkipped = entriesSkipped,
            routinesToInsert = routinesToInsert,
            routineIdMap = routineIdMap,
            completionsToInsert = completionsToInsert,
            completionsSkipped = completionsSkipped
        )
    }
}
