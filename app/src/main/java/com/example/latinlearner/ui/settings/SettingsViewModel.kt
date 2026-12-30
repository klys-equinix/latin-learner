package com.example.latinlearner.ui.settings

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.latinlearner.data.StudyPrefs
import com.example.latinlearner.data.wordbase.WeeklyGoalEntity
import com.example.latinlearner.data.wordbase.WordbaseRepository
import kotlinx.coroutines.launch

/** App settings: the weekly reading goal and the daily new-word cap. */
class SettingsViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = StudyPrefs(app)
    private val wordbase = WordbaseRepository.create(app)

    /** Newly introduced cards per day, set by the user. */
    var newPerDay by mutableStateOf(prefs.newPerDay)
        private set

    /** The stored weekly goal; null until the goal row exists. */
    var weeklyGoal by mutableStateOf<WeeklyGoalEntity?>(null)
        private set

    init {
        viewModelScope.launch {
            wordbase.weeklyGoalFlow().collect { weeklyGoal = it }
        }
    }

    fun changeNewPerDay(value: Int) {
        prefs.newPerDay = value
        newPerDay = prefs.newPerDay
    }

    /** Overrides the weekly goal manually; automatic recalculation pauses. */
    fun changeWeeklyGoal(value: Int) {
        viewModelScope.launch { wordbase.overrideWeeklyGoal(value) }
    }

    /** Returns the weekly goal to automatic recalculation. */
    fun resetWeeklyGoal() {
        viewModelScope.launch { wordbase.resetWeeklyGoalAuto() }
    }
}
