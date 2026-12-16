package com.akshysasi.daylog

import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.reminders.nextReminderDelayMillis
import com.akshysasi.daylog.ui.DaylogThemeChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

class SettingsAndReminderTest {

    @Test
    fun `default settings are Noir with reminders disabled`() {
        val defaults = DaylogSettings.DEFAULT
        assertEquals("NOIR", defaults.themeName)
        assertEquals(DaylogThemeChoice.NOIR, DaylogThemeChoice.fromName(defaults.themeName))
        assertFalse(defaults.journalReminderEnabled)
        assertFalse(defaults.routineReminderEnabled)
        assertEquals(20, defaults.journalReminderHour)
        assertEquals(18, defaults.routineReminderHour)
    }

    @Test
    fun `theme names round-trip and unknown names fall back to Noir`() {
        DaylogThemeChoice.entries.forEach { choice ->
            assertEquals(choice, DaylogThemeChoice.fromName(choice.name))
        }
        assertEquals(DaylogThemeChoice.NOIR, DaylogThemeChoice.fromName(null))
        assertEquals(DaylogThemeChoice.NOIR, DaylogThemeChoice.fromName("chartreuse"))
        assertEquals(DaylogThemeChoice.FOREST, DaylogThemeChoice.fromName("forest"))
    }

    @Test
    fun `reminder delay targets later today`() {
        val now = LocalDateTime.of(2026, 12, 16, 9, 0)
        val delayMinutes = TimeUnit.MILLISECONDS.toMinutes(nextReminderDelayMillis(20, 0, now))
        assertEquals(11 * 60L, delayMinutes)
    }

    @Test
    fun `reminder delay rolls to tomorrow once the time has passed`() {
        val now = LocalDateTime.of(2026, 12, 16, 21, 30)
        val delayMinutes = TimeUnit.MILLISECONDS.toMinutes(nextReminderDelayMillis(20, 0, now))
        assertEquals((24 * 60 - 90).toLong(), delayMinutes)
    }

    @Test
    fun `reminder delay is always positive`() {
        val now = LocalDateTime.of(2026, 12, 16, 20, 0)
        assertTrue(nextReminderDelayMillis(20, 0, now) > 0)
    }
}
