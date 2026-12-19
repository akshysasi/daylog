package com.akshysasi.daylog

import com.akshysasi.daylog.data.CustomPerson
import com.akshysasi.daylog.data.PersonSelection
import com.akshysasi.daylog.data.backup.BackupCustomPerson
import com.akshysasi.daylog.data.backup.BackupData
import com.akshysasi.daylog.data.backup.BackupPersonSelection
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.BackupValidator
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import com.akshysasi.daylog.data.backup.RestorePlanner
import com.akshysasi.daylog.data.person.PersonOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SohoPersonTest {

    private fun custom(id: Long, name: String) = CustomPerson(
        id = id, name = name, biography = "bio", field = "Poet",
        contributions = "one\ntwo", admiration = "admired", researchTopics = "topic one\ntopic two",
        createdAt = 10L, updatedAt = 20L
    )

    @Test
    fun `bundled and custom options resolve by key`() {
        val customs = listOf(custom(7L, "My Person"))
        assertEquals("Marie Curie", PersonOptions.resolve("marie-curie", customs)?.name)
        assertEquals("My Person", PersonOptions.resolve("custom:7", customs)?.name)
        assertNull(PersonOptions.resolve("custom:99", customs))
        assertNull(PersonOptions.resolve("nobody", customs))
        assertTrue(PersonOptions.resolve("custom:7", customs)!!.isCustom)
        assertEquals(listOf("one", "two"), PersonOptions.resolve("custom:7", customs)!!.contributions)
    }

    @Test
    fun `person search is case insensitive and blank returns all`() {
        val all = PersonOptions.all(listOf(custom(1L, "Zebra Writer")))
        assertEquals(all.size, PersonOptions.search(all, "  ").size)
        assertEquals(listOf("Marie Curie"), PersonOptions.search(all, "curie").map { it.name })
        assertEquals(listOf("Zebra Writer"), PersonOptions.search(all, "ZEBRA").map { it.name })
        assertTrue(PersonOptions.search(all, "nonexistent").isEmpty())
    }

    private fun backupFile(
        customs: List<BackupCustomPerson> = emptyList(),
        selections: List<BackupPersonSelection> = emptyList(),
        app: String = "SOHO",
        version: Int = 5
    ) = DaylogBackupFile(
        app = app, backupVersion = version, createdAt = "2026-12-19T10:00:00", encrypted = false,
        data = BackupData(
            journalEntries = emptyList(), routines = emptyList(), routineCompletions = emptyList(),
            customPeople = customs, personSelections = selections
        )
    )

    @Test
    fun `validator accepts SOHO and legacy Daylog backups`() {
        assertTrue(BackupValidator.validate(backupFile()) is BackupValidation.Valid)
        assertTrue(BackupValidator.validate(backupFile(app = "Daylog", version = 1)) is BackupValidation.Valid)
    }

    @Test
    fun `validator rejects duplicate weeks unknown people and bad customs`() {
        val dupWeek = backupFile(
            selections = listOf(
                BackupPersonSelection(id = 1L, personKey = "marie-curie", weekStartDate = "2026-12-14", selectedAt = 1L, source = "BUNDLED"),
                BackupPersonSelection(id = 2L, personKey = "alan-turing", weekStartDate = "2026-12-14", selectedAt = 2L, source = "BUNDLED")
            )
        )
        assertTrue((BackupValidator.validate(dupWeek) as BackupValidation.Invalid).errors.any { it.contains("Duplicate person selection") })

        val unknown = backupFile(
            selections = listOf(BackupPersonSelection(id = 1L, personKey = "custom:42", weekStartDate = "2026-12-14", selectedAt = 1L, source = "CUSTOM"))
        )
        assertTrue((BackupValidator.validate(unknown) as BackupValidation.Invalid).errors.any { it.contains("unknown person") })

        val blankName = backupFile(customs = listOf(BackupCustomPerson(id = 1L, name = " ")))
        assertTrue((BackupValidator.validate(blankName) as BackupValidation.Invalid).errors.any { it.contains("missing its name") })

        val resolves = backupFile(
            customs = listOf(BackupCustomPerson(id = 3L, name = "Zebra Writer")),
            selections = listOf(BackupPersonSelection(id = 1L, personKey = "custom:3", weekStartDate = "2026-12-14", selectedAt = 1L, source = "CUSTOM"))
        )
        assertTrue(BackupValidator.validate(resolves) is BackupValidation.Valid)
    }

    @Test
    fun `merge planner preserves existing week selection and inserts new weeks`() {
        val existingSelections = listOf(
            PersonSelection(id = 1L, personKey = "marie-curie", weekStartDate = "2026-12-14", selectedAt = 5L, source = "BUNDLED")
        )
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backupFile(
                selections = listOf(
                    BackupPersonSelection(id = 9L, personKey = "alan-turing", weekStartDate = "2026-12-14", selectedAt = 6L, source = "BUNDLED"),
                    BackupPersonSelection(id = 10L, personKey = "alan-turing", weekStartDate = "2026-12-21", selectedAt = 6L, source = "BUNDLED")
                )
            ),
            emptyList(), emptyList(), emptyList(), nowMillis = 0L,
            existingSelections = existingSelections
        )
        assertEquals(listOf("2026-12-21"), plan.selectionsToInsert.map { it.weekStartDate })
    }

    @Test
    fun `merge planner drops selections pointing at colliding custom people`() {
        val existingCustoms = listOf(custom(5L, "Local Person"))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backupFile(
                customs = listOf(BackupCustomPerson(id = 5L, name = "Backup Person")),
                selections = listOf(
                    BackupPersonSelection(id = 1L, personKey = "custom:5", weekStartDate = "2026-12-14", selectedAt = 1L, source = "CUSTOM")
                )
            ),
            emptyList(), emptyList(), emptyList(), nowMillis = 0L,
            existingCustomPeople = existingCustoms
        )
        // custom id 5 already taken by a different person -> not inserted, selection dropped
        assertTrue(plan.customPeopleToInsert.isEmpty())
        assertTrue(plan.selectionsToInsert.isEmpty())
    }

    @Test
    fun `merge planner keeps selection when custom names agree`() {
        val existingCustoms = listOf(custom(5L, "Same Person"))
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE,
            backupFile(
                customs = listOf(BackupCustomPerson(id = 5L, name = "Same Person")),
                selections = listOf(
                    BackupPersonSelection(id = 1L, personKey = "custom:5", weekStartDate = "2026-12-14", selectedAt = 1L, source = "CUSTOM")
                )
            ),
            emptyList(), emptyList(), emptyList(), nowMillis = 0L,
            existingCustomPeople = existingCustoms
        )
        assertTrue(plan.customPeopleToInsert.isEmpty())
        assertEquals(listOf("custom:5"), plan.selectionsToInsert.map { it.personKey })
    }
}
