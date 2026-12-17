package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.ui.DaylogThemeChoice
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeParseException

data class BackupPreview(
    val createdAt: String?,
    val journalEntryCount: Int,
    val routineCount: Int,
    val completionCount: Int,
    val settingsIncluded: Boolean
)

sealed interface BackupValidation {
    data class Valid(val backup: DaylogBackupFile, val preview: BackupPreview) : BackupValidation
    data class Invalid(val errors: List<String>) : BackupValidation
}

/**
 * Validates a backup before anything is written. A backup is either fully
 * valid or rejected as a whole - restore never partially imports. Pure logic
 * (no Android, no database) so every rule is unit-testable.
 */
object BackupValidator {

    fun validateJson(json: String): BackupValidation {
        val parsed = try {
            BackupSerializer.deserialize(json)
        } catch (e: BackupParseException) {
            return BackupValidation.Invalid(listOf(e.message ?: "The file is not a valid Daylog backup."))
        }
        return validate(parsed)
    }

    fun validate(backup: DaylogBackupFile): BackupValidation {
        val errors = mutableListOf<String>()

        if (backup.app != DaylogVault.APP_ID) {
            errors += "This file was not created by Daylog (missing application identifier)."
        }
        val version = backup.backupVersion
        if (version == null) {
            errors += "Missing backup version."
        } else if (version != DaylogVault.CURRENT_BACKUP_VERSION) {
            errors += "Unsupported backup version $version (this version of Daylog supports version ${DaylogVault.CURRENT_BACKUP_VERSION})."
        }
        if (backup.encrypted == true) {
            errors += "Encrypted backups are not supported by this version of Daylog yet."
        }
        val createdAt = backup.createdAt
        if (createdAt != null && !isParseableDateTime(createdAt)) {
            errors += "Invalid backup creation date."
        }

        val data = backup.data
        if (data == null) {
            errors += "Missing backup data."
            return BackupValidation.Invalid(errors)
        }
        val entries = data.journalEntries
        val routines = data.routines
        val completions = data.routineCompletions
        if (entries == null) errors += "Missing journal entries."
        if (routines == null) errors += "Missing routines."
        if (completions == null) errors += "Missing routine completion records."

        val entryDates = mutableSetOf<String>()
        entries.orEmpty().forEachIndexed { index, entry ->
            val label = "Journal entry ${index + 1}"
            val date = entry.date
            if (date == null || parseDate(date) == null) {
                errors += "$label has an invalid date."
            } else if (!entryDates.add(date)) {
                errors += "Duplicate journal entry for date $date."
            }
            if (entry.text == null) errors += "$label is missing its text."
            val mood = entry.mood
            if (mood != null && Mood.fromName(mood) == null) {
                errors += "$label has an unknown mood \"$mood\"."
            }
            val updatedAt = entry.updatedAt
            if (updatedAt != null && updatedAt < 0) errors += "$label has an invalid updated-at timestamp."
        }

        val routineIds = mutableSetOf<Long>()
        routines.orEmpty().forEachIndexed { index, routine ->
            val label = "Routine ${index + 1}"
            val id = routine.id
            if (id == null || id <= 0) {
                errors += "$label has a missing or invalid identifier."
            } else if (!routineIds.add(id)) {
                errors += "Duplicate routine identifier $id."
            }
            if (routine.title.isNullOrBlank()) errors += "$label is missing its title."
            val createdAtValue = routine.createdAt
            if (createdAtValue != null && createdAtValue < 0) errors += "$label has an invalid creation timestamp."
        }

        val completionKeys = mutableSetOf<Pair<Long, String>>()
        completions.orEmpty().forEachIndexed { index, completion ->
            val label = "Completion record ${index + 1}"
            val routineId = completion.routineId
            val date = completion.date
            if (routineId == null || routineId !in routineIds) {
                errors += "$label references an unknown routine."
            }
            if (date == null || parseDate(date) == null) {
                errors += "$label has an invalid date."
            }
            if (completion.completed == null) errors += "$label is missing its completed status."
            if (routineId != null && date != null && !completionKeys.add(routineId to date)) {
                errors += "Duplicate completion record for routine $routineId on $date."
            }
        }

        data.settings?.let { settings ->
            val theme = settings.themeName
            if (theme != null && DaylogThemeChoice.entries.none { it.name.equals(theme, ignoreCase = true) }) {
                errors += "Unknown theme \"$theme\" in backup settings."
            }
            fun checkRange(label: String, value: Int?, range: IntRange) {
                if (value != null && value !in range) errors += "$label is out of range."
            }
            checkRange("Journal reminder hour", settings.journalReminderHour, 0..23)
            checkRange("Journal reminder minute", settings.journalReminderMinute, 0..59)
            checkRange("Routine reminder hour", settings.routineReminderHour, 0..23)
            checkRange("Routine reminder minute", settings.routineReminderMinute, 0..59)
        }

        return if (errors.isEmpty()) {
            BackupValidation.Valid(
                backup = backup,
                preview = BackupPreview(
                    createdAt = createdAt,
                    journalEntryCount = entries.orEmpty().size,
                    routineCount = routines.orEmpty().size,
                    completionCount = completions.orEmpty().size,
                    settingsIncluded = data.settings != null
                )
            )
        } else {
            BackupValidation.Invalid(errors)
        }
    }

    private fun parseDate(value: String): LocalDate? = try {
        LocalDate.parse(value)
    } catch (e: DateTimeParseException) {
        null
    }

    private fun isParseableDateTime(value: String): Boolean = try {
        LocalDateTime.parse(value)
        true
    } catch (e: DateTimeParseException) {
        false
    }
}
