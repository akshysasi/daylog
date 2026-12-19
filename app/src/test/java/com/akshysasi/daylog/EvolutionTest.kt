package com.akshysasi.daylog

import com.akshysasi.daylog.data.GratitudeEntry
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.backup.BackupData
import com.akshysasi.daylog.data.backup.BackupGratitudeEntry
import com.akshysasi.daylog.data.backup.BackupValidation
import com.akshysasi.daylog.data.backup.BackupValidator
import com.akshysasi.daylog.data.backup.DaylogBackupFile
import com.akshysasi.daylog.data.backup.RestoreMode
import com.akshysasi.daylog.data.backup.RestorePlanner
import com.akshysasi.daylog.data.gratitude.GratitudePrompts
import com.akshysasi.daylog.data.guided.PromptSelector
import com.akshysasi.daylog.data.vocab.DictionaryApi
import com.akshysasi.daylog.ui.GratitudeImpactCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class EvolutionTest {

    private fun diary(date: String, score: Int?, at: Long?) =
        JournalEntry(date = date, text = "x", emotionalScore = score, emotionalScoreAt = at)

    private fun gratitude(date: String, score: Int?, at: Long?, id: Long = 1L) = GratitudeEntry(
        id = id, date = date, promptId = "g01", promptText = "I am grateful for…",
        responseText = "r", emotionalScore = score, emotionalScoreAt = at, createdAt = 0L, updatedAt = 0L
    )

    @Test
    fun `impact compares only paired sequential scores`() {
        val entries = listOf(
            diary("2026-12-14", 4, 100L),
            diary("2026-12-15", 5, 100L),
            diary("2026-12-16", 7, 100L),
            diary("2026-12-17", 6, null) // no diary timestamp
        )
        val gratitudes = listOf(
            gratitude("2026-12-14", 6, 200L, 1L), // +2 sequential
            gratitude("2026-12-15", 7, 200L, 2L), // +2 sequential
            gratitude("2026-12-16", 6, 200L, 3L), // -1 sequential
            gratitude("2026-12-17", 8, 200L, 4L)  // diary timestamp missing -> out of order
        )
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 17))
        assertEquals(3, result.pairs.size)
        assertEquals(1, result.outOfOrderCount)
        assertEquals(3, result.last30Days.pairedDays)
        assertEquals(5.3, result.last30Days.averageDiaryScore!!, 0.001)
        assertEquals(6.3, result.last30Days.averageGratitudeScore!!, 0.001)
        assertEquals(1.0, result.last30Days.averageDifference!!, 0.001)
        assertEquals(2, result.last30Days.improvedCount)
        assertEquals(1, result.last30Days.declinedCount)
        assertEquals(0, result.last30Days.unchangedCount)
        assertEquals(67, result.last30Days.improvedPercent)
    }

    @Test
    fun `gratitude recorded before diary is out of order`() {
        val entries = listOf(diary("2026-12-16", 4, 500L))
        val gratitudes = listOf(gratitude("2026-12-16", 7, 100L))
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 16))
        assertEquals(0, result.pairs.size)
        assertEquals(1, result.outOfOrderCount)
        assertNull(result.last30Days.averageDifference)
    }

    @Test
    fun `missing scores are never treated as zero`() {
        val entries = listOf(
            diary("2026-12-16", null, null),
            diary("2026-12-15", 5, 100L)
        )
        val gratitudes = listOf(
            gratitude("2026-12-16", 9, 200L, 1L),
            gratitude("2026-12-15", null, null, 2L)
        )
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 16))
        assertEquals(0, result.pairs.size)
        assertEquals(0, result.outOfOrderCount)
    }

    @Test
    fun `weekly and monthly windows use the pair date`() {
        // Today Wed 2026-12-16; week starts Mon 14th; month starts 1st.
        val entries = listOf(
            diary("2026-12-13", 3, 100L), // previous week, this month
            diary("2026-12-14", 4, 100L), // this week
            diary("2026-12-16", 5, 100L)  // this week
        )
        val gratitudes = listOf(
            gratitude("2026-12-13", 6, 200L, 1L),
            gratitude("2026-12-14", 6, 200L, 2L),
            gratitude("2026-12-16", 5, 200L, 3L)
        )
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 16))
        assertEquals(2, result.currentWeek.pairedDays)
        assertEquals(1.0, result.currentWeek.averageDifference!!, 0.001)
        assertEquals(3, result.currentMonth.pairedDays)
        assertEquals(1.7, result.currentMonth.averageDifference!!, 0.001)
        assertEquals(1, result.currentWeek.unchangedCount)
    }

    @Test
    fun `gratitude prompt rotation is deterministic and avoids recent`() {
        val date = LocalDate.of(2026, 12, 19)
        assertTrue(GratitudePrompts.ALL.size >= 30)
        val first = PromptSelector.rotate(GratitudePrompts.ALL, { it.id }, listOf("g01", "g02"), date)
        val second = PromptSelector.rotate(GratitudePrompts.ALL, { it.id }, listOf("g01", "g02"), date)
        assertEquals(first, second)
        assertTrue(first.none { it.id == "g01" || it.id == "g02" })
    }

    @Test
    fun `dictionary parser extracts definition pronunciation and example`() {
        val json = """[{"word":"serendipity","phonetics":[{"text":"/ˌser.ənˈdɪp.ə.ti/"}],"meanings":[{"partOfSpeech":"noun","definitions":[{"definition":"The fact of finding interesting things by chance.","example":"A happy serendipity."}]}]}]"""
        val result = DictionaryApi.parseResponse(json)
        assertEquals("serendipity", result?.word)
        assertEquals("/ˌser.ənˈdɪp.ə.ti/", result?.pronunciation)
        assertEquals("The fact of finding interesting things by chance.", result?.definition)
        assertEquals("A happy serendipity.", result?.example)
    }

    @Test
    fun `dictionary parser rejects malformed payloads`() {
        assertNull(DictionaryApi.parseResponse("not json"))
        assertNull(DictionaryApi.parseResponse("""{"error":"not found"}"""))
        assertNull(DictionaryApi.parseResponse("""[]"""))
    }

    @Test
    fun `validator rejects duplicate gratitude dates and bad scores`() {
        fun backupWith(gratitudes: List<BackupGratitudeEntry>) = DaylogBackupFile(
            app = "Daylog", backupVersion = 4, createdAt = "2026-12-19T10:00:00", encrypted = false,
            data = BackupData(
                journalEntries = emptyList(), routines = emptyList(), routineCompletions = emptyList(),
                gratitudeEntries = gratitudes
            )
        )
        val dup = backupWith(
            listOf(
                BackupGratitudeEntry(id = 1L, date = "2026-12-16", promptId = "g01", promptText = "p", responseText = "a"),
                BackupGratitudeEntry(id = 2L, date = "2026-12-16", promptId = "g02", promptText = "p", responseText = "b")
            )
        )
        assertTrue((BackupValidator.validate(dup) as BackupValidation.Invalid).errors.any { it.contains("Duplicate gratitude") })

        val badScore = backupWith(
            listOf(BackupGratitudeEntry(id = 1L, date = "2026-12-16", promptId = "g01", promptText = "p", responseText = "a", emotionalScore = 11, emotionalScoreAt = 5L))
        )
        assertTrue((BackupValidator.validate(badScore) as BackupValidation.Invalid).errors.any { it.contains("out of range") })

        val noTimestamp = backupWith(
            listOf(BackupGratitudeEntry(id = 1L, date = "2026-12-16", promptId = "g01", promptText = "p", responseText = "a", emotionalScore = 7, emotionalScoreAt = null))
        )
        assertTrue((BackupValidator.validate(noTimestamp) as BackupValidation.Invalid).errors.any { it.contains("without a timestamp") })
    }

    @Test
    fun `merge planner inserts gratitude by date and preserves existing`() {
        val existing = listOf(gratitude("2026-12-16", 5, 100L, id = 9L))
        val backupFile = DaylogBackupFile(
            app = "Daylog", backupVersion = 4, createdAt = "2026-12-19T10:00:00", encrypted = false,
            data = BackupData(
                gratitudeEntries = listOf(
                    BackupGratitudeEntry(id = 1L, date = "2026-12-16", promptId = "g01", promptText = "p", responseText = "backup copy", emotionalScore = 9, emotionalScoreAt = 5L),
                    BackupGratitudeEntry(id = 9L, date = "2026-12-15", promptId = "g02", promptText = "p", responseText = "older", emotionalScore = 8, emotionalScoreAt = 5L)
                )
            )
        )
        val plan = RestorePlanner.plan(
            RestoreMode.MERGE, backupFile, emptyList(), emptyList(), emptyList(), nowMillis = 0L,
            existingGratitudes = existing
        )
        // 16th exists locally -> skipped; 15th is new but id 9 is taken -> fresh id 10
        assertEquals(listOf("2026-12-15"), plan.gratitudesToInsert.map { it.date })
        assertEquals(listOf(10L), plan.gratitudesToInsert.map { it.id })
        assertEquals(1, plan.gratitudesSkipped)
    }
}
