package com.akshysasi.daylog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.akshysasi.daylog.data.DaylogDatabase
import com.akshysasi.daylog.data.DaylogSettings
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Mood
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import com.akshysasi.daylog.data.SettingsRepository
import com.akshysasi.daylog.reminders.ReminderScheduler
import com.akshysasi.daylog.ui.DaylogThemeChoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DaylogViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DaylogDatabase.get(application)
    private val settingsRepository = SettingsRepository(application)

    val settings: StateFlow<DaylogSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, DaylogSettings.DEFAULT)

    fun journalFor(date: String): Flow<JournalEntry?> = database.journalDao().observe(date)
    fun journalHistory(): Flow<List<JournalEntry>> = database.journalDao().observeAll()

    fun deleteJournal(date: String) {
        viewModelScope.launch { database.journalDao().delete(date) }
    }
    fun routines(): Flow<List<Routine>> = database.routineDao().observeAll()
    fun completionsFor(date: String): Flow<List<RoutineCompletion>> = database.routineDao().observeCompletions(date)
    fun allCompletions(): Flow<List<RoutineCompletion>> = database.routineDao().observeAllCompletions()

    fun saveJournal(date: String, text: String, mood: Mood? = null, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            database.journalDao().save(JournalEntry(date, text, mood = mood?.name))
            onSaved()
        }
    }

    fun setTheme(choice: DaylogThemeChoice) {
        viewModelScope.launch { settingsRepository.setThemeName(choice.name) }
    }

    fun setJournalReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setJournalReminder(enabled, hour, minute)
            val context = getApplication<Application>().applicationContext
            if (enabled) ReminderScheduler.scheduleJournal(context, hour, minute)
            else ReminderScheduler.cancelJournal(context)
        }
    }

    fun setRoutineReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            settingsRepository.setRoutineReminder(enabled, hour, minute)
            val context = getApplication<Application>().applicationContext
            if (enabled) ReminderScheduler.scheduleRoutine(context, hour, minute)
            else ReminderScheduler.cancelRoutine(context)
        }
    }

    fun addRoutine(title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            database.routineDao().add(Routine(title = cleanTitle))
        }
    }

    fun renameRoutine(routineId: Long, title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            database.routineDao().updateTitle(routineId, cleanTitle)
        }
    }

    fun deleteRoutine(routineId: Long) {
        viewModelScope.launch {
            database.withTransaction {
                database.routineDao().deleteCompletionsFor(routineId)
                database.routineDao().deleteRoutine(routineId)
            }
        }
    }

    fun setRoutineCompletion(routineId: Long, date: String, completed: Boolean) {
        viewModelScope.launch {
            database.routineDao().setCompletion(RoutineCompletion(routineId, date, completed))
        }
    }
}
