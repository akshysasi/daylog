package com.akshysasi.daylog

import com.akshysasi.daylog.data.backup.BackupData
import com.akshysasi.daylog.data.backup.BackupJournalEntry
import com.akshysasi.daylog.data.backup.BackupRoutine
import com.akshysasi.daylog.data.backup.BackupRoutineCompletion
import com.akshysasi.daylog.data.backup.BackupSerializer
import com.akshysasi.daylog.data.backup.BackupSettings
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {

    private fun sampleBackup(): DaylogBackupFile = DaylogBackupFile(
        app = "Daylog",
        backupVersion = 1,
        createdAt = "2026-12-17T16:00:00",
        encrypted = false,
        data = BackupData(
            journalEntries = listOf(
                BackupJournalEntry(date = "2026-12-16", text = "Line one\nLine \"two\" with <tags> & sym%bol", updatedAt = 111L, mood = "GOOD"),
                BackupJournalEntry(date = "2026-12-15", text = "ഇന്ന് മലയാളത്തിൽ എഴുതുന്നു\nരണ്ടാം വരി", updatedAt = 222L, mood = null)
            ),
            routines = listOf(
                BackupRoutine(id = 1L, title = "Morning walk", createdAt = 1000L),
                BackupRoutine(id = 2L, title = "Read", createdAt = 2000L)
            ),
            routineCompletions = listOf(
                BackupRoutineCompletion(routineId = 1L, date = "2026-12-16", completed = true),
                BackupRoutineCompletion(routineId = 2L, date = "2026-12-16", completed = false)
            ),
            settings = BackupSettings(
                themeName = "FOREST",
                journalReminderEnabled = true,
                journalReminderHour = 21,
                journalReminderMinute = 30,
                routineReminderEnabled = false,
                routineReminderHour = 18,
                routineReminderMinute = 0
            )
        )
    )

    @Test
    fun `round-trip preserves entries moods routines completions and settings`() {
        val json = BackupSerializer.serialize(sampleBackup())
        val restored = BackupSerializer.deserialize(json)

        assertEquals("Daylog", restored.app)
        assertEquals(1, restored.backupVersion)
        assertEquals(false, restored.encrypted)
        val data = restored.data!!
        assertEquals(2, data.journalEntries!!.size)
        assertEquals("Line one\nLine \"two\" with <tags> & sym%bol", data.journalEntries!![0].text)
        assertEquals("GOOD", data.journalEntries!![0].mood)
        assertEquals(null, data.journalEntries!![1].mood)
        assertEquals("ഇന്ന് മലയാളത്തിൽ എഴുതുന്നു\nരണ്ടാം വരി", data.journalEntries!![1].text)
        assertEquals(listOf(1L, 2L), data.routines!!.map { it.id })
        assertEquals(true, data.routineCompletions!![0].completed)
        assertEquals(false, data.routineCompletions!![1].completed)
        assertEquals("FOREST", data.settings!!.themeName)
        assertEquals(21, data.settings!!.journalReminderHour)
        assertEquals(30, data.settings!!.journalReminderMinute)
    }

    @Test
    fun `empty database backup round-trips`() {
        val empty = DaylogBackupFile(
            app = "Daylog",
            backupVersion = 1,
            createdAt = "2026-12-17T16:00:00",
            encrypted = false,
            data = BackupData(journalEntries = emptyList(), routines = emptyList(), routineCompletions = emptyList(), settings = null)
        )
        val restored = BackupSerializer.deserialize(BackupSerializer.serialize(empty))
        assertTrue(restored.data!!.journalEntries!!.isEmpty())
        assertTrue(restored.data!!.routines!!.isEmpty())
        assertFalse(restored.encrypted == true)
    }

    @Test
    fun `malformed json throws a parse exception`() {
        val error = runCatching { BackupSerializer.deserialize("{not json") }.exceptionOrNull()
        assertTrue(error is com.akshysasi.daylog.data.backup.BackupParseException)
    }
}
