package com.akshysasi.daylog.data.backup

import com.akshysasi.daylog.data.CustomPerson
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
import com.akshysasi.daylog.data.person.PersonCatalog
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.VocabularyEntry
import com.akshysasi.daylog.data.WisdomBookmark

enum class RestoreMode { MERGE, REPLACE }

data class RestorePlan(
    val entriesToInsert: List<JournalEntry>,
    val entriesSkipped: Int,
    /** Final local routine entities to insert (already carrying their final ids). */
    val routinesToInsert: List<Routine>,
    /** backup routine id -> local routine id to reference in completions. */
    val routineIdMap: Map<Long, Long>,
    val completionsToInsert: List<RoutineCompletion>,
    val completionsSkipped: Int,
    val reflectionsToInsert: List<ReflectionResponse> = emptyList(),
    val reflectionsSkipped: Int = 0,
    val goalsToInsert: List<Goal> = emptyList(),
    val goalsSkipped: Int = 0,
    val linksToInsert: List<GoalRoutineLink> = emptyList(),
    val gratitudesToInsert: List<GratitudeEntry> = emptyList(),
    val gratitudesSkipped: Int = 0,
    val dreamsToInsert: List<DreamEntry> = emptyList(),
    val musicToInsert: List<MusicEntry> = emptyList(),
    val vocabularyToInsert: List<VocabularyEntry> = emptyList(),
    val bookmarksToInsert: List<WisdomBookmark> = emptyList(),
    val personReflectionsToInsert: List<PersonReflection> = emptyList(),
    val customPeopleToInsert: List<CustomPerson> = emptyList(),
    val selectionsToInsert: List<PersonSelection> = emptyList(),
    val thoughtReflectionsToInsert: List<ReflectionEntry> = emptyList()
)

/**
 * Pure restore planning: decides exactly which rows to insert and how backup
 * routine ids map onto local ids, without touching the database. The caller
 * executes the plan inside a single Room transaction.
 *
 * Merge rules:
 * - Journal entries insert only when their date is new locally; existing
 *   entries are preserved (never overwritten).
 * - A backup routine reuses a local row when title+createdAt match (same
 *   routine backed up before), else keeps its id when that id is free, else
 *   is inserted under a fresh id. Completions always follow the mapping.
 * - Completion records insert only when their (routine, date) key is new.
 * Replace rules: everything is inserted as-is (ids preserved) into an
 * emptied database; the caller clears the tables in the same transaction.
 */
object RestorePlanner {

