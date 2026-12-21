package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.CustomPerson
import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.data.DreamEntry
import com.akshysasi.daylog.data.Goal
import com.akshysasi.daylog.data.GoalRoutineLink
import com.akshysasi.daylog.data.GratitudeEntry
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.MusicEntry
import com.akshysasi.daylog.data.PersonReflection
import com.akshysasi.daylog.data.PersonSelection
import com.akshysasi.daylog.data.ReflectionEntry
import com.akshysasi.daylog.data.ReflectionResponse
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.VocabularyEntry
import com.akshysasi.daylog.data.WisdomBookmark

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
    const val APP_ID = "SOHO"
    const val LEGACY_APP_ID = "Daylog"
    val ACCEPTED_APP_IDS: Set<String> = setOf(APP_ID, LEGACY_APP_ID)
    const val CURRENT_BACKUP_VERSION = 6
    val SUPPORTED_BACKUP_VERSIONS: Set<Int> = setOf(1, 2, 3, 4, 5, 6)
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
    var goalRoutineLinks: List<BackupGoalRoutineLink>? = null,
    var gratitudeEntries: List<BackupGratitudeEntry>? = null,
    var dreams: List<BackupDream>? = null,
    var musicEntries: List<BackupMusicEntry>? = null,
    var vocabularyEntries: List<BackupVocabularyEntry>? = null,
    var wisdomBookmarks: List<BackupWisdomBookmark>? = null,
    var personReflections: List<BackupPersonReflection>? = null,
    var customPeople: List<BackupCustomPerson>? = null,
    var personSelections: List<BackupPersonSelection>? = null,
    var reflections: List<BackupReflectionEntry>? = null
)

