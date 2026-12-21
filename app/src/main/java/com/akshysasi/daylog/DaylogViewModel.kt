package com.akshysasi.daylog

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.akshysasi.daylog.data.DaylogDatabase
import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.data.Goal
import com.akshysasi.daylog.data.GoalCategory
import com.akshysasi.daylog.data.GoalProgressType
import com.akshysasi.daylog.data.GoalRoutineLink
import com.akshysasi.daylog.data.GoalStatus
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.SettingsRepository
import com.akshysasi.daylog.data.ReflectionResponse
import com.akshysasi.daylog.data.backup.BackupRepository
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.VaultAuthException
import com.akshysasi.daylog.data.backup.VaultFormatException
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import com.akshysasi.daylog.data.export.JournalPdfExporter
import com.akshysasi.daylog.data.guided.ReflectionPrompts
import com.akshysasi.daylog.widget.DaylogWidget
import com.akshysasi.daylog.data.export.JournalTextExporter
import com.akshysasi.daylog.data.search.JournalSearchUtils
import com.akshysasi.daylog.reminders.ReminderScheduler
import com.akshysasi.daylog.ui.DaylogThemeChoice
import com.akshysasi.daylog.data.gratitude.GratitudeItems
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime

/** One acknowledgement event for a completed (or failed) save/delete operation. */
data class SaveFeedback(val message: String, val isError: Boolean = false)

class DaylogViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DaylogDatabase.get(application)
    private val settingsRepository = SettingsRepository(application)

    val settings: StateFlow<DaylogSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, DaylogSettings.DEFAULT)

    private val _feedback = MutableSharedFlow<SaveFeedback>(extraBufferCapacity = 8)
    /** Save/delete acknowledgements, emitted only after the database operation completes. */
    val feedback: SharedFlow<SaveFeedback> = _feedback.asSharedFlow()

    private suspend fun emitFeedback(message: String, isError: Boolean = false) {
        _feedback.emit(SaveFeedback(message, isError))
    }

    private suspend fun emitSaveError() {
        emitFeedback("Couldn't save — your text is still here. Please try again.", isError = true)
    }

    private suspend fun emitDeleteError() {
        emitFeedback("Couldn't delete. Please try again.", isError = true)
    }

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
        viewModelScope.launch {
            try {
                database.journalDao().delete(date)
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }
    fun routines(): Flow<List<Routine>> = database.routineDao().observeAll()
    fun completionsFor(date: String): Flow<List<RoutineCompletion>> = database.routineDao().observeCompletions(date)
    fun allCompletions(): Flow<List<RoutineCompletion>> = database.routineDao().observeAllCompletions()

    fun saveJournal(
        date: String, text: String, mood: Mood? = null, emotionalScore: Int? = null,
        feedbackMessage: String? = null, onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val existing = database.journalDao().observe(date).first()
                val safeScore = emotionalScore?.coerceIn(1, 10)
                val scoreAt = when {
                    safeScore == null -> null
                    existing?.emotionalScore == safeScore -> existing.emotionalScoreAt ?: System.currentTimeMillis()
                    else -> System.currentTimeMillis()
                }
                database.journalDao().save(
                    JournalEntry(date, text, mood = mood?.name, emotionalScore = safeScore, emotionalScoreAt = scoreAt)
                )
                if (feedbackMessage != null) emitFeedback(feedbackMessage)
                onSaved()
            } catch (error: Exception) {
                if (feedbackMessage != null) emitSaveError()
            }
        }
    }

    fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setDailyReminder(enabled, hour, minute)
            val context = getApplication<Application>().applicationContext
            if (enabled) ReminderScheduler.scheduleDaily(context, hour, minute)
            else ReminderScheduler.cancelDaily(context)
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
            try {
                database.routineDao().add(Routine(title = cleanTitle))
                refreshWidgets()
                emitFeedback("Routine saved")
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun renameRoutine(routineId: Long, title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            try {
                database.routineDao().updateTitle(routineId, cleanTitle)
                refreshWidgets()
                emitFeedback("Changes saved")
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            database.withTransaction {
                database.routineDao().deleteCompletionsFor(routineId)
                database.goalDao().deleteLinksForRoutine(routineId)
                database.routineDao().deleteRoutine(routineId)
            }
            refreshWidgets()
            emitFeedback("Deleted successfully.")
        }
    }

    fun setRoutineCompletion(routineId: Long, date: String, completed: Boolean) {
        viewModelScope.launch {
            database.routineDao().setCompletion(RoutineCompletion(routineId, date, completed))
            refreshWidgets()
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
                refreshWidgets()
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
                refreshWidgets()
                onComplete(true, "All SOHO data was cleared.")
            } catch (error: Exception) {
                onComplete(false, "Could not clear all data. ${error.message ?: ""}")
            }
        }
    }

    // ---- Guided reflections ----

    fun reflectionsForDate(date: String): Flow<List<ReflectionResponse>> =
        database.reflectionDao().observeForDate(date)

    fun allReflections(): Flow<List<ReflectionResponse>> = database.reflectionDao().observeAll()

    fun saveReflection(date: String, promptId: String, responseText: String, onSaved: () -> Unit = {}) {
        val prompt = ReflectionPrompts.byId(promptId) ?: return
        if (responseText.isBlank()) return
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                database.reflectionDao().insertReflection(
                    ReflectionResponse(
                        date = date,
                        promptId = prompt.id,
                        promptText = prompt.text,
                        category = prompt.category,
                        responseText = responseText.trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
                emitFeedback("Reflection saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun updateReflection(id: Long, responseText: String, onSaved: () -> Unit = {}) {
        if (responseText.isBlank()) return
        viewModelScope.launch {
            try {
                val existing = database.reflectionDao().getAll().firstOrNull { it.id == id } ?: return@launch
                database.reflectionDao().updateReflection(
                    existing.copy(responseText = responseText.trim(), updatedAt = System.currentTimeMillis())
                )
                emitFeedback("Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun deleteReflection(id: Long) {
        viewModelScope.launch {
            try {
                database.reflectionDao().deleteReflection(id)
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    /** Applies a mood choice to today's journal entry when one exists; never creates an entry. */
    fun applyMoodIfEntryExists(date: String, mood: Mood?) {
        viewModelScope.launch {
            val entry = database.journalDao().observe(date).first() ?: return@launch
            database.journalDao().save(entry.copy(mood = mood?.name, updatedAt = System.currentTimeMillis()))
        }
    }

    // ---- Goals ----

    fun goals(): Flow<List<Goal>> = database.goalDao().observeAll()
    fun goalLinks(): Flow<List<GoalRoutineLink>> = database.goalDao().observeAllLinks()

    fun createGoal(
        title: String,
        description: String,
        category: GoalCategory,
        targetDate: String?,
        progressType: GoalProgressType,
        manualTarget: Int?,
        linkedRoutineIds: Set<Long>,
        onSaved: () -> Unit = {}
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
            try {
            database.withTransaction {
                val goalId = database.goalDao().insertGoal(
                    Goal(
                        title = cleanTitle,
                        description = description.trim(),
                        category = category.name,
                        targetDate = targetDate,
                        progressType = progressType.name,
                        manualTarget = manualTarget?.takeIf { it > 0 },
                        manualCurrent = 0,
                        status = GoalStatus.ACTIVE.name
                    )
                )
                linkedRoutineIds.forEach { routineId ->
                    database.goalDao().insertLink(GoalRoutineLink(goalId, routineId))
                }
            }
            emitFeedback("Goal saved")
            onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun updateGoal(goal: Goal, linkedRoutineIds: Set<Long>, onSaved: () -> Unit = {}) {
        if (goal.title.isBlank()) return
        viewModelScope.launch {
            try {
                database.withTransaction {
                    database.goalDao().updateGoal(goal.copy(title = goal.title.trim()))
                    database.goalDao().deleteLinksForGoal(goal.id)
                    linkedRoutineIds.forEach { routineId ->
                        database.goalDao().insertLink(GoalRoutineLink(goal.id, routineId))
                    }
                }
                emitFeedback("Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch {
            try {
                database.withTransaction {
                    database.goalDao().deleteLinksForGoal(id)
                    database.goalDao().deleteGoal(id)
                }
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    fun setGoalCompleted(id: Long, completed: Boolean) {
        viewModelScope.launch {
            val goal = database.goalDao().getById(id) ?: return@launch
            database.goalDao().updateGoal(
                goal.copy(
                    status = if (completed) GoalStatus.COMPLETED.name else GoalStatus.ACTIVE.name,
                    completedAt = if (completed) System.currentTimeMillis() else null
                )
            )
        }
    }

    fun setManualProgress(id: Long, value: Int) {
        viewModelScope.launch {
            val goal = database.goalDao().getById(id) ?: return@launch
            database.goalDao().updateGoal(goal.copy(manualCurrent = value.coerceAtLeast(0)))
        }
    }

    fun linkRoutineToGoal(goalId: Long, routineId: Long) {
        viewModelScope.launch { database.goalDao().insertLink(GoalRoutineLink(goalId, routineId)) }
    }

    fun unlinkRoutineFromGoal(goalId: Long, routineId: Long) {
        viewModelScope.launch { database.goalDao().deleteLink(goalId, routineId) }
    }

    fun setTextAnalysisEnabled(enabled: Boolean) {
        viewModelScope.launch {
            try {
                settingsRepository.setTextAnalysisEnabled(enabled)
                emitFeedback("Changes saved")
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    // ---- Vault (encrypted backup) ----

    fun createVaultBackupToUri(uri: Uri, password: CharArray, onComplete: (success: Boolean, message: String) -> Unit) {
        viewModelScope.launch {
            try {
                val bytes = backupRepository.buildEncryptedBackup(settings.value, password)
                val resolver = getApplication<Application>().contentResolver
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)?.use { stream -> stream.write(bytes) }
                        ?: throw IOException("Could not open the selected file for writing.")
                }
                settingsRepository.setLastBackupAt(LocalDateTime.now().toString())
                onComplete(true, "Vault backup saved successfully.")
            } catch (error: Exception) {
                onComplete(false, "Vault backup failed. ${error.message ?: "Please try again."}")
            } finally {
                password.fill('\u0000')
            }
        }
    }

    fun readVaultBackup(bytes: ByteArray, password: CharArray, onComplete: (BackupValidation) -> Unit) {
        viewModelScope.launch {
            try {
                onComplete(backupRepository.decryptVaultBackup(bytes, password))
            } catch (error: VaultAuthException) {
                onComplete(BackupValidation.Invalid(listOf(error.message ?: "Incorrect password.")))
            } catch (error: VaultFormatException) {
                onComplete(BackupValidation.Invalid(listOf(error.message ?: "This file is not a valid SOHO Vault backup.")))
            } catch (error: Exception) {
                onComplete(BackupValidation.Invalid(listOf("Could not read this Vault backup. ${error.message ?: ""}")))
            } finally {
                password.fill('\u0000')
            }
        }
    }

    // ---- Gratitude journal ----

    fun gratitudeEntries(): Flow<List<com.akshysasi.daylog.data.GratitudeEntry>> =
        database.gratitudeDao().observeAll()

    fun gratitudeForDate(date: String): Flow<com.akshysasi.daylog.data.GratitudeEntry?> =
        database.gratitudeDao().observeForDate(date)

    fun saveGratitude(date: String, items: List<String>, emotionalScore: Int?, onSaved: () -> Unit = {}) {
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            try {
                val safeScore = emotionalScore?.coerceIn(1, 10)
                val existing = database.gratitudeDao().getForDate(date)
                val scoreAt = when {
                    safeScore == null -> null
                    existing?.emotionalScore == safeScore -> existing.emotionalScoreAt ?: System.currentTimeMillis()
                    else -> System.currentTimeMillis()
                }
                val now = System.currentTimeMillis()
                val encoded = GratitudeItems.encode(cleaned)
                if (existing == null) {
                    database.gratitudeDao().insert(
                        com.akshysasi.daylog.data.GratitudeEntry(
                            date = date, promptId = GratitudeItems.DAILY_PROMPT_ID,
                            promptText = GratitudeItems.DAILY_PROMPT_TEXT,
                            responseText = encoded, emotionalScore = safeScore,
                            emotionalScoreAt = scoreAt, createdAt = now, updatedAt = now
                        )
                    )
                } else {
                    database.gratitudeDao().update(
                        existing.copy(
                            promptId = GratitudeItems.DAILY_PROMPT_ID,
                            promptText = GratitudeItems.DAILY_PROMPT_TEXT,
                            responseText = encoded,
                            emotionalScore = safeScore, emotionalScoreAt = scoreAt, updatedAt = now
                        )
                    )
                }
                refreshWidgets()
                emitFeedback("Gratitude saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun updateGratitude(id: Long, items: List<String>, emotionalScore: Int?, onSaved: () -> Unit = {}) {
        val cleaned = items.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            try {
                val existing = database.gratitudeDao().getAll().firstOrNull { it.id == id } ?: return@launch
                val safeScore = emotionalScore?.coerceIn(1, 10)
                val scoreAt = when {
                    safeScore == null -> null
                    existing.emotionalScore == safeScore -> existing.emotionalScoreAt ?: System.currentTimeMillis()
                    else -> System.currentTimeMillis()
                }
                database.gratitudeDao().update(
                    existing.copy(
                        promptId = GratitudeItems.DAILY_PROMPT_ID,
                        promptText = GratitudeItems.DAILY_PROMPT_TEXT,
                        responseText = GratitudeItems.encode(cleaned),
                        emotionalScore = safeScore,
                        emotionalScoreAt = scoreAt, updatedAt = System.currentTimeMillis()
                    )
                )
                refreshWidgets()
                emitFeedback("Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun deleteGratitude(id: Long) {
        viewModelScope.launch {
            try {
                database.gratitudeDao().delete(id)
                refreshWidgets()
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    // ---- Dreams / Music / Vocabulary ----

    fun dreams(): Flow<List<com.akshysasi.daylog.data.DreamEntry>> = database.dreamDao().observeAll()
    fun saveDream(entry: com.akshysasi.daylog.data.DreamEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (entry.id == 0L) database.dreamDao().insert(entry) else database.dreamDao().update(entry)
                emitFeedback(if (entry.id == 0L) "Dream saved" else "Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }
    fun deleteDream(id: Long) {
        viewModelScope.launch {
            try {
                database.dreamDao().delete(id)
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    fun musicEntries(): Flow<List<com.akshysasi.daylog.data.MusicEntry>> = database.musicDao().observeAll()
    fun saveMusic(entry: com.akshysasi.daylog.data.MusicEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (entry.id == 0L) database.musicDao().insert(entry) else database.musicDao().update(entry)
                emitFeedback(if (entry.id == 0L) "Music entry saved" else "Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }
    fun deleteMusic(id: Long) {
        viewModelScope.launch {
            try {
                database.musicDao().delete(id)
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    fun vocabularyEntries(): Flow<List<com.akshysasi.daylog.data.VocabularyEntry>> =
        database.vocabularyDao().observeAll()
    fun saveVocabulary(entry: com.akshysasi.daylog.data.VocabularyEntry, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (entry.id == 0L) database.vocabularyDao().insert(entry) else database.vocabularyDao().update(entry)
                emitFeedback(if (entry.id == 0L) "Word saved" else "Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }
    fun deleteVocabulary(id: Long) {
        viewModelScope.launch {
            try {
                database.vocabularyDao().delete(id)
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    fun lookupWord(word: String, onResult: (com.akshysasi.daylog.data.vocab.DictionaryLookupResult?) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { com.akshysasi.daylog.data.vocab.DictionaryApi.fetch(word) }
            onResult(result)
        }
    }

    // ---- Wisdom & Person of the Week ----

    fun wisdomBookmarks(): Flow<List<com.akshysasi.daylog.data.WisdomBookmark>> =
        database.wisdomDao().observeAll()

    fun setWisdomFavourite(wisdomId: String, favourite: Boolean) {
        viewModelScope.launch {
            val existing = database.wisdomDao().getForWisdom(wisdomId)
            val now = System.currentTimeMillis()
            if (existing == null) {
                database.wisdomDao().upsert(
                    com.akshysasi.daylog.data.WisdomBookmark(wisdomId = wisdomId, isFavourite = favourite, createdAt = now, updatedAt = now)
                )
            } else {
                database.wisdomDao().upsert(existing.copy(isFavourite = favourite, updatedAt = now))
            }
        }
    }

    fun saveWisdomReflection(wisdomId: String, reflectionText: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            try {
            val existing = database.wisdomDao().getForWisdom(wisdomId)
            val now = System.currentTimeMillis()
            if (existing == null) {
                database.wisdomDao().upsert(
                    com.akshysasi.daylog.data.WisdomBookmark(
                        wisdomId = wisdomId, reflectionText = reflectionText.trim().ifBlank { null },
                        isFavourite = false, createdAt = now, updatedAt = now
                    )
                )
            } else {
                database.wisdomDao().upsert(
                    existing.copy(reflectionText = reflectionText.trim().ifBlank { null }, updatedAt = now)
                )
            }
            emitFeedback("Reflection saved")
            onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun personReflections(): Flow<List<com.akshysasi.daylog.data.PersonReflection>> =
        database.personDao().observeAll()

    fun savePersonReflection(personId: String, weekStartDate: String, reflectionText: String, onSaved: () -> Unit = {}) {
        if (reflectionText.isBlank()) return
        viewModelScope.launch {
            try {
            val existing = database.personDao().getForWeek(personId, weekStartDate)
            val now = System.currentTimeMillis()
            if (existing == null) {
                database.personDao().insert(
                    com.akshysasi.daylog.data.PersonReflection(
                        personId = personId, weekStartDate = weekStartDate,
                        reflectionText = reflectionText.trim(), createdAt = now, updatedAt = now
                    )
                )
            } else {
                database.personDao().update(
                    existing.copy(reflectionText = reflectionText.trim(), updatedAt = now)
                )
            }
            emitFeedback("Reflection saved")
            onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun deletePersonReflection(id: Long) {
        viewModelScope.launch {
            try {
                database.personDao().delete(id)
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    // ---- Person of the Week: user-controlled selection ----

    fun customPeople(): Flow<List<com.akshysasi.daylog.data.CustomPerson>> =
        database.customPersonDao().observeAll()

    fun personSelections(): Flow<List<com.akshysasi.daylog.data.PersonSelection>> =
        database.personSelectionDao().observeAll()

    fun createCustomPerson(
        name: String,
        biography: String,
        field: String,
        contributions: String,
        admiration: String,
        researchTopics: String,
        imageUrl: String?,
        onCreated: (Long) -> Unit = {}
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = database.customPersonDao().insert(
                com.akshysasi.daylog.data.CustomPerson(
                    name = name.trim(), biography = biography.trim(), field = field.trim(),
                    contributions = contributions.trim(), admiration = admiration.trim(),
                    researchTopics = researchTopics.trim(), imageUrl = imageUrl?.trim()?.ifBlank { null },
                    createdAt = now, updatedAt = now
                )
            )
            emitFeedback("Person saved")
            onCreated(id)
        }
    }

    fun updateCustomPerson(person: com.akshysasi.daylog.data.CustomPerson, onSaved: () -> Unit = {}) {
        if (person.name.isBlank()) return
        viewModelScope.launch {
            try {
                database.customPersonDao().update(person.copy(updatedAt = System.currentTimeMillis()))
                emitFeedback("Changes saved")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun deleteCustomPerson(id: Long) {
        viewModelScope.launch {
            try {
                database.withTransaction {
                    database.personSelectionDao().deleteForPerson("custom:$id")
                    database.customPersonDao().delete(id)
                }
                emitFeedback("Deleted successfully.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    /** Sets (or replaces) the selection for one week. Reflections are never touched. */
    fun setPersonSelection(personKey: String, weekStartDate: String) {
        viewModelScope.launch {
            try {
            database.personSelectionDao().upsertSelection(
                com.akshysasi.daylog.data.PersonSelection(
                    personKey = personKey,
                    weekStartDate = weekStartDate,
                    selectedAt = System.currentTimeMillis(),
                    source = if (personKey.startsWith("custom:")) "CUSTOM" else "BUNDLED"
                )
            )
            emitFeedback("Selection saved")
            } catch (error: Exception) {
                emitSaveError()
            }
        }
    }

    fun clearPersonSelection(weekStartDate: String) {
        viewModelScope.launch { database.personSelectionDao().deleteForWeek(weekStartDate) }
    }

    // ---- Reflections (spontaneous thoughts) ----

    private val reflectionsRepository = com.akshysasi.daylog.data.ReflectionsRepository(database.reflectionJournalDao())

    fun reflections(): Flow<List<com.akshysasi.daylog.data.ReflectionEntry>> = reflectionsRepository.observeAll()

    fun reflectionCount(): Flow<Int> = reflectionsRepository.observeCount()

    fun reflectionById(id: Long): Flow<com.akshysasi.daylog.data.ReflectionEntry?> = reflectionsRepository.observeById(id)

    fun searchReflections(query: String): Flow<List<com.akshysasi.daylog.data.ReflectionEntry>> =
        reflectionsRepository.search(query)

    fun createThought(title: String?, content: String, onSaved: () -> Unit = {}, onFinished: () -> Unit = {}) {
        if (content.isBlank()) {
            onFinished()
            return
        }
        viewModelScope.launch {
            try {
                reflectionsRepository.create(title, content, System.currentTimeMillis())
                emitFeedback("Reflection saved.")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            } finally {
                onFinished()
            }
        }
    }

    fun updateThought(
        existing: com.akshysasi.daylog.data.ReflectionEntry,
        title: String?,
        content: String,
        onSaved: () -> Unit = {},
        onFinished: () -> Unit = {}
    ) {
        if (content.isBlank()) {
            onFinished()
            return
        }
        viewModelScope.launch {
            try {
                reflectionsRepository.update(existing, title, content, System.currentTimeMillis())
                emitFeedback("Changes saved.")
                onSaved()
            } catch (error: Exception) {
                emitSaveError()
            } finally {
                onFinished()
            }
        }
    }

    fun deleteThought(id: Long) {
        viewModelScope.launch {
            try {
                reflectionsRepository.delete(id)
                emitFeedback("Reflection deleted.")
            } catch (error: Exception) {
                emitDeleteError()
            }
        }
    }

    private suspend fun refreshWidgets() {
        withContext(Dispatchers.IO) {
            try {
                val context = getApplication<Application>().applicationContext
                GlanceAppWidgetManager(context).getGlanceIds(DaylogWidget::class.java).forEach { glanceId ->
                    DaylogWidget().update(context, glanceId)
                }
            } catch (error: Exception) {
                // No widget placed yet, or the launcher rejected the update - never fail the user action.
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
