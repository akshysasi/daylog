package com.akshysasi.daylog.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Persisted user settings shown on the Settings screen. Pure data, defaults are Noir + reminders off. */
data class DaylogSettings(
    val themeName: String = DEFAULT_THEME,
    val journalReminderEnabled: Boolean = false,
    val journalReminderHour: Int = DEFAULT_JOURNAL_HOUR,
    val journalReminderMinute: Int = DEFAULT_JOURNAL_MINUTE,
    val routineReminderEnabled: Boolean = false,
    val routineReminderHour: Int = DEFAULT_ROUTINE_HOUR,
    val routineReminderMinute: Int = DEFAULT_ROUTINE_MINUTE,
    val textAnalysisEnabled: Boolean = true,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = DEFAULT_JOURNAL_HOUR,
    val dailyReminderMinute: Int = DEFAULT_JOURNAL_MINUTE
) {
    companion object {
        const val DEFAULT_THEME = "NOIR"
        const val DEFAULT_JOURNAL_HOUR = 20
        const val DEFAULT_JOURNAL_MINUTE = 0
        const val DEFAULT_ROUTINE_HOUR = 18
        const val DEFAULT_ROUTINE_MINUTE = 0
        val DEFAULT = DaylogSettings()
    }
}

private val Context.daylogDataStore: DataStore<Preferences> by preferencesDataStore(name = "daylog_settings")

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.daylogDataStore

    val settings: Flow<DaylogSettings> = dataStore.data
        .catch { error -> if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error }
        .map { prefs ->
            DaylogSettings(
                themeName = prefs[KEY_THEME] ?: DaylogSettings.DEFAULT_THEME,
                journalReminderEnabled = prefs[KEY_JOURNAL_ENABLED] ?: false,
                journalReminderHour = (prefs[KEY_JOURNAL_HOUR] ?: DaylogSettings.DEFAULT_JOURNAL_HOUR).coerceIn(0, 23),
                journalReminderMinute = (prefs[KEY_JOURNAL_MINUTE] ?: DaylogSettings.DEFAULT_JOURNAL_MINUTE).coerceIn(0, 59),
                routineReminderEnabled = prefs[KEY_ROUTINE_ENABLED] ?: false,
                routineReminderHour = (prefs[KEY_ROUTINE_HOUR] ?: DaylogSettings.DEFAULT_ROUTINE_HOUR).coerceIn(0, 23),
                routineReminderMinute = (prefs[KEY_ROUTINE_MINUTE] ?: DaylogSettings.DEFAULT_ROUTINE_MINUTE).coerceIn(0, 59),
                textAnalysisEnabled = prefs[KEY_TEXT_ANALYSIS_ENABLED] ?: true,
                dailyReminderEnabled = prefs[KEY_DAILY_ENABLED] ?: false,
                dailyReminderHour = (prefs[KEY_DAILY_HOUR] ?: DaylogSettings.DEFAULT_JOURNAL_HOUR).coerceIn(0, 23),
                dailyReminderMinute = (prefs[KEY_DAILY_MINUTE] ?: DaylogSettings.DEFAULT_JOURNAL_MINUTE).coerceIn(0, 59)
            )
        }

    suspend fun settingsFirst(): DaylogSettings = settings.first()

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        dataStore.edit {
            it[KEY_DAILY_ENABLED] = enabled
            it[KEY_DAILY_HOUR] = hour.coerceIn(0, 23)
            it[KEY_DAILY_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setTextAnalysisEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_TEXT_ANALYSIS_ENABLED] = enabled }
    }

    suspend fun setThemeName(themeName: String) {
        dataStore.edit { it[KEY_THEME] = themeName }
    }

    suspend fun setJournalReminder(enabled: Boolean, hour: Int, minute: Int) {
        dataStore.edit {
            it[KEY_JOURNAL_ENABLED] = enabled
            it[KEY_JOURNAL_HOUR] = hour.coerceIn(0, 23)
            it[KEY_JOURNAL_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setRoutineReminder(enabled: Boolean, hour: Int, minute: Int) {
        dataStore.edit {
            it[KEY_ROUTINE_ENABLED] = enabled
            it[KEY_ROUTINE_HOUR] = hour.coerceIn(0, 23)
            it[KEY_ROUTINE_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    /** ISO local date-time of the last successful backup, if any. Kept out of [DaylogSettings] backup payloads. */
    val lastBackupAt: Flow<String?> = dataStore.data
        .catch { error -> if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error }
        .map { it[KEY_LAST_BACKUP_AT] }

    suspend fun setLastBackupAt(isoDateTime: String) {
        dataStore.edit { it[KEY_LAST_BACKUP_AT] = isoDateTime }
    }

    /** Applies a full settings snapshot (used by backup restore) in a single DataStore edit. */
    suspend fun applyAll(settings: DaylogSettings) {
        dataStore.edit {
            it[KEY_THEME] = settings.themeName
            it[KEY_JOURNAL_ENABLED] = settings.journalReminderEnabled
            it[KEY_JOURNAL_HOUR] = settings.journalReminderHour.coerceIn(0, 23)
            it[KEY_JOURNAL_MINUTE] = settings.journalReminderMinute.coerceIn(0, 59)
            it[KEY_ROUTINE_ENABLED] = settings.routineReminderEnabled
            it[KEY_ROUTINE_HOUR] = settings.routineReminderHour.coerceIn(0, 23)
            it[KEY_ROUTINE_MINUTE] = settings.routineReminderMinute.coerceIn(0, 59)
            it[KEY_TEXT_ANALYSIS_ENABLED] = settings.textAnalysisEnabled
            it[KEY_DAILY_ENABLED] = settings.dailyReminderEnabled
            it[KEY_DAILY_HOUR] = settings.dailyReminderHour.coerceIn(0, 23)
            it[KEY_DAILY_MINUTE] = settings.dailyReminderMinute.coerceIn(0, 59)
        }
    }

    suspend fun resetAll() {
        dataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_name")
        val KEY_JOURNAL_ENABLED = booleanPreferencesKey("journal_reminder_enabled")
        val KEY_JOURNAL_HOUR = intPreferencesKey("journal_reminder_hour")
        val KEY_JOURNAL_MINUTE = intPreferencesKey("journal_reminder_minute")
        val KEY_ROUTINE_ENABLED = booleanPreferencesKey("routine_reminder_enabled")
        val KEY_ROUTINE_HOUR = intPreferencesKey("routine_reminder_hour")
        val KEY_ROUTINE_MINUTE = intPreferencesKey("routine_reminder_minute")
        val KEY_LAST_BACKUP_AT = stringPreferencesKey("last_backup_at")
        val KEY_TEXT_ANALYSIS_ENABLED = booleanPreferencesKey("text_analysis_enabled")
        val KEY_DAILY_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val KEY_DAILY_HOUR = intPreferencesKey("daily_reminder_hour")
        val KEY_DAILY_MINUTE = intPreferencesKey("daily_reminder_minute")
    }
}
