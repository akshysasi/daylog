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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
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

    fun saveJournal(date: String, text: String, mood: Mood? = null, emotionalScore: Int? = null, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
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
            onSaved()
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
            database.routineDao().add(Routine(title = cleanTitle))
            refreshWidgets()
        }
    }

    fun renameRoutine(routineId: Long, title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            database.routineDao().updateTitle(routineId, cleanTitle)
            refreshWidgets()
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

    fun saveReflection(date: String, promptId: String, responseText: String) {
        val prompt = ReflectionPrompts.byId(promptId) ?: return
        if (responseText.isBlank()) return
        viewModelScope.launch {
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
        }
    }

    fun updateReflection(id: Long, responseText: String) {
        if (responseText.isBlank()) return
        viewModelScope.launch {
            val existing = database.reflectionDao().getAll().firstOrNull { it.id == id } ?: return@launch
            database.reflectionDao().updateReflection(
                existing.copy(responseText = responseText.trim(), updatedAt = System.currentTimeMillis())
            )
        }
    }

    fun deleteReflection(id: Long) {
        viewModelScope.launch { database.reflectionDao().deleteReflection(id) }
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
        linkedRoutineIds: Set<Long>
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return
        viewModelScope.launch {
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
        }
    }

    fun updateGoal(goal: Goal, linkedRoutineIds: Set<Long>) {
        if (goal.title.isBlank()) return
        viewModelScope.launch {
            database.withTransaction {
                database.goalDao().updateGoal(goal.copy(title = goal.title.trim()))
                database.goalDao().deleteLinksForGoal(goal.id)
                linkedRoutineIds.forEach { routineId ->
                    database.goalDao().insertLink(GoalRoutineLink(goal.id, routineId))
                }
            }
        }
    }

    fun deleteGoal(id: Long) {
        viewModelScope.launch {
            database.withTransaction {
                database.goalDao().deleteLinksForGoal(id)
                database.goalDao().deleteGoal(id)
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
        viewModelScope.launch { settingsRepository.setTextAnalysisEnabled(enabled) }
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

    fun saveGratitude(date: String, promptId: String, promptText: String, responseText: String, emotionalScore: Int?) {
        if (responseText.isBlank()) return
        viewModelScope.launch {
            val safeScore = emotionalScore?.coerceIn(1, 10)
            val existing = database.gratitudeDao().getForDate(date)
            val scoreAt = when {
                safeScore == null -> null
                existing?.emotionalScore == safeScore -> existing.emotionalScoreAt ?: System.currentTimeMillis()
                else -> System.currentTimeMillis()
            }
            val now = System.currentTimeMillis()
            if (existing == null) {
                database.gratitudeDao().insert(
                    com.akshysasi.daylog.data.GratitudeEntry(
                        date = date, promptId = promptId, promptText = promptText,
                        responseText = responseText.trim(), emotionalScore = safeScore,
                        emotionalScoreAt = scoreAt, createdAt = now, updatedAt = now
                    )
                )
            } else {
                database.gratitudeDao().update(
                    existing.copy(
                        promptId = promptId, promptText = promptText, responseText = responseText.trim(),
                        emotionalScore = safeScore, emotionalScoreAt = scoreAt, updatedAt = now
                    )
                )
            }
            refreshWidgets()
        }
    }

    fun updateGratitude(id: Long, responseText: String, emotionalScore: Int?) {
        if (responseText.isBlank()) return
        viewModelScope.launch {
            val existing = database.gratitudeDao().getAll().firstOrNull { it.id == id } ?: return@launch
            val safeScore = emotionalScore?.coerceIn(1, 10)
            val scoreAt = when {
                safeScore == null -> null
                existing.emotionalScore == safeScore -> existing.emotionalScoreAt ?: System.currentTimeMillis()
                else -> System.currentTimeMillis()
            }
            database.gratitudeDao().update(
                existing.copy(
                    responseText = responseText.trim(), emotionalScore = safeScore,
                    emotionalScoreAt = scoreAt, updatedAt = System.currentTimeMillis()
                )
            )
            refreshWidgets()
        }
    }

    fun deleteGratitude(id: Long) {
        viewModelScope.launch {
            database.gratitudeDao().delete(id)
            refreshWidgets()
        }
    }

    // ---- Dreams / Music / Vocabulary ----

    fun dreams(): Flow<List<com.akshysasi.daylog.data.DreamEntry>> = database.dreamDao().observeAll()
    fun saveDream(entry: com.akshysasi.daylog.data.DreamEntry) {
        viewModelScope.launch {
            if (entry.id == 0L) database.dreamDao().insert(entry) else database.dreamDao().update(entry)
        }
    }
    fun deleteDream(id: Long) {
        viewModelScope.launch { database.dreamDao().delete(id) }
    }

    fun musicEntries(): Flow<List<com.akshysasi.daylog.data.MusicEntry>> = database.musicDao().observeAll()
    fun saveMusic(entry: com.akshysasi.daylog.data.MusicEntry) {
        viewModelScope.launch {
            if (entry.id == 0L) database.musicDao().insert(entry) else database.musicDao().update(entry)
        }
    }
    fun deleteMusic(id: Long) {
        viewModelScope.launch { database.musicDao().delete(id) }
    }

    fun vocabularyEntries(): Flow<List<com.akshysasi.daylog.data.VocabularyEntry>> =
        database.vocabularyDao().observeAll()
    fun saveVocabulary(entry: com.akshysasi.daylog.data.VocabularyEntry) {
        viewModelScope.launch {
            if (entry.id == 0L) database.vocabularyDao().insert(entry) else database.vocabularyDao().update(entry)
        }
    }
    fun deleteVocabulary(id: Long) {
        viewModelScope.launch { database.vocabularyDao().delete(id) }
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

    fun saveWisdomReflection(wisdomId: String, reflectionText: String) {
        viewModelScope.launch {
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
        }
    }

    fun personReflections(): Flow<List<com.akshysasi.daylog.data.PersonReflection>> =
        database.personDao().observeAll()

    fun savePersonReflection(personId: String, weekStartDate: String, reflectionText: String) {
        if (reflectionText.isBlank()) return
        viewModelScope.launch {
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
        }
    }

    fun deletePersonReflection(id: Long) {
        viewModelScope.launch { database.personDao().delete(id) }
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
            onCreated(id)
        }
    }

    fun updateCustomPerson(person: com.akshysasi.daylog.data.CustomPerson) {
        if (person.name.isBlank()) return
        viewModelScope.launch {
            database.customPersonDao().update(person.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    fun deleteCustomPerson(id: Long) {
        viewModelScope.launch {
            database.withTransaction {
                database.personSelectionDao().deleteForPerson("custom:$id")
                database.customPersonDao().delete(id)
            }
        }
    }

    /** Sets (or replaces) the selection for one week. Reflections are never touched. */
    fun setPersonSelection(personKey: String, weekStartDate: String) {
        viewModelScope.launch {
            database.personSelectionDao().upsertSelection(
                com.akshysasi.daylog.data.PersonSelection(
                    personKey = personKey,
                    weekStartDate = weekStartDate,
                    selectedAt = System.currentTimeMillis(),
                    source = if (personKey.startsWith("custom:")) "CUSTOM" else "BUNDLED"
                )
            )
        }
    }

    fun clearPersonSelection(weekStartDate: String) {
        viewModelScope.launch { database.personSelectionDao().deleteForWeek(weekStartDate) }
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
