package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.data.Goal
import com.akshysasi.daylog.data.GoalRoutineLink
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.ReflectionResponse
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion

/**
 * Daylog Vault foundation (v0.4).
 *
 * Backups written in v0.4 are plain, **unencrypted** JSON (see [DaylogBackupFile.encrypted]).
 * This interface reserves the seam where password-based encryption can be added in a
 * future release without changing the backup file model: a new format version would
 * wrap the serialized JSON bytes with [BackupCipher] output. No encryption is
 * implemented in v0.4 and backups must never be described as encrypted.
 */
interface BackupCipher {
    val formatName: String
    suspend fun encrypt(plainJson: ByteArray, password: CharArray): ByteArray
    suspend fun decrypt(cipherBytes: ByteArray, password: CharArray): ByteArray
}

object DaylogVault {
    const val APP_ID = "Daylog"
    const val CURRENT_BACKUP_VERSION = 2
    val SUPPORTED_BACKUP_VERSIONS: Set<Int> = setOf(1, 2)
    const val FORMAT_PLAIN_JSON = "plain-json"
}

/** Root backup file. All fields nullable so malformed files parse first and fail in validation, never partially. */
data class DaylogBackupFile(
    var app: String? = null,
    var backupVersion: Int? = null,
    var createdAt: String? = null,
    var encrypted: Boolean? = null,
    var data: BackupData? = null
)

data class BackupData(
    var journalEntries: List<BackupJournalEntry>? = null,
    var routines: List<BackupRoutine>? = null,
    var routineCompletions: List<BackupRoutineCompletion>? = null,
    var settings: BackupSettings? = null,
    var reflectionResponses: List<BackupReflectionResponse>? = null,
    var goals: List<BackupGoal>? = null,
    var goalRoutineLinks: List<BackupGoalRoutineLink>? = null
)

data class BackupReflectionResponse(
    var id: Long? = null,
    var date: String? = null,
    var promptId: String? = null,
    var promptText: String? = null,
    var category: String? = null,
    var responseText: String? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupGoal(
    var id: Long? = null,
    var title: String? = null,
    var description: String? = null,
    var category: String? = null,
    var createdAt: Long? = null,
    var targetDate: String? = null,
    var progressType: String? = null,
    var manualTarget: Int? = null,
    var manualCurrent: Int? = null,
    var status: String? = null,
    var completedAt: Long? = null
)

data class BackupGoalRoutineLink(
    var goalId: Long? = null,
    var routineId: Long? = null
)

data class BackupJournalEntry(
    var date: String? = null,
    var text: String? = null,
    var updatedAt: Long? = null,
    var mood: String? = null
)

data class BackupRoutine(
    var id: Long? = null,
    var title: String? = null,
    var createdAt: Long? = null
)

data class BackupRoutineCompletion(
    var routineId: Long? = null,
    var date: String? = null,
    var completed: Boolean? = null
)

data class BackupSettings(
    var themeName: String? = null,
    var journalReminderEnabled: Boolean? = null,
    var journalReminderHour: Int? = null,
    var journalReminderMinute: Int? = null,
    var routineReminderEnabled: Boolean? = null,
    var routineReminderHour: Int? = null,
    var routineReminderMinute: Int? = null,
    var textAnalysisEnabled: Boolean? = null
)

fun BackupSettings.toDaylogSettings(fallback: DaylogSettings): DaylogSettings = DaylogSettings(
    themeName = themeName ?: fallback.themeName,
    journalReminderEnabled = journalReminderEnabled ?: fallback.journalReminderEnabled,
    journalReminderHour = (journalReminderHour ?: fallback.journalReminderHour).coerceIn(0, 23),
    journalReminderMinute = (journalReminderMinute ?: fallback.journalReminderMinute).coerceIn(0, 59),
    routineReminderEnabled = routineReminderEnabled ?: fallback.routineReminderEnabled,
    routineReminderHour = (routineReminderHour ?: fallback.routineReminderHour).coerceIn(0, 23),
    routineReminderMinute = (routineReminderMinute ?: fallback.routineReminderMinute).coerceIn(0, 59),
    textAnalysisEnabled = textAnalysisEnabled ?: fallback.textAnalysisEnabled
)

fun DaylogSettings.toBackupSettings(): BackupSettings = BackupSettings(
    themeName = themeName,
    journalReminderEnabled = journalReminderEnabled,
    journalReminderHour = journalReminderHour,
    journalReminderMinute = journalReminderMinute,
    routineReminderEnabled = routineReminderEnabled,
    routineReminderHour = routineReminderHour,
    routineReminderMinute = routineReminderMinute,
    textAnalysisEnabled = textAnalysisEnabled
)

fun JournalEntry.toBackupEntry(): BackupJournalEntry =
    BackupJournalEntry(date = date, text = text, updatedAt = updatedAt, mood = mood)

fun BackupJournalEntry.toEntity(fallbackUpdatedAt: Long): JournalEntry = JournalEntry(
    date = date.orEmpty(),
    text = text.orEmpty(),
    updatedAt = updatedAt ?: fallbackUpdatedAt,
    mood = mood
)

fun Routine.toBackupRoutine(): BackupRoutine =
    BackupRoutine(id = id, title = title, createdAt = createdAt)

fun BackupRoutine.toEntity(idOverride: Long): Routine = Routine(
    id = idOverride,
    title = title.orEmpty(),
    createdAt = createdAt ?: 0L
)

fun RoutineCompletion.toBackupCompletion(): BackupRoutineCompletion =
    BackupRoutineCompletion(routineId = routineId, date = date, completed = completed)

fun ReflectionResponse.toBackupResponse(): BackupReflectionResponse = BackupReflectionResponse(
    id = id, date = date, promptId = promptId, promptText = promptText,
    category = category, responseText = responseText, createdAt = createdAt, updatedAt = updatedAt
)

fun BackupReflectionResponse.toEntity(fallbackTime: Long): ReflectionResponse = ReflectionResponse(
    id = id ?: 0L,
    date = date.orEmpty(),
    promptId = promptId.orEmpty(),
    promptText = promptText.orEmpty(),
    category = category.orEmpty(),
    responseText = responseText.orEmpty(),
    createdAt = createdAt ?: fallbackTime,
    updatedAt = updatedAt ?: fallbackTime
)

fun Goal.toBackupGoal(): BackupGoal = BackupGoal(
    id = id, title = title, description = description, category = category, createdAt = createdAt,
    targetDate = targetDate, progressType = progressType, manualTarget = manualTarget,
    manualCurrent = manualCurrent, status = status, completedAt = completedAt
)

fun BackupGoal.toEntity(fallbackTime: Long): Goal = Goal(
    id = id ?: 0L,
    title = title.orEmpty(),
    description = description.orEmpty(),
    category = category.orEmpty(),
    createdAt = createdAt ?: fallbackTime,
    targetDate = targetDate,
    progressType = progressType.orEmpty(),
    manualTarget = manualTarget,
    manualCurrent = manualCurrent ?: 0,
    status = status.orEmpty(),
    completedAt = completedAt
)

fun GoalRoutineLink.toBackupLink(): BackupGoalRoutineLink =
    BackupGoalRoutineLink(goalId = goalId, routineId = routineId)
