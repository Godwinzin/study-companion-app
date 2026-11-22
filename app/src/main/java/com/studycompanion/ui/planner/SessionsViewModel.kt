package com.studycompanion.ui.planner


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.data.local.entities.StudySessionEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.SessionRepository
import com.studycompanion.data.repository.SubjectRepository
import com.studycompanion.domain.models.SessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

@HiltViewModel
class SessionsViewModel @Inject constructor(
    private val sessions: SessionRepository,
    private val subjects: SubjectRepository
) : ViewModel() {

    private val startOfToday: Long = LocalDate.now()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** null means "still loading". */
    val items: StateFlow<List<SessionListItem>?> = sessions.observeSessions(startOfToday)
        .map { buildItems(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjects.observeSubjects().first().map { it.subject }

    fun addSession(title: String, subjectId: Long?, startAt: Long, durationMinutes: Int, remind: Boolean) {
        viewModelScope.launch { sessions.addSession(title, subjectId, startAt, durationMinutes, remind) }
    }

    fun markCompleted(session: StudySessionEntity) {
        viewModelScope.launch { sessions.setStatus(session, SessionStatus.COMPLETED) }
    }

    fun markMissed(session: StudySessionEntity) {
        viewModelScope.launch { sessions.setStatus(session, SessionStatus.MISSED) }
    }

    fun updateSession(
        session: StudySessionEntity,
        title: String,
        subjectId: Long?,
        startAt: Long,
        durationMinutes: Int,
        remind: Boolean
    ) {
        viewModelScope.launch {
            sessions.updateSession(session, title, subjectId, startAt, durationMinutes, remind)
        }
    }

    fun delete(session: StudySessionEntity) {
        viewModelScope.launch { sessions.deleteSession(session) }
    }

    private fun buildItems(list: List<SessionWithSubject>): List<SessionListItem> {
        val zone = ZoneId.systemDefault()
        val result = mutableListOf<SessionListItem>()
        var currentDate: LocalDate? = null
        for (row in list) {
            val date = Instant.ofEpochMilli(row.session.startAt).atZone(zone).toLocalDate()
            if (date != currentDate) {
                result.add(SessionListItem.Header(date))
                currentDate = date
            }
            result.add(SessionListItem.Row(row))
        }
        return result
    }
}