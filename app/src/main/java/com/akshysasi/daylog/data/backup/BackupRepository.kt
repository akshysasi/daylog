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
    val settingsApplied: DaylogSettings?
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
        DaylogBackupFile(
            app = DaylogVault.APP_ID,
            backupVersion = DaylogVault.CURRENT_BACKUP_VERSION,
            createdAt = LocalDateTime.now().toString(),
            encrypted = false,
            data = BackupData(
                journalEntries = entries.map { it.toBackupEntry() },
                routines = routines.map { it.toBackupRoutine() },
                routineCompletions = completions.map { it.toBackupCompletion() },
                settings = settings.toBackupSettings()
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
                database.routineDao().deleteAllRoutines()
                database.journalDao().deleteAll()
            }
            val existingEntries = if (mode == RestoreMode.REPLACE) emptyList() else database.journalDao().getAll()
            val existingRoutines = if (mode == RestoreMode.REPLACE) emptyList() else database.routineDao().getAllRoutines()
            val existingCompletions =
                if (mode == RestoreMode.REPLACE) emptyList() else database.routineDao().getAllCompletions()

            val plan = RestorePlanner.plan(
                mode = mode,
                backup = valid,
                existingEntries = existingEntries,
                existingRoutines = existingRoutines,
                existingCompletions = existingCompletions,
                nowMillis = System.currentTimeMillis()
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

            outcome = RestoreOutcome(
                entriesInserted = plan.entriesToInsert.size,
                entriesSkipped = plan.entriesSkipped,
                routinesInserted = plan.routinesToInsert.size,
                completionsInserted = plan.completionsToInsert.size,
                completionsSkipped = plan.completionsSkipped,
                settingsApplied = null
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
            database.routineDao().deleteAllRoutines()
            database.journalDao().deleteAll()
        }
        settingsRepository.resetAll()
    }
}
