package com.akshysasi.daylog

import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoodTest {

    @Test
    fun `mood round-trips through its stored name`() {
        Mood.entries.forEach { mood ->
            assertEquals(mood, Mood.fromName(mood.name))
        }
        assertEquals(5, Mood.entries.size)
        assertEquals("Great", Mood.GREAT.label)
        assertEquals("Difficult", Mood.DIFFICULT.label)
    }

    @Test
    fun `mood is optional and unknown values are treated as absent`() {
        assertNull(Mood.fromName(null))
        assertNull(Mood.fromName(""))
        assertNull(Mood.fromName("ecstatic"))
        assertEquals(Mood.GOOD, Mood.fromName("good"))
    }

    @Test
    fun `existing entries without a mood remain valid`() {
        val legacy = JournalEntry(date = "2026-12-14", text = "quiet day")
        assertNull(legacy.mood)
        val withMood = JournalEntry(date = "2026-12-15", text = "fine", mood = Mood.OKAY.name)
        assertEquals(Mood.OKAY, Mood.fromName(withMood.mood))
    }
}
