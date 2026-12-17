package com.akshysasi.daylog

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.export.BlockSegment
import com.akshysasi.daylog.data.export.BlockSpec
import com.akshysasi.daylog.data.export.JournalExportFilter
import com.akshysasi.daylog.data.export.JournalTextExporter
import com.akshysasi.daylog.data.export.PdfPaginator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExportTest {

    private val entries = listOf(
        JournalEntry(date = "2026-12-16", text = "Today was productive.", mood = Mood.GOOD.name),
        JournalEntry(date = "2026-12-15", text = "Another day of learning.\nSecond line.", mood = null),
        JournalEntry(date = "2026-12-14", text = "ഇന്ന് മലയാളത്തിൽ എഴുതുന്നു", mood = Mood.GREAT.name)
    )

    @Test
    fun `txt export formats header mood separators and unicode`() {
        val text = JournalTextExporter.format(entries, LocalDate.of(2026, 12, 17))
        assertTrue(text.startsWith("DAYLOG — PERSONAL JOURNAL"))
        assertTrue(text.contains("Exported on"))
        assertTrue(text.contains("Date: 16 December 2026\nMood: Good"))
        assertTrue(text.contains("Today was productive."))
        // separator between entries
        assertTrue(text.contains("----------------------------------------"))
        // entry without mood has no Mood line (the 15 Dec block)
        val fifteenth = text.substringAfter("15 December 2026")
        assertFalse(fifteenth.substringBefore("----------------------------------------").contains("Mood:"))
        // multiline preserved
        assertTrue(text.contains("Another day of learning.\nSecond line."))
        // Malayalam preserved
        assertTrue(text.contains("ഇന്ന് മലയാളത്തിൽ എഴുതുന്നു"))
        assertTrue(text.contains("Mood: Great"))
    }

    @Test
    fun `txt export handles empty entries`() {
        val text = JournalTextExporter.format(emptyList(), LocalDate.of(2026, 12, 17))
        assertTrue(text.contains("DAYLOG — PERSONAL JOURNAL"))
        assertTrue(text.contains("No journal entries yet."))
    }

    @Test
    fun `txt output encodes as utf-8`() {
        val text = JournalTextExporter.format(entries, LocalDate.of(2026, 12, 17))
        val decoded = text.toByteArray(Charsets.UTF_8).toString(Charsets.UTF_8)
        assertEquals(text, decoded)
        assertTrue(decoded.contains("മലയാളത്തിൽ"))
    }

    @Test
    fun `export range filter is inclusive and newest first`() {
        val ranged = JournalExportFilter.filter(entries, LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 16))
        assertEquals(listOf("2026-12-16", "2026-12-15"), ranged.map { it.date })
        val single = JournalExportFilter.filter(entries, LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14))
        assertEquals(listOf("2026-12-14"), single.map { it.date })
    }

    @Test
    fun `paginator keeps small content on one page`() {
        val blocks = listOf(
            BlockSpec(lineCount = 1, lineHeightPx = 20, spaceAfterPx = 10, keepWithNext = true, index = 0),
            BlockSpec(lineCount = 3, lineHeightPx = 20, spaceAfterPx = 0, index = 1)
        )
        val pages = PdfPaginator.paginate(blocks, pageCapacityPx = 200)
        assertEquals(1, pages.size)
        assertEquals(listOf(BlockSegment(0, 0, 1), BlockSegment(1, 0, 3)), pages[0])
    }

    @Test
    fun `paginator splits long blocks across pages by whole lines`() {
        val blocks = listOf(BlockSpec(lineCount = 25, lineHeightPx = 10, index = 0))
        val pages = PdfPaginator.paginate(blocks, pageCapacityPx = 100) // 10 lines per page
        assertEquals(3, pages.size)
        assertEquals(listOf(BlockSegment(0, 0, 10)), pages[0])
        assertEquals(listOf(BlockSegment(0, 10, 20)), pages[1])
        assertEquals(listOf(BlockSegment(0, 20, 25)), pages[2])
    }

    @Test
    fun `paginator moves a heading that would be stranded at a page bottom`() {
        val blocks = listOf(
            BlockSpec(lineCount = 9, lineHeightPx = 10, index = 0), // fills 90 of 100
            BlockSpec(lineCount = 1, lineHeightPx = 10, spaceAfterPx = 5, keepWithNext = true, index = 1),
            BlockSpec(lineCount = 2, lineHeightPx = 10, index = 2)
        )
        val pages = PdfPaginator.paginate(blocks, pageCapacityPx = 100)
        assertEquals(2, pages.size)
        // heading (block 1) starts page 2 together with following text
        assertEquals(BlockSegment(1, 0, 1), pages[1][0])
        assertEquals(BlockSegment(2, 0, 2), pages[1][1])
    }

    @Test
    fun `paginator returns one empty page for no blocks`() {
        val pages = PdfPaginator.paginate(emptyList(), pageCapacityPx = 500)
        assertEquals(1, pages.size)
        assertTrue(pages[0].isEmpty())
    }
}
