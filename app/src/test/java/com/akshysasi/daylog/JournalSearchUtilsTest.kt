package com.akshysasi.daylog

import com.akshysasi.daylog.data.search.JournalSearchUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalSearchUtilsTest {

    @Test
    fun `like pattern escapes wildcards`() {
        assertEquals("50\\% ready\\_now\\\\", JournalSearchUtils.escapeLikePattern("50% ready_now\\"))
        assertEquals("plain", JournalSearchUtils.escapeLikePattern("plain"))
    }

    @Test
    fun `snippet finds keyword case-insensitively`() {
        val snippet = JournalSearchUtils.makeSnippet("Today was Productive and calm", "productive")
        assertEquals(10, snippet.matchStart)
        assertEquals("Productive".length, snippet.matchLength)
        assertEquals("Productive", snippet.text.substring(snippet.matchStart, snippet.matchStart + snippet.matchLength))
    }

    @Test
    fun `snippet falls back to the start when there is no match`() {
        val snippet = JournalSearchUtils.makeSnippet("A quiet evening walk", "mountain")
        assertEquals(-1, snippet.matchStart)
        assertEquals("A quiet evening walk", snippet.text)
    }

    @Test
    fun `empty query gives the start of the entry`() {
        val snippet = JournalSearchUtils.makeSnippet("  hello   world\nagain ", "  ")
        assertEquals(-1, snippet.matchStart)
        assertTrue(snippet.text.startsWith("hello world again"))
    }

    @Test
    fun `snippet supports Malayalam text`() {
        val snippet = JournalSearchUtils.makeSnippet("ഇന്ന് നല്ലൊരു ദിവസമാണ്, വളരെ സന്തോഷമുണ്ട്", "സന്തോഷമുണ്ട്")
        assertTrue(snippet.matchStart >= 0)
        assertEquals(
            "സന്തോഷമുണ്ട്",
            snippet.text.substring(snippet.matchStart, snippet.matchStart + snippet.matchLength)
        )
    }

    @Test
    fun `long text snippet is windowed around the match`() {
        val text = "a".repeat(200) + "needle" + "b".repeat(200)
        val snippet = JournalSearchUtils.makeSnippet(text, "needle")
        assertTrue(snippet.text.startsWith("…"))
        assertTrue(snippet.text.endsWith("…"))
        assertTrue(snippet.text.length < text.length)
        assertEquals("needle", snippet.text.substring(snippet.matchStart, snippet.matchStart + snippet.matchLength))
    }
}
