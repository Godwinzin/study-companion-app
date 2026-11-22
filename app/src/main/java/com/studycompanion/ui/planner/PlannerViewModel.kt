package com.studycompanion.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.ReminderEntity
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.data.repository.ReminderRepository
import com.studycompanion.domain.models.RepeatRule
import com.studycompanion.notifications.ReminderIntents
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val repository: ReminderRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    /** null means "still loading". */
    val reminders: StateFlow<List<ReminderEntity>?> = repository.observeReminders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Starts as false so the card does not flash before the saved choice is read. */
    val showReliabilityTip: StateFlow<Boolean> = prefs.reliabilityTipDismissed
        .map { dismissed -> !dismissed }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun dismissReliabilityTip() {
        viewModelScope.launch { prefs.setReliabilityTipDismissed(true) }
    }

    fun addReminder(title: String, triggerAt: Long, repeatRule: RepeatRule) {
        viewModelScope.launch { repository.addReminder(title, triggerAt, repeatRule) }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { repository.deleteReminder(id) }
    }

    fun complete(id: Long) {
        viewModelScope.launch { repository.complete(id) }
    }

    fun skip(id: Long) {
        viewModelScope.launch { repository.skip(id) }
    }

    fun snooze(id: Long) {
        viewModelScope.launch { repository.snooze(id, ReminderIntents.SNOOZE_MINUTES) }
    }
}