data class BackupReflectionEntry(
    var id: Long? = null,
    var title: String? = null,
    var content: String? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupCustomPerson(
    var id: Long? = null,
    var name: String? = null,
    var biography: String? = null,
    var field: String? = null,
    var contributions: String? = null,
    var admiration: String? = null,
    var researchTopics: String? = null,
    var imageUrl: String? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupPersonSelection(
    var id: Long? = null,
    var personKey: String? = null,
    var weekStartDate: String? = null,
    var selectedAt: Long? = null,
    var source: String? = null
)

data class BackupGratitudeEntry(
    var id: Long? = null,
    var date: String? = null,
    var promptId: String? = null,
    var promptText: String? = null,
    var responseText: String? = null,
    var emotionalScore: Int? = null,
    var emotionalScoreAt: Long? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupDream(
    var id: Long? = null,
    var title: String? = null,
    var description: String? = null,
    var date: String? = null,
    var emotions: String? = null,
    var tags: String? = null,
    var interpretation: String? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupMusicEntry(
    var id: Long? = null,
    var title: String? = null,
    var artist: String? = null,
    var album: String? = null,
    var artworkUrl: String? = null,
    var date: String? = null,
    var emotionalScore: Int? = null,
    var feeling: String? = null,
    var notes: String? = null,
    var favourite: Boolean? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupVocabularyEntry(
    var id: Long? = null,
    var word: String? = null,
    var definition: String? = null,
    var exampleSentence: String? = null,
    var language: String? = null,
    var pronunciation: String? = null,
    var notes: String? = null,
    var favourite: Boolean? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupWisdomBookmark(
    var id: Long? = null,
    var wisdomId: String? = null,
    var reflectionText: String? = null,
    var isFavourite: Boolean? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
)

data class BackupPersonReflection(
    var id: Long? = null,
    var personId: String? = null,
    var weekStartDate: String? = null,
    var reflectionText: String? = null,
    var createdAt: Long? = null,
    var updatedAt: Long? = null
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
    var mood: String? = null,
    var emotionalScore: Int? = null,
    var emotionalScoreAt: Long? = null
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
    var textAnalysisEnabled: Boolean? = null,
    var dailyReminderEnabled: Boolean? = null,
    var dailyReminderHour: Int? = null,
    var dailyReminderMinute: Int? = null
)

fun BackupSettings.toDaylogSettings(fallback: DaylogSettings): DaylogSettings = DaylogSettings(
    themeName = themeName ?: fallback.themeName,
    journalReminderEnabled = journalReminderEnabled ?: fallback.journalReminderEnabled,
    journalReminderHour = (journalReminderHour ?: fallback.journalReminderHour).coerceIn(0, 23),
    journalReminderMinute = (journalReminderMinute ?: fallback.journalReminderMinute).coerceIn(0, 59),
    routineReminderEnabled = routineReminderEnabled ?: fallback.routineReminderEnabled,
    routineReminderHour = (routineReminderHour ?: fallback.routineReminderHour).coerceIn(0, 23),
    routineReminderMinute = (routineReminderMinute ?: fallback.routineReminderMinute).coerceIn(0, 59),
    textAnalysisEnabled = textAnalysisEnabled ?: fallback.textAnalysisEnabled,
    dailyReminderEnabled = dailyReminderEnabled ?: fallback.dailyReminderEnabled,
    dailyReminderHour = (dailyReminderHour ?: fallback.dailyReminderHour).coerceIn(0, 23),
    dailyReminderMinute = (dailyReminderMinute ?: fallback.dailyReminderMinute).coerceIn(0, 59)
)

fun DaylogSettings.toBackupSettings(): BackupSettings = BackupSettings(
    themeName = themeName,
    journalReminderEnabled = journalReminderEnabled,
    journalReminderHour = journalReminderHour,
    journalReminderMinute = journalReminderMinute,
    routineReminderEnabled = routineReminderEnabled,
    routineReminderHour = routineReminderHour,
    routineReminderMinute = routineReminderMinute,
    textAnalysisEnabled = textAnalysisEnabled,
    dailyReminderEnabled = dailyReminderEnabled,
    dailyReminderHour = dailyReminderHour,
    dailyReminderMinute = dailyReminderMinute
)

fun JournalEntry.toBackupEntry(): BackupJournalEntry = BackupJournalEntry(
    date = date, text = text, updatedAt = updatedAt, mood = mood,
    emotionalScore = emotionalScore, emotionalScoreAt = emotionalScoreAt
)

fun BackupJournalEntry.toEntity(fallbackUpdatedAt: Long): JournalEntry = JournalEntry(
    date = date.orEmpty(),
    text = text.orEmpty(),
    updatedAt = updatedAt ?: fallbackUpdatedAt,
    mood = mood,
    emotionalScore = emotionalScore,
    emotionalScoreAt = emotionalScoreAt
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

fun GratitudeEntry.toBackupGratitude(): BackupGratitudeEntry = BackupGratitudeEntry(
    id = id, date = date, promptId = promptId, promptText = promptText, responseText = responseText,
    emotionalScore = emotionalScore, emotionalScoreAt = emotionalScoreAt, createdAt = createdAt, updatedAt = updatedAt
)

fun BackupGratitudeEntry.toEntity(fallbackTime: Long): GratitudeEntry = GratitudeEntry(
    id = id ?: 0L, date = date.orEmpty(), promptId = promptId.orEmpty(), promptText = promptText.orEmpty(),
    responseText = responseText.orEmpty(), emotionalScore = emotionalScore, emotionalScoreAt = emotionalScoreAt,
    createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun DreamEntry.toBackupDream(): BackupDream = BackupDream(
    id = id, title = title, description = description, date = date, emotions = emotions,
    tags = tags, interpretation = interpretation, createdAt = createdAt, updatedAt = updatedAt
)

fun BackupDream.toEntity(fallbackTime: Long): DreamEntry = DreamEntry(
    id = id ?: 0L, title = title.orEmpty(), description = description.orEmpty(), date = date.orEmpty(),
    emotions = emotions.orEmpty(), tags = tags.orEmpty(), interpretation = interpretation.orEmpty(),
    createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun MusicEntry.toBackupMusic(): BackupMusicEntry = BackupMusicEntry(
    id = id, title = title, artist = artist, album = album, artworkUrl = artworkUrl, date = date,
    emotionalScore = emotionalScore, feeling = feeling, notes = notes, favourite = favourite,
    createdAt = createdAt, updatedAt = updatedAt
)

fun BackupMusicEntry.toEntity(fallbackTime: Long): MusicEntry = MusicEntry(
    id = id ?: 0L, title = title.orEmpty(), artist = artist.orEmpty(), album = album, artworkUrl = artworkUrl,
    date = date.orEmpty(), emotionalScore = emotionalScore, feeling = feeling, notes = notes.orEmpty(),
    favourite = favourite ?: false, createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun VocabularyEntry.toBackupVocabulary(): BackupVocabularyEntry = BackupVocabularyEntry(
    id = id, word = word, definition = definition, exampleSentence = exampleSentence, language = language,
    pronunciation = pronunciation, notes = notes, favourite = favourite, createdAt = createdAt, updatedAt = updatedAt
)

fun BackupVocabularyEntry.toEntity(fallbackTime: Long): VocabularyEntry = VocabularyEntry(
    id = id ?: 0L, word = word.orEmpty(), definition = definition.orEmpty(), exampleSentence = exampleSentence,
    language = language.orEmpty(), pronunciation = pronunciation, notes = notes.orEmpty(),
    favourite = favourite ?: false, createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun WisdomBookmark.toBackupBookmark(): BackupWisdomBookmark = BackupWisdomBookmark(
    id = id, wisdomId = wisdomId, reflectionText = reflectionText, isFavourite = isFavourite,
    createdAt = createdAt, updatedAt = updatedAt
)

fun BackupWisdomBookmark.toEntity(fallbackTime: Long): WisdomBookmark = WisdomBookmark(
    id = id ?: 0L, wisdomId = wisdomId.orEmpty(), reflectionText = reflectionText,
    isFavourite = isFavourite ?: false, createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun PersonReflection.toBackupPersonReflection(): BackupPersonReflection = BackupPersonReflection(
    id = id, personId = personId, weekStartDate = weekStartDate, reflectionText = reflectionText,
    createdAt = createdAt, updatedAt = updatedAt
)

fun BackupPersonReflection.toEntity(fallbackTime: Long): PersonReflection = PersonReflection(
    id = id ?: 0L, personId = personId.orEmpty(), weekStartDate = weekStartDate.orEmpty(),
    reflectionText = reflectionText.orEmpty(), createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun CustomPerson.toBackupCustomPerson(): BackupCustomPerson = BackupCustomPerson(
    id = id, name = name, biography = biography, field = field, contributions = contributions,
    admiration = admiration, researchTopics = researchTopics, imageUrl = imageUrl,
    createdAt = createdAt, updatedAt = updatedAt
)

fun BackupCustomPerson.toEntity(fallbackTime: Long): CustomPerson = CustomPerson(
    id = id ?: 0L, name = name.orEmpty(), biography = biography.orEmpty(), field = field.orEmpty(),
    contributions = contributions.orEmpty(), admiration = admiration.orEmpty(),
    researchTopics = researchTopics.orEmpty(), imageUrl = imageUrl,
    createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)

fun PersonSelection.toBackupSelection(): BackupPersonSelection = BackupPersonSelection(
    id = id, personKey = personKey, weekStartDate = weekStartDate, selectedAt = selectedAt, source = source
)

fun BackupPersonSelection.toEntity(fallbackTime: Long): PersonSelection = PersonSelection(
    id = id ?: 0L, personKey = personKey.orEmpty(), weekStartDate = weekStartDate.orEmpty(),
    selectedAt = selectedAt ?: fallbackTime, source = source.orEmpty()
)

fun ReflectionEntry.toBackupReflection(): BackupReflectionEntry = BackupReflectionEntry(
    id = id, title = title, content = content, createdAt = createdAt, updatedAt = updatedAt
)

fun BackupReflectionEntry.toEntity(fallbackTime: Long): ReflectionEntry = ReflectionEntry(
    id = id ?: 0L, title = title, content = content.orEmpty(),
    createdAt = createdAt ?: fallbackTime, updatedAt = updatedAt ?: fallbackTime
)
