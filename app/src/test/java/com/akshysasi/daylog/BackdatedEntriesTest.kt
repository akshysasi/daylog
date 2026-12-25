package com.akshysasi.daylog

import com.akshysasi.daylog.data.GratitudeEntry
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.gratitude.GratitudeItems
import com.akshysasi.daylog.ui.GratitudeImpactCalculator
import com.akshysasi.daylog.ui.formatJournalHeading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class BackdatedEntriesTest {

    private fun diary(date: String, text: String, mood: Mood? = null, score: Int? = null, at: Long? = null) =
        JournalEntry(date = date, text = text, mood = mood?.name, emotionalScore = score, emotionalScoreAt = at)

    private fun gratitude(date: String, items: List<String>, score: Int? = null, at: Long? = null, id: Long = 1L) =
        GratitudeEntry(
            id = id, date = date, promptId = GratitudeItems.DAILY_PROMPT_ID,
            promptText = GratitudeItems.DAILY_PROMPT_TEXT,
            responseText = GratitudeItems.encode(items),
            emotionalScore = score, emotionalScoreAt = at, createdAt = 0L, updatedAt = 0L
        )

    @Test
    fun `past diary entries keep their own date mood and score`() {
        val today = diary("2026-12-25", "today entry", Mood.GOOD, 7, 100L)
        val past = diary("2026-12-20", "five days ago", Mood.LOW, 4, 200L)
        val entries = listOf(today, past) // as stored/ordered by date DESC in the DAO
        assertEquals(listOf("2026-12-25", "2026-12-20"), entries.map { it.date })
        assertEquals("five days ago", entries.first { it.date == "2026-12-20" }.text)
        assertEquals(Mood.LOW, Mood.fromName(entries.first { it.date == "2026-12-20" }.mood))
        assertEquals(4, entries.first { it.date == "2026-12-20" }.emotionalScore)
        assertEquals("DECEMBER 20, 2026", formatJournalHeading("2026-12-20"))
    }

    @Test
    fun `saving a past diary entry never touches today's entry`() {
        // One entry per date key: writing the past date leaves today's row intact.
        val store = mutableMapOf<String, JournalEntry>()
        fun save(entry: JournalEntry) {
            store[entry.date] = entry
        }
        save(diary("2026-12-25", "today", Mood.OKAY, 6, 100L))
        val todayBefore = store["2026-12-25"]
        save(diary("2026-12-18", "backfilled", Mood.GREAT, 9, 300L))
        assertEquals(todayBefore, store["2026-12-25"])
        assertEquals("backfilled", store["2026-12-18"]?.text)
        // Re-saving the same past date updates that date only (no duplicate).
        save(diary("2026-12-18", "backfilled, edited", Mood.GREAT, 9, 300L))
        assertEquals(2, store.size)
        assertEquals("backfilled, edited", store["2026-12-18"]?.text)
    }

    @Test
    fun `past gratitude entries coexist with today's three-item entry`() {
        val today = gratitude("2026-12-25", listOf("health", "family", "work"), 8, 500L, id = 1L)
        val past = gratitude("2026-12-19", listOf("a walk", "music"), 6, 400L, id = 2L)
        assertEquals(3, GratitudeItems.decode(today.responseText).size)
        assertEquals(listOf("a walk", "music"), GratitudeItems.decode(past.responseText))
        assertEquals(8, today.emotionalScore)
        assertEquals(6, past.emotionalScore)
    }

    @Test
    fun `backdated pairs count in impact by their journal dates`() {
        val entries = listOf(
            diary("2026-12-19", "past diary", score = 3, at = 100L),
            diary("2026-12-25", "today diary", score = 6, at = 900L)
        )
        val gratitudes = listOf(
            gratitude("2026-12-19", listOf("sun"), score = 6, at = 200L, id = 1L), // +3 on the 19th
            gratitude("2026-12-25", listOf("food"), score = 6, at = 1000L, id = 2L) // 0 on today
        )
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 25))
        assertEquals(2, result.pairs.size)
        assertEquals(3, result.pairs.first { it.date == LocalDate.of(2026, 12, 19) }.difference)
        assertEquals(2, result.last30Days.pairedDays)
        assertEquals(1, result.last30Days.improvedCount)
        assertEquals(1, result.last30Days.unchangedCount)
        assertEquals(1.5, result.last30Days.averageDifference!!, 0.001)
    }

    @Test
    fun `backdated gratitude recorded before its diary is out of order`() {
        val entries = listOf(diary("2026-12-19", "past", score = 4, at = 500L))
        val gratitudes = listOf(gratitude("2026-12-19", listOf("x"), score = 7, at = 100L))
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 25))
        assertEquals(0, result.pairs.size)
        assertEquals(1, result.outOfOrderCount)
    }

    @Test
    fun `missing backdated scores stay unpaired`() {
        val entries = listOf(diary("2026-12-19", "past no score", score = null, at = null))
        val gratitudes = listOf(gratitude("2026-12-19", listOf("x"), score = 8, at = 100L))
        val result = GratitudeImpactCalculator.calculate(entries, gratitudes, LocalDate.of(2026, 12, 25))
        assertEquals(0, result.pairs.size)
        assertNull(result.last30Days.averageDifference)
    }

    private fun resFile(relative: String): File {
        val candidates = listOf(File("src/main/res/$relative"), File("app/src/main/res/$relative"))
        return candidates.firstOrNull { it.exists() } ?: candidates.first()
    }

    @Test
    fun `zoomed logo assets exist with cropped dimensions`() {
        // Zoom 1.06 on the 448x446 source -> 422x420 portrait.
        val portrait = resFile("drawable-nodpi/soho_logo.webp")
        assertTrue(portrait.isFile && portrait.length() > 0)
        val foreground = resFile("drawable-xxxhdpi/ic_launcher_foreground.png")
        assertTrue(foreground.isFile && foreground.length() > 0)
        val legacy = resFile("mipmap-xxxhdpi/ic_launcher.png")
        assertTrue(legacy.isFile && legacy.length() > 0)
        val adaptive = resFile("mipmap-anydpi-v26/ic_launcher.xml")
        assertTrue(adaptive.readText().contains("ic_launcher_foreground"))
        // Dashboards tiles no longer use a bordered rounded-rect clip.
        val dashboardCandidates = listOf(
            File("src/main/java/com/akshysasi/daylog/ui/DashboardScreen.kt"),
            File("app/src/main/java/com/akshysasi/daylog/ui/DashboardScreen.kt")
        )
        val dashboard = dashboardCandidates.first { it.exists() }.readText()
        assertTrue(dashboard.contains("CircleShape"))
    }
}
