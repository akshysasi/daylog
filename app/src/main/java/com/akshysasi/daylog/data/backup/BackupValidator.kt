package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.GoalCategory
import com.akshysasi.daylog.data.GoalProgressType
import com.akshysasi.daylog.data.GoalStatus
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
    val settingsIncluded: Boolean,
    val reflectionCount: Int = 0,
    val goalCount: Int = 0,
    val gratitudeCount: Int = 0,
    val dreamCount: Int = 0,
    val musicCount: Int = 0,
    val vocabularyCount: Int = 0,
    val customPersonCount: Int = 0,
    val selectionCount: Int = 0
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

        if (backup.app !in DaylogVault.ACCEPTED_APP_IDS) {
            errors += "This file was not created by SOHO (missing application identifier)."
        }
        val version = backup.backupVersion
        if (version == null) {
            errors += "Missing backup version."
        } else if (version !in DaylogVault.SUPPORTED_BACKUP_VERSIONS) {
            errors += "Unsupported backup version $version (this version of Daylog supports versions ${DaylogVault.SUPPORTED_BACKUP_VERSIONS.sorted().joinToString(", ")})."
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
            validateScorePair(label, entry.emotionalScore, entry.emotionalScoreAt, errors)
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

        // v0.5 sections are optional in the file so version 1 backups stay valid.
        val reflectionIds = mutableSetOf<Long>()
        data.reflectionResponses.orEmpty().forEachIndexed { index, response ->
            val label = "Reflection response ${index + 1}"
            val id = response.id
            if (id == null || id <= 0) {
                errors += "$label has a missing or invalid identifier."
            } else if (!reflectionIds.add(id)) {
                errors += "Duplicate reflection response identifier $id."
            }
            val date = response.date
            if (date == null || parseDate(date) == null) errors += "$label has an invalid date."
            if (response.promptId.isNullOrBlank()) errors += "$label is missing its prompt identifier."
            if (response.promptText.isNullOrBlank()) errors += "$label is missing its prompt text."
            if (response.responseText == null) errors += "$label is missing its response text."
            val created = response.createdAt
            if (created != null && created < 0) errors += "$label has an invalid creation timestamp."
            val updated = response.updatedAt
            if (updated != null && updated < 0) errors += "$label has an invalid updated timestamp."
        }

        val goalIds = mutableSetOf<Long>()
        data.goals.orEmpty().forEachIndexed { index, goal ->
            val label = "Goal ${index + 1}"
            val id = goal.id
            if (id == null || id <= 0) {
                errors += "$label has a missing or invalid identifier."
            } else if (!goalIds.add(id)) {
                errors += "Duplicate goal identifier $id."
            }
            if (goal.title.isNullOrBlank()) errors += "$label is missing its title."
            if (GoalCategory.fromName(goal.category) == null) errors += "$label has an unknown category."
            if (GoalProgressType.entries.none { it.name.equals(goal.progressType, ignoreCase = true) }) {
                errors += "$label has an unknown progress type."
            }
            if (goal.status != null && GoalStatus.entries.none { it.name.equals(goal.status, ignoreCase = true) }) {
                errors += "$label has an unknown status."
            }
            val targetDate = goal.targetDate
            if (targetDate != null && parseDate(targetDate) == null) errors += "$label has an invalid target date."
            val target = goal.manualTarget
            if (target != null && target < 0) errors += "$label has an invalid target value."
            val current = goal.manualCurrent
            if (current != null && current < 0) errors += "$label has an invalid current progress value."
            val created = goal.createdAt
            if (created != null && created < 0) errors += "$label has an invalid creation timestamp."
        }

        val linkKeys = mutableSetOf<Pair<Long, Long>>()
        data.goalRoutineLinks.orEmpty().forEachIndexed { index, link ->
            val label = "Goal-routine link ${index + 1}"
            val goalId = link.goalId
            val routineId = link.routineId
            if (goalId == null || goalId !in goalIds) errors += "$label references an unknown goal."
            if (routineId == null || routineId !in routineIds) errors += "$label references an unknown routine."
            if (goalId != null && routineId != null && !linkKeys.add(goalId to routineId)) {
                errors += "Duplicate goal-routine link for goal $goalId and routine $routineId."
            }
        }

        // v0.6 activity sections (optional in file so older backups stay valid).
        val gratitudeDates = mutableSetOf<String>()
        val gratitudeIds = mutableSetOf<Long>()
        data.gratitudeEntries.orEmpty().forEachIndexed { index, entry ->
            val label = "Gratitude entry ${index + 1}"
            val id = entry.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!gratitudeIds.add(id)) errors += "Duplicate gratitude entry identifier $id."
            val date = entry.date
            if (date == null || parseDate(date) == null) errors += "$label has an invalid date."
            else if (!gratitudeDates.add(date)) errors += "Duplicate gratitude entry for date $date."
            if (entry.promptId.isNullOrBlank()) errors += "$label is missing its prompt identifier."
            if (entry.promptText.isNullOrBlank()) errors += "$label is missing its prompt text."
            if (entry.responseText == null) errors += "$label is missing its response text."
            validateScorePair(label, entry.emotionalScore, entry.emotionalScoreAt, errors)
            checkTimestamp(label, entry.createdAt, errors)
            checkTimestamp(label, entry.updatedAt, errors)
        }

        val dreamIds = mutableSetOf<Long>()
        data.dreams.orEmpty().forEachIndexed { index, dream ->
            val label = "Dream ${index + 1}"
            val id = dream.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!dreamIds.add(id)) errors += "Duplicate dream identifier $id."
            if (dream.title.isNullOrBlank()) errors += "$label is missing its title."
            if (dream.description == null) errors += "$label is missing its description."
            val date = dream.date
            if (date == null || parseDate(date) == null) errors += "$label has an invalid date."
            checkTimestamp(label, dream.createdAt, errors)
            checkTimestamp(label, dream.updatedAt, errors)
        }

        val musicIds = mutableSetOf<Long>()
        data.musicEntries.orEmpty().forEachIndexed { index, music ->
            val label = "Music entry ${index + 1}"
            val id = music.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!musicIds.add(id)) errors += "Duplicate music entry identifier $id."
            if (music.title.isNullOrBlank()) errors += "$label is missing its title."
            if (music.artist.isNullOrBlank()) errors += "$label is missing its artist."
            val date = music.date
            if (date == null || parseDate(date) == null) errors += "$label has an invalid date."
            val score = music.emotionalScore
            if (score != null && score !in 1..10) errors += "$label has an emotional score out of range."
            checkTimestamp(label, music.createdAt, errors)
            checkTimestamp(label, music.updatedAt, errors)
        }

        val vocabularyIds = mutableSetOf<Long>()
        data.vocabularyEntries.orEmpty().forEachIndexed { index, vocab ->
            val label = "Vocabulary entry ${index + 1}"
            val id = vocab.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!vocabularyIds.add(id)) errors += "Duplicate vocabulary entry identifier $id."
            if (vocab.word.isNullOrBlank()) errors += "$label is missing its word."
            if (vocab.definition.isNullOrBlank()) errors += "$label is missing its definition."
            checkTimestamp(label, vocab.createdAt, errors)
            checkTimestamp(label, vocab.updatedAt, errors)
        }

        val bookmarkIds = mutableSetOf<Long>()
        val bookmarkWisdomIds = mutableSetOf<String>()
        data.wisdomBookmarks.orEmpty().forEachIndexed { index, bookmark ->
            val label = "Wisdom bookmark ${index + 1}"
            val id = bookmark.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!bookmarkIds.add(id)) errors += "Duplicate wisdom bookmark identifier $id."
            val wisdomId = bookmark.wisdomId
            if (wisdomId.isNullOrBlank()) errors += "$label is missing its wisdom identifier."
            else if (!bookmarkWisdomIds.add(wisdomId)) errors += "Duplicate wisdom bookmark for $wisdomId."
            checkTimestamp(label, bookmark.createdAt, errors)
            checkTimestamp(label, bookmark.updatedAt, errors)
        }

        val personIds = mutableSetOf<Long>()
        val personKeys = mutableSetOf<Pair<String, String>>()
        data.personReflections.orEmpty().forEachIndexed { index, reflection ->
            val label = "Person reflection ${index + 1}"
            val id = reflection.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!personIds.add(id)) errors += "Duplicate person reflection identifier $id."
            val personId = reflection.personId
            val weekStart = reflection.weekStartDate
            if (personId.isNullOrBlank()) errors += "$label is missing its person identifier."
            if (weekStart == null || parseDate(weekStart) == null) errors += "$label has an invalid week date."
            if (reflection.reflectionText == null) errors += "$label is missing its reflection text."
            if (personId != null && weekStart != null && !personKeys.add(personId to weekStart)) {
                errors += "Duplicate person reflection for $personId in week $weekStart."
            }
            checkTimestamp(label, reflection.createdAt, errors)
            checkTimestamp(label, reflection.updatedAt, errors)
        }

        val customIds = mutableSetOf<Long>()
        data.customPeople.orEmpty().forEachIndexed { index, person ->
            val label = "Custom person ${index + 1}"
            val id = person.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!customIds.add(id)) errors += "Duplicate custom person identifier $id."
            if (person.name.isNullOrBlank()) errors += "$label is missing its name."
            checkTimestamp(label, person.createdAt, errors)
            checkTimestamp(label, person.updatedAt, errors)
        }

        val selectionWeeks = mutableSetOf<String>()
        val selectionIds = mutableSetOf<Long>()
        data.personSelections.orEmpty().forEachIndexed { index, selection ->
            val label = "Person selection ${index + 1}"
            val id = selection.id
            if (id == null || id <= 0) errors += "$label has a missing or invalid identifier."
            else if (!selectionIds.add(id)) errors += "Duplicate person selection identifier $id."
            val week = selection.weekStartDate
            if (week == null || parseDate(week) == null) {
                errors += "$label has an invalid week date."
            } else if (!selectionWeeks.add(week)) {
                errors += "Duplicate person selection for week $week."
            }
            val key = selection.personKey
            val resolves = when {
                key.isNullOrBlank() -> false
                key.startsWith("custom:") -> key.removePrefix("custom:").toLongOrNull() in customIds
                else -> com.akshysasi.daylog.data.person.PersonCatalog.byId(key) != null
            }
            if (!resolves) errors += "$label references an unknown person."
            val source = selection.source
            if (source != null && source !in setOf("BUNDLED", "CUSTOM")) errors += "$label has an unknown source."
            checkTimestamp(label, selection.selectedAt, errors)
        }

        val thoughtIds = mutableSetOf<Long>()
        data.reflections.orEmpty().forEachIndexed { index, reflection ->
            val label = "Reflection ${index + 1}"
            val id = reflection.id
            if (id == null || id <= 0) {
                errors += "$label has a missing or invalid identifier."
            } else if (!thoughtIds.add(id)) {
                errors += "Duplicate reflection identifier $id."
            }
            if (reflection.content.isNullOrBlank()) errors += "$label is missing its content."
            val created = reflection.createdAt
            if (created == null || created < 0) errors += "$label has an invalid creation timestamp."
            checkTimestamp(label, reflection.updatedAt, errors)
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
            checkRange("Daily reminder hour", settings.dailyReminderHour, 0..23)
            checkRange("Daily reminder minute", settings.dailyReminderMinute, 0..59)
        }

        return if (errors.isEmpty()) {
            BackupValidation.Valid(
                backup = backup,
                preview = BackupPreview(
                    createdAt = createdAt,
                    journalEntryCount = entries.orEmpty().size,
                    routineCount = routines.orEmpty().size,
                    completionCount = completions.orEmpty().size,
                    settingsIncluded = data.settings != null,
                    reflectionCount = data.reflectionResponses.orEmpty().size,
                    goalCount = data.goals.orEmpty().size,
                    gratitudeCount = data.gratitudeEntries.orEmpty().size,
                    dreamCount = data.dreams.orEmpty().size,
                    musicCount = data.musicEntries.orEmpty().size,
                    vocabularyCount = data.vocabularyEntries.orEmpty().size,
                    customPersonCount = data.customPeople.orEmpty().size,
                    selectionCount = data.personSelections.orEmpty().size
                )
            )
        } else {
            BackupValidation.Invalid(errors)
        }
    }

    private fun validateScorePair(label: String, score: Int?, scoreAt: Long?, errors: MutableList<String>) {
        if (score != null && score !in 1..10) errors += "$label has an emotional score out of range."
        if (score != null && scoreAt == null) errors += "$label has an emotional score without a timestamp."
        if (score == null && scoreAt != null) errors += "$label has an emotional score timestamp without a score."
        if (scoreAt != null && scoreAt < 0) errors += "$label has an invalid emotional score timestamp."
    }

    private fun checkTimestamp(label: String, value: Long?, errors: MutableList<String>) {
        if (value != null && value < 0) errors += "$label has an invalid timestamp."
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
