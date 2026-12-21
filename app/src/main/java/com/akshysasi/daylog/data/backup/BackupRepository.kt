package com.akshysasi.daylog.data.backup

import androidx.room.withTransaction
import com.akshysasi.daylog.data.DaylogDatabase
import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime

data class RestoreOutcome(
    val entriesInserted: Int,
    val entriesSkipped: Int,
    val routinesInserted: Int,
    val completionsInserted: Int,
    val completionsSkipped: Int,
    val settingsApplied: DaylogSettings?,
    val reflectionsInserted: Int = 0,
    val goalsInserted: Int = 0,
    val gratitudesInserted: Int = 0,
    val dreamsInserted: Int = 0,
    val musicInserted: Int = 0,
    val vocabularyInserted: Int = 0,
    val thoughtsInserted: Int = 0
)

class BackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Backup, restore, export-data and destructive data operations.
 * Database writes for restore/clear run inside a single Room transaction, so
 * a failure anywhere rolls the whole operation back - never a partial state.
 */
class BackupRepository(
    private val database: DaylogDatabase,
    private val settingsRepository: SettingsRepository
) {
    suspend fun buildBackup(settings: DaylogSettings): DaylogBackupFile = withContext(Dispatchers.IO) {
        val entries = database.journalDao().getAll()
        val routines = database.routineDao().getAllRoutines()
        val completions = database.routineDao().getAllCompletions()
        val reflections = database.reflectionDao().getAll()
        val goals = database.goalDao().getAll()
        val links = database.goalDao().getAllLinks()
        val gratitudes = database.gratitudeDao().getAll()
        val dreams = database.dreamDao().getAll()
        val music = database.musicDao().getAll()
        val vocabulary = database.vocabularyDao().getAll()
        val bookmarks = database.wisdomDao().getAll()
        val personReflections = database.personDao().getAll()
        val customPeople = database.customPersonDao().getAll()
        val selections = database.personSelectionDao().getAll()
        val thoughts = database.reflectionJournalDao().getAll()
        DaylogBackupFile(
            app = DaylogVault.APP_ID,
            backupVersion = DaylogVault.CURRENT_BACKUP_VERSION,
            createdAt = LocalDateTime.now().toString(),
            encrypted = false,
            data = BackupData(
                journalEntries = entries.map { it.toBackupEntry() },
                routines = routines.map { it.toBackupRoutine() },
                routineCompletions = completions.map { it.toBackupCompletion() },
                settings = settings.toBackupSettings(),
                reflectionResponses = reflections.map { it.toBackupResponse() },
                goals = goals.map { it.toBackupGoal() },
                goalRoutineLinks = links.map { it.toBackupLink() },
                gratitudeEntries = gratitudes.map { it.toBackupGratitude() },
                dreams = dreams.map { it.toBackupDream() },
                musicEntries = music.map { it.toBackupMusic() },
                vocabularyEntries = vocabulary.map { it.toBackupVocabulary() },
                wisdomBookmarks = bookmarks.map { it.toBackupBookmark() },
                personReflections = personReflections.map { it.toBackupPersonReflection() },
                customPeople = customPeople.map { it.toBackupCustomPerson() },
                personSelections = selections.map { it.toBackupSelection() },
                reflections = thoughts.map { it.toBackupReflection() }
            )
        )
    }

    suspend fun buildBackupJson(settings: DaylogSettings): String =
        BackupSerializer.serialize(buildBackup(settings))

    fun validateJson(json: String): BackupValidation = BackupValidator.validateJson(json)

    /**
     * Restores a previously validated backup. Validation is repeated here so
     * no caller can bypass it. Throws [BackupException] (leaving existing data
     * untouched) when the backup is invalid or the transaction fails.
     */
    suspend fun restore(backup: DaylogBackupFile, mode: RestoreMode): RestoreOutcome = withContext(Dispatchers.IO) {
        val valid = when (val result = BackupValidator.validate(backup)) {
            is BackupValidation.Valid -> result.backup
            is BackupValidation.Invalid -> throw BackupException(
                "Backup validation failed: " + result.errors.joinToString(" ")
            )
        }

        var outcome: RestoreOutcome? = null
        database.withTransaction {
            if (mode == RestoreMode.REPLACE) {
                database.routineDao().deleteAllCompletions()
                database.goalDao().deleteAllLinks()
                database.goalDao().deleteAllGoals()
                database.reflectionDao().deleteAllReflections()
                database.gratitudeDao().deleteAll()
                database.dreamDao().deleteAll()
                database.musicDao().deleteAll()
                database.vocabularyDao().deleteAll()
                database.wisdomDao().deleteAll()
                database.personDao().deleteAll()
                database.personSelectionDao().deleteAll()
                database.customPersonDao().deleteAll()
                database.reflectionJournalDao().deleteAll()
                database.routineDao().deleteAllRoutines()
                database.journalDao().deleteAll()
            }
            val existingEntries = if (mode == RestoreMode.REPLACE) emptyList() else database.journalDao().getAll()
            val existingRoutines = if (mode == RestoreMode.REPLACE) emptyList() else database.routineDao().getAllRoutines()
            val existingCompletions =
                if (mode == RestoreMode.REPLACE) emptyList() else database.routineDao().getAllCompletions()
            val existingReflections =
                if (mode == RestoreMode.REPLACE) emptyList() else database.reflectionDao().getAll()
            val existingGoals = if (mode == RestoreMode.REPLACE) emptyList() else database.goalDao().getAll()
            val existingLinks = if (mode == RestoreMode.REPLACE) emptyList() else database.goalDao().getAllLinks()
            val existingGratitudes = if (mode == RestoreMode.REPLACE) emptyList() else database.gratitudeDao().getAll()
            val existingDreams = if (mode == RestoreMode.REPLACE) emptyList() else database.dreamDao().getAll()
            val existingMusic = if (mode == RestoreMode.REPLACE) emptyList() else database.musicDao().getAll()
            val existingVocabulary = if (mode == RestoreMode.REPLACE) emptyList() else database.vocabularyDao().getAll()
            val existingBookmarks = if (mode == RestoreMode.REPLACE) emptyList() else database.wisdomDao().getAll()
            val existingPersonReflections =
                if (mode == RestoreMode.REPLACE) emptyList() else database.personDao().getAll()
            val existingCustomPeople =
                if (mode == RestoreMode.REPLACE) emptyList() else database.customPersonDao().getAll()
            val existingSelections =
                if (mode == RestoreMode.REPLACE) emptyList() else database.personSelectionDao().getAll()
            val existingThoughts =
                if (mode == RestoreMode.REPLACE) emptyList() else database.reflectionJournalDao().getAll()

            val plan = RestorePlanner.plan(
                mode = mode,
                backup = valid,
                existingEntries = existingEntries,
                existingRoutines = existingRoutines,
                existingCompletions = existingCompletions,
                nowMillis = System.currentTimeMillis(),
                existingReflections = existingReflections,
                existingGoals = existingGoals,
                existingLinks = existingLinks,
                existingGratitudes = existingGratitudes,
                existingDreams = existingDreams,
                existingMusic = existingMusic,
                existingVocabulary = existingVocabulary,
                existingBookmarks = existingBookmarks,
                existingPersonReflections = existingPersonReflections,
                existingCustomPeople = existingCustomPeople,
                existingSelections = existingSelections,
                existingThoughtReflections = existingThoughts
            )

            plan.routinesToInsert.forEach { routine ->
                val insertedId = database.routineDao().insertRoutine(routine)
                check(insertedId == routine.id) { "Routine insert returned unexpected id $insertedId (expected ${routine.id})." }
            }
            plan.entriesToInsert.forEach { entry ->
                database.journalDao().save(entry)
            }
            plan.completionsToInsert.forEach { completion ->
                database.routineDao().setCompletion(completion)
            }
            plan.reflectionsToInsert.forEach { response ->
                val insertedId = database.reflectionDao().insertReflection(response)
                check(insertedId == response.id) { "Reflection insert returned unexpected id $insertedId (expected ${response.id})." }
            }
            plan.goalsToInsert.forEach { goal ->
                val insertedId = database.goalDao().insertGoal(goal)
                check(insertedId == goal.id) { "Goal insert returned unexpected id $insertedId (expected ${goal.id})." }
            }
            plan.linksToInsert.forEach { link ->
                database.goalDao().insertLink(link)
            }
            plan.gratitudesToInsert.forEach { entry ->
                val insertedId = database.gratitudeDao().insert(entry)
                check(insertedId == entry.id) { "Gratitude insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.dreamsToInsert.forEach { entry ->
                val insertedId = database.dreamDao().insert(entry)
                check(insertedId == entry.id) { "Dream insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.musicToInsert.forEach { entry ->
                val insertedId = database.musicDao().insert(entry)
                check(insertedId == entry.id) { "Music insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.vocabularyToInsert.forEach { entry ->
                val insertedId = database.vocabularyDao().insert(entry)
                check(insertedId == entry.id) { "Vocabulary insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.bookmarksToInsert.forEach { entry ->
                val insertedId = database.wisdomDao().upsert(entry)
                check(insertedId == entry.id) { "Wisdom bookmark insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.personReflectionsToInsert.forEach { entry ->
                val insertedId = database.personDao().insert(entry)
                check(insertedId == entry.id) { "Person reflection insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.customPeopleToInsert.forEach { entry ->
                val insertedId = database.customPersonDao().insert(entry)
                check(insertedId == entry.id) { "Custom person insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.selectionsToInsert.forEach { entry ->
                val insertedId = database.personSelectionDao().upsertSelection(entry)
                check(insertedId == entry.id) { "Person selection insert returned unexpected id $insertedId (expected ${entry.id})." }
            }
            plan.thoughtReflectionsToInsert.forEach { entry ->
                val insertedId = database.reflectionJournalDao().insert(entry)
                check(insertedId == entry.id) { "Reflection insert returned unexpected id $insertedId (expected ${entry.id})." }
            }

            outcome = RestoreOutcome(
                entriesInserted = plan.entriesToInsert.size,
                entriesSkipped = plan.entriesSkipped,
                routinesInserted = plan.routinesToInsert.size,
                completionsInserted = plan.completionsToInsert.size,
                completionsSkipped = plan.completionsSkipped,
                settingsApplied = null,
                reflectionsInserted = plan.reflectionsToInsert.size,
                goalsInserted = plan.goalsToInsert.size,
                gratitudesInserted = plan.gratitudesToInsert.size,
                dreamsInserted = plan.dreamsToInsert.size,
                musicInserted = plan.musicToInsert.size,
                vocabularyInserted = plan.vocabularyToInsert.size,
                thoughtsInserted = plan.thoughtReflectionsToInsert.size
            )
        }

        // Settings live in DataStore (not Room); applied only after the database
        // transaction has committed, from the validated backup snapshot.
        val backupSettings = valid.data?.settings
        val appliedSettings = if (backupSettings != null) {
            val current = settingsRepository.settingsFirst()
            val merged = backupSettings.toDaylogSettings(current)
            settingsRepository.applyAll(merged)
            merged
        } else null

        checkNotNull(outcome).copy(settingsApplied = appliedSettings)
    }

    suspend fun journalEntriesForExport(from: LocalDate?, to: LocalDate?): List<JournalEntry> =
        withContext(Dispatchers.IO) {
            database.journalDao().getAll().filter { entry ->
                (from == null || entry.date >= from.toString()) && (to == null || entry.date <= to.toString())
            }
        }

    suspend fun clearJournalEntries() = withContext(Dispatchers.IO) {
        database.withTransaction { database.journalDao().deleteAll() }
    }

    suspend fun clearRoutineHistory() = withContext(Dispatchers.IO) {
        database.withTransaction { database.routineDao().deleteAllCompletions() }
    }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        database.withTransaction {
            database.routineDao().deleteAllCompletions()
            database.goalDao().deleteAllLinks()
            database.goalDao().deleteAllGoals()
            database.reflectionDao().deleteAllReflections()
            database.gratitudeDao().deleteAll()
            database.dreamDao().deleteAll()
            database.musicDao().deleteAll()
            database.vocabularyDao().deleteAll()
            database.wisdomDao().deleteAll()
            database.personDao().deleteAll()
            database.personSelectionDao().deleteAll()
            database.customPersonDao().deleteAll()
            database.reflectionJournalDao().deleteAll()
            database.routineDao().deleteAllRoutines()
            database.journalDao().deleteAll()
        }
        settingsRepository.resetAll()
    }

    suspend fun buildEncryptedBackup(settings: DaylogSettings, password: CharArray): ByteArray =
        withContext(Dispatchers.Default) {
            val jsonBytes = buildBackupJson(settings).toByteArray(Charsets.UTF_8)
            try {
                AesGcmBackupCipher().encrypt(jsonBytes, password)
            } finally {
                jsonBytes.fill(0)
            }
        }

    suspend fun decryptVaultBackup(bytes: ByteArray, password: CharArray): BackupValidation =
        withContext(Dispatchers.Default) {
            val plain = AesGcmBackupCipher().decrypt(bytes, password)
            try {
                validateJson(plain.toString(Charsets.UTF_8))
            } finally {
                plain.fill(0)
            }
        }
}
