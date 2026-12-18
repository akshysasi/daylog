package com.akshysasi.daylog

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.backup.BackupData
import com.akshysasi.daylog.data.backup.BackupGoal
import com.akshysasi.daylog.data.backup.BackupGoalRoutineLink
import com.akshysasi.daylog.data.backup.BackupJournalEntry
import com.akshysasi.daylog.data.backup.BackupReflectionResponse
import com.akshysasi.daylog.data.backup.BackupRoutine
import com.akshysasi.daylog.data.backup.BackupRoutineCompletion
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import com.akshysasi.daylog.data.backup.RestorePlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RestorePlannerTest {

    private fun backup(
        entries: List<BackupJournalEntry> = emptyList(),
        routines: List<BackupRoutine> = emptyList(),
        completions: List<BackupRoutineCompletion> = emptyList(),
        reflections: List<BackupReflectionResponse> = emptyList(),
        goals: List<BackupGoal> = emptyList(),
        links: List<BackupGoalRoutineLink> = emptyList()
    ) = DaylogBackupFile(
        app = "Daylog", backupVersion = 1, createdAt = "2026-12-17T16:00:00", encrypted = false,
        data = BackupData(
            journalEntries = entries, routines = routines, routineCompletions = completions,
            reflectionResponses = reflections, goals = goals, goalRoutineLinks = links
        )
    )

    @Test
    fun `merge inserts only new journal dates and preserves existing`() {
        val existing = listOf(JournalEntry(date = "2026-12-16", text = "original", updatedAt = 5L))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backup(entries = listOf(
                BackupJournalEntry(date = "2026-12-16", text = "backup copy", updatedAt = 9L),
                BackupJournalEntry(date = "2026-12-15", text = "older", updatedAt = 3L)
            )),
            existing, emptyList(), emptyList(), nowMillis = 1000L
        )
        assertEquals(listOf("2026-12-15"), plan.entriesToInsert.map { it.date })
        assertEquals(1, plan.entriesSkipped)
    }

    @Test
    fun `merge keeps a free routine id and maps completions to it`() {
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backup(
                routines = listOf(BackupRoutine(id = 7L, title = "Read", createdAt = 50L)),
                completions = listOf(BackupRoutineCompletion(routineId = 7L, date = "2026-12-16", completed = true))
            ),
            emptyList(), listOf(Routine(id = 1L, title = "Walk", createdAt = 10L)), emptyList(), nowMillis = 0L
        )
        assertEquals(mapOf(7L to 7L), plan.routineIdMap)
        assertEquals(listOf(7L), plan.routinesToInsert.map { it.id })
        assertEquals(listOf(7L), plan.completionsToInsert.map { it.routineId })
    }

    @Test
    fun `merge remaps a colliding routine id to a fresh id`() {
        val existing = listOf(Routine(id = 1L, title = "Walk", createdAt = 10L))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backup(
                routines = listOf(BackupRoutine(id = 1L, title = "Read", createdAt = 20L)),
                completions = listOf(BackupRoutineCompletion(routineId = 1L, date = "2026-12-16", completed = true))
            ),
            emptyList(), existing, emptyList(), nowMillis = 0L
        )
        assertEquals(mapOf(1L to 2L), plan.routineIdMap)
        assertEquals(listOf(2L), plan.routinesToInsert.map { it.id })
        assertEquals("Read", plan.routinesToInsert[0].title)
        assertEquals(listOf(2L), plan.completionsToInsert.map { it.routineId })
    }

    @Test
    fun `merge deduplicates the same routine by title and creation time`() {
        val existing = listOf(Routine(id = 3L, title = "Read", createdAt = 20L))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backup(
                routines = listOf(BackupRoutine(id = 9L, title = "Read", createdAt = 20L)),
                completions = listOf(BackupRoutineCompletion(routineId = 9L, date = "2026-12-16", completed = true))
            ),
            emptyList(), existing, emptyList(), nowMillis = 0L
        )
        assertEquals(mapOf(9L to 3L), plan.routineIdMap)
        assertTrue(plan.routinesToInsert.isEmpty())
        assertEquals(listOf(3L), plan.completionsToInsert.map { it.routineId })
    }

    @Test
    fun `merge skips completion records that already exist locally`() {
        val existingRoutines = listOf(Routine(id = 1L, title = "Walk", createdAt = 10L))
        val existingCompletions = listOf(RoutineCompletion(routineId = 1L, date = "2026-12-16", completed = true))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backup(
                routines = listOf(BackupRoutine(id = 1L, title = "Walk", createdAt = 10L)),
                completions = listOf(
                    BackupRoutineCompletion(routineId = 1L, date = "2026-12-16", completed = false),
                    BackupRoutineCompletion(routineId = 1L, date = "2026-12-15", completed = true)
                )
            ),
            emptyList(), existingRoutines, existingCompletions, nowMillis = 0L
        )
        assertEquals(listOf("2026-12-15"), plan.completionsToInsert.map { it.date })
        assertEquals(1, plan.completionsSkipped)
    }

    @Test
    fun `replace inserts everything with identity mapping ignoring existing rows`() {
        val existingEntries = listOf(JournalEntry(date = "2026-12-16", text = "old", updatedAt = 1L))
        val existingRoutines = listOf(Routine(id = 5L, title = "Old", createdAt = 1L))
        val plan = RestorePlanner.plan(
            RestoreMode.REPLACE,
            backup(
                entries = listOf(BackupJournalEntry(date = "2026-12-16", text = "from backup", updatedAt = 9L)),
                routines = listOf(BackupRoutine(id = 5L, title = "Old", createdAt = 1L)),
                completions = listOf(BackupRoutineCompletion(routineId = 5L, date = "2026-12-16", completed = true))
            ),
            existingEntries, existingRoutines,
            listOf(RoutineCompletion(routineId = 5L, date = "2026-12-16", completed = false)),
            nowMillis = 0L
        )
        assertEquals(listOf("2026-12-16"), plan.entriesToInsert.map { it.date })
        assertEquals(0, plan.entriesSkipped)
        assertEquals(mapOf(5L to 5L), plan.routineIdMap)
        assertEquals(1, plan.completionsToInsert.size)
        assertEquals(0, plan.completionsSkipped)
    }

    @Test
    fun `merge inserts new reflections and goals with remapped links`() {
        val existingRoutines = listOf(Routine(id = 1L, title = "Walk", createdAt = 10L))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backup(
                routines = listOf(BackupRoutine(id = 1L, title = "Read", createdAt = 20L)),
                reflections = listOf(
                    BackupReflectionResponse(id = 5L, date = "2026-12-16", promptId = "p01", promptText = "Happy?", category = "Gratitude", responseText = "yes", createdAt = 1L, updatedAt = 2L)
                ),
                goals = listOf(
                    BackupGoal(id = 3L, title = "Fitness", description = "", category = "HEALTH", createdAt = 10L, progressType = "ROUTINE", status = "ACTIVE")
                ),
                links = listOf(BackupGoalRoutineLink(goalId = 3L, routineId = 1L))
            ),
            emptyList(), existingRoutines, emptyList(), nowMillis = 100L,
            existingReflections = listOf(
                com.akshysasi.daylog.data.ReflectionResponse(id = 5L, date = "2026-12-15", promptId = "p02", promptText = "Grateful?", category = "Gratitude", responseText = "old")
            )
        )
        // reflection id 5 already exists locally -> skipped in merge
        assertTrue(plan.reflectionsToInsert.isEmpty())
        assertEquals(1, plan.reflectionsSkipped)
        assertEquals(listOf(3L), plan.goalsToInsert.map { it.id })
        // routine 1 collided (Walk vs Read) -> remapped to fresh id 2; link follows
        assertEquals(listOf(3L to 2L), plan.linksToInsert.map { it.goalId to it.routineId })
    }

    @Test
    fun `replace inserts reflections goals and links`() {
        val plan = RestorePlanner.plan(
            RestoreMode.REPLACE,
            backup(
                routines = listOf(BackupRoutine(id = 4L, title = "Walk", createdAt = 10L)),
                reflections = listOf(
                    BackupReflectionResponse(id = 5L, date = "2026-12-16", promptId = "p01", promptText = "Happy?", category = "Gratitude", responseText = "yes", createdAt = 1L, updatedAt = 2L)
                ),
                goals = listOf(
                    BackupGoal(id = 3L, title = "Fitness", description = "", category = "HEALTH", createdAt = 10L, progressType = "ROUTINE", status = "ACTIVE")
                ),
                links = listOf(BackupGoalRoutineLink(goalId = 3L, routineId = 4L))
            ),
            listOf(JournalEntry(date = "2026-12-16", text = "old", updatedAt = 1L)),
            listOf(Routine(id = 9L, title = "Old", createdAt = 1L)),
            emptyList(), nowMillis = 100L,
            existingReflections = listOf(
                com.akshysasi.daylog.data.ReflectionResponse(id = 5L, date = "2026-12-15", promptId = "p02", promptText = "Grateful?", category = "Gratitude", responseText = "old")
            ),
            existingGoals = listOf(
                com.akshysasi.daylog.data.Goal(id = 3L, title = "Old goal", category = "OTHER", progressType = "MANUAL")
            )
        )
        assertEquals(listOf(5L), plan.reflectionsToInsert.map { it.id })
        assertEquals(listOf(3L), plan.goalsToInsert.map { it.id })
        assertEquals(listOf(3L to 4L), plan.linksToInsert.map { it.goalId to it.routineId })
    }
}
