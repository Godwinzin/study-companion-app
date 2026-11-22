package com.studycompanion.ui.focus

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.FocusSessionEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.data.repository.FocusRepository
import com.studycompanion.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class FocusUiState(
    val active: FocusSessionEntity?,
    val todayMinutes: Int,
    val todaySessions: Int,
    val streakDays: Int,
    val goalMinutes: Int
)

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val repository: FocusRepository,
    private val subjects: SubjectRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()
    private val todayStart: Long = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()

    /** Looking back a year is plenty for a streak and keeps the query small. */
    private val streakSince: Long = LocalDate.now().minusDays(365).atStartOfDay(zone).toInstant().toEpochMilli()

    private val progress = combine(
        repository.observeMinutesSince(todayStart),
        repository.observeCompletedCountSince(todayStart),
        repository.observeStartTimesSince(streakSince)
    ) { minutes, count, starts -> Triple(minutes, count, computeStreak(starts)) }

    /** null means "still loading". */
    val uiState: StateFlow<FocusUiState?> = combine(
        repository.observeActive(),
        progress,
        prefs.dailyGoalMinutes
    ) { active, (minutes, count, streak), goal ->
        FocusUiState(active, minutes, count, streak, goal)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Consecutive days with focus time, ending today (or yesterday if today has none yet). */
    private fun computeStreak(starts: List<Long>): Int {
        val days = starts.map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSet()
        var day = LocalDate.now()
        if (day !in days) day = day.minusDays(1)
        var streak = 0
        while (day in days) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjects.observeSubjects().first().map { it.subject }

    fun setGoal(minutes: Int) {
        viewModelScope.launch { prefs.setDailyGoalMinutes(minutes) }
    }

    fun start(subjectId: Long?, minutes: Int) {
        viewModelScope.launch { repository.start(subjectId, minutes) }
    }

    fun pause(id: Long) {
        viewModelScope.launch { repository.pause(id) }
    }

    fun resume(id: Long) {
        viewModelScope.launch { repository.resume(id) }
    }

    fun stop(id: Long) {
        viewModelScope.launch { repository.stop(id) }
    }

    fun finishIfDue(id: Long) {
        viewModelScope.launch { repository.onTimerFinished(id) }
    }
}
