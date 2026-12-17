package com.akshysasi.daylog

import com.akshysasi.daylog.data.backup.BackupData
import com.akshysasi.daylog.data.backup.BackupJournalEntry
import com.akshysasi.daylog.data.backup.BackupRoutine
import com.akshysasi.daylog.data.backup.BackupRoutineCompletion
import com.akshysasi.daylog.data.backup.BackupSettings
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.BackupValidator
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupValidatorTest {

    private fun validBackup(): DaylogBackupFile = DaylogBackupFile(
        app = "Daylog",
        backupVersion = 1,
        createdAt = "2026-12-17T16:00:00",
        encrypted = false,
        data = BackupData(
            journalEntries = listOf(
                BackupJournalEntry(date = "2026-12-16", text = "hello", updatedAt = 1L, mood = "GOOD"),
                BackupJournalEntry(date = "2026-12-15", text = "no mood", updatedAt = 2L, mood = null)
            ),
            routines = listOf(BackupRoutine(id = 1L, title = "Walk", createdAt = 10L)),
            routineCompletions = listOf(BackupRoutineCompletion(routineId = 1L, date = "2026-12-16", completed = true)),
            settings = BackupSettings(themeName = "NOIR", journalReminderHour = 20)
        )
    )

    private fun errorsOf(backup: DaylogBackupFile): List<String> =
        (BackupValidator.validate(backup) as BackupValidation.Invalid).errors

    @Test
    fun `valid backup passes with a preview`() {
        val result = BackupValidator.validate(validBackup())
        assertTrue(result is BackupValidation.Valid)
        val valid = result as BackupValidation.Valid
        assertEqualsCount(valid.preview.journalEntryCount, 2)
        assertEqualsCount(valid.preview.routineCount, 1)
        assertEqualsCount(valid.preview.completionCount, 1)
        assertTrue(valid.preview.settingsIncluded)
    }

    private fun assertEqualsCount(actual: Int, expected: Int) =
        org.junit.Assert.assertEquals(expected, actual)

    @Test
    fun `invalid json is rejected`() {
        val result = BackupValidator.validateJson("{broken")
        assertTrue(result is BackupValidation.Invalid)
    }

    @Test
    fun `unsupported version and wrong app are rejected`() {
        val unsupported = validBackup().apply { backupVersion = 99 }
        assertTrue(errorsOf(unsupported).any { it.contains("Unsupported backup version") })
        val wrongApp = validBackup().apply { app = "OtherApp" }
        assertTrue(errorsOf(wrongApp).any { it.contains("not created by Daylog") })
        val missingVersion = validBackup().apply { backupVersion = null }
        assertTrue(errorsOf(missingVersion).any { it.contains("Missing backup version") })
    }

    @Test
    fun `missing required fields are rejected`() {
        val noData = validBackup().apply { data = null }
        assertTrue(errorsOf(noData).any { it.contains("Missing backup data") })
        val noText = validBackup()
        noText.data!!.journalEntries = listOf(BackupJournalEntry(date = "2026-12-16", text = null))
        assertTrue(errorsOf(noText).any { it.contains("missing its text") })
        val noEntriesList = validBackup()
        noEntriesList.data!!.journalEntries = null
        assertTrue(errorsOf(noEntriesList).any { it.contains("Missing journal entries") })
    }

    @Test
    fun `invalid dates and moods are rejected`() {
        val badDate = validBackup()
        badDate.data!!.journalEntries = listOf(BackupJournalEntry(date = "16-12-2026", text = "x"))
        assertTrue(errorsOf(badDate).any { it.contains("invalid date") })

        val impossibleDate = validBackup()
        impossibleDate.data!!.journalEntries = listOf(BackupJournalEntry(date = "2026-02-30", text = "x"))
        assertTrue(errorsOf(impossibleDate).any { it.contains("invalid date") })

        val badMood = validBackup()
        badMood.data!!.journalEntries = listOf(BackupJournalEntry(date = "2026-12-16", text = "x", mood = "ECSTATIC"))
        assertTrue(errorsOf(badMood).any { it.contains("unknown mood") })
    }

    @Test
    fun `duplicate identifiers are rejected`() {
        val dupEntries = validBackup()
        dupEntries.data!!.journalEntries = listOf(
            BackupJournalEntry(date = "2026-12-16", text = "a"),
            BackupJournalEntry(date = "2026-12-16", text = "b")
        )
        assertTrue(errorsOf(dupEntries).any { it.contains("Duplicate journal entry") })

        val dupRoutines = validBackup()
        dupRoutines.data!!.routines = listOf(
            BackupRoutine(id = 1L, title = "A", createdAt = 1L),
            BackupRoutine(id = 1L, title = "B", createdAt = 2L)
        )
        assertTrue(errorsOf(dupRoutines).any { it.contains("Duplicate routine identifier") })

        val dupCompletions = validBackup()
        dupCompletions.data!!.routineCompletions = listOf(
            BackupRoutineCompletion(routineId = 1L, date = "2026-12-16", completed = true),
            BackupRoutineCompletion(routineId = 1L, date = "2026-12-16", completed = false)
        )
        assertTrue(errorsOf(dupCompletions).any { it.contains("Duplicate completion") })
    }

    @Test
    fun `completions referencing missing routines are rejected`() {
        val orphan = validBackup()
        orphan.data!!.routineCompletions = listOf(BackupRoutineCompletion(routineId = 42L, date = "2026-12-16", completed = true))
        assertTrue(errorsOf(orphan).any { it.contains("unknown routine") })
    }

    @Test
    fun `invalid settings values are rejected`() {
        val badHour = validBackup()
        badHour.data!!.settings = BackupSettings(journalReminderHour = 25)
        assertTrue(errorsOf(badHour).any { it.contains("out of range") })

        val badTheme = validBackup()
        badTheme.data!!.settings = BackupSettings(themeName = "NEON")
        assertTrue(errorsOf(badTheme).any { it.contains("Unknown theme") })
    }
}
