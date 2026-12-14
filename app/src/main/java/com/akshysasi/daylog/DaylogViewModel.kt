package com.akshysasi.daylog

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.akshysasi.daylog.data.DaylogDatabase
import com.akshysasi.daylog.data.JournalEntry
import com.akshysasi.daylog.data.Routine
import com.akshysasi.daylog.data.RoutineCompletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class DaylogViewModel(application: Application) : AndroidViewModel(application) {
    private val database = DaylogDatabase.get(application)

    fun journalFor(date: String): Flow<JournalEntry?> = database.journalDao().observe(date)
    fun routines(): Flow<List<Routine>> = database.routineDao().observeAll()
    fun completionsFor(date: String): Flow<List<RoutineCompletion>> = database.routineDao().observeCompletions(date)

    fun saveJournal(date: String, text: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            database.journalDao().save(JournalEntry(date, text))
            onSaved()
        }
    }

    fun addRoutine(title: String) {
        val cleanTitle = title.trim()
        if (cleanTitle.isNotEmpty()) viewModelScope.launch {
            database.routineDao().add(Routine(title = cleanTitle))
        }
    }

    fun setRoutineCompletion(routineId: Long, date: String, completed: Boolean) {
        viewModelScope.launch {
            database.routineDao().setCompletion(RoutineCompletion(routineId, date, completed))
        }
    }
}