    fun plan(
        mode: RestoreMode,
        backup: DaylogBackupFile,
        existingEntries: List<JournalEntry>,
        existingRoutines: List<Routine>,
        existingCompletions: List<RoutineCompletion>,
        nowMillis: Long,
        existingReflections: List<ReflectionResponse> = emptyList(),
        existingGoals: List<Goal> = emptyList(),
        existingLinks: List<GoalRoutineLink> = emptyList(),
        existingGratitudes: List<GratitudeEntry> = emptyList(),
        existingDreams: List<DreamEntry> = emptyList(),
        existingMusic: List<MusicEntry> = emptyList(),
        existingVocabulary: List<VocabularyEntry> = emptyList(),
        existingBookmarks: List<WisdomBookmark> = emptyList(),
        existingPersonReflections: List<PersonReflection> = emptyList(),
        existingCustomPeople: List<CustomPerson> = emptyList(),
        existingSelections: List<PersonSelection> = emptyList(),
        existingThoughtReflections: List<ReflectionEntry> = emptyList()
    ): RestorePlan {
        val data = checkNotNull(backup.data) { "Backup has no data section." }
        val backupEntries = data.journalEntries.orEmpty().map { it.toEntity(nowMillis) }
        val backupRoutines = data.routines.orEmpty()
        val backupCompletions = data.routineCompletions.orEmpty()

        val effectiveExistingRoutines = if (mode == RestoreMode.REPLACE) emptyList() else existingRoutines
        val effectiveExistingEntries = if (mode == RestoreMode.REPLACE) emptyList() else existingEntries
        val effectiveExistingCompletions = if (mode == RestoreMode.REPLACE) emptyList() else existingCompletions

        // Journal entries
        val existingDates = effectiveExistingEntries.map { it.date }.toSet()
        val entriesToInsert = backupEntries.filter { it.date !in existingDates }
        val entriesSkipped = backupEntries.size - entriesToInsert.size

        // Routine id mapping
        val routineIdMap = mutableMapOf<Long, Long>()
        val routinesToInsert = mutableListOf<Routine>()
        val takenIds = effectiveExistingRoutines.map { it.id }.toMutableSet()
        var nextFreshId = (takenIds.maxOrNull() ?: 0L) + 1

        backupRoutines.forEach { backupRoutine ->
            val backupId = checkNotNull(backupRoutine.id)
            val title = backupRoutine.title.orEmpty()
            val createdAt = backupRoutine.createdAt ?: 0L

            val sameRoutineLocally = effectiveExistingRoutines.firstOrNull {
                it.title == title && it.createdAt == createdAt
            }
            when {
                sameRoutineLocally != null -> {
                    routineIdMap[backupId] = sameRoutineLocally.id
                }
                backupId !in takenIds -> {
                    takenIds.add(backupId)
                    routineIdMap[backupId] = backupId
                    routinesToInsert.add(backupRoutine.toEntity(backupId))
                }
                else -> {
                    while (nextFreshId in takenIds) nextFreshId++
                    takenIds.add(nextFreshId)
                    routineIdMap[backupId] = nextFreshId
                    routinesToInsert.add(backupRoutine.toEntity(nextFreshId))
                    nextFreshId++
                }
            }
        }

        // Completions (remapped, deduplicated against local keys)
        val existingKeys = effectiveExistingCompletions.map { it.routineId to it.date }.toSet()
        val seenKeys = mutableSetOf<Pair<Long, String>>()
        val completionsToInsert = mutableListOf<RoutineCompletion>()
        var completionsSkipped = 0
        backupCompletions.forEach { backupCompletion ->
            val localRoutineId = routineIdMap[backupCompletion.routineId]
            val date = backupCompletion.date
            val completed = backupCompletion.completed
            if (localRoutineId == null || date == null || completed == null) {
                completionsSkipped++
                return@forEach
            }
            val key = localRoutineId to date
            if (key in existingKeys || !seenKeys.add(key)) {
                completionsSkipped++
                return@forEach
            }
            completionsToInsert.add(
                RoutineCompletion(routineId = localRoutineId, date = date, completed = completed)
            )
        }

        // Reflections (v0.5): merge inserts only responses whose id is new locally.
        val effectiveExistingReflections = if (mode == RestoreMode.REPLACE) emptyList() else existingReflections
        val existingReflectionIds = effectiveExistingReflections.map { it.id }.toSet()
        val seenReflectionIds = mutableSetOf<Long>()
        val reflectionsToInsert = mutableListOf<ReflectionResponse>()
        var reflectionsSkipped = 0
        data.reflectionResponses.orEmpty().forEach { backupResponse ->
            val entity = backupResponse.toEntity(nowMillis)
            if (entity.id in existingReflectionIds || !seenReflectionIds.add(entity.id)) {
                reflectionsSkipped++
            } else {
                reflectionsToInsert.add(entity)
            }
        }

        // Goals (v0.5): merge inserts only goals whose id is new locally.
        val effectiveExistingGoals = if (mode == RestoreMode.REPLACE) emptyList() else existingGoals
        val existingGoalIds = effectiveExistingGoals.map { it.id }.toSet()
        val goalsToInsert = mutableListOf<Goal>()
        val insertedGoalIds = mutableSetOf<Long>()
        var goalsSkipped = 0
        data.goals.orEmpty().forEach { backupGoal ->
            val entity = backupGoal.toEntity(nowMillis)
            if (entity.id in existingGoalIds) {
                goalsSkipped++
            } else {
                goalsToInsert.add(entity)
                insertedGoalIds.add(entity.id)
            }
        }

        // Goal-routine links: only for goals inserted by this restore, with
        // routine ids remapped exactly like completions.
        val effectiveExistingLinks = if (mode == RestoreMode.REPLACE) emptyList() else existingLinks
        val existingLinkKeys = effectiveExistingLinks.map { it.goalId to it.routineId }.toSet()
        val seenLinkKeys = mutableSetOf<Pair<Long, Long>>()
        val linksToInsert = mutableListOf<GoalRoutineLink>()
        data.goalRoutineLinks.orEmpty().forEach { backupLink ->
            val goalId = backupLink.goalId
            val mappedRoutineId = routineIdMap[backupLink.routineId]
            if (goalId == null || goalId !in insertedGoalIds || mappedRoutineId == null) return@forEach
            val key = goalId to mappedRoutineId
            if (key in existingLinkKeys || !seenLinkKeys.add(key)) return@forEach
            linksToInsert.add(GoalRoutineLink(goalId = goalId, routineId = mappedRoutineId))
        }

        // Activity sections (v0.6). Merge preserves existing rows: gratitude by
        // unique date, everything else by id (and wisdom/person natural keys).
        val effGratitudes = if (mode == RestoreMode.REPLACE) emptyList() else existingGratitudes
        val effDreams = if (mode == RestoreMode.REPLACE) emptyList() else existingDreams
        val effMusic = if (mode == RestoreMode.REPLACE) emptyList() else existingMusic
        val effVocabulary = if (mode == RestoreMode.REPLACE) emptyList() else existingVocabulary
        val effBookmarks = if (mode == RestoreMode.REPLACE) emptyList() else existingBookmarks
        val effPersonReflections = if (mode == RestoreMode.REPLACE) emptyList() else existingPersonReflections

        val gratitudeDates = effGratitudes.map { it.date }.toMutableSet()
        val gratitudeTakenIds = effGratitudes.map { it.id }.toMutableSet()
        var gratitudeNextId = (gratitudeTakenIds.maxOrNull() ?: 0L) + 1
        val gratitudesToInsert = mutableListOf<GratitudeEntry>()
        var gratitudesSkipped = 0
        data.gratitudeEntries.orEmpty().forEach { backupEntry ->
            val entity = backupEntry.toEntity(nowMillis)
            if (entity.date in gratitudeDates) {
                gratitudesSkipped++
            } else {
                gratitudeDates.add(entity.date)
                val finalId = if (entity.id !in gratitudeTakenIds) {
                    gratitudeTakenIds.add(entity.id); entity.id
                } else {
                    while (gratitudeNextId in gratitudeTakenIds) gratitudeNextId++
                    gratitudeTakenIds.add(gratitudeNextId); gratitudeNextId++
                }
                gratitudesToInsert.add(if (finalId == entity.id) entity else entity.copy(id = finalId))
            }
        }

        fun <T> mergeById(
            existing: List<T>,
            idOf: (T) -> Long,
            incoming: List<T>
        ): List<T> {
            val taken = existing.map(idOf).toMutableSet()
            return incoming.filter { taken.add(idOf(it)) }
        }

        val dreamsToInsert = mergeById(effDreams, { it.id }, data.dreams.orEmpty().map { it.toEntity(nowMillis) })
        val musicToInsert = mergeById(effMusic, { it.id }, data.musicEntries.orEmpty().map { it.toEntity(nowMillis) })
        val vocabularyToInsert = mergeById(effVocabulary, { it.id }, data.vocabularyEntries.orEmpty().map { it.toEntity(nowMillis) })

        val existingBookmarkWisdomIds = effBookmarks.map { it.wisdomId }.toSet()
        val bookmarksToInsert = mergeById(effBookmarks, { it.id }, data.wisdomBookmarks.orEmpty().map { it.toEntity(nowMillis) })
            .filter { it.wisdomId !in existingBookmarkWisdomIds }

        val existingPersonKeys = effPersonReflections.map { it.personId to it.weekStartDate }.toSet()
        val personReflectionsToInsert = mergeById(
            effPersonReflections, { it.id }, data.personReflections.orEmpty().map { it.toEntity(nowMillis) }
        ).filter { (it.personId to it.weekStartDate) !in existingPersonKeys }

        // Custom people + weekly selections (v0.7). Merge preserves local rows:
        // custom people insert only on a free id; selections insert only for
        // weeks with no existing selection and only when their person resolves
        // against the final local universe (bundled catalog or surviving customs).
        val effCustomPeople = if (mode == RestoreMode.REPLACE) emptyList() else existingCustomPeople
        val effSelections = if (mode == RestoreMode.REPLACE) emptyList() else existingSelections
        val customPeopleToInsert = mergeById(
            effCustomPeople, { it.id }, data.customPeople.orEmpty().map { it.toEntity(nowMillis) }
        )
        // A pre-existing custom id only counts as the intended person when the
        // names agree; otherwise the backup selection would silently point at
        // a different local person and must be dropped.
        val backupCustomNamesById = data.customPeople.orEmpty().mapNotNull { person ->
            person.id?.let { it to person.name }
        }.toMap()
        val existingCustomNamesById = effCustomPeople.associate { it.id to it.name }
        val insertedCustomIds = customPeopleToInsert.map { it.id }.toSet()
        val takenWeeks = effSelections.map { it.weekStartDate }.toMutableSet()
        val takenSelectionIds = effSelections.map { it.id }.toMutableSet()
        val selectionsToInsert = mutableListOf<PersonSelection>()
        data.personSelections.orEmpty().forEach { backupSelection ->
            val entity = backupSelection.toEntity(nowMillis)
            val keyResolves = if (entity.personKey.startsWith("custom:")) {
                val customId = entity.personKey.removePrefix("custom:").toLongOrNull()
                customId != null && (
                    customId in insertedCustomIds ||
                        existingCustomNamesById[customId] == backupCustomNamesById[customId]
                    )
            } else {
                PersonCatalog.byId(entity.personKey) != null
            }
            if (entity.weekStartDate !in takenWeeks && entity.id !in takenSelectionIds && keyResolves) {
                takenWeeks.add(entity.weekStartDate)
                takenSelectionIds.add(entity.id)
                selectionsToInsert.add(entity)
            }
        }

        // Spontaneous reflections (v0.8): merge inserts only on a free id.
        val effThoughtReflections = if (mode == RestoreMode.REPLACE) emptyList() else existingThoughtReflections
        val thoughtReflectionsToInsert = mergeById(
            effThoughtReflections, { it.id }, data.reflections.orEmpty().map { it.toEntity(nowMillis) }
        )

        return RestorePlan(
            entriesToInsert = entriesToInsert,
            entriesSkipped = entriesSkipped,
            routinesToInsert = routinesToInsert,
            routineIdMap = routineIdMap,
            completionsToInsert = completionsToInsert,
            completionsSkipped = completionsSkipped,
            reflectionsToInsert = reflectionsToInsert,
            reflectionsSkipped = reflectionsSkipped,
            goalsToInsert = goalsToInsert,
            goalsSkipped = goalsSkipped,
            linksToInsert = linksToInsert,
            gratitudesToInsert = gratitudesToInsert,
            gratitudesSkipped = gratitudesSkipped,
            dreamsToInsert = dreamsToInsert,
            musicToInsert = musicToInsert,
            vocabularyToInsert = vocabularyToInsert,
            bookmarksToInsert = bookmarksToInsert,
            personReflectionsToInsert = personReflectionsToInsert,
            customPeopleToInsert = customPeopleToInsert,
            selectionsToInsert = selectionsToInsert,
            thoughtReflectionsToInsert = thoughtReflectionsToInsert
        )
    }
}
