package com.akshysasi.daylog

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.akshysasi.daylog.data.DaylogDatabase
import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.SettingsRepository
import com.akshysasi.daylog.data.backup.BackupRepository
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import com.akshysasi.daylog.data.export.JournalPdfExporter
import com.akshysasi.daylog.data.export.JournalTextExporter
import com.akshysasi.daylog.data.search.JournalSearchUtils
import com.akshysasi.daylog.reminders.ReminderScheduler
import com.akshysasi.daylog.ui.DaylogThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime

class DaylogViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DaylogDatabase.get(application)
    private val settingsRepository = SettingsRepository(application)

    val settings: StateFlow<DaylogSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, DaylogSettings.DEFAULT)

    private val backupRepository = BackupRepository(database, settingsRepository)

    val lastBackupAt: Flow<String?> = settingsRepository.lastBackupAt

    fun journalFor(date: String): Flow<JournalEntry?> = database.journalDao().observe(date)
    fun journalHistory(): Flow<List<JournalEntry>> = database.journalDao().observeAll()

    /** Room-backed journal search; newest first. Query is trimmed and LIKE-escaped before binding. */
    fun searchJournal(
        text: String,
        fromDate: LocalDate?,
        toDate: LocalDate?,
        mood: Mood?
    ): Flow<List<JournalEntry>> = database.journalDao().search(
        query = JournalSearchUtils.escapeLikePattern(text.trim()),
        fromDate = fromDate?.toString(),
        toDate = toDate?.toString(),
        mood = mood?.name
    )

    fun deleteJournal(date: String) {
        viewModelScope.launch { database.journalDao().delete(date) }
    }
    fun routines(): Flow<List<Routine>> = database.routineDao().observeAll()
    fun completionsFor(date: String): Flow<List<RoutineCompletion>> = database.routineDao().observeCompletions(date)
    fun allCompletions(): Flow<List<RoutineCompletion>> = database.routineDao().observeAllCompletions()

    fun saveJournal(date: String, text: String, mood: Mood? = null, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            database.journalDao().save(JournalEntry(date, text, mood = mood?.name))
            onSaved()
        }
    }

    fun setTheme(choice: DaylogThemeChoice) {
        viewModelScope.launch { settingsRepository.setThemeName(choice.name) }
    }

    fun setJournalReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setJournalReminder(enabled, hour, minute)
            val context = getApplication<Application>().applicationContext
            if (enabled) ReminderScheduler.scheduleJournal(context, hour, minute)
            else ReminderScheduler.cancelJournal(context)
        }
    }

    fun setRoutineReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setRoutineReminder(enabled, hour, minute)
            val context = getApplication<Application>().applicationContext
            if (enabled) ReminderScheduler.scheduleRoutine(context, hour, minute)
            else ReminderScheduler.cancelRoutine(context)
        }
    }

    fun addRoutine(title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            database.routineDao().add(Routine(title = cleanTitle))
        }
    }

    fun renameRoutine(routineId: Long, title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            database.routineDao().updateTitle(routineId, cleanTitle)
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            database.withTransaction {
                database.routineDao().deleteCompletionsFor(routineId)
                database.routineDao().deleteRoutine(routineId)
            }
        }
    }

    fun setRoutineCompletion(routineId: Long, date: String, completed: Boolean) {
        viewModelScope.launch {
            database.routineDao().setCompletion(RoutineCompletion(routineId, date, completed))
        }
    }

    fun createBackupToUri(uri: Uri, onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                val json = backupRepository.buildBackupJson(settings.value)
                writeTextToUri(uri, json)
                settingsRepository.setLastBackupAt(LocalDateTime.now().toString())
                onComplete(true, "Backup saved successfully.")
            } catch (error: Exception) {
                onComplete(false, "Backup failed. ${error.message ?: "Please try again."}")
            }
        }
    }

    fun validateBackupJson(json: String, onComplete: (BackupValidation) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { backupRepository.validateJson(json) }
            onComplete(result)
        }
    }

    fun restoreBackup(backup: DaylogBackupFile, mode: RestoreMode, onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                val outcome = backupRepository.restore(backup, mode)
                outcome.settingsApplied?.let { restored ->
                    val context = getApplication<Application>().applicationContext
                    if (restored.journalReminderEnabled) {
                        ReminderScheduler.scheduleJournal(context, restored.journalReminderHour, restored.journalReminderMinute)
                    } else {
                        ReminderScheduler.cancelJournal(context)
                    }
                    if (restored.routineReminderEnabled) {
                        ReminderScheduler.scheduleRoutine(context, restored.routineReminderHour, restored.routineReminderMinute)
                    } else {
                        ReminderScheduler.cancelRoutine(context)
                    }
                }
                onComplete(
                    true,
                    "Restore complete. ${outcome.entriesInserted} entries added, " +
                        "${outcome.routinesInserted} routines added, ${outcome.completionsInserted} completion records added."
                )
            } catch (error: Exception) {
                onComplete(false, "Restore failed. ${error.message ?: "Your existing data was not changed."}")
            }
        }
    }

    fun exportTextToUri(uri: Uri, from: LocalDate?, to: LocalDate?, onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                val entries = backupRepository.journalEntriesForExport(from, to)
                val text = JournalTextExporter.format(entries, LocalDate.now())
                writeTextToUri(uri, text)
                onComplete(true, "Text export saved (${entries.size} entries).")
            } catch (error: Exception) {
                onComplete(false, "Text export failed. ${error.message ?: "Please try again."}")
            }
        }
    }

    fun exportPdfToUri(uri: Uri, from: LocalDate?, to: LocalDate?, onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                val entries = backupRepository.journalEntriesForExport(from, to)
                val resolver = getApplication<Application>().contentResolver
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)?.use { stream ->
                        JournalPdfExporter.export(entries, stream, LocalDate.now())
                    } ?: throw IOException("Could not open the selected file for writing.")
                }
                onComplete(true, "PDF export saved (${entries.size} entries).")
            } catch (error: Exception) {
                onComplete(false, "PDF export failed. ${error.message ?: "Please try again."}")
            }
        }
    }

    fun clearJournalEntries(onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                backupRepository.clearJournalEntries()
                onComplete(true, "Journal entries cleared.")
            } catch (error: Exception) {
                onComplete(false, "Could not clear journal entries. ${error.message ?: ""}")
            }
        }
    }

    fun clearRoutineHistory(onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                backupRepository.clearRoutineHistory()
                onComplete(true, "Routine history cleared. Routines themselves were kept.")
            } catch (error: Exception) {
                onComplete(false, "Could not clear routine history. ${error.message ?: ""}")
            }
        }
    }

    fun clearAllData(onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                backupRepository.clearAllData()
                val context = getApplication<Application>().applicationContext
                ReminderScheduler.cancelJournal(context)
                ReminderScheduler.cancelRoutine(context)
                onComplete(true, "All Daylog data was cleared.")
            } catch (error: Exception) {
                onComplete(false, "Could not clear all data. ${error.message ?: ""}")
            }
        }
    }

    private suspend fun writeTextToUri(uri: Uri, text: String) {
        val resolver = getApplication<Application>().contentResolver
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(text.toByteArray(Charsets.UTF_8))
            } ?: throw IOException("Could not open the selected file for writing.")
        }
    }
}